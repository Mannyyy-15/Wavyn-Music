package iad1tya.echo.music.lyrics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

internal val lyricsJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

const val MIN_LYRICS_OFFSET_MS = -5_000
const val MAX_LYRICS_OFFSET_MS = 5_000

enum class SyncTier { NONE, PLAIN, LINE, WORD }

fun clampLyricsOffsetMs(offsetMs: Int): Int = offsetMs.coerceIn(MIN_LYRICS_OFFSET_MS, MAX_LYRICS_OFFSET_MS)

fun adjustedLyricsPosition(positionMs: Long, offsetMs: Int): Long =
    (positionMs - offsetMs.toLong()).coerceAtLeast(0L)

fun adjustedLyricsSeekTarget(lineTimeMs: Long, offsetMs: Int): Long =
    (lineTimeMs + offsetMs.toLong()).coerceAtLeast(0L)

/**
 * Parses a JSON object mapping mediaId -> offsetMs using kotlinx.serialization.json
 * (pure JVM; safe to unit test without android.jar org.json stubs).
 */
fun decodeTrackOffsets(json: String): Map<String, Int> {
    val trimmed = json.trim()
    if (trimmed.isEmpty() || trimmed == "{}") return emptyMap()
    val obj = runCatching { lyricsJson.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
        ?: return emptyMap()
    val out = LinkedHashMap<String, Int>(obj.size)
    obj.forEach { (mediaId, value) ->
        if (mediaId.isBlank()) return@forEach
        val primitive = value as? JsonPrimitive ?: return@forEach
        val parsed = primitive.intOrNull
            ?: primitive.longOrNull?.toInt()
            ?: primitive.contentOrNull?.toIntOrNull()
            ?: return@forEach
        out[mediaId] = clampLyricsOffsetMs(parsed)
    }
    return out
}

fun encodeTrackOffsets(map: Map<String, Int>): String = buildJsonObject {
    map.entries
        .filter { it.key.isNotBlank() }
        .sortedBy { it.key }
        .forEach { (mediaId, offsetMs) ->
            put(mediaId, clampLyricsOffsetMs(offsetMs))
        }
}.toString()

/**
 * Updates [mediaId] in [json] to [offsetMs] (clamped to -5000..5000), or removes it
 * when [offsetMs] is null.
 */
fun updateTrackOffset(json: String, mediaId: String, offsetMs: Int?): String {
    val mutable = decodeTrackOffsets(json).toMutableMap()
    if (mediaId.isBlank()) return encodeTrackOffsets(mutable)
    if (offsetMs == null) {
        mutable.remove(mediaId)
    } else {
        mutable[mediaId] = clampLyricsOffsetMs(offsetMs)
    }
    return encodeTrackOffsets(mutable)
}

/**
 * Strips YouTube packaging/credit noise while keeping recording-version tags
 * such as (Remix), (Live), (Acoustic), (Sped Up), (Slowed), and (Cover).
 */
fun String.forLyricsSearch(): String {
    var name = this
    LYRICS_CREDITS_REGEX.forEach { pattern -> name = pattern.replace(name, " ") }
    return name
        .replace(LYRICS_WHITESPACE_REGEX, " ")
        .trim()
        .trimEnd(',', '-', '–', '—')
        .trim()
        .ifBlank { trim() }
}

/** Trims " - Topic" off auto-generated YouTube Music artist channel names. */
fun String.artistForLyricsSearch(): String =
    removeSuffix(" - Topic").trim().ifBlank { trim() }

/**
 * Decodes HTML/XML entities including hex/decimal numeric code points (emoji-safe).
 * `&amp;` is decoded last so `&amp;#x27;` is not double-decoded.
 */
fun decodeHtmlEntities(text: String): String {
    if ('&' !in text) return text
    return text
        .replace(HEX_ENTITY_REGEX) { numericCodePoint(it, 16) }
        .replace(DEC_ENTITY_REGEX) { numericCodePoint(it, 10) }
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}

private fun numericCodePoint(match: MatchResult, radix: Int): String {
    val value = match.groupValues[1].toIntOrNull(radix)
    return if (value != null && Character.isValidCodePoint(value)) {
        String(Character.toChars(value))
    } else {
        match.value
    }
}

fun hasRichLyricsMarkers(raw: String): Boolean {
    val trimmed = raw.trimStart('\uFEFF').trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("{") || trimmed.startsWith("[") && trimmed.contains("\n") && trimmed.contains("[bg:")) return true
    if (trimmed.startsWith("```")) return true
    if (TTML_TAG_REGEX.containsMatchIn(trimmed) ||
        trimmed.contains("http://www.w3.org/ns/ttml", ignoreCase = true) ||
        trimmed.contains("&lt;tt", ignoreCase = true)
    ) return true
    if (QRC_CONTENT_REGEX.containsMatchIn(trimmed)) return true
    if (KARAOKE_LINE_REGEX.containsMatchIn(trimmed) &&
        (KARAOKE_PREFIX_WORD_REGEX.containsMatchIn(trimmed) || KARAOKE_SUFFIX_WORD_REGEX.containsMatchIn(trimmed))
    ) return true
    if (WORD_STAMP_REGEX.containsMatchIn(trimmed)) return true
    if (BACKGROUND_TAG_SEARCH_REGEX.containsMatchIn(trimmed)) return true
    if (trimmed.contains("<R>")) return true
    if (VOICE_TAG_SEARCH_REGEX.containsMatchIn(trimmed)) return true
    if ('&' in trimmed && ENTITY_HINT_REGEX.containsMatchIn(trimmed)) return true
    return false
}

