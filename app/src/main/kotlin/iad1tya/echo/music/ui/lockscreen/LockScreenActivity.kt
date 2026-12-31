package iad1tya.echo.music.ui.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.graphics.Color as AndroidColor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import iad1tya.echo.music.constants.LiquidGlassEnabledKey
import iad1tya.echo.music.constants.LiquidGlassPerformanceKey
import iad1tya.echo.music.constants.LockScreenKeepAwakeKey
import iad1tya.echo.music.constants.LockScreenLargeClockKey
import iad1tya.echo.music.constants.LockScreenPlayerEnabledKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.playback.MusicService
import iad1tya.echo.music.playback.MusicService.MusicBinder
import iad1tya.echo.music.playback.PlayerConnection
import iad1tya.echo.music.ui.theme.WavynTheme
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Full-screen lock screen player activity displayed *over* the system keyguard
 * (`showWhenLocked`), never replacing it.
 *
 * Lives in its own task, excluded from Recents. Dismisses immediately whenever
 * the user unlocks the device by any method, and Back returns to the system
 * lock screen for the remainder of the current lock session.
 */
@AndroidEntryPoint
class LockScreenActivity : ComponentActivity() {

    @Inject
    lateinit var database: MusicDatabase

    /** Incremented when a requested keyguard dismissal is cancelled so the UI settles back. */
    private var unlockCancels by mutableIntStateOf(0)

    private var playerConnection: PlayerConnection? = null
    private var playerConnectionSnapshot by mutableStateOf<PlayerConnection?>(null)
    private var isServiceBound = false

    private var torchOn by mutableStateOf(false)
    private var torchCamera: String? = null
    private val cameraManager by lazy { getSystemService(CAMERA_SERVICE) as? CameraManager }
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCamera) torchOn = enabled
        }
    }

    private var receiverRegistered = false
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT) {
                LockScreenController.onUserPresent()
                finishQuietly()
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is MusicBinder) {
                runCatching {
                    playerConnection?.dispose()
                    playerConnection = PlayerConnection(
                        context = this@LockScreenActivity,
                        binder = service,
                        database = database,
                        scope = lifecycleScope,
                    )
                    playerConnectionSnapshot = playerConnection
                }.onFailure { error ->
                    Log.e(TAG, "Failed to attach PlayerConnection", error)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playerConnection?.dispose()
            playerConnection = null
            playerConnectionSnapshot = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        window.setBackgroundDrawableResource(android.R.color.black)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }

        if (!keyguardLocked()) {
            finishQuietly()
            return
        }

        ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        receiverRegistered = true

        torchCamera = findTorchCamera()
        if (torchCamera != null) {
            runCatching {
                cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            }
        }

        setContent {
            val enabled by remember {
                dataStore.data
                    .map { it[LockScreenPlayerEnabledKey] ?: false }
                    .distinctUntilChanged()
            }.collectAsState(initial = null)
            val largeClock by remember {
                dataStore.data
                    .map { it[LockScreenLargeClockKey] ?: true }
                    .distinctUntilChanged()
            }.collectAsState(initial = true)
            val keepAwake by remember {
                dataStore.data
                    .map { it[LockScreenKeepAwakeKey] ?: false }
                    .distinctUntilChanged()
            }.collectAsState(initial = false)
            val liquidGlassEnabled by remember {
                dataStore.data
                    .map { it[LiquidGlassEnabledKey] ?: true }
                    .distinctUntilChanged()
            }.collectAsState(initial = true)
            val liquidGlassPerformance by remember {
                dataStore.data
                    .map { it[LiquidGlassPerformanceKey] ?: false }
                    .distinctUntilChanged()
            }.collectAsState(initial = false)

            LaunchedEffect(enabled) {
                if (enabled == false) finishQuietly()
            }

            DisposableEffect(keepAwake) {
                if (keepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            BackHandler { dismissToSystemLockScreen() }

            WavynTheme(darkTheme = true, pureBlack = false) {
                LockScreenPlayer(
                    playerConnection = playerConnectionSnapshot,
                    unlockCancels = unlockCancels,
                    largeClock = largeClock,
                    liquidGlassEnabled = liquidGlassEnabled,
                    performanceMode = liquidGlassPerformance,
                    torchAvailable = torchCamera != null,
                    torchOn = torchOn,
                    onToggleTorch = ::toggleTorch,
                    onUnlock = ::requestUnlock,
                    onOpenApp = ::openApp,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        LockScreenController.isVisible = true
        if (!isServiceBound) {
            runCatching {
                bindService(
                    Intent(this, MusicService::class.java),
                    serviceConnection,
                    Context.BIND_AUTO_CREATE,
                )
                isServiceBound = true
            }.onFailure { error ->
                Log.w(TAG, "Unable to bind MusicService", error)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!keyguardLocked()) finishQuietly()
    }

    override fun onStop() {
        LockScreenController.isVisible = false
        super.onStop()
    }

    override fun onDestroy() {
        LockScreenController.isVisible = false
        playerConnection?.dispose()
        playerConnection = null
        playerConnectionSnapshot = null
        if (isServiceBound) {
            runCatching { unbindService(serviceConnection) }
            isServiceBound = false
        }
        if (receiverRegistered) {
            runCatching { unregisterReceiver(unlockReceiver) }
            receiverRegistered = false
        }
        if (torchCamera != null) {
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        }
        super.onDestroy()
    }

    private fun keyguardLocked(): Boolean =
        (getSystemService(KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    private fun requestUnlock() = requestUnlock(then = null)

    private fun openApp() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            ?: return
        requestUnlock(then = { runCatching { startActivity(launch) } })
    }

    private fun requestUnlock(then: (() -> Unit)?) {
        val keyguard = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || keyguard == null || !keyguard.isKeyguardLocked) {
            then?.invoke()
            dismissToSystemLockScreen()
            return
        }
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    LockScreenController.onUserPresent()
                    then?.invoke()
                    finishQuietly()
                }

                override fun onDismissCancelled() {
                    unlockCancels++
                }

                override fun onDismissError() {
                    then?.invoke()
                    dismissToSystemLockScreen()
                }
            },
        )
    }

    private fun dismissToSystemLockScreen() {
        LockScreenController.dismissedWhileLocked = true
        finishQuietly()
    }

    private fun findTorchCamera(): String? = runCatching {
        val manager = cameraManager ?: return null
        manager.cameraIdList.firstOrNull { id ->
            val traits = manager.getCameraCharacteristics(id)
            traits.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                traits.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrNull()

    private fun toggleTorch() {
        val id = torchCamera ?: return
        runCatching { cameraManager?.setTorchMode(id, !torchOn) }
    }

    private fun finishQuietly() {
        if (isFinishing || isDestroyed) return
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private companion object {
        const val TAG = "LockScreenActivity"
    }
}
