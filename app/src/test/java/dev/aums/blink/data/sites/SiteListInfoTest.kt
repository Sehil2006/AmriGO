package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteListInfoTest {

    @Test
    fun `draft and not started assignments are incomplete while submitted ones are not`() {
        assertTrue(SiteListInfo.isIncomplete("Draft - In progress"))
        assertTrue(SiteListInfo.isIncomplete("Not Started"))
        assertTrue(SiteListInfo.isIncomplete("Returned"))
        assertFalse(SiteListInfo.isIncomplete("Submitted"))
        assertFalse(SiteListInfo.isIncomplete("submitted"))
        assertFalse(SiteListInfo.isIncomplete("Submitted for grading"))
        assertFalse(SiteListInfo.isIncomplete(""))
        assertFalse(SiteListInfo.isIncomplete("   "))
    }

    @Test
    fun `only sites with at least one unsubmitted assignment are marked`() {
        val siteIds = SiteListInfo.incompleteSiteIds(
            listOf(
                "site-draft" to "Draft - In progress",
                "site-draft" to "Submitted",
                "site-open" to "Not Started",
                "site-done" to "Submitted",
                "site-done" to "Submitted for grading",
                "site-unknown" to "",
                "site-blank" to "   ",
                "" to "Draft",
            ),
        )
        assertEquals(setOf("site-draft", "site-open"), siteIds)
    }

    @Test
    fun `no assignments means no incomplete sites`() {
        assertEquals(emptySet<String>(), SiteListInfo.incompleteSiteIds(emptyList()))
    }

    @Test
    fun `incomplete assignments keep site ids and unique per-assignment keys`() {
        val result = SiteListInfo.incompleteAssignments(
            listOf(
                AssignmentStatusEntry(
                    siteId = "site-1",
                    status = "Draft - In progress",
                    title = "Lab 1",
                    detailUrl = "https://example.test/a1",
                ),
                AssignmentStatusEntry(
                    siteId = "site-1",
                    status = "Submitted",
                    title = "Lab 2",
                    detailUrl = "https://example.test/a2",
                ),
                AssignmentStatusEntry(
                    siteId = "site-2",
                    status = "Not Started",
                    title = "Quiz 1",
                ),
                AssignmentStatusEntry(
                    siteId = "site-3",
                    status = "",
                    title = "Unknown",
                    detailUrl = "https://example.test/a3",
                ),
            ),
        )
        assertEquals(setOf("site-1", "site-2"), result.siteIds)
        assertEquals(
            setOf(
                "site-1|https://example.test/a1",
                "site-2|Quiz 1|Not Started",
            ),
            result.keys,
        )
    }

    @Test
    fun `attendance names take precedence over grades names`() {
        val names = SiteListInfo.mergeCourseNames(
            attendance = listOf("26AIE113" to "Introduction to Artificial Intelligence"),
            grades = listOf(
                "26AIE113" to "Old Grades Name",
                "26AIE111" to "Programming Fundamentals",
            ),
        )
        assertEquals(
            mapOf(
                "26AIE111" to "Programming Fundamentals",
                "26AIE113" to "Introduction to Artificial Intelligence",
            ),
            names,
        )
    }

    @Test
    fun `course codes are matched case-insensitively and trimmed`() {
        val names = SiteListInfo.mergeCourseNames(
            attendance = listOf(" 26aie113 " to "  Introduction to Artificial Intelligence  "),
            grades = listOf("26AIE111" to "Programming Fundamentals", "26AIE112" to "   "),
        )
        assertEquals(
            "Introduction to Artificial Intelligence",
            SiteListInfo.courseNameFor("26AIE113", names),
        )
        assertEquals(
            "Programming Fundamentals",
            SiteListInfo.courseNameFor(" 26aie111 ", names),
        )
        assertNull(SiteListInfo.courseNameFor("26AIE112", names))
        assertNull(SiteListInfo.courseNameFor("26AIE999", names))
    }

    @Test
    fun `no name is shown when the code is blank or the name equals the code`() {
        val names = mapOf("26AIE113" to "26AIE113")
        assertNull(SiteListInfo.courseNameFor(null, names))
        assertNull(SiteListInfo.courseNameFor("  ", names))
        assertNull(SiteListInfo.courseNameFor("26AIE113", names))
    }

    @Test
    fun `sites with incomplete assignments move first while keeping their order`() {
        fun site(id: String) = CourseSite(
            id = id,
            title = id,
            courseCode = id,
            termTitle = "Semester 2",
        )

        val sites = listOf(site("a"), site("b"), site("c"), site("d"))
        val ordered = SiteListInfo.prioritizeIncomplete(sites, setOf("c", "a"))
        assertEquals(listOf("a", "c", "b", "d"), ordered.map { it.id })
    }

    @Test
    fun `site order is unchanged when no dots are present`() {
        val sites = listOf(
            CourseSite("a", "a", "a", "Semester 2"),
            CourseSite("b", "b", "b", "Semester 2"),
        )
        assertEquals(sites, SiteListInfo.prioritizeIncomplete(sites, emptySet()))
        assertEquals(sites, SiteListInfo.prioritizeIncomplete(sites, setOf("missing")))
        assertEquals(emptyList<CourseSite>(), SiteListInfo.prioritizeIncomplete(emptyList(), setOf("a")))
    }

    @Test
    fun `tools error banner hides when section already shows the same failure`() {
        val tools = SiteToolLinks(
            resourcesUrl = "https://example.test/resources",
            assignmentsUrl = "https://example.test/assignments",
        )
        assertFalse(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.ASSIGNMENTS,
                tools = tools,
                toolsError = null,
                resourceError = null,
                assignmentsError = null,
            ),
        )
        assertTrue(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.ASSIGNMENTS,
                tools = tools,
                toolsError = SitesError.NETWORK,
                resourceError = null,
                assignmentsError = null,
            ),
        )
        assertFalse(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.ASSIGNMENTS,
                tools = tools,
                toolsError = SitesError.NETWORK,
                resourceError = null,
                assignmentsError = SitesError.NETWORK,
            ),
        )
        assertFalse(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.ASSIGNMENTS,
                tools = null,
                toolsError = SitesError.NETWORK,
                resourceError = null,
                assignmentsError = null,
            ),
        )
        assertFalse(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.RESOURCES,
                tools = tools,
                toolsError = SitesError.NETWORK,
                resourceError = SitesError.NETWORK,
                assignmentsError = null,
            ),
        )
        assertTrue(
            SiteListInfo.showToolsErrorBanner(
                section = SiteSection.RESOURCES,
                tools = null,
                toolsError = SitesError.NETWORK,
                resourceError = null,
                assignmentsError = null,
            ),
        )
    }
}