fun detectSyncTier(entries: List<LyricsEntry>): SyncTier {
    val nonBlank = entries.filter { it.text.isNotBlank() }
    if (nonBlank.isEmpty()) return SyncTier.NONE
    if (nonBlank.any { it.isWordSynced }) return SyncTier.WORD
    if (nonBlank.any { it.time > 0L }) return SyncTier.LINE
    return SyncTier.PLAIN
}

fun detectSyncTier(raw: String): SyncTier =
    if (raw.isBlank()) SyncTier.NONE else detectSyncTier(parseAnyLyrics(raw))

fun parseAnyLyrics(raw: String): List<LyricsEntry> {
    val content = unescapeTtml(unwrapLyricsEnvelope(raw) ?: return emptyList())
    val lines = when {
        TTML_TAG_REGEX.containsMatchIn(content) ||
            content.contains("http://www.w3.org/ns/ttml", ignoreCase = true) -> parseTtmlLyrics(content)
        looksLikeKaraokeLrc(content) -> parseKaraokeLrc(content)
        content.trimStart().startsWith("<") -> emptyList()
        else -> parseEnhancedLrc(content)
            .ifEmpty { parseStandardLrc(content) }
            .ifEmpty { parsePlainLyrics(content) }
    }
    return lines
        .withBackgroundVocals()
        .takeIf { found -> found.any { it.text.isNotBlank() } }
        .orEmpty()
}

fun parseTtmlLyrics(rawXml: String): List<LyricsEntry> = runCatching {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        hardenFeature("http://apache.org/xml/features/disallow-doctype-decl")
        hardenFeature("http://xml.org/sax/features/external-general-entities", false)
        hardenFeature("http://xml.org/sax/features/external-parameter-entities", false)
        hardenFeature(XMLConstants.FEATURE_SECURE_PROCESSING)
        runCatching { isExpandEntityReferences = false }
    }
    val document = factory.newDocumentBuilder().parse(InputSource(StringReader(rawXml)))
    val paragraphs = document.getElementsByTagName("p")

    val sung = ArrayList<Pair<LyricsEntry, String?>>(paragraphs.length)
    for (i in 0 until paragraphs.length) {
        val paragraph = paragraphs.item(i) as? Element ?: continue
        val line = ttmlLineFrom(paragraph) ?: continue
        sung += line to paragraph.qualifiedAttr("ttm:agent").takeIf { it.isNotEmpty() }
    }
    sung.sortBy { it.first.time }

    val sides = lineAlignments(sung.map { it.second }, ttmlAgentTypes(document))
    sung.mapIndexed { index, (line, _) -> line.copy(alignment = sides[index]) }
}.getOrDefault(emptyList())

private fun DocumentBuilderFactory.hardenFeature(feature: String, value: Boolean = true) {
    runCatching { setFeature(feature, value) }
}

private fun ttmlAgentTypes(document: Document): Map<String, String> {
    val agents = document.getElementsByTagName("ttm:agent")
        .takeIf { it.length > 0 }
        ?: document.getElementsByTagName("agent")
    val types = HashMap<String, String>(agents.length)
    for (i in 0 until agents.length) {
        val agent = agents.item(i) as? Element ?: continue
        val id = agent.qualifiedAttr("xml:id")
        val type = agent.getAttribute("type")
        if (id.isNotEmpty() && type.isNotEmpty()) types[id] = type
    }
    return types
}

/**
 * Reads prefixed attributes consistently on both JVM DOM (retains `ttm:agent`)
 * and Android Expat DOM (strips namespace prefix to local name).
 */
