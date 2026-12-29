package dev.aums.blink.ui.splash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the 700 ms center-outward timeline: the overlap between phases, each phase's exact
 * start/end, the final 100 % scale and that nothing changes after 700 ms.
 */
class SplashTimelineTest {

    @Test
    fun durationIsExactly700msAndCoversEveryPhase() {
        assertEquals(700, SplashTimeline.DURATION_MS)
        assertEquals(SplashTimeline.DURATION_MS, SplashTimeline.SCALE_END_MS)
        assertTrue(SplashTimeline.OPACITY_END_MS <= SplashTimeline.DURATION_MS)
        assertTrue(SplashTimeline.REVEAL_END_MS <= SplashTimeline.DURATION_MS)
    }

    @Test
    fun phasesOverlapInsteadOfRunningSequentially() {
        // Opacity (0-150) overlaps reveal (100-520) between 100 and 150 ms.
        assertTrue(SplashTimeline.REVEAL_START_MS < SplashTimeline.OPACITY_END_MS)
        // Reveal (100-520) overlaps scale (400-700) between 400 and 520 ms.
        assertTrue(SplashTimeline.SCALE_START_MS < SplashTimeline.REVEAL_END_MS)
    }

    @Test
    fun opacityStartsAtZeroReachesFullAt150msAndNeverDrops() {
        assertEquals(0f, SplashTimeline.opacityAt(0f), EPSILON)
        assertEquals(0f, SplashTimeline.opacityAt(-50f), EPSILON)
        assertEquals(1f, SplashTimeline.opacityAt(150f), EPSILON)
        assertEquals(1f, SplashTimeline.opacityAt(700f), EPSILON)

        var previous = 0f
        var t = 0f
        while (t <= 700f) {
            val current = SplashTimeline.opacityAt(t)
            assertTrue("opacity must not decrease at $t ms", current >= previous - EPSILON)
            assertTrue("opacity must stay in 0..1 at $t ms", current in 0f..1f)
            previous = current
            t += 1f
        }
    }

    @Test
    fun opacityIsStillFadingInWhileRevealBegins() {
        // At 100 ms opacity is not yet 1, so the first moments are a soft fade rather than a pop.
        val atRevealStart = SplashTimeline.opacityAt(SplashTimeline.REVEAL_START_MS.toFloat())
        assertTrue(atRevealStart > 0f && atRevealStart < 1f)
    }

    @Test
    fun revealIsClosedUntil100msFullyOpenFrom520msAndMonotonicBetween() {
        assertEquals(0f, SplashTimeline.revealAt(0f), EPSILON)
        assertEquals(0f, SplashTimeline.revealAt(99f), EPSILON)
        assertEquals(0f, SplashTimeline.revealAt(100f), EPSILON)
        assertEquals(1f, SplashTimeline.revealAt(520f), EPSILON)
        assertEquals(1f, SplashTimeline.revealAt(700f), EPSILON)

        var previous = 0f
        var t = 100f
        while (t <= 520f) {
            val current = SplashTimeline.revealAt(t)
            assertTrue("reveal must not decrease at $t ms", current >= previous - EPSILON)
            assertTrue("reveal must stay in 0..1 at $t ms", current in 0f..1f)
            previous = current
            t += 1f
        }
        assertEquals(1f, previous, EPSILON)
    }

    @Test
    fun scaleHoldsInitialValueUntil400msThenGrowsSubtly() {
        assertEquals(SplashTimeline.INITIAL_SCALE, SplashTimeline.scaleAt(0f), EPSILON)
        assertEquals(SplashTimeline.INITIAL_SCALE, SplashTimeline.scaleAt(400f), EPSILON)
        assertTrue(
            "initial scale should be subtle (within 8 %)",
            SplashTimeline.INITIAL_SCALE in 0.92f..1f,
        )

        var previous = SplashTimeline.scaleAt(400f)
        var t = 401f
        while (t <= SplashTimeline.SCALE_PEAK_MS.toFloat()) {
            val current = SplashTimeline.scaleAt(t)
            assertTrue("scale must not decrease before the peak at $t ms", current >= previous - EPSILON)
            previous = current
            t += 1f
        }
        assertEquals(SplashTimeline.PEAK_SCALE, SplashTimeline.scaleAt(SplashTimeline.SCALE_PEAK_MS.toFloat()), EPSILON)
    }

    @Test
    fun scaleOvershootIsRestrainedAndSettlesToExactly100PercentAt700ms() {
        assertTrue(
            "overshoot must stay subtle (<= 2 %)",
            SplashTimeline.PEAK_SCALE > 1f && SplashTimeline.PEAK_SCALE <= 1.02f,
        )

        var previous = SplashTimeline.scaleAt(SplashTimeline.SCALE_PEAK_MS.toFloat())
        var t = SplashTimeline.SCALE_PEAK_MS + 1f
        while (t <= SplashTimeline.DURATION_MS.toFloat()) {
            val current = SplashTimeline.scaleAt(t)
            assertTrue("scale must settle without bouncing at $t ms", current <= previous + EPSILON)
            previous = current
            t += 1f
        }

        assertEquals(1f, SplashTimeline.scaleAt(699f), 0.0005f)
        assertEquals(1f, SplashTimeline.scaleAt(700f), EPSILON)
        assertEquals(1f, SplashTimeline.scaleAt(5_000f), EPSILON)
    }

