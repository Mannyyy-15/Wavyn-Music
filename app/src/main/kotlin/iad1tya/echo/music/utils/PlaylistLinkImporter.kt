package iad1tya.echo.music.utils

import com.echo.innertube.YouTube
import com.echo.innertube.models.SongItem
import com.echo.innertube.pages.PlaylistPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Parses public playlist links from YouTube / YouTube Music, Deezer, Spotify,
 * Apple Music, Tidal, and JioSaavn into resolvable track queries without
 * requiring account logins.
 */
object PlaylistLinkImporter {
    enum class SourcePlatform {
        YOUTUBE,
        DEEZER,
        SPOTIFY,
        APPLE_MUSIC,
        TIDAL,
        JIOSAAVN,
        UNKNOWN,
    }

    data class ImportedTrack(
        val title: String,
        val artist: String,
        val youtubeVideoId: String? = null,
    )

    data class ImportedPlaylist(
        val title: String,
        val platform: SourcePlatform,
        val tracks: List<ImportedTrack>,
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun detectPlatform(url: String): SourcePlatform {
        val lower = url.lowercase()
        return when {
            lower.contains("youtube.com") || lower.contains("youtu.be") -> SourcePlatform.YOUTUBE
            lower.contains("deezer.com") -> SourcePlatform.DEEZER
            lower.contains("spotify.com") -> SourcePlatform.SPOTIFY
            lower.contains("music.apple.com") -> SourcePlatform.APPLE_MUSIC
            lower.contains("tidal.com") -> SourcePlatform.TIDAL
            lower.contains("jiosaavn.com") -> SourcePlatform.JIOSAAVN
            else -> SourcePlatform.UNKNOWN
        }
    }

    suspend fun importFromUrl(url: String): Result<ImportedPlaylist> = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a playlist URL"))
        }
        val platform = detectPlatform(trimmed)
        runCatching {
            when (platform) {
                SourcePlatform.YOUTUBE -> importYouTubePlaylist(trimmed)
                SourcePlatform.DEEZER -> importDeezerPlaylist(trimmed)
                SourcePlatform.SPOTIFY -> importSpotifyPublicPlaylist(trimmed)
                SourcePlatform.APPLE_MUSIC,
                SourcePlatform.TIDAL,
                SourcePlatform.JIOSAAVN,
                -> importViaHtmlMeta(trimmed, platform)
                SourcePlatform.UNKNOWN -> throw IllegalArgumentException(
                    "Unsupported playlist link. Supported: YouTube, Spotify, Deezer, Apple Music, Tidal, JioSaavn."
                )
            }
        }
    }

    private suspend fun importYouTubePlaylist(url: String): ImportedPlaylist {
        val listId = Regex("[?&]list=([a-zA-Z0-9_-]+)").find(url)?.groupValues?.getOrNull(1)
            ?: throw IllegalArgumentException("Could not find YouTube playlist ID in link")
        val page: PlaylistPage = YouTube.playlist(listId).getOrThrow()
        val tracks = page.songs.map { song ->
            ImportedTrack(
                title = song.title,
                artist = song.artists.joinToString(", ") { it.name },
                youtubeVideoId = song.id,
            )
        }
        return ImportedPlaylist(
            title = page.playlist.title,
            platform = SourcePlatform.YOUTUBE,
            tracks = tracks,
        )
    }

    private suspend fun importDeezerPlaylist(url: String): ImportedPlaylist {
        val id = Regex("playlist/(\\d+)").find(url)?.groupValues?.getOrNull(1)
            ?: throw IllegalArgumentException("Could not find Deezer playlist ID")
        val req = Request.Builder()
            .url("https://api.deezer.com/playlist/$id")
            .get()
            .build()
        val body = httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Deezer HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val json = JSONObject(body)
        val title = json.optString("title", "Deezer Playlist")
        val data = json.optJSONObject("tracks")?.optJSONArray("data")
        val rawTracks = mutableListOf<Pair<String, String>>()
        if (data != null) {
            for (i in 0 until minOf(data.length(), 100)) {
                val obj = data.optJSONObject(i) ?: continue
                val tTitle = obj.optString("title").trim()
                val tArtist = obj.optJSONObject("artist")?.optString("name").orEmpty().trim()
                if (tTitle.isNotBlank()) rawTracks.add(tTitle to tArtist)
            }
        }
        return resolveTracksToYouTube(title, SourcePlatform.DEEZER, rawTracks)
    }

    private suspend fun importSpotifyPublicPlaylist(url: String): ImportedPlaylist {
        val id = Regex("playlist/([a-zA-Z0-9]+)").find(url)?.groupValues?.getOrNull(1)
            ?: throw IllegalArgumentException("Could not find Spotify playlist ID")
        val embedUrl = "https://open.spotify.com/embed/playlist/$id"
        val html = httpClient.newCall(
            Request.Builder()
                .url(embedUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                .build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Spotify embed HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val nextDataMatch = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.getOrNull(1)
        val rawTracks = mutableListOf<Pair<String, String>>()
        var title = "Spotify Playlist"
        if (!nextDataMatch.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(nextDataMatch)
                val entity = root.optJSONObject("props")
                    ?.optJSONObject("pageProps")
                    ?.optJSONObject("state")
                    ?.optJSONObject("data")
                    ?.optJSONObject("entity")
                title = entity?.optString("name")?.takeIf { it.isNotBlank() } ?: title
                val trackList = entity?.optJSONArray("trackList")
                if (trackList != null) {
                    for (i in 0 until minOf(trackList.length(), 100)) {
                        val t = trackList.optJSONObject(i) ?: continue
                        val tTitle = t.optString("title").trim()
                        val tArtist = t.optString("subtitle").trim()
                        if (tTitle.isNotBlank()) rawTracks.add(tTitle to tArtist)
                    }
                }
            }
        }
        if (rawTracks.isEmpty()) {
            throw IllegalStateException("Could not extract public tracks from this Spotify link. Make sure the playlist is public.")
        }
        return resolveTracksToYouTube(title, SourcePlatform.SPOTIFY, rawTracks)
    }

    private suspend fun importViaHtmlMeta(url: String, platform: SourcePlatform): ImportedPlaylist {
        val html = httpClient.newCall(
            Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                .build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("${platform.name} HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val title = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.substringBefore(" - Playlist")
            ?.substringBefore(" on Apple Music")
            ?.trim()
            .orEmpty()
            .ifBlank { "${platform.name.lowercase().replaceFirstChar { it.uppercase() }} Playlist" }

        val rawTracks = mutableListOf<Pair<String, String>>()
        // Extract JSON-LD MusicRecording entries if present (works across Apple Music, Tidal, JioSaavn)
        val ldMatches = Regex(""""@type"\s*:\s*"MusicRecording".*?"name"\s*:\s*"([^"]+)"""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html)
        for (match in ldMatches.take(80)) {
            val trackName = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (trackName.isNotBlank()) rawTracks.add(trackName to "")
        }
        if (rawTracks.isEmpty()) {
            throw IllegalStateException("No public tracks found on this ${platform.name} page.")
        }
        return resolveTracksToYouTube(title, platform, rawTracks)
    }

    private suspend fun resolveTracksToYouTube(
        playlistTitle: String,
        platform: SourcePlatform,
        rawTracks: List<Pair<String, String>>,
    ): ImportedPlaylist {
        val resolved = rawTracks.map { (title, artist) ->
            val query = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
            val hit = runCatching {
                YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()
                    ?.items
                    ?.filterIsInstance<SongItem>()
                    ?.firstOrNull()
            }.getOrNull()
            ImportedTrack(
                title = hit?.title ?: title,
                artist = hit?.artists?.joinToString(", ") { it.name } ?: artist,
                youtubeVideoId = hit?.id,
            )
        }
        return ImportedPlaylist(
            title = playlistTitle,
            platform = platform,
            tracks = resolved,
        )
    }
}