private fun Element.qualifiedAttr(name: String): String {
    getAttribute(name).takeIf { it.isNotEmpty() }?.let { return it }
    val local = name.substringAfter(':')
    val found = attributes ?: return ""
    for (i in 0 until found.length) {
        val attribute = found.item(i) ?: continue
        if (attribute.nodeName == name ||
            attribute.nodeName == local ||
            attribute.localName == local
        ) {
            return attribute.nodeValue.orEmpty()
        }
    }
    return ""
}

private sealed interface TtmlPiece {
    data class Text(val text: String) : TtmlPiece
    data class Timed(val text: String, val start: Long, val end: Long) : TtmlPiece
}

private fun ttmlLineFrom(paragraph: Element): LyricsEntry? {
    val pieces = mutableListOf<TtmlPiece>()
    val backingPieces = mutableListOf<TtmlPiece>()
    collectTtmlPieces(paragraph, pieces, backingPieces)
    val words = mergeTtmlWords(pieces)
    val backing = mergeTtmlWords(backingPieces).takeIf { it.isNotEmpty() }?.let {
        LyricsEntry(
            time = it.first().startMs,
            text = it.joinToString(" ") { word -> word.text },
            words = it,
        )
    }

    if (words.isEmpty()) {
        val text = paragraph.textContent?.trim().orEmpty()
        val begin = parseTtmlTime(paragraph.getAttribute("begin")) ?: return null
        if (text.isEmpty()) return null
        val end = parseTtmlTime(paragraph.getAttribute("end"))?.takeIf { it > begin }
        return LyricsEntry(time = begin, text = text, sungUntilMs = end)
    }

    val begin = parseTtmlTime(paragraph.getAttribute("begin")) ?: words.first().startMs
    return LyricsEntry(
        time = minOf(begin, words.first().startMs),
        text = words.joinToString(" ") { it.text },
        words = words,
        background = backing,
    )
}

private fun collectTtmlPieces(
    node: Node,
    out: MutableList<TtmlPiece>,
    backing: MutableList<TtmlPiece>,
) {
    val children = node.childNodes
    for (i in 0 until children.length) {
        when (val child = children.item(i)) {
            is Element -> {
                val role = child.qualifiedAttr("ttm:role")
                if (role in TTML_SKIPPED_ROLES) continue
                val sink = if (role == TTML_BACKGROUND_ROLE) backing else out
                val begin = parseTtmlTime(child.getAttribute("begin"))
                val end = parseTtmlTime(child.getAttribute("end"))
                if (begin != null && end != null && !hasTimedChild(child)) {
                    sink += TtmlPiece.Timed(child.textContent.orEmpty(), begin, end)
                } else {
                    collectTtmlPieces(child, sink, backing)
                }
            }
            else -> if (child.nodeType == Node.TEXT_NODE) {
                val text = child.textContent.orEmpty()
                if (text.isNotEmpty()) out += TtmlPiece.Text(text)
            }
        }
    }
}

private fun hasTimedChild(element: Element): Boolean {
    val children = element.childNodes
    for (i in 0 until children.length) {
        val child = children.item(i) as? Element ?: continue
        if (child.getAttribute("begin").isNotEmpty() || hasTimedChild(child)) return true
    }
    return false
}

private fun mergeTtmlWords(pieces: List<TtmlPiece>): List<LyricWord> {
    val words = mutableListOf<LyricWord>()
    val current = StringBuilder()
    val syllables = mutableListOf<LyricSyllable>()
    var start = 0L
    var end = 0L
    var timed = false

    fun flush() {
        val text = current.toString().trim()
        current.setLength(0)
        if (text.isNotEmpty() && timed) {
            words += LyricWord(start, maxOf(start, end), text, LyricSyllable.normalized(syllables, text.length))
        }
        syllables.clear()
        timed = false
    }

    pieces.forEach { piece ->
        when (piece) {
            is TtmlPiece.Text -> when {
                piece.text.isBlank() -> flush()
                timed -> current.append(piece.text)
                else -> Unit
            }
            is TtmlPiece.Timed -> {
                if (piece.text.isBlank()) return@forEach
                if (piece.text.first().isWhitespace()) flush()
                if (current.isEmpty()) start = piece.start
                val from = current.length
                current.append(piece.text.trim())
                syllables += LyricSyllable(piece.start, maxOf(piece.start, piece.end), from, current.length)
                end = maxOf(end, piece.end)
                timed = true
                if (piece.text.last().isWhitespace()) flush()
            }
        }
    }
    flush()
    return words
}

