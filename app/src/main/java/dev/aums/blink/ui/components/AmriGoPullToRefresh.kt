package dev.aums.blink.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import dev.aums.blink.ui.theme.AmriGo
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Pull-to-refresh container using the Material 3 expressive morphing-shape
 * loading indicator instead of the default circular arrow.
 *
 * Shared by every refreshable screen (Home, Attendance, Marks, Grades, Sites)
 * so the indicator, its colours and the content drag stay consistent across
 * the app.
 *
 * The content follows the pull gesture: it translates down with
 * [PullToRefreshState.distanceFraction] up to the refresh threshold, keeps a
 * damped overshoot beyond it, and animates back once the gesture is released.
 * When a refresh starts, the list glides back to rest beneath the fixed
 * indicator, so no empty gap stays reserved while refreshing or scrolling.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmriGoPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    content: @Composable BoxScope.() -> Unit,
) {
    val thresholdPx = with(LocalDensity.current) {
        PullToRefreshDefaults.PositionalThreshold.toPx()
    }
    val lockedState = remember(state) { RefreshingLockedState(state) }
    SideEffect { lockedState.locked = isRefreshing }
    val contentOffsetPx = rememberPullToRefreshContentOffsetPx(
        state = lockedState,
        isRefreshing = isRefreshing,
        thresholdPx = thresholdPx,
    )
    val haptics = LocalHapticFeedback.current
    val refreshing by rememberUpdatedState(isRefreshing)
    LaunchedEffect(lockedState) {
        // Subtle tick the first time the drag crosses the refresh threshold
        // (not while a programmatic refresh animates the indicator in).
        snapshotFlow { lockedState.distanceFraction >= 1f }
            .distinctUntilChanged()
            .collect { passed ->
                if (passed && !refreshing) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
    }
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.clipToBounds(),
        state = lockedState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = lockedState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = AmriGo.PrimaryContainer,
                color = AmriGo.OnPrimaryContainer,
                elevation = 0.dp,
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = contentOffsetPx.value
                },
        ) {
            content()
        }
    }
}

/** Content translation for the current pull distance (1:1 to threshold, damped overshoot). */
internal fun pullToRefreshOffsetPx(
    distanceFraction: Float,
    thresholdPx: Float,
): Float {
    val thresholdOffset = distanceFraction.coerceAtMost(1f) * thresholdPx
    val overshoot = (distanceFraction - 1f).coerceAtLeast(0f) * thresholdPx * 0.22f
    return thresholdOffset + overshoot
}

/**
 * Live vertical translation of the pull-to-refresh content.
 *
 * While dragging, the content follows [PullToRefreshState.distanceFraction]
 * (1:1 to the threshold, damped overshoot beyond it). Once a refresh starts the
 * content glides back to rest under the fixed indicator instead of leaving a
 * reserved gap, so the list scrolls normally beneath the indicator. After the
 * refresh ends the content stays at rest while the indicator animates away.
 */
@Composable
internal fun rememberPullToRefreshContentOffsetPx(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    thresholdPx: Float,
): State<Float> {
    val offset = remember(state, thresholdPx) {
        PullContentOffsetState(state, thresholdPx, initiallyRefreshing = isRefreshing)
    }
    LaunchedEffect(offset, isRefreshing) {
        if (isRefreshing) {
            if (!offset.refreshing) {
                offset.refreshing = true
                offset.ignoringIndicatorHide = false
                offset.settle.snapTo(offset.lastOffset)
                offset.settle.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        } else if (offset.refreshing) {
            offset.settle.snapTo(0f)
            offset.refreshing = false
            offset.ignoringIndicatorHide = true
            // Hold the list at rest while the indicator animates away, then
            // resume following pull gestures.
            snapshotFlow { state.distanceFraction }
                .first { it == 0f }
            offset.ignoringIndicatorHide = false
        }
    }
    return offset
}

@Stable
private class PullContentOffsetState(
    private val state: PullToRefreshState,
    private val thresholdPx: Float,
    initiallyRefreshing: Boolean,
) : State<Float> {
    var refreshing: Boolean by mutableStateOf(initiallyRefreshing)
    var ignoringIndicatorHide: Boolean by mutableStateOf(false)
    val settle = Animatable(0f)

    /** Last offset handed to the content layer; used as the settle start. */
    var lastOffset: Float = 0f
        private set

    override val value: Float
        get() = when {
            refreshing -> settle.value
            ignoringIndicatorHide -> 0f.also { lastOffset = 0f }
            else -> pullToRefreshOffsetPx(state.distanceFraction, thresholdPx).also {
                lastOffset = it
            }
        }
}

/**
 * Keeps the pull indicator and content offset pinned at the threshold while a
 * refresh is active. Material's nested-scroll handler can re-snap the shared
 * state when the list is scrolled during a refresh; locking the reported
 * fraction keeps the indicator fixed until the refresh actually completes.
 */
@Stable
private class RefreshingLockedState(
    private val delegate: PullToRefreshState,
) : PullToRefreshState {
    var locked: Boolean by mutableStateOf(false)

    override val distanceFraction: Float
        get() = if (locked) 1f else delegate.distanceFraction

    override val isAnimating: Boolean
        get() = delegate.isAnimating

    override suspend fun animateToThreshold() = delegate.animateToThreshold()

    override suspend fun animateToHidden() = delegate.animateToHidden()

    override suspend fun snapTo(targetValue: Float) = delegate.snapTo(targetValue)
}

/**
 * Small inline version of the expressive loading indicator for short
 * background actions (syncing captions, button progress).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmriGoLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = AmriGo.Primary,
) {
    LoadingIndicator(
        modifier = modifier.size(18.dp),
        color = color,
    )
}
