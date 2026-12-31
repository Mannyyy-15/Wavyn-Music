package iad1tya.echo.music.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AudioNormalizationKey
import iad1tya.echo.music.constants.AudioQuality
import iad1tya.echo.music.constants.AudioQualityMobileKey
import iad1tya.echo.music.constants.AudioQualityWifiKey
import iad1tya.echo.music.constants.CrossfadeDurationKey
import iad1tya.echo.music.constants.CrossfadeEnabledKey
import iad1tya.echo.music.constants.CrossfadeGaplessKey
import iad1tya.echo.music.constants.DjAutomixBassSwapKey
import iad1tya.echo.music.constants.DjAutomixDurationKey
import iad1tya.echo.music.constants.DjAutomixEnabledKey
import iad1tya.echo.music.constants.DjAutomixSkipOutroSilenceKey
import iad1tya.echo.music.constants.HistoryDuration
import iad1tya.echo.music.constants.PauseOnMute
import iad1tya.echo.music.constants.PersistentQueueKey
import iad1tya.echo.music.constants.ProEqEnabledKey
import iad1tya.echo.music.constants.ResumeOnBluetoothConnectKey
import iad1tya.echo.music.constants.SeekExtraSeconds
import iad1tya.echo.music.constants.SkipSilenceKey
import iad1tya.echo.music.constants.SmartTrackBufferingKey
import iad1tya.echo.music.constants.StatsForNerdsEnabledKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.menu.EqualizerDialog
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 72 } }

    // Audio Quality
    val (audioQualityWifi, onAudioQualityWifiChange) = rememberEnumPreference(
        AudioQualityWifiKey,
        defaultValue = AudioQuality.HIGH,
    )
    val (audioQualityMobile, onAudioQualityMobileChange) = rememberEnumPreference(
        AudioQualityMobileKey,
        defaultValue = AudioQuality.AUTO,
    )
    val (audioNormalization, onAudioNormalizationChange) = rememberPreference(
        AudioNormalizationKey,
        defaultValue = true,
    )
    val (smartTrackBuffering, onSmartTrackBufferingChange) = rememberPreference(
        SmartTrackBufferingKey,
        defaultValue = false,
    )
    val (proEqEnabled, onProEqEnabledChange) = rememberPreference(
        ProEqEnabledKey,
        defaultValue = false,
    )

    // Transitions & Automix
    val (djAutomixEnabled, onDjAutomixEnabledChange) = rememberPreference(
        DjAutomixEnabledKey,
        defaultValue = false,
    )
    val (djAutomixDuration, onDjAutomixDurationChange) = rememberPreference(
        DjAutomixDurationKey,
        defaultValue = 8f,
    )
    val (djAutomixBassSwap, onDjAutomixBassSwapChange) = rememberPreference(
        DjAutomixBassSwapKey,
        defaultValue = true,
    )
    val (djAutomixSkipOutroSilence, onDjAutomixSkipOutroSilenceChange) = rememberPreference(
        DjAutomixSkipOutroSilenceKey,
        defaultValue = true,
    )
    val (crossfadeEnabled, onCrossfadeEnabledChange) = rememberPreference(
        CrossfadeEnabledKey,
        defaultValue = false,
    )
    val (crossfadeDuration, onCrossfadeDurationChange) = rememberPreference(
        CrossfadeDurationKey,
        defaultValue = 4f,
    )
    val (crossfadeGapless, onCrossfadeGaplessChange) = rememberPreference(
        CrossfadeGaplessKey,
        defaultValue = true,
    )

    // Playback
    val (skipSilence, onSkipSilenceChange) = rememberPreference(
        SkipSilenceKey,
        defaultValue = false,
    )
    val (persistentQueue, onPersistentQueueChange) = rememberPreference(
        PersistentQueueKey,
        defaultValue = true,
    )
    val (resumeOnBluetooth, onResumeOnBluetoothChange) = rememberPreference(
        ResumeOnBluetoothConnectKey,
        defaultValue = false,
    )
    val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(
        PauseOnMute,
        defaultValue = false,
    )
    val (seekExtraSeconds, onSeekExtraSecondsChange) = rememberPreference(
        SeekExtraSeconds,
        defaultValue = false,
    )
    val (historyDuration, onHistoryDurationChange) = rememberPreference(
        HistoryDuration,
        defaultValue = 30f,
    )
    val (statsForNerdsEnabled, onStatsForNerdsEnabledChange) = rememberPreference(
        StatsForNerdsEnabledKey,
        defaultValue = false,
    )

    // Dialog states
    var showWifiQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showMobileQualityDialog by rememberSaveable { mutableStateOf(false) }
    var showEqualizerDialog by rememberSaveable { mutableStateOf(false) }

    val autoLabel = stringResource(R.string.audio_quality_auto)
    val highLabel = stringResource(R.string.audio_quality_high)
    val lowLabel = stringResource(R.string.audio_quality_low)
    val qualityLabel: (AudioQuality) -> String = { quality ->
        when (quality) {
            AudioQuality.AUTO -> autoLabel
            AudioQuality.HIGH -> highLabel
            AudioQuality.LOW -> lowLabel
        }
    }

    if (showWifiQualityDialog) {
        PlayerOptionPickerDialog(
            title = "Wi-Fi Audio Quality",
            options = AudioQuality.entries,
            selected = audioQualityWifi,
            labelFor = qualityLabel,
            onSelect = {
                onAudioQualityWifiChange(it)
                showWifiQualityDialog = false
            },
            onDismiss = { showWifiQualityDialog = false },
        )
    }

    if (showMobileQualityDialog) {
        PlayerOptionPickerDialog(
            title = "Mobile Data Audio Quality",
            options = AudioQuality.entries,
            selected = audioQualityMobile,
            labelFor = qualityLabel,
            onSelect = {
                onAudioQualityMobileChange(it)
                showMobileQualityDialog = false
            },
            onDismiss = { showMobileQualityDialog = false },
        )
    }

    if (showEqualizerDialog) {
        EqualizerDialog(onDismiss = { showEqualizerDialog = false })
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

            BcPageTitle(text = "Playback")

            // 1. AUDIO QUALITY
            BcSettingsGroup(
                header = "Audio Quality",
                topSpacing = 8.dp,
            ) {
                BcSettingsRow(
                    title = "On Wi-Fi",
                    value = qualityLabel(audioQualityWifi),
                    icon = Icons.Rounded.Wifi,
                    showChevron = true,
                    onClick = { showWifiQualityDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "On mobile data",
                    value = qualityLabel(audioQualityMobile),
                    icon = Icons.Rounded.SignalCellularAlt,
                    showChevron = true,
                    onClick = { showMobileQualityDialog = true },
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Loudness normalization",
                    subtitle = "Balance perceived volume across tracks",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    checked = audioNormalization,
                    onCheckedChange = onAudioNormalizationChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Smart track buffering",
                    subtitle = "Pre-buffer more audio to prevent pauses",
                    icon = Icons.Rounded.Speed,
                    checked = smartTrackBuffering,
                    onCheckedChange = onSmartTrackBufferingChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Pro EQ",
                    subtitle = "Gain staging and cleaner output response",
                    icon = Icons.Rounded.Equalizer,
                    checked = proEqEnabled,
                    onCheckedChange = onProEqEnabledChange,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = stringResource(R.string.equalizer),
                    subtitle = "Bands, bass boost & virtualizer presets",
                    icon = Icons.Rounded.Tune,
                    showChevron = true,
                    onClick = { showEqualizerDialog = true },
                )
            }

            // 2. TRANSITIONS & AUTOMIX
            BcSettingsGroup(
                header = "Transitions & Automix",
                footer = if (djAutomixEnabled) {
                    "Automix overrides standard crossfade while enabled."
                } else {
                    null
                },
            ) {
                BcToggleRow(
                    title = "Automix",
                    subtitle = "DJ-style bass-swap & smooth phrase blends",
                    badge = "BETA",
                    icon = Icons.Rounded.AutoAwesome,
                    checked = djAutomixEnabled,
                    onCheckedChange = onDjAutomixEnabledChange,
                )

                AnimatedVisibility(
                    visible = djAutomixEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        BcRowDivider()
                        BcSliderRow(
                            title = "Automix duration",
                            value = djAutomixDuration.coerceIn(4f, 12f),
                            valueRange = 4f..12f,
                            steps = 7,
                            formattedValue = "${djAutomixDuration.coerceIn(4f, 12f).roundToInt()}s",
                            onValueChange = { onDjAutomixDurationChange(it.roundToInt().toFloat().coerceIn(4f, 12f)) },
                            modifier = Modifier.padding(start = BitChordSettingsTokens.TextInset - BitChordSettingsTokens.RowInset),
                        )
                        BcRowDivider()
                        BcSubToggleRow(
                            title = "Bass swap",
                            subtitle = "Swap low frequencies cleanly during blends",
                            checked = djAutomixBassSwap,
                            onCheckedChange = onDjAutomixBassSwapChange,
                        )
                        BcRowDivider()
                        BcSubToggleRow(
                            title = "Skip outro silence",
                            subtitle = "Start blending before quiet song endings",
                            checked = djAutomixSkipOutroSilence,
                            onCheckedChange = onDjAutomixSkipOutroSilenceChange,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !djAutomixEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        BcRowDivider()
                        BcToggleRow(
                            title = "Crossfade",
                            subtitle = "Smooth equal-power transition between tracks",
                            icon = Icons.Rounded.GraphicEq,
                            checked = crossfadeEnabled,
                            onCheckedChange = onCrossfadeEnabledChange,
                        )

                        AnimatedVisibility(
                            visible = crossfadeEnabled,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column {
                                BcRowDivider()
                                BcSliderRow(
                                    title = "Crossfade duration",
                                    value = crossfadeDuration.coerceIn(1f, 12f),
                                    valueRange = 1f..12f,
                                    steps = 10,
                                    formattedValue = "${crossfadeDuration.coerceIn(1f, 12f).roundToInt()}s",
                                    onValueChange = { onCrossfadeDurationChange(it.roundToInt().toFloat().coerceIn(1f, 12f)) },
                                    modifier = Modifier.padding(start = BitChordSettingsTokens.TextInset - BitChordSettingsTokens.RowInset),
                                )
                                BcRowDivider()
                                BcSubToggleRow(
                                    title = "Gapless same-album tracks",
                                    subtitle = "Keep consecutive album tracks seamless",
                                    checked = crossfadeGapless,
                                    onCheckedChange = onCrossfadeGaplessChange,
                                )
                            }
                        }
                    }
                }
            }

            // 3. PLAYBACK
            BcSettingsGroup(
                header = "Playback",
            ) {
                BcToggleRow(
                    title = stringResource(R.string.skip_silence),
                    icon = Icons.Rounded.FastForward,
                    checked = skipSilence,
                    onCheckedChange = onSkipSilenceChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.persistent_queue),
                    subtitle = stringResource(R.string.persistent_queue_desc),
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    checked = persistentQueue,
                    onCheckedChange = onPersistentQueueChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Resume on Bluetooth connect",
                    subtitle = "Continue playback when headphones reconnect",
                    icon = Icons.Rounded.Bluetooth,
                    checked = resumeOnBluetooth,
                    onCheckedChange = onResumeOnBluetoothChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Pause on mute",
                    subtitle = "Pause automatically when volume hits zero",
                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                    checked = pauseOnMute,
                    onCheckedChange = onPauseOnMuteChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.seek_seconds_addup),
                    subtitle = stringResource(R.string.seek_seconds_addup_description),
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    checked = seekExtraSeconds,
                    onCheckedChange = onSeekExtraSecondsChange,
                )
                BcRowDivider()
                BcSliderRow(
                    title = stringResource(R.string.history_duration),
                    subtitle = "Seconds before a track counts as played",
                    icon = Icons.Rounded.History,
                    value = historyDuration.coerceIn(3f, 60f),
                    valueRange = 3f..60f,
                    formattedValue = "${historyDuration.coerceIn(3f, 60f).roundToInt()}s",
                    onValueChange = { onHistoryDurationChange(it.roundToInt().toFloat().coerceIn(3f, 60f)) },
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Stats for nerds",
                    subtitle = "Show codec, bitrate & stream metadata",
                    icon = Icons.Rounded.Info,
                    checked = statsForNerdsEnabled,
                    onCheckedChange = onStatsForNerdsEnabledChange,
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
                        text = "Playback",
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
private fun <T> PlayerOptionPickerDialog(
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
                            .padding(horizontal = 20.dp, vertical = 14.dp),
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