fun parseTtmlTime(value: String?): Long? {
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (raw.endsWith("ms")) return raw.dropLast(2).toDoubleOrNull()?.toLong()
    val stripped = raw.removeSuffix("s")
    val parts = stripped.split(':')
    val seconds = when (parts.size) {
        1 -> parts[0].toDoubleOrNull()
        2 -> parts[0].toDoubleOrNull()?.let { m -> parts[1].toDoubleOrNull()?.let { m * 60 + it } }
        3 -> parts[0].toDoubleOrNull()?.let { h ->
            parts[1].toDoubleOrNull()?.let { m ->
                parts[2].toDoubleOrNull()?.let { h * 3600 + m * 60 + it }
            }
        }
        else -> null
    } ?: return null
    return (seconds * 1000.0).toLong()
}

private class EnhancedRow(
    val timeMs: Long,
    val words: List<MatchResult>,
    val plain: String,
    val backgrounds: List<String>,
    val alignment: LyricAlignment,
    val singer: String?,
)

/**
 * Parses Enhanced ("A2") LRC with `<mm:ss.xx>` word stamps, double closing stamps,
 * HTML entity decoding, `[bg:...]` background rows, `<R>` alignment tags, and `v1:`/`v2:` tags.
 * Returns empty list when no line carries word stamps so callers can fall back to standard LRC.
 */
fun parseEnhancedLrc(raw: String): List<LyricsEntry> {
    val rows = lrcRows(raw) { ENHANCED_LINE_REGEX.matches(it.trim()) }
        .mapNotNull { row ->
            val match = ENHANCED_LINE_REGEX.matchEntire(row.line.trim()) ?: return@mapNotNull null
            val rawBody = match.groupValues[4]
            val (afterAlign, alignment) = stripAlignmentMarker(rawBody)
            val voice = VOICE_TAG_REGEX.find(afterAlign)
            val body = voice?.let { afterAlign.substring(it.range.last + 1) } ?: afterAlign
            val singer = voice?.groupValues?.get(1)?.lowercase()
            EnhancedRow(
                timeMs = lrcStampMs(match.groupValues[1], match.groupValues[2], match.groupValues[3]),
                words = ENHANCED_WORD_REGEX.findAll(body).toList(),
                plain = body.trim(),
                backgrounds = row.backgrounds,
                alignment = alignment,
                singer = singer,
            )
        }
        .sortedBy { it.timeMs }

    if (rows.none { it.words.isNotEmpty() }) return emptyList()

    val hasVoiceTags = rows.any { it.singer != null }
    val voiceSides = if (hasVoiceTags) {
        lineAlignments(rows.map { it.singer }, emptyMap())
    } else {
        emptyList()
    }

    return rows.mapIndexedNotNull { index, row ->
        val resolvedAlignment = when {
            row.alignment == LyricAlignment.End -> LyricAlignment.End
            row.singer != null -> voiceSides[index]
            else -> row.alignment
        }
        if (row.words.isEmpty()) {
            val text = decodeHtmlEntities(row.plain)
            if (text.isEmpty()) {
                null
            } else {
                LyricsEntry(row.timeMs, text, alignment = resolvedAlignment)
                    .withBackgroundRows(row.backgrounds)
            }
        } else {
            val lineEnd = rows.getOrNull(index + 1)?.timeMs
                ?: (lrcStampMs(row.words.last()) + ENHANCED_TAIL_MS)
            val runs = row.words.mapIndexed { i, wordMatch ->
                val wordStart = lrcStampMs(wordMatch)
                val wordEnd = row.words.getOrNull(i + 1)?.let { lrcStampMs(it) } ?: lineEnd
                TimedRun(wordStart, wordEnd, decodeHtmlEntities(wordMatch.groupValues[4]))
            }
            val words = wordsFromRuns(runs.withoutClosingStamps())
            if (words.isEmpty()) return@mapIndexedNotNull null
            LyricsEntry(
                time = minOf(row.timeMs, words.first().startMs),
                text = words.joinToString(" ") { it.text },
                words = words,
                alignment = resolvedAlignment,
            ).withBackgroundRows(row.backgrounds)
        }
    }
}

fun looksLikeKaraokeLrc(raw: String): Boolean = unwrapQrcContent(raw).lineSequence().any { line ->
    KARAOKE_LINE_REGEX.matchEntire(line.trim())?.groupValues?.get(3)?.let {
        KARAOKE_PREFIX_WORD_REGEX.containsMatchIn(it) || KARAOKE_SUFFIX_WORD_REGEX.containsMatchIn(it)
    } == true
}

