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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import iad1tya.echo.music.constants.Eq10BandEnabledKey
import iad1tya.echo.music.constants.Eq10BandGainsKey
import iad1tya.echo.music.constants.Eq10BandPresetKey
import iad1tya.echo.music.constants.EqAutoEqProfileTextKey
import iad1tya.echo.music.constants.EqPreampDbKey
import iad1tya.echo.music.constants.HistoryDuration
import iad1tya.echo.music.constants.LoudnessNormSpeakerBypassKey
import iad1tya.echo.music.constants.PauseOnMute
import iad1tya.echo.music.constants.PersistentQueueKey
import iad1tya.echo.music.constants.ProEqEnabledKey
import iad1tya.echo.music.constants.ResumeOnBluetoothConnectKey
import iad1tya.echo.music.constants.SeekExtraSeconds
import iad1tya.echo.music.constants.ShowBestPartKey
import iad1tya.echo.music.constants.SkipSilenceKey
import iad1tya.echo.music.constants.SmartTrackBufferingKey
import iad1tya.echo.music.constants.StatsForNerdsEnabledKey
import iad1tya.echo.music.constants.VisualizerStyle
import iad1tya.echo.music.constants.VisualizerStyleKey
import iad1tya.echo.music.playback.audio.AutoEqParser
import iad1tya.echo.music.playback.audio.EqLayout
import iad1tya.echo.music.playback.audio.EqPreset
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.menu.EqualizerDialog
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import java.util.Locale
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
    val (loudnessNormSpeakerBypass, onLoudnessNormSpeakerBypassChange) = rememberPreference(
        LoudnessNormSpeakerBypassKey,
        defaultValue = false,
    )
    val (smartTrackBuffering, onSmartTrackBufferingChange) = rememberPreference(
        SmartTrackBufferingKey,
        defaultValue = false,
    )
    val (proEqEnabled, onProEqEnabledChange) = rememberPreference(
        ProEqEnabledKey,
        defaultValue = false,
    )

    // 10-Band Parametric Equalizer
    val (eq10BandEnabled, onEq10BandEnabledChange) = rememberPreference(
        Eq10BandEnabledKey,
        defaultValue = false,
    )
    val (eq10BandPresetName, onEq10BandPresetNameChange) = rememberPreference(
        Eq10BandPresetKey,
        defaultValue = "FLAT",
    )
    val (eq10BandGainsEncoded, onEq10BandGainsEncodedChange) = rememberPreference(
        Eq10BandGainsKey,
        defaultValue = "0,0,0,0,0,0,0,0,0,0",
    )
    val (eqPreampDb, onEqPreampDbChange) = rememberPreference(
        EqPreampDbKey,
        defaultValue = 0f,
    )
    val (eqAutoEqProfileText, onEqAutoEqProfileTextChange) = rememberPreference(
        EqAutoEqProfileTextKey,
        defaultValue = "",
    )
    val selectedEqPreset = remember(eq10BandPresetName) {
        EqPreset.entries.firstOrNull { it.name == eq10BandPresetName } ?: EqPreset.CUSTOM
    }
    var localBandGains by remember {
        mutableStateOf(EqLayout.decodeGains(eq10BandGainsEncoded))
    }
    LaunchedEffect(eq10BandGainsEncoded) {
        localBandGains = EqLayout.decodeGains(eq10BandGainsEncoded)
    }
    var localPreampDb by remember {
        mutableFloatStateOf(eqPreampDb.coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB))
    }
    LaunchedEffect(eqPreampDb) {
        localPreampDb = eqPreampDb.coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB)
    }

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

    // Player extras (relocated from the 3-dot menu by priority)
    val (showBestPart, onShowBestPartChange) = rememberPreference(
        ShowBestPartKey,
        defaultValue = true,
    )
    val (visualizerStyle, onVisualizerStyleChange) = rememberEnumPreference(
        VisualizerStyleKey,
        defaultValue = VisualizerStyle.HIDDEN,
    )
    var showVisualizerStyleDialog by remember { mutableStateOf(false) }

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
    var showEqPresetDialog by rememberSaveable { mutableStateOf(false) }
    var showAutoEqImportDialog by rememberSaveable { mutableStateOf(false) }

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

    if (showEqPresetDialog) {
        PlayerOptionPickerDialog(
            title = "10-Band EQ Preset",
            options = EqPreset.entries,
            selected = selectedEqPreset,
            labelFor = { it.displayName },
            onSelect = { preset ->
                onEq10BandPresetNameChange(preset.name)
                if (preset != EqPreset.CUSTOM) {
                    val presetGains = preset.gainsDb.copyOf()
                    val recommendedPreamp = EqLayout.recommendedPreampDb(presetGains)
                        .coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB)
                    localBandGains = presetGains
                    localPreampDb = recommendedPreamp
                    onEq10BandGainsEncodedChange(EqLayout.encodeGains(presetGains))
                    onEqPreampDbChange(recommendedPreamp)
                    onEqAutoEqProfileTextChange("")
                }
                showEqPresetDialog = false
            },
            onDismiss = { showEqPresetDialog = false },
        )
    }

    if (showAutoEqImportDialog) {
        AutoEqImportDialog(
            initialText = eqAutoEqProfileText,
            onApply = { rawText, gainsDb, preampDb ->
                val clampedPreamp = preampDb.coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB)
                localBandGains = gainsDb
                localPreampDb = clampedPreamp
                onEqAutoEqProfileTextChange(rawText)
                onEq10BandGainsEncodedChange(EqLayout.encodeGains(gainsDb))
                onEqPreampDbChange(clampedPreamp)
                onEq10BandPresetNameChange(EqPreset.CUSTOM.name)
                showAutoEqImportDialog = false
            },
            onDismiss = { showAutoEqImportDialog = false },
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
                    title = "Bypass loudness norm on speaker",
                    subtitle = "Disable volume leveling when using built-in speakers",
                    icon = Icons.Rounded.Speaker,
                    checked = loudnessNormSpeakerBypass,
                    onCheckedChange = onLoudnessNormSpeakerBypassChange,
                    enabled = audioNormalization,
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

            // 1B. 10-BAND PARAMETRIC EQUALIZER
            BcSettingsGroup(
                header = "10-Band Parametric Equalizer",
                footer = "Adjust individual frequency bands or import an AutoEQ profile. Selecting a preset applies its recommended preamp to prevent clipping.",
            ) {
                BcToggleRow(
                    title = "Enable 10-band EQ",
                    subtitle = "Precision parametric EQ with preamp gain",
                    icon = Icons.Rounded.GraphicEq,
                    checked = eq10BandEnabled,
                    onCheckedChange = onEq10BandEnabledChange,
                )

                AnimatedVisibility(
                    visible = eq10BandEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    val activeAutoEqFilterCount = remember(eqAutoEqProfileText) {
                        if (eqAutoEqProfileText.isBlank()) {
                            0
                        } else {
                            AutoEqParser.parse(eqAutoEqProfileText)?.filters?.size ?: 0
                        }
                    }

                    Column {
                        BcRowDivider()
                        BcSettingsRow(
                            title = "Preset",
                            value = selectedEqPreset.displayName,
                            icon = Icons.Rounded.Tune,
                            showChevron = true,
                            onClick = { showEqPresetDialog = true },
                        )
                        BcRowDivider()
                        BcSliderRow(
                            title = "Preamp",
                            subtitle = "Headroom before peak limiting",
                            value = localPreampDb.coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB),
                            valueRange = EqLayout.MIN_PREAMP_DB..EqLayout.MAX_PREAMP_DB,
                            formattedValue = formatDbValue(localPreampDb),
                            onValueChange = { raw ->
                                val snapped = ((raw * 2f).roundToInt() / 2f)
                                    .coerceIn(EqLayout.MIN_PREAMP_DB, EqLayout.MAX_PREAMP_DB)
                                localPreampDb = snapped
                                onEqPreampDbChange(snapped)
                            },
                        )
                        BcRowDivider(startInset = BitChordSettingsTokens.RowInset)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            for (bandIndex in 0 until EqLayout.BAND_COUNT) {
                                val label = EqLayout.LABELS.getOrElse(bandIndex) { "" }
                                val bandGain = localBandGains.getOrElse(bandIndex) { 0f }
                                    .coerceIn(EqLayout.MIN_DB, EqLayout.MAX_DB)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colorScheme.onSurface,
                                        modifier = Modifier.width(42.dp),
                                    )
                                    Slider(
                                        value = bandGain,
                                        onValueChange = { raw ->
                                            val snapped = ((raw * 2f).roundToInt() / 2f)
                                                .coerceIn(EqLayout.MIN_DB, EqLayout.MAX_DB)
                                            val updated = if (localBandGains.size == EqLayout.BAND_COUNT) {
                                                localBandGains.copyOf()
                                            } else {
                                                FloatArray(EqLayout.BAND_COUNT) { i ->
                                                    localBandGains.getOrElse(i) { 0f }
                                                }
                                            }
                                            updated[bandIndex] = snapped
                                            localBandGains = updated
                                        },
                                        onValueChangeFinished = {
                                            onEq10BandGainsEncodedChange(EqLayout.encodeGains(localBandGains))
                                            onEq10BandPresetNameChange(EqPreset.CUSTOM.name)
                                        },
                                        valueRange = EqLayout.MIN_DB..EqLayout.MAX_DB,
                                        colors = SliderDefaults.colors(
                                            thumbColor = colorScheme.onSurface,
                                            activeTrackColor = colorScheme.onSurface,
                                            inactiveTrackColor = colorScheme.onSurface.copy(alpha = 0.2f),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp),
                                    )
                                    Text(
                                        text = formatDbValue(bandGain),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (bandGain == 0f) {
                                            colorScheme.onSurfaceVariant
                                        } else {
                                            colorScheme.primary
                                        },
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(56.dp),
                                    )
                                }
                            }
                        }

                        if (eqAutoEqProfileText.isNotBlank()) {
                            Text(
                                text = if (activeAutoEqFilterCount > 0) {
                                    "AutoEQ profile active ($activeAutoEqFilterCount filters)"
                                } else {
                                    "Custom AutoEQ profile stored"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.primary,
                                modifier = Modifier.padding(
                                    start = BitChordSettingsTokens.RowInset,
                                    end = BitChordSettingsTokens.RowInset,
                                    bottom = 6.dp,
                                ),
                            )
                        }

                        BcRowDivider(startInset = BitChordSettingsTokens.RowInset)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalButton(
                                onClick = { showAutoEqImportDialog = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import AutoEQ")
                            }

                            TextButton(
                                onClick = {
                                    val flatGains = FloatArray(EqLayout.BAND_COUNT)
                                    localBandGains = flatGains
                                    localPreampDb = 0f
                                    onEq10BandPresetNameChange("FLAT")
                                    onEq10BandGainsEncodedChange(EqLayout.encodeGains(flatGains))
                                    onEqPreampDbChange(0f)
                                    onEqAutoEqProfileTextChange("")
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                }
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

            // 4. PLAYER EXTRAS
            BcSettingsGroup(
                header = "Player extras",
                footer = "Best Part, visualizer and ambient mode live here to keep the player's 3-dot menu focused.",
            ) {
                BcToggleRow(
                    title = "Best Part button",
                    subtitle = "Jump straight to the most replayed part of a song",
                    icon = Icons.Rounded.AutoAwesome,
                    checked = showBestPart,
                    onCheckedChange = onShowBestPartChange,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Visualizer style",
                    subtitle = when (visualizerStyle) {
                        VisualizerStyle.HIDDEN -> "Off"
                        VisualizerStyle.NORMAL_LINES -> "Normal Lines"
                        VisualizerStyle.MULTILINES -> "Multilines"
                        VisualizerStyle.MULTI_COLOR_LIQUID -> "Multi Color Liquid"
                    },
                    icon = Icons.Rounded.GraphicEq,
                    showChevron = true,
                    onClick = { showVisualizerStyleDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Ambient mode",
                    subtitle = "Distraction-free full-screen playback",
                    icon = Icons.Rounded.Bedtime,
                    showChevron = true,
                    onClick = { navController.navigate("ambient_mode") },
                )
            }

            if (showVisualizerStyleDialog) {
                AlertDialog(
                    onDismissRequest = { showVisualizerStyleDialog = false },
                    title = { Text("Visualizer style") },
                    text = {
                        Column {
                            VisualizerStyle.entries.forEach { style ->
                                val label = when (style) {
                                    VisualizerStyle.HIDDEN -> "Off"
                                    VisualizerStyle.NORMAL_LINES -> "Normal Lines"
                                    VisualizerStyle.MULTILINES -> "Multilines"
                                    VisualizerStyle.MULTI_COLOR_LIQUID -> "Multi Color Liquid"
                                }
                                TextButton(
                                    onClick = {
                                        onVisualizerStyleChange(style)
                                        showVisualizerStyleDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = label,
                                        color = if (visualizerStyle == style) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showVisualizerStyleDialog = false }) {
                            Text("Close")
                        }
                    },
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

@Composable
private fun AutoEqImportDialog(
    initialText: String,
    onApply: (rawText: String, gainsDb: FloatArray, preampDb: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftText by rememberSaveable { mutableStateOf(initialText) }
    val parsedProfile = remember(draftText) {
        if (draftText.isBlank()) null else AutoEqParser.parse(draftText)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = "Import AutoEQ",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Paste EqualizerAPO / AutoEQ parametric text containing Preamp and Filter lines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = {
                        Text(
                            text = "Preamp: -4.2 dB\nFilter 1: ON PK Fc 105 Hz Gain 2.3 dB Q 0.7",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draftText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    if (parsedProfile != null) {
                        Text(
                            text = "Matched ${parsedProfile.filters.size} filter(s) • Preamp ${formatDbValue(parsedProfile.preampDb)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Text(
                            text = "No valid AutoEQ Preamp/Filter entries detected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        enabled = parsedProfile != null,
                        onClick = {
                            val profile = parsedProfile ?: return@TextButton
                            val gains = AutoEqParser.to10BandGains(profile)
                            onApply(draftText.trim(), gains, profile.preampDb)
                        },
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

private fun formatDbValue(db: Float): String =
    String.format(Locale.US, "%+.1f dB", db)
