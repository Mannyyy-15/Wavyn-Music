package iad1tya.echo.music.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory

class ScrobbleOutboxTest {

    private fun listen(
        index: Int = 1,
        artist: String = "Artist $index",
        track: String = "Track $index",
        album: String? = "Album $index",
        durationMs: Long? = 180_000L,
        listenedAtSec: Long = 1_700_000_000L + index,
        tokenFingerprint: String = "",
    ) = PendingListen(
        artist = artist,
        track = track,
        album = album,
        durationMs = durationMs,
        listenedAtSec = listenedAtSec,
        startMs = listenedAtSec * 1000L,
        endMs = (listenedAtSec * 1000L) + (durationMs ?: 0L),
        tokenFingerprint = tokenFingerprint,
    )

    @Test
    fun enqueue_deduplicatesByKeyAndResetsRetryState() {
        val outbox = ScrobbleOutbox()
        val first = listen(index = 1, tokenFingerprint = "fp-a").copy(
            attempts = 4,
            nextAttemptAtMs = 99_999L,
            lastError = "HTTP 500",
        )

        assertTrue(outbox.enqueue(first))
        assertFalse(outbox.enqueue(first))
        assertEquals(1, outbox.pendingCount())

        val stored = outbox.snapshot().single()
        assertEquals(0, stored.attempts)
        assertEquals(0L, stored.nextAttemptAtMs)
        assertNull(stored.lastError)

        // Different token fingerprint or timestamp is treated as a distinct entry.
        assertTrue(outbox.enqueue(first.copy(tokenFingerprint = "fp-b")))
        assertTrue(outbox.enqueue(first.copy(listenedAtSec = first.listenedAtSec + 1)))
        assertEquals(3, outbox.pendingCount())
    }

    @Test
    fun enqueue_capsAtMaxEntries200DroppingOldest() {
        assertEquals(200, ScrobbleOutbox.MAX_ENTRIES)
        val outbox = ScrobbleOutbox()

        repeat(205) { i ->
            assertTrue(outbox.enqueue(listen(index = i)))
        }

        val items = outbox.snapshot()
        assertEquals(200, items.size)
        assertEquals("Track 5", items.first().track)
        assertEquals("Track 204", items.last().track)
    }

    @Test
    fun computeBackoffMs_doublesFrom30sAndCapsAt6h() {
        val outbox = ScrobbleOutbox()

        assertEquals(30_000L, ScrobbleOutbox.BASE_BACKOFF_MS)
        assertEquals(6L * 60L * 60L * 1000L, ScrobbleOutbox.MAX_BACKOFF_MS)

        assertEquals(30_000L, outbox.computeBackoffMs(0))
        assertEquals(30_000L, outbox.computeBackoffMs(1))
        assertEquals(60_000L, outbox.computeBackoffMs(2))
        assertEquals(120_000L, outbox.computeBackoffMs(3))
        assertEquals(240_000L, outbox.computeBackoffMs(4))
        assertEquals(15_360_000L, outbox.computeBackoffMs(10))
        assertEquals(21_600_000L, outbox.computeBackoffMs(11))
        assertEquals(21_600_000L, outbox.computeBackoffMs(100))

        assertEquals(900_000L, outbox.computeBackoffMs(1, retryAfterMs = 900_000L))
        assertEquals(21_600_000L, outbox.computeBackoffMs(1, retryAfterMs = 99_999_999L))
    }

    @Test
    fun jsonRoundTrip_preservesEntriesAndPauseStateAndHandlesMalformedJson() {
        val source = ScrobbleOutbox()
        val token = "secret-json-token"
        val fp = ScrobbleOutbox.fingerprint(token)
        source.enqueue(listen(index = 1, album = "LP", durationMs = 200_000L, tokenFingerprint = fp))
        source.enqueue(listen(index = 2, album = null, durationMs = null, tokenFingerprint = ""))
        source.pauseForInvalidToken(token)

        val serialized = source.toJson()
        assertFalse(serialized.contains(token))
        assertTrue(serialized.contains(fp))

        val restored = ScrobbleOutbox()
        restored.loadFromJson(serialized)
        assertEquals(source.snapshot(), restored.snapshot())
        assertTrue(restored.isPausedFor(token))
        assertFalse(restored.isPausedFor("other-token"))

        // Malformed JSON resets state cleanly without throwing.
        restored.loadFromJson("{not valid json")
        assertEquals(0, restored.pendingCount())
        assertFalse(restored.isPausedFor(token))
    }

