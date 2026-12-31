package iad1tya.echo.music.ui.lockscreen

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import iad1tya.echo.music.R
import iad1tya.echo.music.playback.PlayerConnection
import iad1tya.echo.music.ui.component.GLASS_EDGE_WIDTH
import iad1tya.echo.music.ui.player.FluidMeshPlayerBackground
import iad1tya.echo.music.ui.theme.PlayerColorExtractor
import iad1tya.echo.music.ui.utils.resize
import iad1tya.echo.music.utils.makeTimeString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

private const val ART_FADE_FRACTION = 0.42f
private const val ART_TOP_FADE_FRACTION = 0.22f
private const val FADE_CURVE_STOPS = 12
private val UNLOCK_DISTANCE = 110.dp
private const val UNLOCK_FLING_DP_S = 900f
private val QUICK_ACTION_SIZE = 52.dp
private val CardShape = RoundedCornerShape(30.dp)
private val LARGE_CLOCK_GAP = 10.dp
private const val CLOCK_FEATURES = "case"

private fun smootherStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

private fun artTop(cardTop: Dp, screen: Dp, art: Dp): Dp {
    val centre = if (cardTop > 0.dp) cardTop / 2 else screen / 2
    return (centre - art / 2).coerceIn(0.dp, (screen - art).coerceAtLeast(0.dp))
}

/**
 * Full-screen lock screen player inspired by iOS 26 Liquid Glass:
 * - Full-bleed album artwork melting into a darkened ambient mesh / blur backdrop
 * - Large glass clock or compact single-line clock + date
 * - Frosted glass media card with artwork thumbnail, marquee title/artist, like button,
 *   live interactive scrubber, and Prev / Play-Pause / Next transport controls
 * - Circular flashlight & open-app quick action buttons
 * - Smooth swipe-up-to-unlock gesture handing control back to the system keyguard
 */
