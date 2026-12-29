package dev.aums.blink.data.cache

import dev.aums.blink.data.sites.AssignmentDetail
import dev.aums.blink.data.sites.AssignmentStatusEntry
import dev.aums.blink.data.sites.AssignmentSummary
import dev.aums.blink.data.sites.CourseSite
import dev.aums.blink.data.sites.IncompleteAssignments
import dev.aums.blink.data.sites.InstructionLink
import dev.aums.blink.data.sites.ResourceDirectory
import dev.aums.blink.data.sites.ResourceEntry
import dev.aums.blink.data.sites.SiteAttachment
import dev.aums.blink.data.sites.SiteListInfo
import dev.aums.blink.data.sites.SiteTerm
import dev.aums.blink.data.sites.SiteTermOrder
import dev.aums.blink.data.sites.SiteToolLinks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Maps Sites domain models to Room cache tables. Every query is scoped by the
 * normalized account key so caches never mix students.
 */
class SitesCache(private val dao: SitesDao) {

    /**
     * Sites (and exact assignments) that currently have unsubmitted work in
     * the cached assignment lists (Draft / Not Started / anything not Submitted).
     */
    fun observeIncompleteAssignments(accountKey: String): Flow<IncompleteAssignments> =
        dao.observeAssignmentStatuses(accountKey).map { rows ->
            SiteListInfo.incompleteAssignments(
                rows.map { row ->
                    AssignmentStatusEntry(
                        siteId = row.siteId,
                        status = row.status,
                        title = row.title,
                        detailUrl = row.detailUrl,
                    )
                },
            )
        }.distinctUntilChanged()

    /**
     * Course-code -> course-name lookup across Attendance (preferred) and
     * Grades caches, so the Sites list can show course names under the codes.
     */
    fun observeCourseNames(accountKey: String): Flow<Map<String, String>> =
        combine(
            dao.observeAttendanceCourseNames(accountKey),
            dao.observeGradeCourseNames(accountKey),
        ) { attendance, grades ->
            SiteListInfo.mergeCourseNames(
                attendance = attendance.map { row -> row.code to row.name },
                grades = grades.map { row -> row.code to row.name },
            )
        }.distinctUntilChanged()

    suspend fun getTerms(accountKey: String): List<SiteTerm> {
        val sites = dao.getSites(accountKey)
        if (sites.isEmpty()) return emptyList()
        val byTerm = linkedMapOf<String, MutableList<CourseSite>>()
        for (entity in sites) {
            val list = byTerm.getOrPut(entity.termTitle) { mutableListOf() }
            list += CourseSite(
                id = entity.siteId,
                title = entity.title,
                courseCode = entity.courseCode,
                termTitle = entity.termTitle,
            )
        }
        return SiteTermOrder.order(
            byTerm.map { (title, termSites) -> SiteTerm(title = title, sites = termSites) },
        )
    }

    suspend fun replaceTerms(accountKey: String, terms: List<SiteTerm>) {
        val entities = mutableListOf<CachedSiteEntity>()
        terms.forEachIndexed { termOrder, term ->
            term.sites.forEachIndexed { siteOrder, site ->
                entities += CachedSiteEntity(
                    accountKey = accountKey,
                    siteId = site.id,
                    title = site.title,
                    courseCode = site.courseCode,
                    termTitle = term.title,
                    termOrder = termOrder,
                    siteOrder = siteOrder,
                )
            }
        }
        dao.replaceSites(accountKey, entities)
    }

    suspend fun getTools(accountKey: String, siteId: String): SiteToolLinks? =
        dao.getTools(accountKey, siteId)?.let { entity ->
            SiteToolLinks(
                resourcesUrl = entity.resourcesUrl,
                assignmentsUrl = entity.assignmentsUrl,
            )
        }

