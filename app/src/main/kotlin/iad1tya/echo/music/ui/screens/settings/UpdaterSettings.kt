package iad1tya.echo.music.ui.screens.settings

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.navigation.NavController
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.MainActivity
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.CheckForUpdatesKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.SwitchPreference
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

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(8.dp),
            )

            // Current Version Hero Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                ),
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(
                                    color = colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(16.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.update),
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wavyn Music v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Build ${BuildConfig.VERSION_CODE}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }

                        val (badgeText, badgeContainer, badgeContent) = when {
                            isChecking -> Triple(
                                "Checking",
                                colorScheme.secondaryContainer.copy(alpha = 0.8f),
                                colorScheme.onSecondaryContainer,
                            )
                            hasUpdate -> Triple(
                                "Update available",
                                colorScheme.primaryContainer,
                                colorScheme.onPrimaryContainer,
                            )
                            else -> Triple(
                                "Up to date",
                                Color(0xFF4CAF50).copy(alpha = 0.15f),
                                Color(0xFF4CAF50),
                            )
                        }

                        Surface(
                            color = badgeContainer,
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(badgeContent, CircleShape),
                                )
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeContent,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { checkForUpdateManually() },
                        enabled = !isChecking && !isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Checking for Updates...",
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.update),
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text(
                                text = "Check for Updates",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // In-App Update Card (when update is available)
            if (hasUpdate) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primaryContainer.copy(alpha = 0.42f),
                    ),
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = colorScheme.primary.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.update),
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "New Version Available",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = "Version v$availableVersion (Current: v${BuildConfig.VERSION_NAME})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.primary,
                                )
                            }
                        }

                        if (releaseNotes.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "What's New",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                )
                                releaseNotes.take(5).forEach { note ->
                                    Text(
                                        text = "• $note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (isDownloading && downloadProgress != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress!! },
                                    modifier = Modifier.fillMaxWidth(),
                                    strokeCap = StrokeCap.Round,
                                )
                                Text(
                                    text = "Downloading update: ${(downloadProgress!! * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.primary,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val version = availableVersion ?: return@Button
                                    val apkFile = UpdateManager.getApkFile(context, version)
                                    if (apkFile.exists() && apkFile.length() >= UpdateManager.MIN_VALID_APK_BYTES) {
                                        UpdateManager.installApk(context, apkFile)
                                    } else if (!isDownloading && downloadUrl != null) {
                                        downloadAndInstallApk(downloadUrl!!, version, apkDigest)
                                    }
                                },
                                enabled = !isDownloading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = when {
                                        isDownloading -> "Downloading... ${(downloadProgress?.let { (it * 100).toInt() } ?: 0)}%"
                                        isApkDownloaded -> "Install Update Now"
                                        else -> "Download & Install Update"
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            if (downloadUrl != null) {
                                OutlinedButton(
                                    onClick = {
                                        val browserIntent = Intent(Intent.ACTION_VIEW, downloadUrl!!.toUri()).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(browserIntent)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text("Download via Browser (Direct)")
                                }
                            }
                        }
                    }
                }
            }

            // Preferences section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Preferences",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                    ),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    SwitchPreference(
                        title = { Text(stringResource(R.string.check_for_updates)) },
                        description = "Automatically notify when a new release is available",
                        icon = { Icon(painterResource(R.drawable.update), null) },
                        checked = checkForUpdates,
                        onCheckedChange = onCheckForUpdatesChange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.updater),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                        fontWeight = FontWeight.Bold,
                    ),
                )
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
                containerColor = colorScheme.background.copy(alpha = 0.96f),
                scrolledContainerColor = colorScheme.surfaceContainerLow,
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
