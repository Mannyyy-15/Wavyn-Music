package iad1tya.echo.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import iad1tya.echo.music.R
import iad1tya.echo.music.bestpart.BestPartPill
import iad1tya.echo.music.lyrics.parseAnyLyrics
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.ui.icons.BitChordIcons
import iad1tya.echo.music.utils.makeTimeString

private val BC_GUTTER = 28.dp
private val BC_MAX_WIDTH = 560.dp

/**
 * Full-bleed BitChord-style portrait Now Playing player WITHOUT the volume bar.
 *
 * Matches BitChord's signature visual hierarchy:
 * - Edge-to-edge full-bleed album artwork fading seamlessly into the dark artwork backdrop
 * - Subtle top drag handle + playback origin caption
 * - Best Part pill centered right above the title row
 * - Bold 20sp title, muted artist, naked `...` more button (keeps Wavyn's existing PlayerMenu)
 * - Live single-line synced lyric preview right above the scrubber
 * - Flat capsule progress bar (7dp idle, 12dp dragging, zero thumb knob)
 * - Bare large transport controls (`ic_player_previous/play/pause/next`, no white circle)
 * - Clean bottom icon row: `LyricsQuote` | `AirPlay` (Audio Output) | `Queue` + output label
 */
@Composable
fun BitChordNowPlayingPlayer(
    mediaMetadata: MediaMetadata,
    isPlaying: Boolean,
    playbackState: Int,
    positionMs: Long,
    durationMs: Long,
    sliderPositionMs: Long?,
    shuffleModeEnabled: Boolean,
    repeatMode: Int,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    showInlineLyrics: Boolean,
    rawLyrics: String?,
    accentBackdropColor: Color,
    isLiked: Boolean,
    queueExpanded: Boolean,
    outputDeviceLabel: String,
    originLabel: String,
    onSliderChange: (Long) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onToggleQueue: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onOpenLyricsMenu: () -> Unit,
    lyricsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val effectivePos = sliderPositionMs ?: positionMs
    val safeDuration = if (durationMs == C.TIME_UNSET || durationMs < 0L) 0L else durationMs
    val bottomInset = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()

    // Parse current lyric line for the live single-line preview above the scrubber
    val parsedLines = remember(rawLyrics) {
        if (rawLyrics.isNullOrBlank()) emptyList()
        else runCatching { parseAnyLyrics(rawLyrics) }.getOrDefault(emptyList())
    }
    val currentLyricLine = remember(parsedLines, effectivePos / 250L) {
        if (parsedLines.isEmpty()) null
        else {
            val idx = parsedLines.indexOfLast { it.time <= effectivePos }
            val line = if (idx >= 0) parsedLines[idx].text.trim() else parsedLines.firstOrNull()?.text?.trim()
            line?.takeIf { it.isNotEmpty() && !it.startsWith("[") }
        }
    }

    // Smooth artwork scale shrink when paused (BitChord signature feel)
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "bcArtScale",
    )

    val fadeColor = if (accentBackdropColor == Color.Transparent) Color(0xFF1A1A1D) else accentBackdropColor

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(fadeColor),
    ) {
        // FULL-BLEED ARTWORK WITH SEAMLESS VERTICAL DISSOLVE INTO BACKDROP
        if (!showInlineLyrics) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val heroHeight = maxHeight * 0.62f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight)
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Black,
                                    0.54f to Color.Black,
                                    0.78f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    AsyncImage(
                        model = mediaMetadata.thumbnailUrl,
                        contentDescription = mediaMetadata.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Soft dark gradient underneath the artwork so white text & controls pop crisply
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.42f),
                                0.14f to Color.Transparent,
                                0.42f to Color.Transparent,
                                0.62f to fadeColor.copy(alpha = 0.85f),
                                0.80f to Color.Black.copy(alpha = 0.55f),
                                1.0f to Color.Black.copy(alpha = 0.72f),
                            ),
                        ),
                )
            }
        } else {
            // Subtle artwork-tinted dark backdrop behind BitChord synced lyrics
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to fadeColor.copy(alpha = 0.88f),
                            0.5f to fadeColor.copy(alpha = 0.72f),
                            1.0f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
            )
        }

        // FOREGROUND PLAYER COLUMN
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = BC_MAX_WIDTH)
                .align(Alignment.Center)
                .padding(top = topInset, bottom = bottomInset)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
        ) {
            // 1. TOP DRAG HANDLE & ORIGIN CAPTION
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.62f)),
                )
                if (!showInlineLyrics && originLabel.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = originLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (showInlineLyrics) {
                // Compact BitChord lyrics header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BC_GUTTER, vertical = 10.dp),
                ) {
                    AsyncImage(
                        model = mediaMetadata.thumbnailUrl,
                        contentDescription = mediaMetadata.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleLyrics() },
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mediaMetadata.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            text = mediaMetadata.artists.joinToString { it.name },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onOpenLyricsMenu() },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Lyrics options",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                // Expanded synced lyrics area with smooth BitChord top/bottom edge fade
                // (reuses Wavyn's existing Lyrics.kt: word/syllable sync, translate, romanize, offset)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.06f to Color.Black,
                                    0.92f to Color.Black,
                                    1.0f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    lyricsContent()
                }
            } else {
                // Push controls neatly into the lower half below the full-bleed sleeve
                Spacer(Modifier.weight(1f))

                // 2. BEST PART PILL (centered above title, only shows for real heatmap/lyrics)
                BestPartPill(
                    mediaMetadata = mediaMetadata,
                    currentPositionMs = { positionMs },
                    onSeek = onSeekTo,
                    containerColor = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                    modifier = Modifier.padding(bottom = 14.dp),
                )

                // 3. TITLE + ARTIST + NAKED `...` MORE BUTTON (NO WHITE DISCS!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BC_GUTTER),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mediaMetadata.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = mediaMetadata.artists.joinToString { it.name },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    // Optional subtle star like button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLike()
                            },
                    ) {
                        Icon(
                            imageVector = if (isLiked) BitChordIcons.StarFilled else BitChordIcons.Star,
                            contentDescription = "Like",
                            tint = Color.White.copy(alpha = if (isLiked) 1f else 0.72f),
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    // Naked `...` button opening Wavyn's exact existing PlayerMenu dropdown
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenMoreMenu()
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 4. LIVE SINGLE-LINE LYRIC PREVIEW (tap to open full synced lyrics)
                AnimatedContent(
                    targetState = currentLyricLine,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "bcLyricPreview",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .padding(horizontal = BC_GUTTER)
                        .clickable { onToggleLyrics() },
                ) { line ->
                    if (!line.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "  ›",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 17.sp),
                                color = Color.White.copy(alpha = 0.45f),
                            )
                        }
                    } else {
                        Spacer(Modifier.height(1.dp))
                    }
                }

                Spacer(Modifier.height(10.dp))
            }

            // 5. BITCHORD FLAT CAPSULE PROGRESS BAR (7dp idle, 12dp drag, NO thumb knob)
            BitChordCapsuleScrubber(
                positionMs = effectivePos,
                durationMs = safeDuration,
                onSeekChange = onSliderChange,
                onSeekFinished = onSliderChangeFinished,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BC_GUTTER),
            )

            // Time labels tucked cleanly under the capsule bar
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BC_GUTTER),
            ) {
                Text(
                    text = makeTimeString(effectivePos),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.60f),
                )
                val remaining = (safeDuration - effectivePos).coerceAtLeast(0L)
                Text(
                    text = if (safeDuration > 0L) "-${makeTimeString(remaining)}" else "0:00",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.60f),
                )
            }

            // Balanced vertical breathing room replacing the removed volume bar
            Spacer(Modifier.height(28.dp))

            // 6. BARE LARGE TRANSPORT CONTROLS (NO GIANT WHITE CIRCLE!)
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BC_GUTTER),
            ) {
                TransportGlyphButton(
                    drawableRes = R.drawable.ic_player_previous,
                    contentDescription = "Previous",
                    enabled = canSkipPrevious,
                    width = 50.dp,
                    height = 42.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                )

                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed) 0.86f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "bcPlayScale",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayPause()
                            },
                        )
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        },
                ) {
                    if (playbackState == Player.STATE_BUFFERING) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(38.dp),
                        )
                    } else {
                        Image(
                            painter = painterResource(
                                when {
                                    playbackState == Player.STATE_ENDED -> R.drawable.replay
                                    isPlaying -> R.drawable.ic_player_pause
                                    else -> R.drawable.ic_player_play
                                },
                            ),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(66.dp),
                        )
                    }
                }

                TransportGlyphButton(
                    drawableRes = R.drawable.ic_player_next,
                    contentDescription = "Next",
                    enabled = canSkipNext,
                    width = 50.dp,
                    height = 42.dp,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                )
            }

            Spacer(Modifier.height(34.dp))

            // 7. CLEAN BITCHORD BOTTOM ICON ROW (LyricsQuote | AirPlay Output | Queue)
            Row(
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BC_GUTTER),
            ) {
                BottomPlayerGlyph(
                    active = showInlineLyrics,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleLyrics()
                    },
                ) { tint ->
                    Icon(
                        imageVector = BitChordIcons.LyricsQuote,
                        contentDescription = "Lyrics",
                        tint = tint,
                        modifier = Modifier.size(25.dp),
                    )
                }

                BottomPlayerGlyph(
                    active = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAudioOutput()
                    },
                ) { tint ->
                    Icon(
                        imageVector = BitChordIcons.AirPlay,
                        contentDescription = "Audio output",
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                }

                BottomPlayerGlyph(
                    active = queueExpanded,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleQueue()
                    },
                ) { tint ->
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = BitChordIcons.Queue,
                            contentDescription = "Queue",
                            tint = tint,
                            modifier = Modifier.size(25.dp),
                        )
                        if (repeatMode != Player.REPEAT_MODE_OFF || shuffleModeEnabled) {
                            Icon(
                                imageVector = when {
                                    repeatMode == Player.REPEAT_MODE_ONE -> BitChordIcons.QueueRepeatOne
                                    repeatMode == Player.REPEAT_MODE_ALL -> BitChordIcons.QueueRepeat
                                    else -> BitChordIcons.QueueShuffle
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(12.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 8. OUTPUT DEVICE CAPTION ("This phone")
            Text(
                text = outputDeviceLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onOpenAudioOutput() },
            )

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun TransportGlyphButton(
    drawableRes: Int,
    contentDescription: String,
    enabled: Boolean,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "bcTransportScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.35f
            },
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(width = width, height = height),
        )
    }
}

@Composable
private fun BottomPlayerGlyph(
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        content(if (active) Color.White else Color.White.copy(alpha = 0.72f))
    }
}

@Composable
private fun BitChordCapsuleScrubber(
    positionMs: Long,
    durationMs: Long,
    onSeekChange: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val fraction = if (dragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val barHeight by animateDpAsState(
        targetValue = if (dragging) 12.dp else 7.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "bcScrubberHeight",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(34.dp)
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekChange((f * durationMs).toLong())
                    onSeekFinished()
                }
            }
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekChange((dragFraction * durationMs).toLong())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekChange((dragFraction * durationMs).toLong())
                    },
                    onDragEnd = {
                        dragging = false
                        onSeekFinished()
                    },
                    onDragCancel = {
                        dragging = false
                        onSeekFinished()
                    },
                )
            },
    ) {
        // Inactive track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.26f)),
        ) {
            // Active filled capsule
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
            )
        }
    }
}
