/*
 * The bar's structure and its inline/expanded behaviour are adapted faithfully
 * from BitChord's GlassNavBar.kt / EchoMusicApp/Echo-Music's AppFloatingNavBar +
 * FloatingMiniPlayer (GPL-3.0), over the FloatingTabBar vendored in
 * [iad1tya.echo.music.ui.component.bitchord.floatingtabbar].
 * Wavyn's tabs, MediaMetadata model, transport callbacks and Coil3 artwork are
 * wired through it directly.
 */
@file:OptIn(ExperimentalSharedTransitionApi::class)

package iad1tya.echo.music.ui.component.bitchord

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import iad1tya.echo.music.R
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.ui.component.bitchord.floatingtabbar.FloatingTabBar
import iad1tya.echo.music.ui.component.bitchord.floatingtabbar.FloatingTabBarDefaults
import iad1tya.echo.music.ui.component.bitchord.floatingtabbar.FloatingTabBarScrollConnection

/** Tab descriptor for [WavynGlassNavBar]. */
@Immutable
data class GlassNavTab(
    val label: String,
    val icon: ImageVector,
    val route: String,
)

/**
 * The liquid glass navigation bar: the iOS 26 shape where the now playing
 * controls and the tabs are one component rather than two stacked bars.
 *
 * Expanded, it is a full width now playing pill sitting over the tab pill
 * (`8.dp` spacing), with the standalone tab (Search) as the pill's last tab.
 * Scrolling down collapses it inline — the tabs fold down to just the selected
 * one, the now playing controls narrow into the gap between it and Search, and
 * the whole thing becomes a single row the width of the screen. Scrolling back
 * up expands it. The fold is driven by [scrollConnection].
 *
 * Every surface samples [LocalAppBackdrop] through [Modifier.liquidGlass].
 */
@Composable
fun WavynGlassNavBar(
    tabs: List<GlassNavTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollConnection: FloatingTabBarScrollConnection,
    mediaMetadata: MediaMetadata?,
    isPlaying: Boolean,
    isLoading: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    onActiveTabTap: () -> Unit = {},
) {
    // Held so the glass factory lambda stays stable across recompositions.
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val contentColor = glassContentColor()
    val selectedColor = contentColor
    val unselectedColor = contentColor.copy(alpha = 0.65f)
    val haptics = LocalHapticFeedback.current

    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    val currentOnActiveTabTap by rememberUpdatedState(onActiveTabTap)

    // Search is the standalone circle when collapsed and the last tab of the
    // expanded pill. Pass tabs with Search last for exact BitChord ordering;
    // falls back to last tab in the list.
    val standaloneIndex = tabs.lastIndex

    // A factory, not a value — each of the three glass surfaces gets its own
    // modifier instance and shape-outline cache.
    val glassSurface: @Composable () -> Modifier = { Modifier.liquidGlass(shape = pillShape) }

    FloatingTabBar(
        selectedTabKey = selectedIndex,
        scrollConnection = scrollConnection,
        modifier = modifier
            .widthIn(max = MAX_NAV_BAR_WIDTH)
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth(),
        tabBarContentModifier = glassSurface,
        inlineAccessory = mediaMetadata?.let { current ->
            { accessoryModifier, _ ->
                GlassNowPlaying(
                    mediaMetadata = current,
                    isInline = true,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    contentColor = contentColor,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    modifier = accessoryModifier.then(glassSurface()),
                )
            }
        },
        expandedAccessory = mediaMetadata?.let { current ->
            { accessoryModifier, _ ->
                GlassNowPlaying(
                    mediaMetadata = current,
                    isInline = false,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    contentColor = contentColor,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    modifier = accessoryModifier
                        .fillMaxWidth()
                        .then(glassSurface()),
                )
            }
        },
        colors = FloatingTabBarDefaults.colors(
            backgroundColor = Color.Transparent,
            accessoryBackgroundColor = Color.Transparent,
            indicatorColor = glassIndicatorColor(),
        ),
        // Flat, because the glass backdrop pass already renders Shadow.Default.
        elevations = FloatingTabBarDefaults.elevations(
            inlineElevation = 0.dp,
            expandedElevation = 0.dp,
        ),
        sizes = FloatingTabBarDefaults.sizes(
            tabBarContentPadding = PaddingValues(PILL_INSET),
            tabExpandedContentPadding = PaddingValues(vertical = TAB_VERTICAL_PADDING),
            componentSpacing = EXPANDED_ACCESSORY_SPACING,
            inlineComponentSpacing = INLINE_SPACING,
            inlineBarPadding = PaddingValues(
                start = INLINE_GUTTER - NAV_BAR_GUTTER,
                end = INLINE_GUTTER - NAV_BAR_GUTTER,
                bottom = INLINE_LIFT,
            ),
        ),
        contentKey = remember(selectedIndex, tabs, contentColor) {
            listOf(selectedIndex, tabs, contentColor)
        },
        mergeStandaloneWhenExpanded = false,
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selectedIndex
            val tint = if (isSelected) selectedColor else unselectedColor
            val onClick = {
                if (isSelected) {
                    currentOnActiveTabTap()
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                currentOnTabSelected(index)
            }
            val icon = @Composable {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = tint,
                    modifier = Modifier.size(TAB_ICON_SIZE),
                )
            }
            val title = @Composable {
                Text(
                    text = tab.label,
                    style = tabLabelStyle(),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = TAB_ICON_LABEL_GAP),
                )
            }
            if (index == standaloneIndex) {
                standaloneTab(key = index, icon = icon, onClick = onClick, title = title)
            } else {
                tab(key = index, icon = icon, title = title, onClick = onClick)
            }
        }
    }
}

