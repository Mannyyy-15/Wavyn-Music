package iad1tya.echo.music.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import iad1tya.echo.music.LocalDownloadUtil
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.UpdateNotificationsEnabledKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.DiagnosticsCenter
import iad1tya.echo.music.utils.rememberPreference
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val playerConnection = LocalPlayerConnection.current
    val downloadUtil = LocalDownloadUtil.current

    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val queueSize = playerConnection?.player?.mediaItemCount ?: 0
    val isPlaying = playerConnection?.player?.isPlaying ?: false
    val currentPosition = playerConnection?.player?.currentPosition ?: 0L
    val downloadCount by downloadUtil.downloads.map { it.size }.collectAsState(initial = 0)

    val (updateNotificationsEnabled, onUpdateNotificationsEnabled) = rememberPreference(
        UpdateNotificationsEnabledKey,
        true,
    )

    var showLogs by remember { mutableStateOf(false) }
    var logRefreshTick by remember { mutableStateOf(0) }
    val logSnapshot = remember(logRefreshTick) { DiagnosticsCenter.snapshot() }
    val logLineCount = remember(logSnapshot) {
        if (logSnapshot.isBlank()) 0 else logSnapshot.lines().size
    }

    val reportText = remember(currentSong, queueSize, isPlaying, currentPosition, downloadCount, logRefreshTick) {
        DiagnosticsCenter.buildReport(
            context = context,
            extraSections = listOf(
                "Playback" to "isPlaying=$isPlaying\npositionMs=$currentPosition\nqueueSize=$queueSize\ncurrentSong=${currentSong?.song?.id ?: "none"}",
                "Downloads" to "activeDownloads=$downloadCount",
                "Build" to "brand=${Build.BRAND}\nmodel=${Build.MODEL}\ndevice=${Build.DEVICE}",
            ),
        )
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
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(2.dp),
            )

            BcPageTitle("Diagnostics")

            // Session status
            BcSettingsGroup(
                header = "Session status",
                topSpacing = 6.dp,
            ) {
                BcSettingsRow(
                    title = "Playback",
                    subtitle = "Queue: $queueSize · Song: ${currentSong?.song?.id ?: "none"}",
                    value = if (isPlaying) "Playing" else "Idle",
                    icon = Icons.Rounded.GraphicEq,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Active downloads",
                    value = downloadCount.toString(),
                    icon = Icons.Rounded.Download,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Device",
                    subtitle = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                    value = Build.MODEL,
                    icon = Icons.Rounded.PhoneAndroid,
                )
            }

            // Actions & troubleshooting
            BcSettingsGroup(
                header = "Troubleshooting",
                footer = "Recent logs are captured in-memory for this app session.",
            ) {
                BcToggleRow(
                    title = "Update notifications",
                    subtitle = "Keep update channel alerts enabled for troubleshooting update issues",
                    iconPainter = painterResource(R.drawable.update),
                    checked = updateNotificationsEnabled,
                    onCheckedChange = onUpdateNotificationsEnabled,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Copy diagnostics report",
                    subtitle = "Copy full report with playback state and recent logs",
                    iconPainter = painterResource(R.drawable.content_copy),
                    showChevron = true,
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Wavyn Diagnostics", reportText))
                        Toast.makeText(context, "Diagnostics report copied", Toast.LENGTH_SHORT).show()
                    },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Share diagnostics report",
                    subtitle = "Share report text to Telegram, Discord, email, or notes",
                    iconPainter = painterResource(R.drawable.share),
                    showChevron = true,
                    onClick = {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Wavyn Music Diagnostics")
                                    putExtra(Intent.EXTRA_TEXT, reportText)
                                },
                                "Share diagnostics",
                            )
                        )
                    },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Troubleshoot network",
                    subtitle = "Open network help and Cloudflare Private DNS setup",
                    iconPainter = painterResource(R.drawable.wifi_proxy),
                    showChevron = true,
                    onClick = { navController.navigate("settings/network_troubleshoot") },
                )
            }

            // In-memory session log viewer
            BcSettingsGroup(header = "Recent logs") {
                BcSettingsRow(
                    title = if (showLogs) "Hide session logs" else "View session logs",
                    subtitle = if (logLineCount == 0) "No logs captured yet" else "$logLineCount lines in memory",
                    icon = Icons.Rounded.Terminal,
                    trailing = {
                        Icon(
                            imageVector = if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        if (!showLogs) logRefreshTick++
                        showLogs = !showLogs
                    },
                )

                if (showLogs) {
                    BcRowDivider(startInset = BitChordSettingsTokens.RowInset)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 300.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 12.dp),
                    ) {
                        Text(
                            text = logSnapshot.ifBlank { "No captured logs yet." },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            ),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    BcRowDivider()
                    BcSettingsRow(
                        title = "Refresh logs",
                        icon = Icons.Rounded.Refresh,
                        onClick = { logRefreshTick++ },
                    )
                    BcRowDivider()
                    BcSettingsRow(
                        title = "Copy logs only",
                        iconPainter = painterResource(R.drawable.content_copy),
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                    "Wavyn Session Logs",
                                    logSnapshot.ifBlank { "No captured logs yet." },
                                )
                            )
                            Toast.makeText(context, "Session logs copied", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                if (showCollapsedBarTitle) {
                    Text(
                        text = "Diagnostics & Bug Report",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colorScheme.onBackground,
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
}
