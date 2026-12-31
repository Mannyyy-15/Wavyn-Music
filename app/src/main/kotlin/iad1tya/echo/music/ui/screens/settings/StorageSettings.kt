package iad1tya.echo.music.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.media3.datasource.cache.SimpleCache
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.imageLoader
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.MaxImageCacheSizeKey
import iad1tya.echo.music.constants.MaxSongCacheSizeKey
import iad1tya.echo.music.extensions.tryOrNull
import iad1tya.echo.music.ui.component.ActionPromptDialog
import iad1tya.echo.music.ui.component.DefaultDialog
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.ui.utils.formatFileSize
import iad1tya.echo.music.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoilApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StorageSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val imageDiskCache = context.imageLoader.diskCache
    val playerCache = LocalPlayerConnection.current?.service?.playerCache
    val downloadCache = LocalPlayerConnection.current?.service?.downloadCache
    val colorScheme = MaterialTheme.colorScheme

    if (imageDiskCache == null || playerCache == null || downloadCache == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(color = colorScheme.onSurface)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Connecting to storage service…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.storage),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background,
                    scrolledContainerColor = colorScheme.surface.copy(alpha = 0.96f),
                    titleContentColor = colorScheme.onBackground,
                ),
                scrollBehavior = scrollBehavior,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
        return
    }

    StorageSettingsContent(
        navController = navController,
        scrollBehavior = scrollBehavior,
        imageDiskCache = imageDiskCache,
        playerCache = playerCache,
        downloadCache = downloadCache,
    )
}

