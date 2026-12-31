package iad1tya.echo.music.ui.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.util.Log
import androidx.core.content.ContextCompat
import iad1tya.echo.music.constants.LockScreenPlayerEnabledKey
import iad1tya.echo.music.constants.LockScreenShowWhilePausedKey
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Coordinates when [LockScreenActivity] is presented over the system keyguard.
 *
 * The system lock screen remains underneath and continues to enforce PIN, pattern,
 * password, or biometric unlock. Swiping up or pressing Back dismisses our overlay
 * cleanly and hands control back to the keyguard.
 *
 * Started on [Intent.ACTION_SCREEN_OFF] so the player is already rendered before
 * the display wakes up. [Intent.ACTION_SCREEN_ON] covers delayed keyguards or
 * deferred launches.
 *
 * Integration in `MusicService`:
 * - `onCreate()`: `LockScreenController.attach(this) { player.isPlaying }` (or `LockScreenController.attach(this)`)
 * - `onDestroy()`: `LockScreenController.detach()`
 */
object LockScreenController {

    private const val TAG = "LockScreenPlayer"

    /** Whether [LockScreenActivity] is currently visible. */
    @Volatile
    var isVisible: Boolean = false

    /**
     * Set when the user dismisses the lock screen player while the device is still
     * locked so waking the screen again doesn't immediately reopen it.
     */
    @Volatile
    var dismissedWhileLocked: Boolean = false

    private val lock = Any()
    private val prefScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var receiverRegistered: Boolean = false

    @Volatile
    private var lockScreenEnabledCached: Boolean = false

    @Volatile
    private var showWhilePausedCached: Boolean = false

    @Volatile
    private var prefsLoaded: Boolean = false

    private var currentOwner: Any? = null
    private var registeredContext: Context? = null
    private var isPlayingProvider: (() -> Boolean)? = null
    private var prefCollectJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> onUserPresent()
                Intent.ACTION_SCREEN_OFF -> handleScreenEvent(this, context, screenOff = true)
                Intent.ACTION_SCREEN_ON -> handleScreenEvent(this, context, screenOff = false)
            }
        }
    }

    private fun handleScreenEvent(receiver: BroadcastReceiver, context: Context, screenOff: Boolean) {
        val playing = resolveIsPlaying(context)
        if (prefsLoaded) {
            if (screenOff) onScreenOff(context, playing) else onScreenOn(context, playing)
            return
        }
        val pending = receiver.goAsync()
        prefScope.launch {
            try {
                refreshPrefs(context)
                if (screenOff) onScreenOff(context, playing) else onScreenOn(context, playing)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun refreshPrefs(context: Context) {
        runCatching {
            val prefs = context.applicationContext.dataStore.data.first()
            lockScreenEnabledCached = prefs[LockScreenPlayerEnabledKey] ?: false
            showWhilePausedCached = prefs[LockScreenShowWhilePausedKey] ?: false
            prefsLoaded = true
        }
    }

    /**
     * Registers screen-off / screen-on / user-present listeners safely.
     * Calling this multiple times updates the active owner and [isPlaying] without double-registering.
     */
    @JvmOverloads
    fun attach(
        context: Context,
        isPlaying: (() -> Boolean)? = null,
    ) {
        val appContext = context.applicationContext
        val shouldRegister: Boolean
        synchronized(lock) {
            currentOwner = context
            isPlayingProvider = isPlaying
            if (prefCollectJob?.isActive != true) {
                prefCollectJob = prefScope.launch {
                    appContext.dataStore.data
                        .map { prefs ->
                            (prefs[LockScreenPlayerEnabledKey] ?: false) to
                                (prefs[LockScreenShowWhilePausedKey] ?: false)
                        }
                        .distinctUntilChanged()
                        .collect { (enabled, showWhilePaused) ->
                            lockScreenEnabledCached = enabled
                            showWhilePausedCached = showWhilePaused
                            prefsLoaded = true
                        }
                }
            }
            shouldRegister = !receiverRegistered
        }
        if (!shouldRegister) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            synchronized(lock) {
                if (receiverRegistered) return@synchronized
                ContextCompat.registerReceiver(
                    appContext,
                    screenReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                registeredContext = appContext
                receiverRegistered = true
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to register lock screen receiver", error)
        }
    }

    /**
     * Safely unregisters the screen receiver if currently attached.
     * When [owner] is supplied, a stale destroy call will not detach a newer owner.
     */
    @JvmOverloads
    fun detach(owner: Any? = null) {
        val ctx: Context?
        val jobToCancel: Job?
        synchronized(lock) {
            if (owner != null && currentOwner != null && currentOwner !== owner) {
                return
            }
            currentOwner = null
            isPlayingProvider = null
            if (!receiverRegistered) {
                jobToCancel = prefCollectJob
                prefCollectJob = null
                ctx = null
            } else {
                ctx = registeredContext
                jobToCancel = prefCollectJob
                registeredContext = null
                prefCollectJob = null
                receiverRegistered = false
            }
        }
        jobToCancel?.cancel()
        if (ctx != null) {
            runCatching { ctx.unregisterReceiver(screenReceiver) }
        }
    }

    fun onScreenOff(context: Context, playing: Boolean) {
        dismissedWhileLocked = false
        if (!shouldShow(context, playing)) return
        launch(context)
    }

    fun onScreenOn(context: Context, playing: Boolean) {
        if (dismissedWhileLocked || isVisible || !shouldShow(context, playing)) return
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguard?.isKeyguardLocked != true) return
        launch(context)
    }

    fun onUserPresent() {
        dismissedWhileLocked = false
    }

    private fun resolveIsPlaying(context: Context): Boolean {
        val provider = isPlayingProvider
        if (provider != null) {
            return runCatching { provider() }.getOrDefault(false)
        }
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.isMusicActive == true
    }

    private fun shouldShow(context: Context, playing: Boolean): Boolean {
        if (!lockScreenEnabledCached) return false
        if (!LockScreenAccess.granted(context)) return false
        if (playing) return true
        return showWhilePausedCached
    }

    private fun launch(context: Context) {
        runCatching {
            context.startActivity(
                Intent(context, LockScreenActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
            )
        }.onFailure { error ->
            Log.d(TAG, "Lock screen player start refused", error)
        }
    }
}
