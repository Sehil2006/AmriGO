package dev.aums.blink.data.cache

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "sites",
    primaryKeys = ["account_key", "site_id"],
)
data class CachedSiteEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "course_code") val courseCode: String?,
    @ColumnInfo(name = "term_title") val termTitle: String,
    @ColumnInfo(name = "term_order") val termOrder: Int,
    @ColumnInfo(name = "site_order") val siteOrder: Int,
)

@Entity(
    tableName = "site_tools",
    primaryKeys = ["account_key", "site_id"],
)
data class CachedSiteToolsEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "resources_url") val resourcesUrl: String?,
    @ColumnInfo(name = "assignments_url") val assignmentsUrl: String?,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "site_resource_dirs",
    primaryKeys = ["account_key", "site_id", "directory_path"],
)
data class CachedResourceDirectoryEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "directory_path") val directoryPath: String,
    @ColumnInfo(name = "url") val url: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "site_resources",
    primaryKeys = ["account_key", "site_id", "directory_path", "position"],
)
data class CachedResourceEntryEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "directory_path") val directoryPath: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "url") val url: String,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "is_folder") val isFolder: Boolean,
)

@Entity(
    tableName = "site_assignments_meta",
    primaryKeys = ["account_key", "site_id"],
)
data class CachedAssignmentsMetaEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "site_assignments",
    primaryKeys = ["account_key", "site_id", "position"],
)
data class CachedAssignmentSummaryEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "open_date") val openDate: String,
    @ColumnInfo(name = "due_date") val dueDate: String,
    @ColumnInfo(name = "detail_url") val detailUrl: String,
)

@Entity(
    tableName = "site_assignment_details",
    primaryKeys = ["account_key", "detail_url"],
)
data class CachedAssignmentDetailEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "detail_url") val detailUrl: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "due_date") val dueDate: String?,
    @ColumnInfo(name = "submitted_date") val submittedDate: String?,
    @ColumnInfo(name = "submitted_by") val submittedBy: String?,
    @ColumnInfo(name = "resubmissions_allowed") val resubmissionsAllowed: String?,
    @ColumnInfo(name = "accept_resubmission_until") val acceptResubmissionUntil: String?,
    @ColumnInfo(name = "grade_scale") val gradeScale: String?,
    @ColumnInfo(name = "instructions") val instructions: String,
    @ColumnInfo(name = "submission_text") val submissionText: String,
    @ColumnInfo(name = "allow_text_submission") val allowTextSubmission: Boolean,
    @ColumnInfo(name = "can_submit") val canSubmit: Boolean,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)

@Entity(
    tableName = "site_assignment_attachments",
    primaryKeys = ["account_key", "detail_url", "kind", "position"],
)
data class CachedAssignmentAttachmentEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "detail_url") val detailUrl: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "url") val url: String,
    @ColumnInfo(name = "meta") val meta: String?,
)

@Entity(
    tableName = "site_assignment_instruction_links",
    primaryKeys = ["account_key", "detail_url", "position"],
)
data class CachedAssignmentInstructionLinkEntity(
    @ColumnInfo(name = "account_key") val accountKey: String,
    @ColumnInfo(name = "detail_url") val detailUrl: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "text") val text: String,
    @ColumnInfo(name = "url") val url: String,
)

/** Projection of `site_assignments` used for the Sites-list incomplete dot. */
data class CachedAssignmentStatusRow(
    @ColumnInfo(name = "site_id") val siteId: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "title") val title: String = "",
    @ColumnInfo(name = "detail_url") val detailUrl: String = "",
)

/** Projection of course code/name rows from Attendance and Grades caches. */
data class CachedCourseNameRow(
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "name") val name: String,
)
