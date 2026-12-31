package iad1tya.echo.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin Media3 [BaseAudioProcessor] for loudness normalization driven by YouTube
 * `audioConfig.loudnessDb`.
 *
 * Sign convention (matching YouTube Music / Wavyn's `MusicService`):
 * - Positive `loudnessDb` means the track is louder than YouTube's reference target ->
 *   apply `-loudnessDb` attenuation so loud tracks match the reference loudness.
 * - Negative `loudnessDb` means the track is quieter than the reference target ->
 *   apply `-loudnessDb` makeup boost, capped at `+3f` dB.
 * - Resulting gain is clamped to `-15f..+3f` dB and smoothed over ~50 ms.
 * - `null` loudness resets target gain to unity (`0f` dB).
 *
 * An integrated [PeakLimiter] (`0.985f` ceiling) prevents boosted quiet tracks from clipping.
 * Supports `C.ENCODING_PCM_16BIT` and `C.ENCODING_PCM_FLOAT`; safely passes through other formats.
 */
@UnstableApi
class LoudnessProcessor : BaseAudioProcessor() {

    private val limiter = PeakLimiter(ceiling = LIMITER_CEILING, releaseSeconds = LIMITER_RELEASE_SECONDS)

    @Volatile
    private var enabled: Boolean = false

    @Volatile
    private var targetTrackGainDb: Float = 0f

    @Volatile
    private var holdLimiter: Boolean = false

    @Volatile
    private var smoothedGainDb: Float = 0f

    // Audio-thread state
    private var sampleRate: Int = 0
    private var channelCount: Int = 0
    private var encoding: Int = C.ENCODING_INVALID
    private var currentGainLinear: Float = 1f
    private var smoothCoeff: Float = 0.001f
    private val frameScratch = FloatArray(MAX_CHANNELS)

    /**
     * Enables or disables loudness normalization. Disabling smoothly glides gain back to unity.
     */
    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    /**
     * Sets the current track's YouTube `audioConfig.loudnessDb` value (`null` resets to unity `0f` dB).
     * Positive values attenuate loud tracks; negative values boost quiet tracks up to `+3f` dB.
     */
    fun setLoudnessDb(loudnessDb: Float?) {
        targetTrackGainDb = if (loudnessDb != null && loudnessDb.isFinite()) {
            (-loudnessDb).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        } else {
            0f
        }
    }

    /**
     * When `true`, freezes the limiter's release recovery (e.g. during track fades or silence gaps)
     * while continuing to protect against new peaks exceeding the `0.985f` ceiling.
     */
    fun setHoldLimiter(hold: Boolean) {
        holdLimiter = hold
    }

    /**
     * Returns the current smoothed loudness gain in decibels.
     */
    fun currentGainDb(): Float = smoothedGainDb

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        val supportedEncoding = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supportedEncoding ||
            inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.channelCount !in 1..MAX_CHANNELS
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding

        limiter.setSampleRate(sampleRate)
        limiter.reset()

        smoothCoeff = (1.0 - exp(-1.0 / max(sampleRate.toDouble() * SMOOTH_SECONDS, 1.0))).toFloat()
        snapGainToTarget()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val bytesPerFrame = inputAudioFormat.bytesPerFrame
        if (bytesPerFrame <= 0 || channelCount <= 0 || sampleRate <= 0) return

        val totalFrames = inputBuffer.remaining() / bytesPerFrame
        if (totalFrames <= 0) return
        val totalBytes = totalFrames * bytesPerFrame

        val targetDb = if (enabled) targetTrackGainDb else 0f
        val targetLinear = dbToLinear(targetDb)
        val outBuffer = replaceOutputBuffer(totalBytes)

        if (canBypass(targetLinear)) {
            val prevLimit = inputBuffer.limit()
            inputBuffer.limit(inputBuffer.position() + totalBytes)
            outBuffer.put(inputBuffer)
            inputBuffer.limit(prevLimit)
            outBuffer.flip()
            return
        }

        val hold = holdLimiter
        val chCount = channelCount
        var g = currentGainLinear
        val coeff = smoothCoeff

        if (encoding == C.ENCODING_PCM_16BIT) {
            for (frame in 0 until totalFrames) {
                g = stepGain(g, targetLinear, coeff)
                var peak = 0f
                for (ch in 0 until chCount) {
                    val raw = inputBuffer.short.toFloat() * PCM16_INV
                    val scaled = if (raw.isFinite()) raw * g else 0f
                    frameScratch[ch] = scaled
                    val absS = abs(scaled)
                    if (absS > peak) peak = absS
                }
                val limGain = limiter.processGain(peak, holdRelease = hold)
                for (ch in 0 until chCount) {
                    val out = (frameScratch[ch] * limGain * PCM16_SCALE).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                    outBuffer.putShort(out)
                }
            }
        } else {
            for (frame in 0 until totalFrames) {
                g = stepGain(g, targetLinear, coeff)
                var peak = 0f
                for (ch in 0 until chCount) {
                    val raw = inputBuffer.float
                    val scaled = if (raw.isFinite()) raw * g else 0f
                    frameScratch[ch] = scaled
                    val absS = abs(scaled)
                    if (absS > peak) peak = absS
                }
                val limGain = limiter.processGain(peak, holdRelease = hold)
                for (ch in 0 until chCount) {
                    val out = frameScratch[ch] * limGain
                    outBuffer.putFloat(if (out.isFinite()) out else 0f)
                }
            }
        }

        currentGainLinear = g
        smoothedGainDb = linearToDb(g)
        outBuffer.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        limiter.reset()
        snapGainToTarget()
    }

    override fun onReset() {
        limiter.reset()
        sampleRate = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        currentGainLinear = 1f
        smoothedGainDb = 0f
    }

    private fun canBypass(targetLinear: Float): Boolean =
        abs(targetLinear - 1f) < GAIN_EPSILON &&
            abs(currentGainLinear - 1f) < GAIN_EPSILON &&
            limiter.currentGain() >= 1f - LIMITER_UNITY_EPSILON

    private fun stepGain(current: Float, target: Float, coeff: Float): Float {
        val diff = target - current
        if (abs(diff) < GAIN_EPSILON) return target
        return current + diff * coeff
    }

    private fun snapGainToTarget() {
        val targetDb = if (enabled) targetTrackGainDb else 0f
        currentGainLinear = dbToLinear(targetDb)
        smoothedGainDb = targetDb
    }

    private fun dbToLinear(db: Float): Float =
        10.0.pow(db.toDouble() / 20.0).toFloat()

    private fun linearToDb(linear: Float): Float =
        if (linear <= 1e-6f) MIN_GAIN_DB else (20.0 * log10(linear.toDouble())).toFloat()

    private companion object {
        const val MIN_GAIN_DB = -15f
        const val MAX_GAIN_DB = 3f
        const val LIMITER_CEILING = 0.985f
        const val LIMITER_RELEASE_SECONDS = 0.1f
        const val SMOOTH_SECONDS = 0.05
        const val GAIN_EPSILON = 1e-5f
        const val LIMITER_UNITY_EPSILON = 1e-6f
        const val MAX_CHANNELS = 8
        const val PCM16_INV = 1f / 32768f
        const val PCM16_SCALE = 32768f
    }
}
