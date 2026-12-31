package iad1tya.echo.music.playback.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure-Kotlin DJ Automix transition filter combining:
 * - 3-band DJ EQ (250 Hz low shelf, 1 kHz peaking bell, 4 kHz high shelf, `-24..+6 dB`)
 * - 24 dB/oct Butterworth Cytomic SVF High-Pass Filter (cascaded 2-stage)
 * - 24 dB/oct Butterworth Cytomic SVF Low-Pass Filter (cascaded 2-stage)
 * - Soft damped stereo feedback echo (`delay <= 1s`)
 *
 * Thread-safe parameter updates are passed via an immutable `@Volatile` snapshot and
 * smoothly glided on the audio thread in 64-frame blocks for click-free sweeps.
 * Intentionally contains zero Android or Media3 imports.
 */
class TransitionFilter {

    private class Params(
        val sampleRate: Int,
        val highPassHz: Float,
        val lowPassHz: Float,
        val lowDb: Float,
        val midDb: Float,
        val highDb: Float,
        val echoWet: Float,
    )

    private class SvfStage {
        var ic1L = 0f
        var ic2L = 0f
        var ic1R = 0f
        var ic2R = 0f

        var a1 = 0f
        var a2 = 0f
        var a3 = 0f
        var m0 = 1f
        var m1 = 0f
        var m2 = 0f

        var da1 = 0f
        var da2 = 0f
        var da3 = 0f
        var dm0 = 0f
        var dm1 = 0f
        var dm2 = 0f

        fun resetState() {
            ic1L = 0f
            ic2L = 0f
            ic1R = 0f
            ic2R = 0f
        }

        fun setCoeffsImmediate(ta1: Float, ta2: Float, ta3: Float, tm0: Float, tm1: Float, tm2: Float) {
            a1 = ta1
            a2 = ta2
            a3 = ta3
            m0 = tm0
            m1 = tm1
            m2 = tm2
            da1 = 0f
            da2 = 0f
            da3 = 0f
            dm0 = 0f
            dm1 = 0f
            dm2 = 0f
        }

        fun setTargetCoeffs(
            ta1: Float,
            ta2: Float,
            ta3: Float,
            tm0: Float,
            tm1: Float,
            tm2: Float,
            invBlock: Float,
        ) {
            da1 = (ta1 - a1) * invBlock
            da2 = (ta2 - a2) * invBlock
            da3 = (ta3 - a3) * invBlock
            dm0 = (tm0 - m0) * invBlock
            dm1 = (tm1 - m1) * invBlock
            dm2 = (tm2 - m2) * invBlock
        }

        fun stepCoeffs() {
            a1 += da1
            a2 += da2
            a3 += da3
            m0 += dm0
            m1 += dm1
            m2 += dm2
        }

        fun processLeft(x: Float): Float {
            val v3 = x - ic2L
            val v1 = a1 * ic1L + a2 * v3
            val v2 = ic2L + a2 * ic1L + a3 * v3
            ic1L = flushDenormal(2f * v1 - ic1L)
            ic2L = flushDenormal(2f * v2 - ic2L)
            val y = m0 * x + m1 * v1 + m2 * v2
            return if (y.isFinite()) y else 0f
        }

        fun processRight(x: Float): Float {
            val v3 = x - ic2R
            val v1 = a1 * ic1R + a2 * v3
            val v2 = ic2R + a2 * ic1R + a3 * v3
            ic1R = flushDenormal(2f * v1 - ic1R)
            ic2R = flushDenormal(2f * v2 - ic2R)
            val y = m0 * x + m1 * v1 + m2 * v2
            return if (y.isFinite()) y else 0f
        }
    }

    @Volatile
    private var pendingParams: Params = Params(
        sampleRate = DEFAULT_SAMPLE_RATE,
        highPassHz = MIN_CUTOFF_HZ,
        lowPassHz = MAX_CUTOFF_HZ,
        lowDb = 0f,
        midDb = 0f,
        highDb = 0f,
        echoWet = 0f,
    )

