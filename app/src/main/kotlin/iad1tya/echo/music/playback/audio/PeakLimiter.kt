package iad1tya.echo.music.playback.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Stereo-linked (or multichannel-linked via [processGain]) instant-attack peak limiter
 * with smooth exponential release to prevent digital clipping.
 *
 * Pure-JVM with zero Android or Media3 imports.
 */
class PeakLimiter(
    sampleRate: Int = 48_000,
    val ceiling: Float = 0.985f,
    val releaseSeconds: Float = 0.1f,
) {
    private val safeCeiling: Float = if (ceiling.isFinite() && ceiling > 0f) ceiling else 0.985f
    private val safeReleaseSeconds: Float =
        if (releaseSeconds.isFinite() && releaseSeconds > 0.001f) releaseSeconds else 0.1f

    private var releaseCoeff: Double = computeReleaseCoeff(sampleRate, safeReleaseSeconds)
    private var gain: Double = 1.0

    fun setSampleRate(sampleRate: Int) {
        releaseCoeff = computeReleaseCoeff(sampleRate, safeReleaseSeconds)
    }

    fun reset() {
        gain = 1.0
    }

    fun currentGain(): Float = gain.toFloat()

    /**
     * Computes and advances the limiter gain multiplier for a frame whose maximum absolute
     * sample value across all linked channels is [peakAbs].
     */
    fun processGain(peakAbs: Float): Float = processGain(peakAbs, holdRelease = false)

    /**
     * Same as [processGain], optionally freezing release recovery while still applying
     * instant attack whenever a new peak exceeds [ceiling].
     */
    fun processGain(peakAbs: Float, holdRelease: Boolean): Float {
        if (!peakAbs.isFinite()) return 0f
        val targetGain = if (peakAbs > safeCeiling) (safeCeiling / peakAbs).toDouble() else 1.0
        if (targetGain < gain) {
            gain = targetGain
        } else if (!holdRelease) {
            val released = 1.0 - (1.0 - gain) * releaseCoeff
            gain = min(targetGain, released)
            if (1.0 - gain < UNITY_EPSILON) {
                gain = 1.0
            }
        }
        return gain.toFloat()
    }

    /**
     * Processes a single stereo sample pair and returns the limited `(left, right)` pair.
     */
    fun processSample(left: Float, right: Float): Pair<Float, Float> {
        val safeL = if (left.isFinite()) left else 0f
        val safeR = if (right.isFinite()) right else 0f
        val peak = max(abs(safeL), abs(safeR))
        val g = processGain(peak)
        return Pair(safeL * g, safeR * g)
    }

    /**
     * Processes [frameCount] interleaved stereo frames in-place with zero allocations.
     */
    fun processStereo(samples: FloatArray, frameCount: Int) {
        val safeFrames = min(frameCount, samples.size / 2)
        if (safeFrames <= 0) return
        var idx = 0
        for (i in 0 until safeFrames) {
            val rawL = samples[idx]
            val rawR = samples[idx + 1]
            val safeL = if (rawL.isFinite()) rawL else 0f
            val safeR = if (rawR.isFinite()) rawR else 0f
            val g = processGain(max(abs(safeL), abs(safeR)))
            samples[idx] = safeL * g
            samples[idx + 1] = safeR * g
            idx += 2
        }
    }

    private companion object {
        const val UNITY_EPSILON = 1e-6

        fun computeReleaseCoeff(sampleRate: Int, releaseSeconds: Float): Double {
            val sr = sampleRate.coerceAtLeast(1).toDouble()
            return exp(-1.0 / (sr * releaseSeconds.toDouble()))
        }
    }
}
