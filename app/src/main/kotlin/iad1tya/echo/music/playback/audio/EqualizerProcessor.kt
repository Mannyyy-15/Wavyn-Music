package iad1tya.echo.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure-Kotlin Media3 [BaseAudioProcessor] implementing:
 * - 10-band trapezoidal Cytomic SVF equalizer (low shelf at 31 Hz, 8 peaking bells, high shelf at 16 kHz)
 * - Optional exact parametric [AutoEqProfile] filter cascade override
 * - Preamp gain with click-free block-level linear coefficient gliding (~64 frames per step)
 * - Integrated stereo/multichannel-linked [PeakLimiter] engaged whenever any boost is active
 * - Safe passthrough for unsupported encodings (supports `PCM_16BIT` and `PCM_FLOAT`)
 */
@UnstableApi
class EqualizerProcessor : BaseAudioProcessor() {

    private class FilterSpec(
        val freqHz: Float,
        val q: Float,
        val type: ParametricFilter.Type,
    )

    private class EqConfig(
        val enabled: Boolean,
        val bandGainsDb: FloatArray,
        val preampDb: Float,
        val parametricProfile: AutoEqProfile?,
        val topologyKey: Int,
        val isNonFlat: Boolean,
    )

    private val lock = Any()
    private val graphicTopology: Array<FilterSpec> = Array(EqLayout.BAND_COUNT) { idx ->
        val type = when (idx) {
            0 -> ParametricFilter.Type.LOW_SHELF
            EqLayout.BAND_COUNT - 1 -> ParametricFilter.Type.HIGH_SHELF
            else -> ParametricFilter.Type.PEAKING
        }
        val q = when (type) {
            ParametricFilter.Type.PEAKING -> EqLayout.DEFAULT_Q
            ParametricFilter.Type.LOW_SHELF,
            ParametricFilter.Type.HIGH_SHELF,
            -> SHELF_Q
        }
        FilterSpec(
            freqHz = EqLayout.FREQUENCIES_HZ[idx],
            q = q,
            type = type,
        )
    }

    @Volatile
    private var pendingConfig: EqConfig = EqConfig(
        enabled = false,
        bandGainsDb = FloatArray(EqLayout.BAND_COUNT),
        preampDb = 0f,
        parametricProfile = null,
        topologyKey = 0,
        isNonFlat = false,
    )

    private val limiter = PeakLimiter()

    // Audio-thread state (only mutated inside onConfigure/queueInput/onFlush/onReset)
    private var sampleRate: Int = 0
    private var channelCount: Int = 0
    private var encoding: Int = C.ENCODING_INVALID
    private var activeConfig: EqConfig = pendingConfig
    private var activeTopology: Array<FilterSpec> = graphicTopology
    private var activeTopologyKey: Int = 0
    private var pendingTopologySwap: Boolean = false
    private var topologyFade: Float = 1f
    private var fadeState: Int = FADE_NONE

    private var filterCount: Int = EqLayout.BAND_COUNT
    private var currentGainsDb: FloatArray = FloatArray(MAX_FILTERS)
    private var targetGainsDb: FloatArray = FloatArray(MAX_FILTERS)
    private var currentPreampLinear: Float = 1f
    private var targetPreampLinear: Float = 1f
    private var preampStep: Float = 0f
    private var currentPreampDb: Float = 0f
    private var targetPreampDb: Float = 0f

    // Per-filter SVF coefficients and per-block linear deltas
    private var a1 = FloatArray(MAX_FILTERS)
    private var a2 = FloatArray(MAX_FILTERS)
    private var a3 = FloatArray(MAX_FILTERS)
    private var m0 = FloatArray(MAX_FILTERS)
    private var m1 = FloatArray(MAX_FILTERS)
    private var m2 = FloatArray(MAX_FILTERS)
    private var da1 = FloatArray(MAX_FILTERS)
    private var da2 = FloatArray(MAX_FILTERS)
    private var da3 = FloatArray(MAX_FILTERS)
    private var dm0 = FloatArray(MAX_FILTERS)
    private var dm1 = FloatArray(MAX_FILTERS)
    private var dm2 = FloatArray(MAX_FILTERS)
    private var filterActive = BooleanArray(MAX_FILTERS)

    // Per-filter, per-channel trapezoidal integrator states: index = band * channelCount + ch
    private var ic1eq = FloatArray(0)
    private var ic2eq = FloatArray(0)
    private var frameScratch = FloatArray(MAX_CHANNELS)