@Composable
fun LockScreenPlayer(
    playerConnection: PlayerConnection?,
    unlockCancels: Int,
    largeClock: Boolean,
    liquidGlassEnabled: Boolean,
    performanceMode: Boolean,
    torchAvailable: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onUnlock: () -> Unit,
    onOpenApp: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop

    val lift = remember { Animatable(0f) }
    val unlockPx = with(density) { UNLOCK_DISTANCE.toPx() }
    var unlocking by remember { mutableStateOf(false) }
    var cardTop by remember { mutableStateOf(0.dp) }

    val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val playbackState by playerConnection?.playbackState?.collectAsState()
        ?: remember { mutableStateOf(Player.STATE_IDLE) }
    val canSkipPrevious by playerConnection?.canSkipPrevious?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val canSkipNext by playerConnection?.canSkipNext?.collectAsState()
        ?: remember { mutableStateOf(false) }

    val isBuffering = playbackState == Player.STATE_BUFFERING

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerConnection, mediaMetadata?.id, isPlaying, playbackState, isScrubbing) {
        val player = playerConnection?.player
        if (player == null) {
            positionMs = 0L
            durationMs = 0L
            return@LaunchedEffect
        }
        fun sync() {
            val rawDuration = player.duration
            durationMs = if (rawDuration > 0L) {
                rawDuration
            } else {
                val metaSec = mediaMetadata?.duration ?: 0
                if (metaSec > 0) metaSec * 1000L else 0L
            }
            if (!isScrubbing) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
            }
        }
        sync()
        while (isPlaying && !isScrubbing) {
            delay(250L)
            sync()
        }
    }

    val rawArtUrl = currentSong?.song?.thumbnailUrl ?: mediaMetadata?.thumbnailUrl
    val heroArtUrl = remember(rawArtUrl) { rawArtUrl?.resize(1080, 1080) }
    val thumbArtUrl = remember(rawArtUrl) { rawArtUrl?.resize(300, 300) }
    val title = currentSong?.song?.title ?: mediaMetadata?.title ?: ""
    val artist = remember(currentSong, mediaMetadata) {
        val fromSong = currentSong?.artists?.joinToString(", ") { it.name }.orEmpty()
        if (fromSong.isNotBlank()) fromSong
        else mediaMetadata?.artists?.joinToString(", ") { it.name }.orEmpty()
    }
    val liked = currentSong?.song?.liked == true

    var paletteColors by remember(heroArtUrl) { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(heroArtUrl, performanceMode) {
        if (!heroArtUrl.isNullOrBlank() && !performanceMode) {
            paletteColors = PlayerColorExtractor.extractFromUrl(context, heroArtUrl)
        } else {
            paletteColors = emptyList()
        }
    }

    // If the keyguard dismissal is cancelled (e.g. Cancel on PIN pad), settle smoothly back down.
    LaunchedEffect(unlockCancels) {
        if (unlockCancels == 0) return@LaunchedEffect
        unlocking = false
        lift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 380f))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(unlockPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (unlocking) return@awaitEachGesture
                    val velocity = VelocityTracker()
                    velocity.addPosition(down.uptimeMillis, down.position)
                    var dx = 0f
                    var dy = 0f
                    var claimed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (!claimed && change.isConsumed) return@awaitEachGesture
                        val delta = change.positionChangeIgnoreConsumed()
                        dx += delta.x
                        dy += delta.y
                        velocity.addPosition(change.uptimeMillis, change.position)
                        if (!claimed && -dy > touchSlop && abs(dy) > abs(dx) * 1.2f) {
                            claimed = true
                        }
                        if (claimed) {
                            change.consume()
                            scope.launch { lift.snapTo(dy.coerceAtMost(0f)) }
                        }
                    }
                    if (!claimed) return@awaitEachGesture
                    val flingUp = -velocity.calculateVelocity().y / density.density > UNLOCK_FLING_DP_S
                    if (-lift.value >= unlockPx || flingUp) {
                        unlocking = true
                        scope.launch {
                            lift.animateTo(
                                -size.height * 0.22f,
                                tween(220, easing = FastOutSlowInEasing),
                            )
                        }
                        onUnlock()
                    } else {
                        scope.launch {
                            lift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 420f))
                        }
                    }
                }
            },
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val liftShare = { (-lift.value / (heightPx * 0.35f)).coerceIn(0f, 1f) }
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val hasTrack = title.isNotBlank() || !heroArtUrl.isNullOrBlank()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = lift.value
                    alpha = 1f - liftShare() * 0.75f
                },
        ) {
            // 1. Darkened ambient mesh / blur backdrop
            LockScreenBackdrop(
                artworkUrl = heroArtUrl,
                paletteColors = paletteColors,
                isPlaying = isPlaying,
                performanceMode = performanceMode,
            )

            // 2. Full-width hero sleeve cover melting seamlessly into the backdrop
            if (!heroArtUrl.isNullOrBlank()) {
                val artHeight = screenWidth * 1.18f
                val topOffset = artTop(cardTop, screenHeight, artHeight)
                val coverRequest = remember(context, heroArtUrl) {
                    ImageRequest.Builder(context)
                        .data(heroArtUrl)
                        .crossfade(400)
                        .build()
                }
                AsyncImage(
                    model = coverRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .offset(y = topOffset)
                        .fillMaxWidth()
                        .height(artHeight)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .edgeFade(top = ART_TOP_FADE_FRACTION, bottom = ART_FADE_FRACTION),
                )
            }

            // 3. Top ambient scrim so the clock always reads crisply over bright covers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusTop + if (largeClock) 200.dp else 110.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.6f to Color.Black.copy(alpha = 0.18f),
                            1f to Color.Transparent,
                        ),
                    ),
            )

            // 4. Bottom subtle vignette for card and quick actions legibility
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(screenHeight * 0.45f)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.32f),
                            1f to Color.Black.copy(alpha = 0.62f),
                        ),
                    ),
            )

            // 5. Foreground Chrome: Clock, Media Card, Quick Actions
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxSize()
                        .padding(bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LockScreenClock(
                        large = largeClock,
                        liquidGlassEnabled = liquidGlassEnabled && !performanceMode,
                        paletteColors = paletteColors,
                        modifier = Modifier.padding(top = statusTop + if (largeClock) 34.dp else 38.dp),
                    )

                    Spacer(Modifier.weight(1f))

                    if (hasTrack) {
                        val effectivePositionMs = if (isScrubbing && durationMs > 0L) {
                            (scrubFraction * durationMs).toLong()
                        } else {
                            positionMs
                        }
                        val displayedFraction = if (isScrubbing) {
                            scrubFraction
                        } else if (durationMs > 0L) {
                            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }

                        LockScreenMediaCard(
                            title = title,
                            artist = artist,
                            thumbnailUrl = thumbArtUrl,
                            liked = liked,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            canSkipPrevious = canSkipPrevious,
                            canSkipNext = canSkipNext,
                            progressFraction = displayedFraction,
                            positionMs = effectivePositionMs,
                            durationMs = durationMs,
                            isScrubbing = isScrubbing,
                            liquidGlassEnabled = liquidGlassEnabled,
                            onScrubChange = { fraction ->
                                isScrubbing = true
                                scrubFraction = fraction
                            },
                            onScrubFinish = { fraction ->
                                isScrubbing = false
                                if (durationMs > 0L) {
                                    val target = (fraction * durationMs).toLong().coerceIn(0L, durationMs)
                                    positionMs = target
                                    playerConnection?.seekTo(target)
                                }
                            },
                            onToggleLike = { playerConnection?.toggleLike() },
                            onPrevious = {
                                if (playerConnection != null) {
                                    playerConnection.seekToPrevious()
                                }
                            },
                            onPlayPause = {
                                val pc = playerConnection ?: return@LockScreenMediaCard
                                if (isPlaying) {
                                    pc.pause()
                                } else {
                                    if (pc.player.playbackState == Player.STATE_ENDED) {
                                        pc.seekTo(0L)
                                    }
                                    if (pc.player.playbackState == Player.STATE_IDLE) {
                                        pc.player.prepare()
                                    }
                                    pc.play()
                                }
                            },
                            onNext = {
                                if (playerConnection != null) {
                                    playerConnection.seekToNext()
                                }
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .onGloballyPositioned {
                                    cardTop = with(density) { it.positionInParent().y.toDp() }
                                },
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 46.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (torchAvailable) {
                            QuickActionIconButton(
                                icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = "Flashlight",
                                active = torchOn,
                                liquidGlassEnabled = liquidGlassEnabled,
                                onClick = onToggleTorch,
                            )
                        } else {
                            Spacer(Modifier.size(QUICK_ACTION_SIZE))
                        }

                        QuickActionLogoButton(
                            contentDescription = "Open Wavyn Music",
                            liquidGlassEnabled = liquidGlassEnabled,
                            onClick = onOpenApp,
                        )
                    }
                }
            }
        }

        // 6. Home indicator pill signalling swipe-up to unlock
        HomeIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .graphicsLayer { translationY = lift.value * 0.4f },
        )
    }
}

