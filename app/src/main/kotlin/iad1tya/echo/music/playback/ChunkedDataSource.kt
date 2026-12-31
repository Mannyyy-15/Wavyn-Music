package iad1tya.echo.music.playback

import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import iad1tya.echo.music.utils.YTPlayerUtils
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.io.InterruptedIOException
import java.util.Locale

/**
 * Fetches a stream as a run of bounded HTTP range requests instead of one open-ended read.
 *
 * googlevideo throttles unbounded responses down to roughly playback bitrate, whereas bounded
 * ranges are served at line rate. Transparent to [androidx.media3.datasource.cache.CacheDataSource]
 * and ExoPlayer above it.
 */
@UnstableApi
class ChunkedDataSource(
    private val upstream: DataSource,
    private val chunkBytes: Long = DEFAULT_CHUNK_BYTES,
) : DataSource {

    private var baseSpec: DataSpec? = null
    private var position = 0L
    private var bytesRemaining = 0L
    private var chunkRemaining = 0L
    private var chunkOpen = false
    private var rangeBytes = chunkBytes

    /** True when the URI has no `clen` and must be forwarded as-is. */
    private var passthrough = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val scheme = dataSpec.uri.scheme?.lowercase(Locale.ROOT)
        if (scheme !in HTTP_SCHEMES) {
            throw IOException("Unresolved stream URI scheme: ${dataSpec.uri.scheme}")
        }
        baseSpec = dataSpec
        position = dataSpec.position

        val total = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        if (total == null) {
            passthrough = true
            try {
                val opened = upstream.open(dataSpec)
                chunkOpen = true
                return opened
            } catch (e: Exception) {
                if (e !is InterruptedIOException) {
                    val who = dataSpec.uri.host ?: dataSpec.uri.toString().take(120)
                    Log.w(TAG, "$who refused the stream: ${e.message}")
                    report(dataSpec, e)
                }
                throw e
            }
        }

        passthrough = false
        val end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            total
        } else {
            minOf(total, position + dataSpec.length)
        }
        bytesRemaining = (end - position).coerceAtLeast(0L)
        rangeBytes = minOf(chunkBytes, rangeBytesFor(dataSpec.uri.toString()))
        if (bytesRemaining > 0) openChunk()
        return bytesRemaining
    }

    private fun openChunk() {
        val length = minOf(rangeBytes, bytesRemaining)
        val spec = requireNotNull(baseSpec).buildUpon()
            .setPosition(position)
            .setLength(length)
            .build()
        try {
            upstream.open(spec)
        } catch (e: Exception) {
            if (e !is InterruptedIOException) {
                Log.w(
                    TAG,
                    "range $position-${position + length - 1} refused for " +
                        "${spec.uri.getQueryParameter("c")}: ${e.message}",
                )
                report(spec, e)
            }
            throw e
        }
        chunkRemaining = length
        chunkOpen = true
    }

    private fun report(spec: DataSpec, e: Exception) {
        if (e is HttpDataSource.InvalidResponseCodeException && e.responseCode in REFUSAL_CODES) {
            YTPlayerUtils.markStreamClientFailedByUrl(
                url = spec.uri.toString(),
                httpStatusCode = e.responseCode,
                videoIdHint = spec.key,
            )
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (passthrough) return upstream.read(buffer, offset, length)
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        // Re-open truncated ranges (up to MAX_EMPTY_RANGES) so transient short reads recover
        // without hanging indefinitely on a dead connection.
        repeat(MAX_EMPTY_RANGES) {
            if (chunkRemaining == 0L) {
                closeChunk()
                openChunk()
            }
            val read = upstream.read(buffer, offset, minOf(length.toLong(), chunkRemaining).toInt())
            if (read != C.RESULT_END_OF_INPUT) {
                position += read
                chunkRemaining -= read
                bytesRemaining -= read
                return read
            }
            chunkRemaining = 0L
        }
        throw IOException("Upstream ended prematurely at position $position with $bytesRemaining bytes remaining")
    }

    private fun closeChunk() {
        if (chunkOpen) {
            upstream.close()
            chunkOpen = false
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: baseSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        closeChunk()
        baseSpec = null
        bytesRemaining = 0L
        chunkRemaining = 0L
    }

    companion object {
        private const val TAG = "ChunkedDataSource"

        /** Default bounded range size for googlevideo reads (1 MiB). */
        const val DEFAULT_CHUNK_BYTES = 1024L * 1024L

        /** Narrower range size for clients that reject or throttle 1 MiB ranges (512 KiB). */
        const val NARROW_CHUNK_BYTES = 512L * 1024L

        /** Enough to ride out a truncated range without spinning on a dead stream. */
        private const val MAX_EMPTY_RANGES = 3

        private val REFUSAL_CODES = setOf(403, 404, 410)
        private val HTTP_SCHEMES = setOf("http", "https")

        /** Largest single range googlevideo reliably serves for [url]'s client. */
        fun rangeBytesFor(url: String): Long {
            val parsed = url.toHttpUrlOrNull() ?: return Long.MAX_VALUE
            if (!parsed.host.endsWith("googlevideo.com")) return Long.MAX_VALUE
            val name = parsed.queryParameter("c")?.uppercase(Locale.ROOT)
            return if (name == "ANDROID_VR" || name?.startsWith("TVHTML5_SIMPLY") == true) {
                NARROW_CHUNK_BYTES
            } else {
                DEFAULT_CHUNK_BYTES
            }
        }
    }

    /** Wraps [upstream]'s sources so googlevideo reads are split into bounded ranges. */
    class Factory(
        private val upstream: DataSource.Factory,
        private val chunkBytes: Long = DEFAULT_CHUNK_BYTES,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            ChunkedDataSource(upstream.createDataSource(), chunkBytes)
    }
}
