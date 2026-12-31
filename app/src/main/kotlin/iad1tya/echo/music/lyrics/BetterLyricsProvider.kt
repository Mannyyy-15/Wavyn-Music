package iad1tya.echo.music.lyrics

import android.content.Context
import com.echo.innertube.CloudflareDnsResolver
import iad1tya.echo.music.constants.EnableBetterLyricsKey
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal object LyricsHttp {
    const val USER_AGENT = "WavynMusic"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(CloudflareDnsResolver)
            .connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    fun durationToSeconds(duration: Int): Int =
        if (duration > 10_000) duration / 1000 else duration

    suspend fun getResult(
        url: String,
        userAgent: String = USER_AGENT,
        accept: String = "application/json",
        httpClient: OkHttpClient = client,
    ): Result<String> = suspendCancellableCoroutine { cont ->
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", accept)
            .build()
        val call = httpClient.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val code = res.code
                    val body = try {
                        res.body?.string()
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resume(Result.failure(e))
                        return
                    }
                    if (!cont.isActive) return
                    when {
                        res.isSuccessful && !body.isNullOrBlank() -> cont.resume(Result.success(body))
                        res.isSuccessful -> cont.resume(Result.failure(IllegalStateException("No lyrics found")))
                        else -> cont.resume(Result.failure(IllegalStateException("HTTP $code")))
                    }
                }
            }
        })
    }
}

private suspend fun fetchBetterLyricsEndpoint(
    endpoint: String,
    title: String,
    artist: String,
    duration: Int,
    album: String?,
): Result<String> {
    val url = endpoint.toHttpUrl().newBuilder()
        .addQueryParameter("s", title)
        .addQueryParameter("a", artist)
        .apply {
            val seconds = LyricsHttp.durationToSeconds(duration)
            if (seconds > 0) addQueryParameter("d", seconds.toString())
            if (!album.isNullOrBlank()) addQueryParameter("al", album)
        }
        .build()

    val rawBody = LyricsHttp.getResult(url.toString()).getOrElse { return Result.failure(it) }
    val payload = extractBetterLyricsPayload(rawBody)
        ?: return Result.failure(IllegalStateException("No lyrics found"))
    if (parseAnyLyrics(payload).isEmpty()) {
        return Result.failure(IllegalStateException("No lyrics found"))
    }
    return Result.success(payload)
}

private fun extractBetterLyricsPayload(body: String): String? {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) return null
    val json = runCatching { lyricsJson.parseToJsonElement(trimmed) }.getOrNull()
    if (json is JsonObject) {
        val extracted = BETTER_LYRICS_KEYS.asSequence()
            .mapNotNull { key -> (json[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } }
            .firstOrNull()
        return extracted ?: trimmed
    }
    return trimmed
}

private val BETTER_LYRICS_KEYS = listOf("ttml", "ttmlContent", "lyrics", "lrc", "data")

object BetterLyricsProvider : LyricsProvider {
    override val name = "BetterLyrics"
    private const val BASE = "https://lyrics-api.boidu.dev/getLyrics"

    override fun isEnabled(context: Context): Boolean =
        context.dataStore[EnableBetterLyricsKey] ?: true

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
    ): Result<String> = fetchBetterLyricsEndpoint(BASE, title, artist, duration, album)
}

object BetterLyricsPortatoProvider : LyricsProvider {
    override val name = "BetterLyrics Portato"
    private const val PORTATO = "https://lyrics-api.boidu.dev/qq/getLyrics"

    override fun isEnabled(context: Context): Boolean =
        context.dataStore[EnableBetterLyricsKey] ?: true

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
    ): Result<String> = fetchBetterLyricsEndpoint(PORTATO, title, artist, duration, album)
}
