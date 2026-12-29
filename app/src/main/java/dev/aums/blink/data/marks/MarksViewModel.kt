package dev.aums.blink.data.marks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.aums.blink.data.cache.CachedMarksReportHeader
import dev.aums.blink.data.grades.GradesError
import dev.aums.blink.data.grades.GradesRepository
import dev.aums.blink.data.grades.GradesSyncResult
import dev.aums.blink.data.grades.GradesUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Cache-first marks state holder.
 *
 * The portal may list semesters without any published marks. Cached report
 * headers tell us which semesters actually have marks immediately; unchecked
 * or known-empty semesters are probed with one lightweight action. The selector
 * shows published semesters plus the one immediately after the latest published
 * semester (so the next semester can read "not published"), while later future
 * semesters stay hidden. Probes run after the selected report loads so cached
 * data stays fast, and their results are cached for later launches. Semester
 * switches and pull-to-refresh cancel any in-flight request so the UI always
 * reflects the student's latest choice.
 */
class MarksViewModel(
    private val repository: MarksRepository,
    private val gradesRepository: GradesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MarksUiState())
    val state: StateFlow<MarksUiState> = _state.asStateFlow()

    private var syncJob: Job? = null
    private var gradesJob: Job? = null

    init {
        startInitialLoad()
        // The semester picker is shared: whenever Grades is open for a
        // semester that is not loaded yet (first visit, or after switching
        // semester), load it cache-first.
        viewModelScope.launch {
            _state
                .map { state -> state.section to state.selectedSemesterId }
                .distinctUntilChanged()
                .collect { (section, semesterId) ->
                    if (section == MarksSection.GRADES && semesterId != null) {
                        ensureGradesLoaded(semesterId)
                    }
                }
        }
    }

    /** Switches between the Marks views and the separate Grades view. */
    fun selectSection(section: MarksSection) {
        if (_state.value.section == section) return
        _state.update { it.copy(section = section) }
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

    /** User-initiated refresh (pull-to-refresh or retry on the Marks/Grades screen). */
    fun refresh() = refresh(userInitiated = true)

    /** Background refresh from Home pull-to-refresh or Settings > Clear cache. */
    fun refreshSilently() = refresh(userInitiated = false)

    private fun refresh(userInitiated: Boolean) {
        val current = _state.value
        if (current.section == MarksSection.GRADES) {
            val semesterId = current.selectedSemesterId ?: return
            loadGrades(semesterId, userInitiated = userInitiated)
            return
        }
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            _state.update {
                it.copy(isSyncing = true, isRefreshing = userInitiated, error = null)
            }
            syncAll(probeKnownEmpty = true)
        }
    }

    /** Called after Settings > Clear cache: drops in-memory grades too. */
    fun onCacheCleared() {
        gradesJob?.cancel()
        _state.update { it.copy(grades = GradesUiState()) }
        refreshSilently()
    }

    private fun ensureGradesLoaded(semesterId: String) {
        val grades = _state.value.grades
        val alreadyLoaded = grades.semesterId == semesterId &&
            (grades.report != null || grades.error != null || grades.isLoading)
        if (!alreadyLoaded) loadGrades(semesterId, userInitiated = false)
    }

    private fun loadGrades(semesterId: String, userInitiated: Boolean) {
        gradesJob?.cancel()
        gradesJob = viewModelScope.launch {
            if (_state.value.selectedSemesterId != semesterId) return@launch
            val current = _state.value
            val existing = current.grades.report
                ?.takeIf { current.grades.semesterId == semesterId }
            val cached = existing ?: gradesRepository.cachedReport(semesterId)
            val label = current.semesters.firstOrNull { option -> option.id == semesterId }?.label
                ?: "Semester $semesterId"

            _state.update { state ->
                if (state.selectedSemesterId == semesterId) {
                    state.copy(
                        grades = GradesUiState(
                            semesterId = semesterId,
                            report = cached,
                            isLoading = true,
                            isRefreshing = userInitiated,
                            error = null,
                        ),
                    )
                } else {
                    state
                }
            }

            try {
                when (val result = gradesRepository.syncReport(semesterId, label)) {
                    is GradesSyncResult.Success -> _state.update { state ->
                        if (state.selectedSemesterId == semesterId &&
                            state.grades.semesterId == semesterId
                        ) {
                            state.copy(
                                grades = state.grades.copy(
                                    report = result.value,
                                    error = null,
                                    isLoading = false,
                                    isRefreshing = false,
                                ),
                            )
                        } else {
                            state
                        }
                    }

                    is GradesSyncResult.Failure -> _state.update { state ->
                        if (state.selectedSemesterId == semesterId &&
                            state.grades.semesterId == semesterId
                        ) {
                            state.copy(
                                grades = state.grades.copy(
                                    error = result.error,
                                    isLoading = false,
                                    isRefreshing = false,
                                ),
                            )
                        } else {
                            state
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { state ->
                    if (state.selectedSemesterId == semesterId &&
                        state.grades.semesterId == semesterId
                    ) {
                        state.copy(
                            grades = state.grades.copy(
                                error = GradesError.UNKNOWN,
                                isLoading = false,
                                isRefreshing = false,
                            ),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun startInitialLoad() {
        syncJob?.cancel()

        syncJob = viewModelScope.launch {
            val cachedOptions = repository.cachedSemesters()
            val headers = repository.cachedReportHeaders()
            val publishedIds = publishedMarksSemesterIds(headers)
            val cachedVisible = visibleMarksSemesters(cachedOptions, publishedIds)
            if (cachedVisible.isNotEmpty()) {
                val selected = cachedVisible
                    .lastOrNull { option -> option.id in publishedIds }
                    ?.id
                    ?: cachedVisible.first().id
                _state.value = MarksUiState(
                    semesters = cachedVisible,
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
                is MarksSyncResult.Failure -> {
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            isRefreshing = false,
                            error = optionsResult.error,
                        )
                    }
                    return
                }

                is MarksSyncResult.Success -> {
                    val allOptions = optionsResult.value.options
                    val headers = repository.cachedReportHeaders()
                    val headerIds = headers.mapTo(mutableSetOf()) { header -> header.semesterId }
                    val publishedIds = publishedMarksSemesterIds(headers).toMutableSet()

                    val current = _state.value
                    val visible = visibleMarksSemesters(allOptions, publishedIds)
                    val selected = current.selectedSemesterId
                        ?.takeIf { id -> visible.any { option -> option.id == id } }
                        ?: visible.lastOrNull { option -> option.id in publishedIds }?.id
                    val cachedReport = when {
                        selected == null -> null
                        current.report?.semesterId == selected -> current.report
                        else -> repository.cachedReport(selected)
                    }

                    _state.update {
                        it.copy(
                            semesters = visible,
                            selectedSemesterId = selected,
                            report = cachedReport,
                            error = null,
                            isSyncing = true,
                        )
                    }

                    if (selected != null) {
                        fetchReport(selected, allOptions)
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
                            selectFallbackSemester(allOptions, publishedIds)
                        } else {
                            _state.update { it.copy(isSyncing = false, isRefreshing = false) }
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
                    error = MarksError.UNKNOWN,
                )
            }
        }
    }

    /**
     * Checks unpublished candidates one at a time, updating the selector as
     * soon as a semester turns out to have published marks. During a first
     * load with no cached published semester, the selection follows the latest
     * published semester found in portal order.
     */
    private suspend fun probeSemesters(
        allOptions: List<MarksSemesterOption>,
        candidates: List<MarksSemesterOption>,
        publishedIds: MutableSet<String>,
        autoSelecting: Boolean,
    ) {
        for (option in candidates) {
            when (val result = repository.syncReportProbe(option.id, option.label)) {
                is MarksSyncResult.Success -> {
                    val report = result.value
                    if (report.components.isNotEmpty()) {
                        publishedIds.add(option.id)
                        val visible = visibleMarksSemesters(allOptions, publishedIds)
                        if (autoSelecting) {
                            _state.update {
                                it.copy(
                                    semesters = visible,
                                    selectedSemesterId = option.id,
                                    report = report,
                                    error = null,
                                    isSyncing = false,
                                    isRefreshing = false,
                                )
                            }
                        } else {
                            _state.update { it.copy(semesters = visible) }
                        }
                    }
                }

                is MarksSyncResult.Failure -> {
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

        if (_state.value.selectedSemesterId == null) {
            selectFallbackSemester(allOptions, publishedIds)
        }
    }

    /**
     * When no semester is published yet, still expose the first portal semester
     * (selected) so it can show that semester's empty state; later semesters
     * stay hidden until one publishes.
     */
    private suspend fun selectFallbackSemester(
        allOptions: List<MarksSemesterOption>,
        publishedIds: Set<String>,
    ) {
        val visible = visibleMarksSemesters(allOptions, publishedIds)
        val fallback = visible.lastOrNull { option -> option.id in publishedIds }
            ?: visible.firstOrNull()
        val fallbackReport = fallback?.let { option -> repository.cachedReport(option.id) }
        _state.update {
            it.copy(
                semesters = visible,
                selectedSemesterId = fallback?.id,
                report = fallbackReport ?: it.report?.takeIf { report ->
                    report.semesterId == fallback?.id
                },
                isSyncing = false,
                isRefreshing = false,
            )
        }
    }

    private suspend fun fetchReport(
        semesterId: String,
        options: List<MarksSemesterOption>,
    ) {
        val label = options.firstOrNull { it.id == semesterId }?.label
            ?: _state.value.report?.semesterLabel
            ?: "Semester $semesterId"

        try {
            when (val result = repository.syncReport(semesterId, label)) {
                is MarksSyncResult.Success -> {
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

                is MarksSyncResult.Failure -> {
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
                        error = MarksError.UNKNOWN,
                        isSyncing = false,
                        isRefreshing = false,
                    )
                }
            }
        }
    }

    class Factory(
        private val repository: MarksRepository,
        private val gradesRepository: GradesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MarksViewModel::class.java)) {
                return MarksViewModel(repository, gradesRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

/** Semester IDs whose cached report actually contained published marks. */
internal fun publishedMarksSemesterIds(headers: List<CachedMarksReportHeader>): Set<String> =
    headers.asSequence()
        .filter { header -> header.componentCount > 0 }
        .map { header -> header.semesterId }
        .toSet()

/**
 * Portal semesters to show in the marks selector: every option up to and
 * including the semester right after the latest published one. That next
 * semester stays visible with its "not published" state; later semesters are
 * hidden. With nothing published yet, only the first portal semester is shown.
 */
internal fun visibleMarksSemesters(
    allOptions: List<MarksSemesterOption>,
    publishedIds: Set<String>,
): List<MarksSemesterOption> {
    if (allOptions.isEmpty()) return emptyList()
    val lastPublishedIndex = allOptions.indexOfLast { option -> option.id in publishedIds }
    val lastVisibleIndex = if (lastPublishedIndex >= 0) {
        minOf(lastPublishedIndex + 1, allOptions.lastIndex)
    } else {
        0
    }
    return allOptions.subList(0, lastVisibleIndex + 1)
}
