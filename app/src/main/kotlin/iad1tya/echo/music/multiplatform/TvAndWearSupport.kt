package iad1tya.echo.music.multiplatform

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build

/**
 * Lightweight platform hooks that can be used from non-Compose code (services/activities/utils).
 * Compose code should prefer [rememberPlatformCapabilities] / [rememberPlatformAdaptive].
 */
fun isTvDevice(context: Context): Boolean {
    val pm = context.packageManager
    val configuration = context.resources.configuration
    val uiModeType = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val currentModeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        uiModeManager?.currentModeType
    } else {
        null
    }
    return uiModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

fun isWearDevice(context: Context): Boolean {
    val pm = context.packageManager
    val configuration = context.resources.configuration
    val uiModeType = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    return uiModeType == Configuration.UI_MODE_TYPE_WATCH ||
        pm.hasSystemFeature(PackageManager.FEATURE_WATCH)
}

fun isTabletDevice(context: Context): Boolean {
    val configuration = context.resources.configuration
    val smallestSw = configuration.smallestScreenWidthDp
    return !isWearDevice(context) && !isTvDevice(context) && smallestSw >= 600
}

fun shouldUseTvNavigation(context: Context): Boolean = isTvDevice(context)

/** Safe default: keep phone behavior unless clearly on TV/large-screen landscape. */
fun shouldUseExpandedNavigation(context: Context): Boolean {
    val configuration = context.resources.configuration
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    return isTvDevice(context) || (isTabletDevice(context) && landscape)
}

fun currentPlatformMode(context: Context): PlatformMode = when {
    isWearDevice(context) -> PlatformMode.WATCH
    isTvDevice(context) -> PlatformMode.TV
    isTabletDevice(context) -> PlatformMode.TABLET
    else -> PlatformMode.PHONE
}
