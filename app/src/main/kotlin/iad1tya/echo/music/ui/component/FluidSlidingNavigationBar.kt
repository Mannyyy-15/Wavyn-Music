package iad1tya.echo.music.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import iad1tya.echo.music.multiplatform.PlatformMode
import iad1tya.echo.music.multiplatform.rememberPlatformCapabilities
import iad1tya.echo.music.ui.icons.BitChordIcons
import iad1tya.echo.music.ui.screens.Screens
import iad1tya.echo.music.ui.theme.SfProDisplay
import kotlin.math.abs
import kotlin.math.roundToInt

private const val STRETCH = 0.16f
private const val SQUASH = 0.5f

private val PILL_INSET = 4.dp
private val SLIM_PILL_INSET = 3.5.dp
private val TAB_GAP = 6.dp
private val TAB_VERTICAL_PADDING = 6.dp
private val SLIM_TAB_VERTICAL_PADDING = 4.5.dp
private val TAB_ICON_LABEL_GAP = 1.5.dp
private val SLIM_TAB_ICON_LABEL_GAP = 1.dp
private val TAB_ICON_SIZE = 23.dp
private val SLIM_TAB_ICON_SIZE = 21.dp
private val NAV_BAR_LIFT = 6.dp
private val SLIM_NAV_BAR_LIFT = 4.dp

// TV/large-screen readiness: keep phone visuals intact, but make remote/D-pad targets easier to hit.
private val TV_PILL_INSET = 5.dp
private val TV_TAB_GAP = 8.dp
private val TV_TAB_VERTICAL_PADDING = 10.dp
private val TV_TAB_ICON_LABEL_GAP = 3.dp
private val TV_TAB_ICON_SIZE = 28.dp
private val TV_NAV_BAR_LIFT = 10.dp
private val TV_MIN_TAB_HEIGHT = 56.dp

private val TABLET_TAB_VERTICAL_PADDING = 8.dp
private val TABLET_TAB_ICON_SIZE = 24.dp

