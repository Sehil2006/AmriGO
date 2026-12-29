package dev.aums.blink.ui

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.home.AttendanceSeverity
import dev.aums.blink.data.home.HomeAssignmentStatus
import dev.aums.blink.data.home.HomeAttendanceSummary
import dev.aums.blink.data.home.HomeFeedItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BlinkTabDotsTest {

    private fun course(
        code: String = "26AIE111",
        attended: Double = 25.0,
        held: Double = 30.0,
        percentage: Double = 83.33,
    ) = AttendanceCourse(
        code = code,
        name = "Course $code",
        type = "LEC",
        academicPeriod = "2026",
        examType = "INTERNAL",
        classesHeld = held,
        classesAttended = attended,
        percentage = percentage,
    )

    private fun attendance(
        severity: AttendanceSeverity = AttendanceSeverity.SAFE,
        overall: Double = 90.0,
        courses: List<AttendanceCourse> = listOf(course()),
    ) = HomeAttendanceSummary(
        overallPercentage = overall,
        severity = severity,
        lowCourses = emptyList(),
        closeCourses = emptyList(),
        semesterLabel = "Semester 2",
        fetchedAt = 1_000L,
        attendedClasses = 25.0,
        heldClasses = 30.0,
        absentClasses = 5.0,
        courses = courses,
    )

    private fun marksSummary(isNew: Boolean) = HomeFeedItem.MarksSummary(
        key = "marks-summary",
        eventAt = 1_000L,
        isNew = isNew,
        memberKeys = listOf("marks:1"),
        semesterLabel = "Semester 2",
        courseCodes = listOf("26AIE115"),
        courseCount = 1,
    )

    private fun gradesSummary(isNew: Boolean) = HomeFeedItem.GradesSummary(
        key = "grades-summary",
        eventAt = 1_000L,
        isNew = isNew,
        memberKeys = listOf("grade:1"),
        semesterLabel = "Semester 2",
        courseCodes = listOf("26AIE115"),
        courseCount = 1,
    )

    private fun assignmentUpdate(isNew: Boolean) = HomeFeedItem.AssignmentUpdate(
        key = "due:lab",
        eventAt = 1_000L,
        isNew = isNew,
        title = "Lab Sheet 1",
        courseCode = "26AIE115",
        status = HomeAssignmentStatus.PENDING,
        statusLabel = "Due today",
        timeLabel = null,
        detailUrl = "https://example.test/lab",
    )

    @Test
    fun `no cached signals means no dots`() {
        assertEquals(
            emptySet<BlinkTab>(),
            blinkTabDots(
                attendance = null,
                updates = emptyList(),
                incompleteAssignmentKeys = emptySet(),
            ),
        )
        assertEquals(
            emptySet<BlinkTab>(),
            blinkTabDots(
                attendance = attendance(),
                updates = listOf(marksSummary(isNew = false), gradesSummary(isNew = false)),
                incompleteAssignmentKeys = emptySet(),
            ),
        )
    }

    @Test
    fun `first attendance report is a baseline and does not light the dot`() {
        val summary = attendance(AttendanceSeverity.DANGER, overall = 60.0)
        val signals = blinkTabDotSignals(summary, emptyList(), emptySet())
        val reconciled = reconcileTabDotAcks(signals, emptyMap())

        assertEquals(signals.getValue(BlinkTab.Attendance), reconciled[BlinkTab.Attendance])
        assertEquals(emptySet<BlinkTab>(), visibleTabDots(signals, reconciled))
        assertEquals(
            emptySet<BlinkTab>(),
            blinkTabDots(summary, emptyList(), emptySet()),
        )
    }

    @Test
    fun `attendance dot lights only when cached attendance values change`() {
        val first = attendance()
        val baselineSignals = blinkTabDotSignals(first, emptyList(), emptySet())
        val baseline = reconcileTabDotAcks(baselineSignals, emptyMap())

        // Same values with a newer fetch time are not an update.
        val refreshedSignals = blinkTabDotSignals(
            first.copy(fetchedAt = 9_999L),
            emptyList(),
            emptySet(),
        )
        assertEquals(
            baselineSignals[BlinkTab.Attendance],
            refreshedSignals[BlinkTab.Attendance],
        )
        assertEquals(emptySet<BlinkTab>(), visibleTabDots(refreshedSignals, baseline))

        // Any changed course value lights the dot, even while still SAFE.
        val changed = first.copy(
            overallPercentage = 93.0,
            courses = listOf(course(attended = 26.0, held = 31.0, percentage = 83.87)),
        )
        val changedSignals = blinkTabDotSignals(changed, emptyList(), emptySet())
        assertEquals(
            setOf(BlinkTab.Attendance),
            visibleTabDots(changedSignals, baseline),
        )

        // Checking Attendance records the changed values and clears the dot.
        val afterVisit = mapOf(
            BlinkTab.Attendance to changedSignals.getValue(BlinkTab.Attendance),
        )
        assertEquals(emptySet<BlinkTab>(), visibleTabDots(changedSignals, afterVisit))

        // A later value change relights it.
        val next = changed.copy(
            overallPercentage = 94.0,
            courses = listOf(course(attended = 27.0, held = 32.0, percentage = 84.38)),
        )
        assertEquals(
            setOf(BlinkTab.Attendance),
            visibleTabDots(
                blinkTabDotSignals(next, emptyList(), emptySet()),
                afterVisit,
            ),
        )
    }

    @Test
    fun `attendance dot does not depend on severity thresholds`() {
        val initial = attendance(AttendanceSeverity.DANGER, overall = 60.0)
        val baseline = reconcileTabDotAcks(
            blinkTabDotSignals(initial, emptyList(), emptySet()),
            emptyMap(),
        )

        val unchanged = attendance(AttendanceSeverity.DANGER, overall = 60.0)
        assertEquals(
            emptySet<BlinkTab>(),
            visibleTabDots(
                blinkTabDotSignals(unchanged, emptyList(), emptySet()),
                baseline,
            ),
        )

        val recovered = attendance(AttendanceSeverity.SAFE, overall = 88.0)
        assertEquals(
            setOf(BlinkTab.Attendance),
            visibleTabDots(
                blinkTabDotSignals(recovered, emptyList(), emptySet()),
                baseline,
            ),
        )
    }

    @Test
    fun `sites dot stays lit while incomplete assignment keys exist`() {
        val keys = setOf("site-1|https://example.test/a1")
        val signals = blinkTabDotSignals(null, emptyList(), keys)
        val acknowledged = mapOf(BlinkTab.Sites to signals.getValue(BlinkTab.Sites))

        // Viewing Sites does not clear the pill dot while course-list dots remain.
        assertEquals(
            setOf(BlinkTab.Sites),
            visibleTabDots(signals, acknowledged),
        )
        assertEquals(
            setOf(BlinkTab.Sites),
            blinkTabDots(
                attendance = null,
                updates = emptyList(),
                incompleteAssignmentKeys = keys,
                acknowledged = acknowledged,
            ),
        )
        // Once no incomplete assignments remain, the dot goes away.
        assertEquals(
            emptySet<BlinkTab>(),
            blinkTabDots(
                attendance = null,
                updates = emptyList(),
                incompleteAssignmentKeys = emptySet(),
                acknowledged = acknowledged,
            ),
        )
    }

    @Test
    fun `marks dot appears only for unseen marks or grades cache diff`() {
        assertEquals(
            setOf(BlinkTab.Marks),
            blinkTabDots(null, listOf(marksSummary(isNew = true)), emptySet()),
        )
        assertEquals(
            setOf(BlinkTab.Marks),
            blinkTabDots(null, listOf(gradesSummary(isNew = true)), emptySet()),
        )
        assertEquals(
            emptySet<BlinkTab>(),
            blinkTabDots(null, listOf(assignmentUpdate(isNew = true)), emptySet()),
        )
    }

    @Test
    fun `signals combine across tabs`() {
        assertEquals(
            setOf(BlinkTab.Attendance, BlinkTab.Marks, BlinkTab.Sites),
            visibleTabDots(
                blinkTabDotSignals(
                    attendance = attendance(AttendanceSeverity.DANGER),
                    updates = listOf(marksSummary(isNew = true)),
                    incompleteAssignmentKeys = setOf("site-1"),
                ),
                emptyMap(),
            ),
        )
    }

    @Test
    fun `acknowledging attendance or marks hides only that dot`() {
        val signals = blinkTabDotSignals(
            attendance = attendance(AttendanceSeverity.CAREFUL),
            updates = listOf(marksSummary(isNew = true)),
            incompleteAssignmentKeys = setOf("site-1|https://example.test/a1"),
        )
        val acknowledged = mapOf(
            BlinkTab.Attendance to signals.getValue(BlinkTab.Attendance),
            BlinkTab.Marks to signals.getValue(BlinkTab.Marks),
        )

        assertEquals(
            setOf(BlinkTab.Sites),
            visibleTabDots(signals, acknowledged),
        )
    }

    @Test
    fun `reconcile drops stale and sites acknowledgements and seeds attendance`() {
        val first = attendance()
        val signals = blinkTabDotSignals(first, emptyList(), emptySet())

        assertEquals(
            mapOf(BlinkTab.Attendance to signals.getValue(BlinkTab.Attendance)),
            reconcileTabDotAcks(
                signals,
                mapOf(
                    BlinkTab.Sites to "old-site-signal",
                    BlinkTab.Marks to "old-marks-signal",
                ),
            ),
        )

        // A legacy severity-only attendance acknowledgement is replaced by the
        // current value snapshot as baseline, so updating the app does not
        // light a spurious dot.
        val legacy = mapOf(BlinkTab.Attendance to "CAREFUL|Semester 2|8667|low:|close:")
        val migrated = reconcileTabDotAcks(signals, legacy)
        assertEquals(
            mapOf(BlinkTab.Attendance to signals.getValue(BlinkTab.Attendance)),
            migrated,
        )
        assertEquals(emptySet<BlinkTab>(), visibleTabDots(signals, migrated))

        // An old attendance snapshot is kept when values change so the dot
        // stays lit until Attendance is opened; syncing the reconciliation
        // back into state must not re-seed the changed signal as a baseline.
        val changed = first.copy(overallPercentage = 91.0)
        val changedSignals = blinkTabDotSignals(changed, emptyList(), emptySet())
        val oldAcks = mapOf(
            BlinkTab.Attendance to signals.getValue(BlinkTab.Attendance),
        )
        val reconciled = reconcileTabDotAcks(changedSignals, oldAcks)
        assertEquals(oldAcks, reconciled)
        assertEquals(
            setOf(BlinkTab.Attendance),
            visibleTabDots(changedSignals, reconciled),
        )
        // Recomputing after state sync still shows the dot.
        assertEquals(
            setOf(BlinkTab.Attendance),
            visibleTabDots(changedSignals, reconcileTabDotAcks(changedSignals, reconciled)),
        )
        // Opening Attendance records the new snapshot and clears the dot.
        val checked = mapOf(
            BlinkTab.Attendance to changedSignals.getValue(BlinkTab.Attendance),
        )
        assertEquals(
            emptySet<BlinkTab>(),
            visibleTabDots(changedSignals, reconcileTabDotAcks(changedSignals, checked)),
        )
    }
}