    suspend fun saveTools(accountKey: String, siteId: String, tools: SiteToolLinks) {
        dao.insertTools(
            CachedSiteToolsEntity(
                accountKey = accountKey,
                siteId = siteId,
                resourcesUrl = tools.resourcesUrl,
                assignmentsUrl = tools.assignmentsUrl,
                fetchedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getResourceDirectory(
        accountKey: String,
        siteId: String,
        path: String = "",
    ): ResourceDirectory? {
        val cleanPath = path.trim('/')
        val dir = dao.getResourceDir(accountKey, siteId, cleanPath) ?: return null
        val entries = dao.getResourceEntries(accountKey, siteId, cleanPath).map { entity ->
            ResourceEntry(
                name = entity.name,
                url = entity.url,
                relativePath = entity.relativePath,
                isFolder = entity.isFolder,
            )
        }
        return ResourceDirectory(
            path = cleanPath,
            url = dir.url,
            entries = entries,
            fetchedAt = dir.fetchedAt,
        )
    }

    suspend fun saveResourceDirectory(
        accountKey: String,
        siteId: String,
        directory: ResourceDirectory,
    ) {
        val cleanPath = directory.path.trim('/')
        val entities = directory.entries.mapIndexed { index, entry ->
            CachedResourceEntryEntity(
                accountKey = accountKey,
                siteId = siteId,
                directoryPath = cleanPath,
                position = index,
                name = entry.name,
                url = entry.url,
                relativePath = entry.relativePath,
                isFolder = entry.isFolder,
            )
        }
        dao.replaceResourceDirectory(
            dir = CachedResourceDirectoryEntity(
                accountKey = accountKey,
                siteId = siteId,
                directoryPath = cleanPath,
                url = directory.url,
                fetchedAt = directory.fetchedAt,
            ),
            entries = entities,
        )
    }

    suspend fun getAssignments(accountKey: String, siteId: String): List<AssignmentSummary>? {
        dao.getAssignmentsMeta(accountKey, siteId) ?: return null
        return dao.getAssignmentSummaries(accountKey, siteId).map { entity ->
            AssignmentSummary(
                title = entity.title,
                status = entity.status,
                openDate = entity.openDate,
                dueDate = entity.dueDate,
                detailUrl = entity.detailUrl,
            )
        }
    }

    suspend fun saveAssignments(
        accountKey: String,
        siteId: String,
        assignments: List<AssignmentSummary>,
    ) {
        val entities = assignments.mapIndexed { index, assignment ->
            CachedAssignmentSummaryEntity(
                accountKey = accountKey,
                siteId = siteId,
                position = index,
                title = assignment.title,
                status = assignment.status,
                openDate = assignment.openDate,
                dueDate = assignment.dueDate,
                detailUrl = assignment.detailUrl,
            )
        }
        dao.replaceAssignments(
            meta = CachedAssignmentsMetaEntity(
                accountKey = accountKey,
                siteId = siteId,
                fetchedAt = System.currentTimeMillis(),
            ),
            assignments = entities,
        )
    }

    suspend fun getAssignmentDetail(accountKey: String, detailUrl: String): AssignmentDetail? {
        val entity = dao.getAssignmentDetail(accountKey, detailUrl) ?: return null
        val attachments = dao.getAssignmentAttachments(accountKey, detailUrl)
        val instructionLinks = dao.getAssignmentInstructionLinks(accountKey, detailUrl)
        return AssignmentDetail(
            sourceUrl = entity.detailUrl,
            title = entity.title,
            status = entity.status,
            dueDate = entity.dueDate,
            submittedDate = entity.submittedDate,
            submittedBy = entity.submittedBy,
            resubmissionsAllowed = entity.resubmissionsAllowed,
            acceptResubmissionUntil = entity.acceptResubmissionUntil,
            gradeScale = entity.gradeScale,
            instructions = entity.instructions,
            instructionLinks = instructionLinks.map { link ->
                InstructionLink(text = link.text, url = link.url)
            },
            additionalResources = attachments
                .filter { it.kind == ATTACHMENT_ADDITIONAL }
                .map { it.toModel() },
            submissionAttachments = attachments
                .filter { it.kind == ATTACHMENT_SUBMISSION }
                .map { it.toModel() },
            submissionText = entity.submissionText,
            allowTextSubmission = entity.allowTextSubmission,
            canSubmit = entity.canSubmit,
            submissionForm = null,
        )
    }

    suspend fun saveAssignmentDetail(accountKey: String, detail: AssignmentDetail) {
        val additional = detail.additionalResources.mapIndexed { index, attachment ->
            CachedAssignmentAttachmentEntity(
                accountKey = accountKey,
                detailUrl = detail.sourceUrl,
                kind = ATTACHMENT_ADDITIONAL,
                position = index,
                name = attachment.name,
                url = attachment.url,
                meta = attachment.meta,
            )
        }
        val submission = detail.submissionAttachments.mapIndexed { index, attachment ->
            CachedAssignmentAttachmentEntity(
                accountKey = accountKey,
                detailUrl = detail.sourceUrl,
                kind = ATTACHMENT_SUBMISSION,
                position = index,
                name = attachment.name,
                url = attachment.url,
                meta = attachment.meta,
            )
        }
        val instructionLinks = detail.instructionLinks.mapIndexed { index, link ->
            CachedAssignmentInstructionLinkEntity(
                accountKey = accountKey,
                detailUrl = detail.sourceUrl,
                position = index,
                text = link.text,
                url = link.url,
            )
        }
        dao.replaceAssignmentDetail(
            detail = CachedAssignmentDetailEntity(
                accountKey = accountKey,
                detailUrl = detail.sourceUrl,
                title = detail.title,
                status = detail.status,
                dueDate = detail.dueDate,
                submittedDate = detail.submittedDate,
                submittedBy = detail.submittedBy,
                resubmissionsAllowed = detail.resubmissionsAllowed,
                acceptResubmissionUntil = detail.acceptResubmissionUntil,
                gradeScale = detail.gradeScale,
                instructions = detail.instructions,
                submissionText = detail.submissionText,
                allowTextSubmission = detail.allowTextSubmission,
                canSubmit = detail.canSubmit,
                fetchedAt = System.currentTimeMillis(),
            ),
            attachments = additional + submission,
            instructionLinks = instructionLinks,
        )
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    private fun CachedAssignmentAttachmentEntity.toModel(): SiteAttachment =
        SiteAttachment(name = name, url = url, meta = meta)

    private companion object {
        const val ATTACHMENT_ADDITIONAL = "additional"
        const val ATTACHMENT_SUBMISSION = "submission"
    }
}
