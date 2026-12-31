package iad1tya.echo.music.ui.screens

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.DarkModeKey
import iad1tya.echo.music.ui.component.BottomSheet
import iad1tya.echo.music.ui.component.BottomSheetMenu
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.component.rememberBottomSheetState
import iad1tya.echo.music.ui.player.AmbientModeScreen
import iad1tya.echo.music.ui.screens.BrowseScreen
import iad1tya.echo.music.ui.screens.artist.ArtistAlbumsScreen
import iad1tya.echo.music.ui.screens.artist.ArtistItemsScreen
import iad1tya.echo.music.ui.screens.artist.ArtistScreen
import iad1tya.echo.music.ui.screens.artist.ArtistSongsScreen
import iad1tya.echo.music.ui.screens.library.LibraryScreen
import iad1tya.echo.music.ui.player.VideoPlayerScreen
import iad1tya.echo.music.ui.screens.playlist.AutoPlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.LocalPlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.OnlinePlaylistScreen
import iad1tya.echo.music.ui.screens.playlist.TopPlaylistScreen
import iad1tya.echo.music.ui.screens.podcast.OnlinePodcastScreen
import iad1tya.echo.music.ui.screens.playlist.CachePlaylistScreen
import iad1tya.echo.music.ui.screens.search.OnlineSearchResult
import iad1tya.echo.music.ui.screens.WrappedScreen
import iad1tya.echo.music.ui.screens.settings.AboutScreen
import iad1tya.echo.music.ui.screens.settings.AccountSettings
import iad1tya.echo.music.ui.screens.settings.AppearanceSettings
import iad1tya.echo.music.ui.screens.settings.BackupAndRestore
import iad1tya.echo.music.ui.screens.settings.ContentSettings
import iad1tya.echo.music.ui.screens.settings.DarkMode
import iad1tya.echo.music.ui.screens.settings.PlayerSettings
import iad1tya.echo.music.ui.screens.settings.PoTokenScreen
import iad1tya.echo.music.ui.screens.settings.PrivacySettings
import iad1tya.echo.music.ui.screens.settings.RomanizationSettings
import iad1tya.echo.music.ui.screens.settings.SettingsScreen
import iad1tya.echo.music.ui.screens.settings.StorageSettings
import iad1tya.echo.music.ui.screens.settings.SupporterScreen
import iad1tya.echo.music.ui.screens.settings.UpdaterScreen
import iad1tya.echo.music.ui.screens.settings.AiSettings
import iad1tya.echo.music.ui.screens.settings.DiagnosticsSettings
import iad1tya.echo.music.ui.screens.settings.NetworkTroubleshootSettings
import iad1tya.echo.music.ui.utils.ShowMediaInfo
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference

private const val PUSH_TRANSITION_DURATION = 180

private val topLevelTabRoutes = setOf(
    Screens.Home.route,
    Screens.Search.route,
    Screens.Party.route,
    Screens.Library.route,
)

private fun isTabToTab(initialRoute: String?, targetRoute: String?): Boolean =
    initialRoute in topLevelTabRoutes && targetRoute in topLevelTabRoutes

