package dev.aums.blink.data.sites

import java.util.Locale

/**
 * Pure rules for the extra information shown on each course card in the Sites
 * list: whether the course has an incomplete assignment (Spark accent dot),
 * the human-readable course name looked up from the Attendance/Grades
 * caches, and the order that puts courses needing attention first.
 */
object SiteListInfo {

    /**
     * An assignment counts as incomplete until the portal reports it as
     * submitted: "Not Started", "Draft - In progress", "Returned", etc. A blank
     * status is treated as unknown and never lights the indicator.
     */
    fun isIncomplete(status: String): Boolean {
        val trimmed = status.trim()
        return trimmed.isNotEmpty() && !trimmed.startsWith("Submitted", ignoreCase = true)
    }

    /** Site ids that contain at least one assignment that is not yet submitted. */
    fun incompleteSiteIds(assignments: List<Pair<String, String>>): Set<String> =
        assignments.asSequence()
            .filter { (siteId, status) -> siteId.isNotBlank() && isIncomplete(status) }
            .map { (siteId, _) -> siteId }
            .toSet()

    /**
     * Site ids plus stable per-assignment keys for incomplete work. Keys use
     * the assignment's detail URL (falling back to site/title) so a second
     * incomplete assignment in an already-flagged course is a new signal.
     */
    fun incompleteAssignments(assignments: List<AssignmentStatusEntry>): IncompleteAssignments {
        val incomplete = assignments.filter { entry ->
            entry.siteId.isNotBlank() && isIncomplete(entry.status)
        }
        return IncompleteAssignments(
            siteIds = incomplete.map { entry -> entry.siteId }.toSet(),
            keys = incomplete.map { entry ->
                val identity = entry.detailUrl.trim().ifEmpty {
                    "${entry.title.trim()}|${entry.status.trim()}"
                }
                "${entry.siteId}|$identity"
            }.toSet(),
        )
    }

    /**
     * Courses with an incomplete assignment (dot) are listed first, keeping
     * the original order inside both the flagged and unflagged groups.
     */
    fun prioritizeIncomplete(
        sites: List<CourseSite>,
        incompleteSiteIds: Set<String>,
    ): List<CourseSite> {
        if (sites.isEmpty() || incompleteSiteIds.isEmpty()) return sites
        val (flagged, rest) = sites.partition { site -> site.id in incompleteSiteIds }
        return if (flagged.isEmpty()) sites else flagged + rest
    }

    fun normalizeCourseCode(code: String): String = code.trim().uppercase(Locale.ROOT)

    /**
     * Builds a course-code -> course-name lookup from cached Attendance
     * (preferred, as it holds the current semester) and Grades rows.
     */
    fun mergeCourseNames(
        attendance: List<Pair<String, String>>,
        grades: List<Pair<String, String>>,
    ): Map<String, String> {
        val names = linkedMapOf<String, String>()
        for ((code, name) in grades) {
            val key = normalizeCourseCode(code)
            val clean = name.trim()
            if (key.isEmpty() || clean.isEmpty()) continue
            names.putIfAbsent(key, clean)
        }
        for ((code, name) in attendance) {
            val key = normalizeCourseCode(code)
            val clean = name.trim()
            if (key.isEmpty() || clean.isEmpty()) continue
            names[key] = clean
        }
        return names
    }

    /**
     * Name for a site's course code, or null when it is unknown or identical to
     * the code itself (nothing useful to show under the code).
     */
    fun courseNameFor(code: String?, names: Map<String, String>): String? {
        val trimmedCode = code?.trim().orEmpty()
        if (trimmedCode.isEmpty()) return null
        val name = names[normalizeCourseCode(trimmedCode)]?.trim().orEmpty()
        if (name.isEmpty() || name.equals(trimmedCode, ignoreCase = true)) return null
        return name
    }

    /**
     * The course header shows the tools-sync warning only when the active
     * section does not already render its own failure/cached banner from the
     * same failed sync (for example opening a course while offline).
     */
    fun showToolsErrorBanner(
        section: SiteSection,
        tools: SiteToolLinks?,
        toolsError: SitesError?,
        resourceError: SitesError?,
        assignmentsError: SitesError?,
    ): Boolean {
        if (toolsError == null) return false
        if (tools == null && section != SiteSection.RESOURCES) return false
        val sectionError = when (section) {
            SiteSection.RESOURCES -> resourceError
            SiteSection.ASSIGNMENTS -> assignmentsError
        }
        return sectionError == null
    }
}
