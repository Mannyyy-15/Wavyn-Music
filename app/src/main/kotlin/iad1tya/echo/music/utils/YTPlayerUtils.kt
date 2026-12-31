package iad1tya.echo.music.utils

import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import iad1tya.echo.music.constants.AudioQuality
import iad1tya.echo.music.constants.PlayerStreamClient
import iad1tya.echo.music.playback.ChunkedDataSource
import iad1tya.echo.music.playback.StreamChoice
import iad1tya.echo.music.playback.bitchord.BitChordInnerTubeXBridge
import iad1tya.echo.music.playback.bitchord.BitChordPlayerClient
import iad1tya.echo.music.utils.potoken.PoTokenGenerator
import iad1tya.echo.music.utils.potoken.PoTokenResult
import com.echo.innertube.InnerTube
import com.echo.innertube.NewPipeUtils
import com.echo.innertube.YouTube
import com.echo.innertube.models.YouTubeClient
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_CREATOR
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_MUSIC
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_TESTSUITE
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_UNPLUGGED
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_VR_NO_AUTH
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_43_32
import com.echo.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_61_48
import com.echo.innertube.models.YouTubeClient.Companion.IOS
import com.echo.innertube.models.YouTubeClient.Companion.IOS_MUSIC
import com.echo.innertube.models.YouTubeClient.Companion.IPADOS
import com.echo.innertube.models.YouTubeClient.Companion.MOBILE
import com.echo.innertube.models.YouTubeClient.Companion.TVHTML5
import com.echo.innertube.models.YouTubeClient.Companion.TVHTML5_SIMPLY_EMBEDDED_PLAYER
import com.echo.innertube.models.YouTubeClient.Companion.VISIONOS
import com.echo.innertube.models.YouTubeClient.Companion.WEB
import com.echo.innertube.models.YouTubeClient.Companion.WEB_CREATOR
import com.echo.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.echo.innertube.models.response.PlayerResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import java.net.Proxy
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object YTPlayerUtils {
    private const val logTag = "YTPlayerUtils"
    private const val FAILED_CLIENT_BACKOFF_MS = 2 * 60 * 1000L
    private const val UNPLAYABLE_TTL_MS = 10 * 60 * 1000L
    private const val MAX_UNPLAYABLE_ENTRIES = 64
    private const val MAX_STREAM_URL_CACHE_ENTRIES = 128
    private const val MAX_LOUDNESS_ENTRIES = 128

    /** Where googlevideo stops authorizing some clients' URLs ("CDN 403 after 1 MiB"). */
    private const val AUTH_BOUNDARY_BYTES = 1024L * 1024L

    /** Bytes that must actually arrive during a probe to catch stalled responses. */
    private const val PROBE_READ_BYTES = 16L * 1024L

    private val REFUSAL_CODES = setOf(403, 404, 410)

    /**
     * Exception representing a permanent, non-retryable playability refusal (age-gate,
     * region block, private/removed video, paid content, etc.).
     */
    class PermanentlyUnplayableException(reason: String) : IOException(reason)

    private enum class Probe {
        /** Served audio bytes past the auth boundary; safe to play and cache. */
        OK,

        /** Answered, but refused this request (403/404/410 or non-audio body). */
        REFUSED,

        /** Timed out, stalled, or errored; do not blame the client or address family. */
        UNREACHABLE,
    }

    private class ClientBundle(
        val proxy: Proxy?,
        val baseClient: OkHttpClient,
        val mediaClient: OkHttpClient,
        val probeClient: OkHttpClient,
    )

    private class UnplayableVerdict(
        val reason: String,
        val atMs: Long,
    )

    private val connectionEvictor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "Wavyn-connection-evictor").apply { isDaemon = true }
    }

    private val resolverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Deferred<PlaybackData>>()
    private val unplayableLock = Any()
    private val unplayable = object : LinkedHashMap<String, UnplayableVerdict>(
        MAX_UNPLAYABLE_ENTRIES + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, UnplayableVerdict>?,
        ): Boolean = size > MAX_UNPLAYABLE_ENTRIES
    }

    private val loudnessLock = Any()
    private val loudnessDbMap = object : LinkedHashMap<String, Float>(
        MAX_LOUDNESS_ENTRIES + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Float>?,
        ): Boolean = size > MAX_LOUDNESS_ENTRIES
    }

    /** Cached YouTube `audioConfig.loudnessDb` (dB) for [videoId], or `null` if not yet observed. */
    fun loudnessDbFor(videoId: String): Float? = synchronized(loudnessLock) {
        loudnessDbMap[videoId]
    }

    private fun recordLoudnessDb(videoId: String, loudnessDb: Double?) {
        val value = loudnessDb?.toFloat() ?: return
        if (!value.isFinite()) return
        synchronized(loudnessLock) {
            loudnessDbMap[videoId] = value
        }
    }

    @Volatile private var cachedPublicVideoId: String? = null
    @Volatile private var clientBundle: ClientBundle? = null

    init {
        YouTubeAddressFamily.onEvictConnections = {
            connectionEvictor.execute {
                clientBundle?.baseClient?.connectionPool?.evictAll()
                InnerTube.evictConnections()
            }
        }
    }

    private fun currentClientBundle(): ClientBundle {
        val currentProxy = YouTube.streamProxy
        clientBundle?.let { existing ->
            if (existing.proxy == currentProxy) return existing
        }
        synchronized(this) {
            clientBundle?.let { existing ->
                if (existing.proxy == currentProxy) return existing
            }
            val baseClient = OkHttpClient.Builder()
                .dispatcher(Dispatcher().apply { maxRequestsPerHost = 16 })
                .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                .retryOnConnectionFailure(true)
                .dns(YouTubeAddressFamily.dns)
                .addInterceptor(YouTubeAddressFamily.connectGuard)
                .proxy(currentProxy)
                .proxyAuthenticator { _, response ->
                    YouTube.proxyAuth?.let { auth ->
                        response.request.newBuilder()
                            .header("Proxy-Authorization", auth)
                            .build()
                    } ?: response.request
                }
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()

            val mediaClient = baseClient.newBuilder()
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val host = request.url.host
                    val isYouTubeMediaHost =
                        host.endsWith("googlevideo.com") ||
                            host.endsWith("googleusercontent.com") ||
                            host.endsWith("youtube.com") ||
                            host.endsWith("youtube-nocookie.com") ||
                            host.endsWith("ytimg.com")

                    if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)

                    val urlString = request.url.toString()
                    val builder = request.newBuilder()
                    resolveMediaHeaders(urlString).forEach { (name, value) ->
                        builder.header(name, value)
                    }
                    chain.proceed(builder.build())
                }
                .build()

            val probeClient = baseClient.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .build()

            return ClientBundle(currentProxy, baseClient, mediaClient, probeClient).also {
                clientBundle = it
            }
        }
    }

    /**
     * Unified header builder shared by [validateStatus] probing and [currentMediaHttpClient]
     * playback so both send identical User-Agent, Origin, and Referer headers per client.
     */
    internal fun resolveMediaHeaders(
        url: String,
        explicitHeaders: Map<String, String>? = null,
    ): Map<String, String> {
        val provided = explicitHeaders?.takeIf { it.isNotEmpty() }
            ?: BitChordInnerTubeXBridge.headersFor(url)
        if (!provided.isNullOrEmpty()) {
            return buildMap {
                provided.forEach { (name, value) ->
                    if (!name.equals("Range", ignoreCase = true)) {
                        put(name, value)
                    }
                }
            }
        }
        return BitChordPlayerClient.forStreamUrl(url).mediaHeaders()
    }

    /** Shared base [OkHttpClient] wired with [YouTubeAddressFamily] and a 16-connection pool. */
    fun currentHttpClient(): OkHttpClient = currentClientBundle().baseClient

    /**
     * Shared media [OkHttpClient] derived from [currentHttpClient] that attaches per-client
     * User-Agent, Origin, and Referer headers for YouTube media hosts.
     */
    fun currentMediaHttpClient(): OkHttpClient = currentClientBundle().mediaClient

    private fun currentStreamClient(): OkHttpClient = currentClientBundle().probeClient

    /**
     * The main client is used for metadata and initial streams.
     * [WEB_REMIX] provides correct metadata (loudnessDb) and premium formats.
     */
    private val MAIN_CLIENT: YouTubeClient = WEB_REMIX

    /**
     * Clients used for fallback streams in case the streams of the main client do not work.
     */
    private val STREAM_FALLBACK_CLIENTS: Array<YouTubeClient> = arrayOf(
        MOBILE,
        ANDROID_VR_NO_AUTH,
        ANDROID_MUSIC,
        IOS,
        IOS_MUSIC,
        TVHTML5_SIMPLY_EMBEDDED_PLAYER,
        ANDROID_VR_1_61_48,
        ANDROID_VR_1_43_32,
        WEB_REMIX,
        ANDROID_CREATOR,
        ANDROID_TESTSUITE,
        ANDROID_UNPLUGGED,
        IPADOS,
        VISIONOS,
        TVHTML5,
        WEB,
        WEB_CREATOR
    )

    private data class CachedStreamUrl(
        val url: String,
        val expiresAtMs: Long,
    )

    private val streamUrlCacheLock = Any()
    private val streamUrlCache = object : LinkedHashMap<String, CachedStreamUrl>(
        MAX_STREAM_URL_CACHE_ENTRIES + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedStreamUrl>?,
        ): Boolean = size > MAX_STREAM_URL_CACHE_ENTRIES
    }
    private val failedStreamClientsUntil = ConcurrentHashMap<String, Long>()

    private fun getCachedStreamUrl(key: String): CachedStreamUrl? = synchronized(streamUrlCacheLock) {
        val entry = streamUrlCache[key] ?: return@synchronized null
        if (entry.expiresAtMs > System.currentTimeMillis()) return@synchronized entry
        streamUrlCache.remove(key)
        null
    }

    private fun putCachedStreamUrl(key: String, value: CachedStreamUrl) {
        synchronized(streamUrlCacheLock) {
            streamUrlCache[key] = value
        }
    }

    private fun removeCachedStreamUrl(key: String) {
        synchronized(streamUrlCacheLock) {
            streamUrlCache.remove(key)
        }
    }

    fun invalidateCachedStreamUrls(videoId: String) {
        val prefix = "$videoId:"
        synchronized(streamUrlCacheLock) {
            streamUrlCache.keys.removeIf { it.startsWith(prefix) }
        }
    }

    fun markStreamClientFailed(videoId: String, clientKey: String?, httpStatusCode: Int?) {
        if (httpStatusCode != 403 && httpStatusCode != 404 && httpStatusCode != 410 && httpStatusCode != 429) return
        val normalizedClientKey = normalizeStreamClientKey(clientKey)
        if (normalizedClientKey.isEmpty()) return
        val scopedKey = "${videoId.trim()}:$normalizedClientKey"
        failedStreamClientsUntil[scopedKey] =
            System.currentTimeMillis() + FAILED_CLIENT_BACKOFF_MS
    }

    /**
     * Reports a refused stream URL from the playback data source (e.g. [ChunkedDataSource]).
     * Evicts matching entries from [streamUrlCache] and temporarily backs off the client
     * that minted the URL. Non-googlevideo URLs are ignored so third-party failures never
     * bench YouTube clients.
     */
    fun markStreamClientFailedByUrl(
        url: String,
        httpStatusCode: Int?,
        videoIdHint: String? = null,
    ) {
        if (httpStatusCode !in REFUSAL_CODES) return
        val parsed = url.toHttpUrlOrNull() ?: return
        if (!parsed.host.endsWith("googlevideo.com")) return

        BitChordInnerTubeXBridge.onRefused(url)

        val clientParam = parsed.queryParameter("c")?.trim()
        val matchedKeys = synchronized(streamUrlCacheLock) {
            val keys = streamUrlCache.entries
                .filter { it.value.url == url }
                .map { it.key }
            keys.forEach { streamUrlCache.remove(it) }
            keys
        }

        val resolvedVideoId = videoIdHint?.trim()?.takeIf { it.isNotEmpty() }
            ?: matchedKeys.firstOrNull()?.substringBefore(':')?.takeIf { it.isNotEmpty() }
            ?: return

        if (StreamChoice.of(resolvedVideoId)?.url == url) {
            StreamChoice.forget(resolvedVideoId)
        }
        markStreamClientFailed(resolvedVideoId, clientParam, httpStatusCode)
    }

    private fun unplayableReason(videoId: String): String? = synchronized(unplayableLock) {
        val entry = unplayable[videoId] ?: return@synchronized null
        if (SystemClock.elapsedRealtime() - entry.atMs < UNPLAYABLE_TTL_MS) return@synchronized entry.reason
        unplayable.remove(videoId)
        null
    }

    private fun rememberUnplayable(videoId: String, reason: String) {
        synchronized(unplayableLock) {
            unplayable[videoId] = UnplayableVerdict(reason, SystemClock.elapsedRealtime())
        }
    }

    /** Clears remembered permanent unplayability verdicts (e.g. after sign-in/sign-out). */
    fun forgetUnplayable(videoId: String? = null) {
        synchronized(unplayableLock) {
            if (videoId == null) unplayable.clear() else unplayable.remove(videoId)
        }
        if (videoId == null) {
            StreamChoice.clear()
        } else {
            StreamChoice.forget(videoId)
        }
    }

    private fun isStreamClientTemporarilyBlocked(videoId: String, clientKey: String?): Boolean {
        val normalizedClientKey = normalizeStreamClientKey(clientKey)
        if (normalizedClientKey.isEmpty()) return false

        val scopedKey = "${videoId.trim()}:$normalizedClientKey"
        val until = failedStreamClientsUntil[scopedKey] ?: return false
        if (until <= System.currentTimeMillis()) {
            failedStreamClientsUntil.remove(scopedKey)
            return false
        }
        return true
    }

    fun markPreferredClientFailed(videoId: String, client: PlayerStreamClient, httpStatusCode: Int?) {
        // Map PlayerStreamClient enum to the actual InnerTube clientName(s) so retries
        // actually skip the client that just returned 403/429 instead of retrying it forever.
        val actualClientNames = when (client) {
            PlayerStreamClient.ANDROID -> listOf(MOBILE.clientName, ANDROID_MUSIC.clientName)
            PlayerStreamClient.IOS -> listOf(IOS.clientName, IOS_MUSIC.clientName)
            PlayerStreamClient.TVHTML5 -> listOf(TVHTML5_SIMPLY_EMBEDDED_PLAYER.clientName, TVHTML5.clientName)
            PlayerStreamClient.ANDROID_VR -> listOf(ANDROID_VR_NO_AUTH.clientName, IOS.clientName)
            PlayerStreamClient.WEB_REMIX -> listOf(WEB_REMIX.clientName)
        }
        actualClientNames.forEach { name ->
            markStreamClientFailed(videoId, name, httpStatusCode)
        }
        markStreamClientFailed(videoId, client.name, httpStatusCode)
    }

    private fun normalizeStreamClientKey(clientKey: String?): String {
        return clientKey?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.US).orEmpty()
    }

    data class PlaybackData(
        val audioConfig: PlayerResponse.PlayerConfig.AudioConfig?,
        val videoDetails: PlayerResponse.VideoDetails?,
        val playbackTracking: PlayerResponse.PlaybackTracking?,
        val format: PlayerResponse.StreamingData.Format,
        val streamUrl: String,
        val streamExpiresInSeconds: Int,
    )

    private suspend fun coalescedResolve(
        key: String,
        block: suspend () -> PlaybackData,
    ): PlaybackData {
        inFlight[key]?.let { return it.await() }
        // Started lazily so losing the putIfAbsent race fires zero network requests.
        val walk = resolverScope.async(start = CoroutineStart.LAZY) { block() }
        val running = inFlight.putIfAbsent(key, walk)
        if (running != null) {
            walk.cancel()
            return running.await()
        }
        // Removed by the walk's own completion (not the caller's finally), so a timed-out
        // waiter never tears a still-running resolve out of the coalescing map.
        walk.invokeOnCompletion { inFlight.remove(key, walk) }
        walk.start()
        return walk.await()
    }

    /**
     * Custom player response intended to use for playback.
     */
    suspend fun playerResponseForPlayback(
        videoId: String,
        playlistId: String? = null,
        audioQuality: AudioQuality,
        connectivityManager: ConnectivityManager,
        preferredStreamClient: PlayerStreamClient = PlayerStreamClient.ANDROID,
        webClientPoTokenEnabled: Boolean = false,
        useVisitorData: Boolean = false,
        manualGvsPoToken: String? = null,
        manualPlayerPoToken: String? = null,
    ): Result<PlaybackData> = runCatching {
        unplayableReason(videoId)?.let { reason ->
            Timber.tag(logTag).w("Skipping resolve for $videoId (cached unplayable): $reason")
            throw PermanentlyUnplayableException(reason)
        }

        val flightKey = "$videoId:${audioQuality.name}:${preferredStreamClient.name}:${playlistId.orEmpty()}"
        coalescedResolve(flightKey) {
            val attempts =
                when (audioQuality) {
                    AudioQuality.HIGH -> listOf(AudioQuality.HIGH, AudioQuality.AUTO)
                    AudioQuality.AUTO -> listOf(AudioQuality.AUTO, AudioQuality.HIGH)
                    AudioQuality.LOW -> listOf(AudioQuality.LOW)
                }.distinct()

            var lastError: Throwable? = null
            for (attempt in attempts) {
                val attemptResult =
                    try {
                        Result.success(
                            playerResponseForPlaybackOnce(
                                videoId = videoId,
                                playlistId = playlistId,
                                audioQuality = attempt,
                                connectivityManager = connectivityManager,
                                preferredStreamClient = preferredStreamClient,
                                webClientPoTokenEnabled = webClientPoTokenEnabled,
                                useVisitorData = useVisitorData,
                                manualGvsPoToken = manualGvsPoToken,
                                manualPlayerPoToken = manualPlayerPoToken,
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: PermanentlyUnplayableException) {
                        throw e
                    } catch (t: Throwable) {
                        Result.failure(t)
                    }
                if (attemptResult.isSuccess) return@coalescedResolve attemptResult.getOrThrow()
                lastError = attemptResult.exceptionOrNull()
            }
            throw lastError ?: IllegalStateException("Failed to resolve stream")
        }
    }.onFailure { if (it is CancellationException) throw it }

    private suspend fun playerResponseForPlaybackOnce(
        videoId: String,
        playlistId: String?,
        audioQuality: AudioQuality,
        connectivityManager: ConnectivityManager,
        preferredStreamClient: PlayerStreamClient,
        webClientPoTokenEnabled: Boolean = false,
        useVisitorData: Boolean = false,
        manualGvsPoToken: String? = null,
        manualPlayerPoToken: String? = null,
    ): PlaybackData {
        Timber.tag(logTag).i("Fetching player response for videoId: $videoId, playlistId: $playlistId")
        val isUploadedTrack = playlistId == "MLPT" || playlistId?.startsWith("MLPT") == true
        val apiPlaylistId: String? = if (isUploadedTrack) null else playlistId
        val pinnedChoice = StreamChoice.of(videoId)
        val requirePinnedM4a = pinnedChoice?.mimeType?.contains("mp4", ignoreCase = true) == true

        // Try BitChord's InnerTubeX resolver first when initialized and ready.
        if (BitChordInnerTubeXBridge.isReady) {
            val isMetered = connectivityManager.isActiveNetworkMetered
            val maxKbps = when (audioQuality) {
                AudioQuality.LOW -> 64
                AudioQuality.AUTO -> if (isMetered) 96 else Int.MAX_VALUE
                AudioQuality.HIGH -> Int.MAX_VALUE
            }
            val extracted = try {
                BitChordInnerTubeXBridge.resolve(
                    videoId = videoId,
                    preferredClient = preferredStreamClient.name,
                    cookie = YouTube.cookie,
                    visitorData = YouTube.visitorData,
                    region = YouTube.locale.gl,
                    language = YouTube.locale.hl,
                    maxKbps = maxKbps,
                    requireM4a = requirePinnedM4a,
                    uploaded = isUploadedTrack,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.tag(logTag).w(e, "InnerTubeX resolve failed for $videoId; falling back to legacy clients")
                null
            }
            if (extracted != null) {
                var activeExtracted = extracted
                val probeUa = activeExtracted.headers["User-Agent"]
                    ?: BitChordPlayerClient.forStreamUrl(activeExtracted.url).userAgent
                var verdict = if (isUploadedTrack) {
                    Probe.OK
                } else {
                    validateStatus(activeExtracted.url, probeUa, activeExtracted.headers)
                }

                if (verdict == Probe.REFUSED && !isUploadedTrack) {
                    val trialKey = YouTubeAddressFamily.beginTrial()
                    if (trialKey != null) {
                        var trialResolved = false
                        try {
                            val retryExtracted = try {
                                BitChordInnerTubeXBridge.resolve(
                                    videoId = videoId,
                                    preferredClient = preferredStreamClient.name,
                                    cookie = YouTube.cookie,
                                    visitorData = YouTube.visitorData,
                                    region = YouTube.locale.gl,
                                    language = YouTube.locale.hl,
                                    maxKbps = maxKbps,
                                    requireM4a = requirePinnedM4a,
                                    uploaded = isUploadedTrack,
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Throwable) {
                                Timber.tag(logTag).w(e, "InnerTubeX IPv4 trial resolve failed for $videoId")
                                null
                            }
                            if (retryExtracted != null) {
                                val retryUa = retryExtracted.headers["User-Agent"]
                                    ?: BitChordPlayerClient.forStreamUrl(retryExtracted.url).userAgent
                                val retryVerdict = validateStatus(retryExtracted.url, retryUa, retryExtracted.headers)
                                when (retryVerdict) {
                                    Probe.OK -> {
                                        YouTubeAddressFamily.endTrial(trialKey, played = true)
                                        trialResolved = true
                                        activeExtracted = retryExtracted
                                        verdict = Probe.OK
                                    }
                                    Probe.REFUSED -> {
                                        YouTubeAddressFamily.endTrial(trialKey, played = false)
                                        trialResolved = true
                                        BitChordInnerTubeXBridge.onProbed(retryExtracted.profileId, playable = false)
                                        BitChordInnerTubeXBridge.onRefused(extracted.url)
                                        BitChordInnerTubeXBridge.onRefused(retryExtracted.url)
                                        verdict = Probe.REFUSED
                                    }
                                    Probe.UNREACHABLE -> {
                                        YouTubeAddressFamily.cancelTrial(trialKey)
                                        trialResolved = true
                                        verdict = Probe.UNREACHABLE
                                    }
                                }
                            } else {
                                YouTubeAddressFamily.cancelTrial(trialKey)
                                trialResolved = true
                            }
                        } finally {
                            if (!trialResolved) {
                                YouTubeAddressFamily.cancelTrial(trialKey)
                            }
                        }
                    } else {
                        BitChordInnerTubeXBridge.onProbed(extracted.profileId, playable = false)
                        BitChordInnerTubeXBridge.onRefused(extracted.url)
                    }
                } else if (verdict != Probe.UNREACHABLE) {
                    BitChordInnerTubeXBridge.onProbed(activeExtracted.profileId, playable = verdict == Probe.OK)
                }

                if (verdict == Probe.OK) {
                    return playbackDataFromExtracted(videoId, activeExtracted, isUploadedTrack)
                } else {
                    Timber.tag(logTag).w(
                        "InnerTubeX stream probe $verdict for $videoId (${activeExtracted.profileId}); falling back"
                    )
                }
            }
        }

        val signatureTimestamp = getSignatureTimestampOrNull(videoId)
            ?: cachedPublicVideoId?.let { fallbackId ->
                Timber.tag(logTag).d("Sig timestamp failed for $videoId, retrying with cached public video: $fallbackId")
                getSignatureTimestampOrNull(fallbackId)
            }
        Timber.tag(logTag).v("Signature timestamp: $signatureTimestamp")

        val isLoggedIn = YouTube.cookie != null
        val sessionId = if (useVisitorData || !isLoggedIn) YouTube.visitorData else YouTube.dataSyncId
        Timber.tag(logTag).v("Session authentication status: ${if (isLoggedIn) "Logged in" else "Not logged in"} (sessionId=${sessionId.orEmpty()})")

        var poTokenAttempted = false
        var poTokenResolved: PoTokenResult? = null

        suspend fun resolvePlayerPoToken(): String? {
            manualPlayerPoToken?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            if (!webClientPoTokenEnabled) return null
            if (!poTokenAttempted) {
                poTokenAttempted = true
                val session = sessionId?.takeIf { it.isNotBlank() }
                if (session != null) {
                    poTokenResolved = try {
                        PoTokenGenerator.shared.getWebClientPoToken(videoId, session)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Timber.tag(logTag).w(e, "Legacy PoToken generation failed for $videoId")
                        null
                    }
                }
            }
            return poTokenResolved?.playerRequestPoToken
        }

        fun resolveGvsPoToken(): String? {
            manualGvsPoToken?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            return poTokenResolved?.streamingDataPoToken
        }

        var format: PlayerResponse.StreamingData.Format? = null
        var streamUrl: String? = null
        var streamExpiresInSeconds: Int? = null
        var streamPlayerResponse: PlayerResponse? = null

        val orderedFallbackClients =
            (
                if (isLoggedIn) {
                    STREAM_FALLBACK_CLIENTS.filter { it.loginSupported } + STREAM_FALLBACK_CLIENTS.filterNot { it.loginSupported }
                } else {
                    STREAM_FALLBACK_CLIENTS.toList()
                }
            ).distinct()

        val preferredYouTubeClient =
            when (preferredStreamClient) {
                PlayerStreamClient.ANDROID_VR -> ANDROID_VR_NO_AUTH
                PlayerStreamClient.WEB_REMIX -> WEB_REMIX
                PlayerStreamClient.IOS -> IOS
                PlayerStreamClient.ANDROID -> MOBILE
                PlayerStreamClient.TVHTML5 -> TVHTML5_SIMPLY_EMBEDDED_PLAYER
            }

        val metadataClient =
            preferredYouTubeClient.takeIf { preferredStreamClient == PlayerStreamClient.ANDROID_VR } ?: MAIN_CLIENT

        Timber.tag(logTag).i("Fetching metadata response using client: ${metadataClient.clientName}")
        val metadataPoToken = if (metadataClient.useWebPoTokens) resolvePlayerPoToken() else null
        val metadataPlayerResponse = try {
            YouTube.player(videoId, apiPlaylistId, metadataClient, signatureTimestamp, metadataPoToken).getOrThrow()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        val audioConfig = metadataPlayerResponse?.playerConfig?.audioConfig
        recordLoudnessDb(videoId, audioConfig?.loudnessDb)
        val videoDetails = metadataPlayerResponse?.videoDetails
        val playbackTracking = metadataPlayerResponse?.playbackTracking
        val expectedDurationMs = videoDetails?.lengthSeconds?.toLongOrNull()?.takeIf { it > 0 }?.times(1000L)

        val streamClients =
            buildList {
                add(preferredYouTubeClient)
                addAll(orderedFallbackClients)
                if (preferredYouTubeClient != MAIN_CLIENT) add(MAIN_CLIENT)
            }.distinct().filterNot { client ->
                val blocked = isStreamClientTemporarilyBlocked(videoId, client.clientName)
                if (blocked) {
                    Timber.tag(logTag).w("Temporarily blocked stream client for $videoId: ${client.clientName}")
                }
                blocked
            }

        val botDetectedClients = mutableSetOf<String>()
        var observedPermanentReason: String? = null
        var sawValidationFailure = false
        var sawTransientFailure = false

        for ((index, client) in streamClients.withIndex()) {
            Timber.tag(logTag).v(
                "Trying ${if (client == MAIN_CLIENT) "MAIN_CLIENT" else "fallback client"} ${index + 1}/${streamClients.size}: ${client.clientName}"
            )

            if (client != MAIN_CLIENT && client.loginRequired && !isLoggedIn) {
                Timber.tag(logTag).w("Skipping client ${client.clientName} - requires login but user is not logged in")
                continue
            }

            var ipv4Trial: String? = null
            var trialDone = false
            var resolvedForClient = false

            try {
                while (true) {
                    format = null
                    streamUrl = null
                    streamExpiresInSeconds = null
                    streamPlayerResponse = null

                    val isIpv4Retry = ipv4Trial != null
                    streamPlayerResponse =
                        if (!isIpv4Retry && client == metadataClient) {
                            metadataPlayerResponse
                        } else {
                            Timber.tag(logTag).i(
                                if (isIpv4Retry) {
                                    "Re-fetching player response over IPv4 for client: ${client.clientName}"
                                } else {
                                    "Fetching player response for fallback client: ${client.clientName}"
                                }
                            )
                            val clientPoToken = if (client.useWebPoTokens) resolvePlayerPoToken() else null
                            YouTube.player(videoId, apiPlaylistId, client, signatureTimestamp, clientPoToken)
                                .onFailure { if (it is CancellationException) throw it }
                                .getOrNull()
                        }

                    if (streamPlayerResponse == null) {
                        sawTransientFailure = true
                        break
                    }

                    if (streamPlayerResponse.playabilityStatus.status != "OK") {
                        val status = streamPlayerResponse.playabilityStatus.status
                        val reason = streamPlayerResponse.playabilityStatus.reason.orEmpty()
                        val isBotDetection = isBotDetectionError(reason)
                        Timber.tag(logTag).w(
                            "Player response status not OK: $status, reason: $reason, botDetection: $isBotDetection"
                        )
                        if (isBotDetection) {
                            botDetectedClients.add(client.clientName)
                            val normalizedKey = normalizeStreamClientKey(client.clientName)
                            if (normalizedKey.isNotEmpty()) {
                                failedStreamClientsUntil["${videoId.trim()}:$normalizedKey"] =
                                    System.currentTimeMillis() + FAILED_CLIENT_BACKOFF_MS
                            }
                        } else {
                            permanentPlayabilityReason(status, reason)?.let { perm ->
                                if (observedPermanentReason == null) {
                                    observedPermanentReason = perm
                                }
                            }
                        }
                        break
                    }

                    val isMetered = connectivityManager.isActiveNetworkMetered
                    val baseCandidates =
                        selectAudioFormatCandidates(
                            streamPlayerResponse,
                            audioQuality,
                            isMetered,
                        )

                    if (baseCandidates.isEmpty()) {
                        sawTransientFailure = true
                        break
                    }

                    val candidates = if (pinnedChoice != null) {
                        val pinnedContainer = containerFamily(pinnedChoice.mimeType)
                        baseCandidates.sortedByDescending { candidate ->
                            when {
                                pinnedChoice.itag != null && candidate.itag == pinnedChoice.itag -> 2
                                pinnedContainer != null && containerFamily(candidate.mimeType) == pinnedContainer -> 1
                                else -> 0
                            }
                        }
                    } else {
                        baseCandidates
                    }

                    var selectedFormat: PlayerResponse.StreamingData.Format? = null
                    var selectedUrl: String? = null

                    for (candidate in candidates.asSequence().take(6)) {
                        if (isLoggedIn && expectedDurationMs != null && isLikelyPreview(candidate, expectedDurationMs)) continue
                        val cacheKey = buildCacheKey(videoId, candidate.itag, client.clientName)
                        val cached = if (isIpv4Retry) null else getCachedStreamUrl(cacheKey)
                        val rawUrl =
                            if (cached != null) {
                                cached.url
                            } else {
                                findUrlOrNull(candidate, videoId, client)
                            } ?: continue
                        val candidateUrl = if (client.useWebPoTokens) {
                            appendPoTokenIfMissing(rawUrl, resolveGvsPoToken())
                        } else {
                            rawUrl
                        }
                        selectedFormat = candidate
                        selectedUrl = candidateUrl
                        break
                    }

                    if (selectedFormat == null || selectedUrl == null) {
                        sawTransientFailure = true
                        break
                    }

                    format = selectedFormat
                    streamUrl = selectedUrl
                    streamExpiresInSeconds = streamPlayerResponse.streamingData?.expiresInSeconds

                    if (streamExpiresInSeconds == null) {
                        sawTransientFailure = true
                        streamPlayerResponse = null
                        break
                    }

                    Timber.tag(logTag).i("Format found: ${format.mimeType}, bitrate: ${format.bitrate}")
                    Timber.tag(logTag).v("Stream expires in: $streamExpiresInSeconds seconds")

                    val isPrivatelyOwned = streamPlayerResponse.videoDetails?.musicVideoType ==
                        "MUSIC_VIDEO_TYPE_PRIVATELY_OWNED_TRACK" || isUploadedTrack

                    if (isPrivatelyOwned) {
                        Timber.tag(logTag).d("Skipping validation for privately owned/uploaded track (client: ${client.clientName})")
                        resolvedForClient = true
                        break
                    }

                    val verdict = validateStatus(streamUrl, client.userAgent)
                    val trialEnded = ipv4Trial != null
                    ipv4Trial?.let { trialKey ->
                        when (verdict) {
                            Probe.OK -> YouTubeAddressFamily.endTrial(trialKey, played = true)
                            Probe.REFUSED -> YouTubeAddressFamily.endTrial(trialKey, played = false)
                            Probe.UNREACHABLE -> YouTubeAddressFamily.cancelTrial(trialKey)
                        }
                    }
                    ipv4Trial = null

                    if (verdict == Probe.OK) {
                        Timber.tag(logTag).i("Stream validated successfully with client: ${client.clientName}")
                        resolvedForClient = true
                        break
                    }

                    if (verdict == Probe.REFUSED && !trialEnded && !trialDone) {
                        trialDone = true
                        val trialKey = YouTubeAddressFamily.beginTrial()
                        if (trialKey != null) {
                            ipv4Trial = trialKey
                            removeCachedStreamUrl(buildCacheKey(videoId, format.itag, client.clientName))
                            continue
                        }
                    }

                    sawValidationFailure = true
                    Timber.tag(logTag).w("Stream validation failed ($verdict) with client: ${client.clientName}, trying next fallback")
                    format = null
                    streamUrl = null
                    streamExpiresInSeconds = null
                    streamPlayerResponse = null
                    break
                }
            } finally {
                ipv4Trial?.let { YouTubeAddressFamily.cancelTrial(it) }
            }

            if (resolvedForClient) break
        }

        if (streamPlayerResponse == null) {
            if (botDetectedClients.isNotEmpty()) {
                Timber.tag(logTag).e("Bot detection triggered on clients: $botDetectedClients - all clients failed")
                throw PlaybackException(
                    "Sign in to confirm you're not a bot",
                    null,
                    PlaybackException.ERROR_CODE_REMOTE_ERROR
                )
            }
            if (!sawValidationFailure && !sawTransientFailure && observedPermanentReason != null) {
                rememberUnplayable(videoId, observedPermanentReason!!)
                StreamChoice.forget(videoId)
                Timber.tag(logTag).w("$videoId is permanently unplayable: $observedPermanentReason; memoized for 10m")
                throw PermanentlyUnplayableException(observedPermanentReason!!)
            }
            Timber.tag(logTag).e("Bad stream player response - all clients failed")
            throw Exception("Bad stream player response")
        }

        if (streamPlayerResponse.playabilityStatus.status != "OK") {
            val errorReason = streamPlayerResponse.playabilityStatus.reason
            Timber.tag(logTag).e("Playability status not OK: $errorReason")
            throw PlaybackException(
                errorReason,
                null,
                PlaybackException.ERROR_CODE_REMOTE_ERROR
            )
        }

        if (streamExpiresInSeconds == null) {
            Timber.tag(logTag).e("Missing stream expire time")
            throw Exception("Missing stream expire time")
        }

        if (format == null) {
            Timber.tag(logTag).e("Could not find suitable format for quality: $audioQuality")
            throw Exception("Could not find format for quality: $audioQuality")
        }

        if (streamUrl == null) {
            Timber.tag(logTag).e("Could not find stream url for format: ${format.mimeType}, itag: ${format.itag}")
            throw Exception("Could not find stream url")
        }

        Timber.tag(logTag).i("Successfully obtained playback data with format: ${format.mimeType}, bitrate: ${format.bitrate}")

        val resolvedClientName = streamUrl.toHttpUrlOrNull()?.queryParameter("c")
        putCachedStreamUrl(
            buildCacheKey(videoId, format.itag, resolvedClientName),
            CachedStreamUrl(
                url = streamUrl,
                expiresAtMs = System.currentTimeMillis() + (streamExpiresInSeconds * 1000L),
            ),
        )

        val resolvedAudioConfig = audioConfig ?: streamPlayerResponse.playerConfig?.audioConfig
        recordLoudnessDb(videoId, resolvedAudioConfig?.loudnessDb ?: format.loudnessDb)
        StreamChoice.remember(
            videoId = videoId,
            url = streamUrl,
            mimeType = format.mimeType,
            itag = format.itag,
            clientName = resolvedClientName,
            substituted = false,
        )

        if (!isUploadedTrack) {
            cachedPublicVideoId = videoId
        }

        return PlaybackData(
            resolvedAudioConfig,
            videoDetails,
            playbackTracking,
            format,
            streamUrl,
            streamExpiresInSeconds,
        )
    }

    private fun playbackDataFromExtracted(
        videoId: String,
        extracted: BitChordInnerTubeXBridge.Extracted,
        isUploadedTrack: Boolean,
    ): PlaybackData {
        Timber.tag(logTag).i(
            "InnerTubeX resolved $videoId via ${extracted.profileId} (${extracted.kbps}kbps, ${extracted.mimeType})"
        )
        val httpUrl = extracted.url.toHttpUrlOrNull()
        val itag = httpUrl?.queryParameter("itag")?.toIntOrNull()
            ?: if (extracted.mimeType.contains("mp4", ignoreCase = true)) 140 else 251
        val contentLength = httpUrl?.queryParameter("clen")?.toLongOrNull()
        val expireEpochSec = httpUrl?.queryParameter("expire")?.toLongOrNull()
        val expiresInSeconds = if (expireEpochSec != null) {
            (expireEpochSec - (System.currentTimeMillis() / 1000L)).coerceAtLeast(60L).toInt()
        } else {
            21_600
        }
        val format = PlayerResponse.StreamingData.Format(
            itag = itag,
            url = extracted.url,
            mimeType = extracted.mimeType.ifBlank { "audio/webm; codecs=\"opus\"" },
            bitrate = (extracted.kbps * 1000).coerceAtLeast(0),
            width = null,
            height = null,
            contentLength = contentLength,
            quality = if (extracted.kbps >= 128) "high" else "medium",
            fps = null,
            qualityLabel = null,
            averageBitrate = (extracted.kbps * 1000).coerceAtLeast(0),
            audioQuality = if (extracted.kbps >= 128) "AUDIO_QUALITY_MEDIUM" else "AUDIO_QUALITY_LOW",
            approxDurationMs = null,
            audioSampleRate = null,
            audioChannels = 2,
            loudnessDb = extracted.loudnessDb,
            lastModified = null,
            signatureCipher = null,
            cipher = null,
            audioTrack = null,
        )
        val audioConfig = extracted.loudnessDb?.let {
            PlayerResponse.PlayerConfig.AudioConfig(loudnessDb = it, perceptualLoudnessDb = it)
        }
        recordLoudnessDb(videoId, extracted.loudnessDb)
        StreamChoice.remember(
            videoId = videoId,
            url = extracted.url,
            mimeType = format.mimeType,
            itag = itag,
            clientName = extracted.clientName,
            substituted = false,
        )
        putCachedStreamUrl(
            buildCacheKey(videoId, itag, extracted.clientName),
            CachedStreamUrl(
                url = extracted.url,
                expiresAtMs = System.currentTimeMillis() + (expiresInSeconds * 1000L),
            ),
        )
        if (!isUploadedTrack) {
            cachedPublicVideoId = videoId
        }
        return PlaybackData(
            audioConfig = audioConfig,
            videoDetails = null,
            playbackTracking = null,
            format = format,
            streamUrl = extracted.url,
            streamExpiresInSeconds = expiresInSeconds,
        )
    }

    /**
     * Simple player response intended to use for metadata only.
     */
    suspend fun playerResponseForMetadata(
        videoId: String,
        playlistId: String? = null,
    ): Result<PlayerResponse> {
        Timber.tag(logTag).i("Fetching metadata-only player response for videoId: $videoId using MAIN_CLIENT: ${MAIN_CLIENT.clientName}")
        return YouTube.player(videoId, playlistId, client = MAIN_CLIENT)
            .onSuccess { response ->
                recordLoudnessDb(videoId, response.playerConfig?.audioConfig?.loudnessDb)
                Timber.tag(logTag).d("Successfully fetched metadata")
            }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.tag(logTag).e(it, "Failed to fetch metadata")
            }
    }

    private fun selectAudioFormatCandidates(
        playerResponse: PlayerResponse,
        audioQuality: AudioQuality,
        networkMetered: Boolean,
        avoidCodecs: Set<String> = emptySet(),
    ): List<PlayerResponse.StreamingData.Format> {
        Timber.tag(logTag).i("Finding format with audioQuality: $audioQuality, network metered: $networkMetered")

        val audioFormats =
            playerResponse.streamingData?.adaptiveFormats
                ?.asSequence()
                ?.filter { it.isAudio && it.bitrate > 0 }
                ?.filter { it.url != null || it.signatureCipher != null || it.cipher != null }
                ?.filter { format ->
                    val codec = extractCodec(format.mimeType)?.lowercase(Locale.US)
                    codec == null || codec !in avoidCodecs
                }
                ?.toList()
                .orEmpty()

        if (audioFormats.isEmpty()) return emptyList()

        val effectiveQuality =
            when (audioQuality) {
                AudioQuality.AUTO -> if (networkMetered) AudioQuality.LOW else AudioQuality.HIGH
                else -> audioQuality
            }

        val targetBitrateBps =
            when (effectiveQuality) {
                AudioQuality.LOW -> if (networkMetered) 96_000 else 70_000
                AudioQuality.HIGH -> 256_000
                AudioQuality.AUTO -> null
            }

        val preferHigher =
            compareByDescending<PlayerResponse.StreamingData.Format> { it.url != null }
                .thenByDescending { it.bitrate }
                .thenByDescending { codecRank(extractCodec(it.mimeType)) }
                .thenByDescending { it.audioSampleRate ?: 0 }

        val preferLowerAboveTarget =
            compareByDescending<PlayerResponse.StreamingData.Format> { it.url != null }
                .thenBy { it.bitrate }
                .thenByDescending { codecRank(extractCodec(it.mimeType)) }
                .thenByDescending { it.audioSampleRate ?: 0 }

        val candidates =
            if (targetBitrateBps == null) {
                audioFormats.sortedWith(preferHigher)
            } else {
                val belowOrEqual = audioFormats.filter { it.bitrate <= targetBitrateBps }
                if (belowOrEqual.isNotEmpty()) {
                    belowOrEqual.sortedWith(preferHigher)
                } else {
                    val aboveOrEqual = audioFormats.filter { it.bitrate >= targetBitrateBps }
                    if (aboveOrEqual.isNotEmpty()) aboveOrEqual.sortedWith(preferLowerAboveTarget)
                    else audioFormats.sortedWith(preferHigher)
                }
            }

        return candidates
    }

    private fun extractCodec(mimeType: String): String? {
        val match = Regex("""codecs="([^"]+)"""").find(mimeType) ?: return null
        return match.groupValues.getOrNull(1)?.split(",")?.firstOrNull()?.trim()
    }

    private fun codecRank(codec: String?): Int =
        when {
            codec.isNullOrBlank() -> 0
            codec.contains("opus", ignoreCase = true) -> 3
            codec.contains("mp4a", ignoreCase = true) -> 2
            else -> 1
        }

    private fun isLikelyPreview(
        format: PlayerResponse.StreamingData.Format,
        expectedDurationMs: Long,
    ): Boolean {
        val approx = format.approxDurationMs?.toLongOrNull() ?: return false
        if (expectedDurationMs < 90_000L) return false
        return approx in 1L..(minOf(90_000L, (expectedDurationMs * 9L) / 10L))
    }

    @OptIn(UnstableApi::class)
    private fun validateStatus(
        url: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Probe {
        Timber.tag(logTag).v("Validating stream URL status")
        return try {
            val httpUrl = url.toHttpUrlOrNull()
            val clientParam = httpUrl?.queryParameter("c")?.trim().orEmpty()
            val length = httpUrl?.queryParameter("clen")?.toLongOrNull()
            if (length != null && length <= 0L) {
                Timber.tag(logTag).w("Probe REFUSED: empty clen=$length c=$clientParam")
                return Probe.REFUSED
            }

            // Start past the 1 MiB auth boundary when possible — some clients serve the first
            // megabyte and return 403 for everything after it.
            val initialStart = if (length != null && length > AUTH_BOUNDARY_BYTES + PROBE_READ_BYTES) {
                AUTH_BOUNDARY_BYTES
            } else {
                0L
            }
            val headers = resolveMediaHeaders(url, extraHeaders.takeIf { it.isNotEmpty() })
                .ifEmpty { if (userAgent.isNotBlank()) mapOf("User-Agent" to userAgent) else emptyMap() }

            val initialVerdict = executeProbe(url, clientParam, length, initialStart, headers)
            if (initialVerdict == null && initialStart > 0L) {
                // HTTP 416 past the auth boundary: stale/oversized clen; retry once from byte 0.
                executeProbe(url, clientParam, length, 0L, headers) ?: Probe.REFUSED
            } else {
                initialVerdict ?: Probe.REFUSED
            }
        } catch (e: Exception) {
            Timber.tag(logTag).w(e, "Stream URL validation failed with exception")
            Probe.UNREACHABLE
        }
    }

    /** Returns null only when HTTP 416 occurs so the caller can decide whether to retry from byte 0. */
    @OptIn(UnstableApi::class)
    private fun executeProbe(
        url: String,
        clientParam: String,
        length: Long?,
        start: Long,
        headers: Map<String, String>,
    ): Probe? {
        val window = ChunkedDataSource.rangeBytesFor(url)
        val range = when {
            start == 0L && length != null && window != Long.MAX_VALUE ->
                "bytes=0-${minOf(window, length) - 1}"
            window != Long.MAX_VALUE && length != null && length > start ->
                "bytes=$start-${minOf(start + window, length) - 1}"
            window != Long.MAX_VALUE && start == 0L ->
                "bytes=0-${window - 1}"
            length != null && length > start ->
                "bytes=$start-${length - 1}"
            else -> "bytes=$start-"
        }

        val rangeRequest = Request.Builder()
            .get()
            .apply {
                headers.forEach { (k, v) -> header(k, v) }
            }
            .header("Range", range)
            .url(url)
            .build()

        return currentStreamClient().newCall(rangeRequest).execute().use { response ->
            if (response.code == 416) {
                Timber.tag(logTag).w("Probe HTTP 416 for range=$range c=$clientParam")
                return@use null
            }
            val contentType = response.header("Content-Type")
            val verdict = when {
                response.code in REFUSAL_CODES -> Probe.REFUSED
                response.code !in 200..299 -> Probe.UNREACHABLE
                contentType?.startsWith("audio/", ignoreCase = true) != true -> Probe.REFUSED
                else -> {
                    val source = response.body?.source()
                    val targetBytes = if (length != null && length > start) {
                        minOf(PROBE_READ_BYTES, length - start)
                    } else {
                        PROBE_READ_BYTES
                    }
                    val ok = when {
                        source == null -> false
                        source.request(targetBytes) -> true
                        else -> {
                            // Short clip (<16 KiB): accept clean EOF when non-empty audio arrived
                            // matching any declared Content-Length.
                            val received = source.buffer.size
                            val declaredLen = response.header("Content-Length")?.toLongOrNull()
                            received > 0L && (declaredLen == null || received >= declaredLen)
                        }
                    }
                    if (ok) Probe.OK else Probe.UNREACHABLE
                }
            }
            if (verdict != Probe.OK) {
                Timber.tag(logTag).w(
                    "Probe $verdict: HTTP ${response.code} type=$contentType range=$range c=$clientParam"
                )
            }
            verdict
        }
    }

    private fun permanentPlayabilityReason(status: String?, reason: String?): String? {
        val text = reason?.trim().orEmpty()
        val lower = text.lowercase(Locale.US)
        val upperStatus = status?.trim()?.uppercase(Locale.US).orEmpty()

        return when {
            "age" in lower && "restrict" in lower ->
                if (YouTube.cookie == null) {
                    "This track is age-restricted. Sign in to YouTube to play it."
                } else {
                    "YouTube will not serve this age-restricted track."
                }
            "not available in your country" in lower || "blocked it in your country" in lower ->
                "This track isn't available in your country"
            "private video" in lower || "video is private" in lower ->
                "This track is private"
            "requires payment" in lower || "paid content" in lower ->
                "This track is paid content"
            "music premium" in lower || "members-only" in lower ->
                "This track needs YouTube Music Premium"
            "account" in lower && "terminated" in lower ->
                "The channel behind this track was terminated"
            "copyright" in lower || "has been removed" in lower ->
                text.ifEmpty { "This track is no longer available" }
            upperStatus == "ERROR" && ("unavailable" in lower || "not available" in lower) ->
                text.ifEmpty { "This track is unavailable" }
            else -> null
        }
    }

    private fun getSignatureTimestampOrNull(
        videoId: String
    ): Int? {
        Timber.tag(logTag).i("Getting signature timestamp for videoId: $videoId")
        return NewPipeUtils.getSignatureTimestamp(videoId)
            .onSuccess { Timber.tag(logTag).i("Signature timestamp obtained: $it") }
            .onFailure {
                Timber.tag(logTag).e(it, "Failed to get signature timestamp")
            }
            .getOrNull()
    }

    private fun findUrlOrNull(
        format: PlayerResponse.StreamingData.Format,
        videoId: String,
        client: YouTubeClient? = null,
    ): String? {
        Timber.tag(logTag).i("Finding stream URL for format: ${format.mimeType}, videoId: $videoId")
        var url = NewPipeUtils.getStreamUrl(format, videoId, client)
            .onSuccess { Timber.tag(logTag).i("Stream URL obtained successfully") }
            .onFailure {
                Timber.tag(logTag).e(it, "Failed to get stream URL")
            }
            .getOrNull() ?: return null

        if (client != null) {
            url = StreamClientUtils.patchClientVersion(url, client.clientVersion)
        }

        return url
    }

    private fun containerFamily(mimeType: String): String? {
        val lower = mimeType.lowercase(Locale.US)
        return when {
            "mp4" in lower || "m4a" in lower -> "mp4"
            "webm" in lower || "opus" in lower -> "webm"
            else -> null
        }
    }

    private fun appendPoTokenIfMissing(url: String, poToken: String?): String {
        val token = poToken?.trim()?.takeIf { it.isNotEmpty() } ?: return url
        val parsed = url.toHttpUrlOrNull() ?: return url
        if (parsed.queryParameter("pot") != null) return url
        return parsed.newBuilder().addQueryParameter("pot", token).build().toString()
    }

    private fun buildCacheKey(videoId: String, itag: Int, clientName: String? = null): String {
        val normalizedClient = normalizeStreamClientKey(clientName).ifEmpty { "UNKNOWN" }
        return "$videoId:$itag:$normalizedClient"
    }

    private fun isBotDetectionError(reason: String): Boolean {
        val lower = reason.lowercase(Locale.US)
        return "sign in" in lower ||
                "bot" in lower ||
                "confirm" in lower && "not a" in lower ||
                "verify" in lower && "human" in lower
    }

    fun isBotDetectionException(error: PlaybackException): Boolean {
        val message = error.message.orEmpty()
        if (isBotDetectionError(message)) return true
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (isBotDetectionError(cause.message.orEmpty())) return true
            cause = cause.cause
        }
        return false
    }

    fun forceRefreshForVideo(videoId: String) {
        Timber.tag(logTag).d("Force refreshing caches for videoId: $videoId")
        invalidateCachedStreamUrls(videoId)
        forgetUnplayable(videoId)
        StreamChoice.forget(videoId)
        val prefix = "$videoId:"
        inFlight.entries.forEach { (key, deferred) ->
            if (key.startsWith(prefix) && inFlight.remove(key, deferred)) {
                deferred.cancel()
            }
        }
    }
}
