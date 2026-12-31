package iad1tya.echo.music.playback

import kotlin.math.ceil

/**
 * Pure-JVM protocol and sizing helpers for bounded HTTP range buffering.
 *
 * Kept free of Android framework dependencies so unit tests execute directly on the JVM.
 */
object SmartBufferProtocol {
    data class ParsedRange(
        val start: Long,
        val end: Long,
        val total: Long,
    )

    data class BufferProfile(
        val chunkBytes: Int,
        val maxParallelRanges: Int,
        val maxPrefetchBytes: Long,
    )

    /** Extracts a positive `clen=` byte length from a URL's query string, or `null` if missing/invalid. */
    fun contentLengthFromQuery(url: String): Long? {
        val query = url.substringAfter('?', "").substringBefore('#')
        if (query.isEmpty()) return null
        return query.split('&').firstNotNullOfOrNull { pair ->
            if (pair.substringBefore('=') != "clen") return@firstNotNullOfOrNull null
            pair.substringAfter('=', "").toLongOrNull()?.takeIf { it > 0L }
        }
    }

    /** Parses an HTTP `Content-Range: bytes start-end/total` header with bounds validation. */
    fun parseContentRange(header: String?): ParsedRange? {
        if (header.isNullOrBlank()) return null
        val trimmed = header.trim()
        if (!trimmed.startsWith("bytes ", ignoreCase = true)) return null
        val body = trimmed.substringAfter(' ', "").trim()
        val slashIdx = body.indexOf('/')
        if (slashIdx <= 0 || slashIdx == body.lastIndex) return null
        val rangePart = body.substring(0, slashIdx)
        val total = body.substring(slashIdx + 1).toLongOrNull() ?: return null
        val dashIdx = rangePart.indexOf('-')
        if (dashIdx <= 0 || dashIdx == rangePart.lastIndex) return null
        val start = rangePart.substring(0, dashIdx).toLongOrNull() ?: return null
        val end = rangePart.substring(dashIdx + 1).toLongOrNull() ?: return null
        if (start < 0L || end < start || total <= 0L || end >= total) return null
        return ParsedRange(start = start, end = end, total = total)
    }

    /**
     * Computes range chunk size, request parallelism, and prefetch ceiling for the current network
     * mode, smart-buffer toggle, and stream bitrate.
     */
    fun profileFor(
        metered: Boolean,
        smartEnabled: Boolean,
        bitrateBps: Long,
    ): BufferProfile {
        if (!smartEnabled) {
            return if (metered) {
                BufferProfile(
                    chunkBytes = DISABLED_METERED_CHUNK_BYTES,
                    maxParallelRanges = 1,
                    maxPrefetchBytes = DISABLED_METERED_PREFETCH_BYTES,
                )
            } else {
                BufferProfile(
                    chunkBytes = DISABLED_UNMETERED_CHUNK_BYTES,
                    maxParallelRanges = 1,
                    maxPrefetchBytes = DISABLED_UNMETERED_PREFETCH_BYTES,
                )
            }
        }

        val bytesPerSecond = bitrateBps.coerceAtLeast(0L) / 8.0
        return if (metered) {
            val chunk = if (bytesPerSecond > 0.0) {
                ceil(bytesPerSecond * TARGET_CHUNK_SECONDS)
                    .toLong()
                    .coerceIn(METERED_MIN_CHUNK_BYTES.toLong(), METERED_MAX_CHUNK_BYTES.toLong())
                    .toInt()
            } else {
                METERED_MIN_CHUNK_BYTES
            }
            val prefetch = if (bytesPerSecond > 0.0) {
                ceil(bytesPerSecond * METERED_PREFETCH_SECONDS)
                    .toLong()
                    .coerceIn(METERED_MIN_PREFETCH_BYTES, METERED_MAX_PREFETCH_BYTES)
            } else {
                METERED_MIN_PREFETCH_BYTES
            }
            BufferProfile(
                chunkBytes = chunk,
                maxParallelRanges = 1,
                maxPrefetchBytes = prefetch,
            )
        } else {
            val chunk = if (bytesPerSecond > 0.0) {
                ceil(bytesPerSecond * TARGET_CHUNK_SECONDS)
                    .toLong()
                    .coerceIn(UNMETERED_MIN_CHUNK_BYTES.toLong(), UNMETERED_MAX_CHUNK_BYTES.toLong())
                    .toInt()
            } else {
                UNMETERED_MIN_CHUNK_BYTES
            }
            val parallel = if (bitrateBps > HIGH_BITRATE_THRESHOLD_BPS) 4 else 2
            val prefetch = if (bytesPerSecond > 0.0) {
                ceil(bytesPerSecond * UNMETERED_PREFETCH_SECONDS)
                    .toLong()
                    .coerceIn(UNMETERED_MIN_PREFETCH_BYTES, UNMETERED_MAX_PREFETCH_BYTES)
            } else {
                UNMETERED_MIN_PREFETCH_BYTES
            }
            BufferProfile(
                chunkBytes = chunk,
                maxParallelRanges = parallel,
                maxPrefetchBytes = prefetch,
            )
        }
    }

