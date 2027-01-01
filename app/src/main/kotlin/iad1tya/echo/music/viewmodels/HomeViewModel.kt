package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.echo.innertube.YouTube
import com.echo.innertube.models.PlaylistItem
import com.echo.innertube.models.SongItem
import com.echo.innertube.models.WatchEndpoint
import com.echo.innertube.models.YTItem
import com.echo.innertube.models.filterExplicit
import com.echo.innertube.models.filterVideoSongs
import com.echo.innertube.models.filterYoutubeShorts
import com.echo.innertube.pages.ExplorePage
import com.echo.innertube.pages.HomePage
import com.echo.innertube.utils.completed
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.HideYoutubeShortsKey
import iad1tya.echo.music.constants.InnerTubeCookieKey
import iad1tya.echo.music.constants.PreferredArtistIdsKey
import iad1tya.echo.music.constants.PreferredArtistNamesKey
import iad1tya.echo.music.constants.PreferredGenresKey
import iad1tya.echo.music.constants.PreferredLanguagesKey
import iad1tya.echo.music.constants.QuickPicks
import iad1tya.echo.music.constants.QuickPicksKey
import iad1tya.echo.music.constants.YtmSyncKey
import iad1tya.echo.music.constants.YtmSyncLibraryContentKey
import iad1tya.echo.music.constants.YtmSyncPlaylistsKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.Album
import iad1tya.echo.music.db.entities.Artist
import iad1tya.echo.music.db.entities.ArtistEntity
import iad1tya.echo.music.db.entities.LocalItem
import iad1tya.echo.music.db.entities.Playlist
import iad1tya.echo.music.db.entities.PlaylistEntity
import iad1tya.echo.music.db.entities.RelatedSongMap
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.extensions.toEnum
import iad1tya.echo.music.models.SimilarRecommendation
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.reportException
import iad1tya.echo.music.utils.SyncUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.random.Random

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val syncUtils: SyncUtils,
) : ViewModel() {
    val isRefreshing = MutableStateFlow(false)
    val isLoading = MutableStateFlow(false)

    private val quickPicksEnum = context.dataStore.data.map {
        it[QuickPicksKey].toEnum(QuickPicks.QUICK_PICKS)
    }.distinctUntilChanged()

    val quickPicks = MutableStateFlow<List<Song>?>(null)
    val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
    val keepListening = MutableStateFlow<List<LocalItem>?>(null)
    val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
    val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
    val homePage = MutableStateFlow<HomePage?>(null)
    val explorePage = MutableStateFlow<ExplorePage?>(null)
    val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
    private val previousHomePage = MutableStateFlow<HomePage?>(null)

    val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
    val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

    val accountName = MutableStateFlow("Guest")
    val accountImageUrl = MutableStateFlow<String?>(null)

    // Track last processed cookie to avoid unnecessary updates
    private var lastProcessedCookie: String? = null
    // Track if we're currently processing account data
    private var isProcessingAccountData = false
    // Incremented on pull-to-refresh so Home rotates fresh variety without flickering on tab switches
    private var refreshNonce = 0L

    private fun dailySeed(): Long = LocalDate.now().toEpochDay()
    private fun contentSeed(): Long = dailySeed() + refreshNonce

    private fun parsePreferenceList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val delimiter = if (raw.contains('|')) '|' else ','
        return raw.split(delimiter)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun filterRecommendationItems(
        items: List<YTItem>,
        hideExplicit: Boolean,
        hideVideoSongs: Boolean,
        hideYoutubeShorts: Boolean,
        seed: Long,
    ): List<YTItem> {
        val filtered = items
            .filterExplicit(hideExplicit)
            .filterVideoSongs(hideVideoSongs)
            .filterYoutubeShorts(hideYoutubeShorts)
            .distinctBy { it.id }
        val withThumbnails = filtered.filter { !it.thumbnail.isNullOrBlank() }
        return (if (withThumbnails.isNotEmpty()) withThumbnails else filtered)
            .shuffled(Random(seed))
    }

    private suspend fun buildOnboardingRecommendations(
        existingArtistIds: Set<String>,
        neededCount: Int,
        hideExplicit: Boolean,
        hideVideoSongs: Boolean,
        hideYoutubeShorts: Boolean,
        seed: Long,
    ): List<SimilarRecommendation> {
        if (neededCount <= 0) return emptyList()

        val preferredArtistIds = parsePreferenceList(context.dataStore.get(PreferredArtistIdsKey, ""))
        val preferredArtistNames = parsePreferenceList(context.dataStore.get(PreferredArtistNamesKey, ""))
        val preferredGenres = parsePreferenceList(context.dataStore.get(PreferredGenresKey, ""))
        val preferredLanguages = parsePreferenceList(context.dataStore.get(PreferredLanguagesKey, ""))

        val results = mutableListOf<SimilarRecommendation>()
        val seenTitleIds = existingArtistIds.toMutableSet()

        val candidateCount = maxOf(preferredArtistIds.size, preferredArtistNames.size)
        for (idx in 0 until candidateCount) {
            if (results.size >= neededCount) break
            val artistId = preferredArtistIds.getOrNull(idx).orEmpty()
            val artistName = preferredArtistNames.getOrNull(idx).orEmpty()
            if (artistId.isNotEmpty() && artistId in seenTitleIds) continue

            // Try fetching the chosen artist page first when we have a YouTube artist ID.
            if (artistId.isNotEmpty()) {
                val page = YouTube.artist(artistId).getOrNull()
                if (page != null) {
                    val tailItems = page.sections.getOrNull(page.sections.size - 2)?.items.orEmpty() +
                        page.sections.lastOrNull()?.items.orEmpty()
                    val rawItems = if (tailItems.isNotEmpty()) {
                        tailItems
                    } else {
                        page.sections.flatMap { it.items }
                    }
                    val chosen = filterRecommendationItems(
                        items = rawItems,
                        hideExplicit = hideExplicit,
                        hideVideoSongs = hideVideoSongs,
                        hideYoutubeShorts = hideYoutubeShorts,
                        seed = seed + 40 + idx,
                    )
                    if (chosen.isNotEmpty()) {
                        seenTitleIds += page.artist.id
                        results += SimilarRecommendation(
                            title = Artist(
                                artist = ArtistEntity(
                                    id = page.artist.id,
                                    name = page.artist.title.ifBlank { artistName },
                                    thumbnailUrl = page.artist.thumbnail,
                                ),
                                songCount = 0,
                            ),
                            items = chosen,
                        )
                        continue
                    }
                }
            }

            // Fall back to searching songs by artist name.
            if (artistName.isNotEmpty()) {
                val searchItems = YouTube.search(artistName, YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()?.items.orEmpty()
                val chosen = filterRecommendationItems(
                    items = searchItems,
                    hideExplicit = hideExplicit,
                    hideVideoSongs = hideVideoSongs,
                    hideYoutubeShorts = hideYoutubeShorts,
                    seed = seed + 50 + idx,
                )
                if (chosen.isNotEmpty()) {
                    val titleItem: LocalItem = if (artistId.isNotEmpty()) {
                        seenTitleIds += artistId
                        Artist(
                            artist = ArtistEntity(
                                id = artistId,
                                name = artistName,
                                thumbnailUrl = chosen.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                            ),
                            songCount = 0,
                        )
                    } else {
                        val syntheticId = "onboarding_artist_${idx}_${artistName.lowercase().replace(' ', '_')}"
                        seenTitleIds += syntheticId
                        Playlist(
                            playlist = PlaylistEntity(
                                id = syntheticId,
                                name = artistName,
                                thumbnailUrl = chosen.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                            ),
                            songCount = 0,
                            songThumbnails = emptyList(),
                        )
                    }
                    results += SimilarRecommendation(
                        title = titleItem,
                        items = chosen,
                    )
                }
            }
        }

        // If still under neededCount, fall back to genre + language playlist search.
        if (results.size < neededCount && (preferredGenres.isNotEmpty() || preferredLanguages.isNotEmpty())) {
            val queries = mutableListOf<Pair<String, String>>()
            val primaryGenre = preferredGenres.firstOrNull()
            val primaryLanguage = preferredLanguages.firstOrNull()
            if (primaryGenre != null || primaryLanguage != null) {
                val label = listOfNotNull(primaryLanguage, primaryGenre).joinToString(" ").trim()
                queries += "$label music" to label
            }
            val secondGenre = preferredGenres.getOrNull(1)
            val secondLanguage = preferredLanguages.getOrNull(1) ?: primaryLanguage
            if (secondGenre != null) {
                val label = listOfNotNull(secondLanguage, secondGenre).joinToString(" ").trim()
                queries += "$label music" to label
            }

            for ((idx, pair) in queries.withIndex()) {
                if (results.size >= neededCount) break
                val (query, displayLabel) = pair
                val playlistItems = YouTube.search(query, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
                    .getOrNull()?.items.orEmpty()
                    .ifEmpty {
                        YouTube.search(query, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST)
                            .getOrNull()?.items.orEmpty()
                    }
                    .ifEmpty {
                        YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
                            .getOrNull()?.items.orEmpty()
                    }
                val chosen = filterRecommendationItems(
                    items = playlistItems,
                    hideExplicit = hideExplicit,
                    hideVideoSongs = hideVideoSongs,
                    hideYoutubeShorts = hideYoutubeShorts,
                    seed = seed + 60 + idx,
                )
                if (chosen.isNotEmpty()) {
                    val syntheticId = "onboarding_taste_$idx"
                    if (seenTitleIds.add(syntheticId)) {
                        results += SimilarRecommendation(
                            title = Playlist(
                                playlist = PlaylistEntity(
                                    id = syntheticId,
                                    name = "$displayLabel Mix",
                                    thumbnailUrl = chosen.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                                ),
                                songCount = 0,
                                songThumbnails = emptyList(),
                            ),
                            items = chosen,
                        )
                    }
                }
            }
        }

        return results
    }

    /**
     * Fetches related songs for one rotating seed when they are not stored yet.
     * Prefers recently played songs so the recommendation pool widens around
     * what the user is actively listening to.
     */
    private suspend fun ensureRelatedSongsForToday(recentSongIds: List<String> = emptyList()) {
        runCatching {
            val allSeeds = (recentSongIds + database.events().first().map { it.song.id })
                .distinct()
            if (allSeeds.isEmpty()) return@runCatching
            val seed = contentSeed()
            val seedId = allSeeds[((seed % allSeeds.size + allSeeds.size) % allSeeds.size).toInt()]
            if (database.hasRelatedSongs(seedId)) return@runCatching
            val relatedEndpoint = YouTube.next(WatchEndpoint(videoId = seedId))
                .getOrNull()?.relatedEndpoint ?: return@runCatching
            val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return@runCatching
            database.query {
                relatedPage.songs
                    .map(SongItem::toMediaMetadata)
                    .distinctBy { it.id }
                    .onEach(::insert)
                    .forEach { song ->
                        insert(RelatedSongMap(songId = seedId, relatedSongId = song.id))
                    }
            }
        }
    }

    private suspend fun getQuickPicks(isRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        val seed = contentSeed()
        // Avoid showing songs that were played in the last 12 hours (unless the pool is too small).
        val recentIds = database.recentlyPlayedIds(now - 12 * 60 * 60 * 1000L).first().toSet()
        when (quickPicksEnum.first()) {
            QuickPicks.QUICK_PICKS -> {
                val candidates = database.quickPicks().first().distinctBy { it.id }
                val fresh = candidates.filter { it.id !in recentIds }
                val pool = if (fresh.size >= 20) fresh else fresh + candidates.filter { it.id in recentIds }
                val next = pool.shuffled(Random(seed)).take(20)
                if (next.isNotEmpty() || !isRefresh) {
                    quickPicks.value = next
                }
            }
            QuickPicks.LAST_LISTEN -> {
                val song = database.recentEvents(1).first().firstOrNull()?.song
                if (song != null && database.hasRelatedSongs(song.id)) {
                    val related = database.getRelatedSongs(song.id).first().distinctBy { it.id }
                    val fresh = related.filter { it.id !in recentIds }
                    val pool = if (fresh.size >= 10) fresh else fresh + related.filter { it.id in recentIds }
                    val next = pool.shuffled(Random(seed + 1)).take(20)
                    if (next.isNotEmpty() || !isRefresh) {
                        quickPicks.value = next
                    }
                } else if (!isRefresh) {
                    quickPicks.value = null
                }
            }
        }
    }

    private suspend fun load() {
        val isRefresh = isRefreshing.value
        if (!isRefresh) {
            isLoading.value = true
        }
        try {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

            val seed = contentSeed()
            val recentCutoff = LocalDateTime.now().minusHours(48)
            val recentSongs = database.recentEvents(20).first()
                .filter { it.event.timestamp.isAfter(recentCutoff) }
                .map { it.song }
                .distinctBy { it.id }

            ensureRelatedSongsForToday(recentSongs.map { it.id })
            getQuickPicks(isRefresh = isRefresh)

            val nextForgotten = database.forgottenFavorites().first()
                .distinctBy { it.id }
                .shuffled(Random(seed + 7))
                .take(20)
            if (nextForgotten.isNotEmpty() || forgottenFavorites.value == null) {
                forgottenFavorites.value = nextForgotten
            }

            val fromTimeStamp = System.currentTimeMillis() - 86400000 * 7 * 4
            val recentKeepSongs = recentSongs
                .filter { !it.thumbnailUrl.isNullOrBlank() }
                .shuffled(Random(seed))
                .take(4)
            val recentKeepSongIds = recentKeepSongs.map { it.id }.toSet()
            val topKeepSongs = database.mostPlayedSongs(fromTimeStamp, limit = 40, offset = 0).first()
                .filter { it.id !in recentKeepSongIds }
                .distinctBy { it.id }
                .shuffled(Random(seed + 1))
                .take((10 - recentKeepSongs.size).coerceAtLeast(0))
            val keepListeningSongs = (recentKeepSongs + topKeepSongs).distinctBy { it.id }

            val keepListeningAlbums = database.mostPlayedAlbums(fromTimeStamp, limit = 12, offset = 0).first()
                .filter { !it.album.thumbnailUrl.isNullOrBlank() }
                .distinctBy { it.id }
                .shuffled(Random(seed + 2))
                .take(5)

            val recentYouTubeArtists = recentSongs
                .flatMap { it.artists }
                .distinctBy { it.id }
                .mapNotNull { artistEntity ->
                    database.artist(artistEntity.id).first()?.takeIf { it.artist.isYouTubeArtist }
                }
            val topYouTubeArtists = database.mostPlayedArtists(fromTimeStamp, limit = 20).first()
                .filter { it.artist.isYouTubeArtist }

            val keepRecentArtists = recentYouTubeArtists
                .filter { !it.artist.thumbnailUrl.isNullOrBlank() }
                .shuffled(Random(seed + 3))
                .take(2)
            val keepRecentArtistIds = keepRecentArtists.map { it.id }.toSet()
            val keepTopArtists = topYouTubeArtists
                .filter { !it.artist.thumbnailUrl.isNullOrBlank() && it.id !in keepRecentArtistIds }
                .shuffled(Random(seed + 4))
                .take((5 - keepRecentArtists.size).coerceAtLeast(0))
            val keepListeningArtists = (keepRecentArtists + keepTopArtists).distinctBy { it.id }

            val nextKeepListening = (keepListeningSongs + keepListeningAlbums + keepListeningArtists)
                .shuffled(Random(seed + 5))
            if (nextKeepListening.isNotEmpty() || keepListening.value == null) {
                keepListening.value = nextKeepListening
            }

            // Emit local items immediately before any network round-trip starts.
            allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
                .filter { it is Song || it is Album }

            // Fan out all independent YouTube network calls in parallel so playlists
            // and Home sections render immediately instead of waiting on ~15 sequential calls.
            coroutineScope {
                val playlistsJob = launch(Dispatchers.IO) {
                    if (YouTube.cookie != null) {
                        YouTube.library("FEmusic_liked_playlists").completed().onSuccess {
                            accountPlaylists.value = it.items.filterIsInstance<PlaylistItem>().filterNot { it.id == "SE" }
                        }.onFailure {
                            reportException(it)
                        }
                    }
                }

                val homeJob = launch(Dispatchers.IO) {
                    YouTube.home().onSuccess { page ->
                        homePage.value = page.copy(
                            chips = page.chips?.sortedWith(compareBy { chip ->
                                when {
                                    chip.title.contains("Podcast", ignoreCase = true) -> 0
                                    else -> 1
                                }
                            }),
                            sections = page.sections.map { section ->
                                section.copy(
                                    items = section.items
                                        .filterExplicit(hideExplicit)
                                        .filterVideoSongs(hideVideoSongs)
                                        .filterYoutubeShorts(hideYoutubeShorts)
                                )
                            }
                        )
                    }.onFailure {
                        reportException(it)
                    }
                }

                val exploreJob = launch(Dispatchers.IO) {
                    YouTube.explore().onSuccess { page ->
                        explorePage.value = page.copy(
                            newReleaseAlbums = page.newReleaseAlbums.filterExplicit(hideExplicit)
                        )
                    }.onFailure {
                        reportException(it)
                    }
                }

                val similarJob = launch(Dispatchers.IO) {
                    // Mix very recent artists (last 48h) with 28-day top artists for "More like..."
                    val artistRecSeedsRecent = recentYouTubeArtists
                        .shuffled(Random(seed + 6))
                        .take(2)
                    val artistRecSeedIds = artistRecSeedsRecent.map { it.id }.toSet()
                    val artistRecSeedsTop = topYouTubeArtists
                        .filter { it.id !in artistRecSeedIds }
                        .shuffled(Random(seed + 8))
                        .take((3 - artistRecSeedsRecent.size).coerceAtLeast(0))

                    val artistRecDeferreds = (artistRecSeedsRecent + artistRecSeedsTop)
                        .mapIndexed { idx, artist ->
                            async(Dispatchers.IO) {
                                val items = mutableListOf<YTItem>()
                                YouTube.artist(artist.id).onSuccess { page ->
                                    items += page.sections.getOrNull(page.sections.size - 2)?.items.orEmpty()
                                    items += page.sections.lastOrNull()?.items.orEmpty()
                                }
                                val chosen = filterRecommendationItems(
                                    items = items,
                                    hideExplicit = hideExplicit,
                                    hideVideoSongs = hideVideoSongs,
                                    hideYoutubeShorts = hideYoutubeShorts,
                                    seed = seed + 10 + idx,
                                ).ifEmpty { return@async null }
                                SimilarRecommendation(title = artist, items = chosen)
                            }
                        }

                    // Mix very recent songs (last 48h) with 28-day top songs for "More like..."
                    val songRecSeedsRecent = recentSongs
                        .shuffled(Random(seed + 11))
                        .take(2)
                    val songRecSeedIds = songRecSeedsRecent.map { it.id }.toSet()
                    val songRecSeedsTop = database.mostPlayedSongs(fromTimeStamp, limit = 20, offset = 0).first()
                        .filter { it.album != null && it.id !in songRecSeedIds }
                        .distinctBy { it.id }
                        .shuffled(Random(seed + 12))
                        .take((3 - songRecSeedsRecent.size).coerceAtLeast(0))

                    val songRecDeferreds = (songRecSeedsRecent + songRecSeedsTop)
                        .mapIndexed { idx, song ->
                            async(Dispatchers.IO) {
                                val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                                    ?: return@async null
                                val page = YouTube.related(endpoint).getOrNull() ?: return@async null
                                val combined = (page.songs.shuffled(Random(seed + 20 + idx)).take(8) +
                                    page.albums.shuffled(Random(seed + 21 + idx)).take(4) +
                                    page.artists.shuffled(Random(seed + 22 + idx)).take(4) +
                                    page.playlists.shuffled(Random(seed + 23 + idx)).take(4))
                                    .filterExplicit(hideExplicit)
                                    .filterVideoSongs(hideVideoSongs)
                                    .filterYoutubeShorts(hideYoutubeShorts)
                                    .distinctBy { it.id }
                                val withThumbnails = combined.filter { !it.thumbnail.isNullOrBlank() }
                                val chosen = (if (withThumbnails.isNotEmpty()) withThumbnails else combined)
                                    .shuffled(Random(seed + 24 + idx))
                                    .ifEmpty { return@async null }
                                SimilarRecommendation(title = song, items = chosen)
                            }
                        }

                    val artistRecommendations = artistRecDeferreds.awaitAll().filterNotNull()
                    val onboardingRecommendations = if (artistRecommendations.size < 2) {
                        buildOnboardingRecommendations(
                            existingArtistIds = artistRecommendations.map { it.title.id }.toSet(),
                            neededCount = 2 - artistRecommendations.size,
                            hideExplicit = hideExplicit,
                            hideVideoSongs = hideVideoSongs,
                            hideYoutubeShorts = hideYoutubeShorts,
                            seed = seed,
                        )
                    } else {
                        emptyList()
                    }
                    val songRecommendations = songRecDeferreds.awaitAll().filterNotNull()

                    val nextSimilar = (artistRecommendations + onboardingRecommendations + songRecommendations)
                        .distinctBy { it.title.id }
                        .shuffled(Random(seed + 30))
                    if (nextSimilar.isNotEmpty() || similarRecommendations.value == null) {
                        similarRecommendations.value = nextSimilar
                    }
                }

                playlistsJob.join()
                homeJob.join()
                exploreJob.join()
                similarJob.join()
            }

            allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
                .filter { it is Song || it is Album }
            allYtItems.value = similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                    homePage.value?.sections?.flatMap { it.items }.orEmpty()
        } finally {
            isLoading.value = false
        }
    }

    private val _isLoadingMore = MutableStateFlow(false)
    fun loadMoreYouTubeItems(continuation: String?) {
        if (continuation == null || _isLoadingMore.value) return
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingMore.value = true
            val nextSections = YouTube.home(continuation).getOrNull() ?: run {
                _isLoadingMore.value = false
                return@launch
            }

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = (homePage.value?.sections.orEmpty() + nextSections.sections).map { section ->
                    section.copy(items = section.items.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                }
            )
            _isLoadingMore.value = false
        }
    }

    fun toggleChip(chip: HomePage.Chip?) {
        if (chip == null || chip == selectedChip.value && previousHomePage.value != null) {
            homePage.value = previousHomePage.value
            previousHomePage.value = null
            selectedChip.value = null
            return
        }

        if (selectedChip.value == null) {
            previousHomePage.value = homePage.value
        }

        viewModelScope.launch(Dispatchers.IO) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
            val nextSections = YouTube.home(params = chip?.endpoint?.params).getOrNull() ?: return@launch

            homePage.value = nextSections.copy(
                chips = homePage.value?.chips,
                sections = nextSections.sections.map { section ->
                    section.copy(items = section.items.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                }
            )
            selectedChip.value = chip
        }
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            isRefreshing.value = true
            refreshNonce++
            try {
                load()
            } finally {
                isRefreshing.value = false
            }
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] }
                .distinctUntilChanged()
                .first()
            
            load()

            val isSyncEnabled = context.dataStore.get(YtmSyncKey, true)
            if (isSyncEnabled) {
                val syncLibraryContent = context.dataStore.get(YtmSyncLibraryContentKey, true)
                val syncPlaylists = context.dataStore.get(YtmSyncPlaylistsKey, true)

                if (syncLibraryContent) {
                    syncUtils.syncLikedSongs()
                    syncUtils.syncLibrarySongs()
                    syncUtils.syncUploadedSongs()
                    syncUtils.syncLikedAlbums()
                    syncUtils.syncUploadedAlbums()
                    syncUtils.syncArtistsSubscriptions()
                }

                if (syncPlaylists) {
                    syncUtils.syncSavedPlaylists()
                }
            }
        }

        // Listen for cookie changes and reload account data
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] }
                .collect { cookie ->
                    // Avoid processing if already processing
                    if (isProcessingAccountData) return@collect
                    
                    // Always process cookie changes, even if same value (for logout/login scenarios)
                    lastProcessedCookie = cookie
                    isProcessingAccountData = true
                    
                    try {
                        if (cookie != null && cookie.isNotEmpty()) {
                            
                            // Update YouTube.cookie manually to ensure it's set
                            YouTube.cookie = cookie
                            
                            // Fetch new account data
                            YouTube.accountInfo().onSuccess { info ->
                                accountName.value = info.name
                                accountImageUrl.value = info.thumbnailUrl
                            }.onFailure {
                                reportException(it)
                            }
                        } else {
                            accountName.value = "Guest"
                            accountImageUrl.value = null
                            accountPlaylists.value = null
                        }
                    } finally {
                        isProcessingAccountData = false
                    }
                }
        }
    }
}
