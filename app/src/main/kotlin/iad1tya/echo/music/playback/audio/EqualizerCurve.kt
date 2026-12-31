package iad1tya.echo.music.playback.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-JVM layout constants, serialization helpers, presets, and AutoEQ parser
 * for Wavyn Music's 10-band graphic and parametric equalizer engine.
 *
 * Intentionally contains zero Android or Media3 imports so DSP curves and parser
 * logic can be verified directly with JVM unit tests.
 */
object EqLayout {
    const val BAND_COUNT = 10

    val FREQUENCIES_HZ: FloatArray = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f,
    )

    val LABELS: List<String> = listOf(
        "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K",
    )

    const val MIN_DB = -12f
    const val MAX_DB = 12f
    const val MIN_PREAMP_DB = -12f
    const val MAX_PREAMP_DB = 6f
    const val DEFAULT_Q = 1.41f

    /**
     * Computes a conservative negative makeup gain (~50% of the highest positive band boost),
     * clamped to [MIN_PREAMP_DB]..0 dB, to reduce limiter engagement on boosted presets.
     */
    fun recommendedPreampDb(gainsDb: FloatArray): Float {
        var peakBoost = 0f
        val limit = gainsDb.size.coerceAtMost(BAND_COUNT)
        for (i in 0 until limit) {
            val g = gainsDb[i]
            if (g.isFinite() && g > peakBoost) {
                peakBoost = g
            }
        }
        if (peakBoost <= 0f) return 0f
        return (-peakBoost * 0.5f).coerceIn(MIN_PREAMP_DB, 0f)
    }

    /**
     * Encodes 10 band gains as a locale-independent comma-separated string,
     * clamping each value to [MIN_DB]..[MAX_DB] and padding missing bands with `0f`.
     */
    fun encodeGains(gainsDb: FloatArray): String = buildString {
        for (i in 0 until BAND_COUNT) {
            if (i > 0) append(',')
            val raw = if (i < gainsDb.size) gainsDb[i] else 0f
            val sanitized = if (raw.isFinite()) raw.coerceIn(MIN_DB, MAX_DB) else 0f
            append(sanitized)
        }
    }

    /**
     * Decodes a comma-separated gain string into a 10-element array clamped to
     * [MIN_DB]..[MAX_DB]. Safely falls back to zeros for blank or malformed entries.
     */
    fun decodeGains(encoded: String): FloatArray {
        val result = FloatArray(BAND_COUNT)
        if (encoded.isBlank()) return result
        val parts = encoded.split(',')
        val count = parts.size.coerceAtMost(BAND_COUNT)
        for (i in 0 until count) {
            val parsed = parts[i].trim().toFloatOrNull()
            result[i] = if (parsed != null && parsed.isFinite()) {
                parsed.coerceIn(MIN_DB, MAX_DB)
            } else {
                0f
            }
        }
        return result
    }
}

/**
 * 16 built-in 10-band equalizer presets plus [CUSTOM].
 * Callers should treat [gainsDb] as read-only and copy before mutating.
 */
