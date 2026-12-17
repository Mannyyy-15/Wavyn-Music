package iad1tya.echo.music.playback.queues

import androidx.media3.common.MediaItem
import com.echo.innertube.YouTube
import com.echo.innertube.models.WatchEndpoint
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

class YouTubeQueue(
    private var endpoint: WatchEndpoint,
    override val preloadItem: MediaMetadata? = null,
) : Queue {
    private var continuation: String? = null

    override suspend fun getInitialStatus(): Queue.Status {
        val nextResult =
            withContext(IO) {
                YouTube.next(endpoint, continuation).getOrThrow()
            }
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        val items = nextResult.items.map { it.toMediaItem() }
        // Align the start index with the preloaded song when YouTube does not mark a selected item.
        val matchedIndex = preloadItem
            ?.let { preload -> items.indexOfFirst { it.mediaId == preload.id } }
            ?.takeIf { it >= 0 }
        return Queue.Status(
            title = nextResult.title,
            items = items,
            mediaItemIndex = matchedIndex ?: nextResult.currentIndex ?: 0,
        )
    }

    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> {
        val nextResult =
            withContext(IO) {
                YouTube.next(endpoint, continuation).getOrThrow()
            }
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        return nextResult.items.map { it.toMediaItem() }
    }

    companion object {
        fun radio(song: MediaMetadata) = YouTubeQueue(WatchEndpoint(song.id), song)
    }
}
