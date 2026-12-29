package dev.aums.blink.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureContentVisibilityTest {

    @Test
    fun marksTabIsSecured() {
        assertTrue(
            isSecureContentVisible(
                selectedTab = BlinkTab.Marks,
                pagerPosition = BlinkTab.Marks.ordinal.toFloat(),
                settingsOpen = false,
            ),
        )
    }

    @Test
    fun otherTabsAreNotSecured() {
        assertFalse(
            isSecureContentVisible(
                selectedTab = BlinkTab.Home,
                pagerPosition = BlinkTab.Home.ordinal.toFloat(),
                settingsOpen = false,
            ),
        )
        assertFalse(
            isSecureContentVisible(
                selectedTab = BlinkTab.Attendance,
                pagerPosition = BlinkTab.Attendance.ordinal.toFloat(),
                settingsOpen = false,
            ),
        )
        assertFalse(
            isSecureContentVisible(
                selectedTab = BlinkTab.Sites,
                pagerPosition = BlinkTab.Sites.ordinal.toFloat(),
                settingsOpen = false,
            ),
        )
    }

    @Test
    fun marksStaysSecuredWhileSwipingToOrFromAdjacentTabs() {
        assertTrue(
            isSecureContentVisible(
                selectedTab = BlinkTab.Attendance,
                pagerPosition = 1.5f,
                settingsOpen = false,
            ),
        )
        assertTrue(
            isSecureContentVisible(
                selectedTab = BlinkTab.Sites,
                pagerPosition = 2.5f,
                settingsOpen = false,
            ),
        )
    }

    @Test
    fun marksIsSecuredAsSoonAsSelectedBeforePagerMoves() {
        assertTrue(
            isSecureContentVisible(
                selectedTab = BlinkTab.Marks,
                pagerPosition = BlinkTab.Home.ordinal.toFloat(),
                settingsOpen = false,
            ),
        )
    }

    @Test
    fun settingsOpenClearsSecurity() {
        assertFalse(
            isSecureContentVisible(
                selectedTab = BlinkTab.Marks,
                pagerPosition = BlinkTab.Marks.ordinal.toFloat(),
                settingsOpen = true,
            ),
        )
    }
}
