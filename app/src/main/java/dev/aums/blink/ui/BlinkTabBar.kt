package dev.aums.blink.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Expanded floating tab-bar height; also used to reserve list clearance. */
internal val BlinkTabBarHeight: Dp = 64.dp

/** Minimum gap between the floating tab bar and the bottom of the screen. */
private val BlinkTabBarMinBottomGap: Dp = 20.dp

/** Inner inset of the sliding pill from the glass track, matching Moodiary. */
private val BlinkTabBarTrackInset: Dp = 4.dp

/**
 * Extra bottom clearance for scrollable tab content so its last item can
 * always scroll above the floating pill.
 */
internal fun blinkTabBarBottomInset(navBarBottom: Dp): Dp =
    maxOf(navBarBottom, BlinkTabBarMinBottomGap) + BlinkTabBarHeight + 20.dp

/** Bottom padding each tab's scroll container adds below its own last item. */
internal val LocalBlinkTabBarBottomInset = compositionLocalOf { 0.dp }

/** True only for the tab page currently selected. Gates BackHandlers and similar. */
internal val LocalBlinkTabActive = compositionLocalOf { true }

/**
 * Pure geometry helpers for the sliding selection pill, ported from
 * Moodiary's `_SlidingPillPainter`: a spring-driven pill stretches along its
 * travel direction and squashes vertically while moving, then settles flat.
 */
internal object SlidingPillMotion {
    const val MAX_STRETCH = 0.2f

    fun stretchFor(velocity: Float): Float =
        (abs(velocity) * 0.02f).coerceIn(0f, MAX_STRETCH)

    fun pillWidth(tabWidth: Float, trackWidth: Float, stretch: Float): Float =
        min(tabWidth * (1f + stretch), trackWidth)

    fun pillHeight(tabHeight: Float, stretch: Float): Float =
        tabHeight / (1f + stretch)
}

/**
 * Pure scroll-direction state for the tab bar: scrolling down expands it and
 * scrolling up shrinks it to compact, restoring expanded on tab switches.
 * Kept Android-free so the threshold behaviour is unit tested.
 */
internal class TabBarShrinkState(private val thresholdPx: Float) {
    var compact: Boolean = false
        private set

    private var accumulated = 0f

    /**
     * Feed a vertical scroll delta and return compact state. Positive = content
     * moving down (expand), negative = scrolling up (shrink).
     */
    fun onVerticalScroll(deltaPx: Float): Boolean {
        if (deltaPx == 0f) return compact
        accumulated = if (accumulated * deltaPx < 0f) deltaPx else accumulated + deltaPx
        if (!compact && accumulated <= -thresholdPx) {
            compact = true
            accumulated = 0f
        } else if (compact && accumulated >= thresholdPx) {
            compact = false
            accumulated = 0f
        }
        return compact
    }

    fun reset() {
        compact = false
        accumulated = 0f
    }
}

