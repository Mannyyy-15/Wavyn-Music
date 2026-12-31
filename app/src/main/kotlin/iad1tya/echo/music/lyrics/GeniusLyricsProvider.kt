package iad1tya.echo.music.lyrics

import android.content.Context
import com.echo.innertube.CloudflareDnsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.jsoup.nodes.TextNode
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

object GeniusLyricsProvider : LyricsProvider {
    override val name = "Genius"

    private const val USER_AGENT = "WavynMusic"
    private const val ACCEPT_HEADER =
        "text/html,application/xhtml+xml,application/xml;q=0.9,application/json,*/*;q=0.8"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .dns(CloudflareDnsResolver)
            .callTimeout(8, TimeUnit.SECONDS)
            .connectTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    override fun isEnabled(context: Context): Boolean = true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist)

        val titleParts = if (TITLE_SEPARATOR_REGEX.containsMatchIn(cleanTitle)) {
            cleanTitle.split(TITLE_SEPARATOR_REGEX, limit = 2)
        } else {
            null
        }

        val extractedTitle = when {
            titleParts != null && titleParts[0].trim().equals(cleanArtist, ignoreCase = true) -> titleParts[1].trim()
            titleParts != null && titleParts[1].trim().equals(cleanArtist, ignoreCase = true) -> titleParts[0].trim()
            titleParts != null && titleParts[0].isNotBlank() && titleParts[1].isNotBlank() -> titleParts[1].trim()
            else -> cleanTitle
        }

        val extractedArtist = when {
            titleParts != null && titleParts[0].trim().equals(cleanArtist, ignoreCase = true) -> cleanArtist
            titleParts != null && titleParts[1].trim().equals(cleanArtist, ignoreCase = true) -> cleanArtist
            titleParts != null && cleanArtist.isBlank() -> titleParts[0].trim()
            else -> cleanArtist
        }

        val titleWithoutBrackets = extractedTitle
            .replace(BRACKETED_CONTENT_REGEX, " ")
            .replace(NON_ALPHANUMERIC_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

        val searchAttempts = buildList {
            if (extractedArtist.isNotBlank() && extractedTitle.isNotBlank()) {
                add(SearchAttempt("$extractedArtist $extractedTitle".trim(), extractedTitle, extractedArtist))
            }
            if (extractedArtist.isNotBlank() && titleWithoutBrackets.isNotBlank() && titleWithoutBrackets != extractedTitle) {
                add(SearchAttempt("$extractedArtist $titleWithoutBrackets".trim(), titleWithoutBrackets, extractedArtist))
            }
            if (cleanTitle != extractedTitle) {
                add(SearchAttempt("$cleanArtist $cleanTitle".trim(), cleanTitle, cleanArtist))
                add(SearchAttempt(cleanTitle, extractedTitle, extractedArtist))
            }
            if (titleWithoutBrackets.isNotBlank()) {
                add(SearchAttempt(titleWithoutBrackets, titleWithoutBrackets, extractedArtist))
            } else if (extractedTitle.isNotBlank()) {
                add(SearchAttempt(extractedTitle, extractedTitle, extractedArtist))
            }
        }.distinctBy { it.query }

        var songUrl: String? = null
        var lastError: Throwable? = null
        for (attempt in searchAttempts) {
            val result = searchSongUrl(attempt.query, attempt.title, attempt.artist)
            result.onSuccess { url ->
                if (!url.isNullOrBlank()) songUrl = url
            }.onFailure { err ->
                lastError = err
                if (err.message?.contains("403") == true || err.message?.contains("429") == true) {
                    return@withContext Result.failure(err)
                }
            }
            if (songUrl != null) break
        }

        val url = songUrl ?: return@withContext Result.failure(
            lastError ?: IllegalStateException("No lyrics found"),
        )
        val html = LyricsHttp.getResult(
            url = url,
            userAgent = USER_AGENT,
            accept = ACCEPT_HEADER,
            httpClient = httpClient,
        ).getOrElse { return@withContext Result.failure(it) }

        val text = parseHtml(html)
            ?: return@withContext Result.failure(IllegalStateException("No lyrics found"))
        Result.success(text)
    }

    private suspend fun searchSongUrl(
        query: String,
        targetTitle: String,
        targetArtist: String,
    ): Result<String?> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://genius.com/api/search/multi?q=$encoded"
        val body = LyricsHttp.getResult(
            url = url,
            userAgent = USER_AGENT,
            accept = ACCEPT_HEADER,
            httpClient = httpClient,
        ).getOrElse { return Result.failure(it) }

        val matchUrl = runCatching {
            val root = lyricsJson.parseToJsonElement(body) as? JsonObject ?: return@runCatching null
            val responseObj = root["response"] as? JsonObject ?: return@runCatching null
            val sections = responseObj["sections"] as? JsonArray ?: return@runCatching null
            val songSection = sections.firstOrNull {
                ((it as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull == "song"
            } as? JsonObject ?: return@runCatching null
            val hits = songSection["hits"] as? JsonArray ?: return@runCatching null
            val candidates = hits.mapNotNull { (it as? JsonObject)?.get("result") as? JsonObject }
            val best = bestMatch(candidates, targetTitle, targetArtist)
            (best?.get("url") as? JsonPrimitive)?.contentOrNull
        }.getOrNull()
        return Result.success(matchUrl)
    }

    private fun bestMatch(
        candidates: List<JsonObject>,
        targetTitle: String,
        targetArtist: String,
    ): JsonObject? {
        if (candidates.isEmpty()) return null
        val normTitle = targetTitle.lowercase(Locale.ROOT)
        val normArtist = targetArtist.lowercase(Locale.ROOT)

        return candidates.mapNotNull { item ->
            val title = (item["title"] as? JsonPrimitive)?.contentOrNull?.lowercase(Locale.ROOT).orEmpty()
            val artist = (item["artist_names"] as? JsonPrimitive)?.contentOrNull?.lowercase(Locale.ROOT).orEmpty()

            val titleMatches = normTitle.isNotBlank() &&
                (title == normTitle || title.contains(normTitle) || normTitle.contains(title))
            val artistMatches = normArtist.isNotBlank() &&
                (artist == normArtist || artist.contains(normArtist) || normArtist.contains(artist))
            if (!titleMatches && !artistMatches) return@mapNotNull null

            var score = 0
            if (title == normTitle) score += 50 else if (titleMatches) score += 25
            if (artistMatches) {
                if (artist == normArtist) score += 40 else score += 20
            }

            val path = (item["path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (path.contains("translation", ignoreCase = true) && !normTitle.contains("translation")) score -= 30
            if (path.contains("türkçe", ignoreCase = true) || path.contains("polskie-tlumaczenie", ignoreCase = true)) score -= 40
            if (path.contains("tracklist", ignoreCase = true) || path.contains("album-art", ignoreCase = true)) score -= 50

            if (score <= 0) null else item to score
        }.maxByOrNull { it.second }?.first
    }

    internal fun parseHtml(html: String): String? = runCatching {
        val doc = Jsoup.parse(html)
        var containers = doc.select("div[data-lyrics-container=true]")
        if (containers.isEmpty()) {
            containers = doc.select("div.lyrics")
        }
        if (containers.isEmpty()) return@runCatching null

        val builder = StringBuilder()
        for (container in containers) {
            container.select(
                "[data-exclude-from-selection=true], " +
                    ".LyricsHeader__Container, " +
                    ".SongBioPreview__Container, " +
                    ".InreadAd__Container, " +
                    "button, " +
                    "script, " +
                    "style",
            ).remove()
            container.select("br").forEach { it.replaceWith(TextNode("\n")) }
            container.select("p").forEach { it.prepend("\n") }
            val text = container.wholeText()
            if (text.isNotBlank()) {
                builder.append(text).append('\n')
            }
        }

        val cleaned = stripArtifacts(builder.toString())
        val lines = mutableListOf<String>()
        var lastWasBlank = false
        for (rawLine in cleaned.lines()) {
            val line = rawLine.trim().replace(TRAILING_EMBED_REGEX, "").trim()
            if (line.isEmpty()) {
                if (!lastWasBlank && lines.isNotEmpty()) {
                    lines += ""
                    lastWasBlank = true
                }
            } else {
                lines += line
                lastWasBlank = false
            }
        }
        while (lines.isNotEmpty() && lines.first().isEmpty()) lines.removeAt(0)
        while (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.lastIndex)
        lines.joinToString("\n").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun stripArtifacts(raw: String): String = raw
        .replace('\u00A0', ' ')
        .replace('\u200B', ' ')
        .replace('\uFEFF', ' ')
        .replace(YOU_MIGHT_ALSO_LIKE_REGEX, "")
        .trim()
        .replace(TRAILING_EMBED_REGEX, "")
        .trim()

    private fun cleanQuery(text: String): String = text
        .replace(DECORATIVE_CHARS_REGEX, " ")
        .replace(NOISE_REGEX, " ")
        .replace(PRODUCER_TAGS_REGEX, " ")
        .substringBefore(" | ")
        .replace(WHITESPACE_REGEX, " ")
        .trim()
        .ifBlank { text.trim() }

    private data class SearchAttempt(
        val query: String,
        val title: String,
        val artist: String,
    )

    private val TITLE_SEPARATOR_REGEX = Regex("""\s*[-–—:]\s*""")
    private val DECORATIVE_CHARS_REGEX = Regex("""[♪♫★☆【】《》「」~_]""")
    private val PRODUCER_TAGS_REGEX = Regex("""(?i)\b(?:prod(?:uced)?\.?(?:\s+by)?)\s+.*$""")
    private val NOISE_REGEX = Regex(
        """\s*[(\[]\s*(?:from|feat\.?|ft\.?|featuring|with|prod\.?|produced by|official|lyrical|video|audio|remix|music video|visualizer|mv|hd|4k|hq|full song)[^)\]]*[)\]]|""" +
            """\s*\b(?:official\s+(?:music\s+)?(?:video|audio)|lyrical(?:\s+video)?|full\s+song|4k\s+video|hd\s+video|music\s+video)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val BRACKETED_CONTENT_REGEX = Regex("""\s*[\(\[].*?[\)\]]""")
    private val NON_ALPHANUMERIC_REGEX = Regex("""[^\p{L}\p{N}\s]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val YOU_MIGHT_ALSO_LIKE_REGEX = Regex("""\d*You might also like""", RegexOption.IGNORE_CASE)
    private val TRAILING_EMBED_REGEX = Regex("""\d*Embed\s*$""", RegexOption.IGNORE_CASE)
}
