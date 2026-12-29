package dev.aums.blink.data.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.data.cache.CachedReportHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Cache-first attendance state holder.
 *
 * The portal lists every semester in its dropdown even when only a few have
 * published attendance. Cached report headers tell us which semesters are
 * published immediately; any unchecked or known-empty semesters are probed
 * with a single summary request, and only published semesters reach the
 * selector. Probes run after the selected report loads so cached data stays
 * fast, and their results are cached for later launches.
 */
class AttendanceViewModel(private val repository: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    private var syncJob: Job? = null

    init {
        startInitialLoad()
    }

    fun selectSemester(semesterId: String) {
        if (semesterId == _state.value.selectedSemesterId) return
        if (_state.value.semesters.none { option -> option.id == semesterId }) return
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            val options = _state.value.semesters
            val cached = repository.cachedReport(semesterId)
            _state.update {
                it.copy(
                    selectedSemesterId = semesterId,
                    report = cached,
                    error = null,
                    isSyncing = true,
                    isRefreshing = false,
                )
            }
            fetchReport(semesterId, options)
        }
    }

    /** User-initiated refresh (pull-to-refresh or retry on the Attendance screen). */
    fun refresh() = refresh(userInitiated = true)

    /** Background refresh from Home pull-to-refresh or Settings > Clear cache. */
    fun refreshSilently() = refresh(userInitiated = false)

    private fun refresh(userInitiated: Boolean) {
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            _state.update {
                it.copy(isSyncing = true, isRefreshing = userInitiated, error = null)
            }
            syncAll(probeKnownEmpty = true)
        }
    }

    private fun startInitialLoad() {
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            val cachedOptions = repository.cachedSemesters()
            val headers = repository.cachedReportHeaders()
            val publishedIds = publishedSemesterIds(headers)
            val cachedPublished = cachedOptions.filter { option -> option.id in publishedIds }
            if (cachedPublished.isNotEmpty()) {
                val selected = cachedPublished.last().id
                _state.value = AttendanceUiState(
                    semesters = cachedPublished,
                    selectedSemesterId = selected,
                    report = repository.cachedReport(selected),
                    isSyncing = true,
                    isRefreshing = false,
                    error = null,
                )
            }
            syncAll(probeKnownEmpty = false)
        }
    }

    private suspend fun syncAll(probeKnownEmpty: Boolean) {
        try {
            when (val optionsResult = repository.syncSemesters()) {
                is AttendanceSyncResult.Failure -> {
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            isRefreshing = false,
                            error = optionsResult.error,
                        )
                    }
                    return
                }

                is AttendanceSyncResult.Success -> {
                    val allOptions = optionsResult.value.options
                    val headers = repository.cachedReportHeaders()
                    val headerIds = headers.mapTo(mutableSetOf()) { header -> header.semesterId }
                    val publishedIds = publishedSemesterIds(headers).toMutableSet()

                    val current = _state.value
                    val cachedPublished = allOptions.filter { option -> option.id in publishedIds }
                    val selected = current.selectedSemesterId
                        ?.takeIf { id -> cachedPublished.any { option -> option.id == id } }
                        ?: cachedPublished.lastOrNull()?.id
                    val cachedReport = when {
                        selected == null -> null
                        current.report?.semesterId == selected -> current.report
                        else -> repository.cachedReport(selected)
                    }

                    _state.update {
                        it.copy(
                            semesters = cachedPublished,
                            selectedSemesterId = selected,
                            report = cachedReport,
                            error = null,
                            isSyncing = true,
                        )
                    }

                    if (selected != null) {
                        fetchReport(selected, cachedPublished)
                    }

                    val probeCandidates = allOptions.filter { option ->
                        when {
                            option.id in publishedIds -> false
                            option.id in headerIds -> probeKnownEmpty
                            else -> true
                        }
                    }

                    if (probeCandidates.isEmpty()) {
                        if (selected == null) {
                            _state.update {
                                it.copy(isSyncing = false, isRefreshing = false)
                            }
                        }
                        return
                    }

                    if (selected == null) {
                        _state.update { it.copy(isSyncing = true) }
                    }

                    probeSemesters(
                        allOptions = allOptions,
                        candidates = probeCandidates,
                        publishedIds = publishedIds,
                        autoSelecting = selected == null,
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    isSyncing = false,
                    isRefreshing = false,
                    error = AttendanceError.UNKNOWN,
                )
            }
        }
    }

    /**
     * Checks unpublished candidates one at a time, updating the selector as
     * soon as a semester turns out to have data. During a first load with no
     * cached published semester, the selection follows the latest published
     * semester found in portal order.
     */
    private suspend fun probeSemesters(
        allOptions: List<AttendanceSemesterOption>,
        candidates: List<AttendanceSemesterOption>,
        publishedIds: MutableSet<String>,
        autoSelecting: Boolean,
    ) {
        for (option in candidates) {
            when (val result = repository.syncReportProbe(option.id, option.label)) {
                is AttendanceSyncResult.Success -> {
                    val report = result.value
                    if (report.courses.isNotEmpty()) {
                        publishedIds.add(option.id)
                        val published = allOptions.filter { candidate ->
                            candidate.id in publishedIds
                        }
                        if (autoSelecting) {
                            _state.update {
                                it.copy(
                                    semesters = published,
                                    selectedSemesterId = option.id,
                                    report = report,
                                    error = null,
                                    isSyncing = false,
                                    isRefreshing = false,
                                )
                            }
                        } else {
                            _state.update { it.copy(semesters = published) }
                        }
                    }
                }

                is AttendanceSyncResult.Failure -> {
                    if (_state.value.selectedSemesterId == null) {
                        _state.update {
                            it.copy(
                                error = result.error,
                                isSyncing = false,
                                isRefreshing = false,
                            )
                        }
                    }
                    return
                }
            }
        }

        if (_state.value.selectedSemesterId == null && _state.value.isSyncing) {
            _state.update { it.copy(isSyncing = false, isRefreshing = false) }
        }
    }

    private suspend fun fetchReport(
        semesterId: String,
        options: List<AttendanceSemesterOption>,
    ) {
        val label = options.firstOrNull { it.id == semesterId }?.label
            ?: _state.value.report?.semesterLabel
            ?: "Semester $semesterId"

        try {
            when (val result = repository.syncReport(semesterId, label)) {
                is AttendanceSyncResult.Success -> {
                    if (_state.value.selectedSemesterId == semesterId) {
                        _state.update {
                            it.copy(
                                report = result.value,
                                error = null,
                                isSyncing = false,
                                isRefreshing = false,
                            )
                        }
                    }
                }

                is AttendanceSyncResult.Failure -> {
                    if (_state.value.selectedSemesterId == semesterId) {
                        _state.update {
                            it.copy(
                                error = result.error,
                                isSyncing = false,
                                isRefreshing = false,
                            )
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (_state.value.selectedSemesterId == semesterId) {
                _state.update {
                    it.copy(
                        error = AttendanceError.UNKNOWN,
                        isSyncing = false,
                        isRefreshing = false,
                    )
                }
            }
        }
    }

    class Factory(
        private val repository: AttendanceRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

/** Semester IDs whose cached report actually contained published attendance. */
internal fun publishedSemesterIds(headers: List<CachedReportHeader>): Set<String> =
    headers.asSequence()
        .filter { header -> header.courseCount > 0 }
        .map { header -> header.semesterId }
        .toSet()