enum class EqPreset(val displayName: String, val gainsDb: FloatArray) {
    FLAT("Flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("Bass Boost", floatArrayOf(6f, 5f, 4f, 2f, 0.5f, 0f, 0f, 0f, 0f, 0f)),
    BASS_REDUCER("Bass Reducer", floatArrayOf(-6f, -5f, -3.5f, -2f, 0f, 0f, 0f, 0f, 0f, 0f)),
    TREBLE_BOOST("Treble Boost", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0.5f, 2f, 4f, 5f, 6f)),
    VOCAL_BOOST("Vocal Boost", floatArrayOf(-2f, -1.5f, -0.5f, 1.5f, 3.5f, 4f, 3f, 1.5f, 0f, -1f)),
    POP("Pop", floatArrayOf(-1f, 1f, 3f, 3.5f, 1.5f, -0.5f, -1f, 1f, 2.5f, 3f)),
    ROCK("Rock", floatArrayOf(4.5f, 3.5f, 2f, 0f, -1.5f, -1f, 1.5f, 3f, 4f, 4.5f)),
    HIP_HOP("Hip-Hop", floatArrayOf(5.5f, 4.5f, 2.5f, 0.5f, -1f, -1f, 1f, 2f, 3f, 3.5f)),
    ELECTRONIC("Electronic", floatArrayOf(5f, 4f, 2f, 0f, -1.5f, 1f, 0.5f, 2f, 4f, 4.5f)),
    JAZZ("Jazz", floatArrayOf(3f, 2f, 1f, 1.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3f)),
    CLASSICAL("Classical", floatArrayOf(3.5f, 2.5f, 1.5f, 0.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3.5f)),
    ACOUSTIC("Acoustic", floatArrayOf(3.5f, 3f, 1.5f, 0.5f, 1.5f, 1f, 2f, 2.5f, 2f, 1.5f)),
    LOUDNESS("Loudness", floatArrayOf(5.5f, 4f, 1f, 0f, -1f, -1f, 0f, 1f, 3.5f, 5f)),
    LATE_NIGHT("Late Night", floatArrayOf(3f, 2.5f, 1.5f, 0.5f, 1f, 1f, 0f, -1f, -2f, -3f)),
    DEEP_BASS("Deep Bass", floatArrayOf(8f, 6.5f, 3.5f, 0.5f, -0.5f, 0f, 0f, 0.5f, 1f, 1f)),
    PODCAST("Podcast", floatArrayOf(-5f, -4f, -2f, 1f, 3.5f, 4.5f, 3.5f, 2f, 0f, -2f)),
    CUSTOM("Custom", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
}

/**
 * Single second-order parametric equalizer filter specification.
 */
data class ParametricFilter(
    val freqHz: Float,
    val gainDb: Float,
    val q: Float,
    val type: Type,
) {
    enum class Type {
        PEAKING,
        LOW_SHELF,
        HIGH_SHELF,
    }
}

/**
 * Parsed AutoEQ / EqualizerAPO parametric equalizer profile.
 */
data class AutoEqProfile(
    val preampDb: Float,
    val filters: List<ParametricFilter>,
)

/**
 * Parser and 10-band projection helper for AutoEQ / EqualizerAPO ParametricEQ text files.
 */
object AutoEqParser {
    private const val EVAL_SAMPLE_RATE = 96_000.0
    private const val MIN_FILTER_FREQ_HZ = 10f
    private const val MAX_FILTER_FREQ_HZ = 24_000f
    private const val MIN_FILTER_GAIN_DB = -24f
    private const val MAX_FILTER_GAIN_DB = 24f
    private const val MIN_PREAMP_PARSE_DB = -24f
    private const val MAX_PREAMP_PARSE_DB = 12f
    private const val MIN_Q = 0.05f
    private const val MAX_Q = 40f
    private const val DEFAULT_SHELF_Q = 0.70710677f

