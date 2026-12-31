package iad1tya.echo.music.bestpart

import android.content.Context
import android.util.Log
import iad1tya.echo.music.lyrics.LyricsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Represents a line of lyrics with start/end positions.
 * Mirrors the structure used by [BestPartEngine.pick] but lives in the
 * bestpart module so we don't depend on the lyrics module's internal types.
 */
data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * Resolves and caches "Best part" start points for songs.
 *
 * Heuristic engine (v1 — lyrics-chorus fallback only):
 *   1) Find a notable chorus line from local lyrics DB via [LyricsUtils.parseLyrics],
 *      which returns [LyricsEntry] with [time] positions. We convert [time] to
 *      [startMs] for the engine.
 *   2) Deterministic fallback: middle of the song.
 *
 * All DB/lyrics access wrapped safely; never throws to UI.
 *
 * @see BestPartEngine for the pure algorithm (testable without Android).
 */
object BestParts {

    /** In-memory cache of resolved starts, keyed by videoId. */
    private val starts = mutableMapOf<String, BestPartStart>()

    /** Last-known resolved start for [videoId], or null if unknown/not resolved. */
    fun knownStart(videoId: String): BestPartStart? = starts[videoId]

    /**
     * Resolve the best-part start for a song.
     *
     * This is a suspend function because it may eventually fetch a heatmap
     * from YouTube. For v1 it uses the lyrics-chorus fallback only.
     *
     * @param context  used for lyrics DB lookup (can be applicationContext).
     * @param videoId  YouTube video id (11 chars). Non-YouTube ids return null.
     * @param durationMs song duration in ms (<=0 means unknown).
     * @param lyricsText optional already-loaded lyrics text to use instead of DB lookup.
     * @return a [BestPartStart] for HEATMAP/LYRICS, or null when only FALLBACK
     *         is possible / inputs are not usable. Never throws.
     */
    suspend fun startFor(
        context: Context,
        videoId: String,
        durationMs: Long,
        lyricsText: String? = null,
    ): BestPartStart? {
        return withContext(Dispatchers.IO) {
            var result: BestPartStart? = null

            try {
                starts[videoId]?.takeIf { it != null }?.let { result = it }

                if (videoId.length != 11 || !isYouTubeId(videoId)) {
                    result = null
                } else {
                    // Use lyrics chorus fallback (heatmap fetch deferred to later version)
                    val lyrics = lyricsText ?: ""
                    val entries = LyricsUtils.parseLyrics(lyrics)

                    // Convert LyricsEntry.time (ms positions) to LyricLine for the engine
                    val lyricLines = entries.map { LyricLine(
                        startMs = it.time,
                        endMs = it.time + 2000,
                        text = it.text,
                    ) }

                    // Pick via pure heuristic engine
                    result = BestPartEngine.pick(
                        heatmap = null,
                        lyricLines = lyricLines,
                        songDurationMs = durationMs,
                    )
                }
            } catch (e: Exception) {
                Log.w("EchoBestPart", "Failed to resolve best part for $videoId", e)
                result = null
            }

            result
        }
    }

    /** YouTube video ID regex (11 alphanumeric + dash/underscore chars). */
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")

    fun isYouTubeId(id: String): Boolean = YOUTUBE_ID.matches(id)
}