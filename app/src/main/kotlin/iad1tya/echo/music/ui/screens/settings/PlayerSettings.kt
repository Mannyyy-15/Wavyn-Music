package iad1tya.echo.music.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AudioArAutoCalibrateKey
import iad1tya.echo.music.constants.AudioArEnabledKey
import iad1tya.echo.music.constants.AudioArSensitivityKey
import iad1tya.echo.music.constants.AudioNormalizationKey
import iad1tya.echo.music.constants.AudioOffload
import iad1tya.echo.music.constants.AudioQuality
import iad1tya.echo.music.constants.AudioQualityKey
import iad1tya.echo.music.constants.AutoDownloadOnLikeKey
import iad1tya.echo.music.constants.AutoLoadMoreKey
import iad1tya.echo.music.constants.AutoSkipNextOnErrorKey
import iad1tya.echo.music.constants.DisableLoadMoreWhenRepeatAllKey
import iad1tya.echo.music.constants.DoubleTapToLikeKey
import iad1tya.echo.music.constants.DownloadAutoRetryKey
import iad1tya.echo.music.constants.DownloadChargingOnlyKey
import iad1tya.echo.music.constants.DownloadRetryLimitKey
import iad1tya.echo.music.constants.DownloadWifiOnlyKey
import iad1tya.echo.music.constants.ForceStopOnTaskClearKey
import iad1tya.echo.music.constants.GestureDoubleTapSeekKey
import iad1tya.echo.music.constants.GestureVerticalControlsKey
import iad1tya.echo.music.constants.HistoryDuration
import iad1tya.echo.music.constants.KeepScreenOn
import iad1tya.echo.music.constants.MusicHapticsEnabledKey
import iad1tya.echo.music.constants.PauseOnMute
import iad1tya.echo.music.constants.PersistentQueueKey
import iad1tya.echo.music.constants.PremiumVisualizerKey
import iad1tya.echo.music.constants.PreventDuplicateTracksInQueueKey
import iad1tya.echo.music.constants.ProEqEnabledKey
import iad1tya.echo.music.constants.ProEqGainDbKey
import iad1tya.echo.music.constants.RememberShuffleAndRepeatKey
import iad1tya.echo.music.constants.ResumeOnBluetoothConnectKey
import iad1tya.echo.music.constants.SeekExtraSeconds
import iad1tya.echo.music.constants.SimilarContent
import iad1tya.echo.music.constants.SkipSilenceKey
import iad1tya.echo.music.constants.SpatialAudioEnabledKey
import iad1tya.echo.music.constants.SpatialAudioStrengthKey
import iad1tya.echo.music.constants.StopMusicOnTaskClearKey
import iad1tya.echo.music.constants.TTSAnnouncementEnabledKey
import iad1tya.echo.music.constants.TapAlbumArtForLyricsKey
import iad1tya.echo.music.ui.component.ButtonPreference
import iad1tya.echo.music.ui.component.EnumListPreference
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.ListPreference
import iad1tya.echo.music.ui.component.SliderPreference
import iad1tya.echo.music.ui.component.SwitchPreference
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun SettingsSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = MaterialTheme.typography.titleSmall.letterSpacing
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val onRecenterAudioClick = remember { { } }

    val (audioQuality, onAudioQualityChange) = rememberEnumPreference(
        AudioQualityKey,
        defaultValue = AudioQuality.AUTO
    )
    val (audioQualityWifi, onAudioQualityWifiChange) = rememberEnumPreference(
        iad1tya.echo.music.constants.AudioQualityWifiKey,
        defaultValue = AudioQuality.HIGH
    )
    val (audioQualityMobile, onAudioQualityMobileChange) = rememberEnumPreference(
        iad1tya.echo.music.constants.AudioQualityMobileKey,
        defaultValue = AudioQuality.AUTO
    )
    val (smartTrackBuffering, onSmartTrackBufferingChange) = rememberPreference(
        iad1tya.echo.music.constants.SmartTrackBufferingKey,
        defaultValue = false
    )
    val (statsForNerdsEnabled, onStatsForNerdsEnabledChange) = rememberPreference(
        iad1tya.echo.music.constants.StatsForNerdsEnabledKey,
        defaultValue = false
    )
    val (crossfadeEnabled, onCrossfadeEnabledChange) = rememberPreference(
        iad1tya.echo.music.constants.CrossfadeEnabledKey,
        defaultValue = false
    )
    val (crossfadeDuration, onCrossfadeDurationChange) = rememberPreference(
        iad1tya.echo.music.constants.CrossfadeDurationKey,
        defaultValue = 4f
    )
    val (crossfadeGapless, onCrossfadeGaplessChange) = rememberPreference(
        iad1tya.echo.music.constants.CrossfadeGaplessKey,
        defaultValue = true
    )
    val (persistentQueue, onPersistentQueueChange) = rememberPreference(
        PersistentQueueKey,
        defaultValue = true
    )
    val (skipSilence, onSkipSilenceChange) = rememberPreference(
        SkipSilenceKey,
        defaultValue = false
    )
    val (audioNormalization, onAudioNormalizationChange) = rememberPreference(
        AudioNormalizationKey,
        defaultValue = true
    )
    val (audioOffload, onAudioOffloadChange) = rememberPreference(
        key = AudioOffload,
        defaultValue = false
    )
    val (proEqEnabled, onProEqEnabledChange) = rememberPreference(
        ProEqEnabledKey,
        defaultValue = false
    )
    val (proEqGain, onProEqGainChange) = rememberPreference(
        ProEqGainDbKey,
        defaultValue = 0f
    )
    val (spatialAudioEnabled, onSpatialAudioEnabledChange) = rememberPreference(
        SpatialAudioEnabledKey,
        defaultValue = false
    )
    val (spatialAudioStrength, onSpatialAudioStrengthChange) = rememberPreference(
        SpatialAudioStrengthKey,
        defaultValue = 500
    )
    val (audioArEnabled, onAudioArEnabledChange) = rememberPreference(
        AudioArEnabledKey,
        defaultValue = false
    )
    val (audioArAutoCalibrate, onAudioArAutoCalibrateChange) = rememberPreference(
        AudioArAutoCalibrateKey,
        defaultValue = false
    )
    val (audioArSensitivity, onAudioArSensitivityChange) = rememberPreference(
        AudioArSensitivityKey,
        defaultValue = 1f
    )
    val (seekExtraSeconds, onSeekExtraSeconds) = rememberPreference(
        SeekExtraSeconds,
        defaultValue = false
    )
    val (autoLoadMore, onAutoLoadMoreChange) = rememberPreference(
        AutoLoadMoreKey,
        defaultValue = true
    )
    val (disableLoadMoreWhenRepeatAll, onDisableLoadMoreWhenRepeatAllChange) = rememberPreference(
        DisableLoadMoreWhenRepeatAllKey,
        defaultValue = false
    )
    val (autoDownloadOnLike, onAutoDownloadOnLikeChange) = rememberPreference(
        AutoDownloadOnLikeKey,
        defaultValue = false
    )
    val (similarContentEnabled, similarContentEnabledChange) = rememberPreference(
        key = SimilarContent,
        defaultValue = true
    )
    val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) = rememberPreference(
        AutoSkipNextOnErrorKey,
        defaultValue = false
    )
    val (stopMusicOnTaskClear, onStopMusicOnTaskClearChange) = rememberPreference(
        StopMusicOnTaskClearKey,
        defaultValue = true
    )
    val (forceStopOnTaskClear, onForceStopOnTaskClearChange) = rememberPreference(
        ForceStopOnTaskClearKey,
        defaultValue = false
    )
    val (tapAlbumArtForLyrics, onTapAlbumArtForLyricsChange) = rememberPreference(
        TapAlbumArtForLyricsKey,
        defaultValue = false
    )
    val (doubleTapToLike, onDoubleTapToLikeChange) = rememberPreference(
        DoubleTapToLikeKey,
        defaultValue = false
    )
    val (gestureDoubleTapSeek, onGestureDoubleTapSeekChange) = rememberPreference(
        GestureDoubleTapSeekKey,
        defaultValue = true
    )
    val (gestureVerticalControls, onGestureVerticalControlsChange) = rememberPreference(
        GestureVerticalControlsKey,
        defaultValue = false
    )
    val (historyDuration, onHistoryDurationChange) = rememberPreference(
        HistoryDuration,
        defaultValue = 30f
    )
    val (resumeOnBluetooth, onResumeOnBluetoothChange) = rememberPreference(
        ResumeOnBluetoothConnectKey,
        defaultValue = false
    )
    val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(
        PauseOnMute,
        defaultValue = false
    )
    val (keepScreenOn, onKeepScreenOnChange) = rememberPreference(
        KeepScreenOn,
        defaultValue = false
    )
    val (preventDuplicates, onPreventDuplicatesChange) = rememberPreference(
        PreventDuplicateTracksInQueueKey,
        defaultValue = false
    )
    val (rememberShuffleRepeat, onRememberShuffleRepeatChange) = rememberPreference(
        RememberShuffleAndRepeatKey,
        defaultValue = true
    )
    val (ttsAnnouncementEnabled, onTtsAnnouncementEnabledChange) = rememberPreference(
        TTSAnnouncementEnabledKey,
        defaultValue = false
    )
    val (musicHapticsEnabled, onMusicHapticsEnabledChange) = rememberPreference(
        MusicHapticsEnabledKey,
        defaultValue = false
    )
    val (premiumVisualizer, onPremiumVisualizerChange) = rememberPreference(
        PremiumVisualizerKey,
        defaultValue = true
    )
    val (downloadWifiOnly, onDownloadWifiOnlyChange) = rememberPreference(
        DownloadWifiOnlyKey,
        defaultValue = false
    )
    val (downloadChargingOnly, onDownloadChargingOnlyChange) = rememberPreference(
        DownloadChargingOnlyKey,
        defaultValue = false
    )
    val (downloadAutoRetry, onDownloadAutoRetryChange) = rememberPreference(
        DownloadAutoRetryKey,
        defaultValue = true
    )
    val (downloadRetryLimit, onDownloadRetryLimitChange) = rememberPreference(
        DownloadRetryLimitKey,
        defaultValue = 2
    )

    val topBarBlurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            android.graphics.RenderEffect.createBlurEffect(
                25f,
                25f,
                android.graphics.Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val headerScrimBrush = remember(surfaceVariant) {
        Brush.verticalGradient(
            colors = listOf(
                surfaceVariant.copy(alpha = 0.95f),
                surfaceVariant.copy(alpha = 0.88f),
                Color.Transparent
            )
        )
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top
                )
            )
        )

        // 1. Playback (real equal-power crossfade wired in MusicService)
        SettingsSectionCard(title = "Playback") {
            SwitchPreference(
                title = { Text("Crossfade") },
                description = "Smooth equal-power transition between tracks",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.GraphicEq), null) },
                checked = crossfadeEnabled,
                onCheckedChange = onCrossfadeEnabledChange
            )

            if (crossfadeEnabled) {
                SliderPreference(
                    title = { Text("Crossfade duration (${crossfadeDuration.toInt()}s)") },
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Speed), null) },
                    value = ((crossfadeDuration - 1f) / 11f).coerceIn(0f, 1f),
                    onValueChange = { normalized ->
                        onCrossfadeDurationChange((1f + normalized * 11f).coerceIn(1f, 12f))
                    },
                )

                SwitchPreference(
                    title = { Text("Gapless same-album tracks") },
                    description = "Keep consecutive album tracks gapless instead of crossfading",
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.FastForward), null) },
                    checked = crossfadeGapless,
                    onCheckedChange = onCrossfadeGaplessChange
                )
            }

            SwitchPreference(
                title = { Text("Smart track buffering") },
                description = "Buffer more of the current track to prevent seek & network drop pauses (uses extra memory)",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Speed), null) },
                checked = smartTrackBuffering,
                onCheckedChange = onSmartTrackBufferingChange
            )
            SwitchPreference(
                title = { Text(stringResource(R.string.skip_silence)) },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.FastForward), null) },
                checked = skipSilence,
                onCheckedChange = onSkipSilenceChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.seek_seconds_addup)) },
                description = stringResource(R.string.seek_seconds_addup_description),
                icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.ArrowForward), null) },
                checked = seekExtraSeconds,
                onCheckedChange = onSeekExtraSeconds
            )

            SwitchPreference(
                title = { Text("Resume on Bluetooth connect") },
                description = "Auto-resume playback when connecting Bluetooth audio device",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Bluetooth), null) },
                checked = resumeOnBluetooth,
                onCheckedChange = onResumeOnBluetoothChange
            )

            SwitchPreference(
                title = { Text("Pause on mute") },
                description = "Pause playback when volume is muted",
                icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.VolumeOff), null) },
                checked = pauseOnMute,
                onCheckedChange = onPauseOnMuteChange
            )

            SliderPreference(
                title = { Text(stringResource(R.string.history_duration)) },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.History), null) },
                value = historyDuration,
                onValueChange = onHistoryDurationChange,
            )
        }

        // 2. Audio Quality & Output (AudioEngineMode.HIFI_EXPERIMENTAL stub intentionally hidden)
        SettingsSectionCard(title = "Audio Quality & Output") {
            EnumListPreference(
                title = { Text(stringResource(R.string.audio_quality)) },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.GraphicEq), null) },
                selectedValue = audioQuality,
                onValueSelected = onAudioQualityChange,
                valueText = {
                    when (it) {
                        AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                        AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                        AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                    }
                }
            )

            EnumListPreference(
                title = { Text("Wi-Fi Audio Quality") },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.GraphicEq), null) },
                selectedValue = audioQualityWifi,
                onValueSelected = onAudioQualityWifiChange,
                valueText = {
                    when (it) {
                        AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                        AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                        AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                    }
                }
            )

            EnumListPreference(
                title = { Text("Mobile Data Audio Quality") },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.GraphicEq), null) },
                selectedValue = audioQualityMobile,
                onValueSelected = onAudioQualityMobileChange,
                valueText = {
                    when (it) {
                        AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                        AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                        AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                    }
                }
            )

            SwitchPreference(
                title = { Text("Stats for nerds") },
                description = "Track live codec, bitrate, sample rate & stream client metadata",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.History), null) },
                checked = statsForNerdsEnabled,
                onCheckedChange = onStatsForNerdsEnabledChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.audio_normalization)) },
                icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.VolumeUp), null) },
                checked = audioNormalization,
                onCheckedChange = onAudioNormalizationChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.audio_offload)) },
                description = stringResource(R.string.audio_offload_description),
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Speed), null) },
                checked = audioOffload,
                onCheckedChange = onAudioOffloadChange
            )

            SwitchPreference(
                title = { Text("Pro EQ") },
                description = "Enable gain staging and louder/cleaner response profile",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Equalizer), null) },
                checked = proEqEnabled,
                onCheckedChange = onProEqEnabledChange
            )

            if (proEqEnabled) {
                val preampOptions = remember { listOf(-8f, -4f, 0f, 4f, 8f) }
                ListPreference(
                    title = { Text("Preamp gain") },
                    icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.VolumeUp), null) },
                    selectedValue = preampOptions.minByOrNull { abs(it - proEqGain) } ?: 0f,
                    values = preampOptions,
                    valueText = { "${it.roundToInt()} dB" },
                    onValueSelected = onProEqGainChange
                )
            }

            SwitchPreference(
                title = { Text("Spatial audio (Beta)") },
                description = "Virtualizer-based spatial widening for headphones",
                icon = { Icon(painterResource(R.drawable.headphone_custom), null) },
                checked = spatialAudioEnabled,
                onCheckedChange = onSpatialAudioEnabledChange
            )

            if (spatialAudioEnabled) {
                val spatialOptions = remember { listOf(0, 250, 500, 750, 1000) }
                ListPreference(
                    title = { Text("Spatial strength") },
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Tune), null) },
                    selectedValue = spatialOptions.minByOrNull { abs(it - spatialAudioStrength) } ?: 500,
                    values = spatialOptions,
                    valueText = {
                        when (it) {
                            0 -> "Off"
                            250 -> "Low"
                            500 -> "Medium"
                            750 -> "High"
                            else -> "Max"
                        }
                    },
                    onValueSelected = onSpatialAudioStrengthChange
                )
            }

            SwitchPreference(
                title = { Text("Spatial Audio AR (Beta)") },
                description = "Rotate soundstage based on device movement (needs headphones)",
                icon = { Icon(painterResource(R.drawable.headphone_custom), null) },
                checked = audioArEnabled,
                onCheckedChange = onAudioArEnabledChange
            )

            if (audioArEnabled) {
                SwitchPreference(
                    title = { Text("Auto-calibration") },
                    description = "Automatically adjust center point when head is stable",
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Tune), null) },
                    checked = audioArAutoCalibrate,
                    onCheckedChange = onAudioArAutoCalibrateChange
                )

                val sensitivityOptions = remember { listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f) }
                ListPreference(
                    title = { Text("Soundstage depth (sensitivity)") },
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Tune), null) },
                    selectedValue = sensitivityOptions.minByOrNull { abs(it - audioArSensitivity) } ?: 1f,
                    values = sensitivityOptions,
                    valueText = { String.format("%.2fx", it) },
                    onValueSelected = onAudioArSensitivityChange
                )

                ButtonPreference(
                    title = { Text("Recenter Audio") },
                    description = "Set current device orientation as front",
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Tune), null) },
                    onClick = onRecenterAudioClick
                )
            }
        }

        // 3. Queue & Skip
        SettingsSectionCard(title = "Queue & Skip") {
            SwitchPreference(
                title = { Text(stringResource(R.string.persistent_queue)) },
                description = stringResource(R.string.persistent_queue_desc),
                icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.QueueMusic), null) },
                checked = persistentQueue,
                onCheckedChange = onPersistentQueueChange
            )

            SwitchPreference(
                title = { Text("Remember shuffle & repeat") },
                description = "Persist shuffle and repeat modes across app restarts",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Shuffle), null) },
                checked = rememberShuffleRepeat,
                onCheckedChange = onRememberShuffleRepeatChange
            )

            SwitchPreference(
                title = { Text("Prevent duplicate tracks") },
                description = "Remove existing queue items when adding duplicates",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Block), null) },
                checked = preventDuplicates,
                onCheckedChange = onPreventDuplicatesChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.auto_load_more)) },
                description = stringResource(R.string.auto_load_more_desc),
                icon = { Icon(rememberVectorPainter(Icons.AutoMirrored.Rounded.PlaylistAdd), null) },
                checked = autoLoadMore,
                onCheckedChange = onAutoLoadMoreChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.disable_load_more_when_repeat_all)) },
                description = stringResource(R.string.disable_load_more_when_repeat_all_desc),
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Repeat), null) },
                checked = disableLoadMoreWhenRepeatAll,
                onCheckedChange = onDisableLoadMoreWhenRepeatAllChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.enable_similar_content)) },
                description = stringResource(R.string.similar_content_desc),
                icon = { Icon(painterResource(R.drawable.similar), null) },
                checked = similarContentEnabled,
                onCheckedChange = similarContentEnabledChange,
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.auto_skip_next_on_error)) },
                description = stringResource(R.string.auto_skip_next_on_error_desc),
                icon = { Icon(rememberVectorPainter(Icons.Rounded.SkipNext), null) },
                checked = autoSkipNextOnError,
                onCheckedChange = onAutoSkipNextOnErrorChange
            )
        }

        // 4. Behavior (gestures, haptics, visualizer, task clear)
        SettingsSectionCard(title = "Behavior") {
            SwitchPreference(
                title = { Text("Keep screen on") },
                description = "Prevent screen timeout while playing",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.BrightnessHigh), null) },
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange
            )

            SwitchPreference(
                title = { Text("Tap album art for lyrics") },
                description = "Click on album art in player to show/hide lyrics",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Lyrics), null) },
                checked = tapAlbumArtForLyrics,
                onCheckedChange = onTapAlbumArtForLyricsChange
            )

            SwitchPreference(
                title = { Text("Double tap to like") },
                description = "Double tap on album art to like the song",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Favorite), null) },
                checked = doubleTapToLike,
                onCheckedChange = onDoubleTapToLikeChange
            )

            SwitchPreference(
                title = { Text("Double tap seek") },
                description = "Double tap left/right artwork half to seek backward/forward",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.FastForward), null) },
                checked = gestureDoubleTapSeek,
                onCheckedChange = onGestureDoubleTapSeekChange
            )

            SwitchPreference(
                title = { Text("Vertical gesture controls") },
                description = "Swipe up/down on artwork for volume and brightness",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Swipe), null) },
                checked = gestureVerticalControls,
                onCheckedChange = onGestureVerticalControlsChange
            )

            SwitchPreference(
                title = { Text("TTS song announcement") },
                description = "Announce song title and artist when track changes",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Notifications), null) },
                checked = ttsAnnouncementEnabled,
                onCheckedChange = onTtsAnnouncementEnabledChange
            )

            SwitchPreference(
                title = { Text("Music haptics") },
                description = "Vibrate to the beat of the music",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.GraphicEq), null) },
                checked = musicHapticsEnabled,
                onCheckedChange = onMusicHapticsEnabledChange
            )

            SwitchPreference(
                title = { Text("Premium dynamic artwork") },
                description = "Animated spiky goth artwork with real-time audio reaction",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Palette), null) },
                checked = premiumVisualizer,
                onCheckedChange = onPremiumVisualizerChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.stop_music_on_task_clear)) },
                icon = { Icon(rememberVectorPainter(Icons.Rounded.ClearAll), null) },
                checked = stopMusicOnTaskClear,
                onCheckedChange = onStopMusicOnTaskClearChange
            )

            SwitchPreference(
                title = { Text(stringResource(R.string.force_stop_on_task_clear)) },
                description = stringResource(R.string.force_stop_on_task_clear_desc),
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Close), null) },
                checked = forceStopOnTaskClear,
                onCheckedChange = onForceStopOnTaskClearChange
            )
        }

        // 5. Downloads
        SettingsSectionCard(title = "Downloads") {
            SwitchPreference(
                title = { Text(stringResource(R.string.auto_download_on_like)) },
                description = stringResource(R.string.auto_download_on_like_desc),
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Download), null) },
                checked = autoDownloadOnLike,
                onCheckedChange = onAutoDownloadOnLikeChange
            )

            SwitchPreference(
                title = { Text("Downloads on Wi-Fi only") },
                description = "Pause download queue automatically when Wi-Fi is unavailable",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Download), null) },
                checked = downloadWifiOnly,
                onCheckedChange = onDownloadWifiOnlyChange
            )

            SwitchPreference(
                title = { Text("Downloads while charging only") },
                description = "Require charging state for large background download batches",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Storage), null) },
                checked = downloadChargingOnly,
                onCheckedChange = onDownloadChargingOnlyChange
            )

            SwitchPreference(
                title = { Text("Auto retry failed downloads") },
                description = "Automatically requeue transient failures",
                icon = { Icon(rememberVectorPainter(Icons.Rounded.Restore), null) },
                checked = downloadAutoRetry,
                onCheckedChange = onDownloadAutoRetryChange
            )

            if (downloadAutoRetry) {
                val retryOptions = remember { listOf(1, 2, 3, 4, 5) }
                ListPreference(
                    title = { Text("Download retry limit") },
                    icon = { Icon(rememberVectorPainter(Icons.Rounded.Timer), null) },
                    selectedValue = downloadRetryLimit.coerceIn(1, 5),
                    values = retryOptions,
                    valueText = { "$it attempts" },
                    onValueSelected = onDownloadRetryLimitChange
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    Box {
        // Blurred gradient background with cached RenderEffect & Brush
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .zIndex(10f)
                .then(
                    if (topBarBlurEffect != null) {
                        Modifier.graphicsLayer {
                            renderEffect = topBarBlurEffect
                        }
                    } else {
                        Modifier
                    }
                )
                .background(brush = headerScrimBrush)
        )

        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.player_and_audio),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain
                ) {
                    Icon(
                        rememberVectorPainter(Icons.AutoMirrored.Rounded.ArrowBack),
                        contentDescription = null
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            modifier = Modifier.zIndex(11f)
        )
    }
}
