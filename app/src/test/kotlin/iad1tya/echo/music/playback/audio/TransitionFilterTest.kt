package iad1tya.echo.music.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class TransitionFilterTest {

    @Test
    fun neutralBypass_isBitExact() {
        val filter = TransitionFilter()
        val samples = FloatArray(1_024) { idx ->
            when {
                idx % 17 == 0 -> -0.0f
                idx % 13 == 0 -> 1e-18f
                else -> sin(idx * 0.137).toFloat() * 0.8f
            }
        }
        val original = samples.copyOf()

        filter.processStereo(samples, samples.size / 2)
        assertBitExact(original, samples)

        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = 20f,
            lowPassHz = 20_000f,
            lowDb = 0f,
            midDb = 0f,
            highDb = 0f,
            echoWet = 0f,
        )
        filter.reset()
        filter.processStereo(samples, samples.size / 2)
        assertBitExact(original, samples)
    }

    @Test
    fun highPass_attenuates60HzRelativeTo2kHz() {
        val ratio60 = measureRmsRatio(
            freqHz = 60.0,
            highPassHz = 500f,
            lowPassHz = 20_000f,
        )
        val ratio2k = measureRmsRatio(
            freqHz = 2_000.0,
            highPassHz = 500f,
            lowPassHz = 20_000f,
        )

        assertTrue("Expected 60 Hz heavily attenuated, got ratio=$ratio60", ratio60 < 0.05)
        assertTrue("Expected 2 kHz preserved near unity, got ratio=$ratio2k", ratio2k > 0.9)
        assertTrue("Expected 60 Hz far below 2 kHz", ratio60 < ratio2k * 0.05)
    }

    @Test
    fun lowPass_attenuates10kHzRelativeTo200Hz() {
        val ratio200 = measureRmsRatio(
            freqHz = 200.0,
            highPassHz = 20f,
            lowPassHz = 1_000f,
        )
        val ratio10k = measureRmsRatio(
            freqHz = 10_000.0,
            highPassHz = 20f,
            lowPassHz = 1_000f,
        )

        assertTrue("Expected 200 Hz preserved near unity, got ratio=$ratio200", ratio200 > 0.9)
        assertTrue("Expected 10 kHz heavily attenuated, got ratio=$ratio10k", ratio10k < 0.05)
        assertTrue("Expected 10 kHz far below 200 Hz", ratio10k < ratio200 * 0.05)
    }

    @Test
    fun djEqShelvesAndMidBell_alterEnergyInExpectedDirection() {
        val lowCut = measureRmsRatio(freqHz = 60.0, lowDb = -12f)
        val lowBoost = measureRmsRatio(freqHz = 60.0, lowDb = 6f)
        val lowCutHighFreq = measureRmsRatio(freqHz = 8_000.0, lowDb = -12f)
        assertTrue("Expected low shelf cut < 0.4 at 60 Hz, got $lowCut", lowCut < 0.4)
        assertTrue("Expected low shelf boost > 1.5 at 60 Hz, got $lowBoost", lowBoost > 1.5)
        assertTrue("Expected low shelf to affect 60 Hz more than 8 kHz", lowCut < lowCutHighFreq * 0.5)

        val highCut = measureRmsRatio(freqHz = 12_000.0, highDb = -12f)
        val highBoost = measureRmsRatio(freqHz = 12_000.0, highDb = 6f)
        val highCutLowFreq = measureRmsRatio(freqHz = 60.0, highDb = -12f)
        assertTrue("Expected high shelf cut < 0.4 at 12 kHz, got $highCut", highCut < 0.4)
        assertTrue("Expected high shelf boost > 1.5 at 12 kHz, got $highBoost", highBoost > 1.5)
        assertTrue("Expected high shelf to affect 12 kHz more than 60 Hz", highCut < highCutLowFreq * 0.5)

        val midCut = measureRmsRatio(freqHz = 1_000.0, midDb = -12f)
        val midBoost = measureRmsRatio(freqHz = 1_000.0, midDb = 6f)
        assertTrue("Expected mid cut < 0.4 at 1 kHz, got $midCut", midCut < 0.4)
        assertTrue("Expected mid boost > 1.5 at 1 kHz, got $midBoost", midBoost > 1.5)
    }

    @Test
    fun echo_tailPersistsAfterImpulseAndDecaysOnRepeat() {
        val filter = TransitionFilter()
        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = 20f,
            lowPassHz = 20_000f,
            lowDb = 0f,
            midDb = 0f,
            highDb = 0f,
            echoWet = 0.8f,
        )
        filter.reset()

        val frames = 48_000
        val samples = FloatArray(frames * 2)
        samples[0] = 1f
        samples[1] = 1f

        filter.processStereo(samples, frames)

        val firstEchoFrame = (SAMPLE_RATE * 0.375).toInt() // 18,000
        val secondEchoPeak = maxAbsInFrameRange(samples, 35_800, 36_800)
        val firstEchoL = abs(samples[firstEchoFrame * 2])
        val firstEchoR = abs(samples[firstEchoFrame * 2 + 1])

        assertTrue("Expected dry impulse at frame 0", abs(samples[0]) > 0.7f)
        assertTrue("Expected quiet gap before first echo", maxAbsInFrameRange(samples, 100, 17_000) < 1e-4f)
        assertTrue("Expected strong first echo tail L=$firstEchoL", firstEchoL > 0.2f)
        assertTrue("Expected strong first echo tail R=$firstEchoR", firstEchoR > 0.2f)
        assertTrue("Expected decaying second echo repeat=$secondEchoPeak", secondEchoPeak in 0.01f..firstEchoL)
    }

    @Test
    fun stability_staysFiniteAndBoundedOver48000SamplesWithExtremeSweepsAndNonFiniteInput() {
        val filter = TransitionFilter()
        val totalFrames = 48_000
        val chunkFrames = 512
        val samples = FloatArray(totalFrames * 2)

        for (f in 0 until totalFrames) {
            val l = sin(2.0 * PI * 220.0 * f / SAMPLE_RATE).toFloat() * 0.9f
            val r = sin(2.0 * PI * 3_500.0 * f / SAMPLE_RATE).toFloat() * 0.9f
            samples[f * 2] = l
            samples[f * 2 + 1] = r
        }
        samples[200] = Float.NaN
        samples[201] = Float.POSITIVE_INFINITY
        samples[10_000] = Float.NEGATIVE_INFINITY

        val block = FloatArray(chunkFrames * 2)
        var offset = 0
        var step = 0
        while (offset < totalFrames) {
            val n = minOf(chunkFrames, totalFrames - offset)
            val t = step / 94f
            filter.update(
                sampleRate = SAMPLE_RATE,
                highPassHz = if (step % 2 == 0) 20f + 4_000f * t else 80f,
                lowPassHz = if (step % 2 == 0) 20_000f - 18_000f * t else 12_000f,
                lowDb = if (step % 3 == 0) 6f else -24f,
                midDb = if (step % 4 == 0) 6f else -18f,
                highDb = if (step % 5 == 0) 6f else -24f,
                echoWet = 1f,
            )
            System.arraycopy(samples, offset * 2, block, 0, n * 2)
            filter.processStereo(block, n)
            for (i in 0 until n * 2) {
                val v = block[i]
                assertTrue("Non-finite output at frame ${offset + i / 2}: $v", v.isFinite())
                assertTrue("Runaway output at frame ${offset + i / 2}: $v", abs(v) < 10f)
            }
            offset += n
            step++
        }
    }

    @Test
    fun reset_clearsFilterAndEchoStatesCompletely() {
        val filter = TransitionFilter()
        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = 400f,
            lowPassHz = 4_000f,
            lowDb = 6f,
            midDb = 6f,
            highDb = 6f,
            echoWet = 0.8f,
        )
        filter.reset()

        val excitation = FloatArray(2_000 * 2)
        excitation[0] = 1f
        excitation[1] = -1f
        filter.processStereo(excitation, 2_000)

        filter.reset()
        val silence = FloatArray(24_000 * 2)
        filter.processStereo(silence, 24_000)
        for (i in silence.indices) {
            assertEquals("Expected exact zero after reset at index $i", 0f, silence[i], 0f)
        }
    }

    @Test
    fun reset_afterSwitchingToNeutralRestoresBitExactBypass() {
        val filter = TransitionFilter()
        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = 800f,
            lowPassHz = 3_000f,
            lowDb = -12f,
            midDb = 6f,
            highDb = -6f,
            echoWet = 0.7f,
        )
        val warmup = FloatArray(512) { 0.5f }
        filter.processStereo(warmup, warmup.size / 2)

        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = 20f,
            lowPassHz = 20_000f,
            lowDb = 0f,
            midDb = 0f,
            highDb = 0f,
            echoWet = 0f,
        )
        filter.reset()

        val probe = FloatArray(512) { (it - 256) / 512f }
        val expected = probe.copyOf()
        filter.processStereo(probe, probe.size / 2)
        assertBitExact(expected, probe)
    }

    private fun measureRmsRatio(
        freqHz: Double,
        highPassHz: Float = 20f,
        lowPassHz: Float = 20_000f,
        lowDb: Float = 0f,
        midDb: Float = 0f,
        highDb: Float = 0f,
        echoWet: Float = 0f,
    ): Double {
        val filter = TransitionFilter()
        filter.update(
            sampleRate = SAMPLE_RATE,
            highPassHz = highPassHz,
            lowPassHz = lowPassHz,
            lowDb = lowDb,
            midDb = midDb,
            highDb = highDb,
            echoWet = echoWet,
        )
        filter.reset()

        val warmupFrames = 8_192
        val measureFrames = 8_192
        val totalFrames = warmupFrames + measureFrames
        val samples = FloatArray(totalFrames * 2)
        for (f in 0 until totalFrames) {
            val s = (0.5 * sin(2.0 * PI * freqHz * f / SAMPLE_RATE)).toFloat()
            samples[f * 2] = s
            samples[f * 2 + 1] = s
        }
        val original = samples.copyOf()

        filter.processStereo(samples, totalFrames)

        var inSumSq = 0.0
        var outSumSq = 0.0
        for (f in warmupFrames until totalFrames) {
            val x = original[f * 2].toDouble()
            val y = samples[f * 2].toDouble()
            inSumSq += x * x
            outSumSq += y * y
        }
        return sqrt(outSumSq / inSumSq)
    }

    private fun maxAbsInFrameRange(samples: FloatArray, startFrame: Int, endFrameExclusive: Int): Float {
        var maxAbs = 0f
        for (f in startFrame until endFrameExclusive) {
            maxAbs = maxOf(maxAbs, abs(samples[f * 2]), abs(samples[f * 2 + 1]))
        }
        return maxAbs
    }

    private fun assertBitExact(expected: FloatArray, actual: FloatArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(
                "Sample mismatch at index $i",
                expected[i].toRawBits(),
                actual[i].toRawBits(),
            )
        }
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
    }
}
