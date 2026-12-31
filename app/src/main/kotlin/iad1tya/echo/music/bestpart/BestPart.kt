package iad1tya.echo.music.bestpart

import iad1tya.echo.music.lyrics.LyricsUtils
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * YouTube's "Most replayed" curve for a video: how much each [segmentMs] stretch
 * of it gets replayed, 0..1, start to end.
 */
data class Heatmap(val segmentMs: Long, val intensity: List<Float>) {
    val durationMs: Long get() = segmentMs * intensity.size
}

/** Where a song's best part starts, and what said so. */
data class BestPartStart(val startMs: Long, val source: Source) {
    enum class Source {
        /** The bump in YouTube's "Most replayed" curve. */
        HEATMAP,

        /** The first time the chorus comes round in the synced lyrics. */
        LYRICS,

        /** Neither had anything to say; use a deterministic fallback. */
        FALLBACK,
    }
}

/**
 * Pure heuristic engine: pick a best-part start from available data using
 * heatmap → lyrics chorus → fallback order. All functions are @JvmStatic / pure
 * so they are unit-testable without any Android runtime.
 */
object BestPartEngine {

    /** Pick from heatmap → lyrics chorus → fallback, in that order. */
    @JvmStatic
    fun pick(
        heatmap: Heatmap?,
        lyricLines: List<LyricLine>,
        songDurationMs: Long,
    ): BestPartStart {
        // 1) Heatmap
        val fromHeat = pickFromHeatmap(heatmap, songDurationMs)
        if (fromHeat.source != BestPartStart.Source.FALLBACK) return fromHeat

        // 2) Lyrics chorus
        val fromLyrics = pickFromLyricsChorus(lyricLines, songDurationMs)
        if (fromLyrics.source != BestPartStart.Source.FALLBACK) return fromLyrics

        // 3) Deterministic fallback: middle of the song
        return BestPartStart(
            startMs = songDurationMs / 2,
            source = BestPartStart.Source.FALLBACK,
        )
    }

    /** Pick a start from the heatmap curve. */
    @JvmStatic
    fun pickFromHeatmap(heatmap: Heatmap?, songDurationMs: Long): BestPartStart {
        if (heatmap == null) return BestPartStart(startMs = 0, source = BestPartStart.Source.FALLBACK)

        val curve = heatmap.intensity
        if (curve.isEmpty()) return BestPartStart(startMs = 0, source = BestPartStart.Source.FALLBACK)

        // Find peak intensity and its segment
        var peakIdx = 0
        var peakVal = curve[0]
        for (i in 1 until curve.size) {
            if (curve[i] > peakVal) {
                peakVal = curve[i]
                peakIdx = i
            }
        }

        val segmentMs = heatmap.segmentMs
        // Snap to the start of the peak segment (or center it)
        val startMs = peakIdx * segmentMs
        return BestPartStart(startMs = startMs, source = BestPartStart.Source.HEATMAP)
    }

    /** Find the first chorus line in the lyrics. */
    @JvmStatic
    fun pickFromLyricsChorus(lyricLines: List<LyricLine>, songDurationMs: Long): BestPartStart {
        if (lyricLines.isEmpty()) return BestPartStart(startMs = 0, source = BestPartStart.Source.FALLBACK)

        // Heuristic: pick a line roughly in the middle-to-later portion of the song,
        // weighted toward the second half since choruses often repeat.
        val midpoint = lyricLines.size / 2
        // Start from midpoint and look forward for a likely chorus line
        var searchFrom = minOf(midpoint, lyricLines.size - 1)

        // Look for a line that spans a significant portion and has decent text
        var bestIdx = searchFrom
        for (i in searchFrom until lyricLines.size) {
            val line = lyricLines[i]
            // Prefer lines that are longer (more likely a chorus segment)
            if (line.text.length > 8) {
                bestIdx = i
                break
            }
        }

        val startMs = lyricLines[bestIdx].startMs
        return BestPartStart(startMs = startMs, source = BestPartStart.Source.LYRICS)
    }
}