package iad1tya.echo.music

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.datastore.preferences.core.edit
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.echo.innertube.YouTube
import com.echo.innertube.models.SongItem
import com.echo.innertube.models.WatchEndpoint
import iad1tya.echo.music.constants.AppBarHeight
import iad1tya.echo.music.constants.AppLanguageKey
import iad1tya.echo.music.constants.CheckForUpdatesKey
import iad1tya.echo.music.constants.LastLibSongSyncKey
import iad1tya.echo.music.constants.LastLikeSongSyncKey
import iad1tya.echo.music.constants.DarkModeKey
import iad1tya.echo.music.constants.DefaultOpenTabKey
import iad1tya.echo.music.constants.DisableScreenshotKey
import iad1tya.echo.music.constants.KeepScreenOn
import iad1tya.echo.music.constants.MaterialYouKey
import iad1tya.echo.music.constants.EnableHighRefreshRateKey
import iad1tya.echo.music.constants.FloatingToolbarHeight
import iad1tya.echo.music.constants.MiniPlayerHeight
import iad1tya.echo.music.constants.MiniPlayerBottomSpacing
import iad1tya.echo.music.constants.UpdateNotificationsEnabledKey
import iad1tya.echo.music.constants.NavigationBarAnimationSpec
import iad1tya.echo.music.constants.NavigationBarHeight
import iad1tya.echo.music.constants.OldNavbarStyleKey
import iad1tya.echo.music.constants.LiquidGlassEnabledKey
import iad1tya.echo.music.constants.LiquidGlassPerformanceKey
import iad1tya.echo.music.ui.component.bitchord.BottomFadeScrim
import iad1tya.echo.music.ui.component.bitchord.FloatingBarsTapGuard
import iad1tya.echo.music.ui.component.bitchord.GlassNavTab
import iad1tya.echo.music.ui.component.bitchord.LocalAppBackdrop
import iad1tya.echo.music.ui.component.bitchord.LocalLiquidGlassEnabled
import iad1tya.echo.music.ui.component.bitchord.LocalLiquidGlassPerformance
import iad1tya.echo.music.ui.component.bitchord.WavynGlassNavBar
import iad1tya.echo.music.ui.component.bitchord.backdrop.backdrops.layerBackdrop
import iad1tya.echo.music.ui.component.bitchord.backdrop.backdrops.rememberLayerBackdrop
import iad1tya.echo.music.ui.component.bitchord.floatingtabbar.rememberFloatingTabBarScrollConnection
import iad1tya.echo.music.ui.component.bitchord.isGlassSupported
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import iad1tya.echo.music.ui.icons.BitChordIcons
import iad1tya.echo.music.ui.icons.SfIcons
import androidx.compose.ui.input.nestedscroll.nestedScroll
import iad1tya.echo.music.constants.OnboardingCompletedKey
import iad1tya.echo.music.constants.PauseSearchHistoryKey
import iad1tya.echo.music.constants.SlimFloatingToolbarHeight
import iad1tya.echo.music.constants.SYSTEM_DEFAULT
import iad1tya.echo.music.constants.SearchSource
import iad1tya.echo.music.constants.SearchSourceKey
import iad1tya.echo.music.constants.SlimNavBarHeight
import iad1tya.echo.music.constants.SlimNavBarKey
import iad1tya.echo.music.constants.StopMusicOnTaskClearKey
import iad1tya.echo.music.constants.UseSystemFontKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.SearchHistory
import iad1tya.echo.music.extensions.toEnum
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.listentogether.ListenTogetherManager
import iad1tya.echo.music.constants.AppBackgroundStyle
import iad1tya.echo.music.constants.AppBackgroundStyleKey
import iad1tya.echo.music.playback.DownloadUtil
import iad1tya.echo.music.playback.MusicService
import iad1tya.echo.music.playback.MusicService.MusicBinder
import iad1tya.echo.music.playback.PlayerConnection
import iad1tya.echo.music.playback.queues.YouTubeQueue
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.ui.component.AccountSettingsDialog
import iad1tya.echo.music.ui.component.AnimatedMeshBackground
import iad1tya.echo.music.ui.component.AppNavigationBar
import iad1tya.echo.music.ui.component.BottomSheetMenu
import iad1tya.echo.music.ui.component.BottomSheetPage
import iad1tya.echo.music.ui.component.FloatingNavigationToolbar
import iad1tya.echo.music.ui.component.FluidSlidingNavigationBar
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.LocalBottomSheetPageState
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.component.TopSearch
import iad1tya.echo.music.ui.component.rememberBottomSheetState
import iad1tya.echo.music.ui.component.shimmer.ShimmerTheme
import iad1tya.echo.music.ui.menu.YouTubeSongMenu
import iad1tya.echo.music.ui.player.BottomSheetPlayer
import iad1tya.echo.music.ui.screens.Screens
import iad1tya.echo.music.ui.screens.navigationBuilder
import iad1tya.echo.music.ui.screens.onboarding.OnboardingScreen
import iad1tya.echo.music.ui.screens.search.LocalSearchScreen
import iad1tya.echo.music.ui.screens.search.OnlineSearchScreen
import iad1tya.echo.music.ui.screens.settings.DarkMode
import iad1tya.echo.music.ui.screens.settings.NavigationTab
import iad1tya.echo.music.ui.theme.ColorSaver
import iad1tya.echo.music.ui.theme.DefaultThemeColor
import iad1tya.echo.music.ui.theme.PlayerColorExtractor
import iad1tya.echo.music.ui.theme.WavynTheme
import iad1tya.echo.music.ui.theme.extractThemeColor
import iad1tya.echo.music.ui.utils.appBarScrollBehavior
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.ui.utils.resetHeightOffset
import iad1tya.echo.music.utils.SyncUtils
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.utils.reportException
import iad1tya.echo.music.utils.setAppLocale
import iad1tya.echo.music.viewmodels.HomeViewModel
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import kotlin.time.Duration.Companion.days


