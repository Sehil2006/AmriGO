package dev.aums.blink.ui.marks

import org.junit.Assert.assertEquals
import org.junit.Test

class GradeSummaryCopyTest {
    @Test
    fun `semester line uses plural labels for multiple courses and credits`() {
        assertEquals(
            "8 courses · 24 credits",
            semesterCreditsLine(SgpaMeta(courses = 8, credits = 24)),
        )
    }

    @Test
    fun `semester line uses singular labels for one course and one credit`() {
        assertEquals(
            "1 course · 1 credit",
            semesterCreditsLine(SgpaMeta(courses = 1, credits = 1)),
        )
    }
}
