package iad1tya.echo.music.lyrics

import android.content.Context
import iad1tya.echo.music.constants.EnableLyricsPlus
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

object LyricsPlusProvider : LyricsProvider {
    override val name = "LyricsPlus"

    private val mirrors = listOf(
        "https://lyricsplus.prjktla.my.id",
        "https://lyricsplus.atomix.one",
        "https://lyricsplus.binimum.org",
        "https://lyricsplus.prjktla.workers.dev",
        "https://lyricsplus-seven.vercel.app",
        "https://lyrics-plus-backend.vercel.app",
    )

    private val lastGood = AtomicReference<String?>(null)

    override fun isEnabled(context: Context): Boolean =
        context.dataStore[EnableLyricsPlus] ?: true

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
    ): Result<String> = coroutineScope {
        val hosts = lastGood.get()
            ?.let { listOf(it) + mirrors.filterNot { mirror -> mirror == it } }
            ?: mirrors

        val pending = hosts.map { host ->
            host to async(Dispatchers.IO) {
                fetchFromHost(host, title, artist, duration, album, isrc)
            }
        }.toMutableList()

        val errors = mutableListOf<Throwable>()
        try {
            while (pending.isNotEmpty()) {
                val (host, outcome) = select {
                    pending.forEach { (host, job) -> job.onAwait { host to it } }
                }
                pending.removeAll { it.first == host }
                outcome.onSuccess { lrc ->
                    if (lrc.isNotBlank()) {
                        lastGood.set(host)
                        return@coroutineScope Result.success(lrc)
                    }
                }.onFailure { err ->
                    errors += err
                }
            }
            val cooldownError = errors.takeIf { it.isNotEmpty() && it.all(::isThrottleOrTimeout) }?.lastOrNull()
            Result.failure(cooldownError ?: IllegalStateException("No lyrics found"))
        } finally {
            pending.forEach { it.second.cancel() }
        }
    }

    private suspend fun fetchFromHost(
        host: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        isrc: String?,
    ): Result<String> {
        val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .addQueryParameter("artist", artist)
            .apply {
                val seconds = LyricsHttp.durationToSeconds(duration)
                if (seconds > 0) addQueryParameter("duration", seconds.toString())
                if (!album.isNullOrBlank()) addQueryParameter("album", album)
                if (!isrc.isNullOrBlank()) addQueryParameter("isrc", isrc)
            }
            .build()

        val body = LyricsHttp.getResult(url.toString()).getOrElse { return Result.failure(it) }
        val enhanced = convertJsonToEnhancedLrc(body)
            ?: return Result.failure(IllegalStateException("No lyrics found"))
        return if (parseAnyLyrics(enhanced).isNotEmpty()) {
            Result.success(enhanced)
        } else {
            Result.failure(IllegalStateException("No lyrics found"))
        }
    }

    private data class ParsedLine(
        val timeMs: Long,
        val durationMs: Long?,
        val text: String?,
        val syllables: List<ParsedSyllable>,
        val element: JsonElement?,
    )

    private data class ParsedSyllable(
        val timeMs: Long,
        val durationMs: Long,
        val text: String,
    )

    /**
     * Converts LyricsPlus v2 JSON (including `syllabus`, `metadata.agents`, and polymorphic
     * `element` singer/opposite markers) into Enhanced A2 LRC with `<R>` alignment tags.
     */
    private fun convertJsonToEnhancedLrc(body: String): String? {
        val root = runCatching { lyricsJson.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return null
        val rawLines = root["lyrics"] as? JsonArray ?: return null
        if (rawLines.isEmpty()) return null

        val agentTypes = buildMap {
            val agents = (root["metadata"] as? JsonObject)?.get("agents") as? JsonObject
            agents?.forEach { (id, value) ->
                val obj = value as? JsonObject ?: return@forEach
                val type = (obj["type"] as? JsonPrimitive)?.contentOrNull ?: return@forEach
                val alias = (obj["alias"] as? JsonPrimitive)?.contentOrNull
                put(alias ?: id, type)
            }
        }

        val parsed = rawLines.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val timeMs = (obj["time"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val durationMs = (obj["duration"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0L }
            val text = (obj["text"] as? JsonPrimitive)?.contentOrNull?.replace(NEWLINE_REGEX, " ")
            val syllables = (obj["syllabus"] as? JsonArray)?.mapNotNull { sylItem ->
                val sylObj = sylItem as? JsonObject ?: return@mapNotNull null
                val sylText = (sylObj["text"] as? JsonPrimitive)?.contentOrNull
                    ?.replace(NEWLINE_REGEX, " ") ?: return@mapNotNull null
                val sylTime = (sylObj["time"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
                val sylDur = (sylObj["duration"] as? JsonPrimitive)?.longOrNull?.coerceAtLeast(0L) ?: 0L
                ParsedSyllable(sylTime, sylDur, sylText)
            }.orEmpty()

            if (syllables.isEmpty() && text.isNullOrBlank()) return@mapNotNull null
            val effectiveStart = if (syllables.isNotEmpty()) minOf(timeMs, syllables.first().timeMs) else timeMs
            ParsedLine(effectiveStart, durationMs, text?.trim(), syllables, obj["element"])
        }.sortedBy { it.timeMs }

        if (parsed.isEmpty()) return null
        val sides = lineAlignments(parsed.map { singerOf(it.element) }, agentTypes)

        return buildString {
            parsed.forEachIndexed { index, line ->
                if (index > 0) append('\n')
                val side = if (sides[index] == LyricAlignment.End || line.element.saysOpposite()) {
                    LyricAlignment.End
                } else {
                    LyricAlignment.Start
                }
                append('[').append(formatLrcMs(line.timeMs)).append(']')
                if (side == LyricAlignment.End) append("<R>")
                if (line.syllables.isNotEmpty()) {
                    line.syllables.forEach { syl ->
                        append('<').append(formatLrcMs(syl.timeMs)).append('>')
                        append(syl.text)
                    }
                    val last = line.syllables.last()
                    val lastEnd = maxOf(
                        last.timeMs + last.durationMs,
                        line.durationMs?.let { line.timeMs + it } ?: (last.timeMs + last.durationMs),
                    )
                    append('<').append(formatLrcMs(lastEnd)).append('>')
                } else {
                    append(line.text.orEmpty())
                }
            }
        }.takeIf { it.isNotBlank() }
    }

    private fun singerOf(element: JsonElement?): String? =
        (element as? JsonObject)?.get("singer")?.let { it as? JsonPrimitive }?.contentOrNull

    private fun JsonElement?.saysOpposite(): Boolean {
        val array = runCatching { this?.jsonArray }.getOrNull() ?: return false
        return array.any { entry ->
            val primitive = runCatching { entry.jsonPrimitive }.getOrNull()
            val tag = if (primitive != null && primitive.isString) primitive.content else null
            tag == "opposite" || tag == "right"
        }
    }

    private fun formatLrcMs(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val minutes = clamped / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.ROOT, "%02d:%02d.%03d", minutes, seconds, millis)
    }

    private fun isThrottleOrTimeout(err: Throwable): Boolean {
        val msg = err.message.orEmpty()
        return msg.contains("429") ||
            msg.contains("403") ||
            msg.contains("503") ||
            msg.contains("502") ||
            msg.contains("timeout", ignoreCase = true) ||
            err is java.net.SocketTimeoutException
    }

    private val NEWLINE_REGEX = Regex("""[\r\n]+""")
}
