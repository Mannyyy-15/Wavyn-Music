package iad1tya.echo.music.lyrics

import android.content.Context
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

object LrcRedLyricsProvider : LyricsProvider {
    override val name = "lrc.red"

    private const val BASE = "https://lrc.red/"
    private const val DURATION_TOLERANCE_SECONDS = 3.0
    private val ISRC_REGEX = Regex("""[A-Z]{2}[A-Z0-9]{3}\d{7}""")

    private val BRACKETED_REGEX = Regex("""[(\[][^)\]]*[)\]]""")
    private val COMBINING_MARKS_REGEX = Regex("""\p{Mn}+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val ARTIST_SEPARATORS_REGEX = Regex(
        """\s*(?:,|&|;|/|\s+and\s+|\s+x\s+|\s+with\s+|\s+feat\.?\s+|\s+ft\.?\s+)\s*""",
        RegexOption.IGNORE_CASE,
    )

    private val VERSION_WORDS = setOf(
        "live", "remix", "remixed", "mix", "acoustic", "unplugged", "instrumental",
        "karaoke", "cappella", "acapella", "demo", "edit", "version", "cover",
        "sped", "slowed", "reverb", "nightcore", "lofi", "orchestral", "extended",
    )

    internal data class MatchCandidate(
        val isrc: String?,
        val title: String?,
        val artist: String?,
        val durationSeconds: Double?,
    )

    override fun isEnabled(context: Context): Boolean = true

    fun documentUrl(isrc: String): String? =
        isrc.trim()
            .uppercase(Locale.ROOT)
            .takeIf { ISRC_REGEX.matches(it) }
            ?.let { "${BASE}s/$it.ttml" }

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
    ): Result<String> = getLyrics(id, title, artist, duration, album, isrc, LyricsHttp::getResult)

    internal suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        isrc: String?,
        get: suspend (String) -> Result<String>,
    ): Result<String> {
        var lastError: Throwable? = null
        val knownUrl = isrc?.let(::documentUrl)
        if (knownUrl != null) {
            fetchTtml(knownUrl, get)
                .onSuccess { return Result.success(it) }
                .onFailure { lastError = it }
        }

        val searchResult = searchBestHit(title, artist, LyricsHttp.durationToSeconds(duration))
        val candidate = searchResult.getOrElse { err ->
            if (lastError == null || isThrottleOrTimeout(err)) lastError = err
            null
        }
        val foundUrl = candidate?.isrc?.let(::documentUrl)?.takeIf { it != knownUrl }
        if (foundUrl != null) {
            fetchTtml(foundUrl, get)
                .onSuccess { return Result.success(it) }
                .onFailure { lastError = it }
        }

        return Result.failure(lastError ?: IllegalStateException("No lyrics found"))
    }

    private suspend fun fetchTtml(
        url: String,
        get: suspend (String) -> Result<String>,
    ): Result<String> {
        val body = get(url).getOrElse { return Result.failure(it) }
        return if (parseTtmlLyrics(body).isNotEmpty()) {
            Result.success(body)
        } else {
            Result.failure(IllegalStateException("No lyrics found"))
        }
    }

    private suspend fun searchBestHit(
        title: String,
        artist: String,
        durationSeconds: Int,
    ): Result<MatchCandidate?> {
        val query = "$title $artist".trim()
        if (query.isEmpty()) return Result.success(null)
        val url = "${BASE}search.json".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .build()
        val body = LyricsHttp.getResult(url.toString()).getOrElse { return Result.failure(it) }
        val root = runCatching { lyricsJson.parseToJsonElement(body) as? JsonObject }.getOrNull()
            ?: return Result.success(null)
        val hitsArray = root["hits"] as? JsonArray ?: return Result.success(null)
        val candidates = hitsArray.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            MatchCandidate(
                isrc = (obj["isrc"] as? JsonPrimitive)?.contentOrNull,
                title = (obj["title"] as? JsonPrimitive)?.contentOrNull,
                artist = (obj["artist"] as? JsonPrimitive)?.contentOrNull,
                durationSeconds = (obj["duration"] as? JsonPrimitive)?.doubleOrNull,
            )
        }
        return Result.success(selectBestIsrcHit(candidates, title, artist, durationSeconds))
    }

    /**
     * Strict recording match shared with [BiniLyricsProvider]:
     *  - core title (outside brackets and before " - ") matches exactly;
     *  - recording version words (live/remix/acoustic/...) match identically;
     *  - at least one credited artist is shared (when target artist is known);
     *  - duration delta is <= 3.0s when both sides report duration.
     */
    internal fun selectBestIsrcHit(
        hits: List<MatchCandidate>,
        title: String,
        artist: String,
        durationSeconds: Int,
    ): MatchCandidate? {
        val wantedTitle = coreOf(title)
        val wantedVersion = versionOf(title)
        val wantedArtists = artistsOf(artist)
        val targetSeconds = durationSeconds.toDouble()

        fun distance(hit: MatchCandidate): Double =
            if (durationSeconds > 0 && hit.durationSeconds != null && hit.durationSeconds > 0.0) {
                abs(hit.durationSeconds - targetSeconds)
            } else {
                0.0
            }

        return hits
            .filter { hit ->
                val name = hit.title ?: return@filter false
                hit.isrc?.let(::documentUrl) != null &&
                    coreOf(name) == wantedTitle &&
                    versionOf(name) == wantedVersion &&
                    (wantedArtists.isEmpty() || artistsOf(hit.artist.orEmpty()).any { it in wantedArtists }) &&
                    distance(hit) <= DURATION_TOLERANCE_SECONDS
            }
            .minByOrNull(::distance)
    }

    private fun coreOf(title: String): String =
        normalizeToken(title.replace(BRACKETED_REGEX, " ").substringBefore(" - "))
            .ifEmpty { normalizeToken(title) }

    private fun versionOf(title: String): Set<String> {
        val extras = BRACKETED_REGEX.findAll(title).joinToString(" ") { it.value } +
            " " + title.substringAfter(" - ", "")
        return normalizeToken(extras).split(' ').filter { it in VERSION_WORDS }.toSet()
    }

    private fun artistsOf(artist: String): Set<String> =
        artist.split(ARTIST_SEPARATORS_REGEX).map(::normalizeToken).filter { it.isNotEmpty() }.toSet()

    private fun normalizeToken(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(COMBINING_MARKS_REGEX, "")
            .lowercase(Locale.ROOT)
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private fun isThrottleOrTimeout(err: Throwable): Boolean {
        val msg = err.message.orEmpty()
        return msg.contains("429") ||
            msg.contains("403") ||
            msg.contains("503") ||
            msg.contains("502") ||
            msg.contains("timeout", ignoreCase = true) ||
            err is java.net.SocketTimeoutException
    }
}