    @Test
    fun loadFromJson_skipsInvalidRecordsAndTrimsToMaxEntries() {
        val outbox = ScrobbleOutbox(maxEntries = 2)
        val raw = """
            {
              "version": 1,
              "entries": [
                {"artist": "", "track": "SkipBlankArtist", "listenedAtSec": 100},
                {"artist": "A", "track": "", "listenedAtSec": 101},
                {"artist": "A", "track": "MissingTs"},
                {"artist": "A", "track": "One", "listenedAtSec": 102},
                {"artist": "B", "track": "Two", "listenedAtSec": 103},
                {"artist": "C", "track": "Three", "listenedAtSec": 104}
              ]
            }
        """.trimIndent()

        outbox.loadFromJson(raw)
        val items = outbox.snapshot()
        assertEquals(2, items.size)
        assertEquals("Two", items[0].track)
        assertEquals("Three", items[1].track)
    }

    @Test
    fun diskPersistence_reloadsFromTempFileWithoutLeavingTmpFile() {
        val dir = createTempDirectory("wavyn-outbox-test").toFile()
        try {
            val file = ScrobbleOutbox.fileFor(dir)
            val token = "disk-secret-token"
            val fp = ScrobbleOutbox.fingerprint(token)

            val writer = ScrobbleOutbox(file = file)
            writer.enqueue(listen(index = 7, tokenFingerprint = fp))
            writer.pauseForInvalidToken(token)

            assertTrue(file.exists())
            assertFalse(File(dir, "${file.name}.tmp").exists())
            val raw = file.readText(Charsets.UTF_8)
            assertFalse(raw.contains(token))
            assertTrue(raw.contains(fp))

            val reader = ScrobbleOutbox(file = file)
            assertEquals(1, reader.pendingCount())
            assertEquals("Track 7", reader.snapshot().single().track)
            assertTrue(reader.isPausedFor(token))

            reader.clear()
            val afterClear = ScrobbleOutbox(file = file)
            assertEquals(0, afterClear.pendingCount())
            assertFalse(afterClear.isPausedFor(token))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun flush_successDrainsQueueAndBlankTokenNoOps() = runBlocking {
        val outbox = ScrobbleOutbox()
        outbox.enqueue(listen(index = 1))
        outbox.enqueue(listen(index = 2))

        var calls = 0
        val blankResult = outbox.flush("   ") { _, _ ->
            calls++
            200
        }
        assertEquals(0, calls)
        assertEquals(OutboxFlushResult(0, 0, 0, remaining = 2, paused = false), blankResult)

        val delivered = mutableListOf<String>()
        val result = outbox.flush("valid-token") { item, tok ->
            assertEquals("valid-token", tok)
            delivered.add(item.track)
            200
        }

        assertEquals(listOf("Track 1", "Track 2"), delivered)
        assertEquals(OutboxFlushResult(sent = 2, dropped = 0, retrying = 0, remaining = 0, paused = false), result)
        assertEquals(0, outbox.pendingCount())
    }

    @Test
    fun flush_transientFailureRetriesWithExponentialBackoffAndDropsAtMaxAttempts() = runBlocking {
        var now = 1_000_000L
        val outbox = ScrobbleOutbox(clock = { now }, maxAttempts = 3)
        outbox.enqueue(listen(index = 1))

        var calls = 0
        val first = outbox.flush("tok") { _, _ ->
            calls++
            500
        }
        assertEquals(OutboxFlushResult(sent = 0, dropped = 0, retrying = 1, remaining = 1, paused = false), first)
        assertEquals(1, outbox.snapshot().single().attempts)
        assertEquals(now + 30_000L, outbox.snapshot().single().nextAttemptAtMs)
        assertEquals("HTTP 500", outbox.snapshot().single().lastError)

        // Not due yet: sender must not be invoked.
        now += 29_999L
        val skipped = outbox.flush("tok") { _, _ ->
            calls++
            200
        }
        assertEquals(1, calls)
        assertEquals(OutboxFlushResult(sent = 0, dropped = 0, retrying = 0, remaining = 1, paused = false), skipped)

        // Due again: second failure throws IOException -> 60s backoff.
        now += 1L
        val second = outbox.flush("tok") { _, _ ->
            calls++
            throw IOException("offline")
        }
        assertEquals(2, calls)
        assertEquals(OutboxFlushResult(sent = 0, dropped = 0, retrying = 1, remaining = 1, paused = false), second)
        assertEquals(2, outbox.snapshot().single().attempts)
        assertEquals(now + 60_000L, outbox.snapshot().single().nextAttemptAtMs)
        assertEquals("network error", outbox.snapshot().single().lastError)

        // Third failure reaches maxAttempts = 3 and drops the item.
        now += 60_000L
        val third = outbox.flush("tok") { _, _ ->
            calls++
            ListenBrainzManager.HTTP_TRANSPORT_FAILURE
        }
        assertEquals(3, calls)
        assertEquals(OutboxFlushResult(sent = 0, dropped = 1, retrying = 0, remaining = 0, paused = false), third)
        assertEquals(0, outbox.pendingCount())
    }

    @Test
    fun flush_rateLimitUses15MinBackoffAndPermanent4xxDropsImmediately() = runBlocking {
        val now = 5_000_000L
        val outbox = ScrobbleOutbox(clock = { now })
        outbox.enqueue(listen(index = 1))
        outbox.enqueue(listen(index = 2))

        val result = outbox.flush("tok") { item, _ ->
            if (item.track == "Track 1") 429 else 400
        }

        assertEquals(OutboxFlushResult(sent = 0, dropped = 1, retrying = 1, remaining = 1, paused = false), result)
        val remaining = outbox.snapshot().single()
        assertEquals("Track 1", remaining.track)
        assertEquals(now + ScrobbleOutbox.RATE_LIMIT_BACKOFF_MS, remaining.nextAttemptAtMs)
        assertEquals("HTTP 429", remaining.lastError)
    }

    @Test
    fun flush_401PausesWithoutStoringRawTokenUntilTokenChanges() = runBlocking {
        val dir = createTempDirectory("wavyn-outbox-401-test").toFile()
        try {
            val file = ScrobbleOutbox.fileFor(dir)
            val badToken = "bad-secret-token-123"
            val newToken = "fresh-secret-token-456"
            val badFp = ScrobbleOutbox.fingerprint(badToken)
            val outbox = ScrobbleOutbox(file = file)

            outbox.enqueue(listen(index = 1, tokenFingerprint = ""))
            outbox.enqueue(listen(index = 2, tokenFingerprint = ""))

            var calls = 0
            val first = outbox.flush(badToken) { _, _ ->
                calls++
                401
            }
            // Stops immediately on 401 without attempting Track 2.
            assertEquals(1, calls)
            assertEquals(OutboxFlushResult(sent = 0, dropped = 0, retrying = 0, remaining = 2, paused = true), first)
            assertTrue(outbox.isPausedFor(badToken))
            assertFalse(outbox.isPausedFor(newToken))
            assertEquals("HTTP 401", outbox.snapshot().first().lastError)

            val persisted = file.readText(Charsets.UTF_8)
            assertFalse(persisted.contains(badToken))
            assertTrue(persisted.contains(badFp))

            // Same token stays paused and skips sender.
            val pausedAgain = outbox.flush(badToken) { _, _ ->
                calls++
                200
            }
            assertEquals(1, calls)
            assertEquals(OutboxFlushResult(sent = 0, dropped = 0, retrying = 0, remaining = 2, paused = true), pausedAgain)

            // Changing token clears pause and delivers unscoped entries.
            val resumed = outbox.flush(newToken) { _, tok ->
                assertEquals(newToken, tok)
                calls++
                200
            }
            assertEquals(3, calls)
            assertFalse(outbox.isPausedFor(badToken))
            assertEquals(OutboxFlushResult(sent = 2, dropped = 0, retrying = 0, remaining = 0, paused = false), resumed)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun flush_prunesEntriesScopedToPreviousTokenWhenTokenChanges() = runBlocking {
        val oldToken = "old-account-token"
        val newToken = "new-account-token"
        val outbox = ScrobbleOutbox()
        outbox.enqueue(listen(index = 1, tokenFingerprint = ScrobbleOutbox.fingerprint(oldToken)))
        outbox.enqueue(listen(index = 2, tokenFingerprint = ScrobbleOutbox.fingerprint(newToken)))
        outbox.pauseForInvalidToken(oldToken)

        val delivered = mutableListOf<String>()
        val result = outbox.flush(newToken) { item, _ ->
            delivered.add(item.track)
            200
        }

        assertFalse(outbox.isPausedFor(oldToken))
        assertEquals(listOf("Track 2"), delivered)
        assertEquals(OutboxFlushResult(sent = 1, dropped = 0, retrying = 0, remaining = 0, paused = false), result)
    }

    @Test
    fun flush_rethrowsCancellationException() = runBlocking {
        val outbox = ScrobbleOutbox()
        outbox.enqueue(listen(index = 1))

        try {
            outbox.flush("tok") { _, _ ->
                throw CancellationException("cancelled")
            }
            fail("Expected CancellationException to propagate")
        } catch (_: CancellationException) {
            // Expected.
        }
        assertEquals(1, outbox.pendingCount())
    }
}