/**
 * The now playing controls docked into [WavynGlassNavBar] as its accessory.
 *
 * Two densities of the same row so the shared element carrying it between the
 * bar's inline and expanded states has one thing to interpolate: [isInline]
 * drops the skip button and draws the play button smaller.
 */
@Composable
private fun GlassNowPlaying(
    mediaMetadata: MediaMetadata,
    isInline: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    contentColor: Color,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val pressSource = remember { MutableInteractionSource() }
    val isPressed by pressSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 1.04f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "accessoryPressScale",
    )

    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val expandThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnExpand by rememberUpdatedState(onExpand)

    val titleStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = ACCESSORY_TITLE_SIZE,
        fontWeight = ACCESSORY_TITLE_WEIGHT,
        letterSpacing = ACCESSORY_TITLE_TRACKING,
    )
    val artistStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = ACCESSORY_ARTIST_SIZE,
        letterSpacing = ACCESSORY_ARTIST_TRACKING,
    )
    val glyphSlot = if (isInline) 32.dp else 40.dp
    val glyphSize = if (isInline) 24.dp else EXPANDED_GLYPH_SIZE
    val artistText = remember(mediaMetadata.artists) {
        mediaMetadata.artists.joinToString { it.name }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pointerInput(Unit) {
                var totalHorizontal = 0f
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        totalHorizontal = 0f
                        triggered = false
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        totalHorizontal += dragAmount
                        if (!triggered && totalHorizontal <= -swipeThresholdPx) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnNext()
                        } else if (!triggered && totalHorizontal >= swipeThresholdPx) {
                            triggered = true
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnPrevious()
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                var totalVertical = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalVertical = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        totalVertical += dragAmount
                        if (!triggered && totalVertical <= -expandThresholdPx) {
                            triggered = true
                            currentOnExpand()
                        }
                    },
                )
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(modifier)
            .clickable(
                interactionSource = pressSource,
                indication = null,
                onClick = onExpand,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = if (isInline) 8.dp else 12.dp,
                    top = 4.dp,
                    bottom = 4.dp,
                ),
        ) {
            Box(
                modifier = Modifier
                    .size(ACCESSORY_ART_SIZE)
                    .clip(RoundedCornerShape(ACCESSORY_ART_CORNER))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                AsyncImage(
                    model = mediaMetadata.thumbnailUrl,
                    contentDescription = mediaMetadata.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Spacer(Modifier.width(if (isInline) 8.dp else 9.dp))
            Column(Modifier.weight(1f)) {
                val secondary = contentColor.copy(alpha = 0.7f)
                FadingLine(
                    text = mediaMetadata.title,
                    style = titleStyle,
                    color = contentColor,
                )
                FadingLine(
                    text = artistText,
                    style = artistStyle,
                    color = secondary,
                )
            }
            if (isLoading) {
                Box(Modifier.size(glyphSlot), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(if (isInline) 18.dp else 20.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                    modifier = Modifier.size(glyphSlot),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else stringResource(R.string.play),
                        tint = contentColor,
                        modifier = Modifier.size(glyphSize),
                    )
                }
            }
            if (!isInline) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    modifier = Modifier.size(glyphSlot),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_player_next),
                        contentDescription = "Next",
                        tint = contentColor,
                        modifier = Modifier
                            .size(NEXT_GLYPH_SIZE)
                            .graphicsLayer { scaleY = 0.85f },
                    )
                }
            }
        }
    }
}

