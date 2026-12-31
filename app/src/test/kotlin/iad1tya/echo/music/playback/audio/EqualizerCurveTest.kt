package iad1tya.echo.music.playback.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EqualizerCurveTest {

    @Test
    fun eqLayout_hasExpectedBandCountAndMetadata() {
        assertEquals(10, EqLayout.BAND_COUNT)
        assertEquals(EqLayout.BAND_COUNT, EqLayout.FREQUENCIES_HZ.size)
        assertEquals(EqLayout.BAND_COUNT, EqLayout.LABELS.size)
        for (i in 1 until EqLayout.BAND_COUNT) {
            assertTrue(
                "Expected ascending band frequencies at index $i",
                EqLayout.FREQUENCIES_HZ[i] > EqLayout.FREQUENCIES_HZ[i - 1],
            )
        }
    }

    @Test
    fun eqPreset_all17EntriesHave10FiniteBandsWithinBounds() {
        val presets = EqPreset.entries
        assertEquals(17, presets.size)
        for (preset in presets) {
            assertEquals("Preset ${preset.name} length", EqLayout.BAND_COUNT, preset.gainsDb.size)
            for (gain in preset.gainsDb) {
                assertTrue("Preset ${preset.name} gain must be finite: $gain", gain.isFinite())
                assertTrue(
                    "Preset ${preset.name} gain out of bounds: $gain",
                    gain in EqLayout.MIN_DB..EqLayout.MAX_DB,
                )
            }
        }
        assertArrayEquals(FloatArray(EqLayout.BAND_COUNT), EqPreset.FLAT.gainsDb, 0f)
        assertArrayEquals(FloatArray(EqLayout.BAND_COUNT), EqPreset.CUSTOM.gainsDb, 0f)
    }

    @Test
    fun encodeAndDecodeGains_roundTripValidValues() {
        val original = floatArrayOf(-12f, -6.5f, -1.25f, 0f, 0.5f, 2f, 3.75f, 6f, 9.5f, 12f)
        val encoded = EqLayout.encodeGains(original)
        assertEquals(EqLayout.BAND_COUNT, encoded.split(',').size)
        val decoded = EqLayout.decodeGains(encoded)
        assertArrayEquals(original, decoded, 1e-5f)
    }

    @Test
    fun encodeGains_sanitizesClampsPadsAndTruncates() {
        val messy = floatArrayOf(
            -25f,
            25f,
            Float.NaN,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            3.5f,
        )
        val decoded = EqLayout.decodeGains(EqLayout.encodeGains(messy))
        assertArrayEquals(
            floatArrayOf(-12f, 12f, 0f, 0f, 0f, 3.5f, 0f, 0f, 0f, 0f),
            decoded,
            1e-5f,
        )

        val tooLong = FloatArray(14) { (it - 4).toFloat() }
        val encodedLong = EqLayout.encodeGains(tooLong)
        assertEquals(EqLayout.BAND_COUNT, encodedLong.split(',').size)
        assertArrayEquals(
            FloatArray(10) { (it - 4).toFloat() },
            EqLayout.decodeGains(encodedLong),
            1e-5f,
        )
    }

    @Test
    fun decodeGains_handlesBlankShortLongMalformedNonFiniteAndOutOfRange() {
        assertArrayEquals(FloatArray(EqLayout.BAND_COUNT), EqLayout.decodeGains(""), 0f)
        assertArrayEquals(FloatArray(EqLayout.BAND_COUNT), EqLayout.decodeGains("   \t\n  "), 0f)

        assertArrayEquals(
            floatArrayOf(2.5f, -3.5f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            EqLayout.decodeGains(" 2.5 , -3.5 "),
            1e-5f,
        )

        assertArrayEquals(
            floatArrayOf(-12f, 12f, 0f, 0f, 0f, 0f, 1.5f, 0f, 0f, -2f),
            EqLayout.decodeGains("-99, 99, abc, , NaN, Infinity, 1.5, -Infinity, bad, -2, 7, 8"),
            1e-5f,
        )
    }

    @Test
    fun recommendedPreampDb_computesConservativeNegativeMakeupAndClamps() {
        assertEquals(0f, EqLayout.recommendedPreampDb(FloatArray(10)), 0f)
        assertEquals(0f, EqLayout.recommendedPreampDb(floatArrayOf()), 0f)
        assertEquals(-3f, EqLayout.recommendedPreampDb(floatArrayOf(6f, 2f, 0f, -4f)), 1e-5f)
        assertEquals(0f, EqLayout.recommendedPreampDb(floatArrayOf(-12f, -6f, -1f, -0.5f)), 0f)
        assertEquals(
            EqLayout.MIN_PREAMP_DB,
            EqLayout.recommendedPreampDb(floatArrayOf(100f, 2f, 0f)),
            1e-5f,
        )
        assertEquals(
            -2f,
            EqLayout.recommendedPreampDb(
                floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 4f),
            ),
            1e-5f,
        )
        val beyondTenBands = FloatArray(11) { if (it == 10) 12f else 0f }
        assertEquals(0f, EqLayout.recommendedPreampDb(beyondTenBands), 0f)
    }

    @Test
    fun autoEqParser_parseSupportsAllFilterTypesCommentsUnicodeMinusAndDefaultShelfQ() {
        val text = """
            # AutoEQ test profile
            ; Semicolon comment
            Preamp: −6.2 dB

            Filter 1: ON LSC Fc 105 Hz Gain 4.5 dB
            Filter 2: ON LS Fc 80 Hz Gain −1.5 dB Q 0.8
            Filter 3: ON PK Fc 1000 Hz Gain −3.0 dB Q 2.1
            Filter 4: OFF PK Fc 2000 Hz Gain 8.0 dB Q 1.0
            Filter: ON HSC Fc 10000 Hz Gain 2.5 dB
            Filter 6: ON HS Fc 8000 Hz Gain −2.0 dB Q 0.9
            Filter 7: ON PEAKING Fc 500 Hz Gain 1.5 dB
            Filter 8: ON LSQ Fc 60 Hz Gain 1.0 dB
            Filter 9: ON HSQ Fc 12000 Hz Gain −1.0 dB
        """.trimIndent()

        val profile = AutoEqParser.parse(text)
        assertNotNull(profile)
        profile!!
        assertEquals(-6.2f, profile.preampDb, 1e-4f)
        assertEquals(8, profile.filters.size)

        val lsc = profile.filters[0]
        assertEquals(ParametricFilter.Type.LOW_SHELF, lsc.type)
        assertEquals(105f, lsc.freqHz, 1e-4f)
        assertEquals(4.5f, lsc.gainDb, 1e-4f)
        assertEquals(0.70710677f, lsc.q, 1e-5f)

        assertEquals(ParametricFilter.Type.LOW_SHELF, profile.filters[1].type)
        assertEquals(-1.5f, profile.filters[1].gainDb, 1e-4f)
        assertEquals(0.8f, profile.filters[1].q, 1e-4f)

        assertEquals(ParametricFilter.Type.PEAKING, profile.filters[2].type)
        assertEquals(1000f, profile.filters[2].freqHz, 1e-4f)
        assertEquals(-3.0f, profile.filters[2].gainDb, 1e-4f)
        assertEquals(2.1f, profile.filters[2].q, 1e-4f)

        val hsc = profile.filters[3]
        assertEquals(ParametricFilter.Type.HIGH_SHELF, hsc.type)
        assertEquals(10_000f, hsc.freqHz, 1e-4f)
        assertEquals(2.5f, hsc.gainDb, 1e-4f)
        assertEquals(0.70710677f, hsc.q, 1e-5f)

        assertEquals(ParametricFilter.Type.HIGH_SHELF, profile.filters[4].type)
        assertEquals(-2.0f, profile.filters[4].gainDb, 1e-4f)
        assertEquals(0.9f, profile.filters[4].q, 1e-4f)

        val peakingDefaultQ = profile.filters[5]
        assertEquals(ParametricFilter.Type.PEAKING, peakingDefaultQ.type)
        assertEquals(EqLayout.DEFAULT_Q, peakingDefaultQ.q, 1e-4f)

        assertEquals(ParametricFilter.Type.LOW_SHELF, profile.filters[6].type)
        assertEquals(ParametricFilter.Type.HIGH_SHELF, profile.filters[7].type)
    }

    @Test
    fun autoEqParser_parseClampsRangesAndSkipsInvalidLines() {
        val text = """
            Preamp: -40 dB
            Filter 1: ON BP Fc 1000 Hz Gain 3.0 dB Q 1.0
            Filter 2: ON PK Fc 5 Hz Gain 3.0 dB Q 1.0
            Filter 3: ON PK Fc 30000 Hz Gain 3.0 dB Q 1.0
            Filter 4: ON PK Fc 1000 Hz Gain 3.0 dB Q 0
            Filter 5: ON PK Fc 1000 Hz Gain 3.0 dB Q −1.0
            Filter 6: ON PK Fc 1000 Hz Gain 40.0 dB Q 0.001
            Filter 7: ON PK Fc 2000 Hz Gain -40.0 dB Q 99.0
        """.trimIndent()

        val profile = AutoEqParser.parse(text)
        assertNotNull(profile)
        profile!!
        assertEquals(-24f, profile.preampDb, 1e-4f)
        assertEquals(2, profile.filters.size)
        assertEquals(24f, profile.filters[0].gainDb, 1e-4f)
        assertEquals(0.05f, profile.filters[0].q, 1e-5f)
        assertEquals(-24f, profile.filters[1].gainDb, 1e-4f)
        assertEquals(40f, profile.filters[1].q, 1e-4f)
    }

    @Test
    fun autoEqParser_parseReturnsNullForEmptyCommentsPreampOnlyAllOffOrInvalid() {
        assertNull(AutoEqParser.parse(""))
        assertNull(AutoEqParser.parse("   \n\t\n  "))
        assertNull(AutoEqParser.parse("# comment only\n; another comment"))
        assertNull(AutoEqParser.parse("Preamp: -3.5 dB"))
        assertNull(AutoEqParser.parse("Filter 1: OFF PK Fc 1000 Hz Gain 3.0 dB Q 1.4"))
        assertNull(AutoEqParser.parse("not a valid AutoEQ line\nFilter 1: ON NOPE Fc 100 Hz Gain 2 dB"))
    }

    @Test
    fun to10BandGains_boostAtTargetFrequencyRaisesNearestBand() {
        val profile = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(ParametricFilter(1_000f, 6f, 2.0f, ParametricFilter.Type.PEAKING)),
        )
        val gains = AutoEqParser.to10BandGains(profile)
        assertEquals(EqLayout.BAND_COUNT, gains.size)
        assertEquals(6f, gains[5], 0.1f)
        assertTrue("Expected 1 kHz peak above 500 Hz", gains[5] > gains[4] + 2f)
        assertTrue("Expected 1 kHz peak above 2 kHz", gains[5] > gains[6] + 2f)
        assertTrue("Expected far low band near 0 dB", abs(gains[0]) < 0.2f)
        assertTrue("Expected far high band near 0 dB", abs(gains[9]) < 0.2f)
    }

    @Test
    fun to10BandGains_shelvesAffectExpectedEndsOfSpectrum() {
        val lowShelf = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(ParametricFilter(120f, 6f, 0.70710677f, ParametricFilter.Type.LOW_SHELF)),
        )
        val lowGains = AutoEqParser.to10BandGains(lowShelf)
        assertTrue("Low shelf should boost 31 Hz > 4 dB: ${lowGains[0]}", lowGains[0] > 4f)
        assertTrue("Low shelf should barely move 16 kHz: ${lowGains[9]}", abs(lowGains[9]) < 0.2f)

        val highShelf = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(ParametricFilter(4_000f, -6f, 0.70710677f, ParametricFilter.Type.HIGH_SHELF)),
        )
        val highGains = AutoEqParser.to10BandGains(highShelf)
        assertTrue("High shelf should cut 16 kHz < -4 dB: ${highGains[9]}", highGains[9] < -4f)
        assertTrue("High shelf should barely move 31 Hz: ${highGains[0]}", abs(highGains[0]) < 0.2f)
    }

    @Test
    fun to10BandGains_emptyOrCancellingFiltersStayNearZero() {
        val empty = AutoEqParser.to10BandGains(AutoEqProfile(0f, emptyList()))
        assertArrayEquals(FloatArray(EqLayout.BAND_COUNT), empty, 0f)

        val cancelling = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(
                ParametricFilter(1_000f, 6f, 1.41f, ParametricFilter.Type.PEAKING),
                ParametricFilter(1_000f, -6f, 1.41f, ParametricFilter.Type.PEAKING),
            ),
        )
        val gains = AutoEqParser.to10BandGains(cancelling)
        for (i in gains.indices) {
            assertEquals("Band $i should cancel to ~0 dB", 0f, gains[i], 1e-3f)
        }
    }

    @Test
    fun to10BandGains_clampsExtremeBoostAndCutToLayoutBounds() {
        val extremeBoost = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(
                ParametricFilter(1_000f, 24f, 0.7f, ParametricFilter.Type.PEAKING),
                ParametricFilter(1_000f, 12f, 0.7f, ParametricFilter.Type.PEAKING),
            ),
        )
        assertEquals(EqLayout.MAX_DB, AutoEqParser.to10BandGains(extremeBoost)[5], 0f)

        val extremeCut = AutoEqProfile(
            preampDb = 0f,
            filters = listOf(
                ParametricFilter(1_000f, -24f, 0.7f, ParametricFilter.Type.PEAKING),
                ParametricFilter(1_000f, -12f, 0.7f, ParametricFilter.Type.PEAKING),
            ),
        )
        assertEquals(EqLayout.MIN_DB, AutoEqParser.to10BandGains(extremeCut)[5], 0f)
    }
}
