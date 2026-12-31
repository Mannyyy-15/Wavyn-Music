package iad1tya.echo.music.playback.bitchord

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.echo.innertube.YouTube
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.YouTubeLocale
import iad1tya.echo.music.utils.YTPlayerUtils
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import timber.log.Timber
import java.io.File
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Self-contained bridge wrapping BitChord's `InnerTubeX` streaming resolver
 * (`com.github.MetrolistGroup.innertubex:innertubex-android:v0.14.0`).
 *
 * Uses a persistent preprocessed EJS player cache in
 * `context.filesDir/innertubex_players` (keeping the 3 newest files) so only
 * the first launch after YouTube rotates its player pays the ~8.7s QuickJS solve.
 */
object BitChordInnerTubeXBridge {

    private const val TAG = "BitChordITX"

    /** A stream InnerTubeX resolved, and the identity its media fetch must wear. */
    class Extracted(
        val videoId: String,
        val url: String,
        val kbps: Int,
        val mimeType: String,
        val loudnessDb: Double?,
        val clientName: String,
        /** InnerTubeX's catalog id for the exact client variant; what exclusions key on. */
        val profileId: String,
        val headers: Map<String, String>,
    )

    @Volatile
    var debugLogging: Boolean = false

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var warmed: Boolean = false

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var playerDir: File? = null

    @Volatile
    private var warmupJob: Job? = null