    private var gainSmoothCoeff: Float = 0.1f
    private var hasAnyBoost: Boolean = false

    /**
     * Updates the equalizer configuration from any thread.
     *
     * When [parametricProfile] is non-null, its exact filter list replaces the 10-band graphic
     * cascade. [preampDb] is applied directly in both modes (pass `parametricProfile.preampDb`
     * when activating an AutoEQ profile).
     */
    fun configure(
        enabled: Boolean,
        gainsDb: FloatArray,
        preampDb: Float,
        parametricProfile: AutoEqProfile? = null,
    ) {
        synchronized(lock) {
            val sanitizedGains = FloatArray(EqLayout.BAND_COUNT)
            val copyCount = gainsDb.size.coerceAtMost(EqLayout.BAND_COUNT)
            for (i in 0 until copyCount) {
                val g = gainsDb[i]
                sanitizedGains[i] = if (g.isFinite()) g.coerceIn(EqLayout.MIN_DB, EqLayout.MAX_DB) else 0f
            }

            val sanitizedPreamp = if (preampDb.isFinite()) {
                if (parametricProfile != null) {
                    preampDb.coerceIn(MIN_PARAMETRIC_PREAMP_DB, MAX_PARAMETRIC_PREAMP_DB)
                } else {
                    preampDb.coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB)
                }
            } else {
                0f
            }

            val clampedProfile = parametricProfile?.takeIf { it.filters.isNotEmpty() }?.let { profile ->
                val limitedFilters = if (profile.filters.size > MAX_FILTERS) {
                    profile.filters.subList(0, MAX_FILTERS)
                } else {
                    profile.filters
                }
                AutoEqProfile(
                    preampDb = if (profile.preampDb.isFinite()) profile.preampDb else 0f,
                    filters = limitedFilters.toList(),
                )
            }

            val topologyKey = computeTopologyKey(clampedProfile)
            val nonFlat = computeIsNonFlat(sanitizedGains, sanitizedPreamp, clampedProfile)
            pendingConfig = EqConfig(
                enabled = enabled,
                bandGainsDb = sanitizedGains,
                preampDb = sanitizedPreamp,
                parametricProfile = clampedProfile,
                topologyKey = topologyKey,
                isNonFlat = nonFlat,
            )
        }
    }

    /**
     * Enables or disables EQ processing while preserving the configured curve and preamp.
     */
    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            val current = pendingConfig
            if (current.enabled == enabled) return
            pendingConfig = EqConfig(
                enabled = enabled,
                bandGainsDb = current.bandGainsDb,
                preampDb = current.preampDb,
                parametricProfile = current.parametricProfile,
                topologyKey = current.topologyKey,
                isNonFlat = current.isNonFlat,
            )
        }
    }

    /**
     * Returns `true` only when the equalizer is enabled and configured with a non-flat curve
     * or non-zero preamp gain.
     */
    fun isEffectivelyActive(): Boolean {
        val cfg = pendingConfig
        return cfg.enabled && cfg.isNonFlat
    }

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

        val blockRate = sampleRate.toDouble() / GLIDE_BLOCK_FRAMES.toDouble()
        gainSmoothCoeff = (1.0 - exp(-1.0 / max(blockRate * GAIN_GLIDE_SECONDS, 1.0))).toFloat()

        ensureStateCapacity(MAX_FILTERS * channelCount)
        resetFilterStates()

        val cfg = pendingConfig
        activeConfig = cfg
        applyTopologyImmediate(cfg)
        snapParametersToTarget(cfg)
        fadeState = FADE_NONE
        topologyFade = 1f
        pendingTopologySwap = false

        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val bytesPerFrame = inputAudioFormat.bytesPerFrame
        if (bytesPerFrame <= 0 || channelCount <= 0 || sampleRate <= 0) return

        val totalFrames = inputBuffer.remaining() / bytesPerFrame
        if (totalFrames <= 0) return
        val totalBytes = totalFrames * bytesPerFrame

        val cfg = pendingConfig
        if (cfg !== activeConfig) {
            activeConfig = cfg
            if (cfg.topologyKey != activeTopologyKey) {
                pendingTopologySwap = true
                if (fadeState != FADE_OUT) {
                    fadeState = FADE_OUT
                }
            } else {
                refreshTargets(cfg)
            }
        }

        val outBuffer = replaceOutputBuffer(totalBytes)

        // Fast zero-math bypass when disabled and fully settled at unity/flat.
        if (canBypass(cfg)) {
            val prevLimit = inputBuffer.limit()
            inputBuffer.limit(inputBuffer.position() + totalBytes)
            outBuffer.put(inputBuffer)
            inputBuffer.limit(prevLimit)
            outBuffer.flip()
            return
        }

        var framesProcessed = 0
        while (framesProcessed < totalFrames) {
            val blockFrames = min(GLIDE_BLOCK_FRAMES, totalFrames - framesProcessed)

            if (pendingTopologySwap && fadeState == FADE_NONE) {
                // Should not occur, safety guard.
                fadeState = FADE_OUT
            }

            prepareBlock(blockFrames, cfg)

            val runLimiter = hasAnyBoost || limiter.currentGain() < 1f - LIMITER_UNITY_EPSILON
            if (encoding == C.ENCODING_PCM_16BIT) {
                processPcm16Block(inputBuffer, outBuffer, blockFrames, runLimiter)
            } else {
                processPcmFloatBlock(inputBuffer, outBuffer, blockFrames, runLimiter)
            }

            if (fadeState == FADE_OUT && topologyFade <= 0f) {
                applyTopologyImmediate(cfg)
                resetFilterStates()
                snapParametersToTarget(cfg)
                pendingTopologySwap = false
                fadeState = FADE_IN
            }

            framesProcessed += blockFrames
        }

        outBuffer.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        resetFilterStates()
        limiter.reset()
        val cfg = pendingConfig
        activeConfig = cfg
        if (cfg.topologyKey != activeTopologyKey) {
            applyTopologyImmediate(cfg)
        }
        snapParametersToTarget(cfg)
        pendingTopologySwap = false
        fadeState = FADE_NONE
        topologyFade = 1f
    }

    override fun onReset() {
        resetFilterStates()
        limiter.reset()
        sampleRate = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        pendingTopologySwap = false
        fadeState = FADE_NONE
        topologyFade = 1f
    }

    private fun canBypass(cfg: EqConfig): Boolean {
        if (cfg.enabled && cfg.isNonFlat) return false
        if (pendingTopologySwap || fadeState != FADE_NONE) return false
        if (abs(currentPreampDb) > ACTIVE_DB_EPSILON || abs(targetPreampDb) > ACTIVE_DB_EPSILON) return false
        if (limiter.currentGain() < 1f - LIMITER_UNITY_EPSILON) return false
        for (i in 0 until filterCount) {
            if (abs(currentGainsDb[i]) > ACTIVE_DB_EPSILON || abs(targetGainsDb[i]) > ACTIVE_DB_EPSILON) {
                return false
            }
        }
        return true
    }

    private fun applyTopologyImmediate(cfg: EqConfig) {
        val profile = cfg.parametricProfile
        if (profile != null && profile.filters.isNotEmpty()) {
            val count = profile.filters.size.coerceAtMost(MAX_FILTERS)
            activeTopology = Array(count) { idx ->
                val f = profile.filters[idx]
                FilterSpec(
                    freqHz = f.freqHz,
                    q = f.q,
                    type = f.type,
                )
            }
            filterCount = count
        } else {
            activeTopology = graphicTopology
            filterCount = EqLayout.BAND_COUNT
        }
        activeTopologyKey = cfg.topologyKey
        refreshTargets(cfg)
    }

    private fun refreshTargets(cfg: EqConfig) {
        val enabled = cfg.enabled
        val profile = cfg.parametricProfile
        var boost = false

        if (enabled && profile != null && profile.filters.isNotEmpty() && activeTopology !== graphicTopology) {
            val count = min(filterCount, profile.filters.size)
            for (i in 0 until count) {
                val g = profile.filters[i].gainDb.coerceIn(MIN_FILTER_GAIN_DB, MAX_FILTER_GAIN_DB)
                targetGainsDb[i] = g
                if (g > ACTIVE_DB_EPSILON) boost = true
            }
            targetPreampDb = cfg.preampDb
        } else if (enabled && activeTopology === graphicTopology) {
            for (i in 0 until EqLayout.BAND_COUNT) {
                val g = cfg.bandGainsDb[i]
                targetGainsDb[i] = g
                if (g > ACTIVE_DB_EPSILON) boost = true
            }
            targetPreampDb = cfg.preampDb
        } else {
            for (i in 0 until filterCount) {
                targetGainsDb[i] = 0f
            }
            targetPreampDb = 0f
        }

        if (targetPreampDb > ACTIVE_DB_EPSILON) boost = true
        targetPreampLinear = dbToLinear(targetPreampDb)
        hasAnyBoost = boost
    }

    private fun snapParametersToTarget(cfg: EqConfig) {
        refreshTargets(cfg)
        currentPreampDb = targetPreampDb
        currentPreampLinear = targetPreampLinear
        preampStep = 0f
        for (i in 0 until filterCount) {
            currentGainsDb[i] = targetGainsDb[i]
            computeBandCoeffsIntoCurrent(i)
            da1[i] = 0f
            da2[i] = 0f
            da3[i] = 0f
            dm0[i] = 0f
            dm1[i] = 0f
            dm2[i] = 0f
        }
    }

    private fun prepareBlock(blockFrames: Int, cfg: EqConfig) {
        if (!pendingTopologySwap) {
            refreshTargets(cfg)
        }
        val invBlock = 1f / blockFrames.toFloat()

        // Smooth preamp gain across the block.
        val diffPreampDb = targetPreampDb - currentPreampDb
        val nextPreampDb = if (abs(diffPreampDb) < CONVERGE_DB_EPSILON) {
            targetPreampDb
        } else {
            currentPreampDb + diffPreampDb * gainSmoothCoeff
        }
        val nextPreampLinear = dbToLinear(nextPreampDb)
        preampStep = (nextPreampLinear - currentPreampLinear) * invBlock
        currentPreampDb = nextPreampDb

        // Step filter gains and compute linear per-sample coefficient deltas.
        val sr = sampleRate.toDouble()
        var boostNow = nextPreampDb > ACTIVE_DB_EPSILON
        for (i in 0 until filterCount) {
            val prevGain = currentGainsDb[i]
            val targetGain = targetGainsDb[i]
            val nextGain = if (abs(targetGain - prevGain) < CONVERGE_DB_EPSILON) {
                targetGain
            } else {
                prevGain + (targetGain - prevGain) * gainSmoothCoeff
            }
            currentGainsDb[i] = nextGain
            if (nextGain > ACTIVE_DB_EPSILON) boostNow = true

            val wasActive = filterActive[i]
            val isNowActive = abs(nextGain) > ACTIVE_DB_EPSILON
            filterActive[i] = wasActive || isNowActive

            if (wasActive || isNowActive) {
                val spec = activeTopology[i]
                computeSvfCoeffs(
                    spec = spec,
                    gainDb = nextGain,
                    sampleRate = sr,
                ) { ta1, ta2, ta3, tm0, tm1, tm2 ->
                    da1[i] = (ta1 - a1[i]) * invBlock
                    da2[i] = (ta2 - a2[i]) * invBlock
                    da3[i] = (ta3 - a3[i]) * invBlock
                    dm0[i] = (tm0 - m0[i]) * invBlock
                    dm1[i] = (tm1 - m1[i]) * invBlock
                    dm2[i] = (tm2 - m2[i]) * invBlock
                }
                if (!wasActive && isNowActive) {
                    resetBandState(i)
                }
            } else {
                da1[i] = 0f
                da2[i] = 0f
                da3[i] = 0f
                dm0[i] = 0f
                dm1[i] = 0f
                dm2[i] = 0f
            }
        }
        hasAnyBoost = boostNow
    }

    private fun processPcm16Block(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        frames: Int,
        runLimiter: Boolean,
    ) {
        val chCount = channelCount
        val fCount = filterCount
        val fadeStep = computeFadeStep()

        for (frame in 0 until frames) {
            currentPreampLinear += preampStep
            val fade = advanceTopologyFade(fadeStep)
            val frameGain = currentPreampLinear * fade

            advanceBandCoefficients(fCount)

            var peak = 0f
            for (ch in 0 until chCount) {
                var s = inputBuffer.short.toFloat() * PCM16_INV
                if (!s.isFinite()) s = 0f
                s *= frameGain
                s = processSampleThroughBands(s, ch, fCount, chCount)
                frameScratch[ch] = s
                val absS = abs(s)
                if (absS > peak) peak = absS
            }

            val limGain = if (runLimiter) limiter.processGain(peak) else 1f
            for (ch in 0 until chCount) {
                val out = frameScratch[ch] * limGain
                val pcm16 = (out * PCM16_SCALE).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                outputBuffer.putShort(pcm16)
            }
        }
        finalizeBlockFilters(fCount)
    }

    private fun processPcmFloatBlock(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        frames: Int,
        runLimiter: Boolean,
    ) {
        val chCount = channelCount
        val fCount = filterCount
        val fadeStep = computeFadeStep()

        for (frame in 0 until frames) {
            currentPreampLinear += preampStep
            val fade = advanceTopologyFade(fadeStep)
            val frameGain = currentPreampLinear * fade

            advanceBandCoefficients(fCount)

            var peak = 0f
            for (ch in 0 until chCount) {
                var s = inputBuffer.float
                if (!s.isFinite()) s = 0f
                s *= frameGain
                s = processSampleThroughBands(s, ch, fCount, chCount)
                frameScratch[ch] = s
                val absS = abs(s)
                if (absS > peak) peak = absS
            }

            val limGain = if (runLimiter) limiter.processGain(peak) else 1f
            for (ch in 0 until chCount) {
                val out = frameScratch[ch] * limGain
                outputBuffer.putFloat(if (out.isFinite()) out else 0f)
            }
        }
        finalizeBlockFilters(fCount)
    }

    private fun advanceBandCoefficients(fCount: Int) {
        for (i in 0 until fCount) {
            if (!filterActive[i]) continue
            a1[i] += da1[i]
            a2[i] += da2[i]
            a3[i] += da3[i]
            m0[i] += dm0[i]
            m1[i] += dm1[i]
            m2[i] += dm2[i]
        }
    }

    private fun processSampleThroughBands(
        input: Float,
        ch: Int,
        fCount: Int,
        chCount: Int,
    ): Float {
        var x = input
        for (b in 0 until fCount) {
            if (!filterActive[b]) continue
            val stateIdx = b * chCount + ch
            val s1 = ic1eq[stateIdx]
            val s2 = ic2eq[stateIdx]

            val v3 = x - s2
            val v1 = a1[b] * s1 + a2[b] * v3
            val v2 = s2 + a2[b] * s1 + a3[b] * v3

            ic1eq[stateIdx] = flushDenormal(2f * v1 - s1)
            ic2eq[stateIdx] = flushDenormal(2f * v2 - s2)

            val y = m0[b] * x + m1[b] * v1 + m2[b] * v2
            x = if (y.isFinite()) y else 0f
        }
        return x
    }

    private fun finalizeBlockFilters(fCount: Int) {
        for (i in 0 until fCount) {
            if (abs(currentGainsDb[i]) <= ACTIVE_DB_EPSILON && abs(targetGainsDb[i]) <= ACTIVE_DB_EPSILON) {
                filterActive[i] = false
                resetBandState(i)
            }
        }
    }

    private fun computeBandCoeffsIntoCurrent(band: Int) {
        val gainDb = currentGainsDb[band]
        val active = abs(gainDb) > ACTIVE_DB_EPSILON
        filterActive[band] = active
        computeSvfCoeffs(
            spec = activeTopology[band],
            gainDb = gainDb,
            sampleRate = sampleRate.toDouble(),
        ) { ta1, ta2, ta3, tm0, tm1, tm2 ->
            a1[band] = ta1
            a2[band] = ta2
            a3[band] = ta3
            m0[band] = tm0
            m1[band] = tm1
            m2[band] = tm2
        }
    }

    private inline fun computeSvfCoeffs(
        spec: FilterSpec,
        gainDb: Float,
        sampleRate: Double,
        out: (a1: Float, a2: Float, a3: Float, m0: Float, m1: Float, m2: Float) -> Unit,
    ) {
        val fc = spec.freqHz.toDouble().coerceIn(10.0, sampleRate * 0.48)
        val q = spec.q.toDouble().coerceIn(0.1, 20.0)
        val gDb = gainDb.toDouble().coerceIn(MIN_FILTER_GAIN_DB.toDouble(), MAX_FILTER_GAIN_DB.toDouble())
        val amp = 10.0.pow(gDb / 40.0)
        val gBase = tan(PI * fc / sampleRate)

        val g: Double
        val k: Double
        val tm0: Double
        val tm1: Double
        val tm2: Double

        when (spec.type) {
            ParametricFilter.Type.PEAKING -> {
                g = gBase
                k = 1.0 / (q * amp)
                tm0 = 1.0
                tm1 = k * (amp * amp - 1.0)
                tm2 = 0.0
            }

            ParametricFilter.Type.LOW_SHELF -> {
                g = gBase / sqrt(amp)
                k = 1.0 / q
                tm0 = 1.0
                tm1 = k * (amp - 1.0)
                tm2 = amp * amp - 1.0
            }

            ParametricFilter.Type.HIGH_SHELF -> {
                g = gBase * sqrt(amp)
                k = 1.0 / q
                tm0 = amp * amp
                tm1 = k * amp * (1.0 - amp)
                tm2 = 1.0 - amp * amp
            }
        }

        val ta1 = 1.0 / (1.0 + g * (g + k))
        val ta2 = g * ta1
        val ta3 = g * ta2
        out(
            ta1.toFloat(),
            ta2.toFloat(),
            ta3.toFloat(),
            tm0.toFloat(),
            tm1.toFloat(),
            tm2.toFloat(),
        )
    }

    private fun computeFadeStep(): Float {
        if (fadeState == FADE_NONE || sampleRate <= 0) return 0f
        return 1f / TOPOLOGY_FADE_FRAMES.toFloat()
    }

    private fun advanceTopologyFade(fadeStep: Float): Float {
        when (fadeState) {
            FADE_OUT -> {
                topologyFade = max(0f, topologyFade - fadeStep)
                return topologyFade
            }

            FADE_IN -> {
                topologyFade = min(1f, topologyFade + fadeStep)
                if (topologyFade >= 1f) {
                    fadeState = FADE_NONE
                }
                return topologyFade
            }

            else -> return 1f
        }
    }

    private fun ensureStateCapacity(size: Int) {
        if (ic1eq.size < size) {
            ic1eq = FloatArray(size)
            ic2eq = FloatArray(size)
        }
    }

    private fun resetFilterStates() {
        ic1eq.fill(0f)
        ic2eq.fill(0f)
    }

    private fun resetBandState(band: Int) {
        val chCount = channelCount
        if (chCount <= 0) return
        val start = band * chCount
        val end = min(start + chCount, ic1eq.size)
        for (idx in start until end) {
            ic1eq[idx] = 0f
            ic2eq[idx] = 0f
        }
    }

    private fun flushDenormal(value: Float): Float =
        if (!value.isFinite() || abs(value) < DENORMAL_THRESHOLD) 0f else value

    private fun dbToLinear(db: Float): Float =
        10.0.pow(db.toDouble() / 20.0).toFloat()

    private fun computeTopologyKey(profile: AutoEqProfile?): Int {
        if (profile == null || profile.filters.isEmpty()) return 0
        var hash = 17
        for (f in profile.filters) {
            hash = 31 * hash + f.type.ordinal
            hash = 31 * hash + f.freqHz.toBits()
            hash = 31 * hash + f.q.toBits()
        }
        return if (hash == 0) 1 else hash
    }

    private fun computeIsNonFlat(
        gainsDb: FloatArray,
        preampDb: Float,
        profile: AutoEqProfile?,
    ): Boolean {
        if (abs(preampDb) > ACTIVE_DB_EPSILON) return true
        if (profile != null && profile.filters.isNotEmpty()) {
            for (f in profile.filters) {
                if (abs(f.gainDb) > ACTIVE_DB_EPSILON) return true
            }
            return false
        }
        for (g in gainsDb) {
            if (abs(g) > ACTIVE_DB_EPSILON) return true
        }
        return false
    }

    private companion object {
        const val MAX_FILTERS = 64
        const val MAX_CHANNELS = 8
        const val GLIDE_BLOCK_FRAMES = 64
        const val TOPOLOGY_FADE_FRAMES = 128
        const val GAIN_GLIDE_SECONDS = 0.025
        const val ACTIVE_DB_EPSILON = 0.01f
        const val CONVERGE_DB_EPSILON = 0.005f
        const val LIMITER_UNITY_EPSILON = 1e-6f
        const val DENORMAL_THRESHOLD = 1e-12f
        const val SHELF_Q = 0.70710677f
        const val MIN_FILTER_GAIN_DB = -24f
        const val MAX_FILTER_GAIN_DB = 24f
        const val MIN_PARAMETRIC_PREAMP_DB = -24f
        const val MAX_PARAMETRIC_PREAMP_DB = 12f
        const val PCM16_INV = 1f / 32768f
        const val PCM16_SCALE = 32768f

        const val FADE_NONE = 0
        const val FADE_OUT = 1
        const val FADE_IN = 2
    }
}
