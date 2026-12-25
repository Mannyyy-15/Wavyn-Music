package iad1tya.echo.music.ui.player

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun wave(time: Float, min: Float, max: Float, phase: Float, speed: Float = 1f): Float {
    val s = sin(2.0 * PI * (time * speed + phase)).toFloat()
    return min + (max - min) * ((s + 1f) * 0.5f)
}

private fun cosWave(time: Float, min: Float, max: Float, phase: Float, speed: Float = 1f): Float {
    val c = cos(2.0 * PI * (time * speed + phase)).toFloat()
    return min + (max - min) * ((c + 1f) * 0.5f)
}

/**
 * Animated full-screen Living Liquid & Water Chroma Player Background.
 * Renders the track's authentic album art over the entire device display with dynamic organic
 * fluid water waves, asymmetric liquid squish/stretch, dual-layer chromatic dispersion, and
 * flowing color mesh nodes.
 *
 * Animation reads are isolated strictly inside [graphicsLayer] and [drawBehind] with cached
 * [Brush], [RenderEffect], [ColorFilter], and [ImageRequest] instances to avoid per-frame
 * recomposition and allocation overhead. Pass [isActive] = false when offscreen/collapsed to
 * stop the infinite animation completely.
 */
@Composable
fun FluidMeshPlayerBackground(
    thumbnailUrl: String? = null,
    colors: List<Color> = emptyList(),
    modifier: Modifier = Modifier,
    alpha: Float = 0.95f,
    isActive: Boolean = true,
) {
    AnimatedChromaThumbnailBackground(
        thumbnailUrl = thumbnailUrl,
        colors = colors,
        modifier = modifier,
        alpha = alpha,
        isActive = isActive
    )
}

/**
 * Backward compatibility overload if called with only colors.
 */
@Composable
fun FluidMeshPlayerBackground(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    alpha: Float = 0.95f,
    isActive: Boolean = true,
) {
    AnimatedChromaThumbnailBackground(
        thumbnailUrl = null,
        colors = colors,
        modifier = modifier,
        alpha = alpha,
        isActive = isActive
    )
}

