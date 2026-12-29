package dev.aums.blink.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SitesDao {

    // --- Sites list ---------------------------------------------------------

    /**
     * Every cached assignment status for the account. Observed by the Sites
     * list to keep the Spark "incomplete assignment" dot current as Home or
     * a course page refreshes the assignment cache.
     */
    @Query(
        "SELECT site_id, status, title, detail_url FROM site_assignments " +
            "WHERE account_key = :accountKey",
    )
    abstract fun observeAssignmentStatuses(accountKey: String): Flow<List<CachedAssignmentStatusRow>>

    /** Course names from the Attendance cache, used under site course codes. */
    @Query("SELECT code, name FROM attendance_courses WHERE account_key = :accountKey")
    abstract fun observeAttendanceCourseNames(accountKey: String): Flow<List<CachedCourseNameRow>>

    /** Course names from the Grades cache, used when Attendance has no match. */
    @Query(
        "SELECT course_code AS code, course_name AS name FROM grades_entries " +
            "WHERE account_key = :accountKey",
    )
    abstract fun observeGradeCourseNames(accountKey: String): Flow<List<CachedCourseNameRow>>

    @Query(
        "SELECT * FROM sites WHERE account_key = :accountKey " +
            "ORDER BY term_order ASC, site_order ASC",
    )
    abstract suspend fun getSites(accountKey: String): List<CachedSiteEntity>

    @Query("DELETE FROM sites WHERE account_key = :accountKey")
    abstract suspend fun deleteSites(accountKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSites(sites: List<CachedSiteEntity>)

    @Transaction
    open suspend fun replaceSites(accountKey: String, sites: List<CachedSiteEntity>) {
        deleteSites(accountKey)
        if (sites.isNotEmpty()) insertSites(sites)
    }

    @Query("DELETE FROM sites")
    abstract suspend fun clearSites()

    // --- Site tools ---------------------------------------------------------

    @Query(
        "SELECT * FROM site_tools " +
            "WHERE account_key = :accountKey AND site_id = :siteId LIMIT 1",
    )
    abstract suspend fun getTools(accountKey: String, siteId: String): CachedSiteToolsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertTools(tools: CachedSiteToolsEntity)

    @Query("DELETE FROM site_tools")
    abstract suspend fun clearTools()

    // --- Resources ----------------------------------------------------------

    @Query(
        "SELECT * FROM site_resource_dirs " +
            "WHERE account_key = :accountKey AND site_id = :siteId " +
            "AND directory_path = :path LIMIT 1",
    )
    abstract suspend fun getResourceDir(
        accountKey: String,
        siteId: String,
        path: String,
    ): CachedResourceDirectoryEntity?

    @Query(
        "SELECT * FROM site_resources " +
            "WHERE account_key = :accountKey AND site_id = :siteId " +
            "AND directory_path = :path ORDER BY position ASC",
    )
    abstract suspend fun getResourceEntries(
        accountKey: String,
        siteId: String,
        path: String,
    ): List<CachedResourceEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertResourceDir(dir: CachedResourceDirectoryEntity)

    @Query(
        "DELETE FROM site_resources " +
            "WHERE account_key = :accountKey AND site_id = :siteId " +
            "AND directory_path = :path",
    )
    abstract suspend fun deleteResourceEntries(accountKey: String, siteId: String, path: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertResourceEntries(entries: List<CachedResourceEntryEntity>)

    @Transaction
    open suspend fun replaceResourceDirectory(
        dir: CachedResourceDirectoryEntity,
        entries: List<CachedResourceEntryEntity>,
    ) {
        deleteResourceEntries(dir.accountKey, dir.siteId, dir.directoryPath)
        insertResourceDir(dir)
        if (entries.isNotEmpty()) insertResourceEntries(entries)
    }

    @Query("DELETE FROM site_resources")
    abstract suspend fun clearResourceEntries()

    @Query("DELETE FROM site_resource_dirs")
    abstract suspend fun clearResourceDirs()

    // --- Assignment list ----------------------------------------------------

    @Query(
        "SELECT * FROM site_assignments_meta " +
            "WHERE account_key = :accountKey AND site_id = :siteId LIMIT 1",
    )
    abstract suspend fun getAssignmentsMeta(
        accountKey: String,
        siteId: String,
    ): CachedAssignmentsMetaEntity?

    @Query(
        "SELECT * FROM site_assignments " +
            "WHERE account_key = :accountKey AND site_id = :siteId " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getAssignmentSummaries(
        accountKey: String,
        siteId: String,
    ): List<CachedAssignmentSummaryEntity>

    @Query(
        "DELETE FROM site_assignments " +
            "WHERE account_key = :accountKey AND site_id = :siteId",
    )
    abstract suspend fun deleteAssignmentSummaries(accountKey: String, siteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignmentsMeta(meta: CachedAssignmentsMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignmentSummaries(assignments: List<CachedAssignmentSummaryEntity>)

    @Transaction
    open suspend fun replaceAssignments(
        meta: CachedAssignmentsMetaEntity,
        assignments: List<CachedAssignmentSummaryEntity>,
    ) {
        deleteAssignmentSummaries(meta.accountKey, meta.siteId)
        insertAssignmentsMeta(meta)
        if (assignments.isNotEmpty()) insertAssignmentSummaries(assignments)
    }

    @Query("DELETE FROM site_assignments")
    abstract suspend fun clearAssignmentSummaries()

    @Query("DELETE FROM site_assignments_meta")
    abstract suspend fun clearAssignmentsMeta()

    // --- Assignment detail --------------------------------------------------

    @Query(
        "SELECT * FROM site_assignment_details " +
            "WHERE account_key = :accountKey AND detail_url = :detailUrl LIMIT 1",
    )
    abstract suspend fun getAssignmentDetail(
        accountKey: String,
        detailUrl: String,
    ): CachedAssignmentDetailEntity?

    @Query(
        "SELECT * FROM site_assignment_attachments " +
            "WHERE account_key = :accountKey AND detail_url = :detailUrl " +
            "ORDER BY kind ASC, position ASC",
    )
    abstract suspend fun getAssignmentAttachments(
        accountKey: String,
        detailUrl: String,
    ): List<CachedAssignmentAttachmentEntity>

    @Query(
        "SELECT * FROM site_assignment_instruction_links " +
            "WHERE account_key = :accountKey AND detail_url = :detailUrl " +
            "ORDER BY position ASC",
    )
    abstract suspend fun getAssignmentInstructionLinks(
        accountKey: String,
        detailUrl: String,
    ): List<CachedAssignmentInstructionLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignmentDetail(detail: CachedAssignmentDetailEntity)

    @Query(
        "DELETE FROM site_assignment_attachments " +
            "WHERE account_key = :accountKey AND detail_url = :detailUrl",
    )
    abstract suspend fun deleteAssignmentAttachments(accountKey: String, detailUrl: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignmentAttachments(
        attachments: List<CachedAssignmentAttachmentEntity>,
    )

    @Query(
        "DELETE FROM site_assignment_instruction_links " +
            "WHERE account_key = :accountKey AND detail_url = :detailUrl",
    )
    abstract suspend fun deleteAssignmentInstructionLinks(accountKey: String, detailUrl: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssignmentInstructionLinks(
        links: List<CachedAssignmentInstructionLinkEntity>,
    )

    @Transaction
    open suspend fun replaceAssignmentDetail(
        detail: CachedAssignmentDetailEntity,
        attachments: List<CachedAssignmentAttachmentEntity>,
        instructionLinks: List<CachedAssignmentInstructionLinkEntity>,
    ) {
        deleteAssignmentAttachments(detail.accountKey, detail.detailUrl)
        deleteAssignmentInstructionLinks(detail.accountKey, detail.detailUrl)
        insertAssignmentDetail(detail)
        if (attachments.isNotEmpty()) insertAssignmentAttachments(attachments)
        if (instructionLinks.isNotEmpty()) insertAssignmentInstructionLinks(instructionLinks)
    }

    @Query("DELETE FROM site_assignment_attachments")
    abstract suspend fun clearAssignmentAttachments()

    @Query("DELETE FROM site_assignment_instruction_links")
    abstract suspend fun clearAssignmentInstructionLinks()

    @Query("DELETE FROM site_assignment_details")
    abstract suspend fun clearAssignmentDetails()

    // --- Everything ---------------------------------------------------------

    @Transaction
    open suspend fun clearAll() {
        clearAssignmentAttachments()
        clearAssignmentInstructionLinks()
        clearAssignmentDetails()
        clearAssignmentSummaries()
        clearAssignmentsMeta()
        clearResourceEntries()
        clearResourceDirs()
        clearTools()
        clearSites()
    }
}
