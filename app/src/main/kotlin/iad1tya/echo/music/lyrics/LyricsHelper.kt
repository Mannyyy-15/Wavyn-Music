package iad1tya.echo.music.lyrics

import android.content.Context
import android.util.LruCache
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.PreferredLyricsProvider
import iad1tya.echo.music.constants.PreferredLyricsProviderKey
import iad1tya.echo.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import iad1tya.echo.music.extensions.toEnum
import iad1tya.echo.music.lyrics.simpmusic.SimpMusicLyricsProvider
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.utils.NetworkConnectivityObserver
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.reportException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

class LyricsHelper
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val networkConnectivity: NetworkConnectivityObserver,
) {
    private var lyricsProviders =
        listOf(
            BetterLyricsProvider,
            LyricsPlusProvider,
            LrcLibLyricsProvider,
            SimpMusicLyricsProvider,
            KuGouLyricsProvider,
            YouTubeSubtitleLyricsProvider,
            YouTubeLyricsProvider,
        )

    // Rate-limit / error cooldown per provider so a 403/429 or hanging endpoint
    // never stalls lyrics loading for subsequent tracks.
    private val providerCooldownUntilMs = ConcurrentHashMap<String, Long>()

    val preferred =
        context.dataStore.data
            .map {
                it[PreferredLyricsProviderKey].toEnum(PreferredLyricsProvider.LRCLIB)
            }.distinctUntilChanged()
            .map {
                lyricsProviders = when (it) {
                    PreferredLyricsProvider.LRCLIB -> listOf(
                        LrcLibLyricsProvider,
                        SimpMusicLyricsProvider,
                        KuGouLyricsProvider,
                        BetterLyricsProvider,
                        LyricsPlusProvider,
                        YouTubeSubtitleLyricsProvider,
                        YouTubeLyricsProvider,
                    )
                    PreferredLyricsProvider.SIMPMUSIC -> listOf(
                        SimpMusicLyricsProvider,
                        LrcLibLyricsProvider,
                        KuGouLyricsProvider,
                        BetterLyricsProvider,
                        LyricsPlusProvider,
                        YouTubeSubtitleLyricsProvider,
                        YouTubeLyricsProvider,
                    )
                    PreferredLyricsProvider.KUGOU -> listOf(
                        KuGouLyricsProvider,
                        LrcLibLyricsProvider,
                        SimpMusicLyricsProvider,
                        BetterLyricsProvider,
                        LyricsPlusProvider,
                        YouTubeSubtitleLyricsProvider,
                        YouTubeLyricsProvider,
                    )
                    PreferredLyricsProvider.BETTERLYRICS -> listOf(
                        BetterLyricsProvider,
                        LrcLibLyricsProvider,
                        SimpMusicLyricsProvider,
                        KuGouLyricsProvider,
                        LyricsPlusProvider,
                        YouTubeSubtitleLyricsProvider,
                        YouTubeLyricsProvider,
                    )
                    PreferredLyricsProvider.LYRICSPLUS -> listOf(
                        LyricsPlusProvider,
                        BetterLyricsProvider,
                        LrcLibLyricsProvider,
                        SimpMusicLyricsProvider,
                        KuGouLyricsProvider,
                        YouTubeSubtitleLyricsProvider,
                        YouTubeLyricsProvider,
                    )
                }
            }

    private val lyricsCache = LruCache<String, LyricsFetchResult>(MAX_CACHE_SIZE)
    private val allLyricsCache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)
    private var currentLyricsJob: Job? = null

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

    suspend fun getLyrics(mediaMetadata: MediaMetadata): String {
        return getLyricsWithProvider(mediaMetadata).lyrics
    }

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

        val scope = CoroutineScope(SupervisorJob())
        val deferred = scope.async {
            val artists = mediaMetadata.artists.joinToString { it.name }
            for (provider in lyricsProviders) {
                if (!provider.isEnabled(context)) continue
                if (isProviderCoolingDown(provider.name)) {
                    Timber.d("LyricsHelper: skipping ${provider.name} (rate-limit/error cooldown)")
                    continue
                }
                try {
                    val result = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                        provider.getLyrics(
                            mediaMetadata.id,
                            mediaMetadata.title,
                            artists,
                            mediaMetadata.duration,
                        )
                    }
                    if (result == null) {
                        Timber.w("LyricsHelper: ${provider.name} timed out after ${PROVIDER_TIMEOUT_MS}ms; cooling down")
                        providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + TIMEOUT_COOLDOWN_MS
                        continue
                    }
                    result.onSuccess { lyrics ->
                        if (lyrics.isNotBlank()) {
                            val fetched = LyricsFetchResult(lyrics, provider.name)
                            lyricsCache.put(mediaMetadata.id, fetched)
                            return@async fetched
                        }
                    }.onFailure { err ->
                        if (shouldCooldownProvider(err)) {
                            Timber.w("LyricsHelper: ${provider.name} error (${err.message}); cooling down 5m")
                            providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                        } else if (!isExpectedLyricsMiss(err)) {
                            reportException(err)
                        }
                    }
                } catch (e: Exception) {
                    if (shouldCooldownProvider(e)) {
                        providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                    } else if (!isExpectedLyricsMiss(e)) {
                        reportException(e)
                    }
                }
            }
            return@async LyricsFetchResult(LYRICS_NOT_FOUND, "Unknown")
        }

        val lyrics = deferred.await()
        if (lyrics.lyrics != LYRICS_NOT_FOUND) {
            lyricsCache.put(mediaMetadata.id, lyrics)
        }
        scope.cancel()
        return lyrics
    }

    suspend fun getAllLyrics(
        mediaId: String,
        songTitle: String,
        songArtists: String,
        duration: Int,
        callback: (LyricsResult) -> Unit,
    ) {
        currentLyricsJob?.cancel()

        val cacheKey = "$songArtists-$songTitle".replace(" ", "")
        allLyricsCache.get(cacheKey)?.let { results ->
            results.forEach { callback(it) }
            return
        }

        val isNetworkAvailable = try {
            networkConnectivity.isCurrentlyConnected()
        } catch (_: Exception) {
            true
        }

        if (!isNetworkAvailable) {
            return
        }

        val allResult = mutableListOf<LyricsResult>()
        currentLyricsJob = CoroutineScope(SupervisorJob()).launch {
            lyricsProviders.forEach { provider ->
                if (!provider.isEnabled(context) || isProviderCoolingDown(provider.name)) return@forEach
                try {
                    withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                        provider.getAllLyrics(mediaId, songTitle, songArtists, duration) { lyrics ->
                            val result = LyricsResult(provider.name, lyrics)
                            allResult += result
                            callback(result)
                        }
                    }
                } catch (e: Exception) {
                    if (shouldCooldownProvider(e)) {
                        providerCooldownUntilMs[provider.name] = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS
                    } else if (!isExpectedLyricsMiss(e)) {
                        reportException(e)
                    }
                }
            }
            if (allResult.isNotEmpty()) {
                allLyricsCache.put(cacheKey, allResult)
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
        private const val PROVIDER_TIMEOUT_MS = 4_000L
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
