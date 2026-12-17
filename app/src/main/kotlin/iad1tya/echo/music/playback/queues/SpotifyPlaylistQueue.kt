package iad1tya.echo.music.playback.queues

import androidx.media3.common.MediaItem
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.spotify.SpotifyTrack
import iad1tya.echo.music.spotify.SpotifyTrackResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queue for Spotify playlists (Play All / Shuffle).
 *
 * Tracks are matched to YouTube Music on demand in small batches. The first
 * track resolves immediately so playback starts fast, and MusicService loads
 * the next batch while the current songs play. This keeps the whole playlist
 * playing in order instead of playing only one song and then unrelated radio.
 */
class SpotifyPlaylistQueue(
    private val tracks: List<SpotifyTrack>,
    private val startIndex: Int = 0,
    private val title: String? = null,
    private val pageSize: Int = 10,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    private var nextTrackIndex: Int = startIndex.coerceIn(0, tracks.size)

    override suspend fun getInitialStatus(): Queue.Status {
        val firstTrack = tracks.getOrNull(nextTrackIndex)
            ?: return Queue.Status(title = title, items = emptyList(), mediaItemIndex = 0)
        val first = SpotifyTrackResolver.resolveTrack(firstTrack)
        nextTrackIndex++

        val items = mutableListOf<MediaItem>()
        if (first != null) {
            items.add(first.toMediaItem())
        }
        items.addAll(resolveNextTracks((pageSize - items.size).coerceAtLeast(1)))

        return Queue.Status(
            title = title,
            items = items,
            mediaItemIndex = 0,
        )
    }

    override fun hasNextPage(): Boolean = nextTrackIndex < tracks.size

    override suspend fun nextPage(): List<MediaItem> {
        if (!hasNextPage()) return emptyList()
        return resolveNextTracks(pageSize)
    }

    private suspend fun resolveNextTracks(count: Int): List<MediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<MediaItem>()
        var attempts = 0
        val maxAttempts = count * 2
        while (result.size < count && nextTrackIndex < tracks.size && attempts < maxAttempts) {
            val track = tracks[nextTrackIndex]
            nextTrackIndex++
            attempts++
            val resolved = SpotifyTrackResolver.resolveTrack(track) ?: continue
            result.add(resolved.toMediaItem())
        }
        result
    }
}
