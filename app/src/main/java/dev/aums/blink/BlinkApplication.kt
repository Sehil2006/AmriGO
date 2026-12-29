package dev.aums.blink

import android.app.Application
import dev.aums.blink.data.attendance.AttendanceApi
import dev.aums.blink.data.attendance.AttendanceRepository
import dev.aums.blink.data.auth.AuthRepository
import dev.aums.blink.data.cache.AttendanceCache
import dev.aums.blink.data.cache.BlinkDatabase
import dev.aums.blink.data.cache.GradesCache
import dev.aums.blink.data.cache.MarksCache
import dev.aums.blink.data.cache.SitesCache
import dev.aums.blink.data.grades.CreditOverrideStore
import dev.aums.blink.data.grades.GradesApi
import dev.aums.blink.data.grades.GradesRepository
import dev.aums.blink.data.marks.MarksApi
import dev.aums.blink.data.marks.MarksRepository
import dev.aums.blink.data.profile.StudentPhotoApi
import dev.aums.blink.data.profile.StudentPhotoRepository
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.data.sites.SiteDownloadStore
import dev.aums.blink.data.sites.SiteFileStore
import dev.aums.blink.data.sites.SitesApi
import dev.aums.blink.data.sites.SitesRepository
import dev.aums.blink.data.secure.KeystoreSecureStore
import dev.aums.blink.ui.BlinkTabDotAckStore
import kotlinx.coroutines.flow.Flow

class BlinkApplication : Application() {

    val database: BlinkDatabase by lazy {
        BlinkDatabase.create(this)
    }

    private val attendanceCache: AttendanceCache by lazy {
        AttendanceCache(database.attendanceDao())
    }

    private val marksCache: MarksCache by lazy {
        MarksCache(database.marksDao())
    }

    private val gradesCache: GradesCache by lazy {
        GradesCache(database.gradesDao())
    }

    private val sitesCache: SitesCache by lazy {
        SitesCache(database.sitesDao())
    }

    /** Temporary preview files for picked attachments, cleared with caches. */
    val siteFileStore: SiteFileStore by lazy {
        SiteFileStore(cacheDir)
    }

    /**
     * Persistent downloads shared with the device's file managers:
     * `Internal storage/Download/AUMS/<course code>/` by default, or the folder
     * chosen in Settings. Already-downloaded files open without re-downloading.
     */
    val siteDownloadStore: SiteDownloadStore by lazy {
        SiteDownloadStore(this)
    }

    /** Course-credit overrides for the weighted SGPA estimate. */
    val creditOverrideStore: CreditOverrideStore by lazy {
        CreditOverrideStore(this)
    }

    /** Acknowledged floating-tab notification dots, per account. */
    val tabDotAckStore: BlinkTabDotAckStore by lazy {
        BlinkTabDotAckStore(this)
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(
            secureStore = KeystoreSecureStore(this),
            onLogout = { clearCaches() },
        )
    }

    /**
     * Removes all cached portal data for every account. Used by logout and
     * Settings > Clear cache; credentials and the active session stay intact
     * for the clear-cache path.
     */
    suspend fun clearCaches() {
        attendanceCache.clearAll()
        marksCache.clearAll()
        gradesCache.clearAll()
        sitesCache.clearAll()
        database.homeSeenDao().clearAll()
        tabDotAckStore.clearAll()
        // Only temporary preview/picked copies are cleared; files saved under
        // the user's AUMS download folder stay on the device.
        siteFileStore.clearAll()
    }

    /** Cached student name/roll for Settings, updated by attendance syncs. */
    fun observeStudentProfile(username: String): Flow<StudentProfile?> =
        attendanceCache.observeStudentProfile(username.trim().lowercase())

    /** Cached student photo bytes for Settings, updated by photo refreshes. */
    fun observeStudentPhoto(username: String): Flow<ByteArray?> =
        attendanceCache.observeStudentPhoto(username.trim().lowercase())

    private val attendanceApi: AttendanceApi by lazy {
        AttendanceApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    private val studentPhotoApi: StudentPhotoApi by lazy {
        StudentPhotoApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    private val marksApi: MarksApi by lazy {
        MarksApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    private val gradesApi: GradesApi by lazy {
        GradesApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    private val sitesApi: SitesApi by lazy {
        SitesApi(httpClientProvider = { authRepository.currentHttpClient() })
    }

    /**
     * One attendance repository per signed-in account key. Cache queries are
     * scoped to the normalized username, so accounts never see each other's data.
     */
    fun attendanceRepository(username: String): AttendanceRepository =
        AttendanceRepository(
            accountKey = username.trim().lowercase(),
            api = attendanceApi,
            cache = attendanceCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )

    /** One marks repository per signed-in account key, matching attendance. */
    fun marksRepository(username: String): MarksRepository =
        MarksRepository(
            accountKey = username.trim().lowercase(),
            api = marksApi,
            cache = marksCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )

    /** One grades repository per signed-in account key, matching marks. */
    fun gradesRepository(username: String): GradesRepository =
        GradesRepository(
            accountKey = username.trim().lowercase(),
            api = gradesApi,
            cache = gradesCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )

    /** One profile photo repository per signed-in account, cache-scoped. */
    fun studentPhotoRepository(username: String): StudentPhotoRepository =
        StudentPhotoRepository(
            accountKey = username.trim().lowercase(),
            api = studentPhotoApi,
            cache = attendanceCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )

    /** One Sites repository per signed-in account key, cache-scoped like marks. */
    fun sitesRepository(username: String): SitesRepository =
        SitesRepository(
            accountKey = username.trim().lowercase(),
            api = sitesApi,
            cache = sitesCache,
            renewSession = authRepository::renewSession,
            reportSessionConflict = authRepository::reportSessionConflict,
        )
}