/** Parses NetEase YRC `[start,dur](start,dur,0)text` and QQ QRC `text(start,dur,0)`. */
fun parseKaraokeLrc(raw: String): List<LyricsEntry> {
    return unwrapQrcContent(raw).lineSequence().mapNotNull { source ->
        val match = KARAOKE_LINE_REGEX.matchEntire(source.trim()) ?: return@mapNotNull null
        val lineStart = match.groupValues[1].toLong()
        val lineDuration = match.groupValues[2].toLong()
        val body = match.groupValues[3]
        val prefixed = wordsFromRuns(
            KARAOKE_PREFIX_WORD_REGEX.findAll(body).map { word ->
                karaokeTimedRun(word.groupValues[3], word.groupValues[1], word.groupValues[2])
            }.toList(),
        )
        val suffixed = wordsFromRuns(
            KARAOKE_SUFFIX_WORD_REGEX.findAll(body).map { word ->
                karaokeTimedRun(word.groupValues[1], word.groupValues[2], word.groupValues[3])
            }.toList(),
        )
        val words = if (prefixed.sumOf { it.text.length } >= suffixed.sumOf { it.text.length }) prefixed else suffixed
        if (words.isEmpty()) return@mapNotNull null
        val text = decodeHtmlEntities(body.replace(KARAOKE_WORD_TIME_REGEX, "")).trim()
        if (text.isEmpty()) return@mapNotNull null
        LyricsEntry(
            time = minOf(lineStart, words.first().startMs),
            text = text,
            words = words,
            sungUntilMs = (lineStart + lineDuration).takeIf { lineDuration > 0L },
        )
    }.sortedBy { it.time }.toList()
}

private fun karaokeTimedRun(text: String, start: String, duration: String): TimedRun {
    val startMs = start.toLong()
    return TimedRun(startMs, startMs + duration.toLong(), decodeHtmlEntities(text))
}

private fun unwrapQrcContent(raw: String): String =
    QRC_CONTENT_REGEX.find(raw)?.groupValues?.get(1)
        ?.replace("&quot;", "\"")
        ?.replace("&apos;", "'")
        ?.replace("&lt;", "<")
        ?.replace("&gt;", ">")
        ?.replace("&amp;", "&")
        ?: raw

private fun parseStandardLrc(lrc: String): List<LyricsEntry> {
    val voiced = lrcRows(lrc) { LRC_STAMP_REGEX.containsMatchIn(it) }.asSequence().flatMap { row ->
        val line = row.line
        val stamps = generateSequence(LRC_STAMP_REGEX.find(line)) { previous ->
            LRC_STAMP_REGEX.find(line, previous.range.last + 1)?.takeIf {
                line.substring(previous.range.last + 1, it.range.first).isBlank()
            }
        }.toList()
        if (stamps.isEmpty()) return@flatMap emptySequence()
        val body = line.substring(stamps.last().range.last + 1)
        val (afterAlign, alignment) = stripAlignmentMarker(body)
        val voice = VOICE_TAG_REGEX.find(afterAlign)
        val textBody = voice?.let { afterAlign.substring(it.range.last + 1) } ?: afterAlign
        val singer = voice?.groupValues?.get(1)?.lowercase()
        val sung = stamps.map { match ->
            val (minutes, seconds, fraction) = match.destructured
            val timeMs = lrcStampMs(minutes, seconds, fraction)
            val cleanedText = decodeHtmlEntities(textBody.replace(WORD_STAMP_REGEX, "")).trim()
            val words = parseInlineWordRuns(textBody)
            singer to LyricsEntry(
                time = timeMs,
                text = cleanedText,
                words = words,
                alignment = alignment,
            )
        }
        if (row.backgrounds.isEmpty()) return@flatMap sung.asSequence()
        val backed = sung.map { (v, entry) -> v to entry.withBackgroundRows(row.backgrounds) }
        val backing = backed.first().second.background
        val owner = if (backing?.isWordSynced == true) {
            backed.indexOfLast { it.second.time <= backing.time }.coerceAtLeast(0)
        } else {
            -1
        }
        backed.mapIndexed { index, pair ->
            if (owner < 0 || index == owner) pair else sung[index]
        }.asSequence()
    }.sortedBy { it.second.time }.toList()

    val aligned = if (voiced.none { it.first != null }) {
        voiced.map { it.second }
    } else {
        val sides = lineAlignments(voiced.map { it.first }, emptyMap())
        voiced.mapIndexed { i, (voice, entry) ->
            if (voice == null || entry.alignment == LyricAlignment.End) entry else entry.copy(alignment = sides[i])
        }
    }

    // Apply trailing blank timestamp as sungUntilMs on the previous line, then drop blank lines.
    val result = ArrayList<LyricsEntry>(aligned.size)
    for (entry in aligned) {
        if (entry.text.isBlank()) {
            if (result.isNotEmpty()) {
                val prev = result.last()
                if (prev.sungUntilMs == null && entry.time > prev.time) {
                    result[result.lastIndex] = prev.copy(sungUntilMs = entry.time)
                }
            }
        } else {
            result += entry
        }
    }
    return result
}

