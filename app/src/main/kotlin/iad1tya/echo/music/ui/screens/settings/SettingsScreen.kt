package iad1tya.echo.music.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import iad1tya.echo.music.ui.icons.SfIcons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.echo.innertube.utils.parseCookieString
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.auth.WavynFirebaseAuthManager
import iad1tya.echo.music.constants.AccountEmailKey
import iad1tya.echo.music.constants.AccountNameKey
import iad1tya.echo.music.constants.AppLanguageKey
import iad1tya.echo.music.constants.AudioQuality
import iad1tya.echo.music.constants.AudioQualityMobileKey
import iad1tya.echo.music.constants.AudioQualityWifiKey
import iad1tya.echo.music.constants.InnerTubeCookieKey
import iad1tya.echo.music.constants.LanguageCodeToName
import iad1tya.echo.music.constants.ListenTogetherRoomCodeKey
import iad1tya.echo.music.constants.LockScreenKeepAwakeKey
import iad1tya.echo.music.constants.LockScreenLargeClockKey
import iad1tya.echo.music.constants.LockScreenPlayerEnabledKey
import iad1tya.echo.music.constants.LockScreenShowWhilePausedKey
import iad1tya.echo.music.constants.SYSTEM_DEFAULT
import iad1tya.echo.music.constants.SmartTrackBufferingKey
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.lockscreen.LockScreenAccess
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.UpdateManager
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.AccountSettingsViewModel
import java.util.Locale
import kotlinx.coroutines.launch

// Exact BitChord Settings geometry tokens
private val GroupShape = RoundedCornerShape(14.dp)
private val GROUP_INSET = 16.dp
private val ROW_INSET = 16.dp
private val ICON_SIZE = 22.dp
private val ICON_GAP = 14.dp
private val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP // 52.dp
private val SpotifyAccent = Color(0xFF1DB954)

private enum class ActiveSettingsSheet {
    AUDIO_QUALITY_WIFI,
    AUDIO_QUALITY_MOBILE,
    LOCK_SCREEN,
    MISCELLANEOUS,
}

private enum class BitChordSettingsCategory(
    val title: String,
    val icon: ImageVector,
) {
    DOWNLOADS("Downloads", SfIcons.Download),
    PLAYBACK("Playback", SfIcons.PlayCircle),
    CONTENT_PREFERENCES("Content Preferences", SfIcons.Video),
    APPEARANCE("Appearance", SfIcons.Appearance),
    LOCK_SCREEN("Lock Screen", SfIcons.Lock),
    PERFORMANCE("Performance", SfIcons.Performance),
    LOCAL_MUSIC("Local music", SfIcons.Folder),
    STORAGE("Storage", SfIcons.Storage),
    NETWORK("Network", SfIcons.Dns),
    BACKUP_AND_RESTORE("Backup and Restore", SfIcons.Cloud),
    MISCELLANEOUS("Miscellaneous", SfIcons.Miscellaneous),
    LANGUAGE("Language", SfIcons.Language),
}

