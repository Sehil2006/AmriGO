package dev.aums.blink.ui.splash

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.aums.blink.R

/**
 * Full-screen, pure-black splash that reveals the original white logo from its central
 * connecting structure outwards.
 *
 * The reference 700 ms timeline is played from [SplashTimeline.START_SKIP_MS] (200 ms), cutting
 * its black opening fade so the central logo is already visible on the first Compose frame:
 *  - the soft-edged radial mask starts partially revealed (at the 200 ms mark) and grows
 *    steadily outward, keeping every vector curve sharp;
 *  - the logo continues its restrained 94 % -> 101.2 % -> 100 % scale and settles at 100 %.
 *
 * The remaining reveal + scale run over [SplashTimeline.PLAY_DURATION_MS]. After the animation
 * the whole overlay (black background and logo together) cross-fades over
 * [SplashTimeline.EXIT_FADE_MS] into whatever content is underneath, so there is no hard cut.
 *
 * Callers that want to replay the animation should wrap this composable in `key(replayKey)`.
 *
 * @param modifier fills the available space; place it above the app content (e.g. in a root Box).
 * @param exitFade `true` for the real splash (fade out into the app). `false` holds the final
 *   frame on screen, which is useful for the debug preview screen.
 * @param onAnimationFinished invoked when the 700 ms logo animation reaches its final frame
 *   (before the optional exit fade starts).
 * @param onDismissed invoked after the optional exit fade completes.
 */
@Composable
fun CenterOutRevealSplash(
    modifier: Modifier = Modifier,
    exitFade: Boolean = true,
    onAnimationFinished: () -> Unit = {},
    onDismissed: () -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val currentOnAnimationFinished by rememberUpdatedState(onAnimationFinished)
    val currentOnDismissed by rememberUpdatedState(onDismissed)

    LaunchedEffect(Unit) {
        // One linear clock for the whole 700 ms so every phase finishes together.
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = SplashTimeline.PLAY_DURATION_MS,
                easing = LinearEasing,
            ),
        )
        currentOnAnimationFinished()

        if (exitFade) {
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = SplashTimeline.EXIT_FADE_MS,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
        currentOnDismissed()
    }

    LightSystemBarsWhileSplashIsVisible()

    CenterOutRevealContent(
        progress = { progress.value },
        overlayAlpha = { overlayAlpha.value },
        modifier = modifier,
    )
}

/**
 * Pure drawing part of the splash, separated from the clock so Compose previews can render any
 * moment statically. [progress] is 0..1 over the 700 ms timeline; [overlayAlpha] fades the whole
 * overlay (background + logo) during the exit transition.
 */
@Composable
private fun CenterOutRevealContent(
    progress: () -> Float,
    overlayAlpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha() }
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            // 256 dp on a typical 390-412 dp phone (the vector's native size), scaled down on
            // shorter/narrower screens and capped on tablets. The aspect ratio is always 992:1000.
            val logoWidth = minOf(maxWidth * 0.66f, maxHeight * 0.48f, 320.dp)
            val logoHeight = logoWidth *
                (SplashTimeline.VIEWPORT_HEIGHT / SplashTimeline.VIEWPORT_WIDTH)

            Image(
                painter = painterResource(R.drawable.splash_logo_full),
                contentDescription = null,
                modifier = Modifier
                    .size(width = logoWidth, height = logoHeight)
                    .graphicsLayer {
                        val elapsedMs = SplashTimeline.timelineMs(progress())
                        alpha = SplashTimeline.opacityAt(elapsedMs)
                        val scale = SplashTimeline.scaleAt(elapsedMs)
                        scaleX = scale
                        scaleY = scale
                        // Isolate the logo + DstIn mask so the mask only ever affects the logo,
                        // never the black background or anything underneath the overlay.
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()

                        val elapsedMs = SplashTimeline.timelineMs(progress())
                        val reveal = SplashTimeline.revealAt(elapsedMs)
                        if (reveal < 1f) {
                            val pxPerViewportUnit =
                                size.width / SplashTimeline.VIEWPORT_WIDTH
                            // The mask does not start from a zero-radius point: it starts as a
                            // small soft disc on the trunk (so the 0-150 ms opacity fade is
                            // visible in the centre) and then expands from 100 to 520 ms.
                            val coreRadius = SplashTimeline.revealCoreRadius(reveal)
                            val feather = SplashTimeline.revealFeather(reveal)
                            val outerRadius =
                                (coreRadius + feather) * pxPerViewportUnit
                            // Opaque up to the core radius, then feathers smoothly to
                            // transparent. Both radii grow together so the soft edge stays
                            // organic and the centre is never a hard circle.
                            val opaqueUntil = coreRadius / (coreRadius + feather)
                            val maskBrush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to Color.White,
                                    opaqueUntil to Color.White,
                                    1f to Color.Transparent,
                                ),
                                center = Offset(
                                    x = size.width *
                                        (SplashTimeline.REVEAL_CENTER_X /
                                            SplashTimeline.VIEWPORT_WIDTH),
                                    y = size.height *
                                        (SplashTimeline.REVEAL_CENTER_Y /
                                            SplashTimeline.VIEWPORT_HEIGHT),
                                ),
                                radius = outerRadius.coerceAtLeast(0.01f),
                            )
                            drawRect(
                                brush = maskBrush,
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
            )
        }
    }
}

/**
 * The splash sits on pure black, so system bar icons are switched to their light variant while
 * it is visible and restored to whatever the app theme had before once it is gone.
 */
@Composable
private fun LightSystemBarsWhileSplashIsVisible() {
    val view = LocalView.current
    if (view.isInEditMode) return

    DisposableEffect(view) {
        val activity = view.context.findActivity()
            ?: return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previousLightStatusBars = controller.isAppearanceLightStatusBars
        val previousLightNavigationBars = controller.isAppearanceLightNavigationBars

        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false

        onDispose {
            controller.isAppearanceLightStatusBars = previousLightStatusBars
            controller.isAppearanceLightNavigationBars = previousLightNavigationBars
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---- Design-time previews (static frames of the same drawing code) ---------------------------

@Preview(
    name = "Splash - mid reveal (t = 320 ms)",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
)
@Composable
private fun CenterOutRevealMidPreview() {
    CenterOutRevealContent(
        progress = { 320f / SplashTimeline.DURATION_MS },
        overlayAlpha = { 1f },
    )
}

@Preview(
    name = "Splash - final frame (t = 700 ms)",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
)
@Composable
private fun CenterOutRevealFinalPreview() {
    CenterOutRevealContent(
        progress = { 1f },
        overlayAlpha = { 1f },
    )
}