@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var listenTogetherManager: ListenTogetherManager

    private lateinit var navController: NavHostController
    private var pendingIntent: Intent? = null
    private var latestVersionName by mutableStateOf(BuildConfig.VERSION_NAME)

    private var playerConnection: PlayerConnection? = null
    private var playerConnectionSnapshot by mutableStateOf<PlayerConnection?>(null)

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                if (service is MusicBinder) {
                    try {
                        playerConnection =
                            PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                        playerConnectionSnapshot = playerConnection
                        listenTogetherManager.setPlayerConnection(playerConnection)
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Failed to create PlayerConnection", e)
                        lifecycleScope.launch {
                            delay(500)
                            try {
                                playerConnection =
                                    PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                                playerConnectionSnapshot = playerConnection
                                listenTogetherManager.setPlayerConnection(playerConnection)
                            } catch (retryError: Exception) {
                                Log.e("MainActivity", "Failed to create PlayerConnection on retry", retryError)
                            }
                        }
                    }
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                listenTogetherManager.setPlayerConnection(null)
            }
        }

    private var isServiceBound = false

    private fun safeUnbindService(source: String) {
        if (!isServiceBound) return
        try {
            unbindService(serviceConnection)
        } catch (e: IllegalArgumentException) {
            Log.w("MainActivity", "Service was not bound when unbinding in $source", e)
        } finally {
            isServiceBound = false
        }
    }

    override fun onStart() {
        super.onStart()
        // Runtime permissions are requested once in a single clean sequence after onboarding completes.
        try {
            startService(Intent(this, MusicService::class.java))
        } catch (e: Exception) {
             if (Build.VERSION.SDK_INT >= 31 && e.javaClass.name.contains("BackgroundServiceStartNotAllowedException")) {
                Log.e("MainActivity", "BackgroundServiceStartNotAllowedException caught", e)
             } else if (e is IllegalStateException) {
                 Log.e("MainActivity", "IllegalStateException caught in startService", e)
             } else {
                 throw e
             }
        }
        if (!isServiceBound) {
            bindService(
                Intent(this, MusicService::class.java),
                serviceConnection,
                Context.BIND_AUTO_CREATE
            )
            isServiceBound = true
        }
    }

    override fun onStop() {
        // Keep ListenTogetherManager attached while backgrounded so Party host/guest
        // playback sync continues when the screen locks or the user switches apps.
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        listenTogetherManager.setPlayerConnection(null)
        if (dataStore.get(
                StopMusicOnTaskClearKey,
                true
            ) && playerConnection?.isPlaying?.value == true && isFinishing
        ) {
            stopService(Intent(this, MusicService::class.java))
        }
        playerConnection?.dispose()
        playerConnection = null
        playerConnectionSnapshot = null
        safeUnbindService("onDestroy")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (::navController.isInitialized) {
            handleDeepLinkIntent(intent, navController)
        } else {
            pendingIntent = intent
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val locale = dataStore[AppLanguageKey]
                ?.takeUnless { it == SYSTEM_DEFAULT }
                ?.let { Locale.forLanguageTag(it) }
                ?: Locale.getDefault()
            setAppLocale(this, locale)
        }

        window.decorView.post {
            listenTogetherManager.initialize()
        }

        lifecycleScope.launch {
            dataStore.data
                .map { it[DisableScreenshotKey] ?: false }
                .distinctUntilChanged()
                .collectLatest {
                    if (it) {
                        window.setFlags(
                            WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE,
                        )
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
        }

        setContent {
            val playerConnection = playerConnectionSnapshot

            val checkForUpdates by rememberPreference(CheckForUpdatesKey, defaultValue = true)
            
            val onboardingCompletedState by remember(dataStore) {
                dataStore.data.map { it[OnboardingCompletedKey] ?: false }
            }.collectAsState(initial = null)

            // Request runtime permissions cleanly in one ordered sequence after onboarding finishes
            // (so system dialogs never collide or surprise users on the 2nd/3rd app launch).
            val permissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { _ -> }

            LaunchedEffect(onboardingCompletedState) {
                if (onboardingCompletedState != true) return@LaunchedEffect
                val permissionsToRequest = mutableListOf<String>()

                // 1. Notifications (Android 13+) — playback controls & offline download progress
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                // 2. Storage (Android 8–9 only; Android 10+ uses app-private scoped storage)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                }

                // 3. Bluetooth & Nearby Devices (optional Cast / headset routing)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                    if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.NEARBY_WIFI_DEVICES)
                    }
                }

                // 4. Location (only needed for Cast discovery on Android 12 and below)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }

                if (permissionsToRequest.isNotEmpty()) {
                    permissionsLauncher.launch(permissionsToRequest.toTypedArray())
                }
            }

            // Keep screen on while playing
            val keepScreenOn by rememberPreference(KeepScreenOn, defaultValue = false)
            val isPlaying by playerConnection?.isPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
            val currentMediaMetadata by playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
            DisposableEffect(keepScreenOn, isPlaying) {
                if (keepScreenOn && isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(checkForUpdates) {
                if (checkForUpdates) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val url = java.net.URL("https://api.github.com/repos/Mannyyy-15/Wavyn-Music/releases/latest")
                            val connection = url.openConnection() as java.net.HttpURLConnection
                            connection.requestMethod = "GET"
                            connection.setRequestProperty("Accept", "application/json")
                            connection.setRequestProperty("User-Agent", "Wavyn-Music-App")
                            connection.connectTimeout = 10000
                            connection.readTimeout = 10000
                            
                            val responseCode = connection.responseCode
                            if (responseCode == 200) {
                                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                                connection.disconnect()
                                
                                val json = org.json.JSONObject(responseText)
                                val tagName = json.getString("tag_name")
                                if (tagName.isNotEmpty()) {
                                    val version = tagName.removePrefix("v")
                                    withContext(Dispatchers.Main) {
                                        val isNewer = try {
                                            val currentParts = BuildConfig.VERSION_NAME.split(".").map { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: 0 }
                                            val latestParts = version.split(".").map { Regex("\\d+").find(it)?.value?.toIntOrNull() ?: 0 }
                                            val length = maxOf(currentParts.size, latestParts.size)
                                            var newer = false
                                            for (i in 0 until length) {
                                                val c = currentParts.getOrElse(i) { 0 }
                                                val l = latestParts.getOrElse(i) { 0 }
                                                if (l > c) { newer = true; break }
                                                if (l < c) { newer = false; break }
                                            }
                                            newer
                                        } catch (e: Exception) {
                                            false
                                        }
                                        if (isNewer) {
                                            latestVersionName = version
                                            showUpdateNotification(this@MainActivity, version)
                                        } else {
                                            latestVersionName = BuildConfig.VERSION_NAME
                                        }
                                    }
                                }
                            } else {
                                connection.disconnect()
                            }
                        }
                    }
                } else {
                    latestVersionName = BuildConfig.VERSION_NAME
                }
            }

            val enableMaterialYou by rememberPreference(MaterialYouKey, defaultValue = false)
            val themeSeedColorValue = DefaultThemeColor.toArgb()
            
            // Read dark mode preference
            val darkModePreference by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
            val useDarkTheme = when (darkModePreference) {
                DarkMode.ON -> true
                DarkMode.OFF -> false
                DarkMode.AUTO -> isSystemInDarkTheme()
            }

            LaunchedEffect(useDarkTheme) {
                setSystemBarAppearance(useDarkTheme)
            }

            val useSystemFont by rememberPreference(UseSystemFontKey, defaultValue = false)
            val pureBlack = false

            val enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, defaultValue = true)
            LaunchedEffect(enableHighRefreshRate) {
                val window = this@MainActivity.window
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val layoutParams = window.attributes
                    if (enableHighRefreshRate) {
                        layoutParams.preferredDisplayModeId = 0
                    } else {
                        val modes = window.windowManager.defaultDisplay.supportedModes
                        val mode60 = modes.firstOrNull { kotlin.math.abs(it.refreshRate - 60f) < 1f }
                            ?: modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
                        if (mode60 != null) {
                            layoutParams.preferredDisplayModeId = mode60.modeId
                        }
                    }
                    window.attributes = layoutParams
                } else {
                    val params = window.attributes
                    if (enableHighRefreshRate) {
                        params.preferredRefreshRate = 0f
                    } else {
                        params.preferredRefreshRate = 60f
                    }
                    window.attributes = params
                }
            }

            WavynTheme(
                darkTheme = useDarkTheme,
                pureBlack = false,
                themeColor = Color(themeSeedColorValue),
                isDynamicColor = enableMaterialYou,
                useSystemFont = useSystemFont,
            ) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize()
                ) {
                    val appBackgroundStyle by rememberEnumPreference(
                        AppBackgroundStyleKey,
                        defaultValue = AppBackgroundStyle.DYNAMIC_GLOW
                    )
                    AnimatedMeshBackground(
                        thumbnailUrl = currentMediaMetadata?.thumbnailUrl,
                        appBackgroundStyle = appBackgroundStyle,
                        pureBlack = pureBlack
                    )
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val focusManager = LocalFocusManager.current
                    val density = LocalDensity.current
                    val configuration = LocalConfiguration.current
                    val cutoutInsets = WindowInsets.displayCutout
                    val windowsInsets = WindowInsets.systemBars
                    val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
                    val bottomInsetDp = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

                    val navController = rememberNavController()

                    val homeViewModel: HomeViewModel = hiltViewModel()
                    val firebaseUser by iad1tya.echo.music.auth.WavynFirebaseAuthManager.currentUser.collectAsState()
                    val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
                    val isSpotifyLoggedIn by SpotifyAuthManager.isLoggedIn.collectAsState()
                    val currentSpotifyUser by SpotifyAuthManager.currentUser.collectAsState()
                    val activeAvatarUrl = remember(firebaseUser, isSpotifyLoggedIn, currentSpotifyUser, accountImageUrl) {
                        firebaseUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
                            ?: (if (isSpotifyLoggedIn) currentSpotifyUser?.avatarUrl?.takeIf { it.isNotBlank() } else null)
                            ?: accountImageUrl?.takeIf { it.isNotBlank() }
                    }
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val (previousTab, setPreviousTab) = rememberSaveable { mutableStateOf("home") }
                    var showErrorLogDialog by rememberSaveable { mutableStateOf(false) }

                    val navigationItems = remember { Screens.MainScreens }
                    val (slimNav) = rememberPreference(SlimNavBarKey, defaultValue = false)
                    val (oldNavbarStyle) = rememberPreference(OldNavbarStyleKey, defaultValue = false)
                    val (liquidGlassEnabled) = rememberPreference(LiquidGlassEnabledKey, defaultValue = true)
                    val (liquidGlassPerformance) = rememberPreference(LiquidGlassPerformanceKey, defaultValue = false)
                    val useNewMiniPlayerDesign = true
                    val tabBarScrollConnection = rememberFloatingTabBarScrollConnection()
                    val glassBackdropBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.background
                    val appBackdrop = rememberLayerBackdrop {
                        drawRect(glassBackdropBg)
                        drawContent()
                    }
                    val defaultOpenTab = remember {
                        dataStore[DefaultOpenTabKey].toEnum(defaultValue = NavigationTab.HOME)
                    }
                    val tabOpenedFromShortcut = remember {
                        when (intent?.action) {
                            ACTION_LIBRARY -> NavigationTab.LIBRARY
                            ACTION_SEARCH -> NavigationTab.SEARCH
                            else -> null
                        }
                    }

                    val topLevelScreens = remember {
                        listOf(
                            Screens.Home.route,
                            Screens.Search.route,
                            Screens.Library.route,
                            "settings",
                        )
                    }

                    // Define hierarchy for tabs to keep selection active
                    val libraryHierarchy = remember {
                        listOf(
                            Screens.Library.route,
                            "local_playlist/{playlistId}",
                            "online_playlist/{playlistId}",
                            "top_playlist/{top}",
                            "cache_playlist/{playlist}",
                            "auto_playlist/{playlist}",
                            "artist/{artistId}",
                            "artist/{artistId}/songs",
                            "artist/{artistId}/albums",
                            "artist/{artistId}/items",
                            "album/{albumId}",
                            "browse/{browseId}",
                            "youtube_browse/{browseId}?params={params}"
                        )
                    }

                    val homeHierarchy = remember {
                        listOf(
                            Screens.Home.route,
                            "new_release",
                            "charts_screen",
                            "mood_and_genres",
                            "history",
                            "stats"
                        )
                    }

                    val (query, onQueryChange) =
                        rememberSaveable(stateSaver = TextFieldValue.Saver) {
                            mutableStateOf(TextFieldValue())
                        }

                    var active by rememberSaveable {
                        mutableStateOf(false)
                    }

                    val onActiveChange: (Boolean) -> Unit = { newActive ->
                        active = newActive
                        if (!newActive) {
                            focusManager.clearFocus()
                            if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                                onQueryChange(TextFieldValue())
                            }
                        }
                    }

                    var searchSource by rememberEnumPreference(SearchSourceKey, SearchSource.ONLINE)

                    val searchBarFocusRequester = remember { FocusRequester() }

                    val onSearch: (String) -> Unit = remember {
                        { searchQuery ->
                            if (searchQuery.isNotEmpty()) {
                                onActiveChange(false)
                                // Navigate to search results and pop Search tab from back stack
                                navController.navigate("search/${android.net.Uri.encode(searchQuery)}") {
                                    popUpTo(Screens.Home.route)
                                }

                                if (dataStore[PauseSearchHistoryKey] != true) {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        database.query {
                                            insert(SearchHistory(query = searchQuery))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    var openSearchImmediately: Boolean by remember {
                        mutableStateOf(intent?.action == ACTION_SEARCH)
                    }

                    val inSearchScreen = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route?.startsWith("search/") == true
                    }
                    
                    val isAmbientMode = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route == "ambient_mode"
                    }

                    val isPartyTab = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route == Screens.Party.route
                    }
                    
                    val isWrappedScreen = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route == "wrapped"
                    }

                    val isSettingsScreen = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route?.startsWith("settings") == true
                    }

                    val isListenTogetherScreen = remember(navBackStackEntry) {
                        navBackStackEntry?.destination?.route == "listen_together"
                    }

                    val isLoginScreen = remember(navBackStackEntry) {
                        val route = navBackStackEntry?.destination?.route.orEmpty()
                        route == "login" || route == "spotify_login"
                    }

                    val shouldShowSearchBar = remember(active, navBackStackEntry, isPartyTab) {
                        !isPartyTab && (
                            active ||
                                navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                                inSearchScreen
                        )
                    }

                    val shouldShowNavigationBar = remember(
                        navBackStackEntry,
                        active,
                        isAmbientMode,
                        isWrappedScreen,
                        isSettingsScreen,
                        isListenTogetherScreen,
                        isLoginScreen,
                    ) {
                        !isAmbientMode &&
                            !isWrappedScreen &&
                            !isSettingsScreen &&
                            !isListenTogetherScreen &&
                            !isLoginScreen
                    }

                    val shouldShowMiniPlayer = remember(
                        isAmbientMode,
                        isWrappedScreen,
                        isSettingsScreen,
                        isListenTogetherScreen,
                        isLoginScreen,
                    ) {
                        !isAmbientMode &&
                            !isWrappedScreen &&
                            !isSettingsScreen &&
                            !isListenTogetherScreen &&
                            !isLoginScreen
                    }

                    val isLandscape = remember(configuration) {
                        configuration.screenWidthDp > configuration.screenHeightDp
                    }
                    val showRail = isLandscape &&
                        !inSearchScreen &&
                        !isAmbientMode &&
                        !isSettingsScreen &&
                        !isListenTogetherScreen
                    val useBitChordGlassBar = liquidGlassEnabled && isGlassSupported() && !oldNavbarStyle && !showRail
                    val floatingBarsBottomPadding = 0.dp
                    val navVisibleHeight = if (slimNav) 64.dp else 74.dp

                    val targetNavBarHeight = navVisibleHeight

                    val navigationBarHeight by animateDpAsState(
                        targetValue = if (shouldShowNavigationBar && !showRail) targetNavBarHeight else 0.dp,
                        animationSpec = NavigationBarAnimationSpec,
                        label = "",
                    )

                    val playerBottomSheetState =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound =
                                if (useBitChordGlassBar) {
                                    // Glass navbar hosts the docked now-playing controls itself;
                                    // collapse the sheet to 0.dp so no invisible hitbox covers the bar.
                                    0.dp
                                } else {
                                    bottomInset +
                                        (if (!showRail && shouldShowNavigationBar) (navVisibleHeight + MiniPlayerBottomSpacing) else 0.dp) +
                                        (if (shouldShowMiniPlayer) MiniPlayerHeight else 0.dp)
                                },
                            expandedBound = maxHeight,
                        )

                    val recordGlassBackdrop by remember(
                        useBitChordGlassBar,
                        isAmbientMode,
                        isWrappedScreen,
                        isSettingsScreen,
                        isListenTogetherScreen,
                        playerBottomSheetState,
                    ) {
                        derivedStateOf {
                            useBitChordGlassBar &&
                                !isAmbientMode &&
                                !isWrappedScreen &&
                                !isSettingsScreen &&
                                !isListenTogetherScreen &&
                                navigationBarHeight > 0.dp &&
                                playerBottomSheetState.progress < 0.99f
                        }
                    }

                    val getNavPadding: () -> Dp = remember(shouldShowNavigationBar, showRail, navVisibleHeight) {
                        {
                            if (shouldShowNavigationBar && !showRail) {
                                navVisibleHeight
                            } else {
                                0.dp
                            }
                        }
                    }

                    val usesTopBarInset = remember(
                        navBackStackEntry,
                        isAmbientMode,
                        isWrappedScreen,
                        isLoginScreen,
                    ) {
                        val route = navBackStackEntry?.destination?.route.orEmpty()
                        route != Screens.Search.route &&
                            route != Screens.Party.route &&
                            !route.startsWith("youtube_browse/") &&
                            !isAmbientMode &&
                            !isWrappedScreen &&
                            !isLoginScreen
                    }

                    val playerAwareWindowInsets = remember(
                        bottomInset,
                        shouldShowNavigationBar,
                        usesTopBarInset,
                        useBitChordGlassBar,
                        currentMediaMetadata != null,
                        playerBottomSheetState.isDismissed,
                        showRail,
                        shouldShowMiniPlayer,
                        navVisibleHeight,
                    ) {
                        var bottom = bottomInset
                        if (shouldShowNavigationBar && !showRail) {
                            bottom += navVisibleHeight
                        }
                        val showMiniPlayerInset =
                            shouldShowMiniPlayer &&
                                (if (useBitChordGlassBar) currentMediaMetadata != null else !playerBottomSheetState.isDismissed)
                        if (showMiniPlayerInset) {
                            bottom += MiniPlayerHeight + MiniPlayerBottomSpacing
                        }
                        windowsInsets
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                            .add(WindowInsets(top = if (usesTopBarInset) AppBarHeight else 0.dp, bottom = bottom))
                    }

                    appBarScrollBehavior(
                        canScroll = {
                            !inSearchScreen &&
                                    (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                        }
                    )

                    val searchBarScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                !inSearchScreen &&
                                        (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                            },
                        )
                    val topAppBarScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                !inSearchScreen &&
                                        (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                            },
                        )

                    // Navigation tracking
                    LaunchedEffect(navBackStackEntry) {
                        if (inSearchScreen) {
                            val searchQuery =
                                withContext(Dispatchers.IO) {
                                    if (navBackStackEntry
                                            ?.arguments
                                            ?.getString(
                                                "query",
                                            )!!
                                            .contains(
                                                "%",
                                            )
                                    ) {
                                        navBackStackEntry?.arguments?.getString(
                                            "query",
                                        )!!
                                    } else {
                                        URLDecoder.decode(
                                            navBackStackEntry?.arguments?.getString("query")!!,
                                            "UTF-8"
                                        )
                                    }
                                }
                            onQueryChange(
                                TextFieldValue(
                                    searchQuery,
                                    TextRange(searchQuery.length)
                                )
                            )
                        } else if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                            onQueryChange(TextFieldValue())
                        }

                        // Reset scroll behavior for main navigation items
                        if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                            if (navigationItems.fastAny { it.route == previousTab }) {
                                searchBarScrollBehavior.state.resetHeightOffset()
                            }
                        }

                        searchBarScrollBehavior.state.resetHeightOffset()
                        topAppBarScrollBehavior.state.resetHeightOffset()

                        // Track previous tab for animations
                        navController.currentBackStackEntry?.destination?.route?.let {
                            setPreviousTab(it)
                        }
                    }

                    LaunchedEffect(active) {
                        if (active) {
                            searchBarScrollBehavior.state.resetHeightOffset()
                            topAppBarScrollBehavior.state.resetHeightOffset()
                        }
                    }

                    LaunchedEffect(playerConnection) {
                        val player = playerConnection?.player ?: return@LaunchedEffect
                        if (player.currentMediaItem == null) {
                            if (!playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.dismiss()
                            }
                        } else {
                            if (playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.collapseSoft()
                            }
                        }
                    }

                    DisposableEffect(playerConnection, playerBottomSheetState) {
                        val player =
                            playerConnection?.player ?: return@DisposableEffect onDispose { }
                        val listener =
                            object : Player.Listener {
                                override fun onMediaItemTransition(
                                    mediaItem: MediaItem?,
                                    reason: Int,
                                ) {
                                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                                        mediaItem != null &&
                                        playerBottomSheetState.isDismissed
                                    ) {
                                        playerBottomSheetState.collapseSoft()
                                    }
                                }
                            }
                        player.addListener(listener)
                        onDispose {
                            player.removeListener(listener)
                        }
                    }

                    var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

                    LaunchedEffect(navBackStackEntry) {
                        shouldShowTopBar =
                            !active && navBackStackEntry?.destination?.route in topLevelScreens && navBackStackEntry?.destination?.route != "settings" && navBackStackEntry?.destination?.route != Screens.Search.route
                    }

                    val coroutineScope = rememberCoroutineScope()
                    var sharedSong: SongItem? by remember {
                        mutableStateOf(null)
                    }

                    LaunchedEffect(Unit) {
                        if (pendingIntent != null) {
                            handleDeepLinkIntent(pendingIntent!!, navController)
                            pendingIntent = null
                        } else {
                            handleDeepLinkIntent(intent, navController)
                        }
                    }

                    DisposableEffect(Unit) {
                        val listener = Consumer<Intent> { intent ->
                            handleDeepLinkIntent(intent, navController)
                        }

                        addOnNewIntentListener(listener)
                        onDispose { removeOnNewIntentListener(listener) }
                    }

                    val currentTitleRes = remember(navBackStackEntry) {
                        when (navBackStackEntry?.destination?.route) {
                            Screens.Home.route -> R.string.home
                            Screens.Search.route -> R.string.search
                            Screens.Library.route -> R.string.filter_library
                            else -> null
                        }
                    }

                    val baseBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
                    val insetBg = if (playerBottomSheetState.progress > 0f) Color.Transparent else baseBg

                    fun navigateToTopLevel(route: String) {
                        val currentRoute = navController.currentDestination?.route
                        if (currentRoute == route) return
                        if (route == Screens.Home.route) {
                            val popped = navController.popBackStack(Screens.Home.route, inclusive = false)
                            if (!popped) {
                                navController.navigate(Screens.Home.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            }
                        } else {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                    inclusive = false
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    // Handle back press on search screens - navigate to home instead of closing app
                    val isOnSearchTab = navBackStackEntry?.destination?.route == Screens.Search.route
                    val isOnSearchResults = navBackStackEntry?.destination?.route?.startsWith("search/") == true
                    BackHandler(enabled = !active && (isOnSearchTab || isOnSearchResults)) {
                        navigateToTopLevel(Screens.Home.route)
                    }

                    // Handle back press on Library tab - always return to Home instead of exiting app
                    val isOnLibraryTab = navBackStackEntry?.destination?.route == Screens.Library.route
                    BackHandler(enabled = isOnLibraryTab) {
                        navigateToTopLevel(Screens.Home.route)
                    }

                    // The Party tab has its own top bar, so close the main search bar when it opens.
                    LaunchedEffect(isPartyTab) {
                        if (isPartyTab && active) {
                            onActiveChange(false)
                        }
                    }

                    // Handle back press on the Party tab - navigate to home instead of closing the app
                    BackHandler(enabled = isPartyTab) {
                        navigateToTopLevel(Screens.Home.route)
                    }

                    CompositionLocalProvider(
                        LocalDatabase provides database,
                        LocalContentColor provides if (pureBlack) Color.White else contentColorFor(MaterialTheme.colorScheme.surface),
                        LocalPlayerConnection provides playerConnection,
                        LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
                        LocalDownloadUtil provides downloadUtil,
                        LocalShimmerTheme provides ShimmerTheme,
                        LocalSyncUtils provides syncUtils,
                    ) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentColor = if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurface,
                            topBar = {
                                AnimatedVisibility(
                                    visible = shouldShowTopBar,
                                    enter = slideInHorizontally(
                                        initialOffsetX = { -it / 4 },
                                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                                    ) + fadeIn(animationSpec = tween(durationMillis = 200, easing = LinearEasing)),
                                    exit = slideOutHorizontally(
                                        targetOffsetX = { -it / 4 },
                                        animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
                                    ) + fadeOut(animationSpec = tween(durationMillis = 150, easing = LinearEasing))
                                ) {
                                    Box {
                                        Row(modifier = Modifier.zIndex(11f)) {
                                            TopAppBar(
                                                title = {
                                                     if (navBackStackEntry?.destination?.route == Screens.Home.route) {
                                                         Row(
                                                             verticalAlignment = Alignment.CenterVertically,
                                                             horizontalArrangement = Arrangement.spacedBy((-14).dp)
                                                         ) {
                                                             Icon(
                                                                 painter = painterResource(R.drawable.wavyn_logo_white),
                                                                 contentDescription = "Wavyn Logo",
                                                                 tint = MaterialTheme.colorScheme.onSurface,
                                                                 modifier = Modifier.size(65.dp)
                                                             )
                                                             Text(
                                                                 text = "avyn",
                                                                 style = MaterialTheme.typography.titleLarge.copy(
                                                                     fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                                                                     fontWeight = FontWeight.Bold,
                                                                     fontSize = 26.sp,
                                                                     letterSpacing = 0.sp
                                                                 ),
                                                                 color = MaterialTheme.colorScheme.onSurface
                                                             )
                                                         }
                                                     } else {
                                                        Text(
                                                            text = currentTitleRes?.let { stringResource(it) } ?: "",
                                                            style = MaterialTheme.typography.titleLarge.copy(
                                                                fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = MaterialTheme.typography.titleLarge.fontSize
                                                            ),
                                                        )
                                                    }
                                                },
                                                actions = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        modifier = Modifier.padding(end = 8.dp)
                                                    ) {
                                                        // Notification Button
                                                        Box(
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                                .clickable {
                                                                    navController.navigate("settings/updater")
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            BadgedBox(
                                                                badge = {
                                                                    if (latestVersionName != BuildConfig.VERSION_NAME) {
                                                                        Badge(
                                                                            containerColor = MaterialTheme.colorScheme.error,
                                                                            modifier = Modifier.size(8.dp)
                                                                        )
                                                                    }
                                                                }
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(R.drawable.notification),
                                                                    contentDescription = "Notifications",
                                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                                    modifier = Modifier.size(20.dp)
                                                                )
                                                            }
                                                        }

                                                        // Account Avatar Button
                                                        Box(
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clip(CircleShape)
                                                                .border(
                                                                    width = 2.dp,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    shape = CircleShape
                                                                )
                                                                .clickable {
                                                                    navController.navigate("settings")
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (activeAvatarUrl != null) {
                                                                AsyncImage(
                                                                    model = activeAvatarUrl,
                                                                    contentDescription = stringResource(R.string.account),
                                                                    contentScale = ContentScale.Crop,
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .clip(CircleShape)
                                                                )
                                                            } else {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(
                                                                        painter = painterResource(R.drawable.account),
                                                                        contentDescription = stringResource(R.string.account),
                                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                                        modifier = Modifier.size(20.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                scrollBehavior = searchBarScrollBehavior,
                                                colors = TopAppBarDefaults.topAppBarColors(
                                                    containerColor = Color.Transparent,
                                                    scrolledContainerColor = Color.Transparent,
                                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.windowInsetsPadding(
                                                    if (showRail) {
                                                        WindowInsets(left = NavigationBarHeight)
                                                            .add(cutoutInsets.only(WindowInsetsSides.Start))
                                                    } else {
                                                        cutoutInsets.only(WindowInsetsSides.Start + WindowInsetsSides.End)
                                                    }
                                                )
                                            )
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = active || inSearchScreen,
                                    enter = fadeIn(tween(150)),
                                    exit = fadeOut(tween(100))
                                ) {
                                    TopSearch(
                                        query = query,
                                        onQueryChange = onQueryChange,
                                        onSearch = onSearch,
                                        active = active,
                                        onActiveChange = onActiveChange,
                                        placeholder = {
                                            Text(
                                                text = stringResource(
                                                    when (searchSource) {
                                                        SearchSource.LOCAL -> R.string.search_library
                                                        SearchSource.ONLINE -> R.string.search_yt_music
                                                    }
                                                ),
                                            )
                                        },
                                        leadingIcon = {
                                            IconButton(
                                                onClick = {
                                                    when {
                                                        active -> {
                                                            onActiveChange(false)
                                                        }
                                                        inSearchScreen -> {
                                                            navController.navigateUp()
                                                        }
                                                        !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } -> {
                                                            navController.navigateUp()
                                                        }

                                                        else -> onActiveChange(true)
                                                    }
                                                },
                                                onLongClick = {
                                                    when {
                                                        active -> {}
                                                        !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } -> {
                                                            navController.backToMain()
                                                        }
                                                        else -> {}
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    painterResource(
                                                        if (active ||
                                                            !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }
                                                        ) {
                                                            R.drawable.arrow_back
                                                        } else {
                                                            R.drawable.search
                                                        },
                                                    ),
                                                    contentDescription = null,
                                                )
                                            }
                                        },
                                        trailingIcon = {
                                            Row {
                                                if (active) {
                                                    if (query.text.isNotEmpty()) {
                                                        IconButton(
                                                            onClick = {
                                                                onQueryChange(
                                                                    TextFieldValue(
                                                                        ""
                                                                    )
                                                               )
                                                            },
                                                        ) {
                                                            Icon(
                                                                painter = painterResource(R.drawable.close),
                                                                contentDescription = null,
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            searchSource =
                                                                if (searchSource == SearchSource.ONLINE) SearchSource.LOCAL else SearchSource.ONLINE
                                                        },
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(
                                                                when (searchSource) {
                                                                    SearchSource.LOCAL -> R.drawable.library_music
                                                                    SearchSource.ONLINE -> R.drawable.language
                                                                },
                                                            ),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        focusRequester = searchBarFocusRequester,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .windowInsetsPadding(
                                                if (showRail) {
                                                    WindowInsets(left = NavigationBarHeight)
                                                } else {
                                                    WindowInsets(0.dp)
                                                }
                                            ),
                                        colors = if (pureBlack && active) {
                                            SearchBarDefaults.colors(
                                                containerColor = Color.Black,
                                                dividerColor = Color.DarkGray,
                                                inputFieldColors = TextFieldDefaults.colors(
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.Gray,
                                                    focusedContainerColor = Color.Transparent,
                                                    unfocusedContainerColor = Color.Transparent,
                                                    cursorColor = Color.White,
                                                    focusedIndicatorColor = Color.Transparent,
                                                    unfocusedIndicatorColor = Color.Transparent,
                                                )
                                            )
                                        } else {
                                            SearchBarDefaults.colors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                            )
                                        }
                                    ) {
                                        // Disable crossfade transitions as requested
                                        Crossfade(
                                            targetState = searchSource,
                                            label = "",
                                            animationSpec = tween(150, easing = FastOutSlowInEasing),
                                            modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    bottom = if (
                                                        shouldShowMiniPlayer &&
                                                        (if (useBitChordGlassBar) currentMediaMetadata != null else !playerBottomSheetState.isDismissed)
                                                    ) {
                                                        MiniPlayerHeight
                                                    } else {
                                                        0.dp
                                                    }
                                                )
                                                .navigationBarsPadding(),
                                        ) { searchSource ->
                                            when (searchSource) {
                                                SearchSource.LOCAL ->
                                                    LocalSearchScreen(
                                                        query = query.text,
                                                        navController = navController,
                                                        onDismiss = { onActiveChange(false) },
                                                        pureBlack = pureBlack,
                                                    )

                                                SearchSource.ONLINE ->
                                                    OnlineSearchScreen(
                                                        query = query.text,
                                                        onQueryChange = onQueryChange,
                                                        navController = navController,
                                                        onSearch = { searchQuery ->
                                                            navController.navigate(
                                                                "search/${URLEncoder.encode(searchQuery, "UTF-8")}"
                                                            ) {
                                                                popUpTo(Screens.Home.route)
                                                            }
                                                            if (dataStore[PauseSearchHistoryKey] != true) {
                                                                lifecycleScope.launch(Dispatchers.IO) {
                                                                    database.query {
                                                                        insert(SearchHistory(query = searchQuery))
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onDismiss = { onActiveChange(false) },
                                                        pureBlack = pureBlack
                                                    )
                                            }
                                        }
                                    }
                                }
                            },
                            bottomBar = {
                                if (!isAmbientMode && !isWrappedScreen && !isSettingsScreen && !isListenTogetherScreen) {
                                    if (!showRail) {
                                        Box {
                                            BottomSheetPlayer(
                                                state = playerBottomSheetState,
                                                navController = navController,
                                                pureBlack = pureBlack,
                                                showMiniPlayer = !useBitChordGlassBar,
                                            )
                                            val navSlideDistance = bottomInset + navVisibleHeight
                                            if (useBitChordGlassBar) {
                                                val glassMediaMetadata = playerConnection?.mediaMetadata?.collectAsState()?.value
                                                val glassIsPlaying = playerConnection?.isPlaying?.collectAsState()?.value == true
                                                val glassPlaybackState = playerConnection?.playbackState?.collectAsState()?.value
                                                val glassIsLoading = glassPlaybackState == Player.STATE_BUFFERING
                                                // BitChord order: Search last so it becomes the standalone right circle when folded inline
                                                val glassTabs = remember {
                                                    listOf(
                                                        GlassNavTab("Home", BitChordIcons.Home, Screens.Home.route),
                                                        GlassNavTab("Party", Icons.Rounded.Groups, Screens.Party.route),
                                                        GlassNavTab("Library", BitChordIcons.TabLibrary, Screens.Library.route),
                                                        GlassNavTab("Search", BitChordIcons.TabSearch, Screens.Search.route),
                                                    )
                                                }
                                                val currentRoute = navBackStackEntry?.destination?.route.orEmpty()
                                                val selectedGlassIndex = remember(currentRoute, glassTabs) {
                                                    when {
                                                        currentRoute.startsWith(Screens.Search.route) -> 3
                                                        libraryHierarchy.any {
                                                            if (it.contains("/{")) currentRoute.startsWith(it.substringBefore("/{"))
                                                            else currentRoute == it
                                                        } -> 2
                                                        currentRoute == Screens.Party.route -> 1
                                                        else -> 0
                                                    }
                                                }
                                                val floatingBarsHeight = remember { mutableIntStateOf(0) }
                                                val playerProgress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                                                if (navigationBarHeight > 0.dp && playerProgress < 0.99f) {
                                                    CompositionLocalProvider(
                                                        LocalLiquidGlassEnabled provides true,
                                                        LocalAppBackdrop provides appBackdrop,
                                                        LocalLiquidGlassPerformance provides liquidGlassPerformance,
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomCenter)
                                                                .fillMaxWidth()
                                                                .graphicsLayer {
                                                                    alpha = (1f - playerProgress * 1.4f).coerceIn(0f, 1f)
                                                                    translationY = playerProgress * size.height * 0.6f
                                                                },
                                                        ) {
                                                            BottomFadeScrim(
                                                                withMiniPlayer = glassMediaMetadata != null,
                                                                pageColor = glassBackdropBg,
                                                                modifier = Modifier.align(Alignment.BottomCenter),
                                                            )
                                                            if (playerProgress < 0.05f) {
                                                                FloatingBarsTapGuard(
                                                                    barsHeight = { floatingBarsHeight.intValue },
                                                                    modifier = Modifier.align(Alignment.BottomCenter),
                                                                )
                                                            }
                                                            WavynGlassNavBar(
                                                                tabs = glassTabs,
                                                                selectedIndex = selectedGlassIndex,
                                                                onTabSelected = { idx ->
                                                                    val route = glassTabs[idx].route
                                                                    if (currentRoute == Screens.Search.route && route != Screens.Search.route) {
                                                                        onActiveChange(false)
                                                                    }
                                                                    navigateToTopLevel(route)
                                                                },
                                                                onActiveTabTap = {
                                                                    navController.currentBackStackEntry?.savedStateHandle?.set("scrollToTop", true)
                                                                    coroutineScope.launch {
                                                                        searchBarScrollBehavior.state.resetHeightOffset()
                                                                    }
                                                                },
                                                                scrollConnection = tabBarScrollConnection,
                                                                mediaMetadata = glassMediaMetadata,
                                                                isPlaying = glassIsPlaying,
                                                                isLoading = glassIsLoading,
                                                                onPlayPause = {
                                                                    playerConnection?.player?.let { p ->
                                                                        if (p.isPlaying) p.pause() else p.play()
                                                                    }
                                                                },
                                                                onNext = { playerConnection?.seekToNext() },
                                                                onPrevious = { playerConnection?.seekToPrevious() },
                                                                onExpand = { playerBottomSheetState.expandSoft() },
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomCenter)
                                                                    .widthIn(max = 520.dp)
                                                                    .onSizeChanged { floatingBarsHeight.intValue = it.height },
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                            Box(
                                                modifier = Modifier
                                                    .background(insetBg)
                                                    .fillMaxWidth()
                                                    .align(Alignment.BottomCenter)
                                                    .height(bottomInsetDp)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .height(navSlideDistance)
                                                    .offset {
                                                        if (navigationBarHeight == 0.dp) {
                                                            IntOffset(
                                                                x = 0,
                                                                y = navSlideDistance.roundToPx(),
                                                            )
                                                        } else {
                                                            val slideOffset =
                                                                navSlideDistance *
                                                                        playerBottomSheetState.progress.coerceIn(
                                                                            0f,
                                                                            1f,
                                                                        )
                                                            val hideOffset =
                                                                navSlideDistance *
                                                                        (1 - navigationBarHeight.coerceAtMost(navVisibleHeight) / navVisibleHeight)
                                                            IntOffset(
                                                                x = 0,
                                                                y = (slideOffset + hideOffset).roundToPx(),
                                                            )
                                                        }
                                                    }
                                            ) {
                                                val isNavItemSelected: (Screens) -> Boolean = { screen ->
                                                    when (screen) {
                                                        Screens.Library -> navBackStackEntry?.destination?.route?.let { route ->
                                                            libraryHierarchy.any {
                                                                if (it.contains("/{"))
                                                                    route.startsWith(it.substringBefore("/{"))
                                                                else
                                                                    route == it
                                                            }
                                                        } == true
                                                        Screens.Home -> navBackStackEntry?.destination?.route?.let { route ->
                                                            homeHierarchy.any {
                                                                if (it.contains("/{"))
                                                                    route.startsWith(it.substringBefore("/{"))
                                                                else
                                                                    route == it
                                                            }
                                                        } == true
                                                        else -> navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true
                                                    }
                                                }

                                                val onNavItemClick: (Screens, Boolean) -> Unit = { screen, isSelected ->
                                                    if (isSelected) {
                                                        val currentRoute = navBackStackEntry?.destination?.route
                                                        if (currentRoute != screen.route) {
                                                            navController.popBackStack(screen.route, false)
                                                        } else {
                                                            navController.currentBackStackEntry?.savedStateHandle?.set(
                                                                "scrollToTop",
                                                                true
                                                            )
                                                            coroutineScope.launch {
                                                                searchBarScrollBehavior.state.resetHeightOffset()
                                                            }
                                                        }
                                                    } else {
                                                        if (navBackStackEntry?.destination?.route == Screens.Search.route && screen.route != Screens.Search.route) {
                                                            onActiveChange(false)
                                                        }
                                                        navigateToTopLevel(screen.route)
                                                    }
                                                }

                                                if (oldNavbarStyle) {
                                                    AppNavigationBar(
                                                        navigationItems = navigationItems,
                                                        slimNav = slimNav,
                                                        pureBlack = pureBlack,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .fillMaxWidth()
                                                            .height(navSlideDistance),
                                                        isSelected = isNavItemSelected,
                                                        onItemClick = onNavItemClick,
                                                        onItemLongClick = { screen ->
                                                            if (screen == Screens.Home) {
                                                                showErrorLogDialog = true
                                                            }
                                                        },
                                                    )
                                                } else {
                                                    FluidSlidingNavigationBar(
                                                        items = navigationItems,
                                                        currentRoute = navBackStackEntry?.destination?.route ?: "",
                                                        pureBlack = pureBlack,
                                                        slim = slimNav,
                                                        bottomInsetDp = bottomInset,
                                                        isSelected = isNavItemSelected,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .fillMaxWidth()
                                                            .height(navSlideDistance),
                                                        onTabSelected = { screen ->
                                                            onNavItemClick(screen, isNavItemSelected(screen))
                                                        },
                                                        onTabLongClick = { screen ->
                                                            if (screen == Screens.Home) {
                                                                showErrorLogDialog = true
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                            }
                                        }
                                    } else {
                                        BottomSheetPlayer(
                                            state = playerBottomSheetState,
                                            navController = navController,
                                            pureBlack = pureBlack
                                        )

                                        Box(
                                            modifier = Modifier
                                                .background(insetBg)
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .height(bottomInsetDp)
                                        )
                                    }
                                }
                            },

                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Transparent)
                        ) {
                            Row(Modifier.fillMaxSize()) {
                                if (showRail) {
                                    NavigationRail(
                                        containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
                                    ) {
                                        Spacer(modifier = Modifier.weight(1f))

                                        navigationItems.fastForEach { screen ->
                                            val isSelected = when (screen) {
                                                Screens.Library -> navBackStackEntry?.destination?.route?.let { route ->
                                                    libraryHierarchy.any { 
                                                        if (it.contains("/{")) 
                                                            route.startsWith(it.substringBefore("/{")) 
                                                        else 
                                                            route == it 
                                                    }
                                                } == true
                                                Screens.Home -> navBackStackEntry?.destination?.route?.let { route ->
                                                    homeHierarchy.any { 
                                                        if (it.contains("/{")) 
                                                            route.startsWith(it.substringBefore("/{")) 
                                                        else 
                                                            route == it 
                                                    }
                                                } == true
                                                else -> navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true
                                            }
                                            NavigationRailItem(
                                                selected = isSelected,
                                                onClick = {
                                                    if (isSelected) {
                                                                    // If already on the start destination of the tab, scroll to top
                                                                    // Otherwise, pop back to the start destination
                                                                    val currentRoute = navBackStackEntry?.destination?.route
                                                                    if (currentRoute != screen.route) {
                                                                        navController.popBackStack(screen.route, false)
                                                                    } else {
                                                                        navController.currentBackStackEntry?.savedStateHandle?.set(
                                                                            "scrollToTop",
                                                                            true
                                                                        )
                                                                        coroutineScope.launch {
                                                                            searchBarScrollBehavior.state.resetHeightOffset()
                                                                        }
                                                                    }
                                                    } else {
                                                        // Close search bar when navigating away from search
                                                        if (navBackStackEntry?.destination?.route == Screens.Search.route && screen.route != Screens.Search.route) {
                                                            onActiveChange(false)
                                                        }
                                                        // Navigate to the screen
                                                        navigateToTopLevel(screen.route)
                                                    }
                                                },
                                                icon = {
                                                    Icon(
                                                        painter = painterResource(
                                                            id = if (isSelected) screen.iconIdActive else screen.iconIdInactive
                                                        ),
                                                        contentDescription = null,
                                                    )
                                                },
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .nestedScroll(tabBarScrollConnection)
                                        .then(
                                            if (recordGlassBackdrop) Modifier.layerBackdrop(appBackdrop)
                                            else Modifier
                                        )
                                ) {
                                    // NavHost with smooth animations
                                    NavHost(
                                        navController = navController,
                                        startDestination = when (tabOpenedFromShortcut ?: defaultOpenTab) {
                                            NavigationTab.HOME -> Screens.Home
                                            NavigationTab.LIBRARY -> Screens.Library
                                            NavigationTab.PARTY -> Screens.Party
                                            else -> Screens.Home
                                        }.route,
                                        enterTransition = {
                                            if (targetState.destination.route == "ambient_mode") {
                                                fadeIn(animationSpec = tween(400, easing = LinearEasing))
                                            } else {
                                                val isTabSwap =
                                                    navigationItems.any { it.route == initialState.destination.route } &&
                                                        navigationItems.any { it.route == targetState.destination.route }
                                                if (isTabSwap) EnterTransition.None else fadeIn(tween(180))
                                            }
                                        },
                                        // Exit Transition
                                        exitTransition = {
                                            if (initialState.destination.route == "ambient_mode") {
                                                fadeOut(animationSpec = tween(400, easing = LinearEasing))
                                            } else {
                                                val isTabSwap =
                                                    navigationItems.any { it.route == initialState.destination.route } &&
                                                        navigationItems.any { it.route == targetState.destination.route }
                                                if (isTabSwap) ExitTransition.None else fadeOut(tween(180))
                                            }
                                        },
                                        // Pop Enter Transition
                                        popEnterTransition = {
                                            if (targetState.destination.route == "ambient_mode") {
                                                fadeIn(animationSpec = tween(400, easing = LinearEasing))
                                            } else {
                                                val isTabSwap =
                                                    navigationItems.any { it.route == initialState.destination.route } &&
                                                        navigationItems.any { it.route == targetState.destination.route }
                                                if (isTabSwap) EnterTransition.None else fadeIn(tween(180))
                                            }
                                        },
                                        // Pop Exit Transition
                                        popExitTransition = {
                                            if (initialState.destination.route == "ambient_mode") {
                                                fadeOut(animationSpec = tween(400, easing = LinearEasing))
                                            } else {
                                                val isTabSwap =
                                                    navigationItems.any { it.route == initialState.destination.route } &&
                                                        navigationItems.any { it.route == targetState.destination.route }
                                                if (isTabSwap) ExitTransition.None else fadeOut(tween(180))
                                            }
                                        },
                                        modifier = Modifier.nestedScroll(
                                            if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                                                inSearchScreen
                                            ) {
                                                searchBarScrollBehavior.nestedScrollConnection
                                            } else {
                                                topAppBarScrollBehavior.nestedScrollConnection
                                            }
                                        )
                                    ) {
                                        navigationBuilder(
                                            navController,
                                            topAppBarScrollBehavior,
                                            latestVersionName,
                                            onOpenPlayer = {
                                                coroutineScope.launch {
                                                    playerBottomSheetState.expandSoft()
                                                }
                                            },
                                            onSearchBarClick = {
                                                onActiveChange(true)
                                            },
                                            isSearchOverlayActive = active,
                                        )
                                    }
                                }
                            }
                        }

                        if (!isAmbientMode) {
                            BottomSheetMenu(
                                state = LocalMenuState.current,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )

                            BottomSheetPage(
                                state = LocalBottomSheetPageState.current,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        sharedSong?.let { song ->
                            playerConnection?.let {
                                Dialog(
                                    onDismissRequest = { sharedSong = null },
                                    properties = DialogProperties(usePlatformDefaultWidth = false),
                                ) {
                                    Surface(
                                        modifier = Modifier.padding(24.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = AlertDialogDefaults.containerColor,
                                        tonalElevation = AlertDialogDefaults.TonalElevation,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            YouTubeSongMenu(
                                                song = song,
                                                navController = navController,
                                                onDismiss = { sharedSong = null },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }



                    if (showErrorLogDialog) {
                        iad1tya.echo.music.ui.component.ErrorLogDialog(
                            onDismiss = { showErrorLogDialog = false }
                        )
                    }



                    LaunchedEffect(shouldShowSearchBar, openSearchImmediately) {
                        if (shouldShowSearchBar && openSearchImmediately) {
                            onActiveChange(true)
                            searchBarFocusRequester.requestFocus()
                            openSearchImmediately = false
                        }
                    }

                    AnimatedVisibility(
                        visible = onboardingCompletedState == false,
                        enter = fadeIn(tween(240)),
                        exit = fadeOut(tween(320)),
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(500f),
                    ) {
                        OnboardingScreen(
                            onComplete = {
                                homeViewModel.refresh()
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }


    private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
        // Handle both VIEW and SEND actions
        val uri = when (intent.action) {
            Intent.ACTION_SEND -> {
                // Handle shared text (from YouTube share)
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                    // Extract URL from shared text
                    val urlPattern = "(https?://[^\\s]+)".toRegex()
                    urlPattern.find(sharedText)?.value?.toUri()
                }
            }
            Intent.ACTION_VIEW -> intent.data
            else -> intent.data ?: intent.extras?.getString(Intent.EXTRA_TEXT)?.toUri()
        } ?: return
        
        val coroutineScope = lifecycleScope

        if (iad1tya.echo.music.spotify.SpotifyOAuthHelper.isCallbackUri(uri)) {
            intent.data = null
            coroutineScope.launch {
                val tokenResult = iad1tya.echo.music.spotify.SpotifyOAuthHelper.handleCallback(this@MainActivity, uri)
                tokenResult.onSuccess { tokens ->
                    iad1tya.echo.music.spotify.SpotifyAuthManager.saveOAuthSession(tokens)
                        .onSuccess {
                            Toast.makeText(this@MainActivity, "Spotify connected!", Toast.LENGTH_SHORT).show()
                            val hasSpotifyLoginOnStack = runCatching {
                                navController.getBackStackEntry("spotify_login")
                            }.isSuccess
                            navController.navigate("spotify_hub") {
                                if (hasSpotifyLoginOnStack) {
                                    popUpTo("spotify_login") { inclusive = true }
                                }
                                launchSingleTop = true
                            }
                        }
                        .onFailure { err ->
                            Toast.makeText(this@MainActivity, "Spotify login failed: ${err.message}", Toast.LENGTH_LONG).show()
                        }
                }.onFailure { err ->
                    Toast.makeText(this@MainActivity, err.message ?: "Spotify login failed", Toast.LENGTH_LONG).show()
                }
            }
            return
        }

        when (val path = uri.pathSegments.firstOrNull()) {
            "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                if (playlistId.startsWith("OLAK5uy_")) {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.albumSongs(playlistId).onSuccess { songs ->
                            songs.firstOrNull()?.album?.id?.let { browseId ->
                                withContext(Dispatchers.Main) {
                                    navController.navigate("album/$browseId")
                                }
                            }
                        }.onFailure { reportException(it) }
                    }
                } else {
                    navController.navigate("online_playlist/$playlistId")
                }
            }

            "browse" -> uri.lastPathSegment?.let { browseId ->
                navController.navigate("album/$browseId")
            }

            "channel", "c" -> uri.lastPathSegment?.let { artistId ->
                navController.navigate("artist/$artistId")
            }

            else -> {
                val videoId = when {
                    path == "watch" -> uri.getQueryParameter("v")
                    uri.host == "youtu.be" -> uri.pathSegments.firstOrNull()
                    else -> null
                }

                val playlistId = uri.getQueryParameter("list")

                videoId?.let {
                    coroutineScope.launch(Dispatchers.IO) {
                        YouTube.queue(listOf(it), playlistId).onSuccess { queue ->
                            withContext(Dispatchers.Main) {
                                playerConnection?.playQueue(
                                    YouTubeQueue(
                                        WatchEndpoint(videoId = queue.firstOrNull()?.id, playlistId = playlistId),
                                        queue.firstOrNull()?.toMediaMetadata()
                                    )
                                )
                            }
                        }.onFailure {
                            reportException(it)
                        }
                    }
                }
            }
        }
    }

    private fun showUpdateNotification(context: Context, version: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        // Create notification channel for Android O and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "updates",
                "App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for app updates"
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        // Create intent to open MainActivity with settings
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("openSettings", true)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // Build notification
        val largeIcon = runCatching {
            android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.wavyn_logo_new)
        }.getOrNull()
        val notification = NotificationCompat.Builder(context, "updates")
            .setSmallIcon(R.drawable.small_icon)
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .setContentTitle("Wavyn Music Update Available")
            .setContentText("Version $version is now available")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("A new version ($version) of Wavyn Music is available. Tap to download and install."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        
        notificationManager.notify(1001, notification)
    }

    @SuppressLint("ObsoleteSdkInt")
    private fun setSystemBarAppearance(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            window.statusBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            window.navigationBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
    }

    companion object {
        const val ACTION_SEARCH = "iad1tya.Wavyn.music.action.SEARCH"
        const val ACTION_LIBRARY = "iad1tya.Wavyn.music.action.LIBRARY"
    }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalPlayerConnection =
    staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }
val LocalPlayerAwareWindowInsets =
    compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
