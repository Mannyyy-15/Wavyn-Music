package iad1tya.echo.music.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import iad1tya.echo.music.LocalDatabase
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.PauseSearchHistoryKey
import iad1tya.echo.music.constants.SearchSource
import iad1tya.echo.music.constants.SearchSourceKey
import iad1tya.echo.music.db.entities.SearchHistory
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.playback.queues.ListQueue
import iad1tya.echo.music.ui.screens.search.LocalSearchScreen
import iad1tya.echo.music.ui.screens.search.OnlineSearchScreen
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.rememberEnumPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class SearchCategory(
    val title: String,
    val searchQuery: String,
    val gradientColors: List<Color>,
    val coverImageUrl: String,
    val params: String? = null,
    val browseId: String = "FEmusic_moods_and_genres_category"
)

data class ExploreCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val imageUrl: String?,
    val gradientColors: List<Color>,
    val onClick: () -> Unit,
)

data class FeaturedTag(
    val tag: String,
    val query: String,
    val imageUrl: String,
    val gradientColors: List<Color>
)

private val ExploreFallbackGradients = listOf(
    listOf(Color(0xFF1E1B4B), Color(0xFF4F46E5), Color(0xFF06B6D4)),
    listOf(Color(0xFF4A044E), Color(0xFFBE185D), Color(0xFFF97316)),
    listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF14B8A6)),
    listOf(Color(0xFF0F172A), Color(0xFF0284C7), Color(0xFF38BDF8)),
    listOf(Color(0xFF3B0764), Color(0xFF7E22CE), Color(0xFFEC4899)),
    listOf(Color(0xFF450A0A), Color(0xFFB91C1C), Color(0xFFF59E0B)),
)

private val FeaturedTags = listOf(
    FeaturedTag(
        tag = "#TechnoBeats",
        query = "Techno Beats Hits",
        imageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/e8/43/5f/e8435ffa-b6b9-b171-40ab-4ff3959ab661/886443919266.jpg/300x300bb.jpg",
        gradientColors = listOf(Color(0xFF0F172A), Color(0xFF0284C7))
    ),
    FeaturedTag(
        tag = "#RockAnthems",
        query = "Rock Anthems Classics",
        imageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/4d/08/2a/4d082a9e-7898-1aa1-a02f-339810058d9e/14DMGIM05632.rgb.jpg/300x300bb.jpg",
        gradientColors = listOf(Color(0xFF1E1B4B), Color(0xFF991B1B))
    ),
    FeaturedTag(
        tag = "#PartyHits",
        query = "Party Dance Hits",
        imageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/81/f4/ce/81f4ce8e-4ee2-64f4-aa3e-4001daa667f8/1200220041756.jpg/300x300bb.jpg",
        gradientColors = listOf(Color(0xFF831843), Color(0xFFDB2777))
    ),
    FeaturedTag(
        tag = "#ChillVibes",
        query = "Chill Lo-Fi Beats",
        imageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/8f/ff/17/8fff17fc-c83d-1c8d-89d7-d9de8a587e1b/5060781128268.png/300x300bb.jpg",
        gradientColors = listOf(Color(0xFF064E3B), Color(0xFF059669))
    )
)

