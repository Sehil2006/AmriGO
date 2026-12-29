package dev.aums.blink.data.sites

data class CourseSite(
    val id: String,
    val title: String,
    val courseCode: String?,
    val termTitle: String,
    val resourcesToolUrl: String? = null,
    val assignmentsToolUrl: String? = null,
) {
    /** Title for display: course-code sites hide the program/branch prefix. */
    val displayTitle: String
        get() = courseCode ?: title
}

data class SiteTerm(
    val title: String,
    val sites: List<CourseSite>,
)

data class SiteToolLinks(
    val resourcesUrl: String?,
    val assignmentsUrl: String?,
)

data class ResourceEntry(
    val name: String,
    val url: String,
    val relativePath: String,
    val isFolder: Boolean,
)

data class ResourceDirectory(
    val path: String,
    val url: String,
    val entries: List<ResourceEntry>,
    val fetchedAt: Long,
)

/** One cached assignment status row used for the Sites-list indicators. */
data class AssignmentStatusEntry(
    val siteId: String,
    val status: String,
    val title: String = "",
    val detailUrl: String = "",
)

/**
 * Incomplete-assignment evidence used by the Sites list and floating tab dot:
 * [siteIds] drives per-course dots/order, while [keys] identifies the exact
 * assignments so acknowledging the tab clears the dot until a different
 * assignment becomes incomplete.
 */
data class IncompleteAssignments(
    val siteIds: Set<String> = emptySet(),
    val keys: Set<String> = emptySet(),
)

data class AssignmentSummary(
    val title: String,
    val status: String,
    val openDate: String,
    val dueDate: String,
    val detailUrl: String,
) {
    val isSubmitted: Boolean
        get() = status.trim().startsWith("Submitted", ignoreCase = true)

    val isDraft: Boolean
        get() = status.contains("Draft", ignoreCase = true)
}

data class SiteAttachment(
    val name: String,
    val url: String,
    val meta: String? = null,
    /** Sakai attachment id when the page offers a Remove action for this file. */
    val removeId: String? = null,
)

/**
 * A real link found inside the assignment instructions HTML: the visible
 * anchor label (`Questions here`) and its resolved destination URL.
 */
data class InstructionLink(
    val text: String,
    val url: String,
)

data class SubmissionForm(
    val actionUrl: String,
    val fields: Map<String, String>,
    val hasTextarea: Boolean,
    val textareaName: String?,
    val textareaValue: String,
    val hasFileInput: Boolean,
    val csrfToken: String?,
    val isConfirmation: Boolean,
)

data class AssignmentDetail(
    val sourceUrl: String,
    val title: String,
    val status: String,
    val dueDate: String?,
    val submittedDate: String?,
    val submittedBy: String?,
    val resubmissionsAllowed: String?,
    val acceptResubmissionUntil: String?,
    val gradeScale: String?,
    val instructions: String,
    val instructionLinks: List<InstructionLink> = emptyList(),
    val additionalResources: List<SiteAttachment>,
    val submissionAttachments: List<SiteAttachment>,
    val submissionText: String,
    val allowTextSubmission: Boolean,
    val canSubmit: Boolean,
    val submissionForm: SubmissionForm? = null,
    val actionErrors: List<String> = emptyList(),
)

data class SiteUploadFile(
    val name: String,
    val mimeType: String?,
    val bytes: ByteArray,
)

data class SiteBinary(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
)

enum class SitesError {
    NETWORK,
    PORTAL_CHANGED,
    SESSION_EXPIRED,
    SESSION_CONFLICT,
    NOT_FOUND,
    ACTION_REJECTED,
    UNKNOWN,
}

sealed interface SitesApiResult<out T> {
    data class Success<T>(val value: T) : SitesApiResult<T>
    data class Failure(
        val error: SitesError,
        val message: String? = null,
    ) : SitesApiResult<Nothing>
    data object SessionExpired : SitesApiResult<Nothing>
    data object SessionConflict : SitesApiResult<Nothing>
}
