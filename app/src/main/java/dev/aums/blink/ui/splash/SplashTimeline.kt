package dev.aums.blink.ui.splash

import kotlin.math.PI
import kotlin.math.cos

/**
 * Single source of truth for the center-outward splash animation.
 *
 * Every visual property is derived from one elapsed-time value in milliseconds, which keeps the
 * overlapping phases in sync and makes the whole logo animation land exactly on [DURATION_MS].
 *
 * Timeline (all phases overlap, nothing runs strictly after another):
 *
 * ```
 * opacity  0 ms |========>| 150 ms
 * reveal       100 ms |==================>| 520 ms
 * scale                        400 ms |============>| 700 ms
 *                                  ^ peak 560 ms, settles to 100 %
 * ```
 *
 * The Compose overlay skips the first [START_SKIP_MS] (200 ms) so it opens
 * with the logo already visible (opacity reaches 100 % at 150 ms) instead of
 * showing a black opening frame; the remaining reveal + scale play over
 * [PLAY_DURATION_MS] and still finish at [DURATION_MS].
 */
object SplashTimeline {

    /** Total length of the logo animation. */
    const val DURATION_MS = 700

    /** Opening portion skipped by the Compose overlay so it starts visible, not black. */
    const val START_SKIP_MS = 200

    /** Remaining animation time played by the Compose overlay. */
    const val PLAY_DURATION_MS = DURATION_MS - START_SKIP_MS

    /** 0-150 ms: subtle fade from pure black. */
    const val OPACITY_START_MS = 0
    const val OPACITY_END_MS = 150

    /** 100-520 ms: soft radial mask grows from the trunk outwards. */
    const val REVEAL_START_MS = 100
    const val REVEAL_END_MS = 520

    /** 400-700 ms: subtle scale up, tiny settle, finishing at exactly 100 %. */
    const val SCALE_START_MS = 400
    const val SCALE_PEAK_MS = 560
    const val SCALE_END_MS = 700

    /** Fade of the whole splash overlay into the existing app content after the animation. */
    const val EXIT_FADE_MS = 220

    const val INITIAL_SCALE = 0.94f
    const val PEAK_SCALE = 1.012f
    const val FINAL_SCALE = 1f

    // ---- Geometry of the artwork, in the vector's 992 x 1000 viewport ------------------------

    const val VIEWPORT_WIDTH = 992f
    const val VIEWPORT_HEIGHT = 1000f

    /**
     * Center of the tree's connecting structure (trunk + central knot), measured from the
     * actual fillShape bounds of splash_logo_full.xml (x 126..874, y 120..897).
     */
    const val REVEAL_CENTER_X = 500f
    const val REVEAL_CENTER_Y = 508f

    /**
     * Core radius at full reveal. The furthest white artwork pixel lies ~395 viewport units from
     * the reveal center (measured on a 1080x2400 render of splash_logo_full.xml), so 404 leaves
     * a small safety margin and guarantees the whole logo is opaque.
     */
    const val REVEAL_CORE_RADIUS = 404f

    /** Width of the soft, feathered edge of the reveal mask at full reveal (outer = 490). */
    const val REVEAL_FEATHER = 86f

    /**
     * Small soft mask that already sits on the trunk during the 0-150 ms opacity fade, so the
     * logo really starts appearing in its central region while it fades in. Its outer radius is
     * 86 viewport units (about 9 % of the viewport width, 11 % of the 740-unit artwork width).
     * The expansion from here to 490 runs from 100 to 520 ms.
     */
    const val REVEAL_INITIAL_CORE_RADIUS = 30f
    const val REVEAL_INITIAL_FEATHER = 56f

    /** Core radius of the reveal mask at [reveal] (0..1). */
    fun revealCoreRadius(reveal: Float): Float =
        lerp(REVEAL_INITIAL_CORE_RADIUS, REVEAL_CORE_RADIUS, clamp01(reveal))

    /** Feather width of the reveal mask at [reveal] (0..1). */
    fun revealFeather(reveal: Float): Float =
        lerp(REVEAL_INITIAL_FEATHER, REVEAL_FEATHER, clamp01(reveal))

    /** Total (core + feather) mask radius in viewport units at [reveal] (0..1). */
    fun revealOuterRadius(reveal: Float): Float =
        revealCoreRadius(reveal) + revealFeather(reveal)

    /** [0..1] overall opacity at [elapsedMs]. Reaches 1 at 150 ms and never drops. */
    fun opacityAt(elapsedMs: Float): Float {
        val progress = clamp01(
            (elapsedMs - OPACITY_START_MS) / (OPACITY_END_MS - OPACITY_START_MS).toFloat()
        )
        return smoothStep(progress)
    }

    /**
     * [0..1] reveal progress at [elapsedMs]. 0 until 100 ms, 1 from 520 ms on.
     *
     * The radius is mapped linearly so the mask really travels for the whole 100-520 ms window:
     * its outer edge passes the furthest artwork pixel (~395 units) at ~420 ms and its opaque
     * core covers that pixel at ~510 ms. (An extra ease here would make the expansion visibly
     * finish well before 520 ms, leaving the logo static before the scale phase takes over.)
     */
    fun revealAt(elapsedMs: Float): Float {
        val progress = clamp01(
            (elapsedMs - REVEAL_START_MS) / (REVEAL_END_MS - REVEAL_START_MS).toFloat()
        )
        return progress
    }

    /** Maps Compose progress (0..1) onto timeline milliseconds after the skipped opening. */
    fun timelineMs(progress: Float): Float =
        START_SKIP_MS + PLAY_DURATION_MS * clamp01(progress)

    // Note: the reveal mask itself is never zero-sized. At reveal == 0 it is a small soft disc
    // on the trunk (see REVEAL_INITIAL_CORE_RADIUS / REVEAL_INITIAL_FEATHER) so that the 0-150 ms
    // opacity fade is visible; reveal == 0 only means "expansion has not started yet".

    /**
     * Logo scale at [elapsedMs]. Holds [INITIAL_SCALE] until 400 ms, eases up to a restrained
     * [PEAK_SCALE] at 560 ms, then settles to [FINAL_SCALE] at exactly 700 ms. No bounce.
     */
    fun scaleAt(elapsedMs: Float): Float {
        if (elapsedMs <= SCALE_START_MS) return INITIAL_SCALE
        if (elapsedMs <= SCALE_PEAK_MS) {
            val progress =
                (elapsedMs - SCALE_START_MS) / (SCALE_PEAK_MS - SCALE_START_MS).toFloat()
            return lerp(INITIAL_SCALE, PEAK_SCALE, easeOutCubic(progress))
        }
        if (elapsedMs < SCALE_END_MS) {
            val progress =
                (elapsedMs - SCALE_PEAK_MS) / (SCALE_END_MS - SCALE_PEAK_MS).toFloat()
            return lerp(PEAK_SCALE, FINAL_SCALE, easeInOutSine(progress))
        }
        return FINAL_SCALE
    }

    private fun clamp01(value: Float): Float = value.coerceIn(0f, 1f)

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction

    private fun smoothStep(value: Float): Float = value * value * (3f - 2f * value)

    private fun easeOutCubic(value: Float): Float {
        val inverse = 1f - value
        return 1f - inverse * inverse * inverse
    }

    private fun easeInOutSine(value: Float): Float =
        (-(cos(PI * value) - 1.0) / 2.0).toFloat()
}