@Composable
internal fun BlinkTabBar(
    selected: BlinkTab,
    hazeState: HazeState,
    position: () -> Float,
    isScrollInProgress: () -> Boolean,
    compact: Boolean,
    onSelect: (BlinkTab) -> Unit,
    modifier: Modifier = Modifier,
    notificationTabs: Set<BlinkTab> = emptySet(),
) {
    val navBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val bottomGap = maxOf(navBarBottom, BlinkTabBarMinBottomGap)

    val barMotion = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f,
    )
    val sideMargin by animateDpAsState(
        targetValue = if (compact) 32.dp else 20.dp,
        animationSpec = barMotion,
        label = "tabBarSideMargin",
    )
    val barHeight by animateDpAsState(
        targetValue = if (compact) 52.dp else BlinkTabBarHeight,
        animationSpec = barMotion,
        label = "tabBarHeight",
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (compact) 6.dp else 10.dp,
        animationSpec = barMotion,
        label = "tabBarShadow",
    )
    val trackShape = RoundedCornerShape(50)
    val surfaceRaised = AmriGo.SurfaceRaised
    val primary = AmriGo.Primary
    val outline = AmriGo.Outline
    val outlineSubtle = AmriGo.OutlineSubtle
    val glassStyle = remember(surfaceRaised) {
        HazeBlurStyle {
            blurRadius(22.dp)
            noiseFactor(0.06f)
            backgroundColor(Color.Transparent)
            colorEffects(
                listOf(
                    HazeColorEffect.tint(surfaceRaised.copy(alpha = 0.72f)),
                ),
            )
            fallbackColorEffect(
                HazeColorEffect.tint(surfaceRaised.copy(alpha = 0.92f)),
            )
        }
    }
    val glassSheen = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.075f),
                Color.White.copy(alpha = 0.02f),
                Color.Transparent,
            ),
        )
    }
    val glassBorder = remember(outline, outlineSubtle) {
        Brush.linearGradient(
            colors = listOf(
                outline.copy(alpha = 0.90f),
                outlineSubtle.copy(alpha = 0.45f),
            ),
        )
    }

    // The pager supplies the glide during swipes and tab transitions; the
    // sliding pill follows it directly while a short spring adds the
    // stretch/squash travel effect.
    val pillPosition = remember { mutableFloatStateOf(position()) }
    val stretch = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        var lastPosition = position()
        var lastTimeNs = 0L
        snapshotFlow { position() to isScrollInProgress() }
            .distinctUntilChanged()
            .collectLatest { (target, scrolling) ->
                pillPosition.floatValue = target
                val nowNs = System.nanoTime()
                val velocity = if (lastTimeNs != 0L) {
                    val dtSeconds = (nowNs - lastTimeNs) / 1_000_000_000f
                    if (dtSeconds > 0f) (target - lastPosition) / dtSeconds else 0f
                } else {
                    0f
                }
                lastPosition = target
                lastTimeNs = nowNs
                if (scrolling) {
                    stretch.animateTo(
                        targetValue = SlidingPillMotion.stretchFor(velocity),
                        animationSpec = tween(60),
                    )
                } else {
                    stretch.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = 520f,
                        ),
                    )
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = sideMargin,
                end = sideMargin,
                bottom = bottomGap,
            )
            .height(barHeight),
    ) {
        // Frosted glass track: live backdrop blur through the capsule, a
        // restrained top sheen, and the hairline rim. The parent clip keeps
        // the blur and highlight inside the rounded shape while it resizes.
        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = shadowElevation,
                    shape = trackShape,
                    clip = false,
                )
                .clip(trackShape),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeBlur(
                        input = HazeInput.Sources(hazeState),
                        style = glassStyle,
                    ),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(glassSheen)
                    .border(width = 1.dp, brush = glassBorder, shape = trackShape),
            )
        }

        // Sliding pill indicator behind the tabs.
        Canvas(modifier = Modifier.matchParentSize()) {
            val tabCount = BlinkTab.entries.size
            if (tabCount == 0 || size.width <= 0f || size.height <= 0f) return@Canvas
            val inset = min(BlinkTabBarTrackInset.toPx(), size.minDimension / 2f)
            val contentWidth = size.width - inset * 2f
            val tabWidth = contentWidth / tabCount
            val tabHeight = size.height - inset * 2f
            val currentStretch = stretch.value
            val width = SlidingPillMotion.pillWidth(tabWidth, size.width, currentStretch)
            val height = SlidingPillMotion.pillHeight(tabHeight, currentStretch)
            val overhang = inset / 2f
            val rawLeft = pillPosition.floatValue * tabWidth - (width - tabWidth) / 2f
            val maxLeft = max(-overhang, contentWidth - width + overhang)
            val left = rawLeft.coerceIn(-overhang, maxLeft)
            drawRoundRect(
                color = primary.copy(alpha = 0.16f),
                topLeft = Offset(inset + left, (size.height - height) / 2f),
                size = Size(width, height),
                cornerRadius = CornerRadius(height / 2f, height / 2f),
            )
        }

        Row(
            modifier = Modifier
                .matchParentSize()
                .padding(BlinkTabBarTrackInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BlinkTab.entries.forEach { tab ->
                BlinkTabItem(
                    tab = tab,
                    selected = tab == selected,
                    compact = compact,
                    showDot = tab in notificationTabs,
                    onClick = { onSelect(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun BlinkTabItem(
    tab: BlinkTab,
    selected: Boolean,
    compact: Boolean,
    showDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pulse = remember { Animatable(1f) }

    val contentColor by animateColorAsState(
        targetValue = if (selected) AmriGo.Primary else AmriGo.OnSurfaceVariant,
        animationSpec = tween(220),
        label = "tabContent",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = 0.42f,
            stiffness = 420f,
        ),
        label = "tabIconScale",
    )
    val iconSize by animateDpAsState(
        targetValue = if (compact) 22.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "tabIconSize",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = {
                    scope.launch {
                        pulse.snapTo(0.86f)
                        pulse.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.36f,
                                stiffness = 500f,
                            ),
                        )
                    }
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier.size(iconSize),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.icon,
                    contentDescription = if (selected) null else tab.label,
                    tint = contentColor,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer {
                            val scale = iconScale * pulse.value
                            scaleX = scale
                            scaleY = scale
                            translationY = (scale - 1f) * -3.dp.toPx()
                        },
                )
                if (showDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 1.dp, y = (-1).dp)
                            .size(8.dp)
                            .background(AmriGo.Pending, CircleShape)
                            .semantics { contentDescription = "New updates" },
                    )
                }
            }
            Text(
                text = tab.label,
                style = AmriGoType.Chip.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