@OptIn(ExperimentalCoilApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun StorageSettingsContent(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    imageDiskCache: DiskCache,
    playerCache: SimpleCache,
    downloadCache: SimpleCache,
) {
    val colorScheme = MaterialTheme.colorScheme
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 100 } }

    val (maxImageCacheSize, onMaxImageCacheSizeChange) = rememberPreference(MaxImageCacheSizeKey, 512)
    val (maxSongCacheSize, onMaxSongCacheSizeChange) = rememberPreference(MaxSongCacheSizeKey, 1024)

    var clearCacheDialog by remember { mutableStateOf(false) }
    var clearDownloads by remember { mutableStateOf(false) }
    var clearImageCacheDialog by remember { mutableStateOf(false) }
    var songCacheSizeDialog by remember { mutableStateOf(false) }
    var imageCacheSizeDialog by remember { mutableStateOf(false) }

    var imageCacheSize by remember { mutableStateOf(imageDiskCache.size) }
    var playerCacheSize by remember { mutableStateOf(tryOrNull { playerCache.cacheSpace } ?: 0L) }
    var downloadCacheSize by remember { mutableStateOf(tryOrNull { downloadCache.cacheSpace } ?: 0L) }

    val imageCacheProgress by animateFloatAsState(
        targetValue = if (imageDiskCache.maxSize > 0L) {
            (imageCacheSize.toFloat() / imageDiskCache.maxSize.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        },
        label = "imageCacheProgress",
    )
    val maxSongCacheBytes = if (maxSongCacheSize > 0) maxSongCacheSize * 1024L * 1024L else 0L
    val playerCacheProgress by animateFloatAsState(
        targetValue = if (maxSongCacheBytes > 0L) {
            (playerCacheSize.toFloat() / maxSongCacheBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        },
        label = "playerCacheProgress",
    )

    LaunchedEffect(maxImageCacheSize) {
        if (maxImageCacheSize == 0) coroutineScope.launch(Dispatchers.IO) { imageDiskCache.clear() }
    }
    LaunchedEffect(maxSongCacheSize) {
        if (maxSongCacheSize == 0) coroutineScope.launch(Dispatchers.IO) {
            playerCache.keys.forEach { playerCache.removeResource(it) }
        }
    }
    LaunchedEffect(imageDiskCache) { while (isActive) { delay(500); imageCacheSize = imageDiskCache.size } }
    LaunchedEffect(playerCache) { while (isActive) { delay(500); playerCacheSize = tryOrNull { playerCache.cacheSpace } ?: 0L } }
    LaunchedEffect(downloadCache) { while (isActive) { delay(500); downloadCacheSize = tryOrNull { downloadCache.cacheSpace } ?: 0L } }

    // ── Dialogs ──────────────────────────────────────────────────────────────

    if (clearDownloads) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_all_downloads),
            onDismiss = { clearDownloads = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) { downloadCache.keys.forEach { downloadCache.removeResource(it) } }
                clearDownloads = false
            },
            onCancel = { clearDownloads = false },
            content = { Text(stringResource(R.string.clear_downloads_dialog)) },
        )
    }
    if (clearCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_song_cache),
            onDismiss = { clearCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) { playerCache.keys.forEach { playerCache.removeResource(it) } }
                clearCacheDialog = false
            },
            onCancel = { clearCacheDialog = false },
            content = { Text(stringResource(R.string.clear_song_cache_dialog)) },
        )
    }
    if (clearImageCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_image_cache),
            onDismiss = { clearImageCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) { imageDiskCache.clear() }
                clearImageCacheDialog = false
            },
            onCancel = { clearImageCacheDialog = false },
            content = { Text(stringResource(R.string.clear_image_cache_dialog)) },
        )
    }

    val songCacheSizes = listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192, -1)
    val imageCacheSizes = listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192)

    if (songCacheSizeDialog) {
        CacheSizePickerDialog(
            title = stringResource(R.string.max_cache_size),
            sizes = songCacheSizes,
            selectedSize = maxSongCacheSize,
            onSelect = { size ->
                onMaxSongCacheSizeChange(size)
                songCacheSizeDialog = false
            },
            onDismiss = { songCacheSizeDialog = false },
        )
    }

    if (imageCacheSizeDialog) {
        CacheSizePickerDialog(
            title = stringResource(R.string.max_cache_size),
            sizes = imageCacheSizes,
            selectedSize = maxImageCacheSize,
            onSelect = { size ->
                onMaxImageCacheSizeChange(size)
                imageCacheSizeDialog = false
            },
            onDismiss = { imageCacheSizeDialog = false },
        )
    }

    // ── Screen content ────────────────────────────────────────────────────────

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

            BcPageTitle(stringResource(R.string.storage))

            // 1-card summary header (no boxy icons)
            BcSettingsGroup(topSpacing = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StorageSummaryCell(
                        value = formatFileSize(downloadCacheSize),
                        label = "Downloaded",
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(34.dp)
                            .background(colorScheme.outline.copy(alpha = 0.45f)),
                    )
                    StorageSummaryCell(
                        value = formatFileSize(playerCacheSize),
                        label = stringResource(R.string.song_cache),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(34.dp)
                            .background(colorScheme.outline.copy(alpha = 0.45f)),
                    )
                    StorageSummaryCell(
                        value = formatFileSize(imageCacheSize),
                        label = stringResource(R.string.image_cache),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ── Downloads ─────────────────────────────────────────────────────
            BcSettingsGroup(header = "Downloads") {
                BcSettingsRow(
                    title = stringResource(R.string.downloaded_songs),
                    icon = Icons.Rounded.Download,
                    value = formatFileSize(downloadCacheSize),
                )
                BcRowDivider(startInset = 16.dp)
                BcDestructiveRow(
                    label = stringResource(R.string.clear_all_downloads),
                    onClick = { clearDownloads = true },
                )
            }

            // ── Song Cache ────────────────────────────────────────────────────
            BcSettingsGroup(header = "Song Cache") {
                BcSettingsRow(
                    title = stringResource(R.string.song_cache),
                    icon = Icons.Rounded.LibraryMusic,
                    value = when {
                        maxSongCacheSize == 0 -> stringResource(R.string.disable)
                        maxSongCacheSize == -1 -> formatFileSize(playerCacheSize)
                        else -> "${formatFileSize(playerCacheSize)} / ${formatFileSize(maxSongCacheSize * 1024 * 1024L)}"
                    },
                )
                if (maxSongCacheSize > 0) {
                    LinearProgressIndicator(
                        progress = { playerCacheProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .padding(start = BitChordSettingsTokens.TextInset, end = 16.dp),
                        color = colorScheme.onSurface,
                        trackColor = colorScheme.onSurface.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round,
                    )
                    Spacer(Modifier.height(14.dp))
                }
                BcRowDivider()
                BcSettingsRow(
                    title = stringResource(R.string.max_cache_size),
                    icon = Icons.Rounded.Storage,
                    value = when (maxSongCacheSize) {
                        0 -> stringResource(R.string.disable)
                        -1 -> stringResource(R.string.unlimited)
                        else -> formatFileSize(maxSongCacheSize * 1024 * 1024L)
                    },
                    showChevron = true,
                    onClick = { songCacheSizeDialog = true },
                )
                BcRowDivider(startInset = 16.dp)
                BcDestructiveRow(
                    label = stringResource(R.string.clear_song_cache),
                    onClick = { clearCacheDialog = true },
                )
            }

            // ── Image Cache ───────────────────────────────────────────────────
            BcSettingsGroup(header = "Image Cache") {
                BcSettingsRow(
                    title = stringResource(R.string.image_cache),
                    iconPainter = painterResource(R.drawable.insert_photo),
                    value = if (maxImageCacheSize == 0) {
                        stringResource(R.string.disable)
                    } else {
                        "${formatFileSize(imageCacheSize)} / ${formatFileSize(imageDiskCache.maxSize)}"
                    },
                )
                if (maxImageCacheSize > 0) {
                    LinearProgressIndicator(
                        progress = { imageCacheProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .padding(start = BitChordSettingsTokens.TextInset, end = 16.dp),
                        color = colorScheme.onSurface,
                        trackColor = colorScheme.onSurface.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round,
                    )
                    Spacer(Modifier.height(14.dp))
                }
                BcRowDivider()
                BcSettingsRow(
                    title = stringResource(R.string.max_cache_size),
                    icon = Icons.Rounded.Storage,
                    value = if (maxImageCacheSize == 0) {
                        stringResource(R.string.disable)
                    } else {
                        formatFileSize(maxImageCacheSize * 1024 * 1024L)
                    },
                    showChevron = true,
                    onClick = { imageCacheSizeDialog = true },
                )
                BcRowDivider(startInset = 16.dp)
                BcDestructiveRow(
                    label = stringResource(R.string.clear_image_cache),
                    onClick = { clearImageCacheDialog = true },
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
                        text = stringResource(R.string.storage),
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
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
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

@Composable
private fun StorageSummaryCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CacheSizePickerDialog(
    title: String,
    sizes: List<Int>,
    selectedSize: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
                sizes.forEachIndexed { index, size ->
                    val selected = size == selectedSize
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(size) }
                            .background(
                                if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                else Color.Transparent,
                                RoundedCornerShape(10.dp),
                            )
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (size) {
                                0 -> stringResource(R.string.disable)
                                -1 -> stringResource(R.string.unlimited)
                                else -> formatFileSize(size * 1024 * 1024L)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    if (index < sizes.lastIndex) {
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
