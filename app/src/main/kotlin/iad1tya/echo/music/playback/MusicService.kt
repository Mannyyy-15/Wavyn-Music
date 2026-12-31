@file:Suppress("DEPRECATION")

package iad1tya.echo.music.playback

import android.Manifest
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.SQLException
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.provider.Settings
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Binder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken

import com.google.android.gms.cast.framework.CastContext
import com.google.common.util.concurrent.MoreExecutors
import com.echo.innertube.InnerTube
import com.echo.innertube.YouTube
import iad1tya.echo.music.dlna.DLNAManager
import com.echo.innertube.models.SongItem
import com.echo.innertube.models.WatchEndpoint
import iad1tya.echo.music.MainActivity
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AudioNormalizationKey
import iad1tya.echo.music.constants.AudioEngineMode
import iad1tya.echo.music.constants.AudioEngineModeKey
import iad1tya.echo.music.constants.AudioOffload
import iad1tya.echo.music.constants.AudioQualityKey
import iad1tya.echo.music.constants.AutoDownloadOnLikeKey
import iad1tya.echo.music.constants.AutoLoadMoreKey
import iad1tya.echo.music.constants.AutoSkipNextOnErrorKey
import iad1tya.echo.music.constants.DiscordActivityNameKey
import iad1tya.echo.music.constants.DiscordActivityTypeKey
import iad1tya.echo.music.constants.DiscordAdvancedModeKey
import iad1tya.echo.music.constants.DiscordButton1TextKey
import iad1tya.echo.music.constants.DiscordButton1VisibleKey
import iad1tya.echo.music.constants.DiscordButton2TextKey
import iad1tya.echo.music.constants.DiscordButton2VisibleKey
import iad1tya.echo.music.constants.DiscordStatusKey
import iad1tya.echo.music.constants.DiscordTokenKey
import iad1tya.echo.music.constants.DiscordUseDetailsKey
import iad1tya.echo.music.constants.EnableDiscordRPCKey
import iad1tya.echo.music.constants.EnableLastFMScrobblingKey
import iad1tya.echo.music.constants.Eq10BandEnabledKey
import iad1tya.echo.music.constants.Eq10BandGainsKey
import iad1tya.echo.music.constants.EqAutoEqProfileTextKey
import iad1tya.echo.music.constants.EqPreampDbKey
import iad1tya.echo.music.constants.LastFMUseNowPlaying
import iad1tya.echo.music.constants.ListenBrainzEnabledKey
import iad1tya.echo.music.constants.ListenBrainzTokenKey
import iad1tya.echo.music.constants.LoudnessNormSpeakerBypassKey
import iad1tya.echo.music.constants.ScrobbleDelayPercentKey
import iad1tya.echo.music.constants.ScrobbleDelaySecondsKey
import iad1tya.echo.music.constants.ScrobbleMinSongDurationKey
import com.metrolist.lastfm.LastFM
import iad1tya.echo.music.playback.audio.AutoEqParser
import iad1tya.echo.music.playback.audio.EqLayout
import iad1tya.echo.music.playback.audio.EqualizerProcessor
import iad1tya.echo.music.playback.audio.LoudnessProcessor
import iad1tya.echo.music.utils.DiscordRPC
import iad1tya.echo.music.utils.ListenBrainzManager
import iad1tya.echo.music.utils.PendingListen
import iad1tya.echo.music.utils.ScrobbleManager
import iad1tya.echo.music.utils.ScrobbleOutbox
import android.os.Handler
import android.os.Looper
import iad1tya.echo.music.constants.CrossfadeDurationKey
import iad1tya.echo.music.constants.CrossfadeEnabledKey
import iad1tya.echo.music.constants.CrossfadeGaplessKey
import iad1tya.echo.music.constants.DisableLoadMoreWhenRepeatAllKey
import iad1tya.echo.music.constants.DjAutomixBassSwapKey
import iad1tya.echo.music.constants.DjAutomixDurationKey
import iad1tya.echo.music.constants.DjAutomixEnabledKey
import iad1tya.echo.music.constants.DjAutomixSkipOutroSilenceKey
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HistoryDuration
import iad1tya.echo.music.constants.KeepScreenOn
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.HideYoutubeShortsKey
import iad1tya.echo.music.constants.MediaSessionConstants.CommandToggleLike
import iad1tya.echo.music.constants.MediaSessionConstants.CommandToggleRepeatMode
import iad1tya.echo.music.constants.MediaSessionConstants.CommandToggleShuffle
import iad1tya.echo.music.constants.MediaSessionConstants.CommandToggleStartRadio
import iad1tya.echo.music.constants.MusicHapticsEnabledKey
import iad1tya.echo.music.constants.PremiumVisualizerKey
import iad1tya.echo.music.constants.PauseListenHistoryKey
import iad1tya.echo.music.constants.PauseOnMute
import iad1tya.echo.music.constants.PersistentQueueKey
import iad1tya.echo.music.constants.PlayerStreamClient
import iad1tya.echo.music.constants.PlayerStreamClientKey
import iad1tya.echo.music.constants.PlayerVolumeKey
import iad1tya.echo.music.constants.PoTokenGvsKey
import iad1tya.echo.music.constants.PoTokenPlayerKey
import iad1tya.echo.music.constants.PreventDuplicateTracksInQueueKey
import iad1tya.echo.music.constants.ProEqEnabledKey
import iad1tya.echo.music.constants.ProEqGainDbKey
import iad1tya.echo.music.constants.EqualizerBandLevelsMbKey
import iad1tya.echo.music.constants.EqualizerBassBoostEnabledKey
import iad1tya.echo.music.constants.EqualizerBassBoostStrengthKey
import iad1tya.echo.music.constants.EqualizerEnabledKey
import iad1tya.echo.music.constants.EqualizerOutputGainEnabledKey
import iad1tya.echo.music.constants.EqualizerOutputGainMbKey
import iad1tya.echo.music.constants.EqualizerSelectedProfileIdKey
import iad1tya.echo.music.constants.EqualizerVirtualizerEnabledKey
import iad1tya.echo.music.constants.EqualizerVirtualizerStrengthKey
import iad1tya.echo.music.constants.RememberShuffleAndRepeatKey
import iad1tya.echo.music.constants.RepeatModeKey
import iad1tya.echo.music.constants.ResumeOnBluetoothConnectKey
import iad1tya.echo.music.constants.ShuffleModeKey
import iad1tya.echo.music.constants.ShowLyricsKey
import iad1tya.echo.music.constants.SpatialAudioEnabledKey
import iad1tya.echo.music.constants.SpatialAudioStrengthKey
import iad1tya.echo.music.constants.AudioArEnabledKey
import iad1tya.echo.music.constants.AudioArAutoCalibrateKey
import iad1tya.echo.music.constants.AudioArSensitivityKey
import iad1tya.echo.music.constants.SimilarContent
import iad1tya.echo.music.constants.SkipSilenceKey
import iad1tya.echo.music.constants.SponsorBlockEnabledKey
import iad1tya.echo.music.api.SponsorBlockService
import android.widget.Toast
import iad1tya.echo.music.constants.ForceStopOnTaskClearKey
import iad1tya.echo.music.constants.StopMusicOnTaskClearKey
import iad1tya.echo.music.constants.TTSAnnouncementEnabledKey
import iad1tya.echo.music.constants.UseVisitorDataKey
import iad1tya.echo.music.constants.WebClientPoTokenEnabledKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.Event
import iad1tya.echo.music.db.entities.FormatEntity
import iad1tya.echo.music.db.entities.LyricsEntity
import iad1tya.echo.music.db.entities.RelatedSongMap
import iad1tya.echo.music.di.DownloadCache
import iad1tya.echo.music.di.PlayerCache
import iad1tya.echo.music.extensions.SilentHandler
import iad1tya.echo.music.extensions.collect
import iad1tya.echo.music.extensions.collectLatest
import iad1tya.echo.music.extensions.currentMetadata
import iad1tya.echo.music.extensions.findNextMediaItemById
import iad1tya.echo.music.extensions.mediaItems
import iad1tya.echo.music.extensions.metadata
import iad1tya.echo.music.extensions.setOffloadEnabled
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.extensions.toPersistQueue
import iad1tya.echo.music.extensions.toQueue
import iad1tya.echo.music.lyrics.LyricsHelper
import iad1tya.echo.music.lyrics.LyricsPreloadManager
import iad1tya.echo.music.models.PersistPlayerState
import iad1tya.echo.music.models.PersistQueue
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.playback.queues.EmptyQueue
import iad1tya.echo.music.playback.queues.Queue
import iad1tya.echo.music.playback.queues.YouTubeQueue
import iad1tya.echo.music.playback.queues.filterExplicit
import iad1tya.echo.music.playback.queues.filterVideoSongs
import iad1tya.echo.music.utils.CoilBitmapLoader
import iad1tya.echo.music.utils.NetworkConnectivityObserver
import iad1tya.echo.music.utils.StreamClientUtils
import iad1tya.echo.music.utils.SyncUtils
import iad1tya.echo.music.utils.TTSManager
import iad1tya.echo.music.utils.MusicHapticsManager
import iad1tya.echo.music.utils.YTPlayerUtils
import iad1tya.echo.music.utils.YouTubeAddressFamily
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.SpatialAudioManager
import iad1tya.echo.music.utils.enumPreference
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.reportException
import iad1tya.echo.music.widget.MusicWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@AndroidEntryPoint
class MusicService :
    MediaLibraryService(),
    Player.Listener,
    PlaybackStatsListener.Callback {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var lyricsHelper: LyricsHelper

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

    @Inject
    lateinit var ttsManager: TTSManager

    @Inject
    lateinit var hapticsManager: MusicHapticsManager

    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var lastAudioFocusState = AudioManager.AUDIOFOCUS_NONE
    private var wasPlayingBeforeAudioFocusLoss = false
    private var hasAudioFocus = false

    private var scope = CoroutineScope(Dispatchers.Main) + Job()
    private val binder = MusicBinder()

    private lateinit var connectivityManager: ConnectivityManager
    lateinit var connectivityObserver: NetworkConnectivityObserver
    val waitingForNetworkConnection = MutableStateFlow(false)
    private val isNetworkConnected = MutableStateFlow(false)
    private var lyricsPreloadManager: LyricsPreloadManager? = null

    private val audioQuality by enumPreference(
        this,
        AudioQualityKey,
        iad1tya.echo.music.constants.AudioQuality.AUTO
    )
    private val audioQualityWifi by enumPreference(
        this,
        iad1tya.echo.music.constants.AudioQualityWifiKey,
        iad1tya.echo.music.constants.AudioQuality.HIGH
    )
    private val audioQualityMobile by enumPreference(
        this,
        iad1tya.echo.music.constants.AudioQualityMobileKey,
        iad1tya.echo.music.constants.AudioQuality.AUTO
    )

    private fun resolveEffectiveAudioQuality(): iad1tya.echo.music.constants.AudioQuality {
        val isMetered = connectivityManager.isActiveNetworkMetered
        return if (isMetered) audioQualityMobile else audioQualityWifi
    }

    val currentAudioStats = MutableStateFlow<AudioPlaybackStats?>(null)
    private var crossfadeJob: Job? = null
    private var nextTrackPrefetchJob: Job? = null
    @Volatile
    private var isCrossfading = false
    @Volatile
    private var eqUserDirtyDuringCrossfade = false
    @Volatile
    private var proAudioSetupDeferred = false
    @Volatile
    private var duckFactor = 1f
    @Volatile
    private var fadeFactor = 1f
    @Volatile
    private var djAutomixEnabled = false
    @Volatile
    private var crossfadeEnabled = false
    @Volatile
    private var djAutomixDurationSec = 8f
    @Volatile
    private var djAutomixSkipOutroSilence = true
    @Volatile
    private var crossfadeDurationSec = 4f
    @Volatile
    private var crossfadeGaplessSameAlbum = true
    @Volatile
    private var djAutomixBassSwapEnabled = true

    private fun applyEffectiveVolume() {
        if (!::player.isInitialized) return
        player.volume = (playerVolume.value.coerceIn(0f, 1f) * duckFactor * fadeFactor).coerceIn(0f, 1f)
    }

    private fun isSameAlbumAsNext(): Boolean {
        val currentAlbum = player.currentMediaItem?.mediaMetadata?.albumTitle?.toString()
        val nextIdx = player.nextMediaItemIndex
        val nextAlbum = if (nextIdx != C.INDEX_UNSET) {
            player.getMediaItemAt(nextIdx).mediaMetadata.albumTitle?.toString()
        } else {
            null
        }
        return !currentAlbum.isNullOrBlank() && currentAlbum == nextAlbum
    }
    private val playerStreamClient by enumPreference(
        this,
        PlayerStreamClientKey,
        PlayerStreamClient.ANDROID,
    )
    private val audioEngineMode by enumPreference(
        this,
        AudioEngineModeKey,
        AudioEngineMode.STANDARD
    )

    private var currentQueue: Queue = EmptyQueue
    var queueTitle: String? = null

    val currentMediaMetadata = MutableStateFlow<iad1tya.echo.music.models.MediaMetadata?>(null)
    private val currentSong =
        currentMediaMetadata
            .flatMapLatest { mediaMetadata ->
                database.song(mediaMetadata?.id)
            }.stateIn(scope, SharingStarted.Lazily, null)
    private val currentFormat =
        currentMediaMetadata.flatMapLatest { mediaMetadata ->
            database.format(mediaMetadata?.id)
        }

    val playerVolume = MutableStateFlow(1f)
    val eqCapabilities = MutableStateFlow<EqCapabilities?>(null)

    lateinit var sleepTimer: SleepTimer

    @Inject
    @PlayerCache
    lateinit var playerCache: SimpleCache

    @Inject
    @DownloadCache
    lateinit var downloadCache: SimpleCache

    lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    
    // Google Cast support
    lateinit var castConnectionHandler: CastConnectionHandler
    
    // DLNA/UPnP support
    @Inject
    lateinit var dlnaManager: DLNAManager

    private var isAudioEffectSessionOpened = false
    private val equalizerProcessor = EqualizerProcessor()
    private val loudnessProcessor = LoudnessProcessor()
    private val scrobbleOutbox by lazy { ScrobbleOutbox(ScrobbleOutbox.fileFor(filesDir)) }
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var spatialAudioManager: SpatialAudioManager? = null
    @Volatile
    private var audioNormalizationEnabled = true
    @Volatile
    private var loudnessNormSpeakerBypass = false
    @Volatile
    private var currentTrackLoudnessDb: Float? = null
    @Volatile
    private var listenBrainzEnabled = false
    @Volatile
    private var listenBrainzToken = ""
    @Volatile
    private var pauseListenHistoryCached = false
    private var lbScrobbleJob: Job? = null
    private var lbStarted = false
    private var lbSubmitted = false
    private var lbTrackMediaId: String? = null
    private var lbTrackStartWallMs = 0L
    private var lbRemainingMs = 0L
    private var lbTimerStartedElapsedMs = 0L

    private var lastPlaybackSpeed = 1.0f

    val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())

    private var consecutivePlaybackErr = 0
    private var retryJob: Job? = null

    private val songUrlCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    // Enhanced error tracking for strict retry management
    private val currentMediaIdRetryCount = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val MAX_RETRY_PER_SONG = 3
    private val RETRY_DELAY_MS = 1000L

    // WiFi Lock for rock-solid uninterrupted streaming in background
    private var wifiLock: WifiManager.WifiLock? = null

    // Track failed songs to prevent infinite retry loops
    private val recentlyFailedSongs = mutableSetOf<String>()
    private var failedSongsClearJob: Job? = null

    // Pause on mute state
    @Volatile
    private var pauseOnMuteEnabled = false
    private var wasPlayingBeforeVolumeMute = false
    private var isPausedByVolumeMute = false
    private var volumeObserver: ContentObserver? = null

    // Discord RPC
    private var discordRpc: DiscordRPC? = null
    private var discordUpdateJob: Job? = null

    // Last.fm scrobbling
    private var scrobbleManager: ScrobbleManager? = null

    // Haptics polling
    private var hapticsPollingJob: Job? = null
    private var musicHapticsEnabled = false
    private var premiumVisualizerEnabled = false
    private var proAudioRetryJob: Job? = null
    private var proAudioSetupJob: Job? = null

    // Bluetooth resume callback
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            applyLoudnessProcessorState()
            val hasBluetooth = addedDevices?.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            } == true
            if (hasBluetooth && dataStore.get(ResumeOnBluetoothConnectKey, false)) {
                // Resume regardless of buffering state — audio routing change can briefly
                // push the player into STATE_BUFFERING, so don't gate on STATE_READY.
                if (!player.isPlaying) {
                    player.play()
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            applyLoudnessProcessorState()
        }
    }



    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.action?.let { action ->
            when (action) {
                ACTION_PLAY_PAUSE -> if (player.isPlaying) player.pause() else player.play()
                ACTION_NEXT -> if (player.hasNextMediaItem()) {
                    player.seekToNext()
                }
                ACTION_PREVIOUS -> if (player.hasPreviousMediaItem()) player.seekToPrevious()
                ACTION_SEEK_BACK_10 -> {
                    player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                    updateWidget()
                }
                ACTION_SEEK_FORWARD_10 -> {
                    val dur = player.duration
                    val maxPos = if (dur > 0L) dur else Long.MAX_VALUE
                    player.seekTo((player.currentPosition + 10_000L).coerceAtMost(maxPos))
                    updateWidget()
                }
                ACTION_TOGGLE_LIKE -> {
                    toggleLike()
                    updateWidget()
                }
            }
        }

        try {
            return super.onStartCommand(intent, flags, startId)
        } catch (e: Exception) {
            // Check if it's the specific foreground service exception (available in API 31+)
            if (Build.VERSION.SDK_INT >= 31 && e.javaClass.name.contains("ForegroundServiceStartNotAllowedException")) {
                Log.e("MusicService", "ForegroundServiceStartNotAllowedException caught", e)
                // Stop the service to prevent ANR/Crash loop if possible, though system might have already killed it
                stopSelf()
                return START_NOT_STICKY
            }
            throw e
        }
    }

    override fun onCreate() {
        // Fix for NPE: Initialize connectivityManager early (Issue 6, 7)
        connectivityManager = getSystemService() ?: run {
             Log.e("MusicService", "ConnectivityManager not available")
             stopSelf()
             return
        }
        connectivityObserver = NetworkConnectivityObserver(this)
        YouTubeAddressFamily.install(this)
        InnerTube.externalDns = YouTubeAddressFamily.dns
        InnerTube.externalInterceptor = YouTubeAddressFamily.connectGuard
        scope.launch(Dispatchers.IO) {
            delay(2_000L)
            iad1tya.echo.music.playback.bitchord.BitChordInnerTubeXBridge.prewarm(
                this@MusicService,
                delayMs = 0L,
            )
        }
        iad1tya.echo.music.ui.lockscreen.LockScreenController.attach(this) {
            ::player.isInitialized && player.isPlaying
        }

        scope.launch {
            playerVolume.value = dataStore.get(PlayerVolumeKey, 1f).coerceIn(0f, 1f)
        }

        super.onCreate()
        lyricsPreloadManager = LyricsPreloadManager(
            context = this,
            database = database,
            networkConnectivity = connectivityObserver,
            lyricsHelper = lyricsHelper,
        )
        try {
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(
                this,
                { NOTIFICATION_ID },
                CHANNEL_ID,
                R.string.music_player
            )
                .apply {
                    setSmallIcon(R.drawable.small_icon)
                },
        )
        val smartBufferingEnabled = dataStore.get(iad1tya.echo.music.constants.SmartTrackBufferingKey, false)
        val loadControl = if (smartBufferingEnabled) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    DefaultLoadControl.DEFAULT_MIN_BUFFER_MS, // 50s minimum buffer
                    15 * 60_000, // 15 min max buffer for full-track Smart Track Buffering
                    500,         // bufferForPlaybackMs (BitChord-parity instant start)
                    2_000,       // bufferForPlaybackAfterRebufferMs
                )
                .setTargetBufferBytes(8 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(true)
                .setBackBuffer(30_000, true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    DefaultLoadControl.DEFAULT_MIN_BUFFER_MS, // 50s minimum buffer
                    120_000,     // 2 min max buffer
                    500,         // bufferForPlaybackMs (BitChord-parity instant start)
                    2_000,       // bufferForPlaybackAfterRebufferMs
                )
                .setTargetBufferBytes(8 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .setBackBuffer(30_000, true)
                .build()
        }

        // Collect DSP (10-band/AutoEq + loudness bypass) and ListenBrainz preferences off Main.
        scope.launch(Dispatchers.IO) {
            data class DspAndScrobblePrefs(
                val eq10Enabled: Boolean,
                val eq10Gains: String,
                val eqPreampDb: Float,
                val autoEqText: String,
                val normalizeAudio: Boolean,
                val speakerBypass: Boolean,
                val lbEnabled: Boolean,
                val lbToken: String,
                val pauseHistory: Boolean,
            )

            var lastEqConfig: List<Any>? = null
            dataStore.data
                .map { prefs ->
                    DspAndScrobblePrefs(
                        eq10Enabled = prefs[Eq10BandEnabledKey] ?: false,
                        eq10Gains = prefs[Eq10BandGainsKey] ?: "0,0,0,0,0,0,0,0,0,0",
                        eqPreampDb = prefs[EqPreampDbKey] ?: 0f,
                        autoEqText = prefs[EqAutoEqProfileTextKey] ?: "",
                        normalizeAudio = prefs[AudioNormalizationKey] ?: true,
                        speakerBypass = prefs[LoudnessNormSpeakerBypassKey] ?: false,
                        lbEnabled = prefs[ListenBrainzEnabledKey] ?: false,
                        lbToken = prefs[ListenBrainzTokenKey].orEmpty(),
                        pauseHistory = prefs[PauseListenHistoryKey] ?: false,
                    )
                }
                .distinctUntilChanged()
                .collect { prefs ->
                    val eqKey = listOf<Any>(
                        prefs.eq10Enabled,
                        prefs.eq10Gains,
                        prefs.eqPreampDb,
                        prefs.autoEqText,
                    )
                    if (eqKey != lastEqConfig) {
                        lastEqConfig = eqKey
                        val parametric = if (prefs.autoEqText.isNotBlank()) {
                            AutoEqParser.parse(prefs.autoEqText)
                        } else {
                            null
                        }
                        equalizerProcessor.configure(
                            enabled = prefs.eq10Enabled,
                            gainsDb = EqLayout.decodeGains(prefs.eq10Gains),
                            preampDb = prefs.eqPreampDb,
                            parametricProfile = parametric,
                        )
                    }

                    audioNormalizationEnabled = prefs.normalizeAudio
                    loudnessNormSpeakerBypass = prefs.speakerBypass
                    pauseListenHistoryCached = prefs.pauseHistory

                    val previousToken = listenBrainzToken
                    listenBrainzEnabled = prefs.lbEnabled
                    listenBrainzToken = prefs.lbToken
                    if (prefs.lbToken != previousToken) {
                        scrobbleOutbox.clearPauseIfTokenChanged(prefs.lbToken)
                    }
                    if (prefs.lbEnabled && prefs.lbToken.isNotBlank()) {
                        flushListenBrainzOutbox()
                    }

                    withContext(Dispatchers.Main) {
                        applyLoudnessProcessorState()
                    }
                }
        }

        // Cache crossfade / DJ Automix preferences off Dispatchers.Main so crossfadeJob never blocks.
        scope.launch(Dispatchers.IO) {
            dataStore.data
                .map { prefs ->
                    listOf(
                        prefs[DjAutomixEnabledKey] ?: false,
                        prefs[CrossfadeEnabledKey] ?: false,
                        (prefs[DjAutomixDurationKey] ?: 8f).coerceIn(4f, 12f),
                        prefs[DjAutomixSkipOutroSilenceKey] ?: true,
                        (prefs[CrossfadeDurationKey] ?: 4f).coerceIn(1f, 12f),
                        prefs[CrossfadeGaplessKey] ?: true,
                        prefs[DjAutomixBassSwapKey] ?: true,
                    )
                }
                .distinctUntilChanged()
                .collect { values ->
                    djAutomixEnabled = values[0] as Boolean
                    crossfadeEnabled = values[1] as Boolean
                    djAutomixDurationSec = values[2] as Float
                    djAutomixSkipOutroSilence = values[3] as Boolean
                    crossfadeDurationSec = values[4] as Float
                    crossfadeGaplessSameAlbum = values[5] as Boolean
                    djAutomixBassSwapEnabled = values[6] as Boolean
                }
        }

        // Start DJ-style Automix & equal-power crossfade monitor
        // (DjAutomixEnabledKey takes priority over plain CrossfadeEnabledKey)
        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            while (isActive) {
                delay(150L)
                if (!::player.isInitialized || isCrossfading || !player.isPlaying) continue
                val automixOn = djAutomixEnabled
                val crossfadeOn = crossfadeEnabled
                if (!automixOn && !crossfadeOn) continue

                val duration = player.duration
                if (duration == C.TIME_UNSET || !player.hasNextMediaItem()) continue

                if (automixOn) {
                    val automixSec = djAutomixDurationSec
                    val automixDurationMs = (automixSec * 1000f).toLong()
                    val skipOutroSilence = djAutomixSkipOutroSilence
                    val outroLeadMs = if (skipOutroSilence) 1_200L else 200L
                    val blendWindow = automixDurationMs + outroLeadMs
                    if (duration <= blendWindow + 2_000L) continue
                    val remaining = duration - player.currentPosition
                    if (remaining !in 120L..blendWindow) continue

                    val gaplessSameAlbum = crossfadeGaplessSameAlbum
                    if (gaplessSameAlbum && isSameAlbumAsNext()) continue

                    val bassSwapEnabled = djAutomixBassSwapEnabled
                    val outgoingMediaId = player.currentMediaItem?.mediaId
                    eqUserDirtyDuringCrossfade = false
                    proAudioSetupDeferred = false
                    isCrossfading = true
                    loudnessProcessor.setHoldLimiter(true)

                    val eq = if (bassSwapEnabled) equalizer else null
                    val originalEqEnabled = eq?.let { runCatching { it.enabled }.getOrNull() }
                    val bandCount = eq?.let { runCatching { it.numberOfBands.toInt() }.getOrNull() } ?: 0
                    val range = eq?.let { runCatching { it.bandLevelRange }.getOrNull() }
                    val minMb = range?.getOrNull(0)?.toInt() ?: -1500
                    val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
                    val bassBandCount = when {
                        bandCount >= 4 -> 2
                        bandCount >= 1 -> 1
                        else -> 0
                    }
                    val savedAllBandLevels = if (eq != null && originalEqEnabled == false && bassBandCount > 0) {
                        (0 until bandCount).mapNotNull { b ->
                            runCatching { b.toShort() to eq.getBandLevel(b.toShort()) }.getOrNull()
                        }
                    } else {
                        emptyList()
                    }
                    val savedBassLevels = if (eq != null && originalEqEnabled == true && bassBandCount > 0) {
                        (0 until bassBandCount).mapNotNull { b ->
                            runCatching { b.toShort() to eq.getBandLevel(b.toShort()) }.getOrNull()
                        }
                    } else {
                        emptyList()
                    }
                    val bassTargets = when {
                        originalEqEnabled == true -> savedBassLevels
                        originalEqEnabled == false && savedAllBandLevels.size == bandCount ->
                            (0 until bassBandCount).map { it.toShort() to 0.toShort() }
                        else -> emptyList()
                    }
                    var eqModified = false

                    try {
                        val steps = 24
                        val halfFadeMs = (automixDurationMs / 2L).coerceAtLeast(1_500L)
                        val stepDelay = (halfFadeMs / steps).coerceAtLeast(25L)
                        val maxBassCutMb = -700f
                        val headroomFloor = 0.88f
                        val headroomSpan = 1f - headroomFloor

                        if (eq != null && bassTargets.isNotEmpty() && !eqUserDirtyDuringCrossfade) {
                            eqModified = true
                            if (originalEqEnabled == false) {
                                // Start from transparent flat baseline so stale EQ curves don't jump in
                                for ((band, _) in savedAllBandLevels) {
                                    runCatching { eq.setBandLevel(band, 0.toShort()) }
                                }
                                runCatching { eq.enabled = true }
                            }
                        }

                        var completedFadeOut = true
                        // Equal-power cosine fade-out with DJ Bass Swap & midpoint headroom trim
                        for (i in 1..steps) {
                            if (!player.isPlaying || player.currentMediaItem?.mediaId != outgoingMediaId) {
                                completedFadeOut = false
                                break
                            }
                            val t = i.toFloat() / steps
                            val headroom = 1f - headroomSpan * t
                            fadeFactor = (kotlin.math.cos(t * (Math.PI / 2.0)).toFloat() * headroom)
                                .coerceIn(0f, 1f)
                            applyEffectiveVolume()

                            if (eq != null && eqModified && !eqUserDirtyDuringCrossfade && bassTargets.isNotEmpty()) {
                                val cutMb = kotlin.math.round(maxBassCutMb * t).toInt()
                                for ((band, baseMb) in bassTargets) {
                                    val targetMb = (baseMb.toInt() + cutMb).coerceIn(minMb, maxMb)
                                    runCatching { eq.setBandLevel(band, targetMb.toShort()) }
                                }
                            }
                            delay(stepDelay)
                        }

                        if (completedFadeOut && player.isPlaying && player.hasNextMediaItem() &&
                            player.currentMediaItem?.mediaId == outgoingMediaId
                        ) {
                            player.seekToNextMediaItem()
                            // Equal-power sine fade-in, lifting bass baseline & headroom smoothly
                            for (i in 1..steps) {
                                if (!player.isPlaying) break
                                val t = i.toFloat() / steps
                                val headroom = headroomFloor + headroomSpan * t
                                fadeFactor = (kotlin.math.sin(t * (Math.PI / 2.0)).toFloat() * headroom)
                                    .coerceIn(0f, 1f)
                                applyEffectiveVolume()

                                if (eq != null && eqModified && !eqUserDirtyDuringCrossfade && bassTargets.isNotEmpty()) {
                                    val cutMb = kotlin.math.round(maxBassCutMb * (1f - t)).toInt()
                                    for ((band, baseMb) in bassTargets) {
                                        val targetMb = (baseMb.toInt() + cutMb).coerceIn(minMb, maxMb)
                                        runCatching { eq.setBandLevel(band, targetMb.toShort()) }
                                    }
                                }
                                delay(stepDelay)
                            }
                            fadeFactor = 1f
                            applyEffectiveVolume()
                        }
                    } finally {
                        val userModifiedEq = eqUserDirtyDuringCrossfade
                        val deferredSetup = proAudioSetupDeferred
                        eqUserDirtyDuringCrossfade = false
                        proAudioSetupDeferred = false
                        if (eq != null && eqModified && !userModifiedEq) {
                            val levelsToRestore = if (originalEqEnabled == false) {
                                savedAllBandLevels
                            } else {
                                savedBassLevels
                            }
                            for ((band, baseMb) in levelsToRestore) {
                                runCatching { eq.setBandLevel(band, baseMb) }
                            }
                            if (originalEqEnabled != null) {
                                runCatching { eq.enabled = originalEqEnabled }
                            }
                        }
                        fadeFactor = 1f
                        applyEffectiveVolume()
                        loudnessProcessor.setHoldLimiter(false)
                        isCrossfading = false
                        if (userModifiedEq || deferredSetup) {
                            setupProAudioEffects()
                        }
                    }
                } else {
                    val fadeSec = crossfadeDurationSec
                    val fadeMs = (fadeSec * 1000f).toLong()
                    if (duration <= fadeMs + 2_000L) continue
                    val remaining = duration - player.currentPosition
                    if (remaining !in 120L..fadeMs) continue

                    val gaplessSameAlbum = crossfadeGaplessSameAlbum
                    if (gaplessSameAlbum && isSameAlbumAsNext()) continue

                    val outgoingMediaId = player.currentMediaItem?.mediaId
                    eqUserDirtyDuringCrossfade = false
                    proAudioSetupDeferred = false
                    isCrossfading = true
                    loudnessProcessor.setHoldLimiter(true)
                    try {
                        val steps = 16
                        val halfFadeMs = (fadeMs / 2L).coerceAtLeast(300L)
                        val stepDelay = (halfFadeMs / steps).coerceAtLeast(25L)
                        var completedFadeOut = true
                        // Equal-power fade-out (cosine curve)
                        for (i in 1..steps) {
                            if (!player.isPlaying || player.currentMediaItem?.mediaId != outgoingMediaId) {
                                completedFadeOut = false
                                break
                            }
                            val t = i.toFloat() / steps
                            fadeFactor = kotlin.math.cos(t * (Math.PI / 2.0)).toFloat().coerceIn(0f, 1f)
                            applyEffectiveVolume()
                            delay(stepDelay)
                        }
                        if (completedFadeOut && player.isPlaying && player.hasNextMediaItem() &&
                            player.currentMediaItem?.mediaId == outgoingMediaId
                        ) {
                            player.seekToNextMediaItem()
                            // Equal-power fade-in (sine curve)
                            for (i in 1..steps) {
                                if (!player.isPlaying) break
                                val t = i.toFloat() / steps
                                fadeFactor = kotlin.math.sin(t * (Math.PI / 2.0)).toFloat().coerceIn(0f, 1f)
                                applyEffectiveVolume()
                                delay(stepDelay)
                            }
                            fadeFactor = 1f
                            applyEffectiveVolume()
                        }
                    } finally {
                        val deferredSetup = proAudioSetupDeferred || eqUserDirtyDuringCrossfade
                        eqUserDirtyDuringCrossfade = false
                        proAudioSetupDeferred = false
                        fadeFactor = 1f
                        applyEffectiveVolume()
                        loudnessProcessor.setHoldLimiter(false)
                        isCrossfading = false
                        if (deferredSetup) {
                            setupProAudioEffects()
                        }
                    }
                }
            }
        }

        val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wifiLock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiManager?.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "WavynMusic:WifiLock")
        } else {
            wifiManager?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "WavynMusic:WifiLock")
        }?.apply { setReferenceCounted(false) }

        player =
            ExoPlayer
                .Builder(this)
                .setMediaSourceFactory(createMediaSourceFactory())
                .setRenderersFactory(createRenderersFactory())
                .setLoadControl(loadControl)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    false,
                ).setSeekBackIncrementMs(5000)
                .setSeekForwardIncrementMs(5000)
                .build()
                .apply {
                    addListener(this@MusicService)
                    sleepTimer = SleepTimer(scope, this)
                    addListener(sleepTimer)
                    addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))
                    setOffloadEnabled(dataStore.get(AudioOffload, false))
                }

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setupAudioFocusRequest()

        // Register Bluetooth audio device callback for auto-resume
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)

        // Register ContentObserver for pause-on-mute — more reliable than
        // Player.Listener.onDeviceVolumeChanged which only fires for ExoPlayer API calls.
        volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (!pauseOnMuteEnabled) return
                val streamVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                val isMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || streamVol == 0
                } else {
                    streamVol == 0
                }
                if (isMuted) {
                    if (player.isPlaying) {
                        wasPlayingBeforeVolumeMute = true
                        isPausedByVolumeMute = true
                        player.pause()
                    }
                } else {
                    if (wasPlayingBeforeVolumeMute && isPausedByVolumeMute && !player.isPlaying) {
                        wasPlayingBeforeVolumeMute = false
                        isPausedByVolumeMute = false
                        player.play()
                    }
                }
            }
        }
        val musicVolumeUri = Settings.System.getUriFor("volume_music_speaker")
        if (musicVolumeUri != null) {
            contentResolver.registerContentObserver(
                musicVolumeUri,
                false,
                volumeObserver!!
            )
        } else {
            contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver!!
            )
        }
        
        // Initialize Google Cast handler
        castConnectionHandler = CastConnectionHandler(this, scope, this)
        
        // Initialize Google Cast - only if permissions are granted
        // On Android 12 and below, location permission is required for Cast device discovery
        try {
            val hasRequiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+: Only NEARBY_WIFI_DEVICES permission is needed
                ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
            } else {
                // Android 12 and below: Location permission is required
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            }
            
            if (hasRequiredPermissions) {
                castConnectionHandler.initialize()
                Log.d("MusicService", "CastConnectionHandler initialized")
            } else {
                Log.d("MusicService", "Skipping Cast initialization - required permissions not granted")
            }
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to initialize Cast: ${e.message}", e)
        }
        
        // Initialize Spatial Audio Manager (Audio AR)
        try {
            spatialAudioManager = SpatialAudioManager(this, dataStore)
            spatialAudioManager?.loadCalibrationPoint()
            Log.d("MusicService", "SpatialAudioManager initialized")
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to initialize SpatialAudioManager: ${e.message}", e)
        }
        
        // Initialize DLNA
        try {
            if (::dlnaManager.isInitialized) {
                dlnaManager.start()
                Log.d("MusicService", "DLNA service initialized")
                
                // Monitor DLNA device selection changes
                scope.launch {
                    dlnaManager.selectedDevice.collect { device ->
                        if (device != null) {
                            Log.d("MusicService", "DLNA device selected: ${device.name}")
                            // If currently playing, stream to DLNA device
                            if (player.playbackState == Player.STATE_READY && player.currentMediaItem != null) {
                                val metadata = currentMediaMetadata.value
                                val mediaUrl = player.currentMediaItem?.localConfiguration?.uri?.toString() ?: ""
                                
                                if (mediaUrl.isNotEmpty()) {
                                    val success = dlnaManager.playMedia(
                                        mediaUrl = mediaUrl,
                                        title = metadata?.title ?: "",
                                        artist = metadata?.artists?.firstOrNull()?.name ?: ""
                                    )
                                    
                                    if (success) {
                                        // Pause local player
                                        player.pause()
                                    }
                                }
                            }
                        } else {
                            Log.d("MusicService", "DLNA device deselected, resuming local playback")
                            // Resume local playback if it was paused for DLNA
                            if (player.playbackState == Player.STATE_READY && !player.playWhenReady) {
                                player.play()
                            }
                        }
                    }
                }
            } else {
                Log.w("MusicService", "DLNA manager not initialized by Hilt")
            }
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to initialize DLNA: ${e.message}", e)
            reportException(e)
        }

        mediaLibrarySessionCallback.apply {
            toggleLike = ::toggleLike
            toggleStartRadio = ::toggleStartRadio
            toggleLibrary = ::toggleLibrary
        }
        mediaSession =
            MediaLibrarySession
                .Builder(this, player, mediaLibrarySessionCallback)
                .setSessionActivity(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, MainActivity::class.java),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).setBitmapLoader(CoilBitmapLoader(this, scope))
                .build()
        player.repeatMode = dataStore.get(RepeatModeKey, REPEAT_MODE_OFF)

        // Remember shuffle mode across restarts
        if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
            player.shuffleModeEnabled = dataStore.get(ShuffleModeKey, false)
        }

        // Keep a connected controller so that notification works
        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener({ controllerFuture.get() }, MoreExecutors.directExecutor())

        // connectivityManager initialized at start of onCreate
        // connectivityObserver initialized at start of onCreate

        scope.launch {
            connectivityObserver.networkStatus.collect { isConnected ->
                isNetworkConnected.value = isConnected
                if (isConnected) {
                    flushListenBrainzOutbox()
                }
                if (isConnected && waitingForNetworkConnection.value) {
                    // Simple auto-play logic like OuterTune
                    waitingForNetworkConnection.value = false
                    if (player.currentMediaItem != null && player.playWhenReady) {
                        player.prepare()
                        player.play()
                    }
                }
            }
        }

        playerVolume.collectLatest(scope) {
            applyEffectiveVolume()
        }

        playerVolume.debounce(1000).collect(scope) { volume ->
            dataStore.edit { settings ->
                settings[PlayerVolumeKey] = volume
            }
        }

        currentSong.debounce(1000).collect(scope) { song ->
            updateNotification()
        }

        combine(
            currentMediaMetadata.distinctUntilChangedBy { it?.id },
            dataStore.data.map { it[ShowLyricsKey] ?: false }.distinctUntilChanged(),
        ) { mediaMetadata, showLyrics ->
            mediaMetadata to showLyrics
        }.collectLatest(scope) { pair ->
            val p = pair as Pair<*, *>
            val mediaMetadata = p.first as? iad1tya.echo.music.models.MediaMetadata
            val showLyrics = p.second as Boolean
            if (showLyrics && mediaMetadata != null && database.lyrics(mediaMetadata.id)
                    .first() == null
            ) {
                val lyrics = lyricsHelper.getLyricsWithProvider(mediaMetadata)
                // Check again if lyrics were added manually during the fetch duration
                if (database.lyrics(mediaMetadata.id).first() == null) {
                    database.query {
                        upsert(
                            LyricsEntity(
                                id = mediaMetadata.id,
                                lyrics = lyrics.lyrics,
                                provider = lyrics.providerName,
                            ),
                        )
                    }
                }
            }
        }

        // SponsorBlock Integration
        val currentSkipSegments = MutableStateFlow<List<SponsorBlockService.Segment>>(emptyList())
        
        combine(
            currentMediaMetadata.distinctUntilChangedBy { it?.id },
            dataStore.data.map { it[SponsorBlockEnabledKey] ?: false }.distinctUntilChanged()
        ) { media, enabled ->
             media to enabled
        }.collectLatest(scope) { pair ->
            val p = pair as Pair<*, *>
            val media = p.first as? iad1tya.echo.music.models.MediaMetadata
            val enabled = p.second as Boolean
            if (enabled && media != null) {
                currentSkipSegments.value = SponsorBlockService.getSkipSegments(media.id)
            } else {
                currentSkipSegments.value = emptyList()
            }
        }

        // SponsorBlock Skipper
        scope.launch {
            while (isActive) {
                delay(1000L)
                if (player.isPlaying && currentSkipSegments.value.isNotEmpty()) {
                    val position = player.currentPosition / 1000f
                    val segment = currentSkipSegments.value.firstOrNull { position >= it.start && position < it.end }
                    
                    if (segment != null) {
                        player.seekTo((segment.end * 1000).toLong())
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@MusicService, "Skipped ${segment.category}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }

        dataStore.data
            .map { it[PauseOnMute] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) {
                pauseOnMuteEnabled = it
            }

        dataStore.data
            .map { it[SkipSilenceKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) {
                player.skipSilenceEnabled = it
            }

        dataStore.data
            .map { (it[MusicHapticsEnabledKey] ?: false) to (it[PremiumVisualizerKey] ?: true) }
            .distinctUntilChanged()
            .collectLatest(scope) { (hapticsEnabled, visualizerEnabled) ->
                musicHapticsEnabled = hapticsEnabled
                premiumVisualizerEnabled = visualizerEnabled
                updateMusicHapticsState()
            }

        combine(
            currentFormat,
            dataStore.data
                .map { it[AudioNormalizationKey] ?: true }
                .distinctUntilChanged(),
        ) { format, normalizeAudio ->
            format to normalizeAudio
        }.collectLatest(scope) { pair -> 
            // Audio effects initialization
            openAudioEffectSession()
            setupLoudnessEnhancer()
        }

        dataStore.data
            .map {
                listOf(
                    it[EqualizerEnabledKey] ?: false,
                    it[ProEqEnabledKey] ?: false,
                    it[ProEqGainDbKey] ?: 0f,
                    it[EqualizerBandLevelsMbKey] ?: "",
                    it[EqualizerOutputGainEnabledKey] ?: false,
                    it[EqualizerOutputGainMbKey] ?: 0,
                    it[EqualizerBassBoostEnabledKey] ?: false,
                    it[EqualizerBassBoostStrengthKey] ?: 0,
                    it[EqualizerVirtualizerEnabledKey] ?: false,
                    it[EqualizerVirtualizerStrengthKey] ?: 0,
                    it[SpatialAudioEnabledKey] ?: false,
                    it[SpatialAudioStrengthKey] ?: 500,
                    it[AudioArEnabledKey] ?: false,
                    it[AudioEngineModeKey] ?: AudioEngineMode.STANDARD.name,
                )
            }
            .distinctUntilChanged()
            .collectLatest(scope) {
                if (isCrossfading) {
                    eqUserDirtyDuringCrossfade = true
                    proAudioSetupDeferred = true
                } else {
                    setupProAudioEffects()
                }
            }

        if (dataStore.get(PersistentQueueKey, true)) {
            runCatching {
                filesDir.resolve(PERSISTENT_QUEUE_FILE).inputStream().use { fis ->
                    ObjectInputStream(fis).use { oos ->
                        oos.readObject() as PersistQueue
                    }
                }
            }.onSuccess { queue ->
                // Convert back to proper queue type
                val restoredQueue = queue.toQueue()
                playQueue(
                    queue = restoredQueue,
                    playWhenReady = false,
                )
            }
            runCatching {
                filesDir.resolve(PERSISTENT_AUTOMIX_FILE).inputStream().use { fis ->
                    ObjectInputStream(fis).use { oos ->
                        oos.readObject() as PersistQueue
                    }
                }
            }.onSuccess { queue ->
                automixItems.value = queue.items.map { it.toMediaItem() }
            }

            // Restore player state
            runCatching {
                filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE).inputStream().use { fis ->
                    ObjectInputStream(fis).use { oos ->
                        oos.readObject() as PersistPlayerState
                    }
                }
            }.onSuccess { playerState ->
                // Restore player settings after queue is loaded
                scope.launch {
                    delay(1000) // Wait for queue to be loaded
                    player.repeatMode = playerState.repeatMode
                    player.shuffleModeEnabled = playerState.shuffleModeEnabled
                    playerVolume.value = playerState.volume.coerceIn(0f, 1f)
                    applyEffectiveVolume()

                    // Restore position if it's still valid
                    if (playerState.currentMediaItemIndex < player.mediaItemCount) {
                        player.seekTo(playerState.currentMediaItemIndex, playerState.currentPosition)
                    }
                }
            }
        }

        // Save queue periodically to prevent queue loss from crash or force kill

        // Discord RPC initialization
        dataStore.data
            .map { it[DiscordTokenKey] to (it[EnableDiscordRPCKey] ?: true) }
            .debounce(300)
            .distinctUntilChanged()
            .collect(scope) { (key, enabled) ->
                if (discordRpc?.isRpcRunning() == true) {
                    discordRpc?.closeRPC()
                }
                discordRpc = null
                if (key != null && enabled) {
                    discordRpc = DiscordRPC(this, key)
                    if (player.playbackState == Player.STATE_READY && player.playWhenReady) {
                        currentSong.value?.let {
                            updateDiscordRPC(it, true)
                        }
                    }
                }
            }

        // Last.fm scrobble initialization
        dataStore.data
            .map { it[EnableLastFMScrobblingKey] ?: false }
            .debounce(300)
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                if (enabled && scrobbleManager == null) {
                    val delayPercent = dataStore.get(ScrobbleDelayPercentKey, LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT)
                    val minSongDuration = dataStore.get(ScrobbleMinSongDurationKey, LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION)
                    val delaySeconds = dataStore.get(ScrobbleDelaySecondsKey, LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS)
                    scrobbleManager = ScrobbleManager(
                        scope,
                        minSongDuration = minSongDuration,
                        scrobbleDelayPercent = delayPercent,
                        scrobbleDelaySeconds = delaySeconds
                    )
                    scrobbleManager?.useNowPlaying = dataStore.get(LastFMUseNowPlaying, false)
                } else if (!enabled && scrobbleManager != null) {
                    scrobbleManager?.destroy()
                    scrobbleManager = null
                }
            }

        dataStore.data
            .map { it[LastFMUseNowPlaying] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) {
                scrobbleManager?.useNowPlaying = it
            }

        dataStore.data
            .map { prefs ->
                Triple(
                    prefs[ScrobbleDelayPercentKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
                    prefs[ScrobbleMinSongDurationKey] ?: LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
                    prefs[ScrobbleDelaySecondsKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS
                )
            }
            .distinctUntilChanged()
            .collect(scope) { (delayPercent, minSongDuration, delaySeconds) ->
                scrobbleManager?.let {
                    it.scrobbleDelayPercent = delayPercent
                    it.minSongDuration = minSongDuration
                    it.scrobbleDelaySeconds = delaySeconds
                }
            }

        // Watch Discord customization preferences
        dataStore.data
            .map {
                listOf(
                    it[DiscordUseDetailsKey],
                    it[DiscordAdvancedModeKey],
                    it[DiscordStatusKey],
                    it[DiscordButton1TextKey],
                    it[DiscordButton1VisibleKey],
                    it[DiscordButton2TextKey],
                    it[DiscordButton2VisibleKey],
                    it[DiscordActivityTypeKey],
                    it[DiscordActivityNameKey]
                )
            }
            .debounce(300)
            .distinctUntilChanged()
            .collect(scope) {
                if (player.playbackState == Player.STATE_READY) {
                    currentSong.value?.let { song ->
                        updateDiscordRPC(song, true)
                    }
                }
            }

        scope.launch {
            while (isActive) {
                delay(30.seconds)
                if (dataStore.get(PersistentQueueKey, true)) {
                    saveQueueToDisk()
                }
            }
        }

        // Save queue more frequently when playing to ensure state is preserved
        scope.launch {
            while (isActive) {
                delay(10.seconds)
                if (dataStore.get(PersistentQueueKey, true) && player.isPlaying) {
                    saveQueueToDisk()
                }
            }
        }
        } catch (e: Exception) {
            Log.e("MusicService", "Critical error during service initialization", e)
            reportException(e)
            // Try to cleanup partially initialized components
            try {
                if (::player.isInitialized) {
                    player.release()
                }
                if (::mediaSession.isInitialized) {
                    mediaSession.release()
                }
            } catch (cleanupError: Exception) {
                Log.e("MusicService", "Error during cleanup", cleanupError)
            }
            stopSelf()
            throw e // Re-throw to let system know service failed to start
        }
    }

    private fun setupAudioFocusRequest() {
        audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { focusChange ->
                handleAudioFocusChange(focusChange)
            }
            .setAcceptsDelayedFocusGain(true)
            .build()
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true

                if (wasPlayingBeforeAudioFocusLoss) {
                    player.play()
                    wasPlayingBeforeAudioFocusLoss = false
                }

                duckFactor = 1f
                applyEffectiveVolume()

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = false

                if (player.isPlaying) {
                    player.pause()
                }

                abandonAudioFocus()

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = player.isPlaying

                if (player.isPlaying) {
                    player.pause()
                }

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {

                hasAudioFocus = false

                wasPlayingBeforeAudioFocusLoss = player.isPlaying

                duckFactor = 0.2f
                if (player.isPlaying) {
                    applyEffectiveVolume()
                }

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {

                hasAudioFocus = true

                if (wasPlayingBeforeAudioFocusLoss) {
                    player.play()
                    wasPlayingBeforeAudioFocusLoss = false
                }

                duckFactor = 1f
                applyEffectiveVolume()

                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                hasAudioFocus = true

                duckFactor = 1f
                applyEffectiveVolume()

                lastAudioFocusState = focusChange
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true

        audioFocusRequest?.let { request ->
            val result = audioManager.requestAudioFocus(request)
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            return hasAudioFocus
        }
        return false
    }

    private fun abandonAudioFocus() {
        if (hasAudioFocus) {
            audioFocusRequest?.let { request ->
                audioManager.abandonAudioFocusRequest(request)
                hasAudioFocus = false
            }
        }
    }

    fun hasAudioFocusForPlayback(): Boolean {
        return hasAudioFocus
    }
    


    private fun waitOnNetworkError() {
        waitingForNetworkConnection.value = true
    }

    private fun skipOnError() {
        /**
         * Auto skip to the next media item on error.
         *
         * To prevent a "runaway diesel engine" scenario, force the user to take action after
         * too many errors come up too quickly. Pause to show player "stopped" state
         */
        consecutivePlaybackErr += 2
        val nextWindowIndex = player.nextMediaItemIndex

        if (consecutivePlaybackErr <= MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET) {
            player.seekTo(nextWindowIndex, C.TIME_UNSET)
            player.prepare()
            player.play()
            return
        }

        player.pause()
        consecutivePlaybackErr = 0
    }

    private fun stopOnError() {
        player.pause()
    }

    private fun updateNotification() {
        mediaSession.setCustomLayout(
            listOf(
                CommandButton
                    .Builder()
                    .setDisplayName(
                        getString(
                            if (currentSong.value?.song?.liked ==
                                true
                            ) {
                                R.string.action_remove_like
                            } else {
                                R.string.action_like
                            },
                        ),
                    )
                    .setIconResId(if (currentSong.value?.song?.liked == true) R.drawable.favorite else R.drawable.favorite_border)
                    .setSessionCommand(CommandToggleLike)
                    .setEnabled(currentSong.value != null)
                    .build(),
                CommandButton
                    .Builder()
                    .setDisplayName(
                        getString(
                            when (player.repeatMode) {
                                REPEAT_MODE_OFF -> R.string.repeat_mode_off
                                REPEAT_MODE_ONE -> R.string.repeat_mode_one
                                REPEAT_MODE_ALL -> R.string.repeat_mode_all
                                else -> throw IllegalStateException()
                            },
                        ),
                    ).setIconResId(
                        when (player.repeatMode) {
                            REPEAT_MODE_OFF -> R.drawable.repeat
                            REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                            REPEAT_MODE_ALL -> R.drawable.repeat_on
                            else -> throw IllegalStateException()
                        },
                    ).setSessionCommand(CommandToggleRepeatMode)
                    .build(),
                CommandButton
                    .Builder()
                    .setDisplayName(getString(if (player.shuffleModeEnabled) R.string.action_shuffle_off else R.string.action_shuffle_on))
                    .setIconResId(if (player.shuffleModeEnabled) R.drawable.shuffle_on else R.drawable.shuffle)
                    .setSessionCommand(CommandToggleShuffle)
                    .build(),
                CommandButton.Builder()
                    .setDisplayName(getString(R.string.start_radio))
                    .setIconResId(R.drawable.radio)
                    .setSessionCommand(CommandToggleStartRadio)
                    .setEnabled(currentSong.value != null)
                    .build(),
            ),
        )
    }

    private suspend fun recoverSong(
        mediaId: String,
        playbackData: YTPlayerUtils.PlaybackData? = null
    ) {
        val song = database.song(mediaId).first()
        val mediaMetadata = withContext(Dispatchers.Main) {
            player.findNextMediaItemById(mediaId)?.metadata
        } ?: return
        val duration = song?.song?.duration?.takeIf { it != -1 }
            ?: mediaMetadata.duration.takeIf { it != -1 }
            ?: (playbackData?.videoDetails ?: YTPlayerUtils.playerResponseForMetadata(mediaId)
                .getOrNull()?.videoDetails)?.lengthSeconds?.toInt()
            ?: -1
        database.query {
            if (song == null) insert(mediaMetadata.copy(duration = duration))
            else if (song.song.duration == -1) update(song.song.copy(duration = duration))
        }
        if (!database.hasRelatedSongs(mediaId)) {
            val relatedEndpoint =
                YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint
                    ?: return
            val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
            database.query {
                relatedPage.songs
                    .map(SongItem::toMediaMetadata)
                    .onEach(::insert)
                    .map {
                        RelatedSongMap(
                            songId = mediaId,
                            relatedSongId = it.id
                        )
                    }
                    .forEach(::insert)
            }
        }
    }

    fun playQueue(
        queue: Queue,
        playWhenReady: Boolean = true,
    ) {
        if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main) + Job()
        currentQueue = queue
        queueTitle = null
        player.shuffleModeEnabled = false
        if (queue.preloadItem != null) {
            player.setMediaItem(queue.preloadItem!!.toMediaItem())
            player.prepare()
            player.playWhenReady = playWhenReady
        }
        scope.launch(SilentHandler) {
            val initialStatus =
                withContext(Dispatchers.IO) {
                    queue.getInitialStatus().filterExplicit(dataStore.get(HideExplicitKey, false))
                }.let { status ->
                    // Filter video songs from initial queue
                    val hideVideos = dataStore.get(HideVideoSongsKey, false)
                    if (hideVideos) {
                        status.copy(items = status.items.filterVideoSongs(true))
                    } else status
                }
            if (currentQueue != queue) return@launch
            if (initialStatus.title != null) {
                queueTitle = initialStatus.title
            }
            if (initialStatus.items.isEmpty()) return@launch
            if (queue.preloadItem != null) {
                val safeIndex = initialStatus.mediaItemIndex.coerceIn(0, initialStatus.items.lastIndex)
                if (safeIndex > 0) {
                    player.addMediaItems(
                        0,
                        initialStatus.items.subList(0, safeIndex)
                    )
                }
                if (safeIndex + 1 < initialStatus.items.size) {
                    player.addMediaItems(
                        initialStatus.items.subList(
                            safeIndex + 1,
                            initialStatus.items.size
                        )
                    )
                }
            } else {
                val safeIndex = initialStatus.mediaItemIndex.coerceIn(0, initialStatus.items.lastIndex)
                player.setMediaItems(
                    initialStatus.items,
                    safeIndex,
                    initialStatus.position,
                )
                player.prepare()
                player.playWhenReady = playWhenReady
            }
        }
    }

    fun startRadioSeamlessly() {
        val currentMediaMetadata = player.currentMetadata ?: return

        // Save current song
        val currentSong = player.currentMediaItem

        // Remove other songs from queue
        if (player.currentMediaItemIndex > 0) {
            player.removeMediaItems(0, player.currentMediaItemIndex)
        }
        if (player.currentMediaItemIndex < player.mediaItemCount - 1) {
            player.removeMediaItems(player.currentMediaItemIndex + 1, player.mediaItemCount)
        }

        scope.launch(SilentHandler) {
            val radioQueue = YouTubeQueue(
                endpoint = WatchEndpoint(videoId = currentMediaMetadata.id)
            )
            val initialStatus = radioQueue.getInitialStatus()

            if (initialStatus.title != null) {
                queueTitle = initialStatus.title
            }

            // Add radio songs after current song (skip the current song itself by id)
            val currentMediaId = currentSong?.mediaId
            val radioItems = initialStatus.items.filter { it.mediaId != currentMediaId }
            if (radioItems.isNotEmpty()) {
                player.addMediaItems(radioItems)
            }
            currentQueue = radioQueue
        }
    }

    fun getAutomixAlbum(albumId: String) {
        scope.launch(SilentHandler) {
            YouTube
                .album(albumId)
                .onSuccess {
                    getAutomix(it.album.playlistId)
                }
        }
    }

    fun getAutomix(playlistId: String? = null, videoId: String? = null) {
        if (dataStore.get(SimilarContent, true) &&
            !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) && player.repeatMode == REPEAT_MODE_ALL)) {
            scope.launch(SilentHandler) {
                val endpoint = when {
                    !playlistId.isNullOrEmpty() -> WatchEndpoint(playlistId = playlistId)
                    !videoId.isNullOrEmpty() -> WatchEndpoint(videoId = videoId)
                    else -> null
                } ?: return@launch

                YouTube.next(endpoint).onSuccess { nextResult ->
                    val radioPlaylistId = nextResult.endpoint?.playlistId
                    val radioEndpoint = if (!radioPlaylistId.isNullOrEmpty()) {
                        WatchEndpoint(playlistId = radioPlaylistId)
                    } else endpoint

                    YouTube.next(radioEndpoint).onSuccess { radioResult ->
                        val existingIds = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
                        val combined = (radioResult.items + nextResult.items)
                            .distinctBy { it.id }
                            .filter { it.id !in existingIds }
                            .map { it.toMediaItem() }
                            .filterExplicit(dataStore.get(HideExplicitKey, false))
                            .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))

                        if (combined.isNotEmpty()) {
                            automixItems.value = combined
                        }
                    }
                }
            }
        }
    }

    fun addToQueueAutomix(
        item: MediaItem,
        position: Int,
    ) {
        automixItems.value =
            automixItems.value.toMutableList().apply {
                removeAt(position)
            }
        addToQueue(listOf(item))
    }

    fun playNextAutomix(
        item: MediaItem,
        position: Int,
    ) {
        automixItems.value =
            automixItems.value.toMutableList().apply {
                removeAt(position)
            }
        playNext(listOf(item))
    }

    fun clearAutomix() {
        automixItems.value = emptyList()
    }

    fun playNext(items: List<MediaItem>) {
        // Remove duplicate tracks from queue if enabled
        if (dataStore.get(PreventDuplicateTracksInQueueKey, false)) {
            val itemIds = items.map { it.mediaId }.toSet()
            val indicesToRemove = mutableListOf<Int>()
            val currentIndex = player.currentMediaItemIndex
            for (i in 0 until player.mediaItemCount) {
                if (i != currentIndex && player.getMediaItemAt(i).mediaId in itemIds) {
                    indicesToRemove.add(i)
                }
            }
            indicesToRemove.sortedDescending().forEach { index ->
                player.removeMediaItem(index)
            }
        }

        // If queue is empty or player is idle, play immediately instead
        if (player.mediaItemCount == 0 || player.playbackState == STATE_IDLE) {
            player.setMediaItems(items)
            player.prepare()
            player.play()
            return
        }

        val insertIndex = player.currentMediaItemIndex + 1
        val shuffleEnabled = player.shuffleModeEnabled

        // Insert items immediately after the current item in the window/index space
        player.addMediaItems(insertIndex, items)
        player.prepare()

        if (shuffleEnabled) {
            // Rebuild shuffle order so that newly inserted items are played next
            val timeline = player.currentTimeline
            if (!timeline.isEmpty) {
                val size = timeline.windowCount
                val currentIndex = player.currentMediaItemIndex

                // Newly inserted indices are a contiguous range [insertIndex, insertIndex + items.size)
                val newIndices = (insertIndex until (insertIndex + items.size)).toSet()

                // Collect existing shuffle traversal order excluding current index
                val orderAfter = mutableListOf<Int>()
                var idx = currentIndex
                while (true) {
                    idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, /*shuffleModeEnabled=*/true)
                    if (idx == C.INDEX_UNSET) break
                    if (idx != currentIndex) orderAfter.add(idx)
                }

                val prevList = mutableListOf<Int>()
                var pIdx = currentIndex
                while (true) {
                    pIdx = timeline.getPreviousWindowIndex(pIdx, Player.REPEAT_MODE_OFF, /*shuffleModeEnabled=*/true)
                    if (pIdx == C.INDEX_UNSET) break
                    if (pIdx != currentIndex) prevList.add(pIdx)
                }
                prevList.reverse() // preserve original forward order

                val existingOrder = (prevList + orderAfter).filter { it != currentIndex && it !in newIndices }

                // Build new shuffle order: current -> newly inserted (in insertion order) -> rest
                val nextBlock = (insertIndex until (insertIndex + items.size)).toList()
                val finalOrder = IntArray(size)
                var pos = 0
                finalOrder[pos++] = currentIndex
                nextBlock.forEach { if (it in 0 until size) finalOrder[pos++] = it }
                existingOrder.forEach { if (pos < size) finalOrder[pos++] = it }

                // Fill any missing indices (safety) to ensure a full permutation
                if (pos < size) {
                    for (i in 0 until size) {
                        if (!finalOrder.contains(i)) {
                            finalOrder[pos++] = i
                            if (pos == size) break
                        }
                    }
                }

                player.setShuffleOrder(DefaultShuffleOrder(finalOrder, System.currentTimeMillis()))
            }
        }
    }

    fun addToQueue(items: List<MediaItem>) {
        // Remove duplicate tracks from queue if enabled
        if (dataStore.get(PreventDuplicateTracksInQueueKey, false)) {
            val itemIds = items.map { it.mediaId }.toSet()
            val indicesToRemove = mutableListOf<Int>()
            val currentIndex = player.currentMediaItemIndex
            for (i in 0 until player.mediaItemCount) {
                if (i != currentIndex && player.getMediaItemAt(i).mediaId in itemIds) {
                    indicesToRemove.add(i)
                }
            }
            indicesToRemove.sortedDescending().forEach { index ->
                player.removeMediaItem(index)
            }
        }

        player.addMediaItems(items)
        player.prepare()
    }

    private fun toggleLibrary() {
        database.query {
            currentSong.value?.let {
                update(it.song.toggleLibrary())
            }
        }
    }

    fun toggleLike() {
        database.query {
            currentSong.value?.let {
                val song = it.song.toggleLike()
                update(song)
                syncUtils.likeSong(song)

                // Check if auto-download on like is enabled and the song is now liked
                if (dataStore.get(AutoDownloadOnLikeKey, false) && song.liked) {
                    // Trigger download for the liked song
                    val downloadRequest = androidx.media3.exoplayer.offline.DownloadRequest
                        .Builder(song.id, "echo://${song.id}".toUri())
                        .setCustomCacheKey(song.id)
                        .setData(song.title.toByteArray())
                        .build()
                    androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
                        this@MusicService,
                        ExoDownloadService::class.java,
                        downloadRequest,
                        false
                    )
                }
            }
        }
    }

    fun toggleStartRadio() {
        startRadioSeamlessly()
    }

    private fun setupLoudnessEnhancer() {
        val audioSessionId = player.audioSessionId

        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
            Log.w(TAG, "setupLoudnessEnhancer: invalid audioSessionId ($audioSessionId), cannot create effect yet")
            return
        }

        // Create or recreate enhancer if needed
        if (loudnessEnhancer == null) {
            try {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
                Log.d(TAG, "LoudnessEnhancer created for sessionId=$audioSessionId")
            } catch (e: Exception) {
                reportException(e)
                loudnessEnhancer = null
                return
            }
        }

        scope.launch {
            try {
                val currentMediaId = withContext(Dispatchers.Main) {
                    player.currentMediaItem?.mediaId
                }

                if (currentMediaId != null) {
                    val format = withContext(Dispatchers.IO) {
                        database.format(currentMediaId).first()
                    }
                    val resolvedLoudnessDb = YTPlayerUtils.loudnessDbFor(currentMediaId)
                        ?: format?.loudnessDb?.toFloat()
                    val outputGainEnabled = withContext(Dispatchers.IO) {
                        dataStore.get(EqualizerOutputGainEnabledKey, false)
                    }
                    val outputGainMb = if (outputGainEnabled) {
                        withContext(Dispatchers.IO) {
                            dataStore.get(EqualizerOutputGainMbKey, 0)
                        }
                    } else {
                        0
                    }

                    withContext(Dispatchers.Main) {
                        currentTrackLoudnessDb = resolvedLoudnessDb
                        applyLoudnessProcessorState(
                            mediaId = currentMediaId,
                            resolvedLoudnessDb = resolvedLoudnessDb,
                        )
                        // Normalization is applied in LoudnessProcessor; keep LoudnessEnhancer
                        // strictly for optional manual output gain to avoid double-normalizing.
                        if (outputGainMb != 0) {
                            val clampedGain = outputGainMb.coerceIn(MIN_GAIN_MB, MAX_GAIN_MB)
                            try {
                                loudnessEnhancer?.setTargetGain(clampedGain)
                                loudnessEnhancer?.enabled = true
                                Log.d(TAG, "LoudnessEnhancer manual output gain applied: $clampedGain mB")
                            } catch (e: Exception) {
                                reportException(e)
                                releaseLoudnessEnhancer()
                            }
                        } else {
                            loudnessEnhancer?.enabled = false
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        currentTrackLoudnessDb = null
                        applyLoudnessProcessorState(mediaId = null, resolvedLoudnessDb = null)
                        loudnessEnhancer?.enabled = false
                        Log.d(TAG, "setupLoudnessEnhancer: mediaId unavailable")
                    }
                }
            } catch (e: Exception) {
                reportException(e)
                releaseLoudnessEnhancer()
            }
        }
    }


    private fun isRoutingToBuiltinSpeaker(): Boolean {
        if (!::audioManager.isInitialized) return false
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasExternalOutput = outputs.any { device ->
            val type = device.type
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                type == AudioDeviceInfo.TYPE_HDMI ||
                type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && type == AudioDeviceInfo.TYPE_HEARING_AID) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
        return !hasExternalOutput && outputs.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
    }

    private fun applyLoudnessProcessorState(
        mediaId: String? = if (::player.isInitialized) player.currentMediaItem?.mediaId else null,
        resolvedLoudnessDb: Float? = null,
    ) {
        val bypassSpeaker = loudnessNormSpeakerBypass && isRoutingToBuiltinSpeaker()
        val effectiveEnabled = audioNormalizationEnabled && !bypassSpeaker
        loudnessProcessor.setEnabled(effectiveEnabled)
        val loudnessDb = resolvedLoudnessDb
            ?: mediaId?.let { YTPlayerUtils.loudnessDbFor(it) }
            ?: currentTrackLoudnessDb
        loudnessProcessor.setLoudnessDb(loudnessDb)
    }

    private fun flushListenBrainzOutbox() {
        val token = listenBrainzToken
        if (!listenBrainzEnabled || token.isBlank()) return
        scope.launch(Dispatchers.IO) {
            scrobbleOutbox.flush(token)
        }
    }

    private fun stopListenBrainzTracking() {
        lbScrobbleJob?.cancel()
        lbScrobbleJob = null
        lbStarted = false
        lbSubmitted = false
        lbTrackMediaId = null
        lbRemainingMs = 0L
        lbTimerStartedElapsedMs = 0L
        lbTrackStartWallMs = 0L
    }

    private fun onListenBrainzTrackStart(
        metadata: iad1tya.echo.music.models.MediaMetadata?,
        durationMs: Long,
    ) {
        if (metadata == null) return
        val token = listenBrainzToken
        if (!listenBrainzEnabled || token.isBlank() || pauseListenHistoryCached) return
        if (lbStarted && lbTrackMediaId == metadata.id) return

        lbScrobbleJob?.cancel()
        lbTrackMediaId = metadata.id
        lbTrackStartWallMs = System.currentTimeMillis()
        lbStarted = true
        lbSubmitted = false

        val artistRaw = metadata.artists.joinToString(", ") { it.name }.trim()
        val trackTitle = metadata.title.trim()
        val effectiveDurationMs = when {
            durationMs > 0L && durationMs != C.TIME_UNSET -> durationMs
            metadata.duration > 0 -> metadata.duration * 1000L
            else -> 0L
        }

        if (artistRaw.isNotEmpty() && trackTitle.isNotEmpty() && !scrobbleOutbox.isPausedFor(token)) {
            scope.launch(Dispatchers.IO) {
                val code = ListenBrainzManager.submitPlayingNow(
                    token = token,
                    artist = artistRaw,
                    track = trackTitle,
                    album = metadata.album?.title,
                    durationMs = effectiveDurationMs.takeIf { it > 0L },
                    positionMs = 0L,
                    primaryArtistOnly = true,
                ).exceptionOrNull()
                if (code is iad1tya.echo.music.utils.ListenBrainzHttpException && code.statusCode == 401) {
                    scrobbleOutbox.pauseForInvalidToken(token)
                }
            }
        }

        scheduleListenBrainzThreshold(metadata, effectiveDurationMs)
    }

    private fun scheduleListenBrainzThreshold(
        metadata: iad1tya.echo.music.models.MediaMetadata,
        effectiveDurationMs: Long,
    ) {
        if (lbSubmitted || effectiveDurationMs < 30_000L) {
            lbRemainingMs = 0L
            return
        }
        lbRemainingMs = minOf(effectiveDurationMs / 2L, 240_000L).coerceAtLeast(1_000L)
        resumeListenBrainzTimer(metadata, effectiveDurationMs)
    }

    private fun pauseListenBrainzTimer() {
        lbScrobbleJob?.cancel()
        lbScrobbleJob = null
        if (lbTimerStartedElapsedMs != 0L) {
            val elapsed = SystemClock.elapsedRealtime() - lbTimerStartedElapsedMs
            lbRemainingMs = (lbRemainingMs - elapsed).coerceAtLeast(0L)
            lbTimerStartedElapsedMs = 0L
        }
    }

    private fun resumeListenBrainzTimer(
        metadata: iad1tya.echo.music.models.MediaMetadata,
        effectiveDurationMs: Long,
    ) {
        if (lbSubmitted || lbRemainingMs <= 0L) return
        val expectedMediaId = metadata.id
        val expectedStartWallMs = lbTrackStartWallMs
        lbScrobbleJob?.cancel()
        lbTimerStartedElapsedMs = SystemClock.elapsedRealtime()
        lbScrobbleJob = scope.launch {
            delay(lbRemainingMs)
            lbTimerStartedElapsedMs = 0L
            lbRemainingMs = 0L
            lbScrobbleJob = null
            if (!lbSubmitted && lbTrackMediaId == expectedMediaId && lbTrackStartWallMs == expectedStartWallMs) {
                lbSubmitted = true
                submitListenBrainzListen(metadata, expectedStartWallMs, effectiveDurationMs)
            }
        }
    }

    private fun onListenBrainzPlayStateChanged(
        isPlaying: Boolean,
        metadata: iad1tya.echo.music.models.MediaMetadata?,
        durationMs: Long,
    ) {
        if (metadata == null) return
        if (!listenBrainzEnabled || listenBrainzToken.isBlank() || pauseListenHistoryCached) {
            pauseListenBrainzTimer()
            return
        }
        val effectiveDurationMs = when {
            durationMs > 0L && durationMs != C.TIME_UNSET -> durationMs
            metadata.duration > 0 -> metadata.duration * 1000L
            else -> 0L
        }
        if (isPlaying) {
            if (!lbStarted || lbTrackMediaId != metadata.id) {
                onListenBrainzTrackStart(metadata, effectiveDurationMs)
            } else if (!lbSubmitted && lbRemainingMs == 0L && effectiveDurationMs >= 30_000L) {
                scheduleListenBrainzThreshold(metadata, effectiveDurationMs)
            } else {
                resumeListenBrainzTimer(metadata, effectiveDurationMs)
            }
        } else {
            pauseListenBrainzTimer()
        }
    }

    private fun submitListenBrainzListen(
        metadata: iad1tya.echo.music.models.MediaMetadata,
        startWallMs: Long,
        durationMs: Long,
    ) {
        val token = listenBrainzToken
        if (!listenBrainzEnabled || token.isBlank() || pauseListenHistoryCached) return
        val artistRaw = metadata.artists.joinToString(", ") { it.name }.trim()
        val trackTitle = metadata.title.trim()
        if (artistRaw.isEmpty() || trackTitle.isEmpty()) return
        val artist = ListenBrainzManager.primaryArtist(artistRaw)
        val album = metadata.album?.title
        val endWallMs = System.currentTimeMillis()
        val listenedAtSec = startWallMs / 1000L
        val tokenFp = ScrobbleOutbox.fingerprint(token)
        val duration = durationMs.takeIf { it > 0L }

        scope.launch(Dispatchers.IO) {
            val code = if (scrobbleOutbox.isPausedFor(token)) {
                401
            } else {
                ListenBrainzManager.submitListenStatus(
                    token = token,
                    artist = artist,
                    track = trackTitle,
                    album = album,
                    durationMs = duration,
                    listenedAtSec = listenedAtSec,
                    startMs = startWallMs,
                    endMs = endWallMs,
                )
            }
            when {
                code in 200..299 -> scrobbleOutbox.flush(token)
                code == 401 -> {
                    scrobbleOutbox.enqueue(
                        PendingListen(
                            artist = artist,
                            track = trackTitle,
                            album = album,
                            durationMs = duration,
                            listenedAtSec = listenedAtSec,
                            startMs = startWallMs,
                            endMs = endWallMs,
                            tokenFingerprint = tokenFp,
                        ),
                    )
                    scrobbleOutbox.pauseForInvalidToken(token)
                }
                code == ListenBrainzManager.HTTP_TRANSPORT_FAILURE ||
                    code == 408 ||
                    code == 429 ||
                    code in 500..599 -> {
                    scrobbleOutbox.enqueue(
                        PendingListen(
                            artist = artist,
                            track = trackTitle,
                            album = album,
                            durationMs = duration,
                            listenedAtSec = listenedAtSec,
                            startMs = startWallMs,
                            endMs = endWallMs,
                            tokenFingerprint = tokenFp,
                        ),
                    )
                }
            }
        }
    }

    private fun releaseLoudnessEnhancer() {
        try {
            loudnessEnhancer?.release()
            Log.d(TAG, "LoudnessEnhancer released")
        } catch (e: Exception) {
            reportException(e)
            Log.e(TAG, "Error releasing LoudnessEnhancer: ${e.message}")
        } finally {
            loudnessEnhancer = null
        }
    }

    private fun setupProAudioEffects() {
        if (isCrossfading) {
            proAudioSetupDeferred = true
            return
        }
        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) {
            if (proAudioRetryJob?.isActive != true) {
                proAudioRetryJob = scope.launch {
                    repeat(20) {
                        delay(150)
                        val retrySession = player.audioSessionId
                        if (retrySession != C.AUDIO_SESSION_ID_UNSET && retrySession > 0) {
                            setupProAudioEffects()
                            return@launch
                        }
                    }
                }
            }
            return
        }

        proAudioRetryJob?.cancel()
        proAudioRetryJob = null
        proAudioSetupJob?.cancel()

        proAudioSetupJob = scope.launch {
            data class ProAudioSettings(
                val proEqEnabled: Boolean,
                val preampDb: Float,
                val bandLevels: List<Int>,
                val bassBoostEnabled: Boolean,
                val bassBoostStrength: Int,
                val virtualizerEnabled: Boolean,
                val virtualizerStrength: Int,
                val spatialEnabled: Boolean,
                val spatialStrength: Int,
                val audioArEnabled: Boolean,
            )

            val settings = withContext(Dispatchers.IO) {
                ProAudioSettings(
                    proEqEnabled = dataStore.get(EqualizerEnabledKey, false) || dataStore.get(ProEqEnabledKey, false),
                    preampDb = dataStore.get(ProEqGainDbKey, 0f).coerceIn(-8f, 8f),
                    bandLevels = decodeBandLevelsMb(dataStore.get(EqualizerBandLevelsMbKey, "")),
                    bassBoostEnabled = dataStore.get(EqualizerBassBoostEnabledKey, false),
                    bassBoostStrength = dataStore.get(EqualizerBassBoostStrengthKey, 0).coerceIn(0, 1000),
                    virtualizerEnabled = dataStore.get(EqualizerVirtualizerEnabledKey, false),
                    virtualizerStrength = dataStore.get(EqualizerVirtualizerStrengthKey, 0).coerceIn(0, 1000),
                    spatialEnabled = dataStore.get(SpatialAudioEnabledKey, false),
                    spatialStrength = dataStore.get(SpatialAudioStrengthKey, 500).coerceIn(0, 1000),
                    audioArEnabled = dataStore.get(AudioArEnabledKey, false),
                )
            }

            withContext(Dispatchers.Main) {
                val activeSessionId = player.audioSessionId
                if (activeSessionId == C.AUDIO_SESSION_ID_UNSET || activeSessionId <= 0) return@withContext

                try {
                    if (equalizer == null) {
                        equalizer = Equalizer(0, activeSessionId)
                    }
                    if (bassBoost == null) {
                        bassBoost = BassBoost(0, activeSessionId)
                    }

                    val eq = equalizer
                    if (eq != null) {
                        val bands = eq.numberOfBands.toInt().coerceAtLeast(0)
                        val range = runCatching { eq.bandLevelRange }.getOrNull()
                        val minMb = range?.getOrNull(0)?.toInt() ?: -1500
                        val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
                        val levels = resampleLevelsByIndex(settings.bandLevels, bands)
                        val gainMb = (settings.preampDb * 100).toInt().coerceIn(-1000, 1000)

                        eqCapabilities.value =
                            EqCapabilities(
                                bandCount = bands,
                                minBandLevelMb = minMb,
                                maxBandLevelMb = maxMb,
                                centerFreqHz = (0 until bands).map { band ->
                                    (runCatching { eq.getCenterFreq(band.toShort()) }.getOrNull() ?: 0) / 1000
                                },
                                systemPresets = (0 until eq.numberOfPresets.toInt()).map { idx ->
                                    runCatching { eq.getPresetName(idx.toShort()).toString() }.getOrNull() ?: "Preset ${idx + 1}"
                                },
                            )

                        if (settings.proEqEnabled) {
                            eq.enabled = true
                            for (i in 0 until bands) {
                                val bandLevelMb = levels.getOrNull(i)?.coerceIn(minMb, maxMb) ?: (gainMb)
                                eq.setBandLevel(i.toShort(), (bandLevelMb + gainMb).coerceIn(minMb, maxMb).toShort())
                            }
                        } else {
                            eq.enabled = false
                        }
                    }

                    bassBoost?.let { bb ->
                        runCatching { bb.enabled = settings.bassBoostEnabled }
                        runCatching { bb.setStrength(settings.bassBoostStrength.toShort()) }
                    }

                    virtualizer?.let { v ->
                        runCatching { v.enabled = settings.virtualizerEnabled }
                        runCatching { v.setStrength(settings.virtualizerStrength.toShort()) }
                    }
                } catch (e: Exception) {
                    reportException(e)
                    eqCapabilities.value = null
                }

                // Apply spatial audio effects (standard + Audio AR)
                if (settings.spatialEnabled || settings.audioArEnabled) {
                    try {
                        if (virtualizer == null) {
                            virtualizer = Virtualizer(0, activeSessionId)
                        }
                        virtualizer?.strengthSupported?.let { supported ->
                            if (supported) {
                                var effectiveStrength = settings.spatialStrength

                                // Enhance strength with Audio AR if enabled
                                if (settings.audioArEnabled && spatialAudioManager != null) {
                                    // Modulate strength based on soundstage rotation and depth
                                    val rotationInfluence = Math.abs(spatialAudioManager?.currentSoundstageRotation ?: 0f) / 180f
                                    val depthInfluence = spatialAudioManager?.currentSoundstageDepth ?: 1f
                                    val audioArBoost = (1f + rotationInfluence * 0.3f) * depthInfluence
                                    effectiveStrength = (settings.spatialStrength * audioArBoost).toInt().coerceIn(0, 1000)
                                }

                                virtualizer?.setStrength(effectiveStrength.toShort())
                            }
                        }
                        virtualizer?.enabled = true

                        if (settings.audioArEnabled) {
                            Log.d("MusicService", "Pro Audio: Spatial Audio AR enabled - Rotation: ${spatialAudioManager?.currentSoundstageRotation}°, Depth: ${spatialAudioManager?.currentSoundstageDepth}x")
                        }
                    } catch (e: Exception) {
                        reportException(e)
                    }
                } else {
                    virtualizer?.enabled = false
                }
            }
        }
    }

    fun applyEqFlatPreset() {
        scope.launch {
            val caps = eqCapabilities.value
            val bandCount = caps?.bandCount ?: runCatching { equalizer?.numberOfBands?.toInt() }.getOrNull() ?: 0
            val encoded = encodeBandLevelsMb(List(bandCount.coerceAtLeast(0)) { 0 })
            dataStore.edit { prefs ->
                prefs[EqualizerEnabledKey] = true
                prefs[EqualizerBandLevelsMbKey] = encoded
                prefs[EqualizerSelectedProfileIdKey] = "flat"
                prefs[ProEqEnabledKey] = true
            }
        }
    }

    private fun ensureAudioEffects(sessionId: Int) {
        if (sessionId <= 0) return

        if (equalizer == null) {
            equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        }
        if (bassBoost == null) {
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        }
        if (virtualizer == null) {
            virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        }
        if (loudnessEnhancer == null) {
            loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        }

        equalizer?.let { eq ->
            val bandCount = eq.numberOfBands.toInt().coerceAtLeast(0)
            val range = runCatching { eq.bandLevelRange }.getOrNull()
            val minMb = range?.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range?.getOrNull(1)?.toInt() ?: 1500
            val center = (0 until bandCount).map { band ->
                (runCatching { eq.getCenterFreq(band.toShort()) }.getOrNull() ?: 0) / 1000
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map { idx ->
                runCatching { eq.getPresetName(idx.toShort()).toString() }.getOrNull() ?: "Preset ${idx + 1}"
            }
            eqCapabilities.value = EqCapabilities(bandCount, minMb, maxMb, center, presets)
        }
    }

    fun applySystemEqPreset(presetIndex: Int) {
        scope.launch {
            ensureAudioEffects(player.audioSessionId)
            val eq = equalizer ?: return@launch
            val maxPreset = runCatching { eq.numberOfPresets.toInt() }.getOrNull() ?: 0
            if (presetIndex !in 0 until maxPreset) return@launch

            runCatching { eq.usePreset(presetIndex.toShort()) }.getOrNull() ?: return@launch

            val bandCount = runCatching { eq.numberOfBands.toInt() }.getOrNull() ?: 0
            val levels = (0 until bandCount).map { band ->
                runCatching { eq.getBandLevel(band.toShort()).toInt() }.getOrNull() ?: 0
            }

            val encoded = encodeBandLevelsMb(levels)
            if (encoded.isBlank()) return@launch

            dataStore.edit { prefs ->
                prefs[EqualizerEnabledKey] = true
                prefs[EqualizerBandLevelsMbKey] = encoded
                prefs[EqualizerSelectedProfileIdKey] = "system:$presetIndex"
                prefs[ProEqEnabledKey] = true
            }
        }
    }

    /**
     * Recenter the Audio AR soundstage to the current device orientation.
     */
    fun recenterAudioAr() {
        spatialAudioManager?.recenter()
        Log.d("MusicService", "Audio AR recentered")
    }

    private fun releaseProAudioEffects() {
        proAudioRetryJob?.cancel()
        proAudioRetryJob = null

        try {
            equalizer?.release()
        } catch (e: Exception) {
            reportException(e)
        } finally {
            equalizer = null
        }

        try {
            bassBoost?.release()
        } catch (e: Exception) {
            reportException(e)
        } finally {
            bassBoost = null
        }

        try {
            virtualizer?.release()
        } catch (e: Exception) {
            reportException(e)
        } finally {
            virtualizer = null
        }

        eqCapabilities.value = null
    }

    // hapticsPollingJob retained for cancellation in onDestroy; polling is no longer
    // needed — the Visualizer in MusicHapticsManager fires its own callbacks.
    private fun startHapticsPolling() { /* no-op: Visualizer drives callbacks directly */ }

    private fun openAudioEffectSession() {
        if (isAudioEffectSessionOpened) return
        isAudioEffectSessionOpened = true
        setupLoudnessEnhancer()
        setupProAudioEffects()
        updateMusicHapticsState()
        spatialAudioManager?.resumeSensors()
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            },
        )
    }

    private fun closeAudioEffectSession() {
        if (!isAudioEffectSessionOpened) return
        isAudioEffectSessionOpened = false
        releaseLoudnessEnhancer()
        releaseProAudioEffects()
        spatialAudioManager?.pauseSensors()
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            },
        )
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        lastPlaybackSpeed = -1.0f // force update song

        currentTrackLoudnessDb = mediaItem?.mediaId?.let { YTPlayerUtils.loudnessDbFor(it) }
        applyLoudnessProcessorState(
            mediaId = mediaItem?.mediaId,
            resolvedLoudnessDb = currentTrackLoudnessDb,
        )
        setupLoudnessEnhancer()
        setupProAudioEffects()

        // Last.fm scrobble on track change
        scrobbleManager?.onSongStop()
        stopListenBrainzTracking()
        flushListenBrainzOutbox()
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            scrobbleManager?.onSongStart(player.currentMetadata, duration = player.duration)
            onListenBrainzTrackStart(player.currentMetadata, player.duration)
        }

        // TTS Song Announcement
        if (dataStore.get(TTSAnnouncementEnabledKey, false) && mediaItem != null) {
            val metadata = player.currentMetadata
            val title = metadata?.title ?: ""
            val artist = metadata?.artists?.firstOrNull()?.name ?: ""
            if (title.isNotEmpty()) {
                val announcement = if (artist.isNotEmpty()) "Now playing $title by $artist" else "Now playing $title"
                ttsManager.speak(announcement)
            }
        }
        
        // Stream to DLNA device if selected
        scope.launch {
            try {
                val selectedDevice = dlnaManager.selectedDevice.value
                if (selectedDevice != null && mediaItem != null) {
                    val metadata = currentMediaMetadata.value
                    val mediaUrl = mediaItem.localConfiguration?.uri?.toString() ?: ""
                    
                    if (mediaUrl.isNotEmpty()) {
                        Log.d("MusicService", "Streaming to DLNA device: ${selectedDevice.name}")
                        val success = dlnaManager.playMedia(
                            mediaUrl = mediaUrl,
                            title = metadata?.title ?: "",
                            artist = metadata?.artists?.firstOrNull()?.name ?: ""
                        )
                        
                        if (success) {
                            // Pause local player when streaming to DLNA
                            player.pause()
                            Log.d("MusicService", "Successfully started DLNA playback")
                        } else {
                            Log.e("MusicService", "Failed to start DLNA playback")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MusicService", "Error streaming to DLNA: ${e.message}", e)
            }
        }
        
        // Update widget
        updateWidget()

        val queue = player.mediaItems.mapNotNull { it.metadata }
        if (queue.isNotEmpty()) {
            lyricsPreloadManager?.onSongChanged(player.currentMediaItemIndex, queue)
        }

        // BitChord-style next-track pre-resolve: resolves the next song's stream URL in the
        // background after a short settle delay so tapping Next or auto-advance starts instantly.
        nextTrackPrefetchJob?.cancel()
        nextTrackPrefetchJob = null
        val nextIdx = player.nextMediaItemIndex
        if (nextIdx != C.INDEX_UNSET) {
            val nextItem = player.getMediaItemAt(nextIdx)
            val nextMediaId = nextItem.mediaId
            val nextScheme = nextItem.localConfiguration?.uri?.scheme?.lowercase(java.util.Locale.ROOT)
            val isLocalUri = nextScheme == "file" || nextScheme == "content"
            val alreadyCached =
                songUrlCache[nextMediaId]?.let { it.second > System.currentTimeMillis() + 30_000L } == true ||
                    isCompletelyCachedIn(downloadCache, nextMediaId) ||
                    isCompletelyCachedIn(playerCache, nextMediaId)
            if (nextMediaId.isNotBlank() && !isLocalUri && !alreadyCached) {
                nextTrackPrefetchJob = scope.launch(Dispatchers.IO) {
                    delay(1_800L)
                    val stillNextId = withContext(Dispatchers.Main) {
                        if (!::player.isInitialized) return@withContext null
                        val currentNextIdx = player.nextMediaItemIndex
                        if (currentNextIdx == C.INDEX_UNSET) null else player.getMediaItemAt(currentNextIdx).mediaId
                    }
                    if (!isActive || stillNextId != nextMediaId) return@launch
                    if (isCompletelyCachedIn(downloadCache, nextMediaId) ||
                        isCompletelyCachedIn(playerCache, nextMediaId)
                    ) {
                        return@launch
                    }
                    try {
                        val isUploaded = database.song(nextMediaId).first()?.song?.isUploaded == true
                        val data = YTPlayerUtils.playerResponseForPlayback(
                            videoId = nextMediaId,
                            playlistId = if (isUploaded) "MLPT" else null,
                            audioQuality = resolveEffectiveAudioQuality(),
                            connectivityManager = connectivityManager,
                            preferredStreamClient = playerStreamClient,
                            webClientPoTokenEnabled = dataStore.get(WebClientPoTokenEnabledKey, false),
                            useVisitorData = dataStore.get(UseVisitorDataKey, false),
                            manualGvsPoToken = dataStore.get(PoTokenGvsKey),
                            manualPlayerPoToken = dataStore.get(PoTokenPlayerKey),
                        ).getOrElse { throw it }
                        songUrlCache[nextMediaId] =
                            data.streamUrl to (System.currentTimeMillis() + data.streamExpiresInSeconds * 1000L)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        /* silent background prefetch */
                    }
                }
            }
        }

        // Auto load more songs & continuous intelligent similar song recommendations
        val similarContentEnabled = dataStore.get(SimilarContent, true)
        val repeatAllDisabled = dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) && player.repeatMode == REPEAT_MODE_ALL

        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
            player.mediaItemCount - player.currentMediaItemIndex <= 4 &&
            !repeatAllDisabled
        ) {
            if (dataStore.get(AutoLoadMoreKey, true) && currentQueue.hasNextPage()) {
                scope.launch(SilentHandler) {
                    val mediaItems =
                        currentQueue.nextPage()
                            .filterExplicit(dataStore.get(HideExplicitKey, false))
                            .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))
                    if (player.playbackState != STATE_IDLE && mediaItems.isNotEmpty()) {
                        val existingIds = (0 until player.mediaItemCount)
                            .map { player.getMediaItemAt(it).mediaId }
                            .toSet()
                        val newItems = mediaItems.filter { it.mediaId !in existingIds }
                        if (newItems.isNotEmpty()) {
                            player.addMediaItems(newItems)
                        }
                    }
                }
            } else if (similarContentEnabled) {
                // Queue reached its end (playlist finished or radio ran out).
                // Keep playing songs that are related to the current song, not the user's all-time favourites.
                val currentMediaId = mediaItem?.mediaId
                if (!currentMediaId.isNullOrEmpty()) {
                    scope.launch(SilentHandler) {
                        val nextResult = YouTube.next(WatchEndpoint(videoId = currentMediaId)).getOrNull()
                        val relatedEndpoint = nextResult?.relatedEndpoint

                        // 1) Songs from the "Related" tab of the current song (same style/genre).
                        val relatedSongs = if (relatedEndpoint != null) {
                            YouTube.related(relatedEndpoint).getOrNull()?.songs.orEmpty()
                        } else {
                            emptyList()
                        }
                        val relatedItems = relatedSongs.shuffled().map { it.toMediaItem() }

                        // 2) Fallback: YouTube watch-next radio for this song.
                        val fallbackItems = nextResult?.items.orEmpty().map { it.toMediaItem() }

                        val existingIds = (0 until player.mediaItemCount)
                            .map { player.getMediaItemAt(it).mediaId }
                            .toSet()
                        val similarItems = (relatedItems + fallbackItems)
                            .filter { it.mediaId !in existingIds }
                            .distinctBy { it.mediaId }
                            .filterExplicit(dataStore.get(HideExplicitKey, false))
                            .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))

                        if (similarItems.isNotEmpty() && player.playbackState != STATE_IDLE) {
                            player.addMediaItems(similarItems.take(10))
                            val remaining = similarItems.drop(10)
                            if (remaining.isNotEmpty()) {
                                automixItems.value = remaining
                            }
                        }
                    }
                }
            }
        }

        // Save state when media item changes
        if (dataStore.get(PersistentQueueKey, true)) {
            saveQueueToDisk()
        }
    }

    override fun onPlaybackStateChanged(
        @Player.State playbackState: Int,
    ) {
        // Save state when playback state changes
        if (dataStore.get(PersistentQueueKey, true)) {
            saveQueueToDisk()
        }

        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            scrobbleManager?.onSongStop()
            stopListenBrainzTracking()
        }
        
        // Reset consecutive error counter when playback is successful
        if (playbackState == Player.STATE_READY) {
            consecutivePlaybackErr = 0
            // Reset retry count for current song on successful playback
            player.currentMediaItem?.mediaId?.let { mediaId ->
                resetRetryCount(mediaId)
            }

            setupProAudioEffects()
            if (player.isPlaying) {
                onListenBrainzPlayStateChanged(true, player.currentMetadata, player.duration)
            }
        }
        
        // Update widget
        updateWidget()

        updateMusicHapticsState()
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady) {
            setupLoudnessEnhancer()
            setupProAudioEffects()
        }

        // Music Haptics should react immediately to play/pause as well.
        updateMusicHapticsState()

        // Update widget
        updateWidget()
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
        super.onAudioSessionIdChanged(audioSessionId)
        setupLoudnessEnhancer()
        setupProAudioEffects()
        updateMusicHapticsState()
    }

    private fun updateMusicHapticsState() {
        if (!musicHapticsEnabled && !premiumVisualizerEnabled) {
            hapticsManager.stop()
            return
        }

        val audioSessionId = player.audioSessionId
        val isReady = player.playbackState == Player.STATE_READY
        val isPlaying = player.playWhenReady
        
        if (isPlaying && isReady && audioSessionId > 0) {
            hapticsManager.vibrationEnabled = musicHapticsEnabled
            hapticsManager.start(audioSessionId)
        } else {
            hapticsManager.stop()
        }
    }

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED
            )
        ) {
            val isBufferingOrReady =
                player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
            if (isBufferingOrReady && player.playWhenReady) {
                val focusGranted = requestAudioFocus()
                if (focusGranted) {
                    openAudioEffectSession()
                }
            } else {
                closeAudioEffectSession()
            }
            updateMusicHapticsState()
        }
        if (events.containsAny(EVENT_TIMELINE_CHANGED, EVENT_POSITION_DISCONTINUITY)) {
            currentMediaMetadata.value = player.currentMetadata
        }

        // WiFi Lock management for uninterrupted background streaming
        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            if (player.isPlaying) {
                if (wifiLock?.isHeld != true) {
                    wifiLock?.acquire()
                }
            } else {
                if (wifiLock?.isHeld == true) {
                    wifiLock?.release()
                }
            }
        }

        // Last.fm & ListenBrainz scrobble state tracking
        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            scrobbleManager?.onPlayerStateChanged(player.isPlaying, player.currentMetadata, duration = player.duration)
            onListenBrainzPlayStateChanged(player.isPlaying, player.currentMetadata, player.duration)
        }

        // Discord RPC updates
        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            if (!player.isPlaying && !events.containsAny(
                    Player.EVENT_POSITION_DISCONTINUITY,
                    Player.EVENT_MEDIA_ITEM_TRANSITION
                )
            ) {
                scope.launch {
                    discordRpc?.close()
                }
            }
        }
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_IS_PLAYING_CHANGED
            ) && player.isPlaying
        ) {
            val mediaId = player.currentMetadata?.id
            if (mediaId != null) {
                scope.launch {
                    database.song(mediaId).first()?.let { song ->
                        updateDiscordRPC(song)
                    }
                }
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        super.onPositionDiscontinuity(oldPosition, newPosition, reason)
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        updateNotification()
        if (shuffleModeEnabled) {
            // If queue is empty, don't shuffle
            if (player.mediaItemCount == 0) return

            // Always put current playing item at first
            val shuffledIndices = IntArray(player.mediaItemCount) { it }
            shuffledIndices.shuffle()
            val currentIdx = player.currentMediaItemIndex
            val pos = shuffledIndices.indexOf(currentIdx)
            if (pos != -1) {
                shuffledIndices[pos] = shuffledIndices[0]
                shuffledIndices[0] = currentIdx
            }
            player.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
        }

        // Save state when shuffle mode changes
        if (dataStore.get(PersistentQueueKey, true)) {
            saveQueueToDisk()
        }

        // Persist shuffle mode
        if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
            scope.launch {
                dataStore.edit { settings ->
                    settings[ShuffleModeKey] = shuffleModeEnabled
                }
            }
        }
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        updateNotification()
        scope.launch {
            dataStore.edit { settings ->
                settings[RepeatModeKey] = repeatMode
            }
        }

        // Save state when repeat mode changes
        if (dataStore.get(PersistentQueueKey, true)) {
            saveQueueToDisk()
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        super.onPlaybackParametersChanged(playbackParameters)
        if (playbackParameters.speed != lastPlaybackSpeed) {
            lastPlaybackSpeed = playbackParameters.speed
        }
    }

    // onDeviceVolumeChanged is intentionally NOT used for pause-on-mute because it only
    // fires for volume changes made through ExoPlayer's own APIs, not hardware volume keys.
    // The ContentObserver registered in onCreate is the reliable replacement.

    override fun onPlayerError(error: PlaybackException) {
        val currentId = player.currentMediaItem?.mediaId
        if (isPermanentlyUnplayable(error)) {
            Log.w("MusicService", "Track $currentId is permanently unplayable; skipping retries: ${error.message}")
            if (currentId != null) {
                markSongAsFailed(currentId)
            }
            handleFinalFailure()
            return
        }

        val httpStatusCode = getHttpResponseCode(error)
        val isCorruptError = isCorruptCacheError(error)
        val isStreamError = currentId != null && (
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
            httpStatusCode in setOf(403, 404, 410, 416, 429, 500, 502, 503)
        )

        // Silent recovery for recoverable stream errors without flashing error to UI
        if (isStreamError && currentId != null && isNetworkConnected.value && !hasExceededRetryLimit(currentId)) {
            val attempt = (currentMediaIdRetryCount[currentId] ?: 0)
            incrementRetryCount(currentId)
            val backoffMs = if (attempt == 0) {
                150L
            } else {
                (RETRY_DELAY_MS * (1L shl (attempt - 1).coerceAtMost(2))).coerceAtMost(4000L)
            }
            val failingClientParam = songUrlCache[currentId]?.first?.toHttpUrlOrNull()?.queryParameter("c")?.trim()
            if (!failingClientParam.isNullOrBlank()) {
                YTPlayerUtils.markStreamClientFailed(currentId, failingClientParam, httpStatusCode ?: 403)
            }
            Log.w("MusicService", "Recovering stream silently for $currentId (http=$httpStatusCode, clientParam=$failingClientParam, code=${error.errorCode}, backoff=${backoffMs}ms)")
            iad1tya.echo.music.utils.ErrorLogger.logError(
                tag = "ExoPlayerSourceRetry",
                message = "Stream retry #${attempt + 1} on $currentId (http=${httpStatusCode ?: "none"}, client=${failingClientParam ?: playerStreamClient.name})",
                throwable = error,
                metadata = mapOf(
                    "mediaId" to currentId,
                    "title" to (player.currentMetadata?.title ?: "Unknown"),
                    "httpStatus" to (httpStatusCode?.toString() ?: "none"),
                    "errorCodeName" to error.errorCodeName,
                    "client" to (failingClientParam ?: playerStreamClient.name),
                    "attempt" to (attempt + 1).toString(),
                )
            )
            songUrlCache.remove(currentId)
            try {
                if (isCorruptError || !isCompletelyCached(currentId)) {
                    playerCache.removeResource(currentId)
                }
                YTPlayerUtils.forceRefreshForVideo(currentId)
                YTPlayerUtils.markPreferredClientFailed(currentId, playerStreamClient, httpStatusCode ?: 403)
            } catch (e: Exception) {
                Log.e("MusicService", "Failed to clear client cache", e)
            }
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(backoffMs)
                if (isNetworkConnected.value && player.currentMediaItem?.mediaId == currentId) {
                    player.prepare()
                    player.playWhenReady = true
                }
            }
            return
        }

        super.onPlayerError(error)
        Log.e("MusicService", "Playback error: ${error.message}", error)

        val currentTitle = player.currentMetadata?.title ?: "Unknown Song"
        val currentArtist = player.currentMetadata?.artists?.firstOrNull()?.name ?: "Unknown Artist"
        iad1tya.echo.music.utils.ErrorLogger.logError(
            tag = "ExoPlayer",
            message = "Playback error on '$currentTitle' ($currentId): ${error.message} [Code: ${error.errorCodeName} / ${error.errorCode}]",
            throwable = error,
            metadata = mapOf(
                "mediaId" to (currentId ?: "none"),
                "title" to currentTitle,
                "artist" to currentArtist,
                "errorCodeName" to error.errorCodeName,
                "errorCode" to error.errorCode.toString(),
                "position" to "${player.currentPosition}ms / ${player.duration}ms"
            )
        )

        try {
            val mediaId = player.currentMediaItem?.mediaId

            // Check if this song has failed too many times
            if (mediaId != null && hasExceededRetryLimit(mediaId)) {
                markSongAsFailed(mediaId)
                handleFinalFailure()
                return
            }

            val isNetworkError = !isNetworkConnected.value || isNetworkRelatedError(error)

            // Do not wipe completely cached songs or cached audio on network/transient errors,
            // unless the cached entry itself failed parsing/decoding/cache integrity.
            if (mediaId != null && (!isNetworkError || isCorruptError)) {
                performAggressiveCacheClear(mediaId, evictEvenIfComplete = isCorruptError)
            }

            if (isCorruptError && mediaId != null && isNetworkConnected.value) {
                handleGenericIOError(mediaId, evictEvenIfComplete = true)
                return
            }

            // Handle specific error types with targeted strategies
            when {
                isAudioRendererError(error) -> {
                    handleAudioRendererError(mediaId)
                    return
                }
                isRangeNotSatisfiableError(error) -> {
                    handleRangeNotSatisfiableError(mediaId)
                    return
                }
                isPageReloadError(error) -> {
                    handlePageReloadError(mediaId)
                    return
                }
                isExpiredUrlError(error) -> {
                    handleExpiredUrlError(mediaId)
                    return
                }
                isNetworkError -> {
                    waitOnNetworkError()
                    return
                }
            }

            // IO_UNSPECIFIED and IO_BAD_HTTP_STATUS fallback
            if (error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
            ) {
                handleGenericIOError(mediaId)
                return
            }

            // Final fallback
            if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
                skipOnError()
            } else {
                stopOnError()
            }
        } catch (e: Exception) {
            Log.e("MusicService", "Exception in error handler", e)
            reportException(e)
            try {
                player.pause()
            } catch (fallbackError: Exception) {
                Log.e("MusicService", "Failed to pause player in fallback", fallbackError)
            }
        }
    }

    // ── Error detection helpers ──────────────────────────────────────────────

    private fun getHttpResponseCode(error: PlaybackException): Int? {
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return cause.responseCode
            }
            cause = cause.cause
        }
        return null
    }

    private fun isExpiredUrlError(error: PlaybackException): Boolean {
        val responseCode = getHttpResponseCode(error)
        return responseCode == 403
    }

    private fun isRangeNotSatisfiableError(error: PlaybackException): Boolean {
        val responseCode = getHttpResponseCode(error)
        return responseCode == 416
    }

    private fun isPageReloadError(error: PlaybackException): Boolean {
        val errorMessage = error.message?.lowercase() ?: ""
        val causeMessage = error.cause?.message?.lowercase() ?: ""
        val innerCauseMessage = error.cause?.cause?.message?.lowercase() ?: ""

        val reloadKeywords = listOf(
            "page needs to be reloaded",
            "page must be reloaded",
            "reload"
        )

        return reloadKeywords.any { keyword ->
            errorMessage.contains(keyword) ||
                causeMessage.contains(keyword) ||
                innerCauseMessage.contains(keyword)
        }
    }

    private fun isPermanentlyUnplayable(error: Throwable?): Boolean {
        var cause = error
        var depth = 0
        while (cause != null && depth++ < 8) {
            if (cause is YTPlayerUtils.PermanentlyUnplayableException) return true
            cause = cause.cause?.takeIf { it !== cause }
        }
        return false
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun isCompletelyCachedIn(cache: SimpleCache, mediaId: String): Boolean {
        return runCatching {
            val contentLength = ContentMetadata.getContentLength(cache.getContentMetadata(mediaId))
            contentLength != C.LENGTH_UNSET.toLong() &&
                contentLength > 0L &&
                cache.isCached(mediaId, 0L, contentLength)
        }.getOrDefault(false)
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun isCompletelyCached(mediaId: String): Boolean =
        isCompletelyCachedIn(playerCache, mediaId)

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun isCorruptCacheError(error: PlaybackException): Boolean {
        val code = error.errorCode
        if (code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
            code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
            code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ||
            code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
            code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
        ) {
            return true
        }
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth++ < 8) {
            if (cause is androidx.media3.common.ParserException ||
                cause is androidx.media3.datasource.cache.Cache.CacheException
            ) {
                return true
            }
            cause = cause.cause?.takeIf { it !== cause }
        }
        return false
    }

    private fun isNetworkRelatedError(error: PlaybackException): Boolean {
        if (isExpiredUrlError(error) || isRangeNotSatisfiableError(error) || isPageReloadError(error)) {
            return false
        }
        return error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            error.cause is java.net.ConnectException ||
            error.cause is java.net.UnknownHostException ||
            error.cause is java.net.SocketTimeoutException ||
            (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
    }

    private fun isAudioRendererError(error: PlaybackException): Boolean {
        return error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
            (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
            (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
    }

    // ── Per-song retry tracking ─────────────────────────────────────────────

    private fun performAggressiveCacheClear(mediaId: String, evictEvenIfComplete: Boolean = false) {
        Log.d("MusicService", "Performing cache clear for $mediaId (evictEvenIfComplete=$evictEvenIfComplete)")
        songUrlCache.remove(mediaId)
        if (!evictEvenIfComplete && isCompletelyCached(mediaId)) {
            Log.d("MusicService", "Preserving completely cached track $mediaId in playerCache")
        } else {
            try {
                playerCache.removeResource(mediaId)
            } catch (e: Exception) {
                Log.e("MusicService", "Failed to clear player cache for $mediaId", e)
            }
        }
        try {
            YTPlayerUtils.forceRefreshForVideo(mediaId)
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to refresh for $mediaId", e)
        }
    }

    private fun hasExceededRetryLimit(mediaId: String): Boolean {
        val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
        return currentRetries >= MAX_RETRY_PER_SONG
    }

    private fun incrementRetryCount(mediaId: String) {
        val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
        currentMediaIdRetryCount[mediaId] = currentRetries + 1
        Log.d("MusicService", "Retry count for $mediaId: ${currentRetries + 1}/$MAX_RETRY_PER_SONG")
    }

    private fun resetRetryCount(mediaId: String) {
        currentMediaIdRetryCount.remove(mediaId)
        recentlyFailedSongs.remove(mediaId)
    }

    private fun markSongAsFailed(mediaId: String) {
        recentlyFailedSongs.add(mediaId)
        currentMediaIdRetryCount.remove(mediaId)
        failedSongsClearJob?.cancel()
        failedSongsClearJob = scope.launch {
            delay(5 * 60 * 1000L) // 5 minutes
            recentlyFailedSongs.clear()
            Log.d("MusicService", "Cleared recently failed songs list")
        }
    }

    // ── Error type handlers ─────────────────────────────────────────────────

    private fun handleAudioRendererError(mediaId: String?) {
        if (mediaId == null) { handleFinalFailure(); return }
        incrementRetryCount(mediaId)

        retryJob?.cancel()
        retryJob = scope.launch {
            try {
                player.pause()
                delay(RETRY_DELAY_MS * 3) // 3s for audio renderer to settle

                val currentIndex = player.currentMediaItemIndex
                if (currentIndex != C.INDEX_UNSET) {
                    val currentPosition = player.currentPosition
                    player.seekTo(currentIndex, currentPosition)
                    player.prepare()
                    delay(500)
                    player.play()
                } else {
                    handleFinalFailure()
                }
            } catch (e: Exception) {
                Log.e("MusicService", "AudioRenderer error recovery failed", e)
                handleFinalFailure()
            }
        }
    }

    private fun handleRangeNotSatisfiableError(mediaId: String?) {
        if (mediaId == null) { handleFinalFailure(); return }
        incrementRetryCount(mediaId)

        retryJob?.cancel()
        retryJob = scope.launch {
            performAggressiveCacheClear(mediaId, evictEvenIfComplete = true)
            delay(RETRY_DELAY_MS)

            // Force re-prepare from position 0 to avoid range issues
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, 0)
            player.prepare()
            Log.d("MusicService", "Retrying playback for $mediaId after 416 error (from position 0)")
        }
    }

    private fun handlePageReloadError(mediaId: String?) {
        if (mediaId == null) { handleFinalFailure(); return }
        incrementRetryCount(mediaId)

        retryJob?.cancel()
        retryJob = scope.launch {
            performAggressiveCacheClear(mediaId)
            delay(RETRY_DELAY_MS * 2) // Extra delay for page reload errors

            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            Log.d("MusicService", "Retrying playback for $mediaId after page reload error")
        }
    }

    private fun handleExpiredUrlError(mediaId: String?) {
        if (mediaId == null) { handleFinalFailure(); return }
        incrementRetryCount(mediaId)

        songUrlCache.remove(mediaId)
        try {
            YTPlayerUtils.forceRefreshForVideo(mediaId)
            YTPlayerUtils.markPreferredClientFailed(mediaId, playerStreamClient, 403)
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to clear decryption caches", e)
        }

        retryJob?.cancel()
        retryJob = scope.launch {
            delay(RETRY_DELAY_MS)

            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            player.play()
            Log.d("MusicService", "Retrying playback for $mediaId after 403 error")
        }
    }

    private fun handleGenericIOError(mediaId: String?, evictEvenIfComplete: Boolean = false) {
        if (mediaId == null) { handleFinalFailure(); return }
        incrementRetryCount(mediaId)

        retryJob?.cancel()
        retryJob = scope.launch {
            performAggressiveCacheClear(mediaId, evictEvenIfComplete = evictEvenIfComplete)
            delay(RETRY_DELAY_MS)

            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            Log.d("MusicService", "Retrying playback for $mediaId after generic IO error")
        }
    }

    private fun handleFinalFailure() {
        if (dataStore.get(AutoSkipNextOnErrorKey, false)) {
            Log.d("MusicService", "All recovery attempts exhausted, auto-skipping to next track")
            skipOnError()
        } else {
            Log.d("MusicService", "All recovery attempts exhausted, stopping playback")
            stopOnError()
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun createCacheDataSource(): CacheDataSource.Factory =
        CacheDataSource
            .Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(
                CacheDataSource
                    .Factory()
                    .setCache(playerCache)
                    .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)
                    .setUpstreamDataSourceFactory(
                        DefaultDataSource.Factory(
                            this,
                            ChunkedDataSource.Factory(
                                // Do not set a factory-level User-Agent; YTPlayerUtils.currentMediaHttpClient()
                                // applies per-client User-Agent, Origin, and Referer headers via interceptor.
                                OkHttpDataSource.Factory(YTPlayerUtils.currentMediaHttpClient()),
                                ChunkedDataSource.DEFAULT_CHUNK_BYTES,
                            ),
                        ),
                    ),
            ).setCacheWriteDataSinkFactory(null)
            .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)

    private fun createDataSourceFactory(): DataSource.Factory {
        return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
            if (dataSpec.uri.scheme == "file" || dataSpec.uri.scheme == "content") {
                return@Factory dataSpec
            }
            val mediaId = dataSpec.key
                ?: dataSpec.uri.host
                ?: dataSpec.uri.lastPathSegment
                ?: dataSpec.uri.toString().removePrefix("echo://")

            if (mediaId.isBlank()) {
                Log.e("MusicService", "DataSpec has no media id key")
                throw PlaybackException(
                    "No media ID available for playback",
                    null,
                    PlaybackException.ERROR_CODE_REMOTE_ERROR
                )
            }

            // Check if the content is already completely downloaded/cached or this bounded span
            // is fully cached. Never short-circuit with an unresolved echo:// dataSpec for a
            // partial cache span with unbounded length, or CacheDataSource will pass the
            // unresolved URI into ChunkedDataSource/OkHttp when the cached prefix ends.
            val spanCachedInDownload = dataSpec.length > 0L &&
                downloadCache.isCached(mediaId, dataSpec.position, dataSpec.length)
            val spanCachedInPlayer = dataSpec.length > 0L &&
                playerCache.isCached(mediaId, dataSpec.position, dataSpec.length)
            if (isCompletelyCachedIn(downloadCache, mediaId) ||
                isCompletelyCachedIn(playerCache, mediaId) ||
                spanCachedInDownload ||
                spanCachedInPlayer
            ) {
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                return@Factory dataSpec
            }

            // Check if we have a valid cached URL (not expired)
            songUrlCache[mediaId]?.takeIf { it.second > System.currentTimeMillis() }?.let {
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                val streamUrl = it.first
                return@Factory dataSpec.withUri(streamUrl.toUri())
            }

            // Need to fetch a new URL - either first time or URL expired
            // Check if this is an uploaded song that needs special handling
            val isUploadedSong = runBlocking(Dispatchers.IO) {
                database.song(mediaId).first()?.song?.isUploaded == true
            }
            val effectiveQuality = resolveEffectiveAudioQuality()
            val playbackData = runBlocking(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    mediaId,
                    playlistId = if (isUploadedSong) "MLPT" else null,
                    audioQuality = effectiveQuality,
                    connectivityManager = connectivityManager,
                    preferredStreamClient = playerStreamClient,
                    webClientPoTokenEnabled = dataStore.get(WebClientPoTokenEnabledKey, false),
                    useVisitorData = dataStore.get(UseVisitorDataKey, false),
                    manualGvsPoToken = dataStore.get(PoTokenGvsKey),
                    manualPlayerPoToken = dataStore.get(PoTokenPlayerKey),
                )
            }.getOrElse { throwable ->
                when (throwable) {
                    is PlaybackException -> throw throwable

                    is java.net.ConnectException, is java.net.UnknownHostException -> {
                        throw PlaybackException(
                            getString(R.string.error_no_internet),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                        )
                    }

                    is java.net.SocketTimeoutException -> {
                        throw PlaybackException(
                            getString(R.string.error_timeout),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                        )
                    }

                    else -> throw PlaybackException(
                        throwable.message ?: throwable.javaClass.simpleName,
                        throwable,
                        PlaybackException.ERROR_CODE_REMOTE_ERROR
                    )
                }
            }

            val nonNullPlayback = requireNotNull(playbackData) {
                "No playback data available for media ID: $mediaId"
            }
            run {
                val format = nonNullPlayback.format
                val codecName = Regex("""codecs="([^"]+)"""").find(format.mimeType)
                    ?.groupValues?.getOrNull(1)?.split(",")?.firstOrNull()?.trim() ?: "unknown"
                val clientTag = nonNullPlayback.streamUrl.toHttpUrlOrNull()?.queryParameter("c") ?: "UNKNOWN"
                currentAudioStats.value = AudioPlaybackStats(
                    mediaId = mediaId,
                    codec = codecName,
                    mimeType = format.mimeType.substringBefore(";").trim(),
                    bitrateKbps = format.bitrate / 1000,
                    sampleRateHz = format.audioSampleRate ?: 0,
                    clientName = clientTag,
                    audioQuality = effectiveQuality.name,
                    isMetered = connectivityManager.isActiveNetworkMetered,
                )

                database.query {
                    upsert(
                        FormatEntity(
                            id = mediaId,
                            itag = format.itag,
                            mimeType = format.mimeType.split(";")[0],
                            codecs = format.mimeType.substringAfter("codecs=", "").substringBefore(";").removeSurrounding("\"").trim(),
                            bitrate = format.bitrate,
                            sampleRate = format.audioSampleRate,
                            contentLength = format.contentLength ?: 0L,
                            loudnessDb = nonNullPlayback.audioConfig?.loudnessDb,
                            playbackUrl = nonNullPlayback.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                        )
                    )
                }
                val resolvedLoudness = nonNullPlayback.audioConfig?.loudnessDb?.toFloat()
                    ?: YTPlayerUtils.loudnessDbFor(mediaId)
                scope.launch(Dispatchers.Main) {
                    if (::player.isInitialized && player.currentMediaItem?.mediaId == mediaId) {
                        currentTrackLoudnessDb = resolvedLoudness
                        applyLoudnessProcessorState(
                            mediaId = mediaId,
                            resolvedLoudnessDb = resolvedLoudness,
                        )
                    }
                }
                scope.launch(Dispatchers.IO) { recoverSong(mediaId, nonNullPlayback) }

                val streamUrl = nonNullPlayback.streamUrl

                songUrlCache[mediaId] =
                    streamUrl to System.currentTimeMillis() + (nonNullPlayback.streamExpiresInSeconds * 1000L)
                return@Factory dataSpec.withUri(streamUrl.toUri())
            }
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private class PermanentAwareLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            if (isPermanent(loadErrorInfo.exception)) {
                return C.TIME_UNSET
            }
            return super.getRetryDelayMsFor(loadErrorInfo)
        }

        private fun isPermanent(error: Throwable?): Boolean {
            var cause = error
            var depth = 0
            while (cause != null && depth++ < CAUSE_DEPTH) {
                if (cause is YTPlayerUtils.PermanentlyUnplayableException) return true
                cause = cause.cause?.takeIf { it !== cause }
            }
            return false
        }

        private companion object {
            const val CAUSE_DEPTH = 8
        }
    }

    private fun isUnsafeFloatFlacDecoder(name: String): Boolean {
        val normalized = name.lowercase(java.util.Locale.ROOT)
        return normalized == "c2.sec.flac.decoder" ||
            (normalized.startsWith("omx.sec.") && normalized.contains("flac"))
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun createMediaSourceFactory() =
        DefaultMediaSourceFactory(
            createDataSourceFactory(),
            DefaultExtractorsFactory(),
        ).setLoadErrorHandlingPolicy(PermanentAwareLoadErrorPolicy())

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun createRenderersFactory() =
        object : DefaultRenderersFactory(this) {
            init {
                // Samsung's vendor FLAC decoders emit bad timestamps with float PCM output;
                // prefer software FLAC decoding and filter out the unsafe vendor decoders.
                setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                    val selector = if (mimeType == MimeTypes.AUDIO_FLAC) {
                        MediaCodecSelector.PREFER_SOFTWARE
                    } else {
                        MediaCodecSelector.DEFAULT
                    }
                    val candidates = selector.getDecoderInfos(
                        mimeType,
                        requiresSecureDecoder,
                        requiresTunnelingDecoder,
                    )
                    if (mimeType == MimeTypes.AUDIO_FLAC) {
                        val safe = candidates.filterNot { isUnsafeFloatFlacDecoder(it.name) }
                        safe.ifEmpty { candidates }
                    } else {
                        candidates
                    }
                }
            }

            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): DefaultAudioSink {
                val hiFiMode = audioEngineMode == AudioEngineMode.HIFI_EXPERIMENTAL
                if (hiFiMode) {
                    NativeAudioEngine.initializeIfAvailable()
                }
                return DefaultAudioSink
                    .Builder(this@MusicService)
                    .setEnableFloatOutput(enableFloatOutput || hiFiMode)
                    .setEnableAudioTrackPlaybackParams(true)
                    .setAudioProcessorChain(
                        DefaultAudioSink.DefaultAudioProcessorChain(
                            arrayOf<AudioProcessor>(equalizerProcessor, loudnessProcessor),
                            SilenceSkippingAudioProcessor(
                                1_000_000L,
                                SilenceSkippingAudioProcessor.DEFAULT_SILENCE_RETENTION_RATIO,
                                SilenceSkippingAudioProcessor.DEFAULT_MAX_SILENCE_TO_KEEP_DURATION_US,
                                SilenceSkippingAudioProcessor.DEFAULT_MIN_VOLUME_TO_KEEP_PERCENTAGE,
                                SilenceSkippingAudioProcessor.DEFAULT_SILENCE_THRESHOLD_LEVEL,
                            ),
                            SonicAudioProcessor(),
                        ),
                    ).build()
            }
        }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats,
    ) {
        val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem

        // Track immediately if played for at least 1 second (1000ms)
        if (playbackStats.totalPlayTimeMs >= 1000 &&
            !dataStore.get(PauseListenHistoryKey, false)
        ) {
            database.query {
                incrementTotalPlayTime(mediaItem.mediaId, playbackStats.totalPlayTimeMs)
                try {
                    insert(
                        Event(
                            songId = mediaItem.mediaId,
                            timestamp = LocalDateTime.now(),
                            playTime = playbackStats.totalPlayTimeMs,
                        ),
                    )
                } catch (_: SQLException) {
                }
            }

            CoroutineScope(Dispatchers.IO).launch {
                val playbackUrl = YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
                    .getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                playbackUrl?.let {
                    YouTube.registerPlayback(null, playbackUrl)
                        .onFailure {
                            reportException(it)
                        }
                }
            }
        }
    }

    private fun saveQueueToDisk() {
        if (player.mediaItemCount == 0) {
            return
        }

        // Save current queue with proper type information
        val persistQueue = currentQueue.toPersistQueue(
            title = queueTitle,
            items = player.mediaItems.mapNotNull { it.metadata },
            mediaItemIndex = player.currentMediaItemIndex,
            position = player.currentPosition
        )

        val persistAutomix =
            PersistQueue(
                title = "automix",
                items = automixItems.value.mapNotNull { it.metadata },
                mediaItemIndex = 0,
                position = 0,
            )

        // Save player state
        val persistPlayerState = PersistPlayerState(
            playWhenReady = player.playWhenReady,
            repeatMode = player.repeatMode,
            shuffleModeEnabled = player.shuffleModeEnabled,
            volume = playerVolume.value.coerceIn(0f, 1f),
            currentPosition = player.currentPosition,
            currentMediaItemIndex = player.currentMediaItemIndex,
            playbackState = player.playbackState
        )

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                filesDir.resolve(PERSISTENT_QUEUE_FILE).outputStream().use { fos ->
                    ObjectOutputStream(fos).use { oos ->
                        oos.writeObject(persistQueue)
                    }
                }
            }.onFailure {
                reportException(it)
            }
            runCatching {
                filesDir.resolve(PERSISTENT_AUTOMIX_FILE).outputStream().use { fos ->
                    ObjectOutputStream(fos).use { oos ->
                        oos.writeObject(persistAutomix)
                    }
                }
            }.onFailure {
                reportException(it)
            }
            runCatching {
                filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE).outputStream().use { fos ->
                    ObjectOutputStream(fos).use { oos ->
                        oos.writeObject(persistPlayerState)
                    }
                }
            }.onFailure {
                reportException(it)
            }
        }
    }

    override fun startForegroundService(service: Intent?): ComponentName? {
        return try {
            super.startForegroundService(service)
        } catch (e: Exception) {
            // Check if it's the specific foreground service exception (available in API 31+)
            if (Build.VERSION.SDK_INT >= 31 && e.javaClass.name.contains("ForegroundServiceStartNotAllowedException")) {
                Log.e("MusicService", "ForegroundServiceStartNotAllowedException caught in startForegroundService", e)
                null
            } else if (e is IllegalStateException) {
                 Log.e("MusicService", "IllegalStateException caught in startForegroundService", e)
                 null
            } else {
                throw e
            }
        }
    }

    private fun updateDiscordRPC(song: iad1tya.echo.music.db.entities.Song, showFeedback: Boolean = false) {
        val useDetails = dataStore.get(DiscordUseDetailsKey, false)
        val advancedMode = dataStore.get(DiscordAdvancedModeKey, false)

        val status = if (advancedMode) dataStore.get(DiscordStatusKey, "online") else "online"
        val b1Text = if (advancedMode) dataStore.get(DiscordButton1TextKey, "") else ""
        val b1Visible = if (advancedMode) dataStore.get(DiscordButton1VisibleKey, true) else true
        val b2Text = if (advancedMode) dataStore.get(DiscordButton2TextKey, "") else ""
        val b2Visible = if (advancedMode) dataStore.get(DiscordButton2VisibleKey, true) else true
        val activityType = if (advancedMode) dataStore.get(DiscordActivityTypeKey, "listening") else "listening"
        val activityName = if (advancedMode) dataStore.get(DiscordActivityNameKey, "") else ""

        discordUpdateJob?.cancel()
        discordUpdateJob = scope.launch {
            discordRpc?.updateSong(
                song,
                player.currentPosition,
                player.playbackParameters.speed,
                useDetails,
                status,
                b1Text,
                b1Visible,
                b2Text,
                b2Visible,
                activityType,
                activityName
            )?.onFailure {
                if (showFeedback) {
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            this@MusicService,
                            "Discord RPC update failed: ${it.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }



    override fun onDestroy() {
        if (dataStore.get(PersistentQueueKey, true)) {
            saveQueueToDisk()
        }
        // TTS cleanup
        ttsManager.shutdown()

        // Haptics cleanup
        hapticsPollingJob?.cancel()
        hapticsManager.stop()

        // Last.fm & ListenBrainz cleanup
        scrobbleManager?.destroy()
        scrobbleManager = null
        stopListenBrainzTracking()

        // Discord cleanup
        if (discordRpc?.isRpcRunning() == true) {
            discordRpc?.closeRPC()
        }
        discordRpc = null
        discordUpdateJob?.cancel()
        
        connectivityObserver.unregister()
        lyricsPreloadManager?.destroy()
        lyricsPreloadManager = null
        abandonAudioFocus()
        releaseLoudnessEnhancer()
        releaseProAudioEffects()
        spatialAudioManager?.release()
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        volumeObserver?.let { contentResolver.unregisterContentObserver(it) }
        volumeObserver = null
        player.removeListener(this)
        player.removeListener(sleepTimer)
        
        if (::castConnectionHandler.isInitialized) {
            castConnectionHandler.release()
        }
        proAudioRetryJob?.cancel()
        proAudioSetupJob?.cancel()
        retryJob?.cancel()
        failedSongsClearJob?.cancel()
        
        mediaSession.release()
        player.release()
        
        if (wifiLock?.isHeld == true) {
            wifiLock?.release()
        }
        wifiLock = null

        iad1tya.echo.music.ui.lockscreen.LockScreenController.detach(this)
        nextTrackPrefetchJob?.cancel()
        nextTrackPrefetchJob = null
        crossfadeJob?.cancel()
        crossfadeJob = null
        scope.cancel()
        super.onDestroy()
    }

    suspend fun getStreamUrl(mediaId: String): String? {
        // Return cached URL if available and not expired
        songUrlCache[mediaId]?.takeIf { it.second > System.currentTimeMillis() }?.let {
            return it.first
        }
        
        // Resolve URL if not cached
        return try {
            val isUploadedSong = database.song(mediaId).first()?.song?.isUploaded == true
            val playbackData = YTPlayerUtils.playerResponseForPlayback(
                videoId = mediaId,
                playlistId = if (isUploadedSong) "MLPT" else null,
                audioQuality = audioQuality,
                connectivityManager = connectivityManager,
                preferredStreamClient = playerStreamClient,
                webClientPoTokenEnabled = dataStore.get(WebClientPoTokenEnabledKey, false),
                useVisitorData = dataStore.get(UseVisitorDataKey, false),
                manualGvsPoToken = dataStore.get(PoTokenGvsKey),
                manualPlayerPoToken = dataStore.get(PoTokenPlayerKey),
            ).getOrNull()
            
            val streamUrl = playbackData?.streamUrl
            if (streamUrl != null) {
                // Cache it with expiry
                val expiry = System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L)
                songUrlCache[mediaId] = streamUrl to expiry
                streamUrl
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("MusicService", "Failed to resolve URL for Cast: ${e.message}")
            null
        }
    }

    override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)

        val forceStop = dataStore.get(ForceStopOnTaskClearKey, false)
        val stopMusic = dataStore.get(StopMusicOnTaskClearKey, true)

        if (forceStop || stopMusic) {
            player.pause()
            player.stop()
            player.clearMediaItems()
            stopSelf()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession
    
    private fun updateWidget() {
        val metadata = player.currentMetadata
        val duration = player.duration.coerceAtLeast(0L)
        val position = player.currentPosition.coerceAtLeast(0L)
        val progress = if (duration > 0L) ((position * 1000L) / duration).toInt().coerceIn(0, 1000) else 0
        MusicWidgetProvider.updateWidget(
            context = this,
            songTitle = metadata?.title,
            artistName = metadata?.artists?.joinToString(", ") { it.name },
            albumArtUrl = metadata?.thumbnailUrl,
            isPlaying = player.isPlaying,
            progress = progress,
            isLiked = currentSong.value?.song?.liked == true,
        )
    }

    inner class MusicBinder : Binder() {
        val service: MusicService
            get() = this@MusicService
    }

    companion object {
        const val ROOT = "root"
        const val SONG = "song"
        const val ARTIST = "artist"
        const val ALBUM = "album"
        const val PLAYLIST = "playlist"
        const val SEARCH = "search"

        const val CHANNEL_ID = "music_channel_01"
        const val NOTIFICATION_ID = 1

        const val ACTION_PLAY_PAUSE = "iad1tya.echo.music.playback.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "iad1tya.echo.music.playback.ACTION_NEXT"
        const val ACTION_PREVIOUS = "iad1tya.echo.music.playback.ACTION_PREVIOUS"
        const val ACTION_SEEK_BACK_10 = "iad1tya.echo.music.playback.ACTION_SEEK_BACK_10"
        const val ACTION_SEEK_FORWARD_10 = "iad1tya.echo.music.playback.ACTION_SEEK_FORWARD_10"
        const val ACTION_TOGGLE_LIKE = "iad1tya.echo.music.playback.ACTION_TOGGLE_LIKE"
        const val ERROR_CODE_NO_STREAM = 1000001
        const val CHUNK_LENGTH = 512 * 1024L
        const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
        const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
        const val PERSISTENT_PLAYER_STATE_FILE = "persistent_player_state.data"
        const val MAX_CONSECUTIVE_ERR = 5
        // Constants for audio normalization
        private const val MAX_GAIN_MB = 800 // Maximum gain in millibels (8 dB)
        private const val MIN_GAIN_MB = -800 // Minimum gain in millibels (-8 dB)

        private const val TAG = "MusicService"
    }
}
