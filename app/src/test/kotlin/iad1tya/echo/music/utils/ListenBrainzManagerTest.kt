package iad1tya.echo.music.utils

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenBrainzManagerTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun primaryArtist_splitsOnCommaAsciiAmpersandAndFullwidthAmpersand() {
        assertEquals("Taylor Swift", ListenBrainzManager.primaryArtist("Taylor Swift, Bon Iver"))
        assertEquals("Artist A", ListenBrainzManager.primaryArtist("Artist A , Artist B, Artist C"))
        assertEquals("Simon", ListenBrainzManager.primaryArtist("Simon & Garfunkel"))
        assertEquals("Aimer", ListenBrainzManager.primaryArtist("Aimer ＆ milet"))
    }

    @Test
    fun primaryArtist_preservesAcDcAndUnspacedAmpersand() {
        assertEquals("AC/DC", ListenBrainzManager.primaryArtist("AC/DC"))
        assertEquals("AC/DC", ListenBrainzManager.primaryArtist("  AC/DC  "))
        assertEquals("A&B", ListenBrainzManager.primaryArtist("A&B"))
    }

    @Test
    fun primaryArtist_preservesFeatCurrentlyBecauseNotASeparator() {
        assertEquals(
            "Daft Punk feat. Pharrell Williams",
            ListenBrainzManager.primaryArtist("Daft Punk feat. Pharrell Williams"),
        )
        assertEquals(
            "Daft Punk feat. Pharrell Williams",
            ListenBrainzManager.primaryArtist("Daft Punk feat. Pharrell Williams, Nile Rodgers"),
        )
    }

    @Test
    fun primaryArtist_fallsBackToTrimmedInputWhenLeadingSegmentIsBlank() {
        assertEquals(", Artist B", ListenBrainzManager.primaryArtist(", Artist B"))
        assertEquals("", ListenBrainzManager.primaryArtist("   "))
    }

    @Test
    fun buildPlayingNowPayload_emitsValidJsonWithExpectedMetadata() {
        val raw = ListenBrainzManager.buildPlayingNowPayload(
            artist = "AC/DC",
            track = "Back in Black",
            album = "  Back in Black  ",
            durationMs = 255_000L,
            positionMs = 12_345L,
        )

        val root = json.parseToJsonElement(raw).jsonObject
        assertEquals("playing_now", root["listen_type"]?.jsonPrimitive?.content)

        val items = root["payload"]!!.jsonArray
        assertEquals(1, items.size)

        val item = items[0].jsonObject
        assertNull(item["listened_at"])

        val metadata = item["track_metadata"]!!.jsonObject
        assertEquals("AC/DC", metadata["artist_name"]?.jsonPrimitive?.content)
        assertEquals("Back in Black", metadata["track_name"]?.jsonPrimitive?.content)
        assertEquals("Back in Black", metadata["release_name"]?.jsonPrimitive?.content)

        val additionalInfo = metadata["additional_info"]!!.jsonObject
        assertEquals("Wavyn Music", additionalInfo["media_player"]?.jsonPrimitive?.content)
        assertEquals("Wavyn Music", additionalInfo["submission_client"]?.jsonPrimitive?.content)
        assertEquals(255_000L, additionalInfo["duration_ms"]?.jsonPrimitive?.long)
        assertEquals(12_345L, additionalInfo["position_ms"]?.jsonPrimitive?.long)
        assertFalse(additionalInfo.containsKey("start_ms"))
        assertFalse(additionalInfo.containsKey("end_ms"))
    }

    @Test
    fun buildPlayingNowPayload_omitsBlankAlbumAndNonPositiveDurationAndNegativePosition() {
        val raw = ListenBrainzManager.buildPlayingNowPayload(
            artist = "Artist",
            track = "Track",
            album = "   ",
            durationMs = 0L,
            positionMs = -1L,
        )
        val metadata = json.parseToJsonElement(raw).jsonObject["payload"]!!
            .jsonArray[0].jsonObject["track_metadata"]!!.jsonObject
        val info = metadata["additional_info"]!!.jsonObject

        assertFalse(metadata.containsKey("release_name"))
        assertFalse(info.containsKey("duration_ms"))
        assertFalse(info.containsKey("position_ms"))

        val withZeroPosAndNegativeDuration = ListenBrainzManager.buildPlayingNowPayload(
            artist = "Artist",
            track = "Track",
            album = null,
            durationMs = -500L,
            positionMs = 0L,
        )
        val metadata2 = json.parseToJsonElement(withZeroPosAndNegativeDuration).jsonObject["payload"]!!
            .jsonArray[0].jsonObject["track_metadata"]!!.jsonObject
        val info2 = metadata2["additional_info"]!!.jsonObject

        assertFalse(metadata2.containsKey("release_name"))
        assertFalse(info2.containsKey("duration_ms"))
        assertEquals(0L, info2["position_ms"]?.jsonPrimitive?.long)
    }

    @Test
    fun buildSingleListenPayload_preservesValidTimestampAndMetadata() {
        val timestamp = 1_700_000_000L
        val raw = ListenBrainzManager.buildSingleListenPayload(
            artist = "Boards of Canada",
            track = "Roygbiv",
            album = "Music Has the Right to Children",
            durationMs = 151_000L,
            listenedAtSec = timestamp,
            startMs = 1_700_000_000_000L,
            endMs = 1_700_000_151_000L,
        )

        val root = json.parseToJsonElement(raw).jsonObject
        assertEquals("single", root["listen_type"]?.jsonPrimitive?.content)

        val item = root["payload"]!!.jsonArray[0].jsonObject
        assertEquals(timestamp, item["listened_at"]?.jsonPrimitive?.long)

        val metadata = item["track_metadata"]!!.jsonObject
        assertEquals("Boards of Canada", metadata["artist_name"]?.jsonPrimitive?.content)
        assertEquals("Roygbiv", metadata["track_name"]?.jsonPrimitive?.content)
        assertEquals("Music Has the Right to Children", metadata["release_name"]?.jsonPrimitive?.content)

        val info = metadata["additional_info"]!!.jsonObject
        assertEquals("Wavyn Music", info["media_player"]?.jsonPrimitive?.content)
        assertEquals("Wavyn Music", info["submission_client"]?.jsonPrimitive?.content)
        assertEquals(151_000L, info["duration_ms"]?.jsonPrimitive?.long)
        assertEquals(1_700_000_000_000L, info["start_ms"]?.jsonPrimitive?.long)
        assertEquals(1_700_000_151_000L, info["end_ms"]?.jsonPrimitive?.long)
        assertFalse(info.containsKey("position_ms"))

        // Exact lower bound timestamp (MIN_LISTEN_TIMESTAMP_SEC) is kept as-is.
        val minBound = 1_033_430_400L
        val boundaryRaw = ListenBrainzManager.buildSingleListenPayload(
            artist = "Artist",
            track = "Track",
            listenedAtSec = minBound,
        )
        val boundaryTs = json.parseToJsonElement(boundaryRaw).jsonObject["payload"]!!
            .jsonArray[0].jsonObject["listened_at"]?.jsonPrimitive?.long
        assertEquals(minBound, boundaryTs)
    }

    @Test
    fun buildSingleListenPayload_clampsTimestampsBelowMinimumAndOmitsInvalidFields() {
        for (tooOld in listOf(-10L, 0L, 1_033_430_399L)) {
            val beforeSec = System.currentTimeMillis() / 1000L
            val raw = ListenBrainzManager.buildSingleListenPayload(
                artist = "Quote \"Artist\"",
                track = "Line\\Track",
                album = "",
                durationMs = -1L,
                listenedAtSec = tooOld,
                startMs = 0L,
                endMs = -5L,
            )
            val afterSec = System.currentTimeMillis() / 1000L

            val item = json.parseToJsonElement(raw).jsonObject["payload"]!!.jsonArray[0].jsonObject
            val listenedAt = item["listened_at"]!!.jsonPrimitive.long
            assertTrue(
                "Expected clamped timestamp in [$beforeSec, $afterSec] for input $tooOld, got $listenedAt",
                listenedAt in beforeSec..afterSec,
            )

            val metadata = item["track_metadata"]!!.jsonObject
            assertEquals("Quote \"Artist\"", metadata["artist_name"]?.jsonPrimitive?.content)
            assertEquals("Line\\Track", metadata["track_name"]?.jsonPrimitive?.content)
            assertFalse(metadata.containsKey("release_name"))

            val info = metadata["additional_info"]!!.jsonObject
            assertEquals("Wavyn Music", info["media_player"]?.jsonPrimitive?.content)
            assertFalse(info.containsKey("duration_ms"))
            assertFalse(info.containsKey("start_ms"))
            assertFalse(info.containsKey("end_ms"))
        }
    }

    @Test
    fun validationGuards_rejectBlankTokenArtistOrTrackWithoutNetwork() = runBlocking {
        val tokenResult = ListenBrainzManager.validateToken("   ")
        assertTrue(tokenResult.isFailure)
        val tokenError = tokenResult.exceptionOrNull() as ListenBrainzHttpException
        assertEquals(401, tokenError.statusCode)

        val playingNowError = ListenBrainzManager.submitPlayingNow(
            token = "tok",
            artist = "   ",
            track = "Song",
        ).exceptionOrNull() as ListenBrainzHttpException
        assertEquals(400, playingNowError.statusCode)

        assertEquals(
            401,
            ListenBrainzManager.submitListenStatus(token = "", artist = "Artist", track = "Track"),
        )
        assertEquals(
            400,
            ListenBrainzManager.submitListenStatus(token = "tok", artist = "Artist", track = "  "),
        )
    }
}
