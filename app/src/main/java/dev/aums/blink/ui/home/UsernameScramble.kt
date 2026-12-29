package dev.aums.blink.ui.home

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.aums.blink.ui.LocalBlinkHomeSettled
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.coroutines.coroutineContext

/**
 * One-shot session latch for the Home hero username decode. It is hoisted in
 * [dev.aums.blink.ui.BlinkApp] above the pager so disposing Home while on
 * another tab (or opening Settings) cannot reset the animation for the rest
 * of this app session.
 */
@Stable
class UsernameDecodeState(initialPlayed: Boolean = false) {
    var played by mutableStateOf(initialPlayed)
        private set

    internal fun consume(): Boolean {
        if (played) return false
        played = true
        return true
    }

    companion object {
        val Saver: Saver<UsernameDecodeState, Boolean> = Saver(
            save = { it.played },
            restore = { UsernameDecodeState(it) },
        )
    }
}

@Composable
internal fun rememberUsernameDecodeState(): UsernameDecodeState =
    rememberSaveable(saver = UsernameDecodeState.Saver) { UsernameDecodeState() }

internal val LocalUsernameDecodeState = compositionLocalOf<UsernameDecodeState?> { null }

/**
 * Pure math for the terminal-style scramble. Kept Android-free so the reveal
 * boundary, fixed whitespace/punctuation and deterministic glyph stream are
 * unit tested without running an animation.
 */
internal object UsernameScramble {
    const val DURATION_MS = 1100L
    const val TICK_MS = 55L
    const val GLYPHS = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789#%&@+=?"

    fun revealCount(elapsedMs: Long, totalChars: Int): Int {
        if (totalChars <= 0) return 0
        if (elapsedMs <= 0L) return 0
        if (elapsedMs >= DURATION_MS) return totalChars
        return ((elapsedMs.toFloat() / DURATION_MS) * totalChars)
            .toInt()
            .coerceIn(0, totalChars)
    }

    fun tickAt(elapsedMs: Long): Int = (elapsedMs.coerceAtLeast(0L) / TICK_MS).toInt()

    fun glyph(seed: Int, tick: Int, index: Int): Char {
        var x = seed xor (tick * 0x9E3779B9.toInt()) xor (index * 0x85EBCA6B.toInt())
        x = x xor (x ushr 16)
        x *= 0x7FEB352D
        x = x xor (x ushr 15)
        val slot = ((x.toLong() and 0xFFFFFFFFL) % GLYPHS.length).toInt()
        return GLYPHS[slot]
    }

    fun frame(target: String, revealed: Int, tick: Int, seed: Int): String {
        if (revealed >= target.length) return target
        val built = StringBuilder(target.length)
        target.forEachIndexed { index, char ->
            when {
                index < revealed -> built.append(char)
                char.isWhitespace() || !char.isLetterOrDigit() -> built.append(char)
                else -> built.append(glyph(seed = seed, tick = tick, index = index))
            }
        }
        return built.toString()
    }

    /** Font scale needed to keep a one-line name inside the available width. */
    fun fitScale(availableWidth: Int, naturalWidth: Int): Float {
        if (availableWidth <= 0 || naturalWidth <= 0 || naturalWidth <= availableWidth) return 1f
        return availableWidth.toFloat() / naturalWidth.toFloat()
    }
}

/**
 * Hero display name that plays a left-to-right scramble decode once, after the
 * real profile name is available and Home is settled. The final text layout is
 * measured once and every glyph is placed into its final character box, so
 * random glyph widths never reflow the name, move the avatar, or change the
 * hero height. Still-scrambled letters use [scrambleColor] and turn back to the
 * final [color] as the decode reveals them; fixed separators stay at [color].
 */
