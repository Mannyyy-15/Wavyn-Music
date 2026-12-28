package iad1tya.echo.music.spotify

import android.util.Log
import com.echo.innertube.YouTube
import com.echo.innertube.models.SongItem
import iad1tya.echo.music.models.MediaMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

object SpotifyTrackResolver {
    private const val TAG = "SpotifyTrackResolver"
    private val cacheDb by lazy { SpotifyCacheDatabase.getInstance() }

    /**
     * Resolves a SpotifyTrack into a playable MediaMetadata object.
     * Uses local SQLite cache for instant lookup; falls back to InnerTube search if uncached.
     */
    suspend fun resolveTrack(track: SpotifyTrack): MediaMetadata? = withContext(Dispatchers.IO) {
        try {
            // 1. Check local cache
            val cachedVideoId = cacheDb.getMappedVideoId(track.id)
            if (!cachedVideoId.isNullOrBlank()) {
                return@withContext buildMediaMetadata(track, cachedVideoId)
            }

            // 2. Query InnerTube search (prefer official clean audio over movie/video uploads with dialogues)
            val targetDurationSeconds = track.durationSeconds
            val cleanTitle = cleanTrackTitle(track.title)
            val primaryArtist = track.artists.firstOrNull()?.trim().orEmpty()
            val query = "$cleanTitle ${track.artists.joinToString(" ")}".trim()
            val originalTitleLower = track.title.lowercase()

            val searchResult = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
            val songItems = (searchResult.getOrNull()?.items ?: emptyList())
                .filterIsInstance<SongItem>()

            val matchedSong = pickBestAudioCandidate(
                candidates = songItems,
                cleanTitle = cleanTitle,
                originalTitleLower = originalTitleLower,
                primaryArtist = primaryArtist,
                albumName = track.albumName,
                targetDurationSeconds = targetDurationSeconds,
            )

            // If top match duration is still far off (e.g. >15s, likely movie video with dialogues),
            // do one fast targeted official-audio query to find the clean studio track.
            val bestSong = if (
                targetDurationSeconds > 0 &&
                matchedSong?.duration != null &&
                abs(matchedSong.duration!! - targetDurationSeconds) > 15
            ) {
                val audioQuery = "$cleanTitle $primaryArtist official audio".trim()
                val audioItems = (YouTube.search(audioQuery, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()?.items ?: emptyList())
                    .filterIsInstance<SongItem>()
                val combined = (songItems + audioItems).distinctBy { it.id }
                pickBestAudioCandidate(
                    candidates = combined,
                    cleanTitle = cleanTitle,
                    originalTitleLower = originalTitleLower,
                    primaryArtist = primaryArtist,
                    albumName = track.albumName,
                    targetDurationSeconds = targetDurationSeconds,
                ) ?: matchedSong
            } else {
                matchedSong
            }

            val resolvedVideoId = bestSong?.id ?: run {
                // Fallback to video search only if no song result exists at all
                val genericResult = YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO)
                genericResult.getOrNull()?.items?.firstOrNull()?.id
            }

            if (!resolvedVideoId.isNullOrBlank()) {
                // Save in SQLite cache for 0ms future plays
                cacheDb.saveMapping(
                    spotifyId = track.id,
                    videoId = resolvedVideoId,
                    title = track.title,
                    artist = track.artistString,
                    duration = targetDurationSeconds
                )
                return@withContext buildMediaMetadata(track, resolvedVideoId)
            }

            Log.w(TAG, "No match found for Spotify track: ${track.title} - ${track.artistString}")
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error resolving Spotify track: ${e.message}", e)
            null
        }
    }

    /**
     * Resolves a batch of Spotify tracks into MediaMetadata.
     */
    suspend fun resolveTracks(tracks: List<SpotifyTrack>): List<MediaMetadata> = withContext(Dispatchers.IO) {
        tracks.mapNotNull { resolveTrack(it) }
    }