    private val preampRegex = Regex(
        """^\s*Preamp\s*:\s*([+-]?\d+(?:\.\d+)?)\s*(?:dB)?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    private val filterRegex = Regex(
        """^\s*Filter(?:\s+\d+)?\s*:\s*(ON|OFF)\s+([A-Z]+)\s+Fc\s+([+-]?\d+(?:\.\d+)?)\s*(?:Hz)?\s+Gain\s+([+-]?\d+(?:\.\d+)?)\s*(?:dB)?(?:\s+Q\s+([+-]?\d+(?:\.\d+)?))?.*$""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Parses standard AutoEQ / EqualizerAPO ParametricEQ text.
     * Supports `PK`, `PEAKING`, `LSC`, `LS`, `LSQ`, `HSC`, `HS`, and `HSQ`.
     * Returns `null` if no valid enabled filters are found.
     */
    fun parse(text: String): AutoEqProfile? {
        if (text.isBlank()) return null

        var preampDb = 0f
        val filters = ArrayList<ParametricFilter>()

        for (rawLine in text.lineSequence()) {
            val line = rawLine.replace('\u2212', '-').trim()
            if (line.isEmpty() || line.startsWith('#') || line.startsWith(';')) continue

            val preampMatch = preampRegex.matchEntire(line)
            if (preampMatch != null) {
                val parsedPreamp = preampMatch.groupValues[1].toFloatOrNull()
                if (parsedPreamp != null && parsedPreamp.isFinite()) {
                    preampDb = parsedPreamp.coerceIn(MIN_PREAMP_PARSE_DB, MAX_PREAMP_PARSE_DB)
                }
                continue
            }

            val filterMatch = filterRegex.matchEntire(line) ?: continue
            val state = filterMatch.groupValues[1]
            if (!state.equals("ON", ignoreCase = true)) continue

            val type = parseFilterType(filterMatch.groupValues[2]) ?: continue
            val freq = filterMatch.groupValues[3].toFloatOrNull() ?: continue
            val gain = filterMatch.groupValues[4].toFloatOrNull() ?: continue
            if (!freq.isFinite() || freq !in MIN_FILTER_FREQ_HZ..MAX_FILTER_FREQ_HZ) continue
            if (!gain.isFinite()) continue

            val qText = filterMatch.groupValues[5]
            val q = if (qText.isNotEmpty()) {
                val parsedQ = qText.toFloatOrNull() ?: continue
                if (!parsedQ.isFinite() || parsedQ <= 0f) continue
                parsedQ.coerceIn(MIN_Q, MAX_Q)
            } else {
                when (type) {
                    ParametricFilter.Type.PEAKING -> EqLayout.DEFAULT_Q
                    ParametricFilter.Type.LOW_SHELF,
                    ParametricFilter.Type.HIGH_SHELF,
                    -> DEFAULT_SHELF_Q
                }
            }

            filters.add(
                ParametricFilter(
                    freqHz = freq,
                    gainDb = gain.coerceIn(MIN_FILTER_GAIN_DB, MAX_FILTER_GAIN_DB),
                    q = q,
                    type = type,
                ),
            )
        }

        if (filters.isEmpty()) return null
        return AutoEqProfile(preampDb = preampDb, filters = filters)
    }

    /**
     * Evaluates the combined biquad magnitude response (in dB) of [profile] at each
     * center frequency in [EqLayout.FREQUENCIES_HZ], clamping each band to
     * [EqLayout.MIN_DB]..[EqLayout.MAX_DB].
     */
    fun to10BandGains(profile: AutoEqProfile): FloatArray {
        val result = FloatArray(EqLayout.BAND_COUNT)
        if (profile.filters.isEmpty()) return result

        // Precompute normalized RBJ biquad coefficients at high reference sample rate
        // so high-frequency bands experience minimal bilinear cramping.
        val coeffs = ArrayList<BiquadCoeffs>(profile.filters.size)
        for (filter in profile.filters) {
            computeRbjCoeffs(filter, EVAL_SAMPLE_RATE)?.let(coeffs::add)
        }

        for (i in 0 until EqLayout.BAND_COUNT) {
            val evalFreq = EqLayout.FREQUENCIES_HZ[i].toDouble()
            val w = 2.0 * PI * evalFreq / EVAL_SAMPLE_RATE
            val c1 = cos(w)
            val s1 = sin(w)
            val c2 = cos(2.0 * w)
            val s2 = sin(2.0 * w)

            var totalDb = 0.0
            for (c in coeffs) {
                val numRe = c.b0 + c.b1 * c1 + c.b2 * c2
                val numIm = -(c.b1 * s1 + c.b2 * s2)
                val denRe = 1.0 + c.a1 * c1 + c.a2 * c2
                val denIm = -(c.a1 * s1 + c.a2 * s2)
                val denMagSq = max(denRe * denRe + denIm * denIm, 1e-24)
                val numMagSq = numRe * numRe + numIm * numIm
                val magSq = max(numMagSq / denMagSq, 1e-24)
                totalDb += 10.0 * log10(magSq)
            }

            result[i] = if (totalDb.isFinite()) {
                totalDb.toFloat().coerceIn(EqLayout.MIN_DB, EqLayout.MAX_DB)
            } else {
                0f
            }
        }
        return result
    }

    private fun parseFilterType(token: String): ParametricFilter.Type? =
        when (token.uppercase()) {
            "PK", "PEAKING" -> ParametricFilter.Type.PEAKING
            "LSC", "LS", "LSQ" -> ParametricFilter.Type.LOW_SHELF
            "HSC", "HS", "HSQ" -> ParametricFilter.Type.HIGH_SHELF
            else -> null
        }

    private data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double,
    )