    @Volatile
    private var resetRequested: Boolean = false

    // Audio-thread state
    private var sampleRate: Int = DEFAULT_SAMPLE_RATE
    private var curHpfHz: Float = MIN_CUTOFF_HZ
    private var curLpfHz: Float = maxBypassLpfHz(DEFAULT_SAMPLE_RATE)
    private var curLowDb: Float = 0f
    private var curMidDb: Float = 0f
    private var curHighDb: Float = 0f
    private var curEchoWet: Float = 0f

    private var hpfActive = false
    private var lpfActive = false
    private var lowEqActive = false
    private var midEqActive = false
    private var highEqActive = false

    private val lowEq = SvfStage()
    private val midEq = SvfStage()
    private val highEq = SvfStage()
    private val hpfStage1 = SvfStage()
    private val hpfStage2 = SvfStage()
    private val lpfStage1 = SvfStage()
    private val lpfStage2 = SvfStage()

    private var echoDelayFrames: Int = computeDelayFrames(DEFAULT_SAMPLE_RATE)
    private var echoLeft = FloatArray(echoDelayFrames)
    private var echoRight = FloatArray(echoDelayFrames)
    private var echoIndex: Int = 0
    private var echoLpL: Float = 0f
    private var echoLpR: Float = 0f
    private var echoDampCoeff: Float = computeEchoDampCoeff(DEFAULT_SAMPLE_RATE)
    private var echoHasEnergy: Boolean = false
    private var smoothCoeff: Float = computeBlockSmoothCoeff(DEFAULT_SAMPLE_RATE)

    init {
        snapAllCoeffs()
    }

    /**
     * Thread-safely updates target transition filter parameters.
     */
    fun update(
        sampleRate: Int,
        highPassHz: Float,
        lowPassHz: Float,
        lowDb: Float,
        midDb: Float,
        highDb: Float,
        echoWet: Float,
    ) {
        val sr = sampleRate.coerceIn(MIN_SAMPLE_RATE, MAX_SAMPLE_RATE)
        val maxCutoff = sr * MAX_NYQUIST_RATIO
        val hp = sanitize(highPassHz, MIN_CUTOFF_HZ).coerceIn(MIN_CUTOFF_HZ, maxCutoff)
        val lp = sanitize(lowPassHz, maxCutoff).coerceIn(MIN_CUTOFF_HZ, maxCutoff)
        val lDb = sanitize(lowDb, 0f).coerceIn(MIN_EQ_DB, MAX_EQ_DB)
        val mDb = sanitize(midDb, 0f).coerceIn(MIN_EQ_DB, MAX_EQ_DB)
        val hDb = sanitize(highDb, 0f).coerceIn(MIN_EQ_DB, MAX_EQ_DB)
        val wet = sanitize(echoWet, 0f).coerceIn(0f, 1f)

        pendingParams = Params(
            sampleRate = sr,
            highPassHz = hp,
            lowPassHz = lp,
            lowDb = lDb,
            midDb = mDb,
            highDb = hDb,
            echoWet = wet,
        )
    }

    /**
     * Requests a clean reset of all filter and echo delay states.
     * Safe to call from any thread; clears immediately on the next [processStereo] call.
     */
    fun reset() {
        resetRequested = true
    }

