package iad1tya.echo.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartBufferProtocolTest {

    @Test
    fun contentLengthFromQuery_extractsPositiveClenAndIgnoresFragment() {
        assertEquals(
            1_234_567L,
            SmartBufferProtocol.contentLengthFromQuery(
                "https://example.com/videoplayback?mime=audio%2Fwebm&clen=1234567&itag=251",
            ),
        )
        assertEquals(
            999L,
            SmartBufferProtocol.contentLengthFromQuery(
                "https://example.com/videoplayback?clen=999#section",
            ),
        )
        assertEquals(
            2_048L,
            SmartBufferProtocol.contentLengthFromQuery(
                "https://example.com/videoplayback?clen=bad&clen=2048",
            ),
        )
    }

    @Test
    fun contentLengthFromQuery_returnsNullWhenMissingOrInvalid() {
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback#clen=512"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?itag=251"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?myclen=100"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?clen=0"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?clen=-42"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?clen=abc"))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?clen="))
        assertNull(SmartBufferProtocol.contentLengthFromQuery("https://example.com/videoplayback?clen&itag=251"))
    }

    @Test
    fun parseContentRange_parsesValidHeadersCaseInsensitively() {
        assertEquals(
            SmartBufferProtocol.ParsedRange(start = 0L, end = 99L, total = 1_000L),
            SmartBufferProtocol.parseContentRange("bytes 0-99/1000"),
        )
        assertEquals(
            SmartBufferProtocol.ParsedRange(start = 10L, end = 20L, total = 30L),
            SmartBufferProtocol.parseContentRange("  BYTES 10-20/30  "),
        )
        assertEquals(
            SmartBufferProtocol.ParsedRange(start = 0L, end = 0L, total = 1L),
            SmartBufferProtocol.parseContentRange("bytes 0-0/1"),
        )
        assertEquals(
            SmartBufferProtocol.ParsedRange(start = 99L, end = 99L, total = 100L),
            SmartBufferProtocol.parseContentRange("bytes 99-99/100"),
        )
    }

    @Test
    fun parseContentRange_rejectsWildcardsMalformedAndOutOfBoundsValues() {
        assertNull(SmartBufferProtocol.parseContentRange(null))
        assertNull(SmartBufferProtocol.parseContentRange(""))
        assertNull(SmartBufferProtocol.parseContentRange("   "))

        // Wildcards
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-99/*"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes */1000"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes */*"))

        // Malformed syntax
        assertNull(SmartBufferProtocol.parseContentRange("items 0-99/1000"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes0-99/1000"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-99"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0/100"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes -99/100"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-/100"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-99/"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes a-b/c"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-99/100 extra"))

        // Bounds errors
        assertNull(SmartBufferProtocol.parseContentRange("bytes -1-5/10"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 10-5/100"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-0/0"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-0/-5"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 0-100/100"))
        assertNull(SmartBufferProtocol.parseContentRange("bytes 50-105/100"))
    }

    @Test
    fun profileFor_smartDisabledUsesFixedProfilesRegardlessOfBitrate() {
        val meteredExpected = SmartBufferProtocol.BufferProfile(
            chunkBytes = 256 * 1024,
            maxParallelRanges = 1,
            maxPrefetchBytes = 1L * 1024 * 1024,
        )
        val unmeteredExpected = SmartBufferProtocol.BufferProfile(
            chunkBytes = 512 * 1024,
            maxParallelRanges = 1,
            maxPrefetchBytes = 4L * 1024 * 1024,
        )

        for (bitrate in listOf(-100L, 0L, 128_000L, 1_411_200L)) {
            assertEquals(meteredExpected, SmartBufferProtocol.profileFor(metered = true, smartEnabled = false, bitrateBps = bitrate))
            assertEquals(unmeteredExpected, SmartBufferProtocol.profileFor(metered = false, smartEnabled = false, bitrateBps = bitrate))
        }
    }

    @Test
    fun profileFor_smartEnabledMeteredScalesAndClampsWithSingleRange() {
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 256 * 1024,
                maxParallelRanges = 1,
                maxPrefetchBytes = 2L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = true, smartEnabled = true, bitrateBps = 0L),
        )
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 256 * 1024,
                maxParallelRanges = 1,
                maxPrefetchBytes = 2L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = true, smartEnabled = true, bitrateBps = -500L),
        )
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 256 * 1024,
                maxParallelRanges = 1,
                maxPrefetchBytes = 2L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = true, smartEnabled = true, bitrateBps = 128_000L),
        )
        // 1_000_000 bps = 125_000 B/s -> 4s = 500_000 B, 20s = 2_500_000 B (both inside clamps).
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 500_000,
                maxParallelRanges = 1,
                maxPrefetchBytes = 2_500_000L,
            ),
            SmartBufferProtocol.profileFor(metered = true, smartEnabled = true, bitrateBps = 1_000_000L),
        )
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 512 * 1024,
                maxParallelRanges = 1,
                maxPrefetchBytes = 4L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = true, smartEnabled = true, bitrateBps = 2_000_000L),
        )
    }

    @Test
    fun profileFor_smartEnabledUnmeteredScalesClampsAndSwitchesParallelism() {
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 512 * 1024,
                maxParallelRanges = 2,
                maxPrefetchBytes = 8L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 0L),
        )
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 512 * 1024,
                maxParallelRanges = 2,
                maxPrefetchBytes = 8L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 128_000L),
        )
        // Threshold is strictly > 512_000 bps.
        assertEquals(
            2,
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 512_000L).maxParallelRanges,
        )
        assertEquals(
            4,
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 512_001L).maxParallelRanges,
        )
        // 3_200_000 bps = 400_000 B/s -> 4s = 1_600_000 B, 30s = 12_000_000 B (both inside clamps).
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 1_600_000,
                maxParallelRanges = 4,
                maxPrefetchBytes = 12_000_000L,
            ),
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 3_200_000L),
        )
        assertEquals(
            SmartBufferProtocol.BufferProfile(
                chunkBytes = 2 * 1024 * 1024,
                maxParallelRanges = 4,
                maxPrefetchBytes = 16L * 1024 * 1024,
            ),
            SmartBufferProtocol.profileFor(metered = false, smartEnabled = true, bitrateBps = 10_000_000L),
        )
    }

    @Test
    fun nextWindow_coversStartMiddleTailAndExactBoundaries() {
        assertEquals(0L..255L, SmartBufferProtocol.nextWindow(0L, 1_000L, 256))
        assertEquals(256L..511L, SmartBufferProtocol.nextWindow(256L, 1_000L, 256))
        assertEquals(768L..999L, SmartBufferProtocol.nextWindow(768L, 1_000L, 256))
        assertEquals(999L..999L, SmartBufferProtocol.nextWindow(999L, 1_000L, 256))
        assertEquals(0L..255L, SmartBufferProtocol.nextWindow(0L, 256L, 256))
    }

    @Test
    fun nextWindow_rejectsOutOfBoundsAndInvalidInputs() {
        assertNull(SmartBufferProtocol.nextWindow(1_000L, 1_000L, 256))
        assertNull(SmartBufferProtocol.nextWindow(1_500L, 1_000L, 256))
        assertNull(SmartBufferProtocol.nextWindow(-1L, 1_000L, 256))
        assertNull(SmartBufferProtocol.nextWindow(0L, 0L, 256))
        assertNull(SmartBufferProtocol.nextWindow(0L, -10L, 256))
        assertNull(SmartBufferProtocol.nextWindow(0L, 1_000L, 0))
        assertNull(SmartBufferProtocol.nextWindow(0L, 1_000L, -64))
    }

    @Test
    fun nextWindow_handlesLongMaxValueWithoutOverflow() {
        assertEquals(
            (Long.MAX_VALUE - 5L)..(Long.MAX_VALUE - 1L),
            SmartBufferProtocol.nextWindow(Long.MAX_VALUE - 5L, Long.MAX_VALUE, 100),
        )
        assertEquals(
            (Long.MAX_VALUE - 1L)..(Long.MAX_VALUE - 1L),
            SmartBufferProtocol.nextWindow(Long.MAX_VALUE - 1L, Long.MAX_VALUE, Int.MAX_VALUE),
        )
        assertEquals(
            0L..(Int.MAX_VALUE.toLong() - 1L),
            SmartBufferProtocol.nextWindow(0L, Long.MAX_VALUE, Int.MAX_VALUE),
        )
        assertNull(SmartBufferProtocol.nextWindow(Long.MAX_VALUE, Long.MAX_VALUE, 1))
    }

    @Test
    fun looksLikeAudio_acceptsKnownContainerAndSyncSignatures() {
        assertTrue(SmartBufferProtocol.looksLikeAudio("fLaC\u0000\u0000\u0000\u0022".toByteArray(Charsets.US_ASCII)))
        assertTrue(SmartBufferProtocol.looksLikeAudio("OggS\u0000\u0002".toByteArray(Charsets.US_ASCII)))
        assertTrue(
            SmartBufferProtocol.looksLikeAudio(
                byteArrayOf(0x00, 0x00, 0x00, 0x18) + "ftypM4A ".toByteArray(Charsets.US_ASCII),
            ),
        )
        assertTrue(
            SmartBufferProtocol.looksLikeAudio(
                byteArrayOf(0x00, 0x00, 0x00, 0x14, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte()),
            ),
        )
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())))
        assertTrue(SmartBufferProtocol.looksLikeAudio("ID3".toByteArray(Charsets.US_ASCII)))
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 0x04, 0x00)))

        // MP3 frame sync (MPEG1/2/2.5) and ADTS AAC sync (MPEG-4 / MPEG-2)
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xFB.toByte())))
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xF3.toByte())))
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xE3.toByte())))
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xF1.toByte())))
        assertTrue(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xF9.toByte())))
    }

    @Test
    fun looksLikeAudio_rejectsHtmlJsonTruncatedHeadersAndInvalidSyncBytes() {
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf()))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte())))
        assertFalse(SmartBufferProtocol.looksLikeAudio("ID".toByteArray(Charsets.US_ASCII)))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0x1A, 0x45, 0xDF.toByte())))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0x00, 0x00, 0x00, 0x14, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte())))

        // Invalid MPEG/ADTS sync: reserved version bits or fewer than 11 sync bits.
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xE8.toByte())))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xDF.toByte())))

        // Non-audio HTTP 200 payloads and random bytes.
        assertFalse(SmartBufferProtocol.looksLikeAudio("<!DOCTYPE html><html>".toByteArray(Charsets.UTF_8)))
        assertFalse(SmartBufferProtocol.looksLikeAudio("<html><body>error</body></html>".toByteArray(Charsets.UTF_8)))
        assertFalse(SmartBufferProtocol.looksLikeAudio("""{"error":"forbidden"}""".toByteArray(Charsets.UTF_8)))
        assertFalse(SmartBufferProtocol.looksLikeAudio("""{"status":"ok"}""".toByteArray(Charsets.UTF_8)))
        assertFalse(SmartBufferProtocol.looksLikeAudio("plain text response".toByteArray(Charsets.UTF_8)))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07)))
        assertFalse(SmartBufferProtocol.looksLikeAudio(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
    }
}
