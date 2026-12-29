package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.weightedOverallPercentage
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.ui.components.RelativeTime
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor

/**
 * Pure feed assembly for the Home screen: attendance severity, assignment
 * activity from the last seven days, summarized marks/grades announcements,
 * and snapshot-diff NEW flags. Kept free of Android/Room dependencies so every
 * label, ordering, and severity rule is unit tested.
 */
object HomeFeedBuilder {

    private const val PATTERN_PORTAL_DATE = "d MMM, yyyy h:mm a"
    private const val PATTERN_PORTAL_DATE_NO_COMMA = "d MMM yyyy h:mm a"
    private const val PATTERN_TIME = "h:mm a"
    private const val PATTERN_DAY = "d MMM"

    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val DUE_WINDOW_MS = 7L * DAY_MS
    private const val RECENT_WINDOW_MS = 7L * DAY_MS
    private const val MAX_ASSIGNMENTS = 5

    /**
     * Parses portal timestamps. AUMS renders dates as `4 Jan, 2027 10:10 AM`
     * (comma after the month); the comma-less form is accepted too for older
     * cached strings and fixtures.
     */
    fun parsePortalDate(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        for (pattern in listOf(PATTERN_PORTAL_DATE, PATTERN_PORTAL_DATE_NO_COMMA)) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun greetingFor(hourOfDay: Int): String = when (hourOfDay) {
        in 0..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    /**
     * How many classes a course can still miss while staying at or above 75%.
     * Uses the same rule as the portal: `maxHeld = floor(attended / 0.75)`.
     */
    fun classesCanMiss(course: AttendanceCourse): Int? {
        val held = course.classesHeld ?: return null
        val attended = course.classesAttended ?: return null
        if (held <= 0.0) return null
        val maxHeld = floor(attended * 4.0 / 3.0)
        return (maxHeld - held).toInt().coerceAtLeast(0)
    }

    fun attendanceSummary(report: AttendanceReport?): HomeAttendanceSummary? {
        if (report == null) return null
        val scored = report.courses.filter { it.percentage != null }
        if (scored.isEmpty() && report.overallPercentage == null) return null

        val low = scored.filter { (it.percentage ?: 0.0) < 75.0 }
        val close = scored.filter { course ->
            val pct = course.percentage ?: 0.0
            pct >= 75.0 && (classesCanMiss(course) ?: Int.MAX_VALUE) <= 1
        }
        val severity = when {
            low.isNotEmpty() -> AttendanceSeverity.DANGER
            close.isNotEmpty() -> AttendanceSeverity.CAREFUL
            else -> AttendanceSeverity.SAFE
        }
        val overall = report.overallPercentage
            ?: weightedOverallPercentage(report.courses)
            ?: scored.mapNotNull { it.percentage }.average()
        val held = report.courses.sumOf { it.classesHeld ?: 0.0 }
        val attended = report.courses.sumOf { it.classesAttended ?: 0.0 }
        val hasTotals = held > 0.0
        return HomeAttendanceSummary(
            overallPercentage = overall,
            severity = severity,
            lowCourses = low,
            closeCourses = close,
            semesterLabel = report.semesterLabel,
            fetchedAt = report.fetchedAt,
            attendedClasses = if (hasTotals) attended else null,
            heldClasses = if (hasTotals) held else null,
            absentClasses = if (hasTotals) (held - attended).coerceAtLeast(0.0) else null,
            classesCanMiss = scored.mapNotNull { classesCanMiss(it) }.minOrNull(),
            courses = report.courses,
        )
    }

    /**
     * [seenAt] maps every previously observed feed key to the first time the
     * app saw it. It drives both NEW flags (key absent = unseen) and the
     * seven-day window for marks/grades announcements.
     */
    fun build(
        now: Long,
        attendance: AttendanceReport?,
        marks: MarksReport?,
        grades: GradesReport?,
        assignments: List<HomeAssignment>,
        seenAt: Map<String, Long>,
        siteCourseCount: Int? = null,
    ): HomeFeed {
        val updates = listOfNotNull(
            marksSummary(now, marks, seenAt),
            gradesSummary(now, grades, seenAt),
        ).sortedByDescending { it.eventAt }

        val assignmentFeed = assignmentItems(now, assignments, seenAt)

        val synced = listOfNotNull(
            attendance?.fetchedAt,
            marks?.fetchedAt,
            grades?.fetchedAt,
        ).maxOrNull()

        val summary = attendanceSummary(attendance)
        return HomeFeed(
            attendance = summary,
            assignments = assignmentFeed,
            updates = updates,
            lastSyncedAt = synced,
            overview = overview(
                now = now,
                attendance = attendance,
                summary = summary,
                grades = grades,
                assignments = assignments,
                siteCourseCount = siteCourseCount,
            ),
        )
    }

    private fun overview(
        now: Long,
        attendance: AttendanceReport?,
        summary: HomeAttendanceSummary?,
        grades: GradesReport?,
        assignments: List<HomeAssignment>,
        siteCourseCount: Int?,
    ): HomeOverview? {
        if (attendance == null && grades == null && assignments.isEmpty() && siteCourseCount == null) {
            return null
        }
        val courses = attendance?.courses.orEmpty()
        val pending = assignments.count { home ->
            val assignment = home.assignment
            if (assignment.isSubmitted) return@count false
            // Drafts in progress count even when overdue or undated.
            if (assignment.isDraft) return@count true
            val dueAt = parsePortalDate(assignment.dueDate)
            dueAt != null && dueAt >= now
        }
        return HomeOverview(
            courseCount = siteCourseCount ?: courses.size,
            atRiskCount = summary?.let { it.lowCourses.size + it.closeCourses.size } ?: 0,
            pendingAssignments = pending,
        )
    }

    private fun assignmentItems(
        now: Long,
        assignments: List<HomeAssignment>,
        seenAt: Map<String, Long>,
    ): List<HomeFeedItem.AssignmentUpdate> {
        val drafts = mutableListOf<HomeFeedItem.AssignmentUpdate>()
        val overdue = mutableListOf<HomeFeedItem.AssignmentUpdate>()
        val dueSoon = mutableListOf<HomeFeedItem.AssignmentUpdate>()
        val submitted = mutableListOf<HomeFeedItem.AssignmentUpdate>()
        val upcoming = mutableListOf<HomeFeedItem.AssignmentUpdate>()

        for (home in assignments) {
            val assignment = home.assignment
            val dueAt = parsePortalDate(assignment.dueDate)
            val openAt = parsePortalDate(assignment.openDate)

            when {
                assignment.isSubmitted -> {
                    val anchor = home.submittedAt ?: dueAt ?: openAt ?: continue
                    if (anchor < now - RECENT_WINDOW_MS) continue
                    val shownAt = anchor.coerceAtMost(now)
                    submitted += HomeFeedItem.AssignmentUpdate(
                        key = "submitted:${assignment.detailUrl}",
                        eventAt = shownAt,
                        isNew = false,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.SUBMITTED,
                        statusLabel = "SUBMITTED",
                        timeLabel = RelativeTime.elapsedLabel(now, shownAt),
                        detailUrl = assignment.detailUrl,
                    )
                }

                assignment.isDraft -> {
                    val key = "draft:${assignment.detailUrl}"
                    drafts += HomeFeedItem.AssignmentUpdate(
                        key = key,
                        eventAt = dueAt ?: openAt ?: now,
                        isNew = key !in seenAt,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.DRAFT,
                        statusLabel = "DRAFT · IN PROGRESS",
                        timeLabel = null,
                        detailUrl = assignment.detailUrl,
                    )
                }

                dueAt != null && dueAt >= now && dueAt - now <= DUE_WINDOW_MS -> {
                    val key = "due:${assignment.detailUrl}"
                    dueSoon += HomeFeedItem.AssignmentUpdate(
                        key = key,
                        eventAt = dueAt,
                        isNew = key !in seenAt,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.PENDING,
                        statusLabel = dueLabel(now, dueAt),
                        timeLabel = null,
                        detailUrl = assignment.detailUrl,
                    )
                }

                dueAt != null && dueAt < now && dueAt >= now - RECENT_WINDOW_MS -> {
                    val key = "due:${assignment.detailUrl}"
                    overdue += HomeFeedItem.AssignmentUpdate(
                        key = key,
                        eventAt = dueAt,
                        isNew = key !in seenAt,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.PENDING,
                        statusLabel = "OVERDUE · Due ${dayLabel(dueAt)}",
                        timeLabel = null,
                        detailUrl = assignment.detailUrl,
                    )
                }

                dueAt != null && dueAt > now + DUE_WINDOW_MS -> {
                    val key = "due:${assignment.detailUrl}"
                    upcoming += HomeFeedItem.AssignmentUpdate(
                        key = key,
                        eventAt = dueAt,
                        isNew = key !in seenAt,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.PENDING,
                        statusLabel = dueLabel(now, dueAt),
                        timeLabel = null,
                        detailUrl = assignment.detailUrl,
                    )
                }

                dueAt == null -> {
                    val releasedAt = openAt?.takeIf { open ->
                        open <= now && now - open <= RECENT_WINDOW_MS
                    } ?: continue
                    val key = "open:${assignment.detailUrl}"
                    dueSoon += HomeFeedItem.AssignmentUpdate(
                        key = key,
                        eventAt = releasedAt,
                        isNew = key !in seenAt,
                        title = assignment.title,
                        courseCode = home.courseCode,
                        status = HomeAssignmentStatus.PENDING,
                        statusLabel = "OPEN",
                        timeLabel = RelativeTime.elapsedLabel(now, releasedAt),
                        detailUrl = assignment.detailUrl,
                    )
                }
            }
        }

        val ordered = drafts.sortedBy { it.eventAt } +
            overdue.sortedByDescending { it.eventAt } +
            dueSoon.sortedBy { it.eventAt } +
            upcoming.sortedBy { it.eventAt } +
            submitted.sortedByDescending { it.eventAt }

        return ordered.take(MAX_ASSIGNMENTS)
    }

    private data class SummaryData(
        val key: String,
        val eventAt: Long,
        val isNew: Boolean,
        val semesterLabel: String,
        val courseCodes: List<String>,
        val memberKeys: List<String>,
    )

    /**
     * Collapses per-course entries into one announcement covering only the
     * entries first observed within the last seven days.
     */
    private fun summarize(
        kind: String,
        now: Long,
        semesterId: String,
        semesterLabel: String,
        entries: List<Triple<String, Long, String>>,
        seenAt: Map<String, Long>,
    ): SummaryData? {
        val recent = entries.filter { it.second >= now - RECENT_WINDOW_MS }
        if (recent.isEmpty()) return null
        val codes = recent.map { it.third }.distinct()
        val memberKeys = recent.map { it.first }.distinct()
        return SummaryData(
            key = "$kind-summary:$semesterId:${codes.joinToString(",")}",
            eventAt = recent.maxOf { it.second },
            isNew = memberKeys.any { it !in seenAt },
            semesterLabel = semesterLabel,
            courseCodes = codes,
            memberKeys = memberKeys,
        )
    }

    private fun marksSummary(
        now: Long,
        marks: MarksReport?,
        seenAt: Map<String, Long>,
    ): HomeFeedItem.MarksSummary? {
        val report = marks ?: return null
        val newestFirst = report.components.asReversed()
        val entries = mutableListOf<Triple<String, Long, String>>()
        report.courses.forEachIndexed { index, course ->
            val component = newestFirst.firstOrNull { candidate ->
                val cell = candidate.cells.getOrNull(index)
                cell != null && cell.status == MarkCellStatus.SCORE && cell.value != null
            } ?: return@forEachIndexed
            val cell = component.cells.getOrNull(index) ?: return@forEachIndexed
            val componentLabel = component.examName.ifBlank { component.examType }
                .ifBlank { "Marks" }
            val key = "marks:${report.semesterId}:$componentLabel:" +
                "${component.academicPeriod}:${course.code}:${cell.display}"
            entries += Triple(key, seenAt[key] ?: now, course.code)
        }
        val data = summarize(
            kind = "marks",
            now = now,
            semesterId = report.semesterId,
            semesterLabel = report.semesterLabel,
            entries = entries,
            seenAt = seenAt,
        ) ?: return null
        return HomeFeedItem.MarksSummary(
            key = data.key,
            eventAt = data.eventAt,
            isNew = data.isNew,
            memberKeys = data.memberKeys,
            semesterLabel = data.semesterLabel,
            courseCodes = data.courseCodes,
            courseCount = data.courseCodes.size,
        )
    }

    private fun gradesSummary(
        now: Long,
        grades: GradesReport?,
        seenAt: Map<String, Long>,
    ): HomeFeedItem.GradesSummary? {
        val report = grades ?: return null
        val entries = report.entries.map { entry ->
            val key = "grade:${report.semesterId}:${entry.courseCode}:${entry.grade}"
            Triple(key, seenAt[key] ?: now, entry.courseCode)
        }
        val data = summarize(
            kind = "grades",
            now = now,
            semesterId = report.semesterId,
            semesterLabel = report.semesterLabel,
            entries = entries,
            seenAt = seenAt,
        ) ?: return null
        return HomeFeedItem.GradesSummary(
            key = data.key,
            eventAt = data.eventAt,
            isNew = data.isNew,
            memberKeys = data.memberKeys,
            semesterLabel = data.semesterLabel,
            courseCodes = data.courseCodes,
            courseCount = data.courseCodes.size,
        )
    }

    fun dueLabel(now: Long, dueAt: Long): String {
        val time = SimpleDateFormat(PATTERN_TIME, Locale.US).format(dueAt)
        val dueDay = startOfDay(dueAt)
        val today = startOfDay(now)
        val days = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        return when (dueDay) {
            today -> "Due today · $time"
            days -> "Due tomorrow · $time"
            else -> "Due ${dayLabel(dueAt)} · $time"
        }
    }

    private fun dayLabel(time: Long): String =
        SimpleDateFormat(PATTERN_DAY, Locale.US).format(time)

    fun updatedLabel(now: Long, lastSyncedAt: Long?): String {
        if (lastSyncedAt == null) return "Not synced yet"
        return RelativeTime.updatedLabel(now, lastSyncedAt)
    }

    private fun startOfDay(time: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
