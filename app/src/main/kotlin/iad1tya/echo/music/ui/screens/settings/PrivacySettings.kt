package iad1tya.echo.music.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import iad1tya.echo.music.LocalDatabase
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.DisableScreenshotKey
import iad1tya.echo.music.constants.PauseListenHistoryKey
import iad1tya.echo.music.constants.PauseSearchHistoryKey
import iad1tya.echo.music.constants.ShareAnalyticsKey
import iad1tya.echo.music.ui.component.DefaultDialog
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference

private data class PrivacyPermissionInfo(
    val permission: String,
    val name: String,
    val description: String,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 100 } }

    val (pauseListenHistory, onPauseListenHistoryChange) = rememberPreference(
        key = PauseListenHistoryKey,
        defaultValue = false,
    )
    val (pauseSearchHistory, onPauseSearchHistoryChange) = rememberPreference(
        key = PauseSearchHistoryKey,
        defaultValue = false,
    )
    val (disableScreenshot, onDisableScreenshotChange) = rememberPreference(
        key = DisableScreenshotKey,
        defaultValue = false,
    )
    val (shareAnalytics, onShareAnalyticsChange) = rememberPreference(
        key = ShareAnalyticsKey,
        defaultValue = true,
    )

    var showClearListenHistoryDialog by remember { mutableStateOf(false) }
    var showClearSearchHistoryDialog by remember { mutableStateOf(false) }

    val permissions = remember {
        buildList {
            add(
                PrivacyPermissionInfo(
                    permission = Manifest.permission.RECORD_AUDIO,
                    name = "Microphone",
                    description = "Used for beat-synced music haptics.",
                    icon = Icons.Rounded.Mic,
                ),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.POST_NOTIFICATIONS,
                        name = "Notifications",
                        description = "Used to show playback controls and updates.",
                        icon = Icons.Rounded.Notifications,
                    ),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.BLUETOOTH_CONNECT,
                        name = "Bluetooth",
                        description = "Required to connect to Bluetooth audio devices.",
                        icon = Icons.Rounded.Bluetooth,
                    ),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.READ_MEDIA_AUDIO,
                        name = "Storage",
                        description = "Required to access local audio files on your device.",
                        icon = Icons.Rounded.Storage,
                    ),
                )
            } else {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.READ_EXTERNAL_STORAGE,
                        name = "Storage",
                        description = "Required to access local audio files on your device.",
                        icon = Icons.Rounded.Storage,
                    ),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.NEARBY_WIFI_DEVICES,
                        name = "Nearby devices",
                        description = "Used to discover Cast devices on your Wi-Fi network.",
                        icon = Icons.Rounded.Wifi,
                    ),
                )
            } else {
                add(
                    PrivacyPermissionInfo(
                        permission = Manifest.permission.ACCESS_FINE_LOCATION,
                        name = "Location",
                        description = "Used to discover Cast devices on your network.",
                        icon = Icons.Rounded.LocationOn,
                    ),
                )
            }
        }
    }

    if (showClearListenHistoryDialog) {
        DefaultDialog(
            onDismiss = { showClearListenHistoryDialog = false },
            content = {
                Text(
                    text = stringResource(R.string.clear_listen_history_confirm),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            },
            buttons = {
                TextButton(onClick = { showClearListenHistoryDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        showClearListenHistoryDialog = false
                        database.query { clearListenHistory() }
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (showClearSearchHistoryDialog) {
        DefaultDialog(
            onDismiss = { showClearSearchHistoryDialog = false },
            content = {
                Text(
                    text = stringResource(R.string.clear_search_history_confirm),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 18.dp),
                )
            },
            buttons = {
                TextButton(onClick = { showClearSearchHistoryDialog = false }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
                TextButton(
                    onClick = {
                        showClearSearchHistoryDialog = false
                        database.query { clearSearchHistory() }
                    },
                ) {
                    Text(text = stringResource(android.R.string.ok))
                }
            },
        )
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
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
                    .height(2.dp),
            )

            BcPageTitle(stringResource(R.string.privacy))

            // ── History ───────────────────────────────────────────────────────
            BcSettingsGroup(
                header = "History",
                topSpacing = 2.dp,
            ) {
                BcToggleRow(
                    title = stringResource(R.string.pause_listen_history),
                    iconPainter = painterResource(R.drawable.history),
                    checked = pauseListenHistory,
                    onCheckedChange = onPauseListenHistoryChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.pause_search_history),
                    iconPainter = painterResource(R.drawable.search_off),
                    checked = pauseSearchHistory,
                    onCheckedChange = onPauseSearchHistoryChange,
                )
                BcRowDivider(startInset = 16.dp)
                BcDestructiveRow(
                    label = stringResource(R.string.clear_listen_history),
                    onClick = { showClearListenHistoryDialog = true },
                )
                BcRowDivider(startInset = 16.dp)
                BcDestructiveRow(
                    label = stringResource(R.string.clear_search_history),
                    onClick = { showClearSearchHistoryDialog = true },
                )
            }

            // ── Permissions ───────────────────────────────────────────────────
            BcSettingsGroup(
                header = "Permissions",
                footer = "Tap any permission to manage it in system settings.",
            ) {
                permissions.forEachIndexed { index, perm ->
                    val isGranted = ContextCompat.checkSelfPermission(
                        context,
                        perm.permission,
                    ) == PackageManager.PERMISSION_GRANTED
                    BcSettingsRow(
                        title = perm.name,
                        subtitle = perm.description,
                        icon = perm.icon,
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BcBadge(
                                    text = if (isGranted) "Granted" else "Denied",
                                    tint = if (isGranted) Color(0xFF34C759) else Color(0xFFFF453A),
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                    if (index < permissions.lastIndex) {
                        BcRowDivider()
                    }
                }
            }

            // ── Data & Security ───────────────────────────────────────────────
            BcSettingsGroup(header = "Data & Security") {
                BcToggleRow(
                    title = "Share anonymous usage data",
                    subtitle = "Send crash reports and basic usage statistics to help fix bugs.",
                    iconPainter = painterResource(R.drawable.security),
                    checked = shareAnalytics,
                    onCheckedChange = onShareAnalyticsChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.disable_screenshot),
                    subtitle = stringResource(R.string.disable_screenshot_desc),
                    iconPainter = painterResource(R.drawable.screenshot),
                    checked = disableScreenshot,
                    onCheckedChange = onDisableScreenshotChange,
                )
            }

            Spacer(Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = showCollapsedBarTitle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = stringResource(R.string.privacy),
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
                        painterResource(R.drawable.arrow_back),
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
}
