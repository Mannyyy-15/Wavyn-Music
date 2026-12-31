package iad1tya.echo.music.lyrics

import android.content.Context
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl

object BiniLyricsProvider : LyricsProvider {
    override val name = "BiniLyrics"

    private const val BASE = "https://lyrics-api.binimum.org/"

    data class Hit(
        val trackName: String? = null,
        val artistName: String? = null,
        val albumName: String? = null,
        val duration: Int? = null,
        val isrc: String? = null,
        val timingType: String? = null,
        val lyricsUrl: String? = null,
    )

    override fun isEnabled(context: Context): Boolean = true

    suspend fun identify(
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        isrc: String? = null,
    ): Hit? = identifyResult(title, artist, durationMs, album, isrc).getOrNull()

    private suspend fun identifyResult(
        title: String,
        artist: String,
        durationMs: Long,
        album: String?,
        isrc: String?,
    ): Result<Hit?> {
        val url = BASE.toHttpUrl().newBuilder()
            .apply {
                if (!isrc.isNullOrBlank()) {
                    addQueryParameter("isrc", isrc)
                } else {
                    addQueryParameter("track", title)
                    addQueryParameter("artist", artist)
                    if (!album.isNullOrBlank()) addQueryParameter("album", album)
                    val seconds = durationMs / 1000L
                    if (seconds > 0L) addQueryParameter("duration", seconds.toString())
                }
            }
            .build()

        val body = LyricsHttp.getResult(url.toString()).getOrElse { return Result.failure(it) }
        val root = runCatching { lyricsJson.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.success(null)
        val resultsArray = root["results"] as? JsonArray ?: return Result.success(null)
        val hits = resultsArray.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            Hit(
                trackName = (obj["track_name"] as? JsonPrimitive)?.contentOrNull,
                artistName = (obj["artist_name"] as? JsonPrimitive)?.contentOrNull,
                albumName = (obj["album_name"] as? JsonPrimitive)?.contentOrNull,
                duration = (obj["duration"] as? JsonPrimitive)?.intOrNull,
                isrc = (obj["isrc"] as? JsonPrimitive)?.contentOrNull,
                timingType = (obj["timing_type"] as? JsonPrimitive)?.contentOrNull,
                lyricsUrl = (obj["lyricsUrl"] as? JsonPrimitive)?.contentOrNull,
            )
        }
        if (!isrc.isNullOrBlank()) {
            return Result.success(hits.firstOrNull())
        }
        val durationSeconds = (durationMs / 1000L).toInt()
        val match = LrcRedLyricsProvider.selectBestIsrcHit(
            hits = hits.map {
                LrcRedLyricsProvider.MatchCandidate(
                    isrc = it.isrc,
                    title = it.trackName,
                    artist = it.artistName,
                    durationSeconds = it.duration?.toDouble(),
                )
            },
            title = title,
            artist = artist,
            durationSeconds = durationSeconds,
        ) ?: return Result.success(null)
        return Result.success(hits.firstOrNull { it.isrc == match.isrc })
    }

    internal suspend fun fetchForHit(
        hit: Hit,
        get: suspend (String) -> Result<String> = LyricsHttp::getResult,
    ): Result<String> {
        val url = hit.lyricsUrl?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No lyrics found"))
        val ttml = get(url).getOrElse { return Result.failure(it) }
        return if (parseTtmlLyrics(ttml).isNotEmpty()) {
            Result.success(ttml)
        } else {
            Result.failure(IllegalStateException("No lyrics found"))
        }
    }

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
    ): Result<String> = getLyrics(id, title, artist, duration, album = null, isrc = null)

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        isrc: String?,
    ): Result<String> = getLyrics(id, title, artist, duration, album, isrc, cachedHit = null, get = LyricsHttp::getResult)

    internal suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        isrc: String?,
        cachedHit: Hit?,
        get: suspend (String) -> Result<String>,
        onIsrcResolved: ((String) -> Unit)? = null,
    ): Result<String> {
        if (cachedHit != null) {
            fetchForHit(cachedHit, get).onSuccess { ttml ->
                cachedHit.isrc?.takeIf { it.isNotBlank() }?.let { onIsrcResolved?.invoke(it) }
                return Result.success(ttml)
            }
        }
        val durationMs = LyricsHttp.durationToSeconds(duration).toLong() * 1000L
        val hit = identifyResult(title, artist, durationMs, album, isrc)
            .getOrElse { return Result.failure(it) }
            ?: return Result.failure(IllegalStateException("No lyrics found"))
        hit.isrc?.takeIf { it.isNotBlank() }?.let { onIsrcResolved?.invoke(it) }
        return fetchForHit(hit, get)
    }
}