private fun parsePlainLyrics(content: String): List<LyricsEntry> {
    if (PLAIN_ERROR_REGEX.containsMatchIn(content)) return emptyList()
    return content.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .filterNot { LRC_META_TAG_REGEX.matches(it) }
        .map { LyricsEntry(0L, decodeHtmlEntities(it)) }
        .toList()
}

private fun parseInlineWordRuns(body: String): List<LyricWord> {
    val marks = WORD_STAMP_REGEX.findAll(body).toList()
    if (marks.isEmpty()) return emptyList()
    val runs = marks.mapIndexed { index, mark ->
        val until = marks.getOrNull(index + 1)?.range?.first ?: body.length
        val (minutes, seconds, fraction) = mark.destructured
        lrcStampMs(minutes, seconds, fraction) to body.substring(mark.range.last + 1, until)
    }
    return wordsFromRuns(
        runs.mapIndexed { index, (startMs, text) ->
            TimedRun(startMs, runs.getOrNull(index + 1)?.first ?: startMs, decodeHtmlEntities(text))
        }.withoutClosingStamps(),
    )
}

private fun unwrapLyricsEnvelope(raw: String): String? {
    var value = raw.replace("\uFEFF", "").trim()
    if (value.startsWith("```")) {
        value = value.lineSequence().drop(1).toList()
            .let { if (it.lastOrNull()?.trim() == "```") it.dropLast(1) else it }
            .joinToString("\n").trim()
    }
    if (value.isBlank()) return null
    val json = runCatching { lyricsJson.parseToJsonElement(value) }.getOrNull() ?: return value
    return extractJsonLyrics(json)?.trim()?.takeIf { it.isNotEmpty() }
}

private fun extractJsonLyrics(element: JsonElement): String? = when (element) {
    JsonNull -> null
    is JsonPrimitive -> if (element.isString) {
        val text = element.content.trim()
        val nested = runCatching { lyricsJson.parseToJsonElement(text) }.getOrNull()
        if (nested != null && nested !is JsonPrimitive) extractJsonLyrics(nested) else text
    } else null
    is JsonArray -> element.mapNotNull(::extractJsonLyrics).joinToString("\n").takeIf { it.isNotBlank() }
    is JsonObject -> {
        if (element["isError"]?.toString() == "true" ||
            element["ok"]?.toString() == "false" ||
            element["error"]?.let { it !is JsonNull && it.toString() !in setOf("false", "\"\"") } == true
        ) {
            null
        } else {
            ENVELOPE_CONTENT_KEYS.asSequence()
                .mapNotNull { element[it]?.let(::extractJsonLyrics) }
                .firstOrNull()
                ?: (element["metadata"] as? JsonObject)?.let(::extractJsonLyrics)
                ?: element["words"]?.let(::extractJsonLyrics)
        }
    }
}

private fun unescapeTtml(value: String): String =
    if (value.contains("&lt;tt", ignoreCase = true)) {
        value.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    } else {
        value
    }

private fun stripAlignmentMarker(body: String): Pair<String, LyricAlignment> =
    if (body.startsWith(ALIGNMENT_MARKER)) {
        body.substringAfter(ALIGNMENT_MARKER) to LyricAlignment.End
    } else {
        body to LyricAlignment.Start
    }

private fun lrcStampMs(match: MatchResult): Long =
    lrcStampMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])

private fun lrcStampMs(minutes: String, seconds: String, fraction: String): Long {
    val fractionMs = if (fraction.length == 3) fraction.toLong() else fraction.toLong() * 10L
    return minutes.toLong() * 60_000L + seconds.toLong() * 1_000L + fractionMs
}

// --- Shared syllable / alignment / background-vocal helpers ---

internal class TimedRun(val startMs: Long, val endMs: Long, val raw: String)

