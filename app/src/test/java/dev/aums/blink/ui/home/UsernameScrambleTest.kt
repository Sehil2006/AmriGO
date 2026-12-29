package dev.aums.blink.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameScrambleTest {

    private val name = "Mohammed Sehil M C"

    @Test
    fun completesOnTheExactTarget() {
        assertEquals(name, UsernameScramble.frame(name, name.length, tick = 99, seed = 7))
        assertEquals(name.length, UsernameScramble.revealCount(UsernameScramble.DURATION_MS, name.length))
    }

    @Test
    fun startsFullyScrambledButPreservesSpacesAndPunctuation() {
        val first = UsernameScramble.frame(name, revealed = 0, tick = 0, seed = 7)
        assertEquals(name.length, first.length)
        name.forEachIndexed { index, char ->
            if (char.isWhitespace() || !char.isLetterOrDigit()) {
                assertEquals("fixed separator at $index", char, first[index])
            } else {
                assertTrue("glyph from alphabet at $index", first[index] in UsernameScramble.GLYPHS)
            }
        }
        assertNotEquals(name, first)
    }

    @Test
    fun revealedPrefixMatchesTheRealName() {
        val revealed = 6
        val frame = UsernameScramble.frame(name, revealed, tick = 4, seed = 7)
        assertEquals(name.take(revealed), frame.take(revealed))
        assertTrue(frame.drop(revealed).contains(' '))
    }

    @Test
    fun glyphsChangeOnTheScrambleTickAndAreDeterministic() {
        val atSeed = UsernameScramble.glyph(seed = 42, tick = 0, index = 3)
        assertEquals(atSeed, UsernameScramble.glyph(seed = 42, tick = 0, index = 3))
        assertNotEquals(atSeed, UsernameScramble.glyph(seed = 42, tick = 1, index = 3))
    }

    @Test
    fun revealCountAdvancesMonotonicallyAndStopsAtTheEnd() {
        var previous = 0
        for (elapsed in 0..UsernameScramble.DURATION_MS step 25) {
            val current = UsernameScramble.revealCount(elapsed, name.length)
            assertTrue("monotonic at $elapsed", current >= previous)
            assertTrue(current in 0..name.length)
            previous = current
        }
        assertEquals(name.length, previous)
        assertEquals(0, UsernameScramble.revealCount(-10, name.length))
        assertEquals(0, UsernameScramble.revealCount(100, 0))
    }

    @Test
    fun tickQuantisesElapsedTime() {
        assertEquals(0, UsernameScramble.tickAt(0))
        assertEquals(0, UsernameScramble.tickAt(UsernameScramble.TICK_MS - 1))
        assertEquals(1, UsernameScramble.tickAt(UsernameScramble.TICK_MS))
        assertEquals(2, UsernameScramble.tickAt(UsernameScramble.TICK_MS * 2 + 5))
    }

    @Test
    fun fitScaleShrinksOnlyWhenTheNameOverflows() {
        assertEquals(1f, UsernameScramble.fitScale(availableWidth = 500, naturalWidth = 400), 0f)
        assertEquals(1f, UsernameScramble.fitScale(availableWidth = 400, naturalWidth = 400), 0f)
        assertEquals(0.5f, UsernameScramble.fitScale(availableWidth = 200, naturalWidth = 400), 0f)
        assertEquals(1f, UsernameScramble.fitScale(availableWidth = 0, naturalWidth = 400), 0f)
        assertEquals(1f, UsernameScramble.fitScale(availableWidth = 200, naturalWidth = 0), 0f)
    }

    @Test
    fun oneShotStateConsumesOnlyOnce() {
        val state = UsernameDecodeState()
        assertTrue(state.consume())
        assertTrue(state.played)
        assertFalse(state.consume())
        val restored = UsernameDecodeState(initialPlayed = true)
        assertFalse(restored.consume())
    }
}
