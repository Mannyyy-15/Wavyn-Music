package iad1tya.echo.music.lyrics.simpmusic

import android.content.Context
import com.echo.innertube.CloudflareDnsResolver
import iad1tya.echo.music.constants.EnableSimpMusicKey
import iad1tya.echo.music.lyrics.LyricsHttp
import iad1tya.echo.music.lyrics.LyricsProvider
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import timber.log.Timber
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object SimpMusicLyricsProvider : LyricsProvider {
    override val name = "SimpMusic"

    private const val BASE_URL = "https://api-lyrics.simpmusic.org/"
    private const val DURATION_TOLERANCE_SECONDS = 10

    private val service: SimpMusicService by lazy {
        val client = OkHttpClient.Builder()
            .dns(CloudflareDnsResolver)
            .connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SimpMusicService::class.java)
    }

    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableSimpMusicKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
    ): Result<String> {
        val targetSeconds = LyricsHttp.durationToSeconds(duration)
        return try {
            // 1. Direct lookup by exact YouTube videoId first (cannot fetch wrong edit).
            if (id.isNotBlank()) {
                val direct = try {
                    extractBestLyrics(service.getLyrics(id).data, targetSeconds)
                } catch (e: HttpException) {
                    if (e.code() == 403 || e.code() == 429 || e.code() == 502 || e.code() == 503) {
                        return Result.failure(e)
                    }
                    null
                }
                if (direct != null) {
                    Timber.d("SimpMusic: Direct v1/$id hit")
                    return Result.success(direct)
                }
            }

            // 2. Fall back to search when direct videoId lookup 404s or returns empty.
            Timber.d("SimpMusic: Falling back to search for $title by $artist")
            val searchResponse = service.search("$title $artist".trim(), limit = 5)
            val candidates = searchResponse.data.orEmpty()
            if (candidates.isEmpty()) {
                return Result.failure(IllegalStateException("No lyrics found"))
            }

            val bestMatch = selectBestCandidate(candidates, targetSeconds)
                ?: return Result.failure(IllegalStateException("No lyrics found"))
            val lyricsResponse = service.getLyrics(bestMatch.videoId)
            val lyrics = extractBestLyrics(lyricsResponse.data, targetSeconds)
                ?: return Result.failure(IllegalStateException("No lyrics found"))

            Timber.d("SimpMusic: Successfully fetched lyrics via search (${bestMatch.videoId})")
            Result.success(lyrics)
        } catch (e: Exception) {
            Timber.w(e, "SimpMusic: Error fetching lyrics")
            Result.failure(e)
        }
    }

    private fun selectBestCandidate(
        items: List<SimpMusicLyricItem>,
        targetSeconds: Int,
    ): SimpMusicLyricItem? {
        if (targetSeconds <= 0 || items.none { (it.durationSeconds ?: 0) > 0 }) {
            return items.firstOrNull()
        }
        return items
            .filter { item ->
                val d = item.durationSeconds ?: 0
                d <= 0 || abs(d - targetSeconds) <= DURATION_TOLERANCE_SECONDS
            }
            .minByOrNull { item -> abs((item.durationSeconds ?: targetSeconds) - targetSeconds) }
    }

    /**
     * Prefers `richSyncLyrics` (word-level A2 LRC, HTML-entity decoded during parse)
     * over `syncedLyrics` over `plainLyric`.
     */
    private fun extractBestLyrics(
        items: List<SimpMusicLyricItem>?,
        targetSeconds: Int,
    ): String? {
        val list = items.orEmpty()
        if (list.isEmpty()) return null
        val track = selectBestCandidate(list, targetSeconds) ?: return null
        return track.richSyncLyrics?.takeIf { it.isNotBlank() }
            ?: track.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: track.plainLyric?.takeIf { it.isNotBlank() }
    }
}
