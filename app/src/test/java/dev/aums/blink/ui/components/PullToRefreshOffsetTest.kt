package dev.aums.blink.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullToRefreshOffsetTest {

    private val threshold = 210f

    @Test
    fun hiddenAtRest() {
        assertEquals(0f, pullToRefreshOffsetPx(0f, threshold), 0.001f)
    }

    @Test
    fun followsPullOneToOneUpToThreshold() {
        assertEquals(105f, pullToRefreshOffsetPx(0.5f, threshold), 0.001f)
        assertEquals(threshold, pullToRefreshOffsetPx(1f, threshold), 0.001f)
    }

    @Test
    fun overshootBeyondThresholdIsDamped() {
        val expected = threshold + threshold * 0.22f
        assertEquals(expected, pullToRefreshOffsetPx(2f, threshold), 0.001f)
    }

    @Test
    fun offsetNeverMovesBackwardsAsPullGrows() {
        var previous = 0f
        for (fraction in listOf(0f, 0.25f, 0.75f, 1f, 1.5f, 3f)) {
            val offset = pullToRefreshOffsetPx(fraction, threshold)
            assertTrue(offset >= previous)
            previous = offset
        }
    }
}