    @Test
    fun fullScaleRevealCoversFurthestArtworkPixel() {
        // Furthest white pixel measured at ~395 viewport units from (500, 508) on a 1080x2400
        // render of splash_logo_full.xml (its bounding-box corners are empty, the tree is radial).
        val furthestArtworkRadius = 395.5f
        assertTrue(
            "reveal core radius (${SplashTimeline.revealCoreRadius(1f)}) must cover " +
                "the furthest artwork pixel ($furthestArtworkRadius)",
            SplashTimeline.revealCoreRadius(1f) >= furthestArtworkRadius,
        )
        assertEquals(SplashTimeline.REVEAL_CORE_RADIUS, SplashTimeline.revealCoreRadius(1f), EPSILON)
        assertTrue(SplashTimeline.revealFeather(1f) > 0f)
        assertTrue(
            "the full-reveal core must not be wildly larger than the artwork",
            SplashTimeline.revealCoreRadius(1f) <= furthestArtworkRadius + 30f,
        )
    }

    @Test
    fun revealEdgeSpansTheWhole100To520Window() {
        val furthestArtworkRadius = 395.5f

        // At 410 ms the feathered outer edge has not reached the furthest artwork pixel yet.
        assertTrue(
            SplashTimeline.revealOuterRadius(SplashTimeline.revealAt(410f)) <
                furthestArtworkRadius,
        )
        // By 440 ms (after the scale phase has begun) it has passed it, so the outer artwork is
        // still fading in while the subtle scale is already running.
        assertTrue(
            SplashTimeline.revealOuterRadius(SplashTimeline.revealAt(440f)) >
                furthestArtworkRadius,
        )
        // Even at 490 ms the core has not yet made the furthest pixels fully opaque; it only
        // does so just before the reveal window closes at 520 ms.
        assertTrue(
            SplashTimeline.revealCoreRadius(SplashTimeline.revealAt(490f)) <
                furthestArtworkRadius,
        )
        assertTrue(
            SplashTimeline.revealCoreRadius(SplashTimeline.revealAt(520f)) >=
                furthestArtworkRadius,
        )
    }

    @Test
    fun centralRegionIsAlreadyVisibleDuringOpacityPhase() {
        // At 0-100 ms the reveal expansion has not started, yet the opacity fade must be
        // visible: a small soft mask sits on the trunk the whole time.
        val initialCore = SplashTimeline.revealCoreRadius(0f)
        val initialOuter = SplashTimeline.revealOuterRadius(0f)
        assertTrue("initial core must be non-zero", initialCore > 0f)
        assertTrue("initial mask must have a soft edge", initialOuter > initialCore)
        assertTrue(
            "initial mask must stay central (<= 12 % of the viewport width)",
            initialOuter <= SplashTimeline.VIEWPORT_WIDTH * 0.12f,
        )
        // By 75 ms (half of the opacity phase) the fade is clearly in progress, not popped in.
        val at75 = SplashTimeline.opacityAt(75f)
        assertTrue(at75 in 0.25f..0.75f)
    }

    @Test
    fun maskGrowsMonotonicallyFromCentreToFullCoverage() {
        var previous = SplashTimeline.revealOuterRadius(0f)
        var reveal = 0.01f
        while (reveal <= 1f) {
            val current = SplashTimeline.revealOuterRadius(reveal)
            assertTrue("mask must never shrink at reveal=$reveal", current >= previous - EPSILON)
            previous = current
            reveal += 0.01f
        }
        assertEquals(
            SplashTimeline.REVEAL_CORE_RADIUS + SplashTimeline.REVEAL_FEATHER,
            SplashTimeline.revealOuterRadius(1f),
            EPSILON,
        )
    }

    @Test
    fun everythingIsFinalAfter700ms() {
        assertEquals(1f, SplashTimeline.opacityAt(700f), EPSILON)
        assertEquals(1f, SplashTimeline.revealAt(700f), EPSILON)
        assertEquals(1f, SplashTimeline.scaleAt(700f), EPSILON)
        assertEquals(1f, SplashTimeline.opacityAt(10_000f), EPSILON)
        assertEquals(1f, SplashTimeline.revealAt(10_000f), EPSILON)
        assertEquals(1f, SplashTimeline.scaleAt(10_000f), EPSILON)
    }


    @Test
    fun composeOverlaySkipsTheFirst200MsSoItStartsVisibleNotBlack() {
        assertEquals(200, SplashTimeline.START_SKIP_MS)
        assertEquals(500, SplashTimeline.PLAY_DURATION_MS)
        assertEquals(SplashTimeline.START_SKIP_MS.toFloat(), SplashTimeline.timelineMs(0f), EPSILON)
        assertEquals(SplashTimeline.DURATION_MS.toFloat(), SplashTimeline.timelineMs(1f), EPSILON)
        // At the Compose start the opacity fade is already finished, so the first
        // frame shows the logo instead of a black screen, while reveal/scale continue.
        assertEquals(1f, SplashTimeline.opacityAt(SplashTimeline.timelineMs(0f)), EPSILON)
        assertTrue(SplashTimeline.revealAt(SplashTimeline.timelineMs(0f)) > 0f)
        assertTrue(SplashTimeline.revealAt(SplashTimeline.timelineMs(0f)) < 1f)
        assertEquals(SplashTimeline.INITIAL_SCALE, SplashTimeline.scaleAt(SplashTimeline.timelineMs(0f)), EPSILON)
        assertEquals(SplashTimeline.FINAL_SCALE, SplashTimeline.scaleAt(SplashTimeline.timelineMs(1f)), EPSILON)
    }

    private companion object {
        const val EPSILON = 0.0001f
    }
}
