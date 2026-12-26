package iad1tya.echo.music.ui.screens.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AlbumViewTypeKey
import iad1tya.echo.music.constants.CONTENT_TYPE_HEADER
import iad1tya.echo.music.constants.CONTENT_TYPE_PLAYLIST
import iad1tya.echo.music.constants.LibraryViewType
import iad1tya.echo.music.constants.MixSortDescendingKey
import iad1tya.echo.music.constants.MixSortType
import iad1tya.echo.music.constants.MixSortTypeKey
import iad1tya.echo.music.constants.ShowDownloadedPlaylistKey
import iad1tya.echo.music.constants.ShowLikedPlaylistKey
import iad1tya.echo.music.constants.ShowTopPlaylistKey
import iad1tya.echo.music.constants.YtmSyncKey
import iad1tya.echo.music.db.entities.Album
import iad1tya.echo.music.db.entities.Artist
import iad1tya.echo.music.db.entities.Playlist
import iad1tya.echo.music.extensions.reversed
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.ui.component.AlbumGridItem
import iad1tya.echo.music.ui.component.AlbumListItem
import iad1tya.echo.music.ui.component.ArtistGridItem
import iad1tya.echo.music.ui.component.ArtistListItem
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.component.PlaylistGridItem
import iad1tya.echo.music.ui.component.PlaylistListItem
import iad1tya.echo.music.ui.component.SpotifyPlaylistGridItem
import iad1tya.echo.music.ui.component.SpotifyPlaylistItem
import iad1tya.echo.music.ui.menu.AlbumMenu
import iad1tya.echo.music.ui.menu.ArtistMenu
import iad1tya.echo.music.ui.menu.PlaylistMenu
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.LibraryMixViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.time.LocalDateTime
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryMixScreen(
    navController: NavController,
    filterContent: @Composable () -> Unit,
    viewModel: LibraryMixViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    val isSpotifyLoggedIn by SpotifyAuthManager.isLoggedIn.collectAsState()
    val spotifyPlaylists by SpotifyAuthManager.userPlaylists.collectAsState()
    val spotifyLikedCount by SpotifyAuthManager.likedTracksCount.collectAsState()

    var viewType by rememberEnumPreference(AlbumViewTypeKey, LibraryViewType.GRID)
    val (sortType, onSortTypeChange) = rememberEnumPreference(
        MixSortTypeKey,
        MixSortType.CREATE_DATE,
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(MixSortDescendingKey, true)
    val (ytmSync) = rememberPreference(YtmSyncKey, true)

    val topSizeStr by viewModel.topValue.collectAsState(initial = "50")
    val topSize = remember(topSizeStr) { topSizeStr.toIntOrNull() ?: 50 }

    val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
    val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
    val (showTop) = rememberPreference(ShowTopPlaylistKey, true)

    val albums by viewModel.albums.collectAsState()
    val artists by viewModel.artists.collectAsState()
    val playlists by viewModel.playlists.collectAsState()

    val statsSubtitle = remember(playlists.size, albums.size, artists.size) {
        buildList {
            if (playlists.isNotEmpty()) {
                add(if (playlists.size == 1) "1 playlist" else "${playlists.size} playlists")
            }
            if (albums.isNotEmpty()) {
                add(if (albums.size == 1) "1 album" else "${albums.size} albums")
            }
            if (artists.isNotEmpty()) {
                add(if (artists.size == 1) "1 artist" else "${artists.size} artists")
            }
        }.joinToString(" · ").ifEmpty { "Your music, all in one place" }
    }

    val allItems = remember(albums, artists, playlists, sortType, sortDescending) {
        val combined = (albums + artists + playlists).distinctBy { it.id }
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
        when (sortType) {
            MixSortType.CREATE_DATE -> combined.sortedBy { item ->
                when (item) {
                    is Album -> item.album.bookmarkedAt
                    is Artist -> item.artist.bookmarkedAt
                    is Playlist -> item.playlist.createdAt
                    else -> LocalDateTime.now()
                }
            }

            MixSortType.NAME -> combined.sortedWith(
                compareBy(collator) { item ->
                    when (item) {
                        is Album -> item.album.title
                        is Artist -> item.artist.name
                        is Playlist -> item.playlist.name
                        else -> ""
                    }
                },
            )

            MixSortType.LAST_UPDATED -> combined.sortedBy { item ->
                when (item) {
                    is Album -> item.album.lastUpdateTime
                    is Artist -> item.artist.lastUpdateTime
                    is Playlist -> item.playlist.lastUpdateTime
                    else -> LocalDateTime.now()
                }
            }
        }.reversed(sortDescending)
    }

    val hasSpotifySection = isSpotifyLoggedIn && spotifyPlaylists.isNotEmpty()
    val isCollectionEmpty = allItems.isEmpty() && !hasSpotifySection

    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val lazyGridState = rememberLazyGridState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop =
        backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            when (viewType) {
                LibraryViewType.LIST -> lazyListState.animateScrollToItem(0)
                LibraryViewType.GRID -> lazyGridState.animateScrollToItem(0)
            }
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    LaunchedEffect(Unit) {
        if (ytmSync) {
            withContext(Dispatchers.IO) {
                viewModel.syncAllLibrary()
            }
        }
    }

    LaunchedEffect(isSpotifyLoggedIn) {
        if (isSpotifyLoggedIn) {
            withContext(Dispatchers.IO) {
                SpotifyAuthManager.syncLibrary()
            }
        }
    }

    val insets = LocalPlayerAwareWindowInsets.current.asPaddingValues()
    val contentPadding = PaddingValues(
        start = insets.calculateStartPadding(layoutDirection),
        end = insets.calculateEndPadding(layoutDirection),
        top = insets.calculateTopPadding(),
        bottom = insets.calculateBottomPadding() + 20.dp,
    )

    val libraryHeaderBlock: @Composable () -> Unit = {
        LibraryHeader(
            subtitle = statsSubtitle,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
        )
    }

    val bentoQuickAccessBlock: @Composable () -> Unit = {
        LibraryBentoQuickAccess(
            navController = navController,
            topSize = topSize,
            showLiked = showLiked,
            showDownloaded = showDownloaded,
            showTop = showTop,
            isSpotifyLoggedIn = isSpotifyLoggedIn,
            spotifyLikedCount = spotifyLikedCount,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }

    val collectionHeaderBlock: @Composable () -> Unit = {
        CollectionSectionHeader(
            sortType = sortType,
            sortDescending = sortDescending,
            onSortTypeChange = onSortTypeChange,
            onSortDescendingChange = onSortDescendingChange,
            viewType = viewType,
            onToggleView = { viewType = viewType.toggle() },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (viewType) {
            LibraryViewType.LIST -> {
                LazyColumn(
                    state = lazyListState,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "libraryHeader", contentType = CONTENT_TYPE_HEADER) {
                        libraryHeaderBlock()
                    }

                    item(key = "filter", contentType = CONTENT_TYPE_HEADER) {
                        filterContent()
                    }

                    item(key = "quickAccess", contentType = CONTENT_TYPE_HEADER) {
                        bentoQuickAccessBlock()
                    }

                    item(key = "collectionHeader", contentType = CONTENT_TYPE_HEADER) {
                        collectionHeaderBlock()
                    }

                    if (isCollectionEmpty) {
                        item(key = "emptyState", contentType = CONTENT_TYPE_HEADER) {
                            LibraryEmptyState(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    if (hasSpotifySection) {
                        item(key = "spotifySectionHeader", contentType = CONTENT_TYPE_HEADER) {
                            SpotifySectionLabel(
                                count = spotifyPlaylists.size,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 4.dp,
                                ),
                            )
                        }

                        items(
                            items = spotifyPlaylists,
                            key = { "spotify_${it.id}" },
                            contentType = { CONTENT_TYPE_PLAYLIST },
                        ) { sp ->
                            SpotifyPlaylistItem(
                                playlist = sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        navController.navigate("spotify_playlist/${sp.id}")
                                    }
                                    .animateItem(),
                            )
                        }

                        if (allItems.isNotEmpty()) {
                            item(key = "localDividerLabel", contentType = CONTENT_TYPE_HEADER) {
                                Text(
                                    text = "Saved",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 14.dp,
                                        bottom = 4.dp,
                                    ),
                                )
                            }
                        }
                    }

                    items(
                        items = allItems,
                        key = { it.id },
                        contentType = { CONTENT_TYPE_PLAYLIST },
                    ) { item ->
                        when (item) {
                            is Playlist -> {
                                PlaylistListItem(
                                    playlist = item,
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                menuState.show {
                                                    PlaylistMenu(
                                                        playlist = item,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("local_playlist/${item.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    PlaylistMenu(
                                                        playlist = item,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }

                            is Artist -> {
                                ArtistListItem(
                                    artist = item,
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                menuState.show {
                                                    ArtistMenu(
                                                        originalArtist = item,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("artist/${item.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    ArtistMenu(
                                                        originalArtist = item,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }

                            is Album -> {
                                AlbumListItem(
                                    album = item,
                                    isActive = item.id == mediaMetadata?.album?.id,
                                    isPlaying = isPlaying,
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                menuState.show {
                                                    AlbumMenu(
                                                        originalAlbum = item,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("album/${item.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    AlbumMenu(
                                                        originalAlbum = item,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }

                            else -> {}
                        }
                    }
                }
            }

            LibraryViewType.GRID -> {
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Fixed(2),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(
                        key = "libraryHeader",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        libraryHeaderBlock()
                    }

                    item(
                        key = "filter",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        filterContent()
                    }

                    item(
                        key = "quickAccess",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        bentoQuickAccessBlock()
                    }

                    item(
                        key = "collectionHeader",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        collectionHeaderBlock()
                    }

                    if (isCollectionEmpty) {
                        item(
                            key = "emptyState",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = CONTENT_TYPE_HEADER,
                        ) {
                            LibraryEmptyState(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    if (hasSpotifySection) {
                        item(
                            key = "spotifySectionHeader",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = CONTENT_TYPE_HEADER,
                        ) {
                            SpotifySectionLabel(
                                count = spotifyPlaylists.size,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 6.dp,
                                    bottom = 2.dp,
                                ),
                            )
                        }

                        itemsIndexed(
                            items = spotifyPlaylists,
                            key = { _, it -> "spotify_${it.id}" },
                            contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                        ) { index, sp ->
                            val startPad = if (index % 2 == 0) 16.dp else 0.dp
                            val endPad = if (index % 2 == 1) 16.dp else 0.dp
                            GlassGridCard(
                                modifier = Modifier
                                    .padding(start = startPad, end = endPad)
                                    .animateItem(),
                            ) {
                                SpotifyPlaylistGridItem(
                                    playlist = sp,
                                    fillMaxWidth = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("spotify_playlist/${sp.id}")
                                            },
                                        ),
                                )
                            }
                        }

                        if (allItems.isNotEmpty()) {
                            item(
                                key = "localDividerLabel",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = CONTENT_TYPE_HEADER,
                            ) {
                                Text(
                                    text = "Saved",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 12.dp,
                                        bottom = 2.dp,
                                    ),
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = allItems,
                        key = { _, it -> it.id },
                        contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                    ) { index, item ->
                        val startPad = if (index % 2 == 0) 16.dp else 0.dp
                        val endPad = if (index % 2 == 1) 16.dp else 0.dp
                        when (item) {
                            is Playlist -> {
                                GlassGridCard(
                                    modifier = Modifier
                                        .padding(start = startPad, end = endPad)
                                        .animateItem(),
                                ) {
                                    PlaylistGridItem(
                                        playlist = item,
                                        fillMaxWidth = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("local_playlist/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        PlaylistMenu(
                                                            playlist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }
                            }

                            is Artist -> {
                                GlassGridCard(
                                    modifier = Modifier
                                        .padding(start = startPad, end = endPad)
                                        .animateItem(),
                                ) {
                                    ArtistGridItem(
                                        artist = item,
                                        fillMaxWidth = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("artist/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }
                            }

                            is Album -> {
                                GlassGridCard(
                                    modifier = Modifier
                                        .padding(start = startPad, end = endPad)
                                        .animateItem(),
                                ) {
                                    AlbumGridItem(
                                        album = item,
                                        isActive = item.id == mediaMetadata?.album?.id,
                                        isPlaying = isPlaying,
                                        coroutineScope = coroutineScope,
                                        fillMaxWidth = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("album/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = item,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }
                            }

                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    // TopAppBar in MainActivity already displays "Library", so avoid duplicating it here.
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun LibraryBentoQuickAccess(
    navController: NavController,
    topSize: Int,
    showLiked: Boolean,
    showDownloaded: Boolean,
    showTop: Boolean,
    isSpotifyLoggedIn: Boolean,
    spotifyLikedCount: Int,
    modifier: Modifier = Modifier,
) {
    val strLiked = stringResource(R.string.liked)
    val strOffline = stringResource(R.string.offline)
    val strTop = "${stringResource(R.string.my_top)} $topSize"
    val strLocalMedia = stringResource(R.string.local_media)

    val hasPrimaryRight = showDownloaded || showTop

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Row 1: Hero Featured Bento
        if (showLiked || hasPrimaryRight) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showLiked) {
                    HeroLikedCard(
                        title = strLiked,
                        subtitle = "Your favorites",
                        onClick = { navController.navigate("auto_playlist/liked") },
                        modifier = Modifier
                            .weight(if (hasPrimaryRight) 1.25f else 1f)
                            .fillMaxHeight(),
                    )
                }

                if (hasPrimaryRight) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (showDownloaded) {
                            CompactAccentCard(
                                title = "Downloads",
                                subtitle = "Saved offline",
                                icon = R.drawable.download,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = { navController.navigate("auto_playlist/downloaded") },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }

                        if (showTop) {
                            CompactAccentCard(
                                title = strTop,
                                subtitle = "Most played",
                                icon = R.drawable.trending_up,
                                accentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = { navController.navigate("top_playlist/$topSize") },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Secondary Conditional Row (Spotify Liked when logged in + Local Files)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSpotifyLoggedIn) {
                val spotifySubtitle = if (spotifyLikedCount > 0) {
                    "$spotifyLikedCount tracks"
                } else {
                    "Synced likes"
                }
                CompactAccentCard(
                    title = "Spotify Liked",
                    subtitle = spotifySubtitle,
                    icon = R.drawable.ic_spotify,
                    accentColor = Color(0xFF1DB954),
                    onClick = { navController.navigate("spotify_playlist/liked_songs") },
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp),
                )
            }

            CompactAccentCard(
                title = strLocalMedia,
                subtitle = "On this device",
                icon = R.drawable.storage,
                accentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { navController.navigate("local_media") },
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp),
            )
        }
    }
}

@Composable
private fun HeroLikedCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = MaterialTheme.colorScheme.onSurface
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val cardFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isDark) 0.58f else 0.78f,
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardFillColor,
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(
                                Color.White.copy(alpha = 0.10f),
                                Color.White.copy(alpha = 0.03f),
                                Color.Transparent,
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.35f),
                                Color.Transparent,
                            )
                        },
                    ),
                )
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.10f else 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.arrow_forward),
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.78f),
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isDark) 0.10f else 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.favorite),
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactAccentCard(
    title: String,
    subtitle: String,
    icon: Int,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val cardFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isDark) 0.55f else 0.76f,
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardFillColor,
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)
                        } else {
                            listOf(Color.White.copy(alpha = 0.25f), Color.Transparent)
                        },
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CollectionSectionHeader(
    sortType: MixSortType,
    sortDescending: Boolean,
    onSortTypeChange: (MixSortType) -> Unit,
    onSortDescendingChange: (Boolean) -> Unit,
    viewType: LibraryViewType,
    onToggleView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val pillBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val pillFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isDark) 0.62f else 0.80f,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Your Collection",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.weight(1f))

        var menuExpanded by remember { mutableStateOf(false) }

        Box {
            Surface(
                shape = CircleShape,
                color = pillFillColor,
                border = BorderStroke(1.dp, pillBorderColor),
                modifier = Modifier.height(38.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                ) {
                    Text(
                        text = stringResource(
                            when (sortType) {
                                MixSortType.CREATE_DATE -> R.string.sort_by_create_date
                                MixSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                                MixSortType.NAME -> R.string.sort_by_name
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { menuExpanded = true }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                    IconButton(
                        onClick = { onSortDescendingChange(!sortDescending) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (sortDescending) R.drawable.arrow_downward else R.drawable.arrow_upward,
                            ),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                MixSortType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(
                                    when (type) {
                                        MixSortType.CREATE_DATE -> R.string.sort_by_create_date
                                        MixSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                                        MixSortType.NAME -> R.string.sort_by_name
                                    },
                                ),
                            )
                        },
                        trailingIcon = {
                            Icon(
                                painter = painterResource(
                                    if (sortType == type) {
                                        R.drawable.radio_button_checked
                                    } else {
                                        R.drawable.radio_button_unchecked
                                    },
                                ),
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            onSortTypeChange(type)
                            menuExpanded = false
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = CircleShape,
            color = pillFillColor,
            border = BorderStroke(1.dp, pillBorderColor),
        ) {
            IconButton(
                onClick = onToggleView,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    painter = painterResource(
                        when (viewType) {
                            LibraryViewType.LIST -> R.drawable.grid_view
                            LibraryViewType.GRID -> R.drawable.list
                        },
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun SpotifySectionLabel(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_spotify),
            contentDescription = null,
            tint = Color(0xFF1DB954),
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = "From Spotify",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = CircleShape,
            color = Color(0xFF1DB954).copy(alpha = 0.14f),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color(0xFF1DB954),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun GlassGridCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val cardFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isDark) 0.52f else 0.72f,
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardFillColor,
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color.White.copy(alpha = 0.055f), Color.Transparent)
                        } else {
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)
                        },
                    ),
                )
                .padding(4.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun LibraryEmptyState(
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }
    val cardFillColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
        alpha = if (isDark) 0.55f else 0.76f,
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardFillColor,
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.library_music_outlined),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = "Nothing saved yet",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Save playlists, albums, or artists to build your collection",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
