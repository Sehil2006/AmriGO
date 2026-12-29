package dev.aums.blink.data.home

import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.data.sites.AssignmentSummary

enum class AttendanceSeverity {
    SAFE,
    CAREFUL,
    DANGER,
}

/**
 * Attendance card data for Home. [lowCourses] are below 75% (danger state);
 * [closeCourses] are at or above 75% but one miss away from dropping below
 * (careful state). Empty both means safe.
 */
data class HomeAttendanceSummary(
    val overallPercentage: Double?,
    val severity: AttendanceSeverity,
    val lowCourses: List<AttendanceCourse>,
    val closeCourses: List<AttendanceCourse>,
    val semesterLabel: String,
    val fetchedAt: Long,
    val attendedClasses: Double? = null,
    val heldClasses: Double? = null,
    val absentClasses: Double? = null,
    val classesCanMiss: Int? = null,
    /** Full course rows so attendance cache changes in any course can be detected. */
    val courses: List<AttendanceCourse> = emptyList(),
)

/** At-a-glance semester counters shown as compact tiles on Home. */
data class HomeOverview(
    val courseCount: Int,
    val atRiskCount: Int,
    val pendingAssignments: Int,
)

/** One assignment from the current term's course sites, with its site context. */
data class HomeAssignment(
    val siteId: String,
    val courseCode: String,
    val assignment: AssignmentSummary,
    /** Exact submission time from the assignment detail page when known. */
    val submittedAt: Long? = null,
)

enum class HomeAssignmentStatus {
    SUBMITTED,
    DRAFT,
    PENDING,
}

sealed interface HomeFeedItem {
    val key: String
    val eventAt: Long
    val isNew: Boolean

    /**
     * Underlying per-course keys recorded in the seen table so first-seen
     * timestamps stay accurate even when the card is a summary.
     */
    val memberKeys: List<String>
        get() = listOf(key)

    data class AssignmentUpdate(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        val title: String,
        val courseCode: String,
        val status: HomeAssignmentStatus,
        val statusLabel: String,
        val timeLabel: String?,
        val detailUrl: String,
    ) : HomeFeedItem

    data class MarksSummary(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        override val memberKeys: List<String>,
        val semesterLabel: String,
        val courseCodes: List<String>,
        val courseCount: Int,
    ) : HomeFeedItem

    data class GradesSummary(
        override val key: String,
        override val eventAt: Long,
        override val isNew: Boolean,
        override val memberKeys: List<String>,
        val semesterLabel: String,
        val courseCodes: List<String>,
        val courseCount: Int,
    ) : HomeFeedItem
}

data class HomeFeed(
    val attendance: HomeAttendanceSummary?,
    /** All assignment updates grouped together (drafts, overdue, pending, submitted). */
    val assignments: List<HomeFeedItem.AssignmentUpdate>,
    /** Marks/grades summary announcements, newest first. */
    val updates: List<HomeFeedItem>,
    val lastSyncedAt: Long?,
    val overview: HomeOverview? = null,
)

data class HomeUiState(
    val profile: StudentProfile? = null,
    val photo: ByteArray? = null,
    val attendance: HomeAttendanceSummary? = null,
    val overview: HomeOverview? = null,
    val assignments: List<HomeFeedItem.AssignmentUpdate> = emptyList(),
    val updates: List<HomeFeedItem> = emptyList(),
    val lastSyncedAt: Long? = null,
    val isSyncing: Boolean = true,
    val isRefreshing: Boolean = false,
    val isInitialLoading: Boolean = true,
)
