package dev.aums.blink.data.sites

import dev.aums.blink.data.cache.SitesCache
import kotlinx.coroutines.flow.Flow

sealed interface SitesSyncResult<out T> {
    data class Success<T>(val value: T) : SitesSyncResult<T>
    data class Failure(
        val error: SitesError,
        val message: String? = null,
    ) : SitesSyncResult<Nothing>
}

/**
 * Cache-first Sites repository for one signed-in account.
 *
 * Every Room read/write is scoped by [accountKey]. Like attendance and marks,
 * a stale session is transparently renewed once when safe (read calls and the
 * pre-mutation portal check). Session conflicts are reported to auth so the
 * single-device policy signs the student out with a clear message.
 */
class SitesRepository(
    private val accountKey: String,
    private val api: SitesApi,
    private val cache: SitesCache,
    private val renewSession: suspend () -> Boolean,
    private val reportSessionConflict: suspend () -> Unit,
) {

    suspend fun cachedTerms(): List<SiteTerm> = cache.getTerms(accountKey)

    /** Sites and exact assignment keys with cached work not yet submitted. */
    fun observeIncompleteAssignments(): Flow<IncompleteAssignments> =
        cache.observeIncompleteAssignments(accountKey)

    /** Course-code -> course-name lookup from the Attendance and Grades caches. */
    fun observeCourseNames(): Flow<Map<String, String>> = cache.observeCourseNames(accountKey)

    suspend fun syncTerms(): SitesSyncResult<List<SiteTerm>> {
        val result = runPortalCall { api.fetchSites() }
        if (result is SitesSyncResult.Success) {
            cache.replaceTerms(accountKey, result.value)
        }
        return result
    }

    suspend fun cachedTools(siteId: String): SiteToolLinks? =
        cache.getTools(accountKey, siteId)

    suspend fun syncTools(siteId: String): SitesSyncResult<SiteToolLinks> {
        val result = runPortalCall { api.fetchTools(siteId) }
        if (result is SitesSyncResult.Success) {
            cache.saveTools(accountKey, siteId, result.value)
        }
        return result
    }

    suspend fun cachedResourceDirectory(
        siteId: String,
        path: String,
    ): ResourceDirectory? = cache.getResourceDirectory(accountKey, siteId, path)

    suspend fun syncResourceDirectory(
        siteId: String,
        path: String,
        url: String,
    ): SitesSyncResult<ResourceDirectory> {
        val result = runPortalCall { api.fetchResourceDirectory(url, path) }
        if (result is SitesSyncResult.Success) {
            cache.saveResourceDirectory(accountKey, siteId, result.value)
        }
        return result
    }

    suspend fun cachedAssignments(siteId: String): List<AssignmentSummary>? =
        cache.getAssignments(accountKey, siteId)

    suspend fun syncAssignments(
        siteId: String,
        toolUrl: String,
    ): SitesSyncResult<List<AssignmentSummary>> {
        val result = runPortalCall { api.fetchAssignments(toolUrl) }
        if (result is SitesSyncResult.Success) {
            cache.saveAssignments(accountKey, siteId, result.value)
        }
        return result
    }

    suspend fun cachedAssignmentDetail(detailUrl: String): AssignmentDetail? =
        cache.getAssignmentDetail(accountKey, detailUrl)

    suspend fun syncAssignmentDetail(detailUrl: String): SitesSyncResult<AssignmentDetail> {
        val result = runPortalCall { api.fetchAssignmentDetail(detailUrl) }
        if (result is SitesSyncResult.Success) {
            cache.saveAssignmentDetail(accountKey, result.value)
        }
        return result
    }

    suspend fun saveDraft(
        detailUrl: String,
        text: String,
        files: List<SiteUploadFile>,
        removeAttachmentIds: List<String> = emptyList(),
    ): SitesSyncResult<AssignmentDetail> {
        val result = runPortalCall {
            api.saveDraft(detailUrl, text, files, removeAttachmentIds)
        }
        if (result is SitesSyncResult.Success) {
            cache.saveAssignmentDetail(accountKey, result.value)
        }
        return result
    }

    suspend fun submitFinal(
        detailUrl: String,
        text: String,
        files: List<SiteUploadFile>,
        removeAttachmentIds: List<String> = emptyList(),
    ): SitesSyncResult<AssignmentDetail> {
        val result = runPortalCall {
            api.submitFinal(detailUrl, text, files, removeAttachmentIds)
        }
        if (result is SitesSyncResult.Success) {
            cache.saveAssignmentDetail(accountKey, result.value)
        }
        return result
    }

    suspend fun download(url: String): SitesSyncResult<SiteBinary> =
        runPortalCall { api.download(url) }

    private suspend fun <T> runPortalCall(
        call: suspend () -> SitesApiResult<T>,
    ): SitesSyncResult<T> {
        var result = call()
        if (result is SitesApiResult.SessionExpired) {
            result = if (renewSession()) {
                call()
            } else {
                SitesApiResult.Failure(SitesError.SESSION_EXPIRED)
            }
        }

        return when (result) {
            is SitesApiResult.Success -> SitesSyncResult.Success(result.value)
            is SitesApiResult.Failure -> SitesSyncResult.Failure(result.error, result.message)
            SitesApiResult.SessionExpired ->
                SitesSyncResult.Failure(SitesError.SESSION_EXPIRED)

            SitesApiResult.SessionConflict -> {
                reportSessionConflict()
                SitesSyncResult.Failure(SitesError.SESSION_CONFLICT)
            }
        }
    }
}