    /**
     * Processes [frameCount] interleaved stereo frames in-place with zero per-sample allocations.
     */
    fun processStereo(samples: FloatArray, frameCount: Int) {
        val safeFrames = min(frameCount, samples.size / 2)
        if (safeFrames <= 0) return

        val p = pendingParams
        if (p.sampleRate != sampleRate) {
            reconfigureSampleRate(p.sampleRate)
        }
        if (resetRequested) {
            resetRequested = false
            performReset(p)
        }

        val lpfBypass = maxBypassLpfHz(sampleRate)
        if (isNeutral(p, lpfBypass)) {
            return
        }

        var processed = 0
        while (processed < safeFrames) {
            val blockFrames = min(GLIDE_BLOCK_FRAMES, safeFrames - processed)
            val invBlock = 1f / blockFrames.toFloat()

            prepareBlock(p, lpfBypass, invBlock)

            val runLow = lowEqActive
            val runMid = midEqActive
            val runHigh = highEqActive
            val runHpf = hpfActive
            val runLpf = lpfActive
            val runEcho = curEchoWet > ECHO_EPSILON || p.echoWet > ECHO_EPSILON || echoHasEnergy

            var idx = processed * 2
            for (i in 0 until blockFrames) {
                var l = samples[idx]
                var r = samples[idx + 1]
                if (!l.isFinite()) l = 0f
                if (!r.isFinite()) r = 0f

                if (runLow) {
                    lowEq.stepCoeffs()
                    l = lowEq.processLeft(l)
                    r = lowEq.processRight(r)
                }
                if (runMid) {
                    midEq.stepCoeffs()
                    l = midEq.processLeft(l)
                    r = midEq.processRight(r)
                }
                if (runHigh) {
                    highEq.stepCoeffs()
                    l = highEq.processLeft(l)
                    r = highEq.processRight(r)
                }
                if (runHpf) {
                    hpfStage1.stepCoeffs()
                    hpfStage2.stepCoeffs()
                    l = hpfStage2.processLeft(hpfStage1.processLeft(l))
                    r = hpfStage2.processRight(hpfStage1.processRight(r))
                }
                if (runLpf) {
                    lpfStage1.stepCoeffs()
                    lpfStage2.stepCoeffs()
                    l = lpfStage2.processLeft(lpfStage1.processLeft(l))
                    r = lpfStage2.processRight(lpfStage1.processRight(r))
                }
                if (runEcho) {
                    val wet = curEchoWet
                    val delayedL = echoLeft[echoIndex]
                    val delayedR = echoRight[echoIndex]

                    val d = echoDampCoeff
                    echoLpL = flushDenormal((1f - d) * delayedL + d * echoLpL)
                    echoLpR = flushDenormal((1f - d) * delayedR + d * echoLpR)

                    val fbInL = l + ECHO_FEEDBACK * (0.75f * echoLpL + 0.25f * echoLpR)
                    val fbInR = r + ECHO_FEEDBACK * (0.75f * echoLpR + 0.25f * echoLpL)
                    echoLeft[echoIndex] = flushDenormal(softClip(fbInL))
                    echoRight[echoIndex] = flushDenormal(softClip(fbInR))

                    echoIndex++
                    if (echoIndex >= echoDelayFrames) {
                        echoIndex = 0
                    }

                    val dryMix = 1f - 0.25f * wet
                    val wetMix = 0.75f * wet
                    l = dryMix * l + wetMix * delayedL
                    r = dryMix * r + wetMix * delayedR

                    echoHasEnergy = abs(echoLpL) > ECHO_TAIL_EPSILON ||
                        abs(echoLpR) > ECHO_TAIL_EPSILON ||
                        abs(delayedL) > ECHO_TAIL_EPSILON ||
                        abs(delayedR) > ECHO_TAIL_EPSILON
                }

                samples[idx] = if (l.isFinite()) l else 0f
                samples[idx + 1] = if (r.isFinite()) r else 0f
                idx += 2
            }

            finalizeInactiveStages(p, lpfBypass)
            processed += blockFrames
        }
    }

    private fun reconfigureSampleRate(newSr: Int) {
        sampleRate = newSr
        smoothCoeff = computeBlockSmoothCoeff(newSr)
        echoDampCoeff = computeEchoDampCoeff(newSr)
        echoDelayFrames = computeDelayFrames(newSr)
        echoLeft = FloatArray(echoDelayFrames)
        echoRight = FloatArray(echoDelayFrames)
        echoIndex = 0
        echoLpL = 0f
        echoLpR = 0f
        echoHasEnergy = false
        curLpfHz = curLpfHz.coerceIn(MIN_CUTOFF_HZ, maxBypassLpfHz(newSr))
        curHpfHz = curHpfHz.coerceIn(MIN_CUTOFF_HZ, newSr * MAX_NYQUIST_RATIO)
        clearAllStates()
        snapAllCoeffs()
    }