    private fun computeRbjCoeffs(filter: ParametricFilter, sampleRate: Double): BiquadCoeffs? {
        if (!filter.freqHz.isFinite() || !filter.gainDb.isFinite() || !filter.q.isFinite()) {
            return null
        }
        if (kotlin.math.abs(filter.gainDb) < 1e-5f) return null

        val fc = filter.freqHz.toDouble().coerceIn(MIN_FILTER_FREQ_HZ.toDouble(), sampleRate * 0.48)
        val q = filter.q.toDouble().coerceIn(MIN_Q.toDouble(), MAX_Q.toDouble())
        val gainDb = filter.gainDb.toDouble().coerceIn(MIN_FILTER_GAIN_DB.toDouble(), MAX_FILTER_GAIN_DB.toDouble())

        val omega = 2.0 * PI * fc / sampleRate
        val cosW = cos(omega)
        val sinW = sin(omega)
        val amp = 10.0.pow(gainDb / 40.0)
        val alpha = sinW / (2.0 * q)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        when (filter.type) {
            ParametricFilter.Type.PEAKING -> {
                b0 = 1.0 + alpha * amp
                b1 = -2.0 * cosW
                b2 = 1.0 - alpha * amp
                a0 = 1.0 + alpha / amp
                a1 = -2.0 * cosW
                a2 = 1.0 - alpha / amp
            }

            ParametricFilter.Type.LOW_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(amp) * alpha
                val aPlus1 = amp + 1.0
                val aMinus1 = amp - 1.0
                b0 = amp * (aPlus1 - aMinus1 * cosW + twoSqrtAAlpha)
                b1 = 2.0 * amp * (aMinus1 - aPlus1 * cosW)
                b2 = amp * (aPlus1 - aMinus1 * cosW - twoSqrtAAlpha)
                a0 = aPlus1 + aMinus1 * cosW + twoSqrtAAlpha
                a1 = -2.0 * (aMinus1 + aPlus1 * cosW)
                a2 = aPlus1 + aMinus1 * cosW - twoSqrtAAlpha
            }

            ParametricFilter.Type.HIGH_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(amp) * alpha
                val aPlus1 = amp + 1.0
                val aMinus1 = amp - 1.0
                b0 = amp * (aPlus1 + aMinus1 * cosW + twoSqrtAAlpha)
                b1 = -2.0 * amp * (aMinus1 + aPlus1 * cosW)
                b2 = amp * (aPlus1 + aMinus1 * cosW - twoSqrtAAlpha)
                a0 = aPlus1 - aMinus1 * cosW + twoSqrtAAlpha
                a1 = 2.0 * (aMinus1 - aPlus1 * cosW)
                a2 = aPlus1 - aMinus1 * cosW - twoSqrtAAlpha
            }
        }

        if (kotlin.math.abs(a0) < 1e-18) return null
        val invA0 = 1.0 / a0
        return BiquadCoeffs(
            b0 = b0 * invA0,
            b1 = b1 * invA0,
            b2 = b2 * invA0,
            a1 = a1 * invA0,
            a2 = a2 * invA0,
        )
    }
}