internal fun wordsFromRuns(runs: List<TimedRun>, spacingIsExplicit: Boolean = false): List<LyricWord> {
    val glue = spacingIsExplicit || runs.any { run -> run.raw.any(Char::isWhitespace) }
    val words = ArrayList<LyricWord>()
    val current = StringBuilder()
    val parts = ArrayList<LyricSyllable>()
    var start = 0L
    var end = 0L

    fun flush() {
        if (current.isNotEmpty()) {
            val text = current.toString()
            words += LyricWord(start, maxOf(start, end), text, LyricSyllable.normalized(parts, text.length))
        }
        current.setLength(0)
        parts.clear()
    }

    for (run in runs) {
        val content = run.raw.trim()
        if (content.isEmpty()) {
            flush()
            continue
        }
        val joins = glue && current.isNotEmpty() && !run.raw.first().isWhitespace() &&
            !current.last().isUnspacedScript() && !content.first().isUnspacedScript()
        if (!joins) flush()
        if (current.isEmpty()) {
            start = run.startMs
            end = run.startMs
        }
        val from = current.length
        current.append(content)
        val runEnd = maxOf(run.startMs, run.endMs)
        parts += LyricSyllable(run.startMs, runEnd, from, current.length)
        end = maxOf(end, runEnd)
        if (!glue || run.raw.last().isWhitespace()) flush()
    }
    flush()
    return words
}

internal fun List<TimedRun>.withoutClosingStamps(): List<TimedRun> =
    filterIndexed { index, run -> run.raw.isNotEmpty() || index == lastIndex }

private fun Char.isUnspacedScript(): Boolean =
    this in '\u3400'..'\u9FFF' ||
        this in '\u3040'..'\u30FF' ||
        this in '\u3000'..'\u303F' ||
        this in '\uFF00'..'\uFFEF' ||
        this in '\u0E00'..'\u0E7F'

internal fun lineAlignments(
    singers: List<String?>,
    types: Map<String, String>,
): List<LyricAlignment> {
    var left = true
    var lastVoice: String? = null
    var rightward = 0
    var placed = 0

    val sides = singers.map { singer ->
        if (singer.isNullOrEmpty()) return@map LyricAlignment.Start
        val type = types[singer] ?: when (singer) {
            "v1000" -> "group"
            "v2000" -> "other"
            else -> "person"
        }
        placed += 1
        if (type == "group") return@map LyricAlignment.Start

        when {
            lastVoice == null -> left = type != "other"
            singer != lastVoice -> left = !left
        }
        lastVoice = singer

        if (!left) rightward += 1
        if (left) LyricAlignment.Start else LyricAlignment.End
    }

    if (placed == 0 || rightward.toFloat() / placed < 0.85f) return sides
    return sides.map {
        if (it == LyricAlignment.Start) LyricAlignment.End else LyricAlignment.Start
    }
}

private class LrcRow(val line: String) {
    val backgrounds = ArrayList<String>()
}

private fun lrcRows(lrc: String, isLead: (String) -> Boolean): List<LrcRow> {
    val rows = ArrayList<LrcRow>()
    var lead: LrcRow? = null
    for (line in lrc.lineSequence()) {
        val body = BACKGROUND_TAG_REGEX.matchEntire(line)?.groupValues?.get(1)
        if (body != null) {
            lead?.backgrounds?.add(body)
            continue
        }
        val row = LrcRow(line)
        rows += row
        if (isLead(line)) lead = row
    }
    return rows
}

private fun LyricsEntry.withBackgroundRows(bodies: List<String>): LyricsEntry =
    bodies.fold(this) { line, body ->
        val text = decodeHtmlEntities(body.replace(WORD_STAMP_REGEX, "")).trim()
        if (text.isEmpty()) return@fold line
        val words = parseInlineWordRuns(body)
        val backing = LyricsEntry(time = words.firstOrNull()?.startMs ?: line.time, text = text, words = words)
        val merged = line.background?.let { earlier ->
            LyricsEntry(
                time = minOf(earlier.time, backing.time),
                text = earlier.text + " " + backing.text,
                words = if (earlier.isWordSynced && backing.isWordSynced) earlier.words + backing.words else emptyList(),
            )
        } ?: backing
        line.copy(background = merged)
    }

private fun List<LyricsEntry>.withBackgroundVocals(): List<LyricsEntry> =
    map { it.splitTrailingBracket() }

private fun LyricsEntry.splitTrailingBracket(): LyricsEntry {
    if (background != null || isGap) return this
    val open = trailingBracketStart(text) ?: return this
    val lead = text.substring(0, open).trimEnd()
    val backing = text.substring(open).trim()
    if (lead.isEmpty() || !backing.any { it.isLetterOrDigit() }) return this

    if (words.isEmpty()) {
        return copy(
            text = lead,
            background = LyricsEntry(time = time, text = backing, sungUntilMs = sungUntilMs),
        )
    }

    val split = words.indexOfWordStartingAt(open) ?: return this
    if (split <= 0) return this
    val backingWords = words.drop(split)
    return copy(
        text = lead,
        words = words.take(split),
        background = LyricsEntry(
            time = backingWords.first().startMs,
            text = backing,
            words = backingWords,
        ),
    )
}