    private fun performReset(p: Params) {
        clearAllStates()
        val lpfBypass = maxBypassLpfHz(sampleRate)
        curHpfHz = p.highPassHz.coerceIn(MIN_CUTOFF_HZ, sampleRate * MAX_NYQUIST_RATIO)
        curLpfHz = p.lowPassHz.coerceIn(MIN_CUTOFF_HZ, lpfBypass)
        curLowDb = p.lowDb
        curMidDb = p.midDb
        curHighDb = p.highDb
        curEchoWet = p.echoWet
        snapAllCoeffs()
    }

    private fun clearAllStates() {
        lowEq.resetState()
        midEq.resetState()
        highEq.resetState()
        hpfStage1.resetState()
        hpfStage2.resetState()
        lpfStage1.resetState()
        lpfStage2.resetState()
        echoLeft.fill(0f)
        echoRight.fill(0f)
        echoIndex = 0
        echoLpL = 0f
        echoLpR = 0f
        echoHasEnergy = false
    }

    private fun isNeutral(p: Params, lpfBypass: Float): Boolean =
        p.highPassHz <= HPF_BYPASS_HZ && curHpfHz <= HPF_BYPASS_HZ &&
            p.lowPassHz >= lpfBypass && curLpfHz >= lpfBypass &&
            abs(p.lowDb) < EQ_EPSILON && abs(curLowDb) < EQ_EPSILON &&
            abs(p.midDb) < EQ_EPSILON && abs(curMidDb) < EQ_EPSILON &&
            abs(p.highDb) < EQ_EPSILON && abs(curHighDb) < EQ_EPSILON &&
            p.echoWet <= ECHO_EPSILON && curEchoWet <= ECHO_EPSILON &&
            !echoHasEnergy

    private fun prepareBlock(p: Params, lpfBypass: Float, invBlock: Float) {
        val sr = sampleRate.toDouble()
        val alpha = smoothCoeff

        // Glide EQ gains linearly in dB.
        val nextLow = glideLinear(curLowDb, p.lowDb, alpha, EQ_CONVERGE_EPSILON)
        val nextMid = glideLinear(curMidDb, p.midDb, alpha, EQ_CONVERGE_EPSILON)
        val nextHigh = glideLinear(curHighDb, p.highDb, alpha, EQ_CONVERGE_EPSILON)
        curLowDb = nextLow
        curMidDb = nextMid
        curHighDb = nextHigh

        // Glide filter cutoffs logarithmically for smooth musical sweeps.
        val targetHp = p.highPassHz.coerceIn(MIN_CUTOFF_HZ, sampleRate * MAX_NYQUIST_RATIO)
        val targetLp = p.lowPassHz.coerceIn(MIN_CUTOFF_HZ, lpfBypass)
        curHpfHz = glideLog(curHpfHz, targetHp, alpha)
        curLpfHz = glideLog(curLpfHz, targetLp, alpha)

        // Glide echo wet amount.
        curEchoWet = glideLinear(curEchoWet, p.echoWet, alpha, ECHO_EPSILON)

        val needLow = abs(nextLow) > EQ_EPSILON
        if (needLow && !lowEqActive) lowEq.resetState()
        lowEqActive = lowEqActive || needLow
        if (lowEqActive) {
            setShelfTarget(lowEq, LOW_EQ_HZ, SHELF_Q, nextLow, isHighShelf = false, sr = sr, invBlock = invBlock)
        }

        val needMid = abs(nextMid) > EQ_EPSILON
        if (needMid && !midEqActive) midEq.resetState()
        midEqActive = midEqActive || needMid
        if (midEqActive) {
            setPeakTarget(midEq, MID_EQ_HZ, MID_EQ_Q, nextMid, sr, invBlock)
        }

        val needHigh = abs(nextHigh) > EQ_EPSILON
        if (needHigh && !highEqActive) highEq.resetState()
        highEqActive = highEqActive || needHigh
        if (highEqActive) {
            setShelfTarget(highEq, HIGH_EQ_HZ, SHELF_Q, nextHigh, isHighShelf = true, sr = sr, invBlock = invBlock)
        }

        val needHpf = curHpfHz > HPF_BYPASS_HZ || targetHp > HPF_BYPASS_HZ
        if (needHpf && !hpfActive) {
            hpfStage1.resetState()
            hpfStage2.resetState()
        }
        hpfActive = hpfActive || needHpf
        if (hpfActive) {
            setHighPassTarget(hpfStage1, curHpfHz, BUTTERWORTH_Q1, sr, invBlock)
            setHighPassTarget(hpfStage2, curHpfHz, BUTTERWORTH_Q2, sr, invBlock)
        }

        val needLpf = curLpfHz < lpfBypass || targetLp < lpfBypass
        if (needLpf && !lpfActive) {
            lpfStage1.resetState()
            lpfStage2.resetState()
        }
        lpfActive = lpfActive || needLpf
        if (lpfActive) {
            setLowPassTarget(lpfStage1, curLpfHz, BUTTERWORTH_Q1, sr, invBlock)
            setLowPassTarget(lpfStage2, curLpfHz, BUTTERWORTH_Q2, sr, invBlock)
        }
    }