@Composable
internal fun UsernameDecodeText(
    name: String,
    animate: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    scrambleColor: Color = color.copy(alpha = 0.45f),
) {
    val decodeState = LocalUsernameDecodeState.current
    val homeSettled = LocalBlinkHomeSettled.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val seed = remember(name) { Random.nextInt() }

    var running by remember(name) { mutableStateOf(false) }
    var revealed by remember(name) { mutableIntStateOf(0) }
    var tick by remember(name) { mutableIntStateOf(0) }

    // Keep showing the scrambled frame before the effect starts, so the first
    // painted frame is never the finished name followed by a flash backwards.
    val waitingToStart = animate &&
        decodeState?.played == false &&
        homeSettled &&
        animatorsEnabled
    val scrambling = running || waitingToStart
    val shown = if (scrambling) {
        UsernameScramble.frame(
            target = name,
            revealed = if (running) revealed else 0,
            tick = tick,
            seed = seed,
        )
    } else {
        name
    }

    LaunchedEffect(name, animate, homeSettled, decodeState) {
        if (!animate || !homeSettled) return@LaunchedEffect
        val latch = decodeState ?: return@LaunchedEffect
        if (latch.played) return@LaunchedEffect

        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (!latch.consume()) return@LaunchedEffect
        if (scale == 0f || !ValueAnimator.areAnimatorsEnabled()) {
            running = false
            revealed = name.length
            return@LaunchedEffect
        }

        running = true
        revealed = 0
        tick = 0
        val start = withFrameNanos { it }
        try {
            while (true) {
                val elapsedMs = withFrameNanos { now -> (now - start) / 1_000_000L }
                if (elapsedMs >= UsernameScramble.DURATION_MS) {
                    revealed = name.length
                    break
                }
                val nextReveal = UsernameScramble.revealCount(elapsedMs, name.length)
                val nextTick = UsernameScramble.tickAt(elapsedMs)
                if (nextReveal != revealed) revealed = nextReveal
                if (nextTick != tick) tick = nextTick
            }
        } finally {
            running = false
            revealed = name.length
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidth = constraints.maxWidth
        val measurer = rememberTextMeasurer()
        val fitted = remember(name, style, availableWidth, measurer) {
            measureFittedName(name, style, availableWidth, measurer)
        }
        val layout = fitted.layout
        val textStyle = fitted.style
        val drawableIndices = remember(name) {
            name.indices.filter { !name[it].isWhitespace() }
        }
        val revealedCount = if (running) revealed else 0

        Layout(
            content = {
                drawableIndices.forEach { index ->
                    val char = name[index]
                    val stillScrambling = scrambling &&
                        char.isLetterOrDigit() &&
                        index >= revealedCount
                    key(index) {
                        Text(
                            text = shown[index].toString(),
                            style = textStyle,
                            color = if (stillScrambling) scrambleColor else color,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            },
            modifier = Modifier
                .clipToBounds()
                .clearAndSetSemantics { contentDescription = name },
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            val width = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                layout.size.width
            }
            val height = layout.size.height
            layout(width, height) {
                placeables.forEachIndexed { childIndex, placeable ->
                    val charIndex = drawableIndices[childIndex]
                    val box = layout.getBoundingBox(charIndex)
                    val line = layout.getLineForOffset(charIndex)
                    placeable.place(
                        x = box.left.roundToInt(),
                        y = layout.getLineTop(line).roundToInt(),
                    )
                }
            }
        }
    }
}

private data class FittedNameText(
    val style: TextStyle,
    val layout: TextLayoutResult,
)

/**
 * Measures the hero name on a single line, shrinking the font size when the
 * natural width exceeds the available space so long student names never wrap.
 */
private fun measureFittedName(
    name: String,
    style: TextStyle,
    availableWidth: Int,
    measurer: TextMeasurer,
): FittedNameText {
    fun measure(textStyle: TextStyle): TextLayoutResult = measurer.measure(
        text = name,
        style = textStyle,
        overflow = TextOverflow.Visible,
        softWrap = false,
        maxLines = 1,
        constraints = Constraints(),
    )

    val base = measure(style)
    val initialScale = UsernameScramble.fitScale(availableWidth, base.size.width)
    if (initialScale >= 1f) return FittedNameText(style, base)

    var scale = initialScale
    var fittedStyle = scaleTextStyle(style, scale)
    var fittedLayout = measure(fittedStyle)
    var attempts = 0
    while (fittedLayout.size.width > availableWidth && attempts < 4 && scale > 0.01f) {
        scale *= UsernameScramble.fitScale(availableWidth, fittedLayout.size.width) * 0.997f
        fittedStyle = scaleTextStyle(style, scale)
        fittedLayout = measure(fittedStyle)
        attempts++
    }
    return FittedNameText(fittedStyle, fittedLayout)
}

private fun scaleTextStyle(style: TextStyle, scale: Float): TextStyle = style.copy(
    fontSize = style.fontSize.scaledBy(scale),
    lineHeight = style.lineHeight.scaledBy(scale),
    letterSpacing = style.letterSpacing.scaledBy(scale),
)

private fun TextUnit.scaledBy(scale: Float): TextUnit =
    if (this == TextUnit.Unspecified) this else (value * scale).sp
