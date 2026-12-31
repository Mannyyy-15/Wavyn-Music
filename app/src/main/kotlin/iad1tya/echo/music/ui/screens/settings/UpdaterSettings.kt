package iad1tya.echo.music.ui.screens.settings

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.navigation.NavController
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.MainActivity
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.CheckForUpdatesKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.UpdateManager
import iad1tya.echo.music.utils.rememberPreference
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdaterScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val (checkForUpdates, onCheckForUpdatesChange) = rememberPreference(CheckForUpdatesKey, true)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    var isChecking by remember { mutableStateOf(false) }
    var availableVersion by remember { mutableStateOf<String?>(null) }
    var downloadUrl by remember { mutableStateOf<String?>(null) }
    var apkDigest by remember { mutableStateOf<String?>(null) }
    var releaseNotes by remember { mutableStateOf<List<String>>(emptyList()) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var isApkDownloaded by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }

    val hasUpdate = availableVersion != null && availableVersion != BuildConfig.VERSION_NAME

    fun downloadAndInstallApk(apkUrl: String, versionName: String, expectedDigest: String?) {
        isDownloading = true
        downloadProgress = 0f
        coroutineScope.launch {
            val result = UpdateManager.downloadApk(
                context = context,
                apkUrl = apkUrl,
                versionName = versionName,
                expectedDigest = expectedDigest,
                onProgress = { progress -> downloadProgress = progress },
            )
            isDownloading = false
            result.onSuccess { apkFile ->
                isApkDownloaded = true
                UpdateManager.installApk(context, apkFile)
            }.onFailure { e ->
                downloadProgress = null
                Toast.makeText(context, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun checkForUpdateManually() {
        isChecking = true
        coroutineScope.launch {
            val result = UpdateManager.fetchLatestRelease()
            isChecking = false
            result.onSuccess { release ->
                if (UpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, release.versionName)) {
                    availableVersion = release.versionName
                    downloadUrl = release.downloadUrl
                    apkDigest = release.digest
                    releaseNotes = release.releaseNotes
                    showUpdateNotification(context, release.versionName)
                    Toast.makeText(context, "New version ${release.versionName} available!", Toast.LENGTH_LONG).show()
                } else {
                    availableVersion = null
                    Toast.makeText(context, "You're on the latest version (v${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { e ->
                val message = e.message ?: "Network error"
                if (message == "HTTP 404") {
                    Toast.makeText(context, "You're on the latest version (v${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
                } else if (message.startsWith("HTTP ")) {
                    Toast.makeText(context, "Unable to check for updates ($message)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Unable to check for updates: $message", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdateManually()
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

            BcPageTitle(stringResource(R.string.updater))

            val (statusLabel, statusTint) = when {
                isChecking -> "Checking" to colorScheme.onSurfaceVariant
                hasUpdate -> "Update available" to colorScheme.primary
                else -> "Up to date" to Color(0xFF34C759)
            }

            // Current version group
            BcSettingsGroup(
                header = "Current version",
                topSpacing = 6.dp,
            ) {
                BcSettingsRow(
                    title = "Wavyn Music v${BuildConfig.VERSION_NAME}",
                    subtitle = "Build ${BuildConfig.VERSION_CODE}",
                    iconPainter = painterResource(R.drawable.update),
                    trailing = {
                        BcBadge(
                            text = statusLabel,
                            tint = statusTint,
                        )
                    },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = if (isChecking) "Checking for updates..." else "Check for updates",
                    subtitle = if (isChecking) "Contacting release server" else "Manually verify if a newer version is available",
                    leadingContent = if (isChecking) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    } else null,
                    icon = if (!isChecking) Icons.Rounded.Refresh else null,
                    enabled = !isChecking && !isDownloading,
                    showChevron = !isChecking,
                    onClick = { checkForUpdateManually() },
                )
            }

            // Available update group
            if (hasUpdate) {
                BcSettingsGroup(header = "Update available") {
                    BcSettingsRow(
                        title = "Version v$availableVersion",
                        subtitle = "Current: v${BuildConfig.VERSION_NAME}",
                        badge = "New",
                        icon = Icons.Rounded.NewReleases,
                    )

                    if (releaseNotes.isNotEmpty()) {
                        BcRowDivider(startInset = BitChordSettingsTokens.RowInset)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 12.dp),
                        ) {
                            Text(
                                text = "What's new",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                            releaseNotes.take(5).forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                        }
                    }

                    if (isDownloading && downloadProgress != null) {
                        BcRowDivider(startInset = BitChordSettingsTokens.RowInset)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 12.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { downloadProgress!! },
                                color = colorScheme.onSurface,
                                trackColor = colorScheme.onSurface.copy(alpha = 0.16f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Downloading update: ${(downloadProgress!! * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    BcRowDivider()
                    BcSettingsRow(
                        title = when {
                            isDownloading -> "Downloading... ${(downloadProgress?.let { (it * 100).toInt() } ?: 0)}%"
                            isApkDownloaded -> "Install update now"
                            else -> "Download & install update"
                        },
                        subtitle = if (isApkDownloaded) "Ready to install v$availableVersion" else "Downloads directly inside Wavyn Music",
                        icon = Icons.Rounded.Download,
                        enabled = !isDownloading,
                        showChevron = !isDownloading,
                        onClick = {
                            val version = availableVersion
                            if (version != null) {
                                val apkFile = UpdateManager.getApkFile(context, version)
                                if (apkFile.exists() && apkFile.length() >= UpdateManager.MIN_VALID_APK_BYTES) {
                                    UpdateManager.installApk(context, apkFile)
                                } else if (!isDownloading && downloadUrl != null) {
                                    downloadAndInstallApk(downloadUrl!!, version, apkDigest)
                                } else if (!isDownloading) {
                                    Toast.makeText(
                                        context,
                                        "No APK attached to v$version yet. Opening releases page…",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                    val browserIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        UpdateManager.RELEASES_PAGE_URL.toUri(),
                                    ).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(browserIntent)
                                }
                            }
                        },
                    )

                    if (downloadUrl != null) {
                        BcRowDivider()
                        BcSettingsRow(
                            title = "Download via browser",
                            subtitle = "Open direct download link",
                            icon = Icons.Rounded.OpenInBrowser,
                            showChevron = true,
                            onClick = {
                                val browserIntent = Intent(Intent.ACTION_VIEW, downloadUrl!!.toUri()).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(browserIntent)
                            },
                        )
                    }
                }
            }

            // Preferences group
            BcSettingsGroup(header = "Preferences") {
                BcToggleRow(
                    title = stringResource(R.string.check_for_updates),
                    subtitle = "Automatically notify when a new release is available",
                    iconPainter = painterResource(R.drawable.update),
                    checked = checkForUpdates,
                    onCheckedChange = onCheckForUpdatesChange,
                )
            }

            Spacer(Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                if (showCollapsedBarTitle) {
                    Text(
                        text = stringResource(R.string.updater),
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

private fun showUpdateNotification(context: Context, version: String) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            "updates",
            "App Updates",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifications for app updates"
            enableLights(true)
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(channel)
    }

    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("openSettings", true)
    }

    val pendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val largeIcon = runCatching {
        android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.wavyn_logo_new)
    }.getOrNull()
    val notification = NotificationCompat.Builder(context, "updates")
        .setSmallIcon(R.drawable.small_icon)
        .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
        .setContentTitle("Wavyn Music Update Available")
        .setContentText("Version $version is now available")
        .setStyle(
            NotificationCompat.BigTextStyle()
                .bigText("A new version ($version) of Wavyn Music is available. Tap to download and install.")
        )
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    notificationManager.notify(1001, notification)
}
