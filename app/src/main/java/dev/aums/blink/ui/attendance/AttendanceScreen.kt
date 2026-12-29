package dev.aums.blink.ui.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceError
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.AttendanceSemesterOption
import dev.aums.blink.data.attendance.AttendanceUiState
import dev.aums.blink.data.attendance.weightedOverallPercentage
import dev.aums.blink.ui.LocalBlinkTabBarBottomInset
import dev.aums.blink.ui.ScrollToTopEffect
import dev.aums.blink.ui.components.AmriGoPullToRefreshBox
import dev.aums.blink.ui.components.RelativeTime
import dev.aums.blink.ui.components.SkeletonBlock
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * Attendance in the AmriGO visual language: semester pills, an overall ring
 * coloured by the worst course state, a compact severity banner, and course
 * cards sorted most-at-risk first with a 75% threshold tick on each bar.
 *
 * Three severity states: any course below 75% is DANGER, a course at or above
 * 75% that can miss at most one more class is CAREFUL, everything else is SAFE.
 * The overall ring, banner, and per-course pill share those colours.
 *
 * The screen is stateless: [AttendanceUiState] is the single source of truth.
 */

private val CardShape = RoundedCornerShape(24.dp)
private val ControlShape = RoundedCornerShape(16.dp)

private enum class CourseSeverity { DANGER, CAREFUL, SAFE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: AttendanceUiState,
    onSelectSemester: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.semesters.isNotEmpty()) {
            SemesterSelectorBar(
                semesters = state.semesters,
                selectedSemesterId = state.selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        }

        AmriGoPullToRefreshBox(
            isRefreshing = state.isRefreshing && state.report != null,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            AttendanceContent(
                state = state,
                hasSemesterBar = state.semesters.isNotEmpty(),
                onRefresh = onRefresh,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Semester selector
// ---------------------------------------------------------------------------

@Composable
private fun SemesterSelectorBar(
    semesters: List<AttendanceSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedIndex = semesters.indexOfFirst { it.id == selectedSemesterId }

    LaunchedEffect(selectedIndex, semesters.size) {
        if (selectedIndex >= 0) {
            val selectedVisible = listState.layoutInfo.visibleItemsInfo
                .any { info -> info.index == selectedIndex }
            if (!selectedVisible) {
                listState.animateScrollToItem(selectedIndex)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
    ) {
        Text(
            text = "SEMESTER",
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = semesters, key = { option -> option.id }) { option ->
                val selected = option.id == selectedSemesterId
                Surface(
                    selected = selected,
                    onClick = { onSelectSemester(option.id) },
                    modifier = Modifier.heightIn(min = 40.dp),
                    shape = RoundedCornerShape(50),
                    color = if (selected) AmriGo.Primary else AmriGo.SurfaceContainer,
                    contentColor = if (selected) AmriGo.OnPrimary else AmriGo.OnSurfaceVariant,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) AmriGo.Primary else AmriGo.Outline,
                    ),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            style = AmriGoType.Label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Content states
// ---------------------------------------------------------------------------

@Composable
private fun AttendanceContent(
    state: AttendanceUiState,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val report = state.report
    val error = state.error

    when {
        report != null -> ReportContent(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(error = error, onRefresh = onRefresh)
        }

        state.isSyncing -> LoadingState(hasSemesterBar = hasSemesterBar)

        state.semesters.isEmpty() -> ScrollableStateContainer {
            NoSemestersState(onRefresh = onRefresh)
        }

        else -> ScrollableStateContainer {
            EmptyReportMessage(fetchedAt = null, onRefresh = onRefresh)
        }
    }
}

@Composable
private fun LoadingState(hasSemesterBar: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = if (hasSemesterBar) 12.dp else 24.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(Modifier.width(88.dp).height(12.dp))
        SkeletonBlock(Modifier.width(168.dp).height(32.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = AmriGo.SurfaceContainer,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SkeletonBlock(Modifier.width(112.dp).height(12.dp))
                }
                SkeletonBlock(Modifier.size(176.dp), CircleShape)
                SkeletonBlock(Modifier.width(152.dp).height(16.dp))
                SkeletonBlock(Modifier.width(220.dp).height(12.dp))
            }
        }
        repeat(2) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                color = AmriGo.SurfaceContainer,
                border = BorderStroke(1.dp, AmriGo.Outline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SkeletonBlock(Modifier.width(76.dp).height(12.dp))
                    SkeletonBlock(Modifier.width(200.dp).height(16.dp))
                    SkeletonBlock(Modifier.fillMaxWidth().height(8.dp), RoundedCornerShape(50))
                }
            }
        }
    }
}

/**
 * Vertically centred state that still scrolls, so pull-to-refresh works on empty
 * and error screens as well as on loaded data.
 */
@Composable
private fun ScrollableStateContainer(content: @Composable () -> Unit) {
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current
    val scrollState = rememberScrollState()
    ScrollToTopEffect(scrollState)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .heightIn(min = viewportHeight)
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = 28.dp,
                    bottom = 28.dp + tabBarBottomInset,
                ),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
private fun ReportContent(
    report: AttendanceReport,
    error: AttendanceError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)
    val topPadding = if (hasSemesterBar) 12.dp else 24.dp
    val overall = report.overallPercentage ?: weightedOverallPercentage(report.courses)
    val scoredCourses = report.courses.filter { course ->
        course.percentage != null && (course.classesHeld == null || course.classesHeld > 0.0)
    }
    val severities = scoredCourses.associate { it.code to severityFor(it) }
    val worst = when {
        severities.values.any { it == CourseSeverity.DANGER } -> CourseSeverity.DANGER
        severities.values.any { it == CourseSeverity.CAREFUL } -> CourseSeverity.CAREFUL
        else -> CourseSeverity.SAFE
    }
    val sortedCourses = report.courses.sortedWith(
        compareBy<AttendanceCourse> { course ->
            when (severities[course.code]) {
                CourseSeverity.DANGER -> 0
                CourseSeverity.CAREFUL -> 1
                CourseSeverity.SAFE -> 2
                null -> 3
            }
        }.thenBy { course -> course.percentage ?: Double.MAX_VALUE },
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = topPadding,
            bottom = 32.dp + tabBarBottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ATTENDANCE",
                    style = AmriGoType.Eyebrow,
                    color = AmriGo.Primary,
                )
                Text(
                    text = report.semesterLabel,
                    style = AmriGoType.Display,
                    color = AmriGo.OnSurface,
                )
            }
        }

        if (error != null) {
            item {
                SavedDataBanner(error = error, onRefresh = onRefresh)
            }
        }

        if (report.courses.isEmpty()) {
            item {
                EmptyReportMessage(
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        } else {
            item {
                OverallSummaryCard(
                    overallPercentage = overall,
                    severity = worst,
                    scoredCourses = scoredCourses,
                    allCourses = report.courses,
                    fetchedAt = report.fetchedAt,
                )
            }

            val banner = severityBanner(
                severity = worst,
                scoredCourses = scoredCourses,
                allCount = report.courses.size,
            )
            if (banner != null) {
                item {
                    SeverityBanner(banner = banner)
                }
            }

            item {
                CoursesHeader(count = report.courses.size)
            }

            items(items = sortedCourses, key = { course -> "${course.code}|${course.name}|${course.type}" }) { course ->
                CourseCard(
                    course = course,
                    severity = severities[course.code],
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Summary
// ---------------------------------------------------------------------------

private data class SeverityBannerData(
    val title: String,
    val detail: String,
    val severity: CourseSeverity,
)

@Composable
private fun OverallSummaryCard(
    overallPercentage: Double?,
    severity: CourseSeverity,
    scoredCourses: List<AttendanceCourse>,
    allCourses: List<AttendanceCourse>,
    fetchedAt: Long,
) {
    val rounded = overallPercentage?.let(::roundPercentage)
    val accent = severityColor(severity)
    val totals = courseTotals(allCourses)

    val statusText = when (severity) {
        CourseSeverity.DANGER -> {
            val count = scoredCourses.count { severityFor(it) == CourseSeverity.DANGER }
            if (count == 1) "1 course in danger" else "$count courses in danger"
        }

        CourseSeverity.CAREFUL -> {
            val count = scoredCourses.count { severityFor(it) == CourseSeverity.CAREFUL }
            if (count == 1) "1 course close to limit" else "$count courses close to limit"
        }

        CourseSeverity.SAFE -> {
            val count = allCourses.size
            "All $count courses are safe"
        }
    }

    val suggestion = when (severity) {
        CourseSeverity.DANGER -> {
            val worst = scoredCourses
                .filter { severityFor(it) == CourseSeverity.DANGER }
                .minByOrNull { it.percentage ?: 0.0 }
            val needed = worst?.let(::classesNeededToRecover) ?: 1
            val unit = if (needed == 1) "class" else "classes"
            "Attend the next $needed $unit in ${worst?.code.orEmpty()} to reach 75%"
        }

        CourseSeverity.CAREFUL -> {
            val worst = scoredCourses
                .filter { severityFor(it) == CourseSeverity.CAREFUL }
                .minByOrNull { classesCanMiss(it) ?: Int.MAX_VALUE }
            val missable = worst?.let(::classesCanMiss)
            when {
                worst == null -> "Every course is close to the 75% minimum"
                missable == null || missable <= 0 ->
                    "Don't miss any more classes in ${worst.code} to stay at 75%"

                missable == 1 ->
                    "Don't miss more than 1 class in ${worst.code} to stay at 75%"

                else ->
                    "Don't miss more than $missable classes in ${worst.code} to stay at 75%"
            }
        }

        CourseSeverity.SAFE -> {
            val minMissable = scoredCourses
                .mapNotNull { classesCanMiss(it) }
                .minOrNull()
            if (minMissable != null && minMissable >= 2) {
                "You can miss at least $minMissable classes in every course"
            } else {
                "Every course is comfortably above the 75% minimum"
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Overall attendance",
                style = AmriGoType.Body,
                color = AmriGo.OnSurfaceVariant,
            )

            AttendanceRing(
                percentage = rounded ?: 0.0,
                accent = accent,
                classesLabel = totals?.let { "${formatCount(it.attended)} of ${formatCount(it.held)} classes" },
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (severity == CourseSeverity.SAFE) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.Warning
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = statusText,
                        style = AmriGoType.Title,
                        color = accent,
                    )
                }
                Text(
                    text = suggestion,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurface,
                    textAlign = TextAlign.Center,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AmriGo.OutlineSubtle),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val absent = totals?.let { it.held - it.attended }
                Text(
                    text = absent?.let { "${formatCount(it)} absent" } ?: "",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
                val updated = rememberUpdatedLabel(fetchedAt)
                if (updated != null) {
                    Text(
                        text = updated,
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceRing(
    percentage: Double,
    accent: Color,
    classesLabel: String?,
) {
    val fraction = (percentage / 100.0).coerceIn(0.0, 1.0).toFloat()
    val trackColor = AmriGo.OutlineSubtle
    val tickColor = AmriGo.OnSurface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(188.dp)) {
            val stroke = 13.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val arcSize = Size(radius * 2f, radius * 2f)
            val topLeft = Offset(center.x - radius, center.y - radius)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            // 75% minimum tick at 9 o'clock, crossing the ring from inner edge out.
            val tickStart = center.x - radius + stroke / 2f
            val tickEnd = center.x - radius - stroke / 2f - 5.dp.toPx()
            drawLine(
                color = tickColor,
                start = Offset(tickStart, center.y),
                end = Offset(tickEnd, center.y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Text(
            text = "75% min",
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 2.dp),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatPercentage(percentage),
                style = AmriGoType.Display,
                color = accent,
            )
            if (classesLabel != null) {
                Text(
                    text = classesLabel,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SeverityBanner(banner: SeverityBannerData) {
    val accent = severityColor(banner.severity)
    val borderColor = when (banner.severity) {
        CourseSeverity.CAREFUL -> AmriGo.Warning.copy(alpha = 0.35f)
        CourseSeverity.DANGER -> AmriGo.Danger.copy(alpha = 0.35f)
        CourseSeverity.SAFE -> AmriGo.Outline
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (banner.severity == CourseSeverity.SAFE) {
                    Icons.Filled.CheckCircle
                } else {
                    Icons.Filled.Warning
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = banner.title,
                    style = AmriGoType.Title,
                    color = accent,
                )
                Text(
                    text = banner.detail,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CoursesHeader(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "COURSES · MOST AT RISK",
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
        )
        Text(
            text = if (count == 1) "1 course" else "$count courses",
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Course rows
// ---------------------------------------------------------------------------

@Composable
private fun CourseCard(
    course: AttendanceCourse,
    severity: CourseSeverity?,
) {
    val held = course.classesHeld
    val attended = course.classesAttended
    val effectivePercentage = course.percentage.takeIf { held == null || held > 0.0 }
    val rounded = effectivePercentage?.let(::roundPercentage)
    val accent = when (severity) {
        CourseSeverity.DANGER -> AmriGo.Danger
        CourseSeverity.CAREFUL -> AmriGo.Warning
        CourseSeverity.SAFE -> AmriGo.Primary
        null -> AmriGo.OnSurfaceVariant
    }
    val borderColor = when (severity) {
        CourseSeverity.DANGER -> AmriGo.Danger.copy(alpha = 0.40f)
        CourseSeverity.CAREFUL -> AmriGo.Warning.copy(alpha = 0.35f)
        CourseSeverity.SAFE -> AmriGo.Outline
        null -> AmriGo.Outline
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (course.code.isNotBlank()) {
                        Text(
                            text = course.code,
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = course.name.ifBlank { "Course" },
                        style = AmriGoType.Title,
                        color = AmriGo.OnSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = rounded?.let(::formatPercentage) ?: "—",
                        style = AmriGoType.Wordmark,
                        color = accent,
                    )
                    if (severity != null) {
                        SeverityPill(severity)
                    }
                }
            }

            if (rounded != null && severity != null) {
                AttendanceBar(
                    fraction = (rounded / 100.0).coerceIn(0.0, 1.0).toFloat(),
                    accent = accent,
                )
            }

            if (held != null && attended != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatCount(attended)} of ${formatCount(held)} classes",
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                    val riskText = when (severity) {
                        CourseSeverity.DANGER -> {
                            val needed = classesNeededToRecover(course)
                            val unit = if (needed == 1) "class" else "classes"
                            "Attend the next $needed $unit"
                        }

                        CourseSeverity.CAREFUL, CourseSeverity.SAFE -> {
                            val missable = classesCanMiss(course)
                            when {
                                missable == null -> ""
                                missable == 0 -> "Can't miss any more"
                                missable == 1 -> "Can miss 1 more class"
                                else -> "Can miss $missable more classes"
                            }
                        }

                        null -> ""
                    }
                    if (riskText.isNotBlank()) {
                        Text(
                            text = riskText,
                            style = AmriGoType.Chip,
                            color = when (severity) {
                                CourseSeverity.DANGER -> AmriGo.Danger
                                CourseSeverity.CAREFUL -> AmriGo.Warning
                                else -> AmriGo.OnSurfaceVariant
                            },
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeverityPill(severity: CourseSeverity) {
    val color = severityColor(severity)
    val icon: ImageVector = if (severity == CourseSeverity.SAFE) {
        Icons.Filled.CheckCircle
    } else {
        Icons.Filled.Warning
    }
    val label = when (severity) {
        CourseSeverity.DANGER -> "Danger"
        CourseSeverity.CAREFUL -> "Careful"
        CourseSeverity.SAFE -> "Safe"
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
        contentColor = color,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = AmriGoType.Chip,
                color = color,
                maxLines = 1,
            )
        }
    }
}

/**
 * Slim threshold bar: filled fraction in the severity colour, track in the
 * subtle outline, and a 75% tick with its label. Purely decorative — the
 * percentage and severity pill above already carry the value.
 */
@Composable
private fun AttendanceBar(
    fraction: Float,
    accent: Color,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val tickX = maxWidth * 0.75f
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(AmriGo.OutlineSubtle, RoundedCornerShape(50)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(8.dp)
                        .background(accent, RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "75% min",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.offset(x = tickX - 22.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .offset(x = tickX - 1.dp, y = (-3).dp)
                .width(2.dp)
                .height(14.dp)
                .background(AmriGo.OnSurface, RoundedCornerShape(50)),
        )
    }
}

// ---------------------------------------------------------------------------
// Errors and empty states
// ---------------------------------------------------------------------------

@Composable
private fun SavedDataBanner(
    error: AttendanceError,
    onRefresh: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = ControlShape,
        color = AmriGo.Danger.copy(alpha = 0.10f),
        contentColor = AmriGo.Danger,
        border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.30f)),
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = AmriGo.Danger,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Showing saved data",
                        style = AmriGoType.Title,
                        color = AmriGo.Danger,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = error.message(),
                        style = AmriGoType.BodySmall,
                        color = AmriGo.Danger.copy(alpha = 0.9f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRefresh) {
                    Text(
                        text = "Retry",
                        style = AmriGoType.Label,
                        color = AmriGo.Danger,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullErrorState(
    error: AttendanceError,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(AmriGo.Danger.copy(alpha = 0.12f), ControlShape)
                .border(1.dp, AmriGo.Danger.copy(alpha = 0.30f), ControlShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Danger,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Couldn't load attendance",
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = error.message(),
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(label = "Retry", onClick = onRefresh)
    }
}

@Composable
private fun NoSemestersState(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIcon(icon = Icons.Filled.DateRange)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No attendance published yet",
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "No published attendance was found for your account. Pull down or retry to check again.",
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(label = "Retry", onClick = onRefresh)
    }
}

@Composable
private fun EmptyReportMessage(
    fetchedAt: Long?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIcon(icon = Icons.Filled.DateRange)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No attendance published for this semester",
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Nothing has been posted yet. Pull down to check again.",
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val updated = if (fetchedAt != null) rememberUpdatedLabel(fetchedAt) else null
        if (updated != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = updated,
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onRefresh,
            modifier = Modifier.height(46.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, AmriGo.Outline),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = AmriGo.OnSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Refresh",
                style = AmriGoType.Label,
            )
        }
    }
}

@Composable
private fun EmptyIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(AmriGo.SurfaceContainer, ControlShape)
            .border(1.dp, AmriGo.Outline, ControlShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmriGo.Primary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(46.dp),
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmriGo.Primary,
            contentColor = AmriGo.OnPrimary,
        ),
    ) {
        Text(
            text = label,
            style = AmriGoType.Label,
        )
    }
}

// ---------------------------------------------------------------------------
// Severity rules, formatting and copy
// ---------------------------------------------------------------------------

@Composable
private fun severityColor(severity: CourseSeverity): Color = when (severity) {
    CourseSeverity.DANGER -> AmriGo.Danger
    CourseSeverity.CAREFUL -> AmriGo.Warning
    CourseSeverity.SAFE -> AmriGo.Primary
}

private fun severityFor(course: AttendanceCourse): CourseSeverity {
    val pct = course.percentage ?: return CourseSeverity.SAFE
    if (pct < 75.0) return CourseSeverity.DANGER
    val missable = classesCanMiss(course)
    return if (missable != null && missable <= 1) CourseSeverity.CAREFUL else CourseSeverity.SAFE
}

/** How many classes a course can still miss while staying at or above 75%. */
private fun classesCanMiss(course: AttendanceCourse): Int? {
    val held = course.classesHeld ?: return null
    val attended = course.classesAttended ?: return null
    if (held <= 0.0) return null
    val maxHeld = floor(attended * 4.0 / 3.0)
    return (maxHeld - held).toInt().coerceAtLeast(0)
}

/** Consecutive classes needed to bring a below-75% course back to 75%. */
private fun classesNeededToRecover(course: AttendanceCourse): Int {
    val held = course.classesHeld ?: return 1
    val attended = course.classesAttended ?: return 1
    val needed = ceil(3.0 * held - 4.0 * attended).toInt()
    return needed.coerceAtLeast(1)
}

private fun severityBanner(
    severity: CourseSeverity,
    scoredCourses: List<AttendanceCourse>,
    allCount: Int,
): SeverityBannerData? = when (severity) {
    CourseSeverity.DANGER -> null
    CourseSeverity.CAREFUL -> {
        val close = scoredCourses.filter { severityFor(it) == CourseSeverity.CAREFUL }
        val worst = close.minByOrNull { classesCanMiss(it) ?: Int.MAX_VALUE }
        val missable = worst?.let(::classesCanMiss) ?: 0
        val count = close.size
        val title = if (count == 1) "1 course close to limit" else "$count courses close to limit"
        val detail = when {
            worst == null -> "Every course is close to the 75% minimum"
            count == 1 -> {
                val missCopy = when {
                    missable <= 0 -> "can't miss another class"
                    missable == 1 -> "can miss 1 more class"
                    else -> "can miss $missable more classes"
                }
                "${worst.name} (${worst.code}) $missCopy"
            }

            else -> {
                val missCopy = if (missable == 1) "1 class" else "$missable classes"
                "${worst.name} (${worst.code}) and ${count - 1} more can miss at most $missCopy"
            }
        }
        SeverityBannerData(title = title, detail = detail, severity = CourseSeverity.CAREFUL)
    }

    CourseSeverity.SAFE -> SeverityBannerData(
        title = if (allCount == 1) "1 course is safe" else "All $allCount courses are safe",
        detail = "Every course is comfortably above the 75% minimum",
        severity = CourseSeverity.SAFE,
    )
}

private fun AttendanceError.message(): String = when (this) {
    AttendanceError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    AttendanceError.PORTAL_CHANGED ->
        "AUMS returned an unexpected attendance page. The portal may have changed — try again in a bit."

    AttendanceError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    AttendanceError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    AttendanceError.UNKNOWN ->
        "Something went wrong while loading attendance. Please try again."
}

private data class ClassTotals(
    val attended: Double,
    val held: Double,
)

/** Totals are only shown when every row has both counts, so the sum is complete. */
private fun courseTotals(courses: List<AttendanceCourse>): ClassTotals? {
    if (courses.isEmpty()) return null
    if (courses.any { course -> course.classesHeld == null || course.classesAttended == null }) {
        return null
    }
    val held = courses.sumOf { course -> course.classesHeld ?: 0.0 }
    val attended = courses.sumOf { course -> course.classesAttended ?: 0.0 }
    if (held <= 0.0) return null
    return ClassTotals(attended = attended, held = held)
}

private fun roundPercentage(value: Double): Double = (value * 10.0).roundToInt() / 10.0

private fun formatPercentage(value: Double): String =
    if (value % 1.0 == 0.0) {
        "${value.toLong()}%"
    } else {
        String.format(Locale.getDefault(), "%.1f%%", value)
    }

private fun formatCount(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.getDefault(), "%.1f", rounded)
    }
}

@Composable
private fun rememberUpdatedLabel(fetchedAt: Long): String? {
    if (fetchedAt <= 0L) return null
    val now by produceState(initialValue = System.currentTimeMillis(), key1 = fetchedAt) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    return RelativeTime.updatedLabel(now, fetchedAt)
}