@Composable
private fun LockScreenBackdrop(
    artworkUrl: String?,
    paletteColors: List<Color>,
    isPlaying: Boolean,
    performanceMode: Boolean,
) {
    val context = LocalContext.current
    if (!performanceMode) {
        Box(Modifier.fillMaxSize()) {
            FluidMeshPlayerBackground(
                thumbnailUrl = artworkUrl,
                colors = paletteColors,
                alpha = 0.92f,
                isActive = isPlaying,
            )
            // Extra darkening veil for rich dark lock-screen contrast
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060608)),
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                val blurEffect = remember {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        RenderEffect.createBlurEffect(
                            72f,
                            72f,
                            Shader.TileMode.CLAMP,
                        ).asComposeRenderEffect()
                    } else {
                        null
                    }
                }
                val request = remember(context, artworkUrl) {
                    ImageRequest.Builder(context)
                        .data(artworkUrl)
                        .size(200, 200)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = 0.55f
                            if (blurEffect != null) renderEffect = blurEffect
                        }
                        .then(
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                Modifier.blur(55.dp)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.5f to Color.Black.copy(alpha = 0.35f),
                            1f to Color.Black.copy(alpha = 0.72f),
                        ),
                    ),
            )
        }
    }
}

private fun Modifier.edgeFade(top: Float, bottom: Float): Modifier = drawWithContent {
    drawContent()
    val stops = Array(FADE_CURVE_STOPS + 1) { i ->
        val t = i / FADE_CURVE_STOPS.toFloat()
        t to Color.Black.copy(alpha = 1f - smootherStep(t))
    }
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = stops,
            startY = size.height * (1f - bottom),
            endY = size.height,
        ),
        blendMode = BlendMode.DstIn,
    )
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = stops,
            startY = size.height * top,
            endY = 0f,
        ),
        blendMode = BlendMode.DstIn,
    )
}

