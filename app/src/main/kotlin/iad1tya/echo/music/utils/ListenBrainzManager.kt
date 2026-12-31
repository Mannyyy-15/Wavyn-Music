package iad1tya.echo.music.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ListenBrainzHttpException(
    val statusCode: Int,
    message: String,
) : IOException(message)

/**
 * Standalone OkHttp client for ListenBrainz token validation and scrobbling.
 * Pure JVM friendly (no Android framework dependencies).
 */
object ListenBrainzManager {

    private const val SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"
    private const val VALIDATE_URL = "https://api.listenbrainz.org/1/validate-token"
    private const val MEDIA_PLAYER_NAME = "Wavyn Music"
    private const val MIN_LISTEN_TIMESTAMP_SEC = 1_033_430_400L

    /** Sentinel returned when a request never receives an HTTP status (timeout, DNS, offline). */
    const val HTTP_TRANSPORT_FAILURE = -1

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }
    private val primaryArtistSeparator = Regex("""\s*,\s*|\s+&\s+|\s+＆\s+""")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxySelector(ProxyRouter.selector)
            .proxyAuthenticator { _, response ->
                if (response.request.header("Proxy-Authorization") != null) {
                    null
                } else {
                    ProxyRouter.basicProxyAuthHeader()?.let { header ->
                        response.request.newBuilder()
                            .header("Proxy-Authorization", header)
                            .build()
                    }
                }
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Returns the first credited artist for services that expect a single artist string,
     * while preserving band names without separators such as "AC/DC".
     */
    fun primaryArtist(raw: String): String =
        raw.split(primaryArtistSeparator, limit = 2)
            .firstOrNull()
            ?.trim()
            ?.ifBlank { raw.trim() }
            ?: raw.trim()

    suspend fun validateToken(token: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return@withContext Result.failure(ListenBrainzHttpException(401, "Token is empty"))
        }
        try {
            val request = Request.Builder()
                .url(VALIDATE_URL)
                .get()
                .addHeader("Authorization", "Token $cleanToken")
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        ListenBrainzHttpException(
                            response.code,
                            "Token validation failed (HTTP ${response.code})",
                        ),
                    )
                }
                val root = runCatching { json.parseToJsonElement(bodyText).jsonObject }.getOrNull()
                    ?: return@withContext Result.failure(
                        IOException("Unexpected ListenBrainz response"),
                    )
                val valid = root["valid"]?.jsonPrimitive?.booleanOrNull == true
                val username = root["user_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (!valid || username.isEmpty()) {
                    return@withContext Result.failure(
                        ListenBrainzHttpException(401, "ListenBrainz token is invalid"),
                    )
                }
                Result.success(username)
            }
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "ListenBrainz validation error", e))
        }
    }

    suspend fun submitPlayingNow(
        token: String,
        artist: String,
        track: String,
        album: String? = null,
        durationMs: Long? = null,
        positionMs: Long? = null,
        primaryArtistOnly: Boolean = false,
    ): Result<Int> {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty() || artist.isBlank() || track.isBlank()) {
            return Result.failure(ListenBrainzHttpException(400, "Missing token, artist, or track"))
        }
        val payload = buildPlayingNowPayload(
            artist = if (primaryArtistOnly) primaryArtist(artist) else artist.trim(),
            track = track.trim(),
            album = album,
            durationMs = durationMs,
            positionMs = positionMs,
        )
        val code = postJson(cleanToken, payload)
        return codeToResult(code, "playing_now")
    }

    suspend fun submitListen(
        token: String,
        artist: String,
        track: String,
        album: String? = null,
        durationMs: Long? = null,
        listenedAtSec: Long = System.currentTimeMillis() / 1000L,
        startMs: Long? = null,
        endMs: Long? = null,
        primaryArtistOnly: Boolean = false,
    ): Result<Int> {
        val code = submitListenStatus(
            token = token,
            artist = artist,
            track = track,
            album = album,
            durationMs = durationMs,
            listenedAtSec = listenedAtSec,
            startMs = startMs,
            endMs = endMs,
            primaryArtistOnly = primaryArtistOnly,
        )
        return codeToResult(code, "single listen")
    }

    suspend fun submitListenStatus(
        token: String,
        artist: String,
        track: String,
        album: String? = null,
        durationMs: Long? = null,
        listenedAtSec: Long = System.currentTimeMillis() / 1000L,
        startMs: Long? = null,
        endMs: Long? = null,
        primaryArtistOnly: Boolean = false,
    ): Int {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return 401
        if (artist.isBlank() || track.isBlank()) return 400
        val payload = buildSingleListenPayload(
            artist = if (primaryArtistOnly) primaryArtist(artist) else artist.trim(),
            track = track.trim(),
            album = album,
            durationMs = durationMs,
            listenedAtSec = listenedAtSec,
            startMs = startMs,
            endMs = endMs,
        )
        return postJson(cleanToken, payload)
    }

    fun buildPlayingNowPayload(
        artist: String,
        track: String,
        album: String? = null,
        durationMs: Long? = null,
        positionMs: Long? = null,
    ): String {
        val metadata = buildTrackMetadata(
            artist = artist,
            track = track,
            album = album,
            durationMs = durationMs,
            positionMs = positionMs,
            startMs = null,
            endMs = null,
        )
        return buildJsonObject {
            put("listen_type", "playing_now")
            put("payload", buildJsonArray {
                add(buildJsonObject {
                    put("track_metadata", metadata)
                })
            })
        }.toString()
    }

    fun buildSingleListenPayload(
        artist: String,
        track: String,
        album: String? = null,
        durationMs: Long? = null,
        listenedAtSec: Long = System.currentTimeMillis() / 1000L,
        startMs: Long? = null,
        endMs: Long? = null,
    ): String {
        val clampedTimestamp = if (listenedAtSec >= MIN_LISTEN_TIMESTAMP_SEC) {
            listenedAtSec
        } else {
            System.currentTimeMillis() / 1000L
        }
        val metadata = buildTrackMetadata(
            artist = artist,
            track = track,
            album = album,
            durationMs = durationMs,
            positionMs = null,
            startMs = startMs,
            endMs = endMs,
        )
        return buildJsonObject {
            put("listen_type", "single")
            put("payload", buildJsonArray {
                add(buildJsonObject {
                    put("listened_at", clampedTimestamp)
                    put("track_metadata", metadata)
                })
            })
        }.toString()
    }

    private fun buildTrackMetadata(
        artist: String,
        track: String,
        album: String?,
        durationMs: Long?,
        positionMs: Long?,
        startMs: Long?,
        endMs: Long?,
    ) = buildJsonObject {
        put("artist_name", artist)
        put("track_name", track)
        album?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put("release_name", it)
        }
        put("additional_info", buildJsonObject {
            put("media_player", MEDIA_PLAYER_NAME)
            put("submission_client", MEDIA_PLAYER_NAME)
            durationMs?.takeIf { it > 0L }?.let { put("duration_ms", it) }
            positionMs?.takeIf { it >= 0L }?.let { put("position_ms", it) }
            startMs?.takeIf { it > 0L }?.let { put("start_ms", it) }
            endMs?.takeIf { it > 0L }?.let { put("end_ms", it) }
        })
    }

    private suspend fun postJson(token: String, bodyJson: String): Int =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(SUBMIT_URL)
                    .post(bodyJson.toRequestBody(jsonMediaType))
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Authorization", "Token $token")
                    .build()

                client.newCall(request).execute().use { response ->
                    response.code
                }
            } catch (_: Exception) {
                HTTP_TRANSPORT_FAILURE
            }
        }

    private fun codeToResult(code: Int, label: String): Result<Int> =
        when {
            code in 200..299 -> Result.success(code)
            code == HTTP_TRANSPORT_FAILURE -> Result.failure(
                ListenBrainzHttpException(code, "ListenBrainz $label request failed (network)"),
            )
            else -> Result.failure(
                ListenBrainzHttpException(code, "ListenBrainz $label rejected (HTTP $code)"),
            )
        }
}