@Composable
fun AnimatedChromaThumbnailBackground(
    thumbnailUrl: String?,
    colors: List<Color> = emptyList(),
    modifier: Modifier = Modifier,
    alpha: Float = 0.95f,
    isActive: Boolean = true,
) {
    val context = LocalContext.current

    // Keep as State<Float>? (never delegated in composition) so reading .value inside
    // graphicsLayer/drawBehind skips per-frame recomposition entirely.
    val timeState: State<Float>? = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "LiquidWaterTransition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(15000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "LiquidTime"
        )
    } else {
        null
    }

    val saturationColorFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(1.45f) }
        )
    }

    val baseColor = MaterialTheme.colorScheme.background

    val blurEffectLayer1 = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(
                85f,
                85f,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    val blurEffectLayer2 = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(
                110f,
                110f,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        } else {
            null
        }
    }

    val scrimBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.35f),
                Color.Black.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.22f),
                Color.Black.copy(alpha = 0.62f)
            )
        )
    }

    // Cache unit-radius radial brushes once per palette so drawBehind performs zero allocations per frame.
    val orbBrushes = remember(colors) {
        if (colors.isEmpty()) {
            emptyList()
        } else {
            val c0 = colors.getOrElse(0) { Color(0xFF1E3A5F) }
            val c1 = colors.getOrElse(1) { c0 }
            val c2 = colors.getOrElse(2) { c1 }
            val c3 = colors.getOrElse(3) { c0 }
            val c4 = colors.getOrElse(4) { c2 }
            listOf(
                Brush.radialGradient(
                    colors = listOf(c0.copy(alpha = 0.85f), c0.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1f
                ),
                Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.80f), c1.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1f
                ),
                Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = 0.75f), c2.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1f
                ),
                Brush.radialGradient(
                    colors = listOf(c3.copy(alpha = 0.70f), c3.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1f
                ),
                Brush.radialGradient(
                    colors = listOf(c4.copy(alpha = 0.65f), c4.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1f
                )
            )
        }
    }

    val imageRequestLayer1 = remember(context, thumbnailUrl) {
        thumbnailUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(200, 200)
                .allowHardware(false)
                .build()
        }
    }

    val imageRequestLayer2 = remember(context, thumbnailUrl) {
        thumbnailUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(160, 160)
                .allowHardware(false)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(alpha)
            .background(baseColor)
    ) {
        // Underlay: Dynamic Multi-Node Flowing Liquid Color Swells (zero per-frame allocations)
        if (orbBrushes.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.60f)
                    .drawBehind {
                        val t = timeState?.value ?: 0f
                        val w = size.width
                        val h = size.height

                        val positions = arrayOf(
                            Triple(wave(t, 0.05f, 0.55f, 0.00f, 0.9f), cosWave(t, 0.05f, 0.45f, 0.12f, 1.1f), wave(t, 0.70f, 1.35f, 0.20f, 0.8f)),
                            Triple(cosWave(t, 0.50f, 0.95f, 0.25f, 1.0f), wave(t, 0.10f, 0.55f, 0.35f, 0.85f), wave(t, 0.65f, 1.40f, 0.40f, 0.95f)),
                            Triple(wave(t, 0.08f, 0.60f, 0.45f, 0.85f), cosWave(t, 0.40f, 0.88f, 0.55f, 1.2f), wave(t, 0.75f, 1.50f, 0.60f, 0.7f)),
                            Triple(cosWave(t, 0.45f, 0.92f, 0.65f, 1.1f), wave(t, 0.45f, 0.95f, 0.75f, 0.9f), wave(t, 0.70f, 1.45f, 0.80f, 1.0f)),
                            Triple(wave(t, 0.20f, 0.80f, 0.85f, 0.75f), cosWave(t, 0.25f, 0.75f, 0.90f, 1.05f), wave(t, 0.60f, 1.30f, 0.10f, 0.85f)),
                        )

                        for (i in orbBrushes.indices) {
                            val node = positions[i]
                            val r = w * node.third
                            withTransform({
                                translate(left = w * node.first, top = h * node.second)
                                scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
                            }) {
                                drawCircle(
                                    brush = orbBrushes[i],
                                    radius = 1f,
                                    center = Offset.Zero
                                )
                            }
                        }
                    }
            )
        }

        if (imageRequestLayer1 != null && imageRequestLayer2 != null) {
            // Layer 1: Full-Screen Flowing Liquid Artwork Current with Liquid Squeezing & Saturation
            AsyncImage(
                model = imageRequestLayer1,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val t = timeState?.value ?: 0f
                        scaleX = wave(t, 1.30f, 1.56f, 0.00f, 1.0f)
                        scaleY = cosWave(t, 1.34f, 1.62f, 0.25f, 0.9f)
                        translationX = wave(t, -52f, 52f, 0.10f, 1.2f) * density
                        translationY = cosWave(t, -64f, 64f, 0.35f, 0.85f) * density
                        rotationZ = wave(t, -4.5f, 4.5f, 0.50f, 0.75f)
                        colorFilter = saturationColorFilter
                        if (blurEffectLayer1 != null) {
                            renderEffect = blurEffectLayer1
                        }
                    }
                    .then(
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            Modifier.blur(65.dp)
                        } else {
                            Modifier
                        }
                    )
            )

            // Layer 2: Secondary Liquid Wave Counter-Current (Flowing Chromatic Dispersion)
            AsyncImage(
                model = imageRequestLayer2,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val t = timeState?.value ?: 0f
                        this.alpha = wave(t, 0.55f, 0.85f, 0.15f, 1.3f)
                        scaleX = cosWave(t, 1.36f, 1.64f, 0.40f, 1.15f)
                        scaleY = wave(t, 1.30f, 1.58f, 0.70f, 0.95f)
                        translationX = cosWave(t, 56f, -56f, 0.60f, 0.9f) * density
                        translationY = wave(t, 68f, -68f, 0.80f, 1.1f) * density
                        rotationZ = cosWave(t, 5.0f, -5.0f, 0.20f, 0.8f)
                        if (blurEffectLayer2 != null) {
                            renderEffect = blurEffectLayer2
                        }
                    }
                    .then(
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            Modifier.blur(85.dp)
                        } else {
                            Modifier
                        }
                    )
            )
        }

        // Cinematic Scrim & Vignette for crystal-clear readability of titles, seekbars, waveform & lyrics
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )
    }
}