/**
 * BitChord-inspired iOS Liquid Glass floating pill navigation bar.
 *
 * Uses a translucent frosted pill shell with a 0.5dp specular rim highlight, a travelling
 * selection pill driven by [GlassPillSpring] with liquid stretch/squash lag deformation,
 * horizontal drag scrubbing across tabs with haptic ticks, and crisp light/dark contrast.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FluidSlidingNavigationBar(
    modifier: Modifier = Modifier,
    items: List<Screens>,
    currentRoute: String,
    pureBlack: Boolean,
    slim: Boolean = false,
    bottomInsetDp: Dp = 0.dp,
    activeAccentColor: Color? = null,
    isSelected: ((Screens) -> Boolean)? = null,
    onTabSelected: (Screens) -> Unit,
    onTabLongClick: ((Screens) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val selectedIndex = items.indexOfFirst {
        isSelected?.invoke(it) ?: (it.route == currentRoute)
    }.coerceAtLeast(0)

    val platform = rememberPlatformCapabilities()
    val isTv = platform.mode == PlatformMode.TV
    val isTablet = platform.mode == PlatformMode.TABLET
    val isDark = pureBlack || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val activeTint = remember(isDark) {
        if (isDark) Color.White else Color.Black
    }
    val inactiveTint = remember(isDark) {
        // Slightly stronger inactive contrast on TV for 10-foot readability.
        val alpha = if (isTv) 0.72f else 0.62f
        if (isDark) Color.White.copy(alpha = alpha) else Color.Black.copy(alpha = if (isTv) 0.66f else 0.56f)
    }
    val indicatorFill = remember(isDark, activeAccentColor, isTv) {
        if (activeAccentColor != null) {
            activeAccentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
        } else {
            if (isDark) Color.White.copy(alpha = if (isTv) 0.18f else 0.14f)
            else Color.Black.copy(alpha = if (isTv) 0.10f else 0.08f)
        }
    }
    val indicatorBorderColor = remember(isDark, isTv) {
        if (isDark) Color.White.copy(alpha = if (isTv) 0.24f else 0.18f)
        else Color.Black.copy(alpha = if (isTv) 0.10f else 0.06f)
    }

    val pillInset = when {
        isTv -> TV_PILL_INSET
        slim -> SLIM_PILL_INSET
        else -> PILL_INSET
    }
    val tabGap = when {
        isTv -> TV_TAB_GAP
        else -> TAB_GAP
    }
    val verticalPadding = when {
        isTv -> TV_TAB_VERTICAL_PADDING
        isTablet -> TABLET_TAB_VERTICAL_PADDING
        slim -> SLIM_TAB_VERTICAL_PADDING
        else -> TAB_VERTICAL_PADDING
    }
    val iconSize = when {
        isTv -> TV_TAB_ICON_SIZE
        isTablet -> TABLET_TAB_ICON_SIZE
        slim -> SLIM_TAB_ICON_SIZE
        else -> TAB_ICON_SIZE
    }
    val iconLabelGap = when {
        isTv -> TV_TAB_ICON_LABEL_GAP
        slim -> SLIM_TAB_ICON_LABEL_GAP
        else -> TAB_ICON_LABEL_GAP
    }
    val barLift = when {
        isTv -> TV_NAV_BAR_LIFT
        slim -> SLIM_NAV_BAR_LIFT
        else -> NAV_BAR_LIFT
    }
    val minTabHeight = if (isTv) TV_MIN_TAB_HEIGHT else 0.dp
    val barHorizontalPadding = if (isTv) (NAV_BAR_GUTTER + 8.dp) else NAV_BAR_GUTTER

    var dragOffset by remember { mutableFloatStateOf(0f) }
    var lastHapticTab by remember { mutableIntStateOf(selectedIndex) }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }

    val gapPx = with(density) { tabGap.toPx() }
    val tabCount = items.size
    val tabWidthPx = if (rowSize.width > 0) {
        (rowSize.width - gapPx * (tabCount - 1)) / tabCount
    } else {
        0f
    }
    val tabStepPx = if (rowSize.width > 0) {
        (rowSize.width + gapPx) / tabCount
    } else {
        0f
    }

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentTabStepPx by rememberUpdatedState(tabStepPx)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val currentItems by rememberUpdatedState(items)
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    val pillTargetPx = if (tabStepPx > 0f) {
        selectedIndex * tabStepPx + dragOffset
    } else {
        0f
    }

    val animatedPillOffset by animateFloatAsState(
        targetValue = pillTargetPx,
        animationSpec = GlassPillSpring,
        label = "liquidGlassPillOffset",
    )

    LaunchedEffect(selectedIndex) {
        dragOffset = 0f
        lastHapticTab = selectedIndex
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Floating iOS Liquid Glass pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = barHorizontalPadding)
                .padding(bottom = bottomInsetDp + barLift)
                .liquidGlassSurface(shape = CircleShape, isDark = isDark)
                // Absorb taps on the pill rim/padding so touches never pass through to the player behind.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(all = pillInset),
        ) {
            if (tabWidthPx > 0f && rowSize.height > 0) {
                Box(
                    modifier = Modifier
                        .width(with(density) { tabWidthPx.toDp() })
                        .height(with(density) { rowSize.height.toDp() })
                        .graphicsLayer {
                            val lag = if (tabStepPx > 0f) {
                                (abs(pillTargetPx - animatedPillOffset) / tabStepPx).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            translationX = if (isRtl) -animatedPillOffset else animatedPillOffset
                            scaleX = 1f + lag * STRETCH
                            scaleY = 1f - lag * STRETCH * SQUASH
                        }
                        .clip(CircleShape)
                        .background(indicatorFill, CircleShape)
                        .border(width = GLASS_EDGE_WIDTH, color = indicatorBorderColor, shape = CircleShape),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .onSizeChanged { rowSize = it }
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        var dragStartIndex = currentSelectedIndex
                        var direction = 1f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                dragStartIndex = currentSelectedIndex
                                direction = if (currentIsRtl) -1f else 1f
                                lastHapticTab = currentSelectedIndex
                            },
                            onDragCancel = {
                                dragOffset = 0f
                            },
                            onDragEnd = {
                                val step = currentTabStepPx
                                val list = currentItems
                                if (step > 0f && list.isNotEmpty()) {
                                    val absoluteIndexFloat = (dragStartIndex + totalDrag / step)
                                        .coerceIn(0f, list.lastIndex.toFloat())
                                    val newIndex = absoluteIndexFloat.roundToInt()
                                    if (newIndex != currentSelectedIndex) {
                                        currentOnTabSelected(list[newIndex])
                                    }
                                }
                                dragOffset = 0f
                            },
                            onHorizontalDrag = { _, delta ->
                                val step = currentTabStepPx
                                val list = currentItems
                                if (step <= 0f || list.isEmpty()) return@detectHorizontalDragGestures
                                totalDrag += delta * direction
                                val absoluteIndexFloat = (dragStartIndex + totalDrag / step)
                                    .coerceIn(0f, list.lastIndex.toFloat())
                                dragOffset = absoluteIndexFloat * step - currentSelectedIndex * step

                                val approxTab = absoluteIndexFloat.roundToInt()
                                if (approxTab != lastHapticTab) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    lastHapticTab = approxTab
                                }
                            },
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(tabGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val tabSelected = index == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (tabSelected) 1.08f else 1f,
                        animationSpec = GlassPillSpring,
                        label = "liquidGlassTabScale_$index",
                    )
                    val tint by animateColorAsState(
                        targetValue = if (tabSelected) activeTint else inactiveTint,
                        animationSpec = tween(durationMillis = 200),
                        label = "liquidGlassTabTint_$index",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(if (minTabHeight > 0.dp) Modifier.heightIn(min = minTabHeight) else Modifier)
                            .clip(CircleShape)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (!tabSelected) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onTabSelected(item)
                                },
                                onLongClick = onTabLongClick?.let { callback ->
                                    {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        callback(item)
                                    }
                                },
                            )
                            .padding(vertical = verticalPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val icon = when (item) {
                            Screens.Home -> BitChordIcons.Home
                            Screens.Search -> BitChordIcons.TabSearch
                            Screens.Library -> BitChordIcons.TabLibrary
                            Screens.Party -> BitChordIcons.Queue
                            Screens.Settings -> BitChordIcons.Performance
                            else -> null
                        }
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(id = item.titleId),
                                tint = tint,
                                modifier = Modifier
                                    .size(iconSize)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                        } else {
                            Icon(
                                painter = painterResource(
                                    id = if (tabSelected) item.iconIdActive else item.iconIdInactive
                                ),
                                contentDescription = stringResource(id = item.titleId),
                                tint = tint,
                                modifier = Modifier
                                    .size(iconSize)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                        }
                        Spacer(modifier = Modifier.height(iconLabelGap))
                        Text(
                            text = stringResource(id = item.titleId),
                            color = tint,
                            fontFamily = SfProDisplay,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 0.5.sp,
                            fontWeight = if (tabSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
