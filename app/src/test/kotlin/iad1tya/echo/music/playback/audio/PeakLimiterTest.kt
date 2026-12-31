package iad1tya.echo.music.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

class PeakLimiterTest {

    @Test
    fun belowCeiling_passesAtUnity() {
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = 0.985f, releaseSeconds = 0.1f)
        assertEquals(1f, limiter.processGain(0f), 0f)
        assertEquals(1f, limiter.processGain(0.5f), 0f)
        assertEquals(1f, limiter.processGain(0.985f), 0f)

        val (outL, outR) = limiter.processSample(0.4f, -0.9f)
        assertEquals(0.4f, outL, 0f)
        assertEquals(-0.9f, outR, 0f)
        assertEquals(1f, limiter.currentGain(), 0f)

        val stereo = floatArrayOf(0.1f, -0.2f, 0.5f, 0.75f, -0.985f, 0.985f)
        val expected = stereo.copyOf()
        limiter.processStereo(stereo, 3)
        for (i in stereo.indices) {
            assertEquals(expected[i], stereo[i], 0f)
        }
    }

    @Test
    fun aboveCeiling_instantAttackClampsPeak() {
        val ceiling = 0.985f
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = ceiling, releaseSeconds = 0.1f)

        val (outL, outR) = limiter.processSample(2.0f, 0.0f)
        assertEquals(ceiling, outL, 1e-5f)
        assertEquals(0.0f, outR, 0f)
        assertEquals(ceiling / 2.0f, limiter.currentGain(), 1e-5f)

        val buffer = floatArrayOf(0.2f, -0.2f, 4.0f, -3.0f)
        limiter.reset()
        limiter.processStereo(buffer, 2)
        assertEquals(0.2f, buffer[0], 0f)
        assertEquals(-0.2f, buffer[1], 0f)
        assertEquals(ceiling, buffer[2], 1e-5f)
        assertTrue(abs(buffer[3]) <= ceiling + 1e-5f)
    }

    @Test
    fun stereoLink_loudChannelAttenuatesOppositeChannelEqually() {
        val ceiling = 0.985f
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = ceiling, releaseSeconds = 0.1f)

        val (outL, outR) = limiter.processSample(2.0f, 0.5f)
        val expectedGain = ceiling / 2.0f
        assertEquals(ceiling, outL, 1e-5f)
        assertEquals(0.5f * expectedGain, outR, 1e-5f)
        assertEquals(outL / 2.0f, outR / 0.5f, 1e-5f)

        limiter.reset()
        val (outL2, outR2) = limiter.processSample(0.25f, -2.0f)
        assertEquals(0.25f * expectedGain, outL2, 1e-5f)
        assertEquals(-ceiling, outR2, 1e-5f)
    }

    @Test
    fun release_recoversSmoothlyAndExponentiallyOverBlocks() {
        val sampleRate = 48_000
        val ceiling = 0.985f
        val releaseSeconds = 0.1f
        val limiter = PeakLimiter(sampleRate, ceiling, releaseSeconds)

        val g0 = limiter.processGain(2.0f)
        assertEquals(ceiling / 2.0f, g0, 1e-5f)

        val blockSize = 1_200
        var prevGain = g0
        val blockGains = FloatArray(4)
        for (block in 0 until 4) {
            repeat(blockSize) {
                val g = limiter.processGain(0f)
                assertTrue("Gain must not decrease during release", g >= prevGain)
                assertTrue("Gain must not exceed unity", g <= 1f)
                prevGain = g
            }
            blockGains[block] = prevGain
        }

        // After 1 time constant (4,800 frames), 1 - g ≈ (1 - g0) * exp(-1).
        val expectedAfterOneTau = 1f - (1f - g0) * exp(-1.0).toFloat()
        assertEquals(expectedAfterOneTau, blockGains[3], 0.01f)
        assertTrue(blockGains[0] > g0 && blockGains[1] > blockGains[0] && blockGains[2] > blockGains[1])
    }

    @Test
    fun release_snapsBackToUnityAfterSufficientQuietTime() {
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = 0.985f, releaseSeconds = 0.01f)
        limiter.processGain(4.0f)
        repeat(8_000) {
            limiter.processGain(0f)
        }
        assertEquals(1f, limiter.currentGain(), 0f)
    }

    @Test
    fun holdRelease_freezesRecoveryButStillAttacksNewPeaks() {
        val ceiling = 0.985f
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = ceiling, releaseSeconds = 0.05f)

        val initial = limiter.processGain(2.0f, holdRelease = true)
        assertEquals(ceiling / 2.0f, initial, 1e-5f)

        repeat(500) {
            assertEquals(initial, limiter.processGain(0.1f, holdRelease = true), 0f)
        }

        val deeper = limiter.processGain(4.0f, holdRelease = true)
        assertEquals(ceiling / 4.0f, deeper, 1e-5f)

        val released = limiter.processGain(0.1f, holdRelease = false)
        assertTrue("Expected release to resume once holdRelease=false", released > deeper)
    }

    @Test
    fun setSampleRate_adjustsPerSampleReleaseSpeed() {
        val lowSr = PeakLimiter(sampleRate = 8_000, ceiling = 0.985f, releaseSeconds = 0.1f)
        val highSr = PeakLimiter(sampleRate = 48_000, ceiling = 0.985f, releaseSeconds = 0.1f)
        highSr.setSampleRate(96_000)

        lowSr.processGain(2.0f)
        highSr.processGain(2.0f)
        val lowAfter = lowSr.processGain(0f)
        val highAfter = highSr.processGain(0f)

        assertTrue("Lower sample rate must recover faster per sample", lowAfter > highAfter)
    }

    @Test
    fun nonFiniteInputs_areSanitizedWithoutCorruptingState() {
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = 0.985f, releaseSeconds = 0.1f)

        assertEquals(0f, limiter.processGain(Float.NaN), 0f)
        assertEquals(0f, limiter.processGain(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0f, limiter.processGain(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(1f, limiter.currentGain(), 0f)

        val (l1, r1) = limiter.processSample(Float.NaN, 0.5f)
        assertEquals(0f, l1, 0f)
        assertEquals(0.5f, r1, 0f)

        val (l2, r2) = limiter.processSample(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        assertEquals(0f, l2, 0f)
        assertEquals(0f, r2, 0f)

        val buf = floatArrayOf(Float.NaN, 0.3f, Float.POSITIVE_INFINITY, -0.4f, 0.2f, Float.NEGATIVE_INFINITY)
        limiter.processStereo(buf, 3)
        for (sample in buf) {
            assertTrue("Expected finite output, got $sample", sample.isFinite())
        }
        assertTrue(limiter.currentGain().isFinite())
    }

    @Test
    fun reset_restoresUnityGainImmediately() {
        val limiter = PeakLimiter(sampleRate = 48_000, ceiling = 0.985f, releaseSeconds = 0.5f)
        limiter.processSample(5.0f, -5.0f)
        assertTrue(limiter.currentGain() < 0.25f)

        limiter.reset()
        assertEquals(1f, limiter.currentGain(), 0f)

        val (outL, outR) = limiter.processSample(0.5f, -0.5f)
        assertEquals(0.5f, outL, 0f)
        assertEquals(-0.5f, outR, 0f)
    }

    @Test
    fun processStereo_handlesInvalidFrameCountsAndConstructorFallbacks() {
        val limiter = PeakLimiter(sampleRate = 0, ceiling = Float.NaN, releaseSeconds = -1f)
        val untouched = floatArrayOf(0.5f, -0.5f)
        limiter.processStereo(untouched, 0)
        assertEquals(0.5f, untouched[0], 0f)
        assertEquals(-0.5f, untouched[1], 0f)

        val overshot = floatArrayOf(3.0f, -3.0f)
        limiter.processStereo(overshot, 10)
        assertTrue(abs(overshot[0]) <= 0.985f + 1e-5f)
        assertTrue(abs(overshot[1]) <= 0.985f + 1e-5f)
    }
}
