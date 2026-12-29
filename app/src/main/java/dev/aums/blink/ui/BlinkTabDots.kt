package dev.aums.blink.ui

import dev.aums.blink.data.home.HomeAttendanceSummary
import dev.aums.blink.data.home.HomeFeedItem

/**
 * Floating-pill notification dots, derived from cached data:
 * - Attendance: the cached attendance values changed from the last checked
 *   snapshot (any course count/percentage, totals, or overall percentage).
 *   The first observed report is only the baseline; opening Attendance records
 *   the current values so the dot clears until the portal reports a change.
 * - Marks: the seen-cache diff on the Home feed reports new marks or grades.
 *   Opening Marks acknowledges the current signal.
 * - Sites: the cached assignment-status flow has incomplete assignments. This
 *   dot stays lit for as long as any course-list assignment dot remains.
 */
internal fun blinkTabDots(
    attendance: HomeAttendanceSummary?,
    updates: List<HomeFeedItem>,
    incompleteAssignmentKeys: Set<String>,
    acknowledged: Map<BlinkTab, String> = emptyMap(),
): Set<BlinkTab> {
    val signals = blinkTabDotSignals(attendance, updates, incompleteAssignmentKeys)
    return visibleTabDots(
        signals = signals,
        acknowledged = reconcileTabDotAcks(signals, acknowledged),
    )
}

internal fun blinkTabDotSignals(
    attendance: HomeAttendanceSummary?,
    updates: List<HomeFeedItem>,
    incompleteAssignmentKeys: Set<String>,
): Map<BlinkTab, String> = buildMap {
    if (attendance != null) {
        put(BlinkTab.Attendance, attendanceDotSignal(attendance))
    }
    marksDotSignal(updates)?.let { signal ->
        put(BlinkTab.Marks, signal)
    }
    if (incompleteAssignmentKeys.isNotEmpty()) {
        put(BlinkTab.Sites, incompleteAssignmentKeys.sorted().joinToString("\n"))
    }
}

/**
 * Reconciles stored acknowledgements with the current signals:
 * - Attendance keeps its last-checked/baseline snapshot even when the values
 *   change, so the dot stays lit until Attendance is actually opened and the
 *   snapshot is replaced. This also preserves the very first report as the
 *   baseline (hidden) instead of treating initial cache load as an update.
 * - Marks drops stale acknowledgements when the unseen diff disappears or
 *   changes, so a later recurrence lights the dot again.
 * - Sites is never acknowledged; its pill dot follows the course-list dots.
 */
internal fun reconcileTabDotAcks(
    signals: Map<BlinkTab, String>,
    acknowledged: Map<BlinkTab, String>,
): Map<BlinkTab, String> {
    val next = acknowledged
        .filter { (tab, signal) ->
            when (tab) {
                // Snapshots written by the old severity-only signal cannot be
                // compared with the value snapshot; treat them as absent so
                // the current report becomes the baseline without a spurious
                // dot after an app update.
                BlinkTab.Attendance -> signal.startsWith(ATTENDANCE_SIGNAL_PREFIX)
                BlinkTab.Marks -> signals[tab] == signal
                else -> false
            }
        }
        .toMutableMap()
    val attendanceSignal = signals[BlinkTab.Attendance]
    if (attendanceSignal != null && BlinkTab.Attendance !in next) {
        next[BlinkTab.Attendance] = attendanceSignal
    }
    return next
}

internal fun visibleTabDots(
    signals: Map<BlinkTab, String>,
    acknowledged: Map<BlinkTab, String>,
): Set<BlinkTab> = signals
    .filter { (tab, signal) ->
        // Sites stays lit until the course-list dots disappear; Attendance
        // and Marks clear as soon as the student has checked the tab.
        tab == BlinkTab.Sites || acknowledged[tab] != signal
    }
    .keys

private const val ATTENDANCE_SIGNAL_PREFIX = "attendance-v2|"

private fun attendanceDotSignal(summary: HomeAttendanceSummary): String = buildString {
    append(ATTENDANCE_SIGNAL_PREFIX)
    append(summary.semesterLabel)
    append('|')
    append(summary.overallPercentage)
    append('|')
    append(summary.attendedClasses)
    append('/')
    append(summary.heldClasses)
    append('|')
    append(summary.severity.name)
    append("|courses:")
    summary.courses
        .sortedWith(
            compareBy(
                { course -> course.code },
                { course -> course.name },
                { course -> course.type },
                { course -> course.academicPeriod },
                { course -> course.examType },
            ),
        )
        .forEach { course ->
            append(course.code)
            append(':')
            append(course.classesAttended)
            append('/')
            append(course.classesHeld)
            append(':')
            append(course.percentage)
            append(',')
        }
    append("|low:")
    summary.lowCourses.sortedBy { course -> course.code }.forEach { course ->
        append(course.code)
        append(':')
        append(course.percentage)
        append(':')
        append(course.classesAttended)
        append('/')
        append(course.classesHeld)
        append(',')
    }
    append("|close:")
    summary.closeCourses.sortedBy { course -> course.code }.forEach { course ->
        append(course.code)
        append(':')
        append(course.percentage)
        append(':')
        append(course.classesAttended)
        append('/')
        append(course.classesHeld)
        append(',')
    }
}

private fun marksDotSignal(updates: List<HomeFeedItem>): String? {
    val unseen = updates.filter { item ->
        item.isNew &&
            (item is HomeFeedItem.MarksSummary || item is HomeFeedItem.GradesSummary)
    }
    if (unseen.isEmpty()) return null
    return unseen
        .sortedBy { item -> item.key }
        .joinToString("|") { item ->
            buildString {
                append(item.key)
                append('@')
                append(item.eventAt)
                append(':')
                append(item.memberKeys.sorted().joinToString(","))
            }
        }
}