    /** Returns the next inclusive HTTP byte range `[offset, end]`, or `null` when out of bounds. */
    fun nextWindow(offset: Long, totalBytes: Long, chunkBytes: Int): LongRange? {
        if (offset < 0L || totalBytes <= 0L || chunkBytes <= 0 || offset >= totalBytes) return null
        val remaining = totalBytes - offset
        val length = minOf(remaining, chunkBytes.toLong())
        return offset..(offset + length - 1L)
    }

    /**
     * Checks leading magic bytes for recognized audio containers so HTML/JSON error bodies served
     * with HTTP 200 are never treated as valid audio.
     *
     * Recognizes ftyp/M4A, EBML/WebM, ID3/MP3/ADTS sync, OggS, and fLaC.
     */
    fun looksLikeAudio(prefix: ByteArray): Boolean {
        if (prefix.size < 2) return false
        val b0 = prefix[0].toInt() and 0xFF
        val b1 = prefix[1].toInt() and 0xFF

        // MPEG audio (MP3) / ADTS AAC frame sync: 11 set sync bits and non-reserved MPEG version.
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0 && (b1 and 0x18) != 0x08) {
            return true
        }

        if (prefix.size >= 3 && prefix[0] == 'I'.code.toByte() &&
            prefix[1] == 'D'.code.toByte() && prefix[2] == '3'.code.toByte()
        ) {
            return true
        }

        if (prefix.size < 4) return false

        // EBML (WebM / Matroska)
        if (b0 == 0x1A && b1 == 0x45 &&
            (prefix[2].toInt() and 0xFF) == 0xDF &&
            (prefix[3].toInt() and 0xFF) == 0xA3
        ) {
            return true
        }

        // fLaC
        if (matchesAscii(prefix, 0, "fLaC")) return true

        // OggS
        if (matchesAscii(prefix, 0, "OggS")) return true

        // ISO Base Media (M4A / MP4): 4-byte box size followed by "ftyp".
        if (prefix.size >= 8 && matchesAscii(prefix, 4, "ftyp")) return true

        return false
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, token: String): Boolean {
        if (offset < 0 || offset + token.length > bytes.size) return false
        for (i in token.indices) {
            if (bytes[offset + i].toInt() != token[i].code) return false
        }
        return true
    }

    private const val TARGET_CHUNK_SECONDS = 4.0
    private const val METERED_PREFETCH_SECONDS = 20.0
    private const val UNMETERED_PREFETCH_SECONDS = 30.0
    private const val HIGH_BITRATE_THRESHOLD_BPS = 512_000L

    private const val DISABLED_METERED_CHUNK_BYTES = 256 * 1024
    private const val DISABLED_UNMETERED_CHUNK_BYTES = 512 * 1024
    private const val DISABLED_METERED_PREFETCH_BYTES = 1L * 1024 * 1024
    private const val DISABLED_UNMETERED_PREFETCH_BYTES = 4L * 1024 * 1024

    private const val METERED_MIN_CHUNK_BYTES = 256 * 1024
    private const val METERED_MAX_CHUNK_BYTES = 512 * 1024
    private const val METERED_MIN_PREFETCH_BYTES = 2L * 1024 * 1024
    private const val METERED_MAX_PREFETCH_BYTES = 4L * 1024 * 1024

    private const val UNMETERED_MIN_CHUNK_BYTES = 512 * 1024
    private const val UNMETERED_MAX_CHUNK_BYTES = 2 * 1024 * 1024
    private const val UNMETERED_MIN_PREFETCH_BYTES = 8L * 1024 * 1024
    private const val UNMETERED_MAX_PREFETCH_BYTES = 16L * 1024 * 1024
}
