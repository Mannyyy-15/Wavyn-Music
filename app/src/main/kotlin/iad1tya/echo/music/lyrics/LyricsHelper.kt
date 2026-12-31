package iad1tya.echo.music.lyrics

import android.content.Context
import android.util.LruCache
import androidx.datastore.preferences.core.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.LyricsPrioritizeWordSyncKey
import iad1tya.echo.music.constants.LyricsProviderOrderKey
import iad1tya.echo.music.constants.PreferredLyricsProvider
import iad1tya.echo.music.constants.PreferredLyricsProviderKey
import iad1tya.echo.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import iad1tya.echo.music.extensions.toEnum
import iad1tya.echo.music.lyrics.simpmusic.SimpMusicLyricsProvider
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.utils.NetworkConnectivityObserver
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.reportException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

class LyricsHelper
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val networkConnectivity: NetworkConnectivityObserver,
) {
    private val defaultProviders: List<LyricsProvider> = listOf(
        LrcRedLyricsProvider,
        BetterLyricsProvider,
        BetterLyricsPortatoProvider,
        LyricsPlusProvider,
        BiniLyricsProvider,
        UnisonLyricsProvider,
        SimpMusicLyricsProvider,
        LrcLibLyricsProvider,
        KuGouLyricsProvider,
        YouTubeSubtitleLyricsProvider,
        YouTubeLyricsProvider,
        GeniusLyricsProvider,
    )

    private var lyricsProviders: List<LyricsProvider> = defaultProviders

    // Rate-limit / error cooldown per provider so a 403/429 or hanging endpoint
    // never stalls lyrics loading for subsequent tracks.
    private val providerCooldownUntilMs = ConcurrentHashMap<String, Long>()

    // Bounded in-memory LRU cache: videoId -> ISRC (cap 100).
    private val isrcCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(ISRC_CACHE_SIZE, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, String>): Boolean =
                size > ISRC_CACHE_SIZE
        },
    )

    val preferred =
        context.dataStore.data
            .map { prefs ->
                resolveOrderedProviders(prefs)
            }
            .distinctUntilChanged()
            .map { ordered ->
                lyricsProviders = ordered
            }

    private val lyricsCache = LruCache<String, LyricsFetchResult>(MAX_CACHE_SIZE)
    private val allLyricsCache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)
    private var currentLyricsJob: Job? = null

    private fun normalizeProviderKey(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(".", "")
            .replace("_", "")
            .replace("-", "")
            .replace(" ", "")

    private fun resolveOrderedProviders(prefs: Preferences): List<LyricsProvider> {
        val rawOrder = prefs[LyricsProviderOrderKey].orEmpty()
        if (rawOrder.isNotBlank()) {
            val byKey = defaultProviders.associateBy { normalizeProviderKey(it.name) }
            val explicit = rawOrder
                .split(',')
                .mapNotNull { token -> byKey[normalizeProviderKey(token)] }
                .distinct()
            if (explicit.isNotEmpty()) {
                return (explicit + defaultProviders).distinct()
            }
        }

        val preferredEnum = prefs[PreferredLyricsProviderKey].toEnum(PreferredLyricsProvider.LRCLIB)
        val firstProvider: LyricsProvider = when (preferredEnum) {
            PreferredLyricsProvider.LRCLIB -> LrcLibLyricsProvider
            PreferredLyricsProvider.SIMPMUSIC -> SimpMusicLyricsProvider
            PreferredLyricsProvider.KUGOU -> KuGouLyricsProvider
            PreferredLyricsProvider.BETTERLYRICS -> BetterLyricsProvider
            PreferredLyricsProvider.LYRICSPLUS -> LyricsPlusProvider
        }
        return (listOf(firstProvider) + defaultProviders).distinct()
    }

    private fun rememberIsrc(videoId: String, isrc: String?) {
        if (videoId.isBlank() || isrc.isNullOrBlank()) return
        isrcCache[videoId] = isrc.trim().uppercase(Locale.ROOT)
    }

    private fun isProviderCoolingDown(name: String): Boolean {
        val until = providerCooldownUntilMs[name] ?: return false
        if (System.currentTimeMillis() >= until) {
            providerCooldownUntilMs.remove(name)
            return false
        }
        return true
    }

    private fun shouldCooldownProvider(err: Throwable): Boolean {
        val msg = err.message.orEmpty()
        return msg.contains("429") ||
            msg.contains("403") ||
            msg.contains("503") ||
            msg.contains("502") ||
            msg.contains("timeout", ignoreCase = true) ||
            err is java.net.SocketTimeoutException
    }

    private fun isExpectedLyricsMiss(err: Throwable): Boolean {
        val msg = err.message.orEmpty()
        return msg.contains("No lyrics found", ignoreCase = true) ||
            msg.contains("No lyrics candidate", ignoreCase = true) ||
            msg.contains("Lyrics unavailable", ignoreCase = true) ||
            msg.contains("FAILED_PRECONDITION", ignoreCase = true) ||
            msg.contains("failedPrecondition", ignoreCase = true) ||
            msg.contains("get_transcript", ignoreCase = true) ||
            msg.contains("404") ||
            msg.contains("Not found", ignoreCase = true)
    }

    private data class ScoredCandidate(
        val provider: LyricsProvider,
        val lyrics: String,
        val tier: SyncTier,
    )

    private class SharedDocuments(private val scope: CoroutineScope) {
        private val inFlight = ConcurrentHashMap<String, Deferred<Result<String>>>()

        suspend fun get(url: String): Result<String> =
            inFlight.computeIfAbsent(url) {
                scope.async(Dispatchers.IO) { LyricsHttp.getResult(url) }
            }.await()

        fun cancel() {
            inFlight.values.forEach { it.cancel() }
        }
    }

    suspend fun getLyrics(mediaMetadata: MediaMetadata): String =
        getLyricsWithProvider(mediaMetadata).lyrics

    suspend fun getLyricsWithProvider(mediaMetadata: MediaMetadata): LyricsFetchResult {
        currentLyricsJob?.cancel()

        val cached = lyricsCache.get(mediaMetadata.id)
        if (cached != null && cached.lyrics != LYRICS_NOT_FOUND) {
            return cached
        }

        val isNetworkAvailable = try {
            networkConnectivity.isCurrentlyConnected()
        } catch (_: Exception) {
            true
        }
        if (!isNetworkAvailable) {
            return LyricsFetchResult(LYRICS_NOT_FOUND, "Unknown")
        }

        val prefs = context.dataStore.data.first()
        val orderedProviders = resolveOrderedProviders(prefs)
        lyricsProviders = orderedProviders
        val prioritizeWordSync = prefs[LyricsPrioritizeWordSyncKey] ?: true

        val activeProviders = orderedProviders.filter { provider ->
            if (!provider.isEnabled(context)) return@filter false
            if (isProviderCoolingDown(provider.name)) {
                Timber.d("LyricsHelper: skipping ${provider.name} (rate-limit/error cooldown)")
                return@filter false
            }
            true
        }
        if (activeProviders.isEmpty()) {
            return LyricsFetchResult(LYRICS_NOT_FOUND, "Unknown")
        }

        val rawArtists = mediaMetadata.artists.joinToString { it.name }
        val searchTitle = mediaMetadata.title.forLyricsSearch()
        val searchArtist = rawArtists.artistForLyricsSearch()
        val album = mediaMetadata.album?.title?.takeIf { it.isNotBlank() }
        val durationSeconds = LyricsHttp.durationToSeconds(mediaMetadata.duration)
        val durationMs = durationSeconds.toLong() * 1000L

        val fetched = fetchConcurrently(
            videoId = mediaMetadata.id,
            searchTitle = searchTitle,
            searchArtist = searchArtist,
            album = album,
            durationSeconds = durationSeconds,
            durationMs = durationMs,
            activeProviders = activeProviders,
            prioritizeWordSync = prioritizeWordSync,
        )

        if (fetched.lyrics != LYRICS_NOT_FOUND) {
            lyricsCache.put(mediaMetadata.id, fetched)
        }
        return fetched
    }

    private suspend fun fetchConcurrently(
        videoId: String,
        searchTitle: String,
        searchArtist: String,
        album: String?,
        durationSeconds: Int,
        durationMs: Long,
        activeProviders: List<LyricsProvider>,
        prioritizeWordSync: Boolean,
    ): LyricsFetchResult = coroutineScope {
        val knownIsrc = isrcCache[videoId]
        val biniHit = if (knownIsrc == null && BiniLyricsProvider in activeProviders) {
            withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) {
                runCatching {
                    BiniLyricsProvider.identify(searchTitle, searchArtist, durationMs, album)
                }.getOrNull()
            }?.also { rememberIsrc(videoId, it.isrc) }
        } else {
            null
        }
        val recordingIsrc = knownIsrc ?: biniHit?.isrc?.takeIf { it.isNotBlank() }
        val documents = SharedDocuments(this)

        val racing: List<Pair<LyricsProvider, Deferred<ScoredCandidate?>>> = activeProviders.map { provider ->
            val startMode = if (provider === GeniusLyricsProvider) {
                CoroutineStart.LAZY
            } else {
                CoroutineStart.DEFAULT
            }
            provider to async(Dispatchers.IO, start = startMode) {
                invokeProviderSafely(
                    provider = provider,
                    videoId = videoId,
                    searchTitle = searchTitle,
                    searchArtist = searchArtist,
                    durationSeconds = durationSeconds,
                    album = album,
                    isrc = recordingIsrc,
                    biniHit = biniHit,
                    documents = documents,
                )?.let { lyrics ->
                    val tier = detectSyncTier(lyrics)
                    if (tier == SyncTier.NONE) null else ScoredCandidate(provider, lyrics, tier)
                }
            }
        }

        val winner = try {
            pick(racing, prioritizeWordSync)
        } finally {
            racing.forEach { it.second.cancel() }
            documents.cancel()
        }

        if (winner != null) {
            LyricsFetchResult(winner.lyrics, winner.provider.name)
        } else {
            LyricsFetchResult(LYRICS_NOT_FOUND, "Unknown")
        }
    }

    /**
     * Picks the winning candidate in priority order:
     *  - Word-synced wins immediately.
     *  - Line-synced wins immediately when [prioritizeWordSync] is false, else is kept as fallback.
     *  - Plain never shadows synced.
     *  - Genius is skipped completely if anything else already succeeded.
     */
    private suspend fun pick(
        racing: List<Pair<LyricsProvider, Deferred<ScoredCandidate?>>>,
        prioritizeWordSync: Boolean,
    ): ScoredCandidate? {
        var lineSynced: ScoredCandidate? = null
        var plain: ScoredCandidate? = null

        for ((provider, deferred) in racing) {
            if ((lineSynced ?: plain) != null && provider === GeniusLyricsProvider) continue
            val candidate = try {
                deferred.await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: continue

            when (candidate.tier) {
                SyncTier.WORD -> return candidate
                SyncTier.LINE -> {
                    if (!prioritizeWordSync) return candidate
                    if (lineSynced == null) lineSynced = candidate
                }
                SyncTier.PLAIN -> {
                    if (plain == null) plain = candidate
                }
                SyncTier.NONE -> Unit
            }
        }
        return lineSynced ?: plain
    }

    private suspend fun invokeProviderSafely(
        provider: LyricsProvider,
        videoId: String,
        searchTitle: String,
        searchArtist: String,
        durationSeconds: Int,
        album: String?,
        isrc: String?,
        biniHit: BiniLyricsProvider.Hit?,
        documents: SharedDocuments,
    ): String? {
        val timeoutMs = if (provider === GeniusLyricsProvider) GENIUS_TIMEOUT_MS else PROVIDER_TIMEOUT_MS
        return try {
            val result = withTimeoutOrNull(timeoutMs) {
                when (provider) {
                    LrcRedLyricsProvider -> LrcRedLyricsProvider.getLyrics(
                        id = videoId,
                        title = searchTitle,
                        artist = searchArtist,
                        duration = durationSeconds,
                        album = album,
                        isrc = isrc,
                        get = documents::get,
                    )
                    BiniLyricsProvider -> BiniLyricsProvider.getLyrics(
                        id = videoId,
                        title = searchTitle,
                        artist = searchArtist,
                        duration = durationSeconds,
                        album = album,
                        isrc = isrc,
                        cachedHit = biniHit,
                        get = documents::get,
                        onIsrcResolved = { resolved -> rememberIsrc(videoId, resolved) },
                    )
                    else -> provider.getLyrics(
                        id = videoId,
                        title = searchTitle,
                        artist = searchArtist,
                        duration = durationSeconds,
                        album = album,
                        isrc = isrc,
                    )
                }
            }
            if (result == null) {
                Timber.w("LyricsHelper: ${provider.name} timed out after ${timeoutMs}ms; cooling down")
                providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + TIMEOUT_COOLDOWN_MS
                return null
            }
            result.getOrElse { err ->
                if (err is CancellationException) throw err
                if (shouldCooldownProvider(err)) {
                    Timber.w("LyricsHelper: ${provider.name} error (${err.message}); cooling down 5m")
                    providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                } else if (!isExpectedLyricsMiss(err)) {
                    reportException(err)
                }
                null
            }?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (shouldCooldownProvider(e)) {
                providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
            } else if (!isExpectedLyricsMiss(e)) {
                reportException(e)
            }
            null
        }
    }

    suspend fun getAllLyrics(
        mediaId: String,
        songTitle: String,
        songArtists: String,
        duration: Int,
        callback: (LyricsResult) -> Unit,
    ) {
        currentLyricsJob?.cancel()

        val searchTitle = songTitle.forLyricsSearch()
        val searchArtist = songArtists.artistForLyricsSearch()
        val durationSeconds = LyricsHttp.durationToSeconds(duration)
        val durationMs = durationSeconds.toLong() * 1000L

        val cacheKey = "$searchArtist-$searchTitle".replace(" ", "")
        allLyricsCache.get(cacheKey)?.let { results ->
            results.forEach { callback(it) }
            return
        }

        val isNetworkAvailable = try {
            networkConnectivity.isCurrentlyConnected()
        } catch (_: Exception) {
            true
        }
        if (!isNetworkAvailable) return

        val prefs = context.dataStore.data.first()
        val orderedProviders = resolveOrderedProviders(prefs)
        lyricsProviders = orderedProviders
        val activeProviders = orderedProviders.filter { it.isEnabled(context) && !isProviderCoolingDown(it.name) }
        if (activeProviders.isEmpty()) return

        val allResult = mutableListOf<LyricsResult>()
        currentLyricsJob = CoroutineScope(SupervisorJob()).launch {
            coroutineScope {
                val knownIsrc = isrcCache[mediaId]
                val biniHit = if (knownIsrc == null && BiniLyricsProvider in activeProviders) {
                    withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) {
                        runCatching {
                            BiniLyricsProvider.identify(searchTitle, searchArtist, durationMs, null)
                        }.getOrNull()
                    }?.also { rememberIsrc(mediaId, it.isrc) }
                } else {
                    null
                }
                val recordingIsrc = knownIsrc ?: biniHit?.isrc?.takeIf { it.isNotBlank() }
                val documents = SharedDocuments(this)

                try {
                    val jobs = activeProviders.map { provider ->
                        launch(Dispatchers.IO) {
                            val timeoutMs = if (provider === GeniusLyricsProvider) GENIUS_TIMEOUT_MS else PROVIDER_TIMEOUT_MS
                            try {
                                when (provider) {
                                    LrcRedLyricsProvider, BiniLyricsProvider -> {
                                        val found = invokeProviderSafely(
                                            provider = provider,
                                            videoId = mediaId,
                                            searchTitle = searchTitle,
                                            searchArtist = searchArtist,
                                            durationSeconds = durationSeconds,
                                            album = null,
                                            isrc = recordingIsrc,
                                            biniHit = biniHit,
                                            documents = documents,
                                        )
                                        if (!found.isNullOrBlank()) {
                                            val result = LyricsResult(provider.name, found)
                                            synchronized(allResult) {
                                                allResult += result
                                            }
                                            callback(result)
                                        }
                                    }
                                    else -> {
                                        withTimeoutOrNull(timeoutMs) {
                                            provider.getAllLyrics(
                                                id = mediaId,
                                                title = searchTitle,
                                                artist = searchArtist,
                                                duration = durationSeconds,
                                                album = null,
                                                isrc = recordingIsrc,
                                            ) { lyrics ->
                                                if (lyrics.isNotBlank()) {
                                                    val result = LyricsResult(provider.name, lyrics)
                                                    synchronized(allResult) {
                                                        allResult += result
                                                    }
                                                    callback(result)
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (shouldCooldownProvider(e)) {
                                    providerCooldownUntilMs[provider.name] =
                                        System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                                } else if (!isExpectedLyricsMiss(e)) {
                                    reportException(e)
                                }
                            }
                        }
                    }
                    jobs.forEach { it.join() }
                } finally {
                    documents.cancel()
                }
            }
            val snapshot = synchronized(allResult) { allResult.toList() }
            if (snapshot.isNotEmpty()) {
                allLyricsCache.put(cacheKey, snapshot)
            }
        }

        currentLyricsJob?.join()
    }

    fun cancelCurrentLyricsJob() {
        currentLyricsJob?.cancel()
        currentLyricsJob = null
    }

    companion object {
        private const val MAX_CACHE_SIZE = 40
        private const val ISRC_CACHE_SIZE = 100
        private const val IDENTIFY_TIMEOUT_MS = 2_500L
        private const val PROVIDER_TIMEOUT_MS = 4_000L
        private const val GENIUS_TIMEOUT_MS = 9_000L
        private const val RATE_LIMIT_COOLDOWN_MS = 5 * 60_000L
        private const val TIMEOUT_COOLDOWN_MS = 2 * 60_000L
    }
}

data class LyricsResult(
    val providerName: String,
    val lyrics: String,
)

data class LyricsFetchResult(
    val lyrics: String,
    val providerName: String,
)