    private fun finalizeInactiveStages(p: Params, lpfBypass: Float) {
        if (abs(curLowDb) <= EQ_EPSILON && abs(p.lowDb) <= EQ_EPSILON) {
            lowEqActive = false
            lowEq.resetState()
        }
        if (abs(curMidDb) <= EQ_EPSILON && abs(p.midDb) <= EQ_EPSILON) {
            midEqActive = false
            midEq.resetState()
        }
        if (abs(curHighDb) <= EQ_EPSILON && abs(p.highDb) <= EQ_EPSILON) {
            highEqActive = false
            highEq.resetState()
        }
        if (curHpfHz <= HPF_BYPASS_HZ && p.highPassHz <= HPF_BYPASS_HZ) {
            hpfActive = false
            hpfStage1.resetState()
            hpfStage2.resetState()
        }
        if (curLpfHz >= lpfBypass && p.lowPassHz >= lpfBypass) {
            lpfActive = false
            lpfStage1.resetState()
            lpfStage2.resetState()
        }
        if (curEchoWet <= ECHO_EPSILON && p.echoWet <= ECHO_EPSILON) {
            if (echoHasEnergy) {
                echoLeft.fill(0f)
                echoRight.fill(0f)
                echoLpL = 0f
                echoLpR = 0f
                echoIndex = 0
                echoHasEnergy = false
            }
        }
    }

    private fun snapAllCoeffs() {
        val sr = sampleRate.toDouble()
        setShelfImmediate(lowEq, LOW_EQ_HZ, SHELF_Q, curLowDb, isHighShelf = false, sr = sr)
        setPeakImmediate(midEq, MID_EQ_HZ, MID_EQ_Q, curMidDb, sr)
        setShelfImmediate(highEq, HIGH_EQ_HZ, SHELF_Q, curHighDb, isHighShelf = true, sr = sr)
        setHighPassImmediate(hpfStage1, curHpfHz, BUTTERWORTH_Q1, sr)
        setHighPassImmediate(hpfStage2, curHpfHz, BUTTERWORTH_Q2, sr)
        setLowPassImmediate(lpfStage1, curLpfHz, BUTTERWORTH_Q1, sr)
        setLowPassImmediate(lpfStage2, curLpfHz, BUTTERWORTH_Q2, sr)
    }

