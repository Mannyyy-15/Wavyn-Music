package iad1tya.echo.music.playback

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StreamChoiceTest {

    @Before
    fun setUp() {
        StreamChoice.clear()
    }

    @After
    fun tearDown() {
        StreamChoice.clear()
    }

    @Test
    fun rememberAndOf_storesAndReturnsAllFieldsAndDefaults() {
        val now = 10_000L
        StreamChoice.remember(
            videoId = "vid-full",
            url = "https://example.com/audio.webm",
            mimeType = "audio/webm",
            itag = 251,
            clientName = "ANDROID_VR",
            substituted = true,
            nowMs = now,
        )
        StreamChoice.remember(
            videoId = "vid-defaults",
            url = "https://example.com/audio.m4a",
            mimeType = "audio/mp4",
            nowMs = now + 5L,
        )

        assertEquals(
            StreamChoice.Choice(
                url = "https://example.com/audio.webm",
                mimeType = "audio/webm",
                itag = 251,
                clientName = "ANDROID_VR",
                substituted = true,
                savedAtMs = now,
            ),
            StreamChoice.of("vid-full", nowMs = now),
        )
        assertEquals(
            StreamChoice.Choice(
                url = "https://example.com/audio.m4a",
                mimeType = "audio/mp4",
                itag = null,
                clientName = null,
                substituted = false,
                savedAtMs = now + 5L,
            ),
            StreamChoice.of("vid-defaults", nowMs = now + 5L),
        )
    }

    @Test
    fun rememberAndOf_ignoreBlankIdsAndBlankUrls() {
        StreamChoice.remember("vid-1", "https://example.com/valid.webm", "audio/webm", nowMs = 1_000L)
        StreamChoice.remember("", "https://example.com/a.webm", "audio/webm", nowMs = 1_000L)
        StreamChoice.remember("   ", "https://example.com/b.webm", "audio/webm", nowMs = 1_000L)
        StreamChoice.remember("vid-1", "", "audio/webm", nowMs = 2_000L)
        StreamChoice.remember("vid-1", "   ", "audio/webm", nowMs = 2_000L)
        StreamChoice.remember("vid-2", "", "audio/webm", nowMs = 2_000L)

        assertNull(StreamChoice.of("", nowMs = 1_000L))
        assertNull(StreamChoice.of("   ", nowMs = 1_000L))
        assertNull(StreamChoice.of("vid-2", nowMs = 2_000L))
        assertEquals("https://example.com/valid.webm", StreamChoice.of("vid-1", nowMs = 2_000L)?.url)
        assertEquals(1_000L, StreamChoice.of("vid-1", nowMs = 2_000L)?.savedAtMs)
    }

    @Test
    fun remember_overwritesExistingEntryForSameVideoId() {
        StreamChoice.remember(
            videoId = "vid-1",
            url = "https://example.com/old.webm",
            mimeType = "audio/webm",
            itag = 251,
            clientName = "OLD",
            substituted = true,
            nowMs = 1_000L,
        )
        StreamChoice.remember(
            videoId = "vid-1",
            url = "https://example.com/new.m4a",
            mimeType = "audio/mp4",
            itag = 140,
            clientName = "NEW",
            substituted = false,
            nowMs = 5_000L,
        )

        assertEquals(
            StreamChoice.Choice(
                url = "https://example.com/new.m4a",
                mimeType = "audio/mp4",
                itag = 140,
                clientName = "NEW",
                substituted = false,
                savedAtMs = 5_000L,
            ),
            StreamChoice.of("vid-1", nowMs = 5_000L),
        )
    }

    @Test
    fun of_expiresStrictlyAfterFifteenMinuteTtl() {
        val savedAt = 1_000L
        assertEquals(15 * 60_000L, StreamChoice.TTL_MS)
        StreamChoice.remember("vid-ttl", "https://example.com/a.webm", "audio/webm", nowMs = savedAt)

        assertNotNull(StreamChoice.of("vid-ttl", nowMs = savedAt + StreamChoice.TTL_MS))
        assertNull(StreamChoice.of("vid-ttl", nowMs = savedAt + StreamChoice.TTL_MS + 1L))
        // Entry was evicted on expiry check, so it stays absent even at an earlier timestamp.
        assertNull(StreamChoice.of("vid-ttl", nowMs = savedAt))
    }

    @Test
    fun remember_evictsLeastRecentlyUsedPastMaxRemembered() {
        val now = 1_000L
        for (i in 0 until StreamChoice.MAX_REMEMBERED) {
            StreamChoice.remember("vid-$i", "https://example.com/$i.webm", "audio/webm", nowMs = now)
        }

        // Touch vid-0 so vid-1 becomes the least recently used entry.
        assertNotNull(StreamChoice.of("vid-0", nowMs = now))

        StreamChoice.remember(
            "vid-${StreamChoice.MAX_REMEMBERED}",
            "https://example.com/overflow.webm",
            "audio/webm",
            nowMs = now,
        )

        assertNotNull(StreamChoice.of("vid-0", nowMs = now))
        assertNull(StreamChoice.of("vid-1", nowMs = now))
        for (i in 2..StreamChoice.MAX_REMEMBERED) {
            assertNotNull("Expected vid-$i to remain cached", StreamChoice.of("vid-$i", nowMs = now))
        }
    }

    @Test
    fun remember_prunesExpiredEntriesBeforeLruEviction() {
        val t0 = 1_000L
        StreamChoice.remember("fresh-eldest", "https://example.com/fresh.webm", "audio/webm", nowMs = t0 + 100L)
        StreamChoice.remember("expired-newest", "https://example.com/old.webm", "audio/webm", nowMs = t0)
        // Touch expired-newest while it is still valid so it sits ahead of fresh-eldest in LRU order.
        assertNotNull(StreamChoice.of("expired-newest", nowMs = t0 + 50L))

        val afterExpiry = t0 + StreamChoice.TTL_MS + 1L
        for (i in 1 until StreamChoice.MAX_REMEMBERED) {
            StreamChoice.remember("new-$i", "https://example.com/new-$i.webm", "audio/webm", nowMs = afterExpiry)
        }

        assertNotNull(StreamChoice.of("fresh-eldest", nowMs = afterExpiry))
        assertNull(StreamChoice.of("expired-newest", nowMs = afterExpiry))
        for (i in 1 until StreamChoice.MAX_REMEMBERED) {
            assertNotNull("Expected new-$i to remain cached", StreamChoice.of("new-$i", nowMs = afterExpiry))
        }
    }

    @Test
    fun isSubstitute_reflectsFlagAndTtlExpiry() {
        val t0 = 2_000L
        assertFalse(StreamChoice.isSubstitute("missing", nowMs = t0))
        assertFalse(StreamChoice.isSubstitute("   ", nowMs = t0))

        StreamChoice.remember(
            "vid-direct",
            "https://example.com/direct.webm",
            "audio/webm",
            substituted = false,
            nowMs = t0,
        )
        StreamChoice.remember(
            "vid-sub",
            "https://example.com/sub.m4a",
            "audio/mp4",
            substituted = true,
            nowMs = t0,
        )

        assertFalse(StreamChoice.isSubstitute("vid-direct", nowMs = t0))
        assertTrue(StreamChoice.isSubstitute("vid-sub", nowMs = t0 + StreamChoice.TTL_MS))
        assertFalse(StreamChoice.isSubstitute("vid-sub", nowMs = t0 + StreamChoice.TTL_MS + 1L))
    }

    @Test
    fun forget_removesOnlyTargetChoiceAndKeepsRefusal() {
        val t0 = 5_000L
        StreamChoice.remember("vid-a", "https://example.com/a.webm", "audio/webm", substituted = true, nowMs = t0)
        StreamChoice.remember("vid-b", "https://example.com/b.webm", "audio/webm", nowMs = t0)
        StreamChoice.refuseSubstitutes("vid-a", nowMs = t0)

        StreamChoice.forget("   ")
        StreamChoice.forget("vid-missing")
        StreamChoice.forget("vid-a")

        assertNull(StreamChoice.of("vid-a", nowMs = t0))
        assertFalse(StreamChoice.isSubstitute("vid-a", nowMs = t0))
        assertTrue(StreamChoice.substitutesRefused("vid-a", nowMs = t0))
        assertNotNull(StreamChoice.of("vid-b", nowMs = t0))
    }

    @Test
    fun refuseSubstitutes_expiresStrictlyAfterTenMinuteTtl() {
        val t0 = 3_000L
        assertEquals(10 * 60_000L, StreamChoice.REFUSAL_TTL_MS)
        assertFalse(StreamChoice.substitutesRefused("missing", nowMs = t0))
        assertFalse(StreamChoice.substitutesRefused("   ", nowMs = t0))

        StreamChoice.refuseSubstitutes("   ", nowMs = t0)
        StreamChoice.refuseSubstitutes("vid-refuse", nowMs = t0)

        assertFalse(StreamChoice.substitutesRefused("   ", nowMs = t0))
        assertTrue(StreamChoice.substitutesRefused("vid-refuse", nowMs = t0))
        assertTrue(StreamChoice.substitutesRefused("vid-refuse", nowMs = t0 + StreamChoice.REFUSAL_TTL_MS))
        assertFalse(StreamChoice.substitutesRefused("vid-refuse", nowMs = t0 + StreamChoice.REFUSAL_TTL_MS + 1L))
        // Entry was removed on expiry check.
        assertFalse(StreamChoice.substitutesRefused("vid-refuse", nowMs = t0))
    }

    @Test
    fun refuseSubstitutes_evictsLeastRecentlyUsedPastMaxRemembered() {
        val now = 4_000L
        for (i in 0 until StreamChoice.MAX_REMEMBERED) {
            StreamChoice.refuseSubstitutes("ref-$i", nowMs = now)
        }

        // Touch ref-0 so ref-1 becomes the least recently used entry.
        assertTrue(StreamChoice.substitutesRefused("ref-0", nowMs = now))

        StreamChoice.refuseSubstitutes("ref-${StreamChoice.MAX_REMEMBERED}", nowMs = now)

        assertTrue(StreamChoice.substitutesRefused("ref-0", nowMs = now))
        assertFalse(StreamChoice.substitutesRefused("ref-1", nowMs = now))
        for (i in 2..StreamChoice.MAX_REMEMBERED) {
            assertTrue("Expected ref-$i to remain refused", StreamChoice.substitutesRefused("ref-$i", nowMs = now))
        }
    }

    @Test
    fun clear_removesChoicesAndSubstituteRefusals() {
        val now = 9_000L
        StreamChoice.remember("vid-1", "https://example.com/1.webm", "audio/webm", substituted = true, nowMs = now)
        StreamChoice.refuseSubstitutes("vid-1", nowMs = now)
        StreamChoice.refuseSubstitutes("vid-2", nowMs = now)

        StreamChoice.clear()

        assertNull(StreamChoice.of("vid-1", nowMs = now))
        assertFalse(StreamChoice.isSubstitute("vid-1", nowMs = now))
        assertFalse(StreamChoice.substitutesRefused("vid-1", nowMs = now))
        assertFalse(StreamChoice.substitutesRefused("vid-2", nowMs = now))
    }
}