private val MoodAndGenres = listOf(
    SearchCategory(
        title = "Rock",
        searchQuery = "Rock Anthems Classics",
        gradientColors = listOf(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF450A0A)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/4d/08/2a/4d082a9e-7898-1aa1-a02f-339810058d9e/14DMGIM05632.rgb.jpg/300x300bb.jpg",
        params = "ggMPOg1uXzJKTm5jUEZ5Uzlu"
    ),
    SearchCategory(
        title = "Hip Hop",
        searchQuery = "Hip Hop Hits",
        gradientColors = listOf(Color(0xFF2563EB), Color(0xFF0284C7), Color(0xFF0F172A)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/7d/4f/94/7d4f9468-56e1-3a2d-7186-c8088170ef58/196871341899.jpg/300x300bb.jpg",
        params = "ggMPOg1uX0M2dmRieXNxTW1s"
    ),
    SearchCategory(
        title = "Pop",
        searchQuery = "Pop Hits",
        gradientColors = listOf(Color(0xFF10B981), Color(0xFF0D9488), Color(0xFF064E3B)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music211/v4/11/a6/80/11a680e6-2e48-08fa-5e87-3f18e838d31f/23UM1IM11868.rgb.jpg/300x300bb.jpg",
        params = "ggMPOg1uX1lLQkxHbHhWQUUy"
    ),
    SearchCategory(
        title = "Dance & EDM",
        searchQuery = "Electronic Dance Music",
        gradientColors = listOf(Color(0xFF9333EA), Color(0xFF6366F1), Color(0xFF1E1B4B)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/e8/43/5f/e8435ffa-b6b9-b171-40ab-4ff3959ab661/886443919266.jpg/300x300bb.jpg",
        params = "ggMPOg1uX1NPTld3SDN3WGs4"
    ),
    SearchCategory(
        title = "R&B & Soul",
        searchQuery = "R&B Soul Hits",
        gradientColors = listOf(Color(0xFFC026D3), Color(0xFF7E22CE), Color(0xFF2E1065)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music125/v4/2b/b9/fe/2bb9fef5-d7f3-8345-25a9-db0e79fde4e4/20UMGIM11048.rgb.jpg/300x300bb.jpg",
        params = "ggMPOg1uX2JxQ2hxc2J5UFhR"
    ),
    SearchCategory(
        title = "Chill",
        searchQuery = "Chill Relaxing Music",
        gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF0284C7), Color(0xFF0C4A6E)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/8f/ff/17/8fff17fc-c83d-1c8d-89d7-d9de8a587e1b/5060781128268.png/300x300bb.jpg",
        params = "ggMPOg1uX1JOQWZFeDByc2Jm"
    ),
    SearchCategory(
        title = "Party",
        searchQuery = "Party Club Hits",
        gradientColors = listOf(Color(0xFFF43F5E), Color(0xFFDB2777), Color(0xFF4C0519)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/81/f4/ce/81f4ce8e-4ee2-64f4-aa3e-4001daa667f8/1200220041756.jpg/300x300bb.jpg",
        params = "ggMPOg1uX0pmQ0s2V0JRclZs"
    ),
    SearchCategory(
        title = "Workout",
        searchQuery = "Workout Motivation Hits",
        gradientColors = listOf(Color(0xFFF97316), Color(0xFFEA580C), Color(0xFF7C2D12)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music118/v4/dd/5c/e6/dd5ce621-f7d2-f767-7a08-e7a7eaa7870b/00602537526994.rgb.jpg/300x300bb.jpg",
        params = "ggMPOg1uX09LWkhnTjRGRUJh"
    ),
    SearchCategory(
        title = "Romance",
        searchQuery = "Romantic Love Songs",
        gradientColors = listOf(Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF881337)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/15/e6/e8/15e6e8a4-4190-6a8b-86c3-ab4a51b88288/190295851286.jpg/300x300bb.jpg",
        params = "ggMPOg1uX0FzQ2FhZWtUY211"
    ),
    SearchCategory(
        title = "Indie",
        searchQuery = "Indie Alternative Rock",
        gradientColors = listOf(Color(0xFF6366F1), Color(0xFF4338CA), Color(0xFF1E1B4B)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music211/v4/69/9c/b5/699cb5d6-115c-ff73-9d26-e57ea4350d72/887828031795.png/300x300bb.jpg",
        params = "ggMPOg1uX21NWWpBbU01SDgy"
    ),
    SearchCategory(
        title = "Bollywood",
        searchQuery = "Bollywood Hits Hindi",
        gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFF78350F)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music116/v4/fc/50/b3/fc50b3ca-c94b-58eb-a10c-80287d82eba3/8903431981196_cover.jpg/300x300bb.jpg",
        params = "ggMPOg1uX2ZvbzNJMzJwRkFT"
    ),
    SearchCategory(
        title = "Punjabi",
        searchQuery = "Punjabi Hits",
        gradientColors = listOf(Color(0xFFEC4899), Color(0xFFBE185D), Color(0xFF500724)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/97/69/58/976958ae-725e-bd41-6755-f0921c697840/810063889609_cover.jpg/300x300bb.jpg",
        params = "ggMPOg1uX1ZKNkRodjF2YWxv"
    ),
    SearchCategory(
        title = "Metal",
        searchQuery = "Heavy Metal Hits",
        gradientColors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF0F172A)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Features125/v4/0f/7a/74/0f7a7472-92fa-e77d-384a-1e4304705e83/dj.jbiruenb.png/300x300bb.jpg",
        params = "ggMPOg1uXzdlSXhKZ0hMV1Z4"
    ),
    SearchCategory(
        title = "Jazz",
        searchQuery = "Jazz Classics",
        gradientColors = listOf(Color(0xFFD97706), Color(0xFFB45309), Color(0xFF451A03)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music/7f/9f/d6/mzi.vtnaewef.jpg/300x300bb.jpg",
        params = "ggMPOg1uX3lPcDFRaE9wM1BS"
    ),
    SearchCategory(
        title = "Feel Good",
        searchQuery = "Feel Good Happy Hits",
        gradientColors = listOf(Color(0xFF2DD4BF), Color(0xFF0D9488), Color(0xFF134E4A)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music125/v4/e3/47/a0/e347a0cc-87ce-5d05-d560-176c7d48f66e/075679904119.jpg/300x300bb.jpg",
        params = "ggMPOg1uXzZQbDB5eThLRTQ3"
    ),
    SearchCategory(
        title = "Sad",
        searchQuery = "Sad Melancholic Songs",
        gradientColors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF172554)),
        coverImageUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music115/v4/02/ed/8c/02ed8cab-c089-2fdd-7ce6-ab334a9a4e19/21UMGIM26093.rgb.jpg/300x300bb.jpg",
        params = "ggMPOg1uX0JLQ0gySWZKZVY1"
    )
)

@Composable
fun SearchScreen(
    navController: NavController,
    onSearchBarClick: () -> Unit = {},
    isSearchOverlayActive: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val colorScheme = MaterialTheme.colorScheme
    val playerAwareInsets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    val mostPlayedArtists by remember(database) {
        database.mostPlayedArtists(fromTimeStamp = 0L, limit = 4)
    }.collectAsState(initial = emptyList())
    val mostPlayedSongs by remember(database) {
        database.mostPlayedSongs(fromTimeStamp = 0L, limit = 4)
    }.collectAsState(initial = emptyList())
    val recentEvents by remember(database) {
        database.recentEvents(limit = 10)
    }.collectAsState(initial = emptyList())

    val exploreItems = remember(mostPlayedArtists, mostPlayedSongs, recentEvents, playerConnection) {
        val items = mutableListOf<ExploreCardItem>()
        val seenIds = mutableSetOf<String>()

        mostPlayedArtists.take(3).forEachIndexed { idx, artist ->
            val name = artist.artist.name.trim()
            if (name.isNotEmpty() && seenIds.add("artist_${artist.id}")) {
                items.add(
                    ExploreCardItem(
                        id = "artist_${artist.id}",
                        title = name,
                        subtitle = "Most played artist",
                        badge = "Top Artist",
                        imageUrl = artist.artist.thumbnailUrl,
                        gradientColors = ExploreFallbackGradients[idx % ExploreFallbackGradients.size],
                        onClick = { navController.navigate("artist/${artist.id}") },
                    )
                )
            }
        }

        mostPlayedSongs.take(3).forEachIndexed { idx, song ->
            val title = song.song.title.trim()
            if (title.isNotEmpty() && seenIds.add("song_${song.id}")) {
                val artistName = song.artists.firstOrNull()?.name ?: "Your mix"
                items.add(
                    ExploreCardItem(
                        id = "song_${song.id}",
                        title = title,
                        subtitle = artistName,
                        badge = "On Repeat",
                        imageUrl = song.song.thumbnailUrl,
                        gradientColors = ExploreFallbackGradients[(idx + 3) % ExploreFallbackGradients.size],
                        onClick = {
                            if (playerConnection != null) {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = title,
                                        items = listOf(song.toMediaItem()),
                                    )
                                )
                            } else {
                                navController.navigate("search/${Uri.encode("$title $artistName".trim())}")
                            }
                        },
                    )
                )
            }
        }

        if (items.size < 4) {
            recentEvents.map { it.song }.distinctBy { it.id }.forEachIndexed { idx, song ->
                if (items.size >= 6) return@forEachIndexed
                val title = song.song.title.trim()
                if (title.isNotEmpty() && seenIds.add("song_${song.id}")) {
                    val artistName = song.artists.firstOrNull()?.name ?: "Recently played"
                    items.add(
                        ExploreCardItem(
                            id = "recent_${song.id}",
                            title = title,
                            subtitle = artistName,
                            badge = "Recent",
                            imageUrl = song.song.thumbnailUrl,
                            gradientColors = ExploreFallbackGradients[(idx + 1) % ExploreFallbackGradients.size],
                            onClick = {
                                if (playerConnection != null) {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = title,
                                            items = listOf(song.toMediaItem()),
                                        )
                                    )
                                } else {
                                    navController.navigate("search/${Uri.encode("$title $artistName".trim())}")
                                }
                            },
                        )
                    )
                }
            }
        }

        if (items.isEmpty()) {
            FeaturedTags.mapIndexed { idx, featured ->
                ExploreCardItem(
                    id = "curated_${featured.tag}",
                    title = featured.tag,
                    subtitle = featured.query,
                    badge = "Curated",
                    imageUrl = featured.imageUrl,
                    gradientColors = ExploreFallbackGradients[idx % ExploreFallbackGradients.size],
                    onClick = {
                        navController.navigate("search/${Uri.encode(featured.query)}?filter=playlists")
                    },
                )
            }
        } else {
            items.take(6)
        }
    }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)

    val exitSearch: () -> Unit = {
        isSearchActive = false
        query = TextFieldValue()
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val performSearch: (String) -> Unit = { searchQuery ->
        val trimmed = searchQuery.trim()
        if (trimmed.isNotEmpty()) {
            exitSearch()
            navController.navigate("search/${Uri.encode(trimmed)}") {
                popUpTo(Screens.Home.route)
            }
            if (context.dataStore[PauseSearchHistoryKey] != true) {
                coroutineScope.launch(Dispatchers.IO) {
                    database.query {
                        insert(SearchHistory(query = trimmed))
                    }
                }
            }
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    // Back exits active in-place search smoothly first, returning to browse cards.
    BackHandler(enabled = isSearchActive) {
        exitSearch()
    }

    // Navigate back to home when pressing back on browse state (unless global overlay is active)
    BackHandler(enabled = !isSearchActive && !isSearchOverlayActive) {
        navController.navigate(Screens.Home.route) {
            popUpTo(Screens.Home.route) { inclusive = true }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Single in-place pill search bar (hidden only if MainActivity's global overlay is active)
        if (!isSearchOverlayActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp, bottom = if (isSearchActive) 6.dp else 0.dp)
                    .height(52.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = Color.Black.copy(alpha = 0.25f)
                    )
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        width = if (isSearchActive) 1.dp else 0.9.dp,
                        color = if (isSearchActive) {
                            colorScheme.primary.copy(alpha = 0.65f)
                        } else {
                            colorScheme.outlineVariant.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(26.dp)
                    )
                    .background(colorScheme.surfaceContainerHigh)
                    .then(
                        if (!isSearchActive) {
                            Modifier.clickable { isSearchActive = true }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = if (isSearchActive) 6.dp else 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!isSearchActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Search for a song, artist or playlist",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Normal
                        )
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = "Search",
                            tint = colorScheme.onSurface.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = exitSearch) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = "Back",
                                tint = colorScheme.onSurface
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.text.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        when (searchSource) {
                                            SearchSource.LOCAL -> R.string.search_library
                                            SearchSource.ONLINE -> R.string.search_yt_music
                                        }
                                    ),
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 14.5.sp,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                cursorBrush = SolidColor(colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { performSearch(query.text) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }

                        if (query.text.isNotEmpty()) {
                            IconButton(onClick = { query = TextFieldValue() }) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = "Clear",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                searchSource = if (searchSource == SearchSource.ONLINE) {
                                    SearchSource.LOCAL
                                } else {
                                    SearchSource.ONLINE
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(
                                    when (searchSource) {
                                        SearchSource.LOCAL -> R.drawable.library_music
                                        SearchSource.ONLINE -> R.drawable.language
                                    }
                                ),
                                contentDescription = "Switch search source",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = isSearchActive,
            transitionSpec = {
                fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(130, easing = FastOutSlowInEasing))
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = "SearchModeTransition"
        ) { activeSearch ->
            if (activeSearch) {
                Crossfade(
                    targetState = searchSource,
                    animationSpec = tween(150, easing = FastOutSlowInEasing),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = playerAwareInsets.calculateBottomPadding()),
                    label = "SearchSourceCrossfade"
                ) { source ->
                    when (source) {
                        SearchSource.LOCAL -> LocalSearchScreen(
                            query = query.text,
                            navController = navController,
                            onDismiss = exitSearch,
                            pureBlack = false,
                        )

                        SearchSource.ONLINE -> OnlineSearchScreen(
                            query = query.text,
                            onQueryChange = { query = it },
                            navController = navController,
                            onSearch = performSearch,
                            onDismiss = exitSearch,
                            pureBlack = false,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 18.dp,
                        bottom = playerAwareInsets.calculateBottomPadding() + 32.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1 Header: Explore Your Wavyn
                    item(span = { GridItemSpan(2) }) {
                        Text(
                            text = "Explore Your Wavyn",
                            color = colorScheme.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }

                    // Section 1 Carousel: Explore Cards
                    item(span = { GridItemSpan(2) }) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(exploreItems, key = { it.id }) { item ->
                                Box(
                                    modifier = Modifier
                                        .width(142.dp)
                                        .height(186.dp)
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(18.dp),
                                            ambientColor = Color.Black.copy(alpha = 0.45f)
                                        )
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(
                                            width = 0.9.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.24f),
                                                    Color.White.copy(alpha = 0.08f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .background(
                                            Brush.linearGradient(colors = item.gradientColors)
                                        )
                                        .clickable(onClick = item.onClick)
                                ) {
                                    if (!item.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(item.imageUrl)
                                                .size(300, 300)
                                                .crossfade(180)
                                                .memoryCachePolicy(CachePolicy.ENABLED)
                                                .diskCachePolicy(CachePolicy.ENABLED)
                                                .build(),
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Black.copy(alpha = 0.16f),
                                                        Color.Black.copy(alpha = 0.28f),
                                                        Color.Black.copy(alpha = 0.88f)
                                                    )
                                                )
                                            )
                                    )

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.42f))
                                            .border(
                                                width = 0.7.dp,
                                                color = Color.White.copy(alpha = 0.18f),
                                                shape = CircleShape
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = item.badge,
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 16.sp
                                        )
                                        Text(
                                            text = item.subtitle,
                                            color = Color.White.copy(alpha = 0.74f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section 2 Header: Mood & Genres
                    item(span = { GridItemSpan(2) }) {
                        Text(
                            text = "Mood & Genres",
                            color = colorScheme.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 18.dp, bottom = 4.dp)
                        )
                    }

                    // Section 2: 2-Column Grid of Mood & Genre Cards with Tilted Album Cover
                    items(MoodAndGenres) { category ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(98.dp)
                                .shadow(
                                    elevation = 5.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.35f)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = 0.9.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            Color.White.copy(alpha = 0.10f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = category.gradientColors
                                    )
                                )
                                .clickable {
                                    val encodedTitle = Uri.encode(category.title)
                                    if (!category.params.isNullOrEmpty()) {
                                        val encodedParams = Uri.encode(category.params)
                                        navController.navigate("youtube_browse/${Uri.encode(category.browseId)}?params=$encodedParams&title=$encodedTitle")
                                    } else {
                                        navController.navigate("search/${Uri.encode(category.searchQuery)}?filter=playlists")
                                    }
                                }
                        ) {
                            // Soft radial glow behind artwork for depth
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 18.dp, y = 20.dp)
                                    .size(96.dp)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.28f),
                                                Color.White.copy(alpha = 0.06f),
                                                Color.Transparent,
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )

                            // Subtle top-left sheen highlight
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = (-24).dp, y = (-24).dp)
                                    .size(72.dp)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = 0.18f),
                                                Color.Transparent,
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 10.dp, y = 12.dp)
                                    .rotate(18f)
                                    .size(68.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = RoundedCornerShape(10.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.65f),
                                        spotColor = Color.Black.copy(alpha = 0.85f)
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = 0.6.dp,
                                        color = Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .background(Color(0xFF1E222D))
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(category.coverImageUrl)
                                        .size(200, 200)
                                        .crossfade(150)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Text(
                                text = category.title,
                                color = Color.White,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 14.dp, top = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