private data class SettingsSearchEntry(
    val icon: ImageVector,
    val title: String,
    val sectionLabel: String,
    val keywords: List<String>,
    val iconPainter: Painter? = null,
    val iconTint: Color? = null,
    val badge: String? = null,
    val badgeColor: Color? = null,
    val value: String? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    latestVersionName: String,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val colorScheme = MaterialTheme.colorScheme
    val isAndroid12OrLater = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hasUpdate = latestVersionName.isNotBlank() && latestVersionName != BuildConfig.VERSION_NAME

    // Account & connected services state
    val accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel()
    val activeAccount by accountSettingsViewModel.activeAccount.collectAsState()
    val firebaseUser by WavynFirebaseAuthManager.currentUser.collectAsState()
    val isSpotifyLoggedIn by SpotifyAuthManager.isLoggedIn.collectAsState()
    val currentSpotifyUser by SpotifyAuthManager.currentUser.collectAsState()
    val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
    val (accountNamePref) = rememberPreference(AccountNameKey, "")
    val (accountEmailPref) = rememberPreference(AccountEmailKey, "")
    val (listenTogetherRoomCode) = rememberPreference(ListenTogetherRoomCodeKey, "")
    val isGoogleSignedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }

    // Audio quality & playback preferences
    val (audioQualityWifi, setAudioQualityWifi) = rememberEnumPreference(AudioQualityWifiKey, AudioQuality.HIGH)
    val (audioQualityMobile, setAudioQualityMobile) = rememberEnumPreference(AudioQualityMobileKey, AudioQuality.AUTO)
    val (smartTrackBuffering, setSmartTrackBuffering) = rememberPreference(SmartTrackBufferingKey, false)

    // Lock Screen player preferences
    val (lockScreenPlayerEnabled, setLockScreenPlayerEnabled) = rememberPreference(LockScreenPlayerEnabledKey, false)
    val (lockScreenShowWhilePaused, setLockScreenShowWhilePaused) = rememberPreference(LockScreenShowWhilePausedKey, false)
    val (lockScreenLargeClock, setLockScreenLargeClock) = rememberPreference(LockScreenLargeClockKey, true)
    val (lockScreenKeepAwake, setLockScreenKeepAwake) = rememberPreference(LockScreenKeepAwakeKey, false)

    // Language label readout
    val (appLanguage) = rememberPreference(AppLanguageKey, SYSTEM_DEFAULT)
    val currentLanguageLabel = remember(appLanguage) {
        if (appLanguage == SYSTEM_DEFAULT || appLanguage.isBlank()) {
            "System"
        } else {
            LanguageCodeToName[appLanguage] ?: appLanguage
        }
    }

    // Live metered connection check so "IN USE" badge updates automatically
    val isMetered = rememberIsNetworkMetered(context)

    // Lock screen overlay permission check (re-evaluated on ON_RESUME)
    var hasOverlayAccess by remember { mutableStateOf(LockScreenAccess.granted(context)) }
    var enableLockScreenOnReturn by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = LockScreenAccess.granted(context)
                hasOverlayAccess = granted
                if (enableLockScreenOnReturn) {
                    enableLockScreenOnReturn = false
                    if (granted) setLockScreenPlayerEnabled(true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val resolvedAvatarUrl = remember(firebaseUser, isSpotifyLoggedIn, currentSpotifyUser, isGoogleSignedIn, activeAccount) {
        when {
            firebaseUser?.photoUrl != null -> firebaseUser?.photoUrl.toString()
            isSpotifyLoggedIn && !currentSpotifyUser?.avatarUrl.isNullOrBlank() -> currentSpotifyUser?.avatarUrl
            isGoogleSignedIn && !activeAccount?.thumbnailUrl.isNullOrBlank() -> activeAccount?.thumbnailUrl
            else -> null
        }
    }

    val accountDisplayName = remember(firebaseUser, isSpotifyLoggedIn, currentSpotifyUser, isGoogleSignedIn, activeAccount, accountNamePref) {
        when {
            !firebaseUser?.displayName.isNullOrBlank() -> firebaseUser?.displayName!!
            !firebaseUser?.email.isNullOrBlank() -> firebaseUser?.email!!.substringBefore("@")
            !firebaseUser?.phoneNumber.isNullOrBlank() -> firebaseUser?.phoneNumber!!
            isGoogleSignedIn && !activeAccount?.name.isNullOrBlank() -> activeAccount?.name!!
            isGoogleSignedIn && accountNamePref.isNotBlank() -> accountNamePref
            isSpotifyLoggedIn && !currentSpotifyUser?.displayName.isNullOrBlank() -> currentSpotifyUser?.displayName!!
            else -> "Account & integrations"
        }
    }

    val accountSubtitle = remember(firebaseUser, isSpotifyLoggedIn, currentSpotifyUser, isGoogleSignedIn, activeAccount, accountEmailPref) {
        when {
            firebaseUser != null -> firebaseUser?.email
                ?: firebaseUser?.phoneNumber
                ?: "Wavyn account signed in"
            isGoogleSignedIn -> activeAccount?.email?.ifBlank { null }
                ?: accountEmailPref.ifBlank { null }
                ?: "Signed in"
            isSpotifyLoggedIn -> currentSpotifyUser?.email?.ifBlank { null }
                ?: "Spotify account connected"
            else -> "Not signed in"
        }
    }

    val listenTogetherSubtitle = remember(listenTogetherRoomCode) {
        if (listenTogetherRoomCode.isNotBlank()) {
            "In a party · $listenTogetherRoomCode"
        } else {
            "Listen in sync with friends"
        }
    }

    val spotifySubtitle = remember(isSpotifyLoggedIn, currentSpotifyUser) {
        if (isSpotifyLoggedIn) {
            val name = currentSpotifyUser?.displayName?.takeIf {
                it.isNotBlank() && !it.equals("Spotify User", ignoreCase = true)
            }
            if (name != null) "Connected · $name" else "Connected to Spotify"
        } else {
            "Import playlists & sync library"
        }
    }

    val openDefaultLinksAction = remember(context) {
        {
            try {
                val intent = Intent(
                    Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                    "package:${context.packageName}".toUri(),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    R.string.open_app_settings_error,
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeSheet by remember { mutableStateOf<ActiveSettingsSheet?>(null) }
    val spotifyPainter = painterResource(R.drawable.ic_spotify)

    val handleCategoryClick: (BitChordSettingsCategory) -> Unit = { category ->
        when (category) {
            BitChordSettingsCategory.DOWNLOADS -> navController.navigate("settings/storage")
            BitChordSettingsCategory.PLAYBACK -> navController.navigate("settings/player")
            BitChordSettingsCategory.CONTENT_PREFERENCES -> navController.navigate("settings/content")
            BitChordSettingsCategory.APPEARANCE -> navController.navigate("settings/appearance")
            BitChordSettingsCategory.LOCK_SCREEN -> activeSheet = ActiveSettingsSheet.LOCK_SCREEN
            BitChordSettingsCategory.PERFORMANCE -> navController.navigate("settings/player")
            BitChordSettingsCategory.LOCAL_MUSIC -> navController.navigate("local_media")
            BitChordSettingsCategory.STORAGE -> navController.navigate("settings/storage")
            BitChordSettingsCategory.NETWORK -> navController.navigate("settings/network_troubleshoot")
            BitChordSettingsCategory.BACKUP_AND_RESTORE -> navController.navigate("settings/backup_restore")
            BitChordSettingsCategory.MISCELLANEOUS -> activeSheet = ActiveSettingsSheet.MISCELLANEOUS
            BitChordSettingsCategory.LANGUAGE -> navController.navigate("settings/content")
        }
    }

    // Complete searchable index covering top card, Audio Quality, all 12 categories & deep Wavyn settings
    val searchIndex = remember(
        isAndroid12OrLater,
        openDefaultLinksAction,
        hasUpdate,
        latestVersionName,
        isSpotifyLoggedIn,
        spotifyPainter,
        audioQualityWifi,
        audioQualityMobile,
        isMetered,
        currentLanguageLabel,
    ) {
        buildList {
            add(
                SettingsSearchEntry(
                    icon = SfIcons.AccountPlaceholder,
                    title = "Account & integrations",
                    sectionLabel = "Account",
                    keywords = listOf("account", "profile", "sign in", "login", "google", "firebase", "email", "sync", "avatar", "scrobbling", "last.fm", "discord"),
                    onClick = { navController.navigate("settings/account") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Groups,
                    title = "Listen together",
                    sectionLabel = "Account",
                    keywords = listOf("party", "listen together", "jam", "friends", "room", "group", "sync"),
                    onClick = { navController.navigate("listen_together") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.MusicNote,
                    iconPainter = spotifyPainter,
                    iconTint = if (isSpotifyLoggedIn) SpotifyAccent else null,
                    title = "Spotify Hub",
                    sectionLabel = "Account",
                    keywords = listOf("spotify", "hub", "playlists", "import", "connect", "login", "library", "liked"),
                    badge = if (isSpotifyLoggedIn) "CONNECTED" else null,
                    badgeColor = SpotifyAccent,
                    onClick = { navController.navigate("spotify_hub") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Wifi,
                    title = "On Wi-Fi",
                    sectionLabel = "Audio Quality",
                    keywords = listOf("wifi", "wi-fi", "audio quality", "streaming quality", "bitrate", "high", "low", "auto", "lossless"),
                    badge = if (isMetered == false) "IN USE" else null,
                    value = audioQualityWifi.displayLabel(),
                    onClick = { activeSheet = ActiveSettingsSheet.AUDIO_QUALITY_WIFI },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.SignalCellularAlt,
                    title = "On mobile data",
                    sectionLabel = "Audio Quality",
                    keywords = listOf("mobile", "cellular", "data", "audio quality", "streaming quality", "bitrate", "high", "low", "auto"),
                    badge = if (isMetered == true) "IN USE" else null,
                    value = audioQualityMobile.displayLabel(),
                    onClick = { activeSheet = ActiveSettingsSheet.AUDIO_QUALITY_MOBILE },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Cached,
                    title = "Smart track buffering",
                    sectionLabel = "Audio Quality",
                    keywords = listOf("smart", "buffering", "buffer", "prefetch", "preload", "cache", "smooth", "gapless"),
                    onClick = { navController.navigate("settings/player") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Download,
                    title = "Downloads",
                    sectionLabel = "Downloads",
                    keywords = listOf("download", "downloads", "offline", "wifi only", "charging", "retry", "saved"),
                    onClick = { navController.navigate("settings/storage") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.PlayCircle,
                    title = "Playback",
                    sectionLabel = "Playback",
                    keywords = listOf(
                        "playback", "audio", "crossfade", "fade", "eq", "equalizer", "bass", "boost",
                        "virtualizer", "gapless", "skip silence", "stats for nerds", "normalization",
                        "loudness", "volume", "tempo", "pitch", "dolby", "atmos", "spatial", "bluetooth", "queue"
                    ),
                    onClick = { navController.navigate("settings/player") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Video,
                    title = "Content Preferences",
                    sectionLabel = "Content Preferences",
                    keywords = listOf(
                        "content", "home", "language", "genres", "region", "country", "lyrics", "synced",
                        "explicit", "filter", "video", "podcast", "quick picks", "speed dial", "sponsorblock", "po token"
                    ),
                    onClick = { navController.navigate("settings/content") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Translate,
                    title = "Lyrics Romanization",
                    sectionLabel = "Content Preferences",
                    keywords = listOf("romanization", "romanize", "transliterate", "lyrics", "japanese", "korean", "chinese", "cyrillic", "hindi"),
                    onClick = { navController.navigate("settings/content/romanization") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Key,
                    title = "PO Token",
                    sectionLabel = "Content Preferences",
                    keywords = listOf("po token", "potoken", "visitor data", "botguard", "youtube", "403", "stream", "token"),
                    onClick = { navController.navigate("settings/content/po_token") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Appearance,
                    title = "Appearance",
                    sectionLabel = "Appearance",
                    keywords = listOf(
                        "appearance", "theme", "dark", "light", "amoled", "black", "color", "dynamic",
                        "font", "artwork", "blur", "liquid glass", "glass", "better performance", "slider",
                        "mini player", "player style", "layout", "corners", "grid", "thumbnail"
                    ),
                    onClick = { navController.navigate("settings/appearance") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.BlurOn,
                    title = "Liquid Glass",
                    sectionLabel = "Appearance",
                    keywords = listOf("liquid glass", "glass", "blur", "translucent", "frosted", "ios", "chrome", "better performance"),
                    onClick = { navController.navigate("settings/appearance") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Lock,
                    title = "Lock Screen",
                    sectionLabel = "Lock Screen",
                    keywords = listOf("lock screen", "lockscreen", "keyguard", "overlay", "paused", "large clock", "clock", "keep awake", "screen on"),
                    onClick = { activeSheet = ActiveSettingsSheet.LOCK_SCREEN },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Performance,
                    title = "Performance",
                    sectionLabel = "Performance",
                    keywords = listOf("performance", "refresh rate", "120hz", "90hz", "hz", "fps", "smooth", "smart buffering", "glass performance", "battery"),
                    onClick = { navController.navigate("settings/player") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Folder,
                    title = "Local music",
                    sectionLabel = "Local music",
                    keywords = listOf("local", "local music", "local media", "device", "folder", "scan", "mp3", "flac", "offline files"),
                    onClick = { navController.navigate("local_media") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Storage,
                    title = "Storage",
                    sectionLabel = "Storage",
                    keywords = listOf("storage", "cache", "song cache", "image cache", "clear cache", "space", "memory", "limit"),
                    onClick = { navController.navigate("settings/storage") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Dns,
                    title = "Network",
                    sectionLabel = "Network",
                    keywords = listOf("network", "troubleshoot", "troubleshooter", "proxy", "dns", "cloudflare", "connection", "timeout", "slow"),
                    onClick = { navController.navigate("settings/network_troubleshoot") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Cloud,
                    title = "Backup and Restore",
                    sectionLabel = "Backup and Restore",
                    keywords = listOf("backup", "restore", "export", "import", "database", "library", "save", "file", "transfer"),
                    onClick = { navController.navigate("settings/backup_restore") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Miscellaneous,
                    title = "Miscellaneous",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("miscellaneous", "misc", "other", "extra", "ai", "diagnostics", "logs", "support", "about", "update", "links"),
                    onClick = { activeSheet = ActiveSettingsSheet.MISCELLANEOUS },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.AutoAwesome,
                    title = "AI Lyrics Translation",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("ai", "translate", "translation", "lyrics", "gemini", "openai", "openrouter", "deepl", "provider", "api key"),
                    onClick = { navController.navigate("settings/ai") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Security,
                    title = "Privacy & Security",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("privacy", "security", "history", "listen history", "search history", "pause", "incognito", "analytics", "screenshot"),
                    onClick = { navController.navigate("settings/privacy") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Bug,
                    title = "Diagnostics & Error Logs",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("diagnostics", "debug", "bug", "error", "log", "logs", "crash", "report"),
                    onClick = { navController.navigate("settings/diagnostics") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Heart,
                    title = "Support Development",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("support", "donate", "supporter", "coffee", "upi", "crypto"),
                    onClick = { navController.navigate("settings/supporter") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Cached,
                    title = "Check for Updates",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("update", "updater", "version", "release", "changelog", "apk", "upgrade"),
                    badge = if (hasUpdate) "UPDATE" else null,
                    value = if (!hasUpdate) "v${BuildConfig.VERSION_NAME}" else null,
                    onClick = { navController.navigate("settings/updater") },
                )
            )
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Info,
                    title = "About Wavyn Music",
                    sectionLabel = "Miscellaneous",
                    keywords = listOf("about", "version", "credits", "license", "github", "discord", "telegram", "contact"),
                    value = "v${BuildConfig.VERSION_NAME}",
                    onClick = { navController.navigate("settings/about") },
                )
            )
            if (isAndroid12OrLater) {
                add(
                    SettingsSearchEntry(
                        icon = SfIcons.Link,
                        title = "Open Supported Links",
                        sectionLabel = "Miscellaneous",
                        keywords = listOf("default", "links", "open by default", "app links", "youtube", "url", "browser"),
                        onClick = openDefaultLinksAction,
                    )
                )
            }
            add(
                SettingsSearchEntry(
                    icon = SfIcons.Language,
                    title = "Language",
                    sectionLabel = "Language",
                    keywords = listOf("language", "locale", "translate", "english", "hindi", "app language", "region"),
                    value = currentLanguageLabel,
                    onClick = { navController.navigate("settings/content") },
                )
            )
        }
    }

    val trimmedQuery = searchQuery.trim()
    val filteredEntries = remember(trimmedQuery, searchIndex) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            searchIndex.filter { entry ->
                entry.title.contains(trimmedQuery, ignoreCase = true) ||
                    entry.sectionLabel.contains(trimmedQuery, ignoreCase = true) ||
                    entry.keywords.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }
    }

    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember {
        derivedStateOf { scrollState.value > 72 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .verticalScroll(scrollState),
        ) {
            // Clearance beneath TopAppBar (back button)
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(2.dp),
            )

            // Exact BitChord large title + rounded search field
            SettingsPageTitle(stringResource(R.string.settings))
            SettingsSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onDone = { focusManager.clearFocus() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
            )

            if (trimmedQuery.isNotEmpty()) {
                if (filteredEntries.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = SfIcons.Search,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No settings matching \"$trimmedQuery\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Try searching for glass, lock screen, crossfade, EQ, Wi-Fi, or backup.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    SettingsGroup(header = "Results (${filteredEntries.size})") {
                        filteredEntries.forEachIndexed { index, entry ->
                            if (index > 0) RowDivider()
                            SettingsRow(
                                icon = entry.icon,
                                iconPainter = entry.iconPainter,
                                iconTint = entry.iconTint,
                                title = entry.title,
                                subtitle = entry.sectionLabel,
                                value = entry.value,
                                badge = entry.badge,
                                badgeColor = entry.badgeColor ?: colorScheme.primary,
                                onClick = {
                                    focusManager.clearFocus()
                                    entry.onClick()
                                },
                            )
                        }
                    }
                }
            } else {
                // Optional calm update strip shown ONLY when a newer version is available
                if (hasUpdate) {
                    Spacer(Modifier.height(16.dp))
                    SettingsUpdateStrip(
                        latestVersionName = latestVersionName,
                        onOpenUpdater = { navController.navigate("settings/updater") },
                    )
                }

                // 1. Unheaded top card (Account & integrations, Listen together, Spotify Hub)
                SettingsGroup(topSpacing = if (hasUpdate) 18.dp else 24.dp) {
                    SettingsRow(
                        icon = SfIcons.AccountPlaceholder,
                        iconContent = resolvedAvatarUrl?.let { url ->
                            {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(ICON_SIZE)
                                        .clip(CircleShape)
                                        .background(colorScheme.outline.copy(alpha = 0.25f)),
                                )
                            }
                        },
                        title = accountDisplayName,
                        subtitle = accountSubtitle,
                        onClick = { navController.navigate("settings/account") },
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.Groups,
                        title = "Listen together",
                        subtitle = listenTogetherSubtitle,
                        onClick = { navController.navigate("listen_together") },
                    )
                    RowDivider()
                    SettingsRow(
                        iconPainter = spotifyPainter,
                        iconTint = if (isSpotifyLoggedIn) SpotifyAccent else colorScheme.onBackground,
                        title = "Spotify Hub",
                        subtitle = spotifySubtitle,
                        badge = if (isSpotifyLoggedIn) "CONNECTED" else null,
                        badgeColor = SpotifyAccent,
                        onClick = { navController.navigate("spotify_hub") },
                    )
                }

                // 2. AUDIO QUALITY card (Wi-Fi, mobile data, Smart track buffering quick toggle)
                SettingsGroup(header = "AUDIO QUALITY") {
                    SettingsRow(
                        icon = SfIcons.Wifi,
                        title = "On Wi-Fi",
                        badge = if (isMetered == false) "IN USE" else null,
                        value = audioQualityWifi.displayLabel(),
                        onClick = { activeSheet = ActiveSettingsSheet.AUDIO_QUALITY_WIFI },
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.SignalCellularAlt,
                        title = "On mobile data",
                        badge = if (isMetered == true) "IN USE" else null,
                        value = audioQualityMobile.displayLabel(),
                        onClick = { activeSheet = ActiveSettingsSheet.AUDIO_QUALITY_MOBILE },
                    )
                    SettingsSubRow(
                        title = "Smart track buffering",
                        checked = smartTrackBuffering,
                        onCheckedChange = setSmartTrackBuffering,
                        standalone = false,
                    )
                }

                // 3. All 12 BitChord categories in exact order
                SettingsGroup {
                    BitChordSettingsCategory.entries.forEachIndexed { index, category ->
                        if (index > 0) RowDivider()
                        SettingsRow(
                            icon = category.icon,
                            title = category.title,
                            value = if (category == BitChordSettingsCategory.LANGUAGE) currentLanguageLabel else null,
                            onClick = { handleCategoryClick(category) },
                        )
                    }
                }

                // Exact bottom colophon (shown only on the unfiltered main page)
                Text(
                    text = "Wavyn Music v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 28.dp),
                )
            }
        }

        // Minimal collapsing top bar: back button always visible, small title fades in on scroll
        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = showCollapsedBarTitle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = stringResource(R.string.settings),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = "Back",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (showCollapsedBarTitle) {
                    colorScheme.surface.copy(alpha = 0.96f)
                } else {
                    colorScheme.background
                },
                scrolledContainerColor = colorScheme.surface.copy(alpha = 0.96f),
                titleContentColor = colorScheme.onBackground,
            ),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    // Inline sheets for Audio Quality, Lock Screen & Miscellaneous
    when (activeSheet) {
        ActiveSettingsSheet.AUDIO_QUALITY_WIFI -> AudioQualitySheet(
            title = "On Wi-Fi",
            connectionName = "Wi-Fi",
            selected = audioQualityWifi,
            onSelect = { quality ->
                setAudioQualityWifi(quality)
                activeSheet = null
            },
            onDismiss = { activeSheet = null },
        )

        ActiveSettingsSheet.AUDIO_QUALITY_MOBILE -> AudioQualitySheet(
            title = "On mobile data",
            connectionName = "mobile data",
            selected = audioQualityMobile,
            onSelect = { quality ->
                setAudioQualityMobile(quality)
                activeSheet = null
            },
            onDismiss = { activeSheet = null },
        )

        ActiveSettingsSheet.LOCK_SCREEN -> LockScreenQuickSheet(
            enabled = lockScreenPlayerEnabled,
            hasOverlayAccess = hasOverlayAccess,
            onToggleEnabled = { turnOn ->
                when {
                    !turnOn -> setLockScreenPlayerEnabled(false)
                    hasOverlayAccess -> setLockScreenPlayerEnabled(true)
                    else -> {
                        enableLockScreenOnReturn = true
                        LockScreenAccess.openNextMissing(context)
                    }
                }
            },
            onRequestOverlayAccess = {
                enableLockScreenOnReturn = true
                LockScreenAccess.openNextMissing(context)
            },
            showWhilePaused = lockScreenShowWhilePaused,
            onShowWhilePausedChange = setLockScreenShowWhilePaused,
            largeClock = lockScreenLargeClock,
            onLargeClockChange = setLockScreenLargeClock,
            keepAwake = lockScreenKeepAwake,
            onKeepAwakeChange = setLockScreenKeepAwake,
            onDismiss = { activeSheet = null },
        )

        ActiveSettingsSheet.MISCELLANEOUS -> MiscellaneousSheet(
            hasUpdate = hasUpdate,
            latestVersionName = latestVersionName,
            isAndroid12OrLater = isAndroid12OrLater,
            onNavigate = { route ->
                activeSheet = null
                navController.navigate(route)
            },
            onOpenDefaultLinks = {
                activeSheet = null
                openDefaultLinksAction()
            },
            onDismiss = { activeSheet = null },
        )

        null -> Unit
    }
}

// ---- Inline Sheets ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioQualitySheet(
    title: String,
    connectionName: String,
    selected: AudioQuality,
    onSelect: (AudioQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val options = remember { listOf(AudioQuality.HIGH, AudioQuality.AUTO, AudioQuality.LOW) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            SettingsPageTitle(title)
            SettingsGroup(
                footer = "Maximum audio quality used when streaming over $connectionName.",
                topSpacing = 0.dp,
            ) {
                options.forEachIndexed { index, option ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = ROW_INSET),
                            thickness = 0.5.dp,
                            color = colorScheme.outline,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(option)
                            }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = ROW_INSET, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = option.displayLabel(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onBackground,
                            )
                            Text(
                                text = option.detailLabel(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        if (option == selected) {
                            Spacer(Modifier.width(12.dp))
                            Icon(
                                imageVector = SfIcons.Check,
                                contentDescription = "Selected",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LockScreenQuickSheet(
    enabled: Boolean,
    hasOverlayAccess: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onRequestOverlayAccess: () -> Unit,
    showWhilePaused: Boolean,
    onShowWhilePausedChange: (Boolean) -> Unit,
    largeClock: Boolean,
    onLargeClockChange: (Boolean) -> Unit,
    keepAwake: Boolean,
    onKeepAwakeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            SettingsPageTitle("Lock Screen")
            SettingsGroup(
                footer = "Requires Display over other apps so Wavyn can show playback controls above the keyguard when the screen wakes.",
                topSpacing = 0.dp,
            ) {
                SettingsRow(
                    icon = SfIcons.Lock,
                    title = "Lock screen player",
                    subtitle = "Full-screen artwork and controls over the lock screen",
                    trailing = {
                        BitChordIosSwitch(
                            checked = enabled && hasOverlayAccess,
                            onCheckedChange = onToggleEnabled,
                        )
                    },
                    onClick = { onToggleEnabled(!(enabled && hasOverlayAccess)) },
                )
                if (!hasOverlayAccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onRequestOverlayAccess)
                            .padding(start = TEXT_INSET, end = ROW_INSET, top = 0.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Grant overlay permission",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary,
                            )
                            Text(
                                text = "Tap to allow Display over other apps in system settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Chevron()
                    }
                }
                RowDivider()
                SettingsRow(
                    icon = SfIcons.PlayCircle,
                    title = "Show while paused",
                    subtitle = "Keep the lock screen player visible when music is paused",
                    enabled = enabled,
                    trailing = {
                        BitChordIosSwitch(
                            checked = showWhilePaused,
                            onCheckedChange = onShowWhilePausedChange,
                            enabled = enabled,
                        )
                    },
                    onClick = { if (enabled) onShowWhilePausedChange(!showWhilePaused) },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = "Large clock",
                    subtitle = "Display a prominent clock above your album artwork",
                    enabled = enabled,
                )
                SettingsSegmentedControl(
                    options = listOf("Large", "Compact"),
                    selectedIndex = if (largeClock) 0 else 1,
                    onSelect = { onLargeClockChange(it == 0) },
                    enabled = enabled,
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Brightness,
                    title = "Keep screen awake",
                    subtitle = "Prevent the lock screen from dimming while visible",
                    enabled = enabled,
                    trailing = {
                        BitChordIosSwitch(
                            checked = keepAwake,
                            onCheckedChange = onKeepAwakeChange,
                            enabled = enabled,
                        )
                    },
                    onClick = { if (enabled) onKeepAwakeChange(!keepAwake) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MiscellaneousSheet(
    hasUpdate: Boolean,
    latestVersionName: String,
    isAndroid12OrLater: Boolean,
    onNavigate: (String) -> Unit,
    onOpenDefaultLinks: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.background,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            SettingsPageTitle("Miscellaneous")
            SettingsGroup(topSpacing = 0.dp) {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = "AI Lyrics Translation",
                    subtitle = "Configure AI translation providers",
                    onClick = { onNavigate("settings/ai") },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Security,
                    title = "Privacy & Security",
                    subtitle = "History, pause & tracking controls",
                    onClick = { onNavigate("settings/privacy") },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Bug,
                    title = "Diagnostics & Error Logs",
                    subtitle = "Playback state, crash logs & bug report",
                    onClick = { onNavigate("settings/diagnostics") },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Heart,
                    title = "Support Development",
                    subtitle = "Keep Wavyn free and open-source",
                    onClick = { onNavigate("settings/supporter") },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = "Check for Updates",
                    subtitle = if (hasUpdate) "Version $latestVersionName available" else "You're up to date",
                    value = if (!hasUpdate) "v${BuildConfig.VERSION_NAME}" else null,
                    badge = if (hasUpdate) "UPDATE" else null,
                    onClick = { onNavigate("settings/updater") },
                )
                RowDivider()
                SettingsRow(
                    icon = SfIcons.Info,
                    title = "About Wavyn Music",
                    value = "v${BuildConfig.VERSION_NAME}",
                    onClick = { onNavigate("settings/about") },
                )
                if (isAndroid12OrLater) {
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.Link,
                        title = stringResource(R.string.default_links),
                        subtitle = "Open supported music links in Wavyn",
                        onClick = onOpenDefaultLinks,
                    )
                }
            }
        }
    }
}

// ---- Exact BitChord Building Blocks -----------------------------------------

@Composable
private fun SettingsPageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp),
    )
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = SfIcons.Search,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search settings",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    color = colorScheme.onBackground,
                ),
                cursorBrush = SolidColor(colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onDone() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SfIcons.Close,
                    contentDescription = "Clear search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    if (header != null) {
        Text(
            text = header.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET,
                top = 26.dp,
                bottom = 8.dp,
            ),
        )
    } else {
        Spacer(Modifier.height(topSpacing))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        content()
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = TEXT_INSET),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    badge: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconTint: Color? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val resolvedTint = iconTint ?: MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 52.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(ICON_SIZE),
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    SettingsBadge(text = badge, color = badgeColor)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

@Composable
private fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    standalone: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.45f)
            .padding(
                start = ROW_INSET,
                end = ROW_INSET,
                top = if (standalone) 10.dp else 0.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    SettingsBadge(text = badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        BitChordIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun SettingsBadge(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun Chevron() {
    Icon(
        imageVector = SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** iOS 26 style switch matching BitChord's `IosSwitch`. */
@Composable
private fun BitChordIosSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "iosSwitchThumb",
    )
    val stretch by animateFloatAsState(
        targetValue = if (pressed) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "iosSwitchStretch",
    )
    val track by animateColorAsState(
        targetValue = when {
            checked && dark -> Color(0xFF30D158)
            checked -> Color(0xFF34C759)
            else -> Color(0xFF8E8E93).copy(alpha = if (dark) 0.36f else 0.22f)
        },
        label = "iosSwitchTrack",
    )
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(
                            value = checked,
                            enabled = enabled,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Switch,
                            onValueChange = { next ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCheckedChange(next)
                            },
                        )
                } else {
                    Modifier
                },
            )
            .size(64.dp, 28.dp)
            .clip(CircleShape)
            .background(track),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    val travel = (64.dp - 40.dp - 2.dp * 2).toPx()
                    val x = 2.dp.toPx() + travel * position
                    translationX = if (ltr) x else -x
                    transformOrigin = TransformOrigin(if (checked == ltr) 1f else 0f, 0.5f)
                    scaleX = stretch
                }
                .size(40.dp, 24.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
private fun SettingsSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val dark = colorScheme.background.luminance() < 0.5f
    val pillColor = if (dark) Color(0xFF3A3A3C) else Color.White

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(colorScheme.outline.copy(alpha = if (dark) 0.55f else 0.7f))
            .padding(2.dp),
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            label = "segmentedPillOffset",
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(1.dp, CircleShape)
                .clip(CircleShape)
                .background(pillColor),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(enabled = enabled) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index == selectedIndex) {
                            colorScheme.onBackground
                        } else {
                            colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsUpdateStrip(
    latestVersionName: String,
    onOpenUpdater: () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val coroutineScope = rememberCoroutineScope()
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var isApkDownloaded by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(colorScheme.primaryContainer.copy(alpha = 0.85f))
            .clickable(onClick = onOpenUpdater)
            .padding(horizontal = ROW_INSET, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = SfIcons.Download,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(ICON_SIZE),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.new_version_available),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Version $latestVersionName ready to install",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = {
                    val apkFile = UpdateManager.getApkFile(context, latestVersionName)
                    if (apkFile.exists() && apkFile.length() >= UpdateManager.MIN_VALID_APK_BYTES) {
                        UpdateManager.installApk(context, apkFile)
                    } else if (!isDownloading) {
                        isDownloading = true
                        downloadProgress = 0f
                        coroutineScope.launch {
                            val releaseResult = UpdateManager.fetchLatestRelease()
                            val release = releaseResult.getOrNull()
                            val apkUrl = release?.downloadUrl
                            if (release == null || apkUrl == null) {
                                isDownloading = false
                                downloadProgress = null
                                val message = releaseResult.exceptionOrNull()?.message
                                    ?: "No valid APK found for this release."
                                Toast.makeText(context, "Download error: $message", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val downloadResult = UpdateManager.downloadApk(
                                context = context,
                                apkUrl = apkUrl,
                                versionName = latestVersionName,
                                expectedDigest = release.digest,
                                onProgress = { progress -> downloadProgress = progress },
                            )
                            isDownloading = false
                            downloadResult.onSuccess { file ->
                                isApkDownloaded = true
                                UpdateManager.installApk(context, file)
                            }.onFailure { e ->
                                downloadProgress = null
                                Toast.makeText(context, "Download error: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                enabled = !isDownloading,
            ) {
                Text(
                    text = when {
                        isDownloading -> "${(downloadProgress?.let { (it * 100).toInt() } ?: 0)}%"
                        isApkDownloaded -> "Install"
                        else -> "Update"
                    },
                    maxLines = 1,
                )
            }
        }

        if (isDownloading && downloadProgress != null) {
            LinearProgressIndicator(
                progress = { downloadProgress ?: 0f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---- Helpers ----------------------------------------------------------------

@Composable
private fun rememberIsNetworkMetered(context: Context): Boolean? {
    val connectivityManager = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var metered by remember(connectivityManager) {
        mutableStateOf(runCatching { connectivityManager?.isActiveNetworkMetered }.getOrNull())
    }
    DisposableEffect(connectivityManager) {
        val cm = connectivityManager ?: return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                metered = runCatching { cm.isActiveNetworkMetered }.getOrNull()
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                metered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            }

            override fun onLost(network: Network) {
                metered = runCatching { cm.isActiveNetworkMetered }.getOrNull()
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }
    return metered
}

private fun AudioQuality.displayLabel(): String = when (this) {
    AudioQuality.AUTO -> "Auto"
    AudioQuality.HIGH -> "High"
    AudioQuality.LOW -> "Low"
}

private fun AudioQuality.detailLabel(): String = when (this) {
    AudioQuality.HIGH -> "Highest bitrate available for clearer audio"
    AudioQuality.AUTO -> "Adapts automatically to connection speed"
    AudioQuality.LOW -> "Saves data on slower or limited networks"
}
