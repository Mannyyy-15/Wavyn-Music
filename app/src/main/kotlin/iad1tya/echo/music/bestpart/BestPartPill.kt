package iad1tya.echo.music.bestpart

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iad1tya.echo.music.constants.ShowBestPartKey
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * "Best part" pill for the player, modeled on BitChord's BestPartPill.
 *
 * Resolves a best-part start for [mediaMetadata] asynchronously (heatmap/lyrics).
 * Visible only when:
 *  - [ShowBestPartKey] is enabled (default true)
 *  - a HEATMAP/LYRICS start is known (never for FALLBACK)
 *  - playhead is before the best part (with slack) and it hasn't been "heard" yet
 *
 * On click: seeks to start and hides until the next track.
 *
 * Styling is parameterized so the caller can match the active player chrome.
 *
 * @param currentPositionMs provider of current playback position in ms. Polled
 *        internally while the pill is active so it updates without requiring the
 *        caller to pass a recomposing state value.
 * @param onSeek invoked with the target start position in ms.
 * @param containerColor pill background color (match player textButtonColor / chrome).
 * @param contentColor icon/text color.
 */
@Composable
fun BestPartPill(
    mediaMetadata: MediaMetadata,
    currentPositionMs: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White.copy(alpha = 0.15f),
    contentColor: Color = Color.White,
    label: String = "Best part",
    enabled: Boolean = true,
) {
    val showBestPartPref by rememberPreference(ShowBestPartKey, defaultValue = true)
    if (!enabled || !showBestPartPref) return

    val context = LocalContext.current
    val videoId = mediaMetadata.id
    val durationMs = remember(mediaMetadata.duration) { mediaMetadata.duration * 1000L }

    // Resolve start asynchronously. Re-runs on videoId/duration change.
    val start by produceState<BestPartStart?>(
        initialValue = BestParts.knownStart(videoId),
        key1 = videoId,
        key2 = durationMs,
    ) {
        value = BestParts.knownStart(videoId) ?: runCatching {
            BestParts.startFor(
                context = context.applicationContext,
                videoId = videoId,
                durationMs = durationMs,
            )
        }.getOrNull()
    }

    // Only show for real signals (never FALLBACK).
    val at = start?.takeIf { it.source != BestPartStart.Source.FALLBACK }?.startMs

    // Remember "heard" per track so the pill stays hidden after it passes.
    var heard by remember(videoId) { mutableStateOf(false) }

    // Poll position while we have a candidate start and haven't heard it.
    var positionMs by remember(videoId) { mutableLongStateOf(runCatching { currentPositionMs() }.getOrDefault(0L)) }
    LaunchedEffect(videoId, at, heard, enabled, showBestPartPref) {
        if (at == null || heard) return@LaunchedEffect
        while (isActive) {
            positionMs = runCatching { currentPositionMs() }.getOrDefault(positionMs)
            delay(POSITION_POLL_MS)
        }
    }

    val ahead = at != null && positionMs < (at - AHEAD_SLACK_MS)
    val reaching = at != null && positionMs in ((at - AHEAD_SLACK_MS)..(at + HEARD_WINDOW_MS))
    LaunchedEffect(reaching) { if (reaching) heard = true }

    AnimatedVisibility(
        visible = at != null && ahead && !heard,
        enter = expandVertically(animationSpec = tween(BEST_PART_FADE_MS)) +
            fadeIn(animationSpec = tween(BEST_PART_FADE_MS, delayMillis = BEST_PART_FADE_MS / 2)),
        exit = fadeOut(animationSpec = tween(BEST_PART_FADE_MS)) +
            shrinkVertically(animationSpec = tween(BEST_PART_FADE_MS, delayMillis = BEST_PART_FADE_MS / 2)),
        modifier = modifier,
    ) {
        val shape = CircleShape
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(shape)
                .background(containerColor, shape)
                .clickable(role = Role.Button) {
                    val target = at ?: return@clickable
                    heard = true
                    onSeek(target)
                }
                .semantics { contentDescription = label },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A bit of slack before the best part still counts as "ahead" (avoids flash on late tick). */
private const val AHEAD_SLACK_MS = 400L

/** How far into the best part a playhead still counts as having "heard" it. */
private const val HEARD_WINDOW_MS = 20_000L

private const val BEST_PART_FADE_MS = 280
private const val POSITION_POLL_MS = 500L
