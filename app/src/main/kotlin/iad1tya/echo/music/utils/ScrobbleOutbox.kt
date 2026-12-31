package iad1tya.echo.music.utils

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class PendingListen(
    val artist: String,
    val track: String,
    val album: String? = null,
    val durationMs: Long? = null,
    val listenedAtSec: Long,
    val startMs: Long = listenedAtSec * 1000L,
    val endMs: Long = listenedAtSec * 1000L,
    val attempts: Int = 0,
    val nextAttemptAtMs: Long = 0L,
    val lastError: String? = null,
    val tokenFingerprint: String = "",
) {
    val key: String
        get() = listOf(artist, track, listenedAtSec.toString(), tokenFingerprint)
            .joinToString("\u0000")
}

data class OutboxFlushResult(
    val sent: Int,
    val dropped: Int,
    val retrying: Int,
    val remaining: Int,
    val paused: Boolean,
)

/**
 * Pure-JVM durable JSON outbox for ListenBrainz scrobbles with bounded retention,
 * exponential backoff (30s -> 60s -> ... -> 6h), and HTTP 401 token-change pause.
 */
class ScrobbleOutbox(
    private val file: File? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxEntries: Int = MAX_ENTRIES,
    private val baseBackoffMs: Long = BASE_BACKOFF_MS,
    private val maxBackoffMs: Long = MAX_BACKOFF_MS,
    private val maxAttempts: Int = MAX_ATTEMPTS,
) {
    private val lock = Any()
    private var loaded = false
    private var pausedTokenFingerprint: String? = null
    private var entries = mutableListOf<PendingListen>()

    fun enqueue(listen: PendingListen): Boolean =
        synchronized(lock) {
            loadLocked()
            if (entries.any { it.key == listen.key }) return false
            entries.add(
                listen.copy(
                    attempts = 0,
                    nextAttemptAtMs = 0L,
                    lastError = null,
                ),
            )
            trimLocked()
            persistLocked()
            true
        }

    fun pendingCount(): Int =
        synchronized(lock) {
            loadLocked()
            entries.size
        }

    fun snapshot(): List<PendingListen> =
        synchronized(lock) {
            loadLocked()
            entries.toList()
        }

    fun isPausedFor(token: String): Boolean =
        synchronized(lock) {
            loadLocked()
            val clean = token.trim()
            clean.isNotEmpty() && pausedTokenFingerprint == fingerprint(clean)
        }

    fun pauseForInvalidToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        synchronized(lock) {
            loadLocked()
            val fp = fingerprint(clean)
            if (pausedTokenFingerprint != fp) {
                pausedTokenFingerprint = fp
                persistLocked()
            }
        }
    }

    fun clearPauseIfTokenChanged(token: String) {
        val clean = token.trim()
        val fp = fingerprint(clean)
        synchronized(lock) {
            loadLocked()
            if (pausedTokenFingerprint != null && pausedTokenFingerprint != fp) {
                pausedTokenFingerprint = null
                persistLocked()
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            loadLocked()
            entries.clear()
            pausedTokenFingerprint = null
            persistLocked()
        }
    }

    suspend fun flush(
        token: String,
        sender: suspend (PendingListen, String) -> Int = { item, tok ->
            ListenBrainzManager.submitListenStatus(
                token = tok,
                artist = item.artist,
                track = item.track,
                album = item.album,
                durationMs = item.durationMs,
                listenedAtSec = item.listenedAtSec,
                startMs = item.startMs,
                endMs = item.endMs,
            )
        },
    ): OutboxFlushResult {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) {
            return OutboxFlushResult(0, 0, 0, pendingCount(), paused = false)
        }
        val currentFp = fingerprint(cleanToken)

        val due: List<PendingListen> = synchronized(lock) {
            loadLocked()
            var dirty = false
            if (pausedTokenFingerprint != null && pausedTokenFingerprint != currentFp) {
                pausedTokenFingerprint = null
                dirty = true
            }
            if (pausedTokenFingerprint == currentFp) {
                if (dirty) persistLocked()
                return OutboxFlushResult(0, 0, 0, entries.size, paused = true)
            }
            val beforeFilter = entries.size
            entries.removeAll { it.tokenFingerprint.isNotEmpty() && it.tokenFingerprint != currentFp }
            if (entries.size != beforeFilter) dirty = true
            if (dirty) persistLocked()

            val now = clock()
            entries.filter { it.nextAttemptAtMs <= now }
        }

        if (due.isEmpty()) {
            return OutboxFlushResult(0, 0, 0, pendingCount(), paused = false)
        }

        var sent = 0
        var dropped = 0
        var retrying = 0
        var paused = false
        var dirty = false

        for (item in due) {
            val statusCode = try {
                sender(item, cleanToken)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                ListenBrainzManager.HTTP_TRANSPORT_FAILURE
            }

            synchronized(lock) {
                val index = entries.indexOfFirst { it.key == item.key }
                if (index < 0) return@synchronized
                when {
                    statusCode in 200..299 -> {
                        entries.removeAt(index)
                        sent++
                        dirty = true
                    }

                    statusCode == 401 -> {
                        pausedTokenFingerprint = currentFp
                        entries[index] = entries[index].copy(lastError = "HTTP 401")
                        paused = true
                        dirty = true
                    }

                    statusCode == 429 -> {
                        val attempts = entries[index].attempts + 1
                        if (attempts >= maxAttempts) {
                            entries.removeAt(index)
                            dropped++
                        } else {
                            entries[index] = entries[index].copy(
                                attempts = attempts,
                                nextAttemptAtMs = clock() + computeBackoffMs(attempts, RATE_LIMIT_BACKOFF_MS),
                                lastError = "HTTP 429",
                            )
                            retrying++
                        }
                        dirty = true
                    }

                    statusCode in 400..499 && statusCode != 408 -> {
                        entries.removeAt(index)
                        dropped++
                        dirty = true
                    }

                    else -> {
                        val attempts = entries[index].attempts + 1
                        if (attempts >= maxAttempts) {
                            entries.removeAt(index)
                            dropped++
                        } else {
                            val reason = if (statusCode == ListenBrainzManager.HTTP_TRANSPORT_FAILURE) {
                                "network error"
                            } else {
                                "HTTP $statusCode"
                            }
                            entries[index] = entries[index].copy(
                                attempts = attempts,
                                nextAttemptAtMs = clock() + computeBackoffMs(attempts),
                                lastError = reason,
                            )
                            retrying++
                        }
                        dirty = true
                    }
                }
            }

            if (paused) break
        }

        val remaining = synchronized(lock) {
            if (dirty) persistLocked()
            entries.size
        }

        return OutboxFlushResult(
            sent = sent,
            dropped = dropped,
            retrying = retrying,
            remaining = remaining,
            paused = paused,
        )
    }

    fun computeBackoffMs(attempt: Int, retryAfterMs: Long? = null): Long {
        if (retryAfterMs != null && retryAfterMs > 0L) {
            return minOf(retryAfterMs, maxBackoffMs)
        }
        val shift = (attempt - 1).coerceIn(0, 20)
        val raw = baseBackoffMs.saturatingMultiply(1L shl shift)
        return minOf(raw, maxBackoffMs).coerceAtLeast(0L)
    }

    fun toJson(): String =
        synchronized(lock) {
            loadLocked()
            serializeLocked()
        }

    fun loadFromJson(raw: String) {
        synchronized(lock) {
            loaded = true
            parseIntoLocked(raw)
        }
    }

    private fun serializeLocked(): String =
        buildJsonObject {
            put("version", FORMAT_VERSION)
            pausedTokenFingerprint?.let { put("pausedTokenFingerprint", it) }
            put("entries", buildJsonArray {
                entries.forEach { item ->
                    add(buildJsonObject {
                        put("artist", item.artist)
                        put("track", item.track)
                        item.album?.let { put("album", it) }
                        item.durationMs?.let { put("durationMs", it) }
                        put("listenedAtSec", item.listenedAtSec)
                        put("startMs", item.startMs)
                        put("endMs", item.endMs)
                        put("attempts", item.attempts)
                        put("nextAttemptAtMs", item.nextAttemptAtMs)
                        item.lastError?.let { put("lastError", it) }
                        put("tokenFingerprint", item.tokenFingerprint)
                    })
                }
            })
        }.toString()

    private fun parseIntoLocked(raw: String) {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: run {
            entries.clear()
            pausedTokenFingerprint = null
            return
        }
        pausedTokenFingerprint = root["pausedTokenFingerprint"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
        val array = runCatching { root["entries"]?.jsonArray }.getOrNull() ?: run {
            entries.clear()
            return
        }
        val unique = LinkedHashMap<String, PendingListen>()
        for (element in array) {
            val obj = runCatching { element.jsonObject }.getOrNull() ?: continue
            val artist = obj["artist"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val track = obj["track"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
            val listenedAtSec = obj["listenedAtSec"]?.jsonPrimitive?.longOrNull ?: continue
            val listen = PendingListen(
                artist = artist,
                track = track,
                album = obj["album"]?.jsonPrimitive?.contentOrNull,
                durationMs = obj["durationMs"]?.jsonPrimitive?.longOrNull,
                listenedAtSec = listenedAtSec,
                startMs = obj["startMs"]?.jsonPrimitive?.longOrNull ?: (listenedAtSec * 1000L),
                endMs = obj["endMs"]?.jsonPrimitive?.longOrNull ?: (listenedAtSec * 1000L),
                attempts = (obj["attempts"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0),
                nextAttemptAtMs = (obj["nextAttemptAtMs"]?.jsonPrimitive?.longOrNull ?: 0L).coerceAtLeast(0L),
                lastError = obj["lastError"]?.jsonPrimitive?.contentOrNull,
                tokenFingerprint = obj["tokenFingerprint"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
            unique[listen.key] = listen
        }
        entries = unique.values.toMutableList()
        trimLocked()
    }

    private fun trimLocked() {
        val limit = maxEntries.coerceAtLeast(1)
        if (entries.size > limit) {
            entries = entries.takeLast(limit).toMutableList()
        }
    }

    private fun loadLocked() {
        if (loaded) return
        loaded = true
        val target = file ?: return
        if (!target.exists()) return
        val raw = runCatching { target.readText(Charsets.UTF_8) }.getOrNull() ?: return
        parseIntoLocked(raw)
    }

    private fun persistLocked() {
        val target = file ?: return
        val payload = serializeLocked()
        runCatching {
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeText(payload, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(payload, Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    private fun Long.saturatingMultiply(factor: Long): Long {
        if (this == 0L || factor == 0L) return 0L
        return if (this > Long.MAX_VALUE / factor) Long.MAX_VALUE else this * factor
    }

    companion object {
        const val MAX_ENTRIES = 200
        const val BASE_BACKOFF_MS = 30_000L
        const val MAX_BACKOFF_MS = 6L * 60L * 60L * 1000L
        const val MAX_ATTEMPTS = 8
        const val RATE_LIMIT_BACKOFF_MS = 15L * 60L * 1000L

        private const val FORMAT_VERSION = 1
        private const val OUTBOX_FILE_NAME = "listenbrainz_scrobble_outbox.json"
        private const val FINGERPRINT_BYTES = 8
        private val json = Json { ignoreUnknownKeys = true }

        fun fileFor(filesDir: File): File = File(filesDir, OUTBOX_FILE_NAME)

        fun fingerprint(secret: String): String {
            if (secret.isEmpty()) return ""
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(secret.toByteArray(Charsets.UTF_8))
            return digest.take(FINGERPRINT_BYTES).joinToString("") {
                String.format(Locale.ROOT, "%02x", it)
            }
        }
    }
}