private fun AnimatedContentTransitionScope<NavBackStackEntry>.topLevelTabEnterTransition(): EnterTransition =
    if (isTabToTab(initialState.destination.route, targetState.destination.route)) {
        EnterTransition.None
    } else {
        fadeIn(tween(PUSH_TRANSITION_DURATION))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.topLevelTabExitTransition(): ExitTransition =
    if (isTabToTab(initialState.destination.route, targetState.destination.route)) {
        ExitTransition.None
    } else {
        fadeOut(tween(PUSH_TRANSITION_DURATION))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.topLevelTabPopEnterTransition(): EnterTransition =
    if (isTabToTab(initialState.destination.route, targetState.destination.route)) {
        EnterTransition.None
    } else {
        fadeIn(tween(PUSH_TRANSITION_DURATION))
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.topLevelTabPopExitTransition(): ExitTransition =
    if (isTabToTab(initialState.destination.route, targetState.destination.route)) {
        ExitTransition.None
    } else {
        fadeOut(tween(PUSH_TRANSITION_DURATION))
    }


@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
    navController: NavHostController,
    scrollBehavior: TopAppBarScrollBehavior,
    latestVersionName: String,
    onOpenPlayer: () -> Unit,
    onSearchBarClick: () -> Unit = {},
    isSearchOverlayActive: Boolean = false,
) {
    composable(
        Screens.Home.route,
        enterTransition = { topLevelTabEnterTransition() },
        exitTransition = { topLevelTabExitTransition() },
        popEnterTransition = { topLevelTabPopEnterTransition() },
        popExitTransition = { topLevelTabPopExitTransition() },
    ) {
        HomeScreen(navController)
    }
    composable(
        Screens.Search.route,
        enterTransition = { topLevelTabEnterTransition() },
        exitTransition = { topLevelTabExitTransition() },
        popEnterTransition = { topLevelTabPopEnterTransition() },
        popExitTransition = { topLevelTabPopExitTransition() },
    ) {
        SearchScreen(
            navController = navController,
            onSearchBarClick = onSearchBarClick,
            isSearchOverlayActive = isSearchOverlayActive,
        )
    }
    composable(
        Screens.Party.route,
        enterTransition = { topLevelTabEnterTransition() },
        exitTransition = { topLevelTabExitTransition() },
        popEnterTransition = { topLevelTabPopEnterTransition() },
        popExitTransition = { topLevelTabPopExitTransition() },
    ) {
        ListenTogetherScreen(navController, isTab = true)
    }
    composable(
        Screens.Library.route,
        enterTransition = { topLevelTabEnterTransition() },
        exitTransition = { topLevelTabExitTransition() },
        popEnterTransition = { topLevelTabPopEnterTransition() },
        popExitTransition = { topLevelTabPopExitTransition() },
    ) {
        LibraryScreen(navController)
    }
    composable("history") {
        HistoryScreen(navController)
    }
    composable("local_media") {
        iad1tya.echo.music.ui.screens.library.LocalMediaScreen(navController)
    }
    composable("stats") {
        StatsScreen(navController)
    }
    composable("spotify_login") {
        iad1tya.echo.music.ui.screens.spotify.SpotifyLoginScreen(navController)
    }
    composable("spotify_hub") {
        iad1tya.echo.music.ui.screens.spotify.SpotifyHubScreen(navController)
    }
    composable(
        route = "spotify_playlist/{playlistId}",
        arguments = listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            }
        )
    ) {
        iad1tya.echo.music.ui.screens.spotify.SpotifyPlaylistViewScreen(
            playlistId = it.arguments?.getString("playlistId") ?: "",
            navController = navController
        )
    }

    composable("mood_and_genres") {
        MoodAndGenresScreen(navController, scrollBehavior)
    }
    composable("account") {
        AccountScreen(navController, scrollBehavior)
    }
    composable("new_release") {
        NewReleaseScreen(navController, scrollBehavior)
    }
    composable("charts_screen") {
       ChartsScreen(navController)
    }
    composable(
        route = "browse/{browseId}",
        arguments = listOf(
            navArgument("browseId") {
                type = NavType.StringType
            }
        )
    ) {
        BrowseScreen(
            navController,
            scrollBehavior,
            it.arguments?.getString("browseId")
        )
    }
    composable(
        route = "search/{query}?autoplay={autoplay}&filter={filter}",
        arguments =
        listOf(
            navArgument("query") {
                type = NavType.StringType
            },
            navArgument("autoplay") {
                type = NavType.BoolType
                defaultValue = false
            },
            navArgument("filter") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
        enterTransition = {
            fadeIn(tween(PUSH_TRANSITION_DURATION))
        },
        exitTransition = {
            fadeOut(tween(PUSH_TRANSITION_DURATION))
        },
        popEnterTransition = {
            fadeIn(tween(PUSH_TRANSITION_DURATION))
        },
        popExitTransition = {
            fadeOut(tween(PUSH_TRANSITION_DURATION))
        },
    ) {
        OnlineSearchResult(navController)
    }
    composable(
        route = "album/{albumId}",
        arguments =
        listOf(
            navArgument("albumId") {
                type = NavType.StringType
            },
        ),
    ) {
        AlbumScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/songs",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistSongsScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/albums",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            }
        )
    ) {
        ArtistAlbumsScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/items?browseId={browseId}?params={params}",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) {
        ArtistItemsScreen(navController, scrollBehavior)
    }
    composable(
        route = "online_playlist/{playlistId}",
        arguments =
        listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        OnlinePlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "podcast/{podcastId}",
        arguments =
        listOf(
            navArgument("podcastId") {
                type = NavType.StringType
            },
        ),
    ) {
        OnlinePodcastScreen(navController, scrollBehavior)
    }
    composable(
        route = "local_playlist/{playlistId}",
        arguments =
        listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        LocalPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "auto_playlist/{playlist}",
        arguments =
        listOf(
            navArgument("playlist") {
                type = NavType.StringType
            },
        ),
    ) {
        AutoPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "cache_playlist/{playlist}",
        arguments =
            listOf(
                navArgument("playlist") {
                    type = NavType.StringType
            },
        ),
    ) {
        CachePlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "top_playlist/{top}",
        arguments =
        listOf(
            navArgument("top") {
                type = NavType.StringType
            },
        ),
    ) {
        TopPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "youtube_browse/{browseId}?params={params}&title={title}",
        arguments =
        listOf(
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
            navArgument("title") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            },
        ),
    ) {
        YouTubeBrowseScreen(navController)
    }
    composable("settings") {
        SettingsScreen(navController, scrollBehavior, latestVersionName)
    }
    composable("settings/account") {
        AccountSettings(
            navController = navController,
            onClose = { navController.navigateUp() },
            latestVersionName = latestVersionName,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        )
    }
    composable("wrapped") {
        WrappedScreen(navController)
    }
    composable("settings/appearance") {
        AppearanceSettings(navController, scrollBehavior)
    }
    composable("settings/content") {
        ContentSettings(navController, scrollBehavior)
    }
    composable("settings/content/po_token") {
        PoTokenScreen(navController)
    }
    composable("settings/content/romanization") {
        RomanizationSettings(navController, scrollBehavior)
    }
    composable("settings/player") {
        PlayerSettings(navController, scrollBehavior)
    }
    composable("settings/storage") {
        StorageSettings(navController, scrollBehavior)
    }
    composable("settings/privacy") {
        PrivacySettings(navController, scrollBehavior)
    }
    composable("settings/diagnostics") {
        DiagnosticsSettings(navController, scrollBehavior)
    }
    composable("settings/network_troubleshoot") {
        NetworkTroubleshootSettings(navController, scrollBehavior)
    }
    composable("settings/backup_restore") {
        BackupAndRestore(navController, scrollBehavior)
    }
    composable("settings/updater") {
        UpdaterScreen(navController, scrollBehavior)
    }
    composable("settings/about") {
        AboutScreen(navController, scrollBehavior)
    }
    composable("settings/supporter") {
        SupporterScreen(navController, scrollBehavior)
    }
    composable("settings/ai") {
        AiSettings(navController, scrollBehavior)
    }
    composable("listen_together") {
        ListenTogetherScreen(navController)
    }
    composable("login") {
        LoginScreen(navController)
    }
    composable(
        route = "video/{videoId}",
        arguments = listOf(
            navArgument("videoId") {
                type = NavType.StringType
            }
        )
    ) {
        VideoPlayerScreen(
            videoId = it.arguments?.getString("videoId") ?: "",
            navController = navController
        )
    }
    composable("ambient_mode") {
        AmbientModeScreen(navController)
    }
}
