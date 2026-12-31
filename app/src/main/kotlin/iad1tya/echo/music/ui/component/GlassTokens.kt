package iad1tya.echo.music.ui.component

import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Horizontal margin used for standard scrollable page content. */
val PAGE_GUTTER: Dp = 16.dp

/** Horizontal margin of the floating Liquid Glass navigation bar pill (Apple Music iOS 26 spec). */
val NAV_BAR_GUTTER: Dp = 19.dp

/** Hairline specular rim width for glass chrome surfaces. */
val GLASS_EDGE_WIDTH: Dp = 0.5.dp

/** Corner radius for cards and prominent surface containers. */
val CARD_RADIUS: Dp = 12.dp

/** Corner radius for grouped settings sections. */
val SETTINGS_GROUP_RADIUS: Dp = 14.dp

/** Corner radius for track artwork thumbnails in lists. */
val TRACK_ART_RADIUS: Dp = 8.dp

/** Corner radius for artwork thumbnails in the mini player. */
val MINI_ART_RADIUS: Dp = 8.dp

/**
 * Spring physics shared by the Liquid Glass selection pill and selected tab icon.
 * Damping 0.72 settles cleanly after a single soft overshoot; stiffness 320 keeps travel ~330ms.
 */
val GlassPillSpring = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = 320f,
)

/** Crisp 1dp hairline border separating album/track artwork from OLED black or pure white surfaces. */
@Composable
fun Modifier.thumbnailBorder(
    shape: Shape = RoundedCornerShape(TRACK_ART_RADIUS),
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
): Modifier {
    val borderColor = remember(isDark) {
        if (isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.15f)
    }
    return this.border(width = 1.dp, color = borderColor, shape = shape)
}

/**
 * Lightweight, 120Hz-safe frosted Liquid Glass surface inspired by BitChord's iOS 26 chrome.
 *
 * Uses cached translucent fills, a directional top sheen, a 0.5dp specular angled rim highlight
 * (top-left bright catchlight to bottom-right soft edge), and a subtle depth shadow without
 * per-frame [android.graphics.RenderEffect] allocations.
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(CARD_RADIUS),
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    shadowElevation: Dp = 10.dp,
): Modifier {
    val fillColor = remember(isDark) {
        if (isDark) Color(0xFF121212).copy(alpha = 0.72f)
        else Color(0xFFFAFAFA).copy(alpha = 0.78f)
    }
    val innerSheen = remember(isDark) {
        Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.08f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.12f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.45f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.03f),
                )
            }
        )
    }
    val specularRim = remember(isDark) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.08f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color.Black.copy(alpha = 0.06f),
                    Color.Black.copy(alpha = 0.14f),
                )
            }
        )
    }
    val ambientColor = remember(isDark) {
        if (isDark) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.12f)
    }
    val spotColor = remember(isDark) {
        if (isDark) Color.Black.copy(alpha = 0.68f) else Color.Black.copy(alpha = 0.18f)
    }

    return this
        .shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = ambientColor,
            spotColor = spotColor,
        )
        .clip(shape)
        .background(color = fillColor, shape = shape)
        .background(brush = innerSheen, shape = shape)
        .border(width = GLASS_EDGE_WIDTH, brush = specularRim, shape = shape)
}
