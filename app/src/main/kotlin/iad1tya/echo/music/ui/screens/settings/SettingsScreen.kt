package iad1tya.echo.music.ui.screens.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavController
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.Material3SettingsGroup
import iad1tya.echo.music.ui.component.Material3SettingsItem
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.UpdateManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    latestVersionName: String,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val isAndroid12OrLater = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val hasUpdate = latestVersionName != BuildConfig.VERSION_NAME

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Proper clearance below TopAppBar + status bar
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(8.dp),
            )

            // Update Banner (shown only when a newer version is available)
            if (hasUpdate) {
                val coroutineScope = rememberCoroutineScope()
                var releaseNotes by remember { mutableStateOf<List<String>>(emptyList()) }
                var downloadProgress by remember { mutableStateOf<Float?>(null) }
                var isApkDownloaded by remember { mutableStateOf(false) }
                var isDownloading by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    UpdateManager.fetchLatestRelease().onSuccess { release ->
                        releaseNotes = release.releaseNotes
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = colorScheme.primaryContainer,
                    ),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BadgedBox(badge = { Badge(containerColor = colorScheme.error) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Update,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.new_version_available),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Version $latestVersionName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }

                        if (isDownloading && downloadProgress != null) {
                            LinearProgressIndicator(
                                progress = { downloadProgress!! },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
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
                                            if (release == null) {
                                                isDownloading = false
                                                downloadProgress = null
                                                Toast.makeText(
                                                    context,
                                                    "Download error: ${releaseResult.exceptionOrNull()?.message ?: "Failed to fetch release"}",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                                return@launch
                                            }
                                            if (apkUrl == null) {
                                                isDownloading = false
                                                downloadProgress = null
                                                Toast.makeText(
                                                    context,
                                                    "No valid APK found for this release.",
                                                    Toast.LENGTH_LONG,
                                                ).show()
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
                                                Toast.makeText(
                                                    context,
                                                    "Download error: ${e.message}",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isDownloading,
                            ) {
                                Text(
                                    when {
                                        isDownloading -> "${(downloadProgress?.let { (it * 100).toInt() } ?: 0)}%"
                                        isApkDownloaded -> "Install"
                                        else -> stringResource(R.string.download_update)
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val browserIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        UpdateManager.RELEASES_PAGE_URL.toUri(),
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    context.startActivity(browserIntent)
                                },
                            ) {
                                Text("Browser")
                            }
                        }

                        if (releaseNotes.isNotEmpty()) {
                            HorizontalDivider(
                                color = colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                            )
                            Text(
                                text = stringResource(R.string.release_notes),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onPrimaryContainer,
                            )
                            releaseNotes.take(6).forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }

            // 1. Playback & Experience (Top Priority)
            Material3SettingsGroup(
                title = "Playback & Experience",
                items = listOf(
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.PlayArrow),
                        title = { Text(stringResource(R.string.player_and_audio)) },
                        description = { Text("Audio quality, effects & playback") },
                        onClick = { navController.navigate("settings/player") },
                    ),
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Palette),
                        title = { Text(stringResource(R.string.appearance)) },
                        description = { Text("Theme, colors & player layout") },
                        onClick = { navController.navigate("settings/appearance") },
                    ),
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Language),
                        title = { Text(stringResource(R.string.content)) },
                        description = { Text("Language, filters & lyrics") },
                        onClick = { navController.navigate("settings/content") },
                    ),
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.AutoAwesome),
                        title = { Text("AI Lyrics Translation") },
                        description = { Text("Translate lyrics using AI providers") },
                        onClick = { navController.navigate("settings/ai") },
                    ),
                ),
            )

            // 2. Data & Storage
            Material3SettingsGroup(
                title = "Data & Backup",
                items = listOf(
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Storage),
                        title = { Text(stringResource(R.string.storage)) },
                        description = { Text("Downloads, cache & storage limits") },
                        onClick = { navController.navigate("settings/storage") },
                    ),
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.SettingsBackupRestore),
                        title = { Text(stringResource(R.string.backup_restore)) },
                        description = { Text("Export or restore your library") },
                        onClick = { navController.navigate("settings/backup_restore") },
                    ),
                ),
            )

            // 3. Privacy & Help
            Material3SettingsGroup(
                title = "Privacy & Diagnostics",
                items = listOf(
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Security),
                        title = { Text(stringResource(R.string.privacy)) },
                        description = { Text("History, pause & tracking controls") },
                        onClick = { navController.navigate("settings/privacy") },
                    ),
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.BugReport),
                        title = { Text("Diagnostics & Bug Report") },
                        description = { Text("Network checks & crash logs") },
                        onClick = { navController.navigate("settings/diagnostics") },
                    ),
                ),
            )

            // 4. App & System
            val systemItems = buildList {
                if (isAndroid12OrLater) {
                    add(
                        Material3SettingsItem(
                            icon = rememberVectorPainter(Icons.Rounded.Link),
                            title = { Text(stringResource(R.string.default_links)) },
                            description = { Text("Open supported music links in Wavyn") },
                            onClick = {
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                                        "package:${context.packageName}".toUri(),
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        R.string.open_app_settings_error,
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            },
                        )
                    )
                }
                add(
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Update),
                        title = { Text(stringResource(R.string.updater)) },
                        description = {
                            Text(
                                if (hasUpdate) "New version v$latestVersionName ready"
                                else "Up to date (v${BuildConfig.VERSION_NAME})"
                            )
                        },
                        onClick = { navController.navigate("settings/updater") },
                    )
                )
                add(
                    Material3SettingsItem(
                        icon = rememberVectorPainter(Icons.Rounded.Info),
                        title = { Text(stringResource(R.string.about)) },
                        description = { Text("Version, credits & licenses") },
                        onClick = { navController.navigate("settings/about") },
                    )
                )
            }
            Material3SettingsGroup(
                title = "App & System",
                items = systemItems,
            )

            Text(
                text = "Wavyn Music v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
            )
        }

        // Clean solid top bar matching theme background (no laggy per-frame blur)
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings),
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