    private val initLock = Any()
    private val initMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** What each minted URL was, so its fetch can be dressed and its refusal attributed. */
    private val mintedLock = Any()
    private val minted = object : LinkedHashMap<String, Extracted>(
        MAX_REMEMBERED + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Extracted>?,
        ): Boolean = size > MAX_REMEMBERED
    }

    /** Clients refused a track mid-playback, by videoId, and until when (elapsedRealtime ms). */
    private val excluded = ConcurrentHashMap<String, ConcurrentHashMap<String, Long>>()

    /** Signed-in asks that failed or were refused in a row. */
    @Volatile
    private var signedInFailures = 0

    /** Until when (elapsedRealtime ms) ordinary songs skip the signed-in WEB_REMIX ask. */
    @Volatile
    private var signedInPausedUntil = 0L

    /** True once persistent cache and cipher store are wired and ready for [resolve]. */
    val isReady: Boolean
        get() = initialized

    /** True once the background [prewarm] call completed successfully. */
    val isWarmed: Boolean
        get() = warmed

    private val tokenProvider = object : TokenProvider {
        override val capabilities: TokenProviderCapabilities
            get() = TokenProviderCapabilities(providers = emptySet(), usesWebView = false)

        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult? = null

        override suspend fun close() = Unit
    }

    private val logger = InnerTubeLogger { event ->
        if (event.level == InnerTubeLogLevel.DEBUG && !debugLogging) return@InnerTubeLogger
        val details = if (event.details.isEmpty()) {
            ""
        } else {
            event.details.entries.joinToString(prefix = " [", postfix = "]") { "${it.key}=${it.value}" }
        }
        val line = "ITX ${event.tag}: ${event.message}$details"
        if (event.level == InnerTubeLogLevel.INFO || event.level == InnerTubeLogLevel.DEBUG) {
            Timber.tag(TAG).d(line)
        } else {
            Timber.tag(TAG).w(line)
        }
    }

    private val repository = object : PlayerConfigRepository {
        override val enabled: Boolean get() = prefs != null
        override val sourceUrl: String = PLAYER_CONFIG_URL
        override val defaultSourceUrl: String = PLAYER_CONFIG_URL
        override var cachedJson: String
            get() = prefs?.getString(KEY_JSON, "").orEmpty()
            set(value) { prefs?.edit()?.putString(KEY_JSON, value)?.apply() }
        override var cachedAtMs: Long
            get() = prefs?.getLong(KEY_CACHED_AT_MS, 0L) ?: 0L
            set(value) { prefs?.edit()?.putLong(KEY_CACHED_AT_MS, value)?.apply() }
        override var cachedSourceUrl: String
            get() = prefs?.getString(KEY_SOURCE_URL, "").orEmpty()
            set(value) { prefs?.edit()?.putString(KEY_SOURCE_URL, value)?.apply() }
        override var cachedEtag: String
            get() = prefs?.getString(KEY_ETAG, "").orEmpty()
            set(value) { prefs?.edit()?.putString(KEY_ETAG, value)?.apply() }
    }

    private class RuntimeStack(
        val okHttp: OkHttpClient,
        val http: HttpClient,
        val innerTube: InnerTube,
        val remoteStore: RemotePlayerConfigStore,
        val cipherService: YouTubeCipherService,
        val extractor: InnerTubeExtractor,
        @Volatile var playerCacheAttached: Boolean = false,
    )

    @Volatile
    private var runtimeStack: RuntimeStack? = null

    private fun getOrCreateStackLocked(okHttp: OkHttpClient): Pair<RuntimeStack, HttpClient?> {
        runtimeStack?.let { existing ->
            if (existing.okHttp === okHttp) return existing to null
        }
        val oldHttp = runtimeStack?.http
        val http = HttpClient(OkHttp) {
            engine { preconfigured = okHttp }
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true })
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 20_000
            }
            expectSuccess = false
        }
        val innerTube = InnerTube(http, logger = logger)
        val remoteStore = RemotePlayerConfigStore(http, repository, logger)
        val cipherService = YouTubeCipherService(http, remoteStore, logger)
        val extractor = InnerTubeExtractor(
            configParser = YtConfigParserImpl(http, innerTube, remoteStore, logger),
            cipherService = cipherService,
            innerTube = innerTube,
            tokenProvider = tokenProvider,
            logger = logger,
        )
        val created = RuntimeStack(okHttp, http, innerTube, remoteStore, cipherService, extractor)
        runtimeStack = created
        return created to oldHttp
    }

    private suspend fun ensureStack(): RuntimeStack {
        val okHttp = YTPlayerUtils.currentHttpClient()
        runtimeStack?.let { existing ->
            if (existing.okHttp === okHttp && existing.playerCacheAttached) return existing
        }
        var oldHttpToClose: HttpClient? = null
        return try {
            initMutex.withLock {
                val currentOkHttp = YTPlayerUtils.currentHttpClient()
                val (stack, oldHttp) = synchronized(initLock) {
                    getOrCreateStackLocked(currentOkHttp)
                }
                oldHttpToClose = oldHttp
                if (!stack.playerCacheAttached && playerDir != null) {
                    stack.cipherService.setPreprocessedPlayerCache(::readPlayer, ::writePlayer)
                    synchronized(initLock) {
                        stack.playerCacheAttached = true
                    }
                }
                stack
            }
        } finally {
            oldHttpToClose?.let { runCatching { it.close() } }
        }
    }

    private suspend fun ensureInitialized(context: Context) {
        if (initialized) {
            ensureStack()
            return
        }
        val appContext = context.applicationContext
        var oldHttpToClose: HttpClient? = null
        try {
            initMutex.withLock {
                if (initialized) return@withLock
                val (stack, oldHttp) = synchronized(initLock) {
                    prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    playerDir = appContext.filesDir.resolve(PLAYER_CACHE_DIR).apply { mkdirs() }
                    getOrCreateStackLocked(YTPlayerUtils.currentHttpClient())
                }
                oldHttpToClose = oldHttp
                stack.cipherService.setPreprocessedPlayerCache(::readPlayer, ::writePlayer)
                synchronized(initLock) {
                    stack.playerCacheAttached = true
                    initialized = true
                }
            }
        } finally {
            oldHttpToClose?.let { runCatching { it.close() } }
        }
    }

    /**
     * Initializes persistent EJS player caching and schedules a non-blocking
     * background warm-up to eliminate the cold QuickJS delay on first play.
     */
    suspend fun prewarm(context: Context, delayMs: Long = WARM_DELAY_MS) {
        ensureInitialized(context)
        val previousJob: Job?
        val newJob = scope.launch {
            if (delayMs > 0L) delay(delayMs)
            val start = SystemClock.elapsedRealtime()
            runCatching {
                val stack = ensureStack()
                synchronized(initLock) {
                    stack.innerTube.cookie = YouTube.cookie?.takeIf { it.isNotBlank() }
                    stack.innerTube.visitorData = YouTube.visitorData?.takeIf { it.isNotBlank() }
                    stack.innerTube.locale = YouTubeLocale(
                        gl = YouTube.locale.gl.ifBlank { "US" },
                        hl = YouTube.locale.hl.ifBlank { "en" },
                    )
                }
                stack.extractor.prewarm()
            }.onFailure { if (it is CancellationException) throw it }
                .onFailure { Timber.tag(TAG).w("InnerTubeX warm-up failed: ${it.message}") }
                .onSuccess {
                    warmed = true
                    Timber.tag(TAG).d("InnerTubeX warmed in ${SystemClock.elapsedRealtime() - start}ms")
                }
        }
        synchronized(initLock) {
            previousJob = warmupJob
            warmupJob = newJob
        }
        previousJob?.cancel()
    }

    /**
     * Resolves an audio stream for [videoId] through InnerTubeX's client catalog
     * and cipher tiers. Returns `null` if uninitialized or if InnerTubeX finds
     * no usable non-SABR stream.
     */
    suspend fun resolve(
        videoId: String,
        preferredClient: String? = null,
        cookie: String? = null,
        visitorData: String? = null,
        region: String = "US",
        language: String = "en",
        maxKbps: Int = Int.MAX_VALUE,
        requireM4a: Boolean = false,
        uploaded: Boolean = false,
        skipClients: Set<String> = emptySet(),
    ): Extracted? {
        if (!initialized) return null

        val stack = ensureStack()
        val cleanCookie = cookie?.takeIf { it.isNotBlank() }
        synchronized(initLock) {
            stack.innerTube.cookie = cleanCookie
            stack.innerTube.visitorData = visitorData?.takeIf { it.isNotBlank() }
            stack.innerTube.locale = YouTubeLocale(
                gl = region.ifBlank { "US" },
                hl = language.ifBlank { "en" },
            )
        }

        val hints = ContentHints(isUploaded = true.takeIf { uploaded })
            .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true)
        val excludedClients = excludedFor(videoId) + skipClients
        val audioQuality = when {
            requireM4a -> AudioQuality.MP4
            maxKbps <= LOW_KBPS -> AudioQuality.LOW
            else -> AudioQuality.AUTO
        }

        val overrideClient = when (preferredClient?.uppercase()) {
            SIGNED_IN_CLIENT -> SIGNED_IN_CLIENT
            "VISIONOS", VISIONOS_CLIENT -> VISIONOS_CLIENT
            else -> null
        }

        if (overrideClient != null && overrideClient !in excludedClients) {
            val allowOverride = overrideClient != SIGNED_IN_CLIENT ||
                (!cleanCookie.isNullOrBlank() && SystemClock.elapsedRealtime() >= signedInPausedUntil)
            if (allowOverride) {
                val named = try {
                    stack.extractor.extract(
                        videoId = videoId,
                        hints = hints.copy(playbackClientOverrideId = overrideClient),
                        excludedClients = excludedClients,
                        audioQuality = audioQuality,
                        clientPlaybackNonce = generateClientPlaybackNonce(),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).d("Preferred $overrideClient failed for $videoId: ${e.message}")
                    null
                }
                if (named != null && named.sabrBootstrap == null) {
                    return remember(videoId, named)
                }
                if (overrideClient == SIGNED_IN_CLIENT) onSignedInFirstFailed()
            }
        }

        // Try signed-in WEB_REMIX first for ordinary songs when logged in, matching BitChord.
        if (overrideClient == null && !uploaded && !cleanCookie.isNullOrBlank() &&
            excludedClients.none(::isSignedInClient) &&
            SystemClock.elapsedRealtime() >= signedInPausedUntil
        ) {
            val signedIn = try {
                stack.extractor.extract(
                    videoId = videoId,
                    hints = hints.copy(playbackClientOverrideId = SIGNED_IN_CLIENT),
                    excludedClients = excludedClients,
                    audioQuality = audioQuality,
                    clientPlaybackNonce = generateClientPlaybackNonce(),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).d("Signed-in $SIGNED_IN_CLIENT failed for $videoId: ${e.message}")
                null
            }
            if (signedIn != null && signedIn.sabrBootstrap == null) {
                return remember(videoId, signedIn)
            }
            onSignedInFirstFailed()
        }

        val stream = stack.extractor.extract(
            videoId = videoId,
            hints = hints,
            excludedClients = excludedClients,
            audioQuality = audioQuality,
            clientPlaybackNonce = generateClientPlaybackNonce(),
        ) ?: return null

        if (stream.sabrBootstrap != null) return null
        return remember(videoId, stream)
    }

    /** Headers the media fetch for [url] must carry, when InnerTubeX minted it. */
    fun headersFor(url: String): Map<String, String>? = synchronized(mintedLock) { minted[url]?.headers }

    /** Records probe outcome for signed-in WEB_REMIX backoff tracking. */
    fun onProbed(profileId: String, playable: Boolean) {
        if (!isSignedInClient(profileId)) return
        if (playable) signedInFailures = 0 else onSignedInFirstFailed()
    }

    /**
     * Records that googlevideo refused [url] mid-playback: excludes the failing
     * `(videoId, profileId)` for 10 minutes and triggers a remote cipher refresh.
     *
     * @return the videoId it was minted for, or null if InnerTubeX did not mint [url].
     */
    fun onRefused(url: String): String? {
        val refused = synchronized(mintedLock) { minted.remove(url) } ?: return null
        exclude(refused.videoId, refused.profileId)
        scope.launch {
            runCatching { ensureStack().cipherService.refreshAfterStreamRejection() }
                .onFailure { if (it is CancellationException) throw it }
        }
        return refused.videoId
    }

    fun exclude(videoId: String, profileId: String) {
        Timber.tag(TAG).w("InnerTubeX: $profileId refused $videoId; excluding for 10m")
        excluded.getOrPut(videoId) { ConcurrentHashMap() }[profileId] =
            SystemClock.elapsedRealtime() + EXCLUDE_MS
    }

    /** Clears session-scoped exclusions, remembered URLs, and signed-in backoff on logout/session change. */
    fun clear() {
        excluded.clear()
        synchronized(mintedLock) { minted.clear() }
        signedInFailures = 0
        signedInPausedUntil = 0L
        warmed = false
        val jobToCancel: Job?
        synchronized(initLock) {
            runtimeStack?.innerTube?.let {
                it.cookie = null
                it.visitorData = null
            }
            jobToCancel = warmupJob
            warmupJob = null
        }
        jobToCancel?.cancel()
    }

    private fun remember(videoId: String, stream: ExtractedStream): Extracted {
        val mime = stream.mimeType.orEmpty()
        val extracted = Extracted(
            videoId = videoId,
            url = stream.audioUrl,
            kbps = (stream.bitrate ?: 0) / 1000,
            mimeType = if (stream.codecs.isNullOrBlank()) mime else "$mime; codecs=\"${stream.codecs}\"",
            loudnessDb = stream.loudnessDb,
            clientName = stream.clientName,
            profileId = stream.profileId,
            headers = stream.headers,
        )
        synchronized(mintedLock) {
            minted[extracted.url] = extracted
        }
        return extracted
    }

    private fun excludedFor(videoId: String): Set<String> {
        val entries = excluded[videoId] ?: return emptySet()
        val now = SystemClock.elapsedRealtime()
        entries.entries.removeAll { it.value <= now }
        return entries.keys.toSet()
    }

    private fun isSignedInClient(profileId: String): Boolean =
        profileId == SIGNED_IN_CLIENT || profileId.startsWith("${SIGNED_IN_CLIENT}__")

    private fun onSignedInFirstFailed() {
        if (++signedInFailures < SIGNED_IN_FAILURE_LIMIT) return
        signedInFailures = 0
        signedInPausedUntil = SystemClock.elapsedRealtime() + SIGNED_IN_PAUSE_MS
        Timber.tag(TAG).w("Signed-in $SIGNED_IN_CLIENT failed $SIGNED_IN_FAILURE_LIMIT times; pausing 30m")
    }

    private fun readPlayer(key: String): String? =
        playerDir?.let { File(it, key) }?.takeIf { it.isFile }?.readText()

    private fun writePlayer(key: String, value: String?) {
        val dir = playerDir ?: return
        val file = File(dir, key)
        if (value == null) {
            file.delete()
            return
        }
        val tmp = File(dir, "$key.${Thread.currentThread().id}.${System.nanoTime()}.tmp")
        try {
            tmp.writeText(value)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            tmp.delete()
            throw e
        }
        dir.listFiles()
            ?.filter { !it.name.endsWith(".tmp") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(KEPT_PLAYERS)
            ?.forEach { it.delete() }
    }

    private const val PREFS_NAME = "innertubex_player_config"
    private const val PLAYER_CACHE_DIR = "innertubex_players"
    private const val KEY_JSON = "json"
    private const val KEY_CACHED_AT_MS = "cached_at_ms"
    private const val KEY_SOURCE_URL = "source_url"
    private const val KEY_ETAG = "etag"

    private const val PLAYER_CONFIG_URL =
        "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"

    const val VISIONOS_CLIENT = "VISIONOS_0_1"
    private const val SIGNED_IN_CLIENT = "WEB_REMIX"
    private const val SIGNED_IN_FAILURE_LIMIT = 3
    private const val SIGNED_IN_PAUSE_MS = 30 * 60 * 1000L
    private const val LOW_KBPS = 64
    private const val EXCLUDE_MS = 10 * 60 * 1000L
    private const val MAX_REMEMBERED = 64
    private const val WARM_DELAY_MS = 2_000L
    private const val KEPT_PLAYERS = 3
}