    private fun setPeakImmediate(stage: SvfStage, freqHz: Float, q: Float, gainDb: Float, sr: Double) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val amp = 10.0.pow(gainDb.toDouble() / 40.0)
        val g = tan(PI * fc / sr)
        val k = 1.0 / (q.toDouble() * amp)
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setCoeffsImmediate(
            a1.toFloat(),
            a2.toFloat(),
            a3.toFloat(),
            1f,
            (k * (amp * amp - 1.0)).toFloat(),
            0f,
        )
    }

    private fun setPeakTarget(
        stage: SvfStage,
        freqHz: Float,
        q: Float,
        gainDb: Float,
        sr: Double,
        invBlock: Float,
    ) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val amp = 10.0.pow(gainDb.toDouble() / 40.0)
        val g = tan(PI * fc / sr)
        val k = 1.0 / (q.toDouble() * amp)
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setTargetCoeffs(
            a1.toFloat(),
            a2.toFloat(),
            a3.toFloat(),
            1f,
            (k * (amp * amp - 1.0)).toFloat(),
            0f,
            invBlock,
        )
    }

    private fun setShelfImmediate(
        stage: SvfStage,
        freqHz: Float,
        q: Float,
        gainDb: Float,
        isHighShelf: Boolean,
        sr: Double,
    ) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val amp = 10.0.pow(gainDb.toDouble() / 40.0)
        val gBase = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val g = if (isHighShelf) gBase * sqrt(amp) else gBase / sqrt(amp)
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        val m0: Double
        val m1: Double
        val m2: Double
        if (isHighShelf) {
            m0 = amp * amp
            m1 = k * amp * (1.0 - amp)
            m2 = 1.0 - amp * amp
        } else {
            m0 = 1.0
            m1 = k * (amp - 1.0)
            m2 = amp * amp - 1.0
        }
        stage.setCoeffsImmediate(
            a1.toFloat(),
            a2.toFloat(),
            a3.toFloat(),
            m0.toFloat(),
            m1.toFloat(),
            m2.toFloat(),
        )
    }

    private fun setShelfTarget(
        stage: SvfStage,
        freqHz: Float,
        q: Float,
        gainDb: Float,
        isHighShelf: Boolean,
        sr: Double,
        invBlock: Float,
    ) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val amp = 10.0.pow(gainDb.toDouble() / 40.0)
        val gBase = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val g = if (isHighShelf) gBase * sqrt(amp) else gBase / sqrt(amp)
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        val m0: Double
        val m1: Double
        val m2: Double
        if (isHighShelf) {
            m0 = amp * amp
            m1 = k * amp * (1.0 - amp)
            m2 = 1.0 - amp * amp
        } else {
            m0 = 1.0
            m1 = k * (amp - 1.0)
            m2 = amp * amp - 1.0
        }
        stage.setTargetCoeffs(
            a1.toFloat(),
            a2.toFloat(),
            a3.toFloat(),
            m0.toFloat(),
            m1.toFloat(),
            m2.toFloat(),
            invBlock,
        )
    }

    private fun setLowPassImmediate(stage: SvfStage, freqHz: Float, q: Float, sr: Double) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val g = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setCoeffsImmediate(a1.toFloat(), a2.toFloat(), a3.toFloat(), 0f, 0f, 1f)
    }

    private fun setLowPassTarget(
        stage: SvfStage,
        freqHz: Float,
        q: Float,
        sr: Double,
        invBlock: Float,
    ) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val g = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setTargetCoeffs(a1.toFloat(), a2.toFloat(), a3.toFloat(), 0f, 0f, 1f, invBlock)
    }

    private fun setHighPassImmediate(stage: SvfStage, freqHz: Float, q: Float, sr: Double) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val g = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setCoeffsImmediate(a1.toFloat(), a2.toFloat(), a3.toFloat(), 1f, (-k).toFloat(), -1f)
    }

    private fun setHighPassTarget(
        stage: SvfStage,
        freqHz: Float,
        q: Float,
        sr: Double,
        invBlock: Float,
    ) {
        val fc = freqHz.toDouble().coerceIn(10.0, sr * MAX_NYQUIST_RATIO.toDouble())
        val g = tan(PI * fc / sr)
        val k = 1.0 / q.toDouble()
        val a1 = 1.0 / (1.0 + g * (g + k))
        val a2 = g * a1
        val a3 = g * a2
        stage.setTargetCoeffs(
            a1.toFloat(),
            a2.toFloat(),
            a3.toFloat(),
            1f,
            (-k).toFloat(),
            -1f,
            invBlock,
        )
    }

    private fun glideLinear(current: Float, target: Float, alpha: Float, epsilon: Float): Float {
        val diff = target - current
        return if (abs(diff) <= epsilon) target else current + diff * alpha
    }

    private fun glideLog(current: Float, target: Float, alpha: Float): Float {
        val safeCur = max(current, MIN_CUTOFF_HZ)
        val safeTarget = max(target, MIN_CUTOFF_HZ)
        val ratio = safeTarget / safeCur
        if (abs(ratio - 1f) < 0.002f) return safeTarget
        return exp(ln(safeCur.toDouble()) + (ln(safeTarget.toDouble()) - ln(safeCur.toDouble())) * alpha.toDouble()).toFloat()
    }

    private fun softClip(value: Float): Float =
        value / (1f + abs(value))

    private fun sanitize(value: Float, fallback: Float): Float =
        if (value.isFinite()) value else fallback

    private companion object {
        const val DEFAULT_SAMPLE_RATE = 48_000
        const val MIN_SAMPLE_RATE = 8_000
        const val MAX_SAMPLE_RATE = 192_000
        const val GLIDE_BLOCK_FRAMES = 64
        const val SMOOTH_TIME_SECONDS = 0.015

        const val MIN_CUTOFF_HZ = 20f
        const val MAX_CUTOFF_HZ = 20_000f
        const val HPF_BYPASS_HZ = 20.5f
        const val MAX_NYQUIST_RATIO = 0.48f

        const val LOW_EQ_HZ = 250f
        const val MID_EQ_HZ = 1_000f
        const val HIGH_EQ_HZ = 4_000f
        const val SHELF_Q = 0.70710677f
        const val MID_EQ_Q = 1.0f
        const val MIN_EQ_DB = -24f
        const val MAX_EQ_DB = 6f
        const val EQ_EPSILON = 0.01f
        const val EQ_CONVERGE_EPSILON = 0.005f

        // 4th-order (24 dB/oct) Butterworth cascaded biquad/SVF Q factors:
        // Q1 = 1 / (2 * cos(pi / 8)), Q2 = 1 / (2 * cos(3 * pi / 8))
        const val BUTTERWORTH_Q1 = 0.5411961f
        const val BUTTERWORTH_Q2 = 1.306563f

        const val ECHO_DELAY_SECONDS = 0.375f
        const val ECHO_FEEDBACK = 0.42f
        const val ECHO_DAMP_HZ = 4_000.0
        const val ECHO_EPSILON = 1e-4f
        const val ECHO_TAIL_EPSILON = 1e-5f
        const val DENORMAL_THRESHOLD = 1e-12f

        fun flushDenormal(value: Float): Float =
            if (!value.isFinite() || abs(value) < DENORMAL_THRESHOLD) 0f else value

        fun maxBypassLpfHz(sampleRate: Int): Float =
            min(sampleRate * 0.46f, 19_500f)

        fun computeDelayFrames(sampleRate: Int): Int =
            (sampleRate * ECHO_DELAY_SECONDS).roundToInt().coerceIn(1, sampleRate)

        fun computeEchoDampCoeff(sampleRate: Int): Float =
            exp(-2.0 * PI * ECHO_DAMP_HZ / sampleRate.toDouble()).toFloat()

        fun computeBlockSmoothCoeff(sampleRate: Int): Float {
            val blockRate = sampleRate.toDouble() / GLIDE_BLOCK_FRAMES.toDouble()
            return (1.0 - exp(-1.0 / max(blockRate * SMOOTH_TIME_SECONDS, 1.0))).toFloat()
        }
    }
}