@Composable
private fun LockScreenClock(
    large: Boolean,
    liquidGlassEnabled: Boolean,
    paletteColors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            val delayMs = ((60 - now.second) * 1000L - now.nano / 1_000_000L + 50L).coerceAtLeast(200L)
            delay(delayMs)
        }
    }

    val locale = Locale.getDefault()
    val timeFormat = remember(locale) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm", locale)
    }
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
    }
    val family = MaterialTheme.typography.titleLarge.fontFamily

    if (large) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = now.format(dateFormat),
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.W700,
                    letterSpacing = 0.sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.35f),
                        offset = Offset(0f, 2f),
                        blurRadius = 10f,
                    ),
                ),
                color = Color.White.copy(alpha = 0.88f),
            )
            val timeStyle = TextStyle(
                fontFamily = family,
                fontSize = 98.sp,
                lineHeight = 98.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-2).sp,
                fontFeatureSettings = CLOCK_FEATURES,
                lineHeightStyle = LineHeightStyle(
                    LineHeightStyle.Alignment.Center,
                    LineHeightStyle.Trim.Both,
                ),
            )
            val timeText = now.format(timeFormat)
            if (liquidGlassEnabled) {
                GlassClockText(
                    text = timeText,
                    style = timeStyle,
                    tint = paletteColors.firstOrNull() ?: Color.White,
                    modifier = Modifier.padding(top = LARGE_CLOCK_GAP),
                )
            } else {
                Text(
                    text = timeText,
                    style = timeStyle.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.40f),
                            offset = Offset(0f, 4f),
                            blurRadius = 18f,
                        ),
                    ),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(top = LARGE_CLOCK_GAP),
                )
            }
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = now.format(timeFormat),
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (-0.2).sp,
                    fontFeatureSettings = CLOCK_FEATURES,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.35f),
                        offset = Offset(0f, 2f),
                        blurRadius = 8f,
                    ),
                ),
                color = Color.White.copy(alpha = 0.92f),
            )
            Spacer(Modifier.width(18.dp))
            Text(
                text = now.format(dateFormat),
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.W700,
                    letterSpacing = (-0.2).sp,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.30f),
                        offset = Offset(0f, 2f),
                        blurRadius = 8f,
                    ),
                ),
                color = Color.White.copy(alpha = 0.78f),
            )
        }
    }
}

/**
 * Liquid glass clock numerals styled for iOS 26-inspired frosted chrome:
 * glyph outlines rendered with a soft outer shadow, translucent frosted fill
 * softly tinted by the active artwork, and an inner specular catchlight rim.
 */