    /**
     * Prefetches upcoming tracks in background so skipping is instantaneous.
     * Intelligent Network Awareness:
     * - Wi-Fi / Ethernet: Prefetches up to 10 upcoming tracks
     * - Mobile Data: Prefetches up to 3 upcoming tracks to preserve bandwidth
     */
    fun prefetchUpcoming(
        scope: CoroutineScope,
        tracks: List<SpotifyTrack>,
        startIndex: Int,
        count: Int? = null
    ) {
        val targetCount = count ?: run {
            val isWifi = try {
                iad1tya.echo.music.utils.potoken.AppContextHolder.appContext.let { ctx ->
                    iad1tya.echo.music.utils.isWifiConnected(ctx)
                }
            } catch (_: Throwable) {
                false
            }
            if (isWifi) 10 else 3
        }

        scope.launch(Dispatchers.IO) {
            val slice = tracks.drop(startIndex).take(targetCount)
            slice.forEach { track ->
                if (cacheDb.getMappedVideoId(track.id) == null) {
                    resolveTrack(track)
                }
            }
        }
    }

    private fun pickBestAudioCandidate(
        candidates: List<SongItem>,
        cleanTitle: String,
        originalTitleLower: String,
        primaryArtist: String,
        albumName: String?,
        targetDurationSeconds: Int,
    ): SongItem? {
        if (candidates.isEmpty()) return null
        val cleanTitleLower = cleanTitle.lowercase()
        val artistLower = primaryArtist.lowercase()
        val albumLower = albumName?.lowercase().orEmpty()

        val videoPenaltyWords = listOf(
            "official video", "full video", "music video", "video song",
            "dialogue", "scene", "movie clip", "lyrical", "slowed",
            "reverb", "8d audio", "mashup", "jukebox", "whatsapp status",
            "live", "cover", "karaoke", "instrumental",
        )

        return candidates.maxByOrNull { item ->
            var score = 0
            val titleLower = item.title.lowercase()
            val artistsLower = item.artists.joinToString(" ") { it.name }.lowercase()
            val itemAlbumLower = item.album?.name?.lowercase().orEmpty()

            // Title similarity
            if (titleLower == cleanTitleLower) score += 40
            else if (titleLower.contains(cleanTitleLower)) score += 25

            // Artist match
            if (artistLower.isNotBlank() && artistsLower.contains(artistLower)) score += 25

            // Album match strongly favors clean studio audio over video uploads
            if (albumLower.isNotBlank() && itemAlbumLower.contains(albumLower)) score += 20

            // Official audio bonus
            if (titleLower.contains("official audio") || titleLower.contains("(audio)")) score += 15

            // Duration closeness (huge signal to avoid movie videos with dialogues)
            val dur = item.duration
            if (targetDurationSeconds > 0 && dur != null) {
                val diff = abs(dur - targetDurationSeconds)
                score += when {
                    diff <= 2 -> 60
                    diff <= 5 -> 45
                    diff <= 10 -> 25
                    diff <= 15 -> 0
                    diff <= 30 -> -30
                    else -> -60
                }
            }

            // Penalize video/dialogue/remix tags unless the Spotify track itself has them
            for (word in videoPenaltyWords) {
                if (titleLower.contains(word) && !originalTitleLower.contains(word)) {
                    score -= 35
                }
            }

            score
        }
    }

    private fun cleanTrackTitle(title: String): String {
        // Strip out remaster tags, feat tags in parens, etc. for cleaner query matching
        return title
            .replace(Regex("(?i)-\\s*remaster(ed)?.*"), "")
            .replace(Regex("(?i)\\(\\s*remaster(ed)?.*\\)"), "")
            .replace(Regex("(?i)\\(\\s*feat\\..*?\\)"), "")
            .replace(Regex("(?i)\\[.*?edition\\]"), "")
            .trim()
    }

    private fun buildMediaMetadata(track: SpotifyTrack, videoId: String): MediaMetadata {
        return MediaMetadata(
            id = videoId,
            title = track.title,
            artists = track.artists.map { MediaMetadata.Artist(id = null, name = it) },
            duration = track.durationSeconds,
            thumbnailUrl = track.albumArtUrl,
            album = track.albumName?.let { MediaMetadata.Album(id = "", title = it) },
        )
    }
}
