package iad1tya.echo.music.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.echo.innertube.CloudflareDnsResolver
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.MaterialYouKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.Material3SettingsGroup
import iad1tya.echo.music.ui.component.Material3SettingsItem
import iad1tya.echo.music.ui.component.fetchReleaseNotesText
import iad1tya.echo.music.ui.utils.backToMain
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.rememberVectorPainter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    latestVersionName: String,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val isAndroid12OrLater = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val (enableMaterialYou) = iad1tya.echo.music.utils.rememberPreference(MaterialYouKey, defaultValue = false)

    Column(
        Modifier
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top
                )
            )
        )

        // New Version Available - Show at top with release notes
        if (latestVersionName != BuildConfig.VERSION_NAME) {
            val coroutineScope = rememberCoroutineScope()
            var releaseNotes by remember { mutableStateOf<List<String>>(emptyList()) }
            var downloadProgress by remember { mutableStateOf<Float?>(null) }
            var downloadedApkUri by remember { mutableStateOf<android.net.Uri?>(null) }
            var isDownloading by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                releaseNotes = fetchReleaseNotesText()
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    BadgedBox(
                        badge = { Badge() }
                    ) {
                        Icon(
                            painter = rememberVectorPainter(Icons.Rounded.Update),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.new_version_available),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Version $latestVersionName",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Show progress bar if downloading
                    if (isDownloading && downloadProgress != null) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { downloadProgress!! },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${(downloadProgress!! * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(
                        onClick = {
                            val downloadDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
                            val apkFile = java.io.File(downloadDir, "Wavyn-Music-v$latestVersionName.apk")
                            val launchInstaller: (java.io.File) -> Unit = { file ->
                                if (!iad1tya.echo.music.utils.UpdateVerifier.verifyApkSignature(context, file)) {
                                    file.delete()
                                    android.widget.Toast.makeText(context, "Update file signature does not match this app. Download was rejected.", android.widget.Toast.LENGTH_LONG).show()
                                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                                    android.widget.Toast.makeText(context, "Please allow 'Install unknown apps' to install update", android.widget.Toast.LENGTH_LONG).show()
                                    val permIntent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                        data = android.net.Uri.parse("package:${context.packageName}")
                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(permIntent)
                                } else {
                                    val apkUri = androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.FileProvider",
                                        file
                                    )
                                    downloadedApkUri = apkUri
                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    val resolveList = context.packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                                    for (resolveInfo in resolveList) {
                                        context.grantUriPermission(resolveInfo.activityInfo.packageName, apkUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    try {
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(context, "Error opening installer: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            }

                            if (apkFile.exists() && apkFile.length() > 1024 * 1024) {
                                launchInstaller(apkFile)
                            } else if (!isDownloading) {
                                // Start download
                                isDownloading = true
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        // Fetch latest release info
                                        val client = okhttp3.OkHttpClient.Builder()
                                            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                                            .readTimeout(10, java.util.concurrent.TimeUnit.MINUTES)
                                            .followRedirects(true)
                                            .followSslRedirects(true)
                                            .build()
                                        val request = okhttp3.Request.Builder()
                                            .url("https://api.github.com/repos/Mannyyy-15/Wavyn-Music/releases/latest")
                                            .header("User-Agent", "Wavyn-Music-App")
                                            .build()

                                        val response = client.newCall(request).execute()
                                        val json = org.json.JSONObject(response.body?.string() ?: "{}")
                                        val assets = json.optJSONArray("assets")

                                        var downloadUrl: String? = null
                                        var apkDigest: String? = null
                                        if (assets != null) {
                                            val arch = BuildConfig.ARCHITECTURE
                                            val apkAssets = (0 until assets.length()).map { assets.getJSONObject(it) }
                                                .filter { it.optString("name", "").endsWith(".apk", ignoreCase = true) }
                                            val matched = apkAssets.firstOrNull { it.optString("name", "").contains(arch, ignoreCase = true) }
                                                ?: apkAssets.firstOrNull { it.optString("name", "").contains("universal", ignoreCase = true) }
                                                ?: apkAssets.firstOrNull { !it.optString("name", "").contains("arm", ignoreCase = true) && !it.optString("name", "").contains("x86", ignoreCase = true) }
                                                ?: apkAssets.firstOrNull()
                                            downloadUrl = matched?.optString("browser_download_url")
                                            apkDigest = matched?.optString("digest")?.takeIf { it.isNotBlank() }
                                        }

                                        if (downloadUrl != null && !iad1tya.echo.music.utils.UpdateVerifier.isAllowedDownloadUrl(downloadUrl)) {
                                            downloadUrl = null
                                            apkDigest = null
                                        }

                                        if (downloadUrl != null) {
                                            // Download APK
                                            val apkRequest = okhttp3.Request.Builder().url(downloadUrl).header("User-Agent", "Wavyn-Music-App").build()
                                            val apkResponse = client.newCall(apkRequest).execute()
                                            if (!apkResponse.isSuccessful) {
                                                throw java.io.IOException("HTTP download error: ${apkResponse.code}")
                                            }
                                            val body = apkResponse.body

                                            if (body != null) {
                                                val contentLength = body.contentLength()
                                                val inputStream = body.byteStream()

                                                val tempFile = java.io.File(downloadDir, "Wavyn-Music-update.apk.tmp")
                                                if (tempFile.exists()) tempFile.delete()
                                                if (apkFile.exists()) apkFile.delete()

                                                java.io.FileOutputStream(tempFile).use { outputStream ->
                                                    inputStream.use { input ->
                                                        val buffer = ByteArray(32768)
                                                        var bytesRead: Int
                                                        var totalBytesRead = 0L

                                                        while (input.read(buffer).also { bytesRead = it } != -1) {
                                                            outputStream.write(buffer, 0, bytesRead)
                                                            totalBytesRead += bytesRead

                                                            if (contentLength > 0) {
                                                                val progress = (totalBytesRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                                                (context as? android.app.Activity)?.runOnUiThread {
                                                                    downloadProgress = progress
                                                                }
                                                            }
                                                        }
                                                        outputStream.flush()
                                                    }
                                                }
                                                if (tempFile.length() < 1024 * 1024) {
                                                    tempFile.delete()
                                                    throw java.io.IOException("File download incomplete")
                                                }
                                                if (!iad1tya.echo.music.utils.UpdateVerifier.verifyHash(tempFile, apkDigest)) {
                                                    tempFile.delete()
                                                    throw java.io.IOException("Update file hash does not match the release. Download was rejected.")
                                                }
                                                if (!tempFile.renameTo(apkFile)) {
                                                    tempFile.delete()
                                                    throw java.io.IOException("Could not save update file")
                                                }

                                                (context as? android.app.Activity)?.runOnUiThread {
                                                    isDownloading = false
                                                    launchInstaller(apkFile)
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        (context as? android.app.Activity)?.runOnUiThread {
                                            isDownloading = false
                                            downloadProgress = null
                                            android.widget.Toast.makeText(context, "Download error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isDownloading
                    ) {
                        Text(
                            when {
                                isDownloading -> "Downloading... ${(downloadProgress?.let { (it * 100).toInt() } ?: 0)}%"
                                downloadedApkUri != null -> "Install Update"
                                else -> stringResource(R.string.download_update)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/Mannyyy-15/Wavyn-Music/releases/latest")).apply {
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(browserIntent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Download via Browser")
                    }

                    // Release Notes Section
                    if (releaseNotes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.release_notes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        releaseNotes.forEach { note ->
                            Text(
                                text = "â€¢ $note",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // User Interface Section
        Material3SettingsGroup(
            title = stringResource(R.string.settings_section_ui),
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Palette),
                    title = { Text(stringResource(R.string.appearance)) },
                    onClick = { navController.navigate("settings/appearance") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Player & Audio - Separate
        Material3SettingsGroup(
            title = stringResource(R.string.settings_section_player_content),
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.PlayArrow),
                    title = { Text(stringResource(R.string.player_and_audio)) },
                    onClick = { navController.navigate("settings/player") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Content - Separate
        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Language),
                    title = { Text(stringResource(R.string.content)) },
                    onClick = { navController.navigate("settings/content") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // AI - Separate
        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.AutoAwesome),
                    title = { Text("AI for Lyrics Translation") },
                    onClick = { navController.navigate("settings/ai") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Privacy - Separate
        Material3SettingsGroup(
            title = stringResource(R.string.settings_section_privacy),
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Security),
                    title = { Text(stringResource(R.string.privacy)) },
                    onClick = { navController.navigate("settings/privacy") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Diagnostics - Separate
        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.BugReport),
                    title = { Text("Diagnostics & Bug Report") },
                    onClick = { navController.navigate("settings/diagnostics") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Storage - Separate
        Material3SettingsGroup(
            title = stringResource(R.string.settings_section_storage),
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Storage),
                    title = { Text(stringResource(R.string.storage)) },
                    onClick = { navController.navigate("settings/storage") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Backup & Restore - Separate
        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.SettingsBackupRestore),
                    title = { Text(stringResource(R.string.backup_restore)) },
                    onClick = { navController.navigate("settings/backup_restore") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Default Links - Separate (if Android 12+)
        if (isAndroid12OrLater) {
            Material3SettingsGroup(
                title = stringResource(R.string.settings_section_system),
                items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Link),
                    title = { Text(stringResource(R.string.default_links)) },
                    onClick = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                                    "package:${context.packageName}".toUri()
                                )
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                when (e) {
                                    is ActivityNotFoundException -> {
                                        Toast.makeText(
                                            context,
                                            R.string.open_app_settings_error,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }

                                    is SecurityException -> {
                                        Toast.makeText(
                                            context,
                                            R.string.open_app_settings_error,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }

                                    else -> {
                                        Toast.makeText(
                                            context,
                                            R.string.open_app_settings_error,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        }
                    )
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Updater - Separate
        Material3SettingsGroup(
            title = if (!isAndroid12OrLater) stringResource(R.string.settings_section_system) else null,
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Update),
                    title = { Text(stringResource(R.string.updater)) },
                    onClick = { navController.navigate("settings/updater") }
                )
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        // About - Separate
        Material3SettingsGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = rememberVectorPainter(Icons.Rounded.Info),
                    title = { Text(stringResource(R.string.about)) },
                    onClick = { navController.navigate("settings/about") }
                )
            )
        )


        Spacer(modifier = Modifier.height(16.dp))
    }

    Box {
        // Blurred gradient background
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .zIndex(10f)
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.graphicsLayer {
                            renderEffect = android.graphics.RenderEffect.createBlurEffect(
                                25f,
                                25f,
                                android.graphics.Shader.TileMode.CLAMP
                            ).asComposeRenderEffect()
                        }
                    } else {
                        Modifier
                    }
                )
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
                            Color.Transparent
                        )
                    )
                )
        )

        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    androidx.compose.material3.Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.zIndex(11f)
        )
    }
}
