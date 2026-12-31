package iad1tya.echo.music.ui.screens.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AppleMusicLyricsBlurKey
import iad1tya.echo.music.constants.DarkModeKey
import iad1tya.echo.music.constants.LiquidGlassEnabledKey
import iad1tya.echo.music.constants.LiquidGlassPerformanceKey
import iad1tya.echo.music.constants.LyricsAnimationStyle
import iad1tya.echo.music.constants.LyricsAnimationStyleKey
import iad1tya.echo.music.constants.LyricsClickKey
import iad1tya.echo.music.constants.LyricsGlowEffectKey
import iad1tya.echo.music.constants.LyricsLineSpacingKey
import iad1tya.echo.music.constants.LyricsScrollKey
import iad1tya.echo.music.constants.LyricsTextPositionKey
import iad1tya.echo.music.constants.LyricsTextSizeKey
import iad1tya.echo.music.constants.MaterialYouKey
import iad1tya.echo.music.constants.OldNavbarStyleKey
import iad1tya.echo.music.constants.PlayerBackgroundStyle
import iad1tya.echo.music.constants.PlayerBackgroundStyleKey
import iad1tya.echo.music.constants.PureBlackMiniPlayerKey
import iad1tya.echo.music.constants.SliderStyle
import iad1tya.echo.music.constants.SliderStyleKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.PlayerSliderTrack
import iad1tya.echo.music.ui.component.WaveformSeekbar
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import me.saket.squiggles.SquigglySlider
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 72 } }
    val supportsDynamicColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Theme
    val (darkMode, onDarkModeChange) = rememberEnumPreference(
        DarkModeKey,
        defaultValue = DarkMode.AUTO,
    )
    val (pureBlackMiniPlayer, onPureBlackMiniPlayerChange) = rememberPreference(
        PureBlackMiniPlayerKey,
        defaultValue = false,
    )
    val (dynamicColors, onDynamicColorsChange) = rememberPreference(
        MaterialYouKey,
        defaultValue = false,
    )

    // Liquid Glass
    val (liquidGlassEnabled, onLiquidGlassEnabledChange) = rememberPreference(
        LiquidGlassEnabledKey,
        defaultValue = true,
    )
    val (liquidGlassPerformance, onLiquidGlassPerformanceChange) = rememberPreference(
        LiquidGlassPerformanceKey,
        defaultValue = false,
    )
    val (oldNavbarStyle, onOldNavbarStyleChange) = rememberPreference(
        OldNavbarStyleKey,
        defaultValue = false,
    )

    // Player & Lyrics
    val (playerBackground, onPlayerBackgroundChange) = rememberEnumPreference(
        PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.FLUID_MESH,
    )
    val (sliderStyle, onSliderStyleChange) = rememberEnumPreference(
        SliderStyleKey,
        defaultValue = SliderStyle.SQUIGGLY,
    )
    val (lyricsTextPosition, onLyricsTextPositionChange) = rememberEnumPreference(
        LyricsTextPositionKey,
        defaultValue = LyricsPosition.CENTER,
    )
    val (lyricsAnimationStyle, onLyricsAnimationStyleChange) = rememberEnumPreference(
        LyricsAnimationStyleKey,
        defaultValue = LyricsAnimationStyle.VIVIMUSIC_1,
    )
    val (appleMusicLyricsBlur, onAppleMusicLyricsBlurChange) = rememberPreference(
        AppleMusicLyricsBlurKey,
        defaultValue = true,
    )
    val (lyricsGlowEffect, onLyricsGlowEffectChange) = rememberPreference(
        LyricsGlowEffectKey,
        defaultValue = false,
    )
    val (lyricsClick, onLyricsClickChange) = rememberPreference(
        LyricsClickKey,
        defaultValue = true,
    )
    val (lyricsScroll, onLyricsScrollChange) = rememberPreference(
        LyricsScrollKey,
        defaultValue = true,
    )
    val (lyricsTextSize, onLyricsTextSizeChange) = rememberPreference(
        LyricsTextSizeKey,
        defaultValue = 20f,
    )
    val (lyricsLineSpacing, onLyricsLineSpacingChange) = rememberPreference(
        LyricsLineSpacingKey,
        defaultValue = 2f,
    )

    // Dialog states
    var showDarkModeDialog by rememberSaveable { mutableStateOf(false) }
    var showBackgroundDialog by rememberSaveable { mutableStateOf(false) }
    var showSliderDialog by rememberSaveable { mutableStateOf(false) }
    var showLyricsAlignDialog by rememberSaveable { mutableStateOf(false) }
    var showLyricsAnimDialog by rememberSaveable { mutableStateOf(false) }

    val darkOnLabel = stringResource(R.string.dark_mode_on)
    val darkOffLabel = stringResource(R.string.dark_mode_off)
    val darkAutoLabel = stringResource(R.string.dark_mode_auto)
    val darkModeLabel: (DarkMode) -> String = {
        when (it) {
            DarkMode.ON -> darkOnLabel
            DarkMode.OFF -> darkOffLabel
            DarkMode.AUTO -> darkAutoLabel
        }
    }

    val followThemeLabel = stringResource(R.string.follow_theme)
    val gradientLabel = stringResource(R.string.gradient)
    val backgroundLabel: (PlayerBackgroundStyle) -> String = {
        when (it) {
            PlayerBackgroundStyle.DEFAULT -> followThemeLabel
            PlayerBackgroundStyle.GRADIENT -> gradientLabel
            PlayerBackgroundStyle.BLUR -> "Blur"
            PlayerBackgroundStyle.GLOW_ANIMATED -> "Glow animated"
            PlayerBackgroundStyle.FLUID_MESH -> "Animated chroma"
        }
    }

    val defaultSliderLabel = stringResource(R.string.default_)
    val squigglySliderLabel = stringResource(R.string.squiggly)
    val slimSliderLabel = stringResource(R.string.slim)
    val sliderLabel: (SliderStyle) -> String = {
        when (it) {
            SliderStyle.DEFAULT -> defaultSliderLabel
            SliderStyle.SQUIGGLY -> squigglySliderLabel
            SliderStyle.SLIM -> slimSliderLabel
            SliderStyle.WAVEFORM -> "Waveform"
        }
    }

    val leftLabel = stringResource(R.string.left)
    val centerLabel = stringResource(R.string.center)
    val rightLabel = stringResource(R.string.right)
    val lyricsAlignLabel: (LyricsPosition) -> String = {
        when (it) {
            LyricsPosition.LEFT -> leftLabel
            LyricsPosition.CENTER -> centerLabel
            LyricsPosition.RIGHT -> rightLabel
        }
    }

    val lyricsAnimLabel: (LyricsAnimationStyle) -> String = {
        when (it) {
            LyricsAnimationStyle.NONE -> "None"
            LyricsAnimationStyle.FADE -> "Fade"
            LyricsAnimationStyle.GLOW -> "Glow"
            LyricsAnimationStyle.SLIDE -> "Slide"
            LyricsAnimationStyle.KARAOKE -> "Karaoke"
            LyricsAnimationStyle.APPLE -> "Apple"
            LyricsAnimationStyle.VIVIMUSIC_1 -> "Glowing words"
        }
    }

    if (showDarkModeDialog) {
        AppearanceOptionPickerDialog(
            title = stringResource(R.string.dark_mode),
            options = DarkMode.entries,
            selected = darkMode,
            labelFor = darkModeLabel,
            onSelect = {
                onDarkModeChange(it)
                showDarkModeDialog = false
            },
            onDismiss = { showDarkModeDialog = false },
        )
    }

    if (showBackgroundDialog) {
        AppearanceOptionPickerDialog(
            title = stringResource(R.string.player_background_style),
            options = PlayerBackgroundStyle.entries,
            selected = playerBackground,
            labelFor = backgroundLabel,
            onSelect = {
                onPlayerBackgroundChange(it)
                showBackgroundDialog = false
            },
            onDismiss = { showBackgroundDialog = false },
        )
    }

    if (showLyricsAlignDialog) {
        AppearanceOptionPickerDialog(
            title = stringResource(R.string.lyrics_text_position),
            options = LyricsPosition.entries,
            selected = lyricsTextPosition,
            labelFor = lyricsAlignLabel,
            onSelect = {
                onLyricsTextPositionChange(it)
                showLyricsAlignDialog = false
            },
            onDismiss = { showLyricsAlignDialog = false },
        )
    }

    if (showLyricsAnimDialog) {
        AppearanceOptionPickerDialog(
            title = "Lyrics animation",
            options = LyricsAnimationStyle.entries,
            selected = lyricsAnimationStyle,
            labelFor = lyricsAnimLabel,
            onSelect = {
                onLyricsAnimationStyleChange(it)
                showLyricsAnimDialog = false
            },
            onDismiss = { showLyricsAnimDialog = false },
        )
    }

    if (showSliderDialog) {
        Dialog(onDismissRequest = { showSliderDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surfaceVariant,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.player_slider_style),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SliderOptionTile(
                            label = stringResource(R.string.default_),
                            selected = sliderStyle == SliderStyle.DEFAULT,
                            onClick = {
                                onSliderStyleChange(SliderStyle.DEFAULT)
                                showSliderDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            var preview by remember { mutableFloatStateOf(0.5f) }
                            Slider(
                                value = preview,
                                valueRange = 0f..1f,
                                onValueChange = { preview = it },
                                colors = appearanceSliderColors(),
                            )
                        }
                        SliderOptionTile(
                            label = stringResource(R.string.squiggly),
                            selected = sliderStyle == SliderStyle.SQUIGGLY,
                            onClick = {
                                onSliderStyleChange(SliderStyle.SQUIGGLY)
                                showSliderDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            var preview by remember { mutableFloatStateOf(0.5f) }
                            SquigglySlider(
                                value = preview,
                                valueRange = 0f..1f,
                                onValueChange = { preview = it },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SliderOptionTile(
                            label = stringResource(R.string.slim),
                            selected = sliderStyle == SliderStyle.SLIM,
                            onClick = {
                                onSliderStyleChange(SliderStyle.SLIM)
                                showSliderDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            var preview by remember { mutableFloatStateOf(0.5f) }
                            Slider(
                                value = preview,
                                valueRange = 0f..1f,
                                onValueChange = { preview = it },
                                colors = appearanceSliderColors(),
                                thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                                track = { sliderState ->
                                    PlayerSliderTrack(
                                        sliderState = sliderState,
                                        colors = appearanceSliderColors(),
                                    )
                                },
                                modifier = Modifier.pointerInput(Unit) {
                                    detectTapGestures(onPress = {})
                                },
                            )
                        }
                        SliderOptionTile(
                            label = "Waveform",
                            selected = sliderStyle == SliderStyle.WAVEFORM,
                            onClick = {
                                onSliderStyleChange(SliderStyle.WAVEFORM)
                                showSliderDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            WaveformSeekbar(
                                position = 50000L,
                                duration = 100000L,
                                isPlaying = true,
                                onSeek = {},
                                showTimeLabels = false,
                                activeColor = colorScheme.onSurface,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        TextButton(onClick = { showSliderDialog = false }) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    }
                }
            }
        }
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

            BcPageTitle(text = stringResource(R.string.appearance))

            // 1. THEME
            BcSettingsGroup(
                header = "Theme",
                topSpacing = 8.dp,
            ) {
                BcSettingsRow(
                    title = stringResource(R.string.dark_mode),
                    value = darkModeLabel(darkMode),
                    iconPainter = painterResource(R.drawable.dark_mode),
                    showChevron = true,
                    onClick = { showDarkModeDialog = true },
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Pure black",
                    subtitle = "True OLED black for mini player",
                    iconPainter = painterResource(R.drawable.contrast),
                    checked = pureBlackMiniPlayer,
                    onCheckedChange = onPureBlackMiniPlayerChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Dynamic colors",
                    subtitle = if (supportsDynamicColors) {
                        "Match accent colors to your wallpaper"
                    } else {
                        "Requires Android 12 or later"
                    },
                    icon = Icons.Rounded.Palette,
                    checked = supportsDynamicColors && dynamicColors,
                    enabled = supportsDynamicColors,
                    onCheckedChange = onDynamicColorsChange,
                )
            }

            // 2. LIQUID GLASS
            BcSettingsGroup(
                header = "Liquid Glass",
            ) {
                BcToggleRow(
                    title = "Liquid Glass",
                    subtitle = "Refractive floating navigation & controls",
                    icon = Icons.Rounded.BlurOn,
                    checked = liquidGlassEnabled,
                    onCheckedChange = onLiquidGlassEnabledChange,
                )
                AnimatedVisibility(
                    visible = liquidGlassEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        BcRowDivider()
                        BcSubToggleRow(
                            title = "Performance mode",
                            subtitle = "Reduce blur passes for smoother battery life",
                            checked = liquidGlassPerformance,
                            onCheckedChange = onLiquidGlassPerformanceChange,
                        )
                    }
                }
                BcRowDivider()
                BcToggleRow(
                    title = "Old navbar",
                    subtitle = "Fall back to the classic bottom navigation bar",
                    iconPainter = painterResource(R.drawable.nav_bar),
                    checked = oldNavbarStyle,
                    onCheckedChange = onOldNavbarStyleChange,
                )
            }

            // 3. PLAYER & LYRICS
            BcSettingsGroup(
                header = "Player & Lyrics",
            ) {
                BcSettingsRow(
                    title = "Player background",
                    value = backgroundLabel(playerBackground),
                    icon = Icons.Rounded.Gradient,
                    showChevron = true,
                    onClick = { showBackgroundDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Slider style",
                    value = sliderLabel(sliderStyle),
                    icon = Icons.Rounded.Tune,
                    showChevron = true,
                    onClick = { showSliderDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Lyrics alignment",
                    value = lyricsAlignLabel(lyricsTextPosition),
                    iconPainter = painterResource(R.drawable.format_align_center),
                    showChevron = true,
                    onClick = { showLyricsAlignDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Lyrics animation",
                    value = lyricsAnimLabel(lyricsAnimationStyle),
                    icon = Icons.Rounded.Lyrics,
                    showChevron = true,
                    onClick = { showLyricsAnimDialog = true },
                )
                AnimatedVisibility(
                    visible = lyricsAnimationStyle == LyricsAnimationStyle.VIVIMUSIC_1,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        BcRowDivider()
                        BcSubToggleRow(
                            title = "Apple Music blur",
                            subtitle = "Progressive blur on inactive lyrics lines",
                            checked = appleMusicLyricsBlur,
                            onCheckedChange = onAppleMusicLyricsBlurChange,
                        )
                    }
                }
                BcRowDivider()
                BcToggleRow(
                    title = "Lyrics glow",
                    subtitle = "Subtle glow on the active line",
                    icon = Icons.Rounded.AutoAwesome,
                    checked = lyricsGlowEffect,
                    onCheckedChange = onLyricsGlowEffectChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Tap line to seek",
                    subtitle = "Jump playback to any synced lyric line",
                    icon = Icons.Rounded.Swipe,
                    checked = lyricsClick,
                    onCheckedChange = onLyricsClickChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Auto-scroll lyrics",
                    subtitle = "Follow the active line during playback",
                    icon = Icons.Rounded.ExpandMore,
                    checked = lyricsScroll,
                    onCheckedChange = onLyricsScrollChange,
                )
                BcRowDivider()
                BcSliderRow(
                    title = "Lyrics text size",
                    value = lyricsTextSize.coerceIn(12f, 40f),
                    valueRange = 12f..40f,
                    formattedValue = "${lyricsTextSize.coerceIn(12f, 40f).roundToInt()}sp",
                    onValueChange = { onLyricsTextSizeChange(it.roundToInt().toFloat().coerceIn(12f, 40f)) },
                )
                BcRowDivider(startInset = BitChordSettingsTokens.RowInset)
                BcSliderRow(
                    title = "Lyrics line spacing",
                    value = lyricsLineSpacing.coerceIn(0f, 24f),
                    valueRange = 0f..24f,
                    formattedValue = "${lyricsLineSpacing.coerceIn(0f, 24f).roundToInt()}dp",
                    onValueChange = { onLyricsLineSpacingChange(it.roundToInt().toFloat().coerceIn(0f, 24f)) },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = showCollapsedBarTitle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = stringResource(R.string.appearance),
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
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (showCollapsedBarTitle) {
                    colorScheme.background.copy(alpha = 0.94f)
                } else {
                    Color.Transparent
                },
                scrolledContainerColor = colorScheme.background.copy(alpha = 0.94f),
            ),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun SliderOptionTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .aspectRatio(1.1f)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            preview()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun <T> AppearanceOptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                options.forEachIndexed { index, option ->
                    val isSelected = option == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (index < options.lastIndex) {
                        BcRowDivider(startInset = 20.dp)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun appearanceSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.onSurface,
    activeTrackColor = MaterialTheme.colorScheme.onSurface,
    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
)

enum class DarkMode {
    ON,
    OFF,
    AUTO,
}

enum class NavigationTab {
    HOME,
    SEARCH,
    LIBRARY,
    PARTY,
}

enum class LyricsPosition {
    LEFT,
    CENTER,
    RIGHT,
}

enum class PlayerTextAlignment {
    SIDED,
    CENTER,
}
