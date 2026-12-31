package iad1tya.echo.music.lyrics

import android.content.Context
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl

object UnisonLyricsProvider : LyricsProvider {
    override val name = "Unison"

    private const val BASE = "https://unison.boidu.dev/lyrics"

    override fun isEnabled(context: Context): Boolean = true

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
    ): Result<String> {
        val url = BASE.toHttpUrl().newBuilder()
            .addQueryParameter("song", title)
            .addQueryParameter("artist", artist)
            .apply {
                if (!album.isNullOrBlank()) addQueryParameter("album", album)
                val seconds = LyricsHttp.durationToSeconds(duration)
                if (seconds > 0) addQueryParameter("duration", seconds.toString())
            }
            .build()

        val body = LyricsHttp.getResult(url.toString()).getOrElse { return Result.failure(it) }
        val root = runCatching { lyricsJson.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.failure(IllegalStateException("No lyrics found"))
        val success = (root["success"] as? JsonPrimitive)?.booleanOrNull == true
        if (!success) return Result.failure(IllegalStateException("No lyrics found"))
        val data = root["data"] as? JsonObject
            ?: return Result.failure(IllegalStateException("No lyrics found"))
        val lyrics = (data["lyrics"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No lyrics found"))

        // Preserve raw TTML / Enhanced LRC / standard LRC / plain text verbatim for parseAnyLyrics.
        return if (parseAnyLyrics(lyrics).isNotEmpty()) {
            Result.success(lyrics)
        } else {
            Result.failure(IllegalStateException("No lyrics found"))
        }
    }
}
