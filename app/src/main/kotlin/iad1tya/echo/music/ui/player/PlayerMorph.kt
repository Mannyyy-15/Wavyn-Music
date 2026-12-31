package iad1tya.echo.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/**
 * Shared geometry/motion state for the mini-player <-> full-player morph.
 *
 * The mini player reports its artwork bounds; the BottomSheet host updates
 * [sheetProgress]. Both sides read this to coordinate a BitChord-style
 * handoff (mini art fades/scales away as the expanded player rises).
 *
 * All fields are read in layout/draw paths where possible; keep writes cheap.
 */
@Stable
class PlayerDock {
    /** Mini artwork bounds in window coordinates, or null when not placed. */
    var miniArtBounds by mutableStateOf<Rect?>(null)
        private set

    /** Corner radius of the mini artwork, used if a future shared-element draw is wired. */
    var miniArtCorner by mutableStateOf(8.dp)
        private set

    /**
     * 0 = fully collapsed (mini player visible), 1 = fully expanded (full player visible).
     * Mirrored from [BottomSheetState.progress] by the BottomSheet host.
     */
    var sheetProgress by mutableStateOf(0f)

    /** Whether the mini artwork should be considered "covered" by the expanding player. */
    val coversMiniArt: Boolean
        get() = sheetProgress > 0.02f

    fun reportMiniArt(coordinates: LayoutCoordinates, corner: Dp) {
        if (!coordinates.isAttached) return
        val size = coordinates.size.toSize()
        miniArtBounds = Rect(
            coordinates.localToWindow(Offset.Zero),
            coordinates.localToWindow(Offset(size.width, size.height)),
        )
        miniArtCorner = corner
    }

    fun releaseMiniArt() {
        miniArtBounds = null
    }
}

val LocalPlayerDock = staticCompositionLocalOf<PlayerDock?> { null }

@Composable
fun rememberPlayerDock(): PlayerDock = remember { PlayerDock() }

/** Smooth easing for morph progress. Keeps motion calm near endpoints. */
fun smoothMorphProgress(p: Float): Float {
    val t = p.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
