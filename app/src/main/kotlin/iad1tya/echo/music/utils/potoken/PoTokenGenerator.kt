package iad1tya.echo.music.utils.potoken

import android.os.Looper
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import timber.log.Timber

/**
 * A live BotGuard minter instance holding an integrity token until expiry or renderer death.
 */
interface PoTokenMinter {
    val isExpired: Boolean
    val isDead: Boolean
    suspend fun generatePoToken(identifier: String): String
    fun close()
}

/**
 * Mutex-guarded BotGuard PO-token generator keeping one [PoTokenMinter] per `visitorData` session.
 *
 * Caches `streamingPot` for the session and `playerPot` per `videoId` (LRU-bounded). Falls back
 * safely to `null` when WebView is unavailable (e.g. headless/test environments or broken providers).
 */
class PoTokenGenerator(
    private val createMinter: suspend () -> PoTokenMinter = {
        PoTokenWebView.getNewPoTokenGenerator(AppContextHolder.appContext)
    },
    private val available: () -> Boolean = ::isDefaultWebViewAvailable,
) {
    @Volatile
    private var webViewBadImpl: Boolean = false

    private val mutex = Mutex()
    private var sessionId: String? = null
    private var streamingPot: String? = null
    private var minter: PoTokenMinter? = null
    private val playerPotCache = object : LinkedHashMap<String, String>(
        MAX_PLAYER_POT_CACHE + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_PLAYER_POT_CACHE
    }

    /** Whether this host environment currently allows creating a PO-token minter. */
    fun isAvailable(): Boolean {
        if (webViewBadImpl) return false
        return runCatching { available() }.getOrDefault(false)
    }

    /**
     * Returns session `streamingPot` + per-track `playerPot` bound to [visitorData] and [videoId],
     * or `null` if unavailable, timed out, or WebView failed.
     */
    suspend fun getWebClientPoToken(videoId: String, visitorData: String): PoTokenResult? {
        if (videoId.isBlank() || visitorData.isBlank()) return null
        if (!isAvailable()) {
            Timber.tag(TAG).d("PoToken WebView unavailable (badImpl=$webViewBadImpl)")
            return null
        }
        return try {
            withTimeout(POTOKEN_TIMEOUT_MS) {
                mintInternal(videoId, visitorData, forceRecreate = false)
            }
        } catch (e: TimeoutCancellationException) {
            Timber.tag(TAG).w("PoToken generation timed out after ${POTOKEN_TIMEOUT_MS}ms")
            close()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: BadWebViewException) {
            Timber.tag(TAG).e(e, "WebView unusable; disabling PoToken generation for this session")
            webViewBadImpl = true
            close()
            null
        } catch (e: Throwable) {
            Timber.tag(TAG).w(e, "PoToken generation failed; proceeding without PoToken")
            null
        }
    }

    private suspend fun mintInternal(
        videoId: String,
        targetSessionId: String,
        forceRecreate: Boolean,
    ): PoTokenResult {
        val (activeMinter, activeStreamingPot, cachedPlayerPot, recreated) = mutex.withLock {
            val current = minter
            val mustRecreate = forceRecreate ||
                current == null ||
                current.isExpired ||
                current.isDead ||
                sessionId != targetSessionId

            if (mustRecreate) {
                closeLocked()
                val created = createMinter()
                val mintedStreamingPot = try {
                    created.generatePoToken(targetSessionId)
                } catch (e: CancellationException) {
                    runCatching { created.close() }
                    throw e
                } catch (t: Throwable) {
                    runCatching { created.close() }
                    throw t
                }
                minter = created
                streamingPot = mintedStreamingPot
                sessionId = targetSessionId
                playerPotCache.clear()
                SessionSnapshot(created, mintedStreamingPot, null, recreated = true)
            } else {
                SessionSnapshot(
                    minter = current,
                    streamingPot = streamingPot!!,
                    cachedPlayerPot = playerPotCache[videoId],
                    recreated = false,
                )
            }
        }

        if (cachedPlayerPot != null) {
            return PoTokenResult(
                playerRequestPoToken = activeStreamingPot,
                streamingDataPoToken = cachedPlayerPot,
            )
        }

        val mintedPlayerPot = try {
            activeMinter.generatePoToken(videoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: BadWebViewException) {
            throw e
        } catch (t: Throwable) {
            if (recreated) throw t
            Timber.tag(TAG).w(t, "PoToken mint failed on existing minter; retrying with fresh instance")
            return mintInternal(videoId, targetSessionId, forceRecreate = true)
        }

        mutex.withLock {
            if (minter === activeMinter && sessionId == targetSessionId) {
                playerPotCache[videoId] = mintedPlayerPot
            }
        }

        return PoTokenResult(
            playerRequestPoToken = activeStreamingPot,
            streamingDataPoToken = mintedPlayerPot,
        )
    }

    /** Closes the active minter and clears all session/per-video cached tokens. */
    suspend fun close() {
        mutex.withLock {
            closeLocked()
        }
    }

    private fun closeLocked() {
        val toClose = minter
        minter = null
        streamingPot = null
        sessionId = null
        playerPotCache.clear()
        if (toClose != null) {
            runCatching { toClose.close() }
                .onFailure { Timber.tag(TAG).w(it, "PoToken minter close failed") }
        }
    }

    /** Exposes this generator as InnerTubeX's [TokenProvider]. */
    fun asTokenProvider(): TokenProvider = object : TokenProvider {
        override val capabilities: TokenProviderCapabilities
            get() = if (isAvailable()) {
                TokenProviderCapabilities(
                    providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    usesWebView = true,
                )
            } else {
                TokenProviderCapabilities(providers = emptySet(), usesWebView = false)
            }

        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): com.metrolist.innertubex.extraction.PoTokenResult? {
            val session = visitorData.takeIf { it.isNotBlank() } ?: return null
            val token = getWebClientPoToken(videoId, session) ?: return null
            return com.metrolist.innertubex.extraction.PoTokenResult(
                playerRequestToken = token.playerRequestPoToken,
                streamingDataToken = token.streamingDataPoToken,
                visitorData = session,
            )
        }

        override suspend fun close() {
            this@PoTokenGenerator.close()
        }
    }

    private data class SessionSnapshot(
        val minter: PoTokenMinter,
        val streamingPot: String,
        val cachedPlayerPot: String?,
        val recreated: Boolean,
    )

    companion object {
        private const val TAG = "PoTokenGenerator"
        const val POTOKEN_TIMEOUT_MS: Long = 8_000L
        private const val MAX_PLAYER_POT_CACHE = 64

        val shared: PoTokenGenerator by lazy { PoTokenGenerator() }

        private fun isDefaultWebViewAvailable(): Boolean = runCatching {
            AppContextHolder.appContext
            Looper.getMainLooper() != null
        }.getOrDefault(false)
    }
}
