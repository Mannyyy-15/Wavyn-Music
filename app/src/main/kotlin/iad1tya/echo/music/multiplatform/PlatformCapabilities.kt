package iad1tya.echo.music.multiplatform

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * High-level device/layout target for adaptive UI decisions.
 *
 * Wavyn ships as a single `:app` module; this is readiness support (not a separate TV/Wear module)
 * so UI can adapt safely when running on TVs, watches, or large screens.
 */
enum class PlatformMode {
    PHONE,
    TABLET,
    TV,
    WATCH,
}

@Immutable
data class PlatformCapabilities(
    val mode: PlatformMode,
    val isTv: Boolean,
    val isWatch: Boolean,
    val isTablet: Boolean,
    val isPhone: Boolean,
    val isTouchscreen: Boolean,
    val isLeanback: Boolean,
    val isLandscape: Boolean,
    val smallestScreenWidthDp: Int,
) {
    /** Larger targets improve D-pad/remote usability on TV. */
    val recommendedNavIconSize: Dp
        get() = when (mode) {
            PlatformMode.TV -> 28.dp
            PlatformMode.WATCH -> 20.dp
            PlatformMode.TABLET -> 24.dp
            PlatformMode.PHONE -> 23.dp
        }

    val recommendedNavVerticalPadding: Dp
        get() = when (mode) {
            PlatformMode.TV -> 10.dp
            PlatformMode.WATCH -> 4.dp
            PlatformMode.TABLET -> 8.dp
            PlatformMode.PHONE -> 6.dp
        }

    val recommendedNavHorizontalPadding: Dp
        get() = when (mode) {
            PlatformMode.TV -> 18.dp
            PlatformMode.WATCH -> 6.dp
            PlatformMode.TABLET -> 14.dp
            PlatformMode.PHONE -> 0.dp
        }

    val recommendedMinTouchTarget: Dp
        get() = when (mode) {
            PlatformMode.TV -> 56.dp
            PlatformMode.WATCH -> 40.dp
            PlatformMode.TABLET, PlatformMode.PHONE -> 48.dp
        }

    val useSideNavigationHint: Boolean
        get() = mode == PlatformMode.TV || (mode == PlatformMode.TABLET && isLandscape)

    val useCompactNavigationHint: Boolean
        get() = mode == PlatformMode.WATCH

    companion object {
        fun from(context: Context, configuration: Configuration = context.resources.configuration): PlatformCapabilities {
            val pm = context.packageManager
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            val uiModeType = configuration.uiMode and Configuration.UI_MODE_TYPE_MASK

            val currentModeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                uiModeManager?.currentModeType
            } else {
                null
            }
            val isWatch = uiModeType == Configuration.UI_MODE_TYPE_WATCH ||
                pm.hasSystemFeature(PackageManager.FEATURE_WATCH)
            val isTv = uiModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
                pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            val isTouchscreen = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
            val smallestSw = configuration.smallestScreenWidthDp
            val isTablet = !isWatch && !isTv && smallestSw >= 600
            val mode = when {
                isWatch -> PlatformMode.WATCH
                isTv -> PlatformMode.TV
                isTablet -> PlatformMode.TABLET
                else -> PlatformMode.PHONE
            }
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

            return PlatformCapabilities(
                mode = mode,
                isTv = isTv,
                isWatch = isWatch,
                isTablet = isTablet,
                isPhone = mode == PlatformMode.PHONE,
                isTouchscreen = isTouchscreen,
                isLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK),
                isLandscape = isLandscape,
                smallestScreenWidthDp = smallestSw,
            )
        }
    }
}

@Composable
fun rememberPlatformCapabilities(): PlatformCapabilities {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(
        context,
        configuration.uiMode,
        configuration.orientation,
        configuration.smallestScreenWidthDp,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
    ) {
        PlatformCapabilities.from(context, configuration)
    }
}

/**
 * Small layout decision helper for call sites that need a single "what layout should I use" answer.
 */
@Immutable
data class PlatformAdaptive(
    val capabilities: PlatformCapabilities,
) {
    val mode: PlatformMode get() = capabilities.mode

    val navMode: NavLayoutMode
        get() = when (capabilities.mode) {
            PlatformMode.PHONE -> NavLayoutMode.BOTTOM
            PlatformMode.TABLET -> if (capabilities.isLandscape) NavLayoutMode.BOTTOM_EXTENDED else NavLayoutMode.BOTTOM
            PlatformMode.TV -> NavLayoutMode.TV_BOTTOM
            PlatformMode.WATCH -> NavLayoutMode.COMPACT
        }

    val playerLayoutMode: PlayerLayoutMode
        get() = when (capabilities.mode) {
            PlatformMode.PHONE -> PlayerLayoutMode.PHONE
            PlatformMode.TABLET -> if (capabilities.isLandscape) PlayerLayoutMode.TABLET_LANDSCAPE else PlayerLayoutMode.TABLET_PORTRAIT
            PlatformMode.TV -> PlayerLayoutMode.TV
            PlatformMode.WATCH -> PlayerLayoutMode.WATCH
        }
}

enum class NavLayoutMode {
    BOTTOM,
    BOTTOM_EXTENDED,
    TV_BOTTOM,
    COMPACT,
}

enum class PlayerLayoutMode {
    PHONE,
    TABLET_PORTRAIT,
    TABLET_LANDSCAPE,
    TV,
    WATCH,
}

@Composable
fun rememberPlatformAdaptive(
    capabilities: PlatformCapabilities = rememberPlatformCapabilities(),
): PlatformAdaptive = remember(capabilities) { PlatformAdaptive(capabilities) }