private fun List<LyricWord>.indexOfWordStartingAt(offset: Int): Int? {
    var at = 0
    forEachIndexed { index, word ->
        if (at == offset) return index
        if (at > offset) return null
        at += word.text.length + 1
    }
    return null
}

private fun trailingBracketStart(text: String): Int? {
    if (!text.endsWith(')')) return null
    var depth = 0
    for (index in text.indices.reversed()) {
        when (text[index]) {
            ')' -> depth++
            '(' -> {
                depth--
                if (depth == 0) return index.takeIf { it > 0 }
            }
        }
    }
    return null
}

private const val ALIGNMENT_MARKER = "<R>"
private const val ENHANCED_TAIL_MS = 800L
private const val TTML_BACKGROUND_ROLE = "x-bg"
private val TTML_SKIPPED_ROLES = setOf("x-translation", "x-roman")

private val ENVELOPE_CONTENT_KEYS = listOf(
    "ttml", "ttmlContent", "lyrics", "lrc", "content", "text",
    "plainLyrics", "syncedLyrics", "line", "lines", "lyric",
    "data", "result", "response",
)

private val LYRICS_WHITESPACE_REGEX = Regex("""\s+""")
private val LYRICS_CREDITS_REGEX = listOf(
    Regex("""\s*[(\[]\s*(feat|ft|featuring|with)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE),
    Regex("""\s+(feat|ft|featuring)\.?\s+.*$""", RegexOption.IGNORE_CASE),
    Regex(
        """\s*[(\[]\s*(official\s*)?(music\s*)?""" +
            """(video|audio|visuali[sz]er|lyrics?\s*video|lyrics?|m/?v|hd|hq|4k|full\s*song)""" +
            """\s*[)\]]""",
        RegexOption.IGNORE_CASE,
    ),
    Regex("""\s*[(\[]\s*official\s*[)\]]""", RegexOption.IGNORE_CASE),
)

private val HEX_ENTITY_REGEX = Regex("""&#x([0-9a-fA-F]+);""")
private val DEC_ENTITY_REGEX = Regex("""&#(\d+);""")
private val ENTITY_HINT_REGEX = Regex("""&(?:amp|lt|gt|quot|apos|nbsp|#\d+|#x[0-9a-fA-F]+);""")

private val TTML_TAG_REGEX = Regex("""<tt(?:\s|>)""", RegexOption.IGNORE_CASE)
private val ENHANCED_LINE_REGEX = Regex("""^\[(\d{1,3}):(\d{2})[.:](\d{2,3})](.*)$""")
private val ENHANCED_WORD_REGEX = Regex("""<(\d{1,3}):(\d{2})[.:](\d{2,3})>([^<]*)""")
private val LRC_STAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})[.:](\d{2,3})]""")
private val WORD_STAMP_REGEX = Regex("""<(\d{1,3}):(\d{2})[.:](\d{2,3})>""")
private val VOICE_TAG_REGEX = Regex("""^\s*(v\d+):\s*""", RegexOption.IGNORE_CASE)
private val VOICE_TAG_SEARCH_REGEX = Regex("""\[\d{1,3}:\d{2}[.:]\d{2,3}]\s*(?:<R>)?\s*v\d+:""", RegexOption.IGNORE_CASE)
private val BACKGROUND_TAG_REGEX = Regex("""^\s*\[bg:(.*)]\s*$""", RegexOption.IGNORE_CASE)
private val BACKGROUND_TAG_SEARCH_REGEX = Regex("""^\s*\[bg:""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
private val LRC_META_TAG_REGEX = Regex("""\[[A-Za-z]+:.*]""")
private val PLAIN_ERROR_REGEX = Regex("""(?i)\b(?:lyrics? (?:not found|unavailable)|error)\b""")

private val KARAOKE_LINE_REGEX = Regex("""^\[(\d{1,8}),(\d{1,8})](.*)$""", RegexOption.MULTILINE)
private val KARAOKE_PREFIX_WORD_REGEX = Regex("""\((\d{1,8}),(\d{1,8})(?:,\d{1,8})?\)([^()]*)""")
private val KARAOKE_SUFFIX_WORD_REGEX = Regex("""([^()]*)\((\d{1,8}),(\d{1,8})(?:,\d{1,8})?\)""")
private val KARAOKE_WORD_TIME_REGEX = Regex("""\(\d{1,8},\d{1,8}(?:,\d{1,8})?\)""")
private val QRC_CONTENT_REGEX = Regex("""LyricContent\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
