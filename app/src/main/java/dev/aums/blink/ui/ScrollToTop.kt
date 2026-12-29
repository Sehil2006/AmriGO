package dev.aums.blink.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlin.math.exp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect

/**
 * Collects the shell's scroll-to-top requests for the tab that owns [state].
 */
@Composable
internal fun ScrollToTopEffect(state: LazyListState) {
    val requests = LocalTabScrollToTop.current
    LaunchedEffect(requests, state) {
        requests?.collect {
            try {
                state.animateSmoothScrollToTop()
            } catch (cancelled: CancellationException) {
                // A new drag/fling takes over from the animation without
                // killing this collector; only rethrow if the screen left.
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

/**
 * Collects the shell's scroll-to-top requests for a non-lazy scroll container.
 */
@Composable
internal fun ScrollToTopEffect(state: ScrollState) {
    val requests = LocalTabScrollToTop.current
    LaunchedEffect(requests, state) {
        requests?.collect {
            try {
                if (state.value != 0) state.animateScrollTo(0)
            } catch (cancelled: CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

/**
 * Smoothly returns a lazy list to item 0.
 *
 * `LazyListState.animateScrollToItem(0)` drives a spring in chunks capped by
 * its 2500dp/1500dp target/bound distances and can restart from near-zero
 * velocity when item sizes change mid-scroll, which reads as a brief stop
 * before the list continues. This frame-driven approach instead eases a
 * continuous upward velocity with a critically-damped feel: it ramps up
 * quickly, tracks the current estimated remaining distance so it eases out
 * as item 0 arrives, and never needs to stop and restart mid-scroll.
 */
internal suspend fun LazyListState.animateSmoothScrollToTop() {
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return
    scroll {
        var previousFrame = 0L
        var velocity = 0f
        while (true) {
            val frame = withFrameNanos { it }
            if (previousFrame == 0L) {
                previousFrame = frame
                continue
            }
            val dt = ((frame - previousFrame) / 1_000_000_000f)
                .coerceIn(1f / 240f, 0.05f)
            previousFrame = frame

            if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) break
            val layout = layoutInfo
            val visible = layout.visibleItemsInfo
            if (visible.isEmpty()) break

            // Item sizes can vary across the list; the average of what is
            // currently visible is refreshed every frame, and once item 0 is
            // on screen the remaining offset is exact.
            val remaining = if (firstVisibleItemIndex == 0) {
                firstVisibleItemScrollOffset.toFloat()
            } else {
                val averageSize = visible.sumOf { it.size }.toFloat() / visible.size
                averageSize * firstVisibleItemIndex + firstVisibleItemScrollOffset
            }
            val viewport = layout.viewportSize.height.toFloat().coerceAtLeast(1f)
            val maxVelocity = viewport * MAX_VIEWPORTS_PER_SECOND
            val desired = (remaining * APPROACH_RATE).coerceAtMost(maxVelocity)
            val blend = 1f - exp(-dt * ACCELERATION_RATE)
            velocity += (desired - velocity) * blend

            val delta = velocity * dt
            if (delta <= 0f) break
            val consumed = scrollBy(-delta)
            if (consumed == 0f) break
        }

        // Snap any sub-pixel rounding left at the top.
        if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset > 0) {
            scrollBy(-firstVisibleItemScrollOffset.toFloat())
        }
    }
}

private const val APPROACH_RATE = 11f
private const val ACCELERATION_RATE = 22f
private const val MAX_VIEWPORTS_PER_SECOND = 7f