/** Single-line text that fades out cleanly at its trailing edge when overflowing. */
@Composable
private fun FadingLine(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var overflows by remember(text) { mutableStateOf(false) }
    val fadeWidthPx by rememberUpdatedState(with(LocalDensity.current) { 18.dp.toPx() })
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result -> overflows = result.hasVisualOverflow },
        modifier = modifier
            .then(
                if (overflows) {
                    Modifier
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val startX = (size.width - fadeWidthPx).coerceAtLeast(0f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Black,
                                    1f to Color.Transparent,
                                    startX = startX,
                                    endX = size.width,
                                ),
                                topLeft = Offset(startX, 0f),
                                size = Size(fadeWidthPx, size.height),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                } else {
                    Modifier
                },
            ),
    )
}

/** Shared layout constants copied verbatim from BitChord's FloatingBottomBar / GlassNavBar. */
private val PILL_INSET = 4.dp
private val MAX_NAV_BAR_WIDTH = 520.dp
private val NAV_BAR_GUTTER = 19.dp
private val NAV_BAR_LIFT = 6.dp
private val EXPANDED_ACCESSORY_SPACING = 8.dp
private val TAB_VERTICAL_PADDING = 6.5.dp
private val TAB_ICON_LABEL_GAP = 1.dp
private val TAB_ICON_SIZE = 28.dp

@Composable
private fun tabLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp)

/** The collapsed row's margin at either side of the screen, and its items' spacing. */
private val INLINE_GUTTER = 28.dp
private val INLINE_SPACING = 14.dp

/**
 * Half the difference between the expanded tab row (62dp) and the collapsed one
 * (48dp), so the one folds onto the other's centre line.
 */
private val INLINE_LIFT = 7.dp

/** The accessory's type, measured off Apple's, collapsed and expanded alike. */
private val ACCESSORY_TITLE_SIZE = 13.sp
private val ACCESSORY_TITLE_WEIGHT = FontWeight.W700
private val ACCESSORY_TITLE_TRACKING = 0.15.sp
private val ACCESSORY_ARTIST_SIZE = 12.sp
private val ACCESSORY_ARTIST_TRACKING = 0.35.sp

/** The accessory's artwork, about Apple's 30pt at both densities, and its corner. */
private val ACCESSORY_ART_SIZE = 30.4.dp
private val ACCESSORY_ART_CORNER = 5.7.dp

/** The expanded play glyph and next glyph sizes matching BitChord's GlassNavBar. */
private val EXPANDED_GLYPH_SIZE = 29.dp
private val NEXT_GLYPH_SIZE = 25.dp
