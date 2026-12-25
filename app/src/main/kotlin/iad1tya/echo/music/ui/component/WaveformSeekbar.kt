package iad1tya.echo.music.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iad1tya.echo.music.utils.makeTimeString
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private const val DEFAULT_BAR_COUNT = 44

// Deterministic pleasing fallback waveform base heights when no trackId is provided
private val DefaultWaveformBaseHeights = floatArrayOf(
    0.28f, 0.45f, 0.70f, 0.52f, 0.88f, 0.65f, 0.40f, 0.78f,
    0.95f, 0.60f, 0.35f, 0.82f, 1.00f, 0.74f, 0.50f, 0.90f,
    0.68f, 0.42f, 0.85f, 0.58f, 0.75f, 0.92f, 0.62f, 0.38f,
    0.80f, 0.98f, 0.70f, 0.48f, 0.86f, 0.64f, 0.40f, 0.76f,
    0.94f, 0.55f, 0.36f, 0.68f, 0.84f, 0.50f, 0.32f, 0.62f,
    0.76f, 0.48f, 0.38f, 0.28f
)

/**
 * Generates a smooth, deterministic, track-specific pseudo-waveform envelope from [trackId]
 * so different tracks display distinct silhouettes without decoding audio PCM on the UI thread.
 */
private fun generateWaveformHeights(trackId: String?, barCount: Int = DEFAULT_BAR_COUNT): FloatArray {
    if (trackId.isNullOrBlank()) {
        return DefaultWaveformBaseHeights
    }
    val seed = trackId.hashCode().toLong() * 31L + trackId.length * 17L
    val rng = Random(seed)
    val freq1 = 0.14f + rng.nextFloat() * 0.10f
    val freq2 = 0.32f + rng.nextFloat() * 0.20f
    val phase1 = rng.nextFloat() * (2f * PI.toFloat())
    val phase2 = rng.nextFloat() * (2f * PI.toFloat())

    val raw = FloatArray(barCount) { i ->
        val progress = i.toFloat() / (barCount - 1).coerceAtLeast(1)
        // Soft song-like energy envelope (gentler intro/outro, fuller middle)
        val envelope = 0.48f + 0.52f * sin(progress * PI.toFloat())
        val wave = 0.5f + 0.28f * sin(i * freq1 + phase1) + 0.22f * sin(i * freq2 + phase2)
        val jitter = 0.75f + rng.nextFloat() * 0.50f
        (envelope * wave * jitter).coerceIn(0.20f, 1.0f)
    }

    // One-pass gentle smoothing so adjacent bars flow naturally
    return FloatArray(barCount) { i ->
        val prev = raw[(i - 1).coerceAtLeast(0)]
        val curr = raw[i]
        val next = raw[(i + 1).coerceAtMost(barCount - 1)]
        (prev * 0.2f + curr * 0.6f + next * 0.2f).coerceIn(0.20f, 1.0f)
    }
}

@Composable
fun WaveformSeekbar(
    position: Long,
    duration: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = activeColor.copy(alpha = 0.28f),
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showTimeLabels: Boolean = true,
    trackId: String? = null,
) {
    val barHeights = remember(trackId) { generateWaveformHeights(trackId) }
    val totalDuration = duration.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val currentOnSeek by rememberUpdatedState(onSeek)

    val currentFraction = if (isDragging) {
        dragFraction
    } else {
        (position.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    }

    val displayPosition = if (isDragging) {
        (dragFraction * totalDuration).toLong()
    } else {
        position
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        if (showTimeLabels) {
            Text(
                text = makeTimeString(displayPosition),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = textColor,
                maxLines = 1,
                modifier = Modifier.padding(end = 8.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .pointerInput(totalDuration) {
                    detectTapGestures { offset ->
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val fraction = (offset.x / width).coerceIn(0f, 1f)
                        currentOnSeek((fraction * totalDuration).toLong())
                    }
                }
                .pointerInput(totalDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            isDragging = true
                            dragFraction = (offset.x / width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val target = (dragFraction * totalDuration).toLong()
                            isDragging = false
                            currentOnSeek(target)
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val deltaFraction = dragAmount / width
                            dragFraction = (dragFraction + deltaFraction).coerceIn(0f, 1f)
                        }
                    )
                }
        ) {
            WaveformBarsCanvas(
                barHeights = barHeights,
                currentFraction = currentFraction,
                isAnimating = isPlaying && !isDragging,
                isDragging = isDragging,
                activeColor = activeColor,
                inactiveColor = inactiveColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )
        }

        if (showTimeLabels) {
            Text(
                text = if (duration > 0L) makeTimeString(duration) else "",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = textColor,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/**
 * Isolated composable so the infinite animation phase only exists inside this scope
 * and is read strictly inside the Canvas draw lambda — sibling time labels never recompose.
 */
@Composable
private fun WaveformBarsCanvas(
    barHeights: FloatArray,
    currentFraction: Float,
    isAnimating: Boolean,
    isDragging: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    val phaseState: State<Float>? = if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "WaveformAnim")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831853f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "WaveformPhase"
        )
    } else {
        null
    }

    Canvas(modifier = modifier) {
        val phase = phaseState?.value ?: 0f
        val canvasWidth = size.width
        val canvasHeight = size.height
        val totalBars = barHeights.size
        val barGap = 2.2f.dp.toPx()
        val totalGapWidth = (totalBars - 1) * barGap
        val barWidth = ((canvasWidth - totalGapWidth) / totalBars).coerceAtLeast(1.5f.dp.toPx())
        val minBarHeight = 4.dp.toPx()
        val maxBarHeight = canvasHeight * 0.88f
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until totalBars) {
            val barCenterFraction = (i + 0.5f) / totalBars
            val isBarActive = barCenterFraction <= currentFraction

            val baseScale = barHeights[i]
            val animatedMultiplier = if (phaseState != null) {
                0.84f + 0.16f * sin(phase + i * 0.42f)
            } else if (isDragging) {
                val dist = abs(barCenterFraction - currentFraction)
                if (dist < 0.08f) 1.0f + (1f - dist / 0.08f) * 0.14f else 1.0f
            } else {
                1.0f
            }

            val computedHeight = (maxBarHeight * baseScale * animatedMultiplier)
                .coerceIn(minBarHeight, maxBarHeight)

            val x = i * (barWidth + barGap)
            val y = (canvasHeight - computedHeight) / 2f

            drawRoundRect(
                color = if (isBarActive) activeColor else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, computedHeight),
                cornerRadius = cornerRadius
            )
        }
    }
}