@Composable
private fun GlassClockText(
    text: String,
    style: TextStyle,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fontResolver = LocalFontFamilyResolver.current
    val typeface = remember(style.fontFamily, style.fontWeight, fontResolver) {
        fontResolver.resolve(style.fontFamily, style.fontWeight ?: FontWeight.Bold).value as? Typeface
    }

    val glyphs = remember(text, style, typeface, density) {
        val fontSizePx = with(density) { style.fontSize.toPx() }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = fontSizePx
            if (style.letterSpacing.isSp && style.fontSize.isSp) {
                letterSpacing = style.letterSpacing.value / style.fontSize.value
            }
            fontFeatureSettings = style.fontFeatureSettings
        }
        val outline = android.graphics.Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, outline)
        val ink = RectF()
        outline.computeBounds(ink, true)
        outline.offset(-ink.left, -ink.top)
        GlassGlyphs(
            path = outline.asComposePath(),
            size = IntSize(
                ceil(ink.width()).toInt().coerceAtLeast(1),
                ceil(ink.height()).toInt().coerceAtLeast(1),
            ),
        )
    }

    val shape = remember(glyphs) { GenericShape { _, _ -> addPath(glyphs.path) } }
    val sizeDp = with(density) { DpSize(glyphs.size.width.toDp(), glyphs.size.height.toDp()) }
    val shadowBlurEffect = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = with(density) { 10.dp.toPx() }
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL).asComposeRenderEffect()
        } else {
            null
        }
    }
    val innerRimBlurEffect = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = with(density) { 3.dp.toPx() }
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL).asComposeRenderEffect()
        } else {
            null
        }
    }
    val glassFillBrush = remember(tint) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.72f),
            0.48f to tint.copy(alpha = 0.34f).let { mixed ->
                Color(
                    red = (mixed.red * 0.35f + 0.65f).coerceIn(0f, 1f),
                    green = (mixed.green * 0.35f + 0.65f).coerceIn(0f, 1f),
                    blue = (mixed.blue * 0.35f + 0.65f).coerceIn(0f, 1f),
                    alpha = 0.50f,
                )
            },
            1f to Color.White.copy(alpha = 0.42f),
        )
    }
    val edgeHighlightBrush = remember {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.78f),
            0.5f to Color.White.copy(alpha = 0.16f),
            1f to Color.White.copy(alpha = 0.45f),
        )
    }

    Box(modifier.size(sizeDp)) {
        // Soft drop shadow behind glyphs
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = 3.dp.toPx()
                    if (shadowBlurEffect != null) renderEffect = shadowBlurEffect
                },
        ) {
            drawPath(glyphs.path, Color.Black.copy(alpha = 0.28f))
        }

        // Frosted liquid glass body
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .clip(shape),
        ) {
            drawPath(glyphs.path, brush = glassFillBrush)
        }

        // Inner specular edge catchlight clipped to glyph outlines
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape),
        ) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (innerRimBlurEffect != null) renderEffect = innerRimBlurEffect
                    },
            ) {
                drawPath(
                    glyphs.path,
                    brush = edgeHighlightBrush,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

private class GlassGlyphs(val path: Path, val size: IntSize)

@Composable
private fun LockScreenMediaCard(
    title: String,
    artist: String,
    thumbnailUrl: String?,
    liked: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    progressFraction: Float,
    positionMs: Long,
    durationMs: Long,
    isScrubbing: Boolean,
    liquidGlassEnabled: Boolean,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val family = MaterialTheme.typography.titleMedium.fontFamily

    val cardFill = remember(liquidGlassEnabled) {
        if (liquidGlassEnabled) {
            Color(0xFF1C1C1E).copy(alpha = 0.56f)
        } else {
            Color(0xFF141416).copy(alpha = 0.88f)
        }
    }
    val cardSheen = remember(liquidGlassEnabled) {
        Brush.verticalGradient(
            if (liquidGlassEnabled) {
                listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.03f),
                    Color.Black.copy(alpha = 0.16f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.04f),
                    Color.Transparent,
                )
            },
        )
    }
    val cardBorder = remember(liquidGlassEnabled) {
        Brush.verticalGradient(
            if (liquidGlassEnabled) {
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.16f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.08f),
                )
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = CardShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.65f),
            )
            .clip(CardShape)
            .background(cardFill, CardShape)
            .background(cardSheen, CardShape)
            .border(0.8.dp, cardBorder, CardShape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        // Track header: thumbnail, title/artist, like button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    val thumbRequest = remember(context, thumbnailUrl) {
                        ImageRequest.Builder(context)
                            .data(thumbnailUrl)
                            .crossfade(250)
                            .build()
                    }
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TextStyle(
                        fontFamily = family,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.W700,
                        letterSpacing = (-0.1).sp,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
                if (artist.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = artist,
                        style = TextStyle(
                            fontFamily = family,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.W500,
                        ),
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = Color.White),
                        onClick = onToggleLike,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (liked) "Remove from favorites" else "Add to favorites",
                    tint = if (liked) Color(0xFFFF453A) else Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Live scrubber
        LockScreenScrubber(
            progress = progressFraction,
            isScrubbing = isScrubbing,
            enabled = durationMs > 0L,
            onValueChange = onScrubChange,
            onValueChangeFinished = onScrubFinish,
        )

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = makeTimeString(positionMs).ifEmpty { "0:00" },
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W600,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White.copy(alpha = 0.60f),
            )
            val remaining = if (durationMs > 0L) (durationMs - positionMs).coerceAtLeast(0L) else 0L
            Text(
                text = if (durationMs > 0L) "-${makeTimeString(remaining)}" else "0:00",
                style = TextStyle(
                    fontFamily = family,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.W600,
                    fontFeatureSettings = "tnum",
                ),
                color = Color.White.copy(alpha = 0.60f),
            )
        }

        Spacer(Modifier.height(8.dp))

        // Transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                iconSize = 36.dp,
                enabled = canSkipPrevious,
                tint = if (canSkipPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                onClick = onPrevious,
            )

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = Color.White),
                        onClick = onPlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        color = Color.White,
                        strokeWidth = 2.8.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }

            TransportButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                iconSize = 36.dp,
                enabled = canSkipNext,
                tint = if (canSkipNext) Color.White else Color.White.copy(alpha = 0.35f),
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun TransportButton(
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun LockScreenScrubber(
    progress: Float,
    isScrubbing: Boolean,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
) {
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) 10.dp else 6.dp,
        animationSpec = tween(durationMillis = 160),
        label = "lockScrubHeight",
    )
    val activeAlpha by animateFloatAsState(
        targetValue = if (isScrubbing) 0.96f else 0.78f,
        animationSpec = tween(durationMillis = 160),
        label = "lockScrubAlpha",
    )
    var lastDragFraction by remember { mutableFloatStateOf(progress) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(fraction)
                    onValueChangeFinished(fraction)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        lastDragFraction = fraction
                        onValueChange(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        lastDragFraction = fraction
                        onValueChange(fraction)
                    },
                    onDragEnd = {
                        onValueChangeFinished(lastDragFraction)
                    },
                    onDragCancel = {
                        onValueChangeFinished(lastDragFraction)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                cornerRadius = radius,
                size = size,
            )
            val clamped = progress.coerceIn(0f, 1f)
            if (clamped > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = activeAlpha),
                    cornerRadius = radius,
                    size = Size(width = size.width * clamped, height = size.height),
                )
            }
        }
    }
}

@Composable
private fun QuickActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        active -> Color.White
        liquidGlassEnabled -> Color.Black.copy(alpha = 0.34f)
        else -> Color(0xFF1C1C1E).copy(alpha = 0.85f)
    }
    Box(
        modifier = Modifier
            .size(QUICK_ACTION_SIZE)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(
                width = GLASS_EDGE_WIDTH.coerceAtLeast(0.8.dp),
                color = Color.White.copy(alpha = if (active) 0f else 0.22f),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = if (active) Color.Black else Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) Color.Black else Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun QuickActionLogoButton(
    contentDescription: String,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (liquidGlassEnabled) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        Color(0xFF1C1C1E).copy(alpha = 0.85f)
    }
    Box(
        modifier = Modifier
            .size(QUICK_ACTION_SIZE)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(
                width = GLASS_EDGE_WIDTH.coerceAtLeast(0.8.dp),
                color = Color.White.copy(alpha = 0.22f),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.wavyn_logo_white),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun HomeIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(136.dp)
            .height(5.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.88f)),
    )
}
