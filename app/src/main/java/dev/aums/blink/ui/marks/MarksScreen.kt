package dev.aums.blink.ui.marks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.grades.WeightedSgpa
import dev.aums.blink.data.grades.GradeCalculator
import dev.aums.blink.data.grades.GradeEntry
import dev.aums.blink.data.grades.GradesError
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCell
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksComponent
import dev.aums.blink.data.marks.MarksCourse
import dev.aums.blink.data.marks.MarksError
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.data.marks.MarksSection
import dev.aums.blink.data.marks.MarksSemesterOption
import dev.aums.blink.data.marks.MarksUiState
import dev.aums.blink.ui.components.AmriGoPullToRefreshBox
import dev.aums.blink.ui.components.RelativeTime
import dev.aums.blink.ui.components.SkeletonBlock
import dev.aums.blink.ui.LocalBlinkTabActive
import dev.aums.blink.ui.LocalBlinkTabBarBottomInset
import dev.aums.blink.ui.ScrollToTopEffect
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Marks & Grades in the AmriGO visual language.
 *
 *  - Marks         exam scores: All courses, course detail, and Compare.
 *  - Grades        the portal's View Grades report plus official CGPA/SGPA
 *                  when published, otherwise a credit-weighted SGPA estimate
 *                  computed from the grade letters.
 *
 * AUMS publishes a matrix, not a score. There are no averages, totals or
 * percentages on the marks view, and no invented exam categories. Values are
 * the portal's own text, verbatim. Official CGPA/SGPA are shown when AUMS
 * publishes them; otherwise a credit-weighted SGPA estimate is shown and can
 * be refined in the full-screen course-credits page.
 *
 * [MarksUiState] is the single source of truth. The only local state is which
 * drill-down is open, saveable and scoped to the semester.
 */

private val CardShape = RoundedCornerShape(24.dp)
private val TileShape = RoundedCornerShape(16.dp)
private val ControlShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(50)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksScreen(
    state: MarksUiState,
    onSelectSemester: (String) -> Unit,
    onSelectSection: (MarksSection) -> Unit,
    onRefresh: () -> Unit,
    creditOverrides: Map<String, Int> = emptyMap(),
    onOpenCredits: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.semesters.isNotEmpty()) {
            SemesterSelector(
                semesters = state.semesters,
                selectedSemesterId = state.selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        }
        SectionSwitcher(
            selected = state.section,
            onSelect = onSelectSection,
            modifier = Modifier.padding(
                top = if (state.semesters.isEmpty()) 14.dp else 8.dp,
                bottom = 4.dp,
            ),
        )

        AmriGoPullToRefreshBox(
            isRefreshing = when (state.section) {
                MarksSection.MARKS -> state.isRefreshing && state.report != null
                MarksSection.GRADES -> state.grades.isRefreshing && state.grades.report != null
            },
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (state.section) {
                MarksSection.MARKS -> MarksContent(
                    state = state,
                    hasSemesterBar = state.semesters.isNotEmpty(),
                    onRefresh = onRefresh,
                )

                MarksSection.GRADES -> GradesContent(
                    state = state,
                    hasSemesterBar = state.semesters.isNotEmpty(),
                    creditOverrides = creditOverrides,
                    onOpenCredits = onOpenCredits,
                    onRefresh = onRefresh,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Semester selector and Marks/Grades switcher
// ---------------------------------------------------------------------------

@Composable
private fun SemesterSelector(
    semesters: List<MarksSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedIndex = semesters.indexOfFirst { option -> option.id == selectedSemesterId }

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
            .padding(top = 12.dp),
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
                    shape = PillShape,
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
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionSwitcher(
    selected: MarksSection,
    onSelect: (MarksSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = MarksSection.entries
    val selectedIndex = selected.ordinal
    val leftEdge = remember { Animatable(LiquidSegmentedMotion.leftTarget(selectedIndex)) }
    val rightEdge = remember { Animatable(LiquidSegmentedMotion.rightTarget(selectedIndex)) }
    val highlight = remember { Animatable(LiquidSegmentedMotion.highlightTarget(selectedIndex)) }
    var previousTarget by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex) {
        val travel = LiquidSegmentedMotion.travel(previousTarget, selectedIndex)
        previousTarget = selectedIndex
        if (travel == LiquidTravel.None) return@LaunchedEffect

        val targetLeft = LiquidSegmentedMotion.leftTarget(selectedIndex)
        val targetRight = LiquidSegmentedMotion.rightTarget(selectedIndex)
        val targetHighlight = LiquidSegmentedMotion.highlightTarget(selectedIndex)
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) {
            leftEdge.snapTo(targetLeft)
            rightEdge.snapTo(targetRight)
            highlight.snapTo(targetHighlight)
            return@LaunchedEffect
        }

        val leftSpec = LiquidSegmentedMotion.springFor(
            travel = travel,
            leading = travel == LiquidTravel.Left,
        )
        val rightSpec = LiquidSegmentedMotion.springFor(
            travel = travel,
            leading = travel == LiquidTravel.Right,
        )
        coroutineScope {
            launch {
                leftEdge.animateTo(
                    targetValue = targetLeft,
                    animationSpec = spring(
                        dampingRatio = leftSpec.dampingRatio,
                        stiffness = leftSpec.stiffness,
                    ),
                )
            }
            launch {
                rightEdge.animateTo(
                    targetValue = targetRight,
                    animationSpec = spring(
                        dampingRatio = rightSpec.dampingRatio,
                        stiffness = rightSpec.stiffness,
                    ),
                )
            }
            launch {
                highlight.animateTo(
                    targetValue = targetHighlight,
                    animationSpec = spring(
                        dampingRatio = LiquidSegmentedMotion.HIGHLIGHT_DAMPING,
                        stiffness = LiquidSegmentedMotion.HIGHLIGHT_STIFFNESS,
                    ),
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = "RESULT TYPE",
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            shape = PillShape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp)
                    .height(40.dp),
            ) {
                val indicatorColor = AmriGo.Primary
                Canvas(modifier = Modifier.matchParentSize()) {
                    val count = sections.size
                    if (count == 0 || size.width <= 0f || size.height <= 0f) return@Canvas
                    val segmentWidth = size.width / count
                    val left = (leftEdge.value * segmentWidth).coerceIn(0f, size.width)
                    val right = (rightEdge.value * segmentWidth).coerceIn(0f, size.width)
                    if (right <= left) return@Canvas

                    val width = right - left
                    val widthSegments = LiquidSegmentedMotion.widthInSegments(
                        leftEdge = leftEdge.value,
                        rightEdge = rightEdge.value,
                    )
                    val height = size.height * LiquidSegmentedMotion.verticalScale(widthSegments)
                    val top = (size.height - height) / 2f
                    val radius = CornerRadius(height / 2f, height / 2f)
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = radius,
                    )

                    // The sheen trails the capsule center slightly, so the
                    // liquid reads as a soft volume rather than a flat label.
                    val highlightX = (highlight.value * segmentWidth).coerceIn(left, right)
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.20f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Transparent,
                            ),
                            center = Offset(highlightX, top + height * 0.30f),
                            radius = maxOf(width * 1.05f, height * 3f),
                        ),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = radius,
                    )
                }

                Row(modifier = Modifier.matchParentSize()) {
                    sections.forEach { section ->
                        val isSelected = section == selected
                        val label = when (section) {
                            MarksSection.MARKS -> "Marks"
                            MarksSection.GRADES -> "Grades"
                        }
                        val icon: ImageVector = when (section) {
                            MarksSection.MARKS -> Icons.AutoMirrored.Filled.List
                            MarksSection.GRADES -> Icons.Filled.Star
                        }
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                AmriGo.OnPrimary
                            } else {
                                AmriGo.OnSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = 160),
                            label = "sectionContentColor",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.08f else 1f,
                            animationSpec = spring(
                                dampingRatio = 0.42f,
                                stiffness = 420f,
                            ),
                            label = "sectionIconScale",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(PillShape)
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Tab,
                                    onClick = { onSelect(section) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = AmriGoType.Label,
                                    color = contentColor,
                                )
                            }
                        }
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
private fun MarksContent(
    state: MarksUiState,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val report = state.report
    val error = state.error

    when {
        report != null -> ReportScaffold(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(
                title = "Couldn't load marks",
                message = error.message(),
                onRefresh = onRefresh,
            )
        }

        state.isSyncing -> MarksLoadingSkeleton(hasSemesterBar = hasSemesterBar)

        state.semesters.isEmpty() -> ScrollableStateContainer {
            NoSemestersState(onRefresh = onRefresh)
        }

        else -> ScrollableStateContainer {
            EmptyReportMessage(fetchedAt = null, onRefresh = onRefresh)
        }
    }
}

@Composable
private fun GradesContent(
    state: MarksUiState,
    hasSemesterBar: Boolean,
    creditOverrides: Map<String, Int>,
    onOpenCredits: () -> Unit,
    onRefresh: () -> Unit,
) {
    val grades = state.grades
    val report = grades.report
    val error = grades.error

    when {
        report != null -> GradesScaffold(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            creditOverrides = creditOverrides,
            onOpenCredits = onOpenCredits,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(
                title = "Couldn't load grades",
                message = error.message(),
                onRefresh = onRefresh,
            )
        }

        state.semesters.isEmpty() -> ScrollableStateContainer {
            NoSemestersState(
                title = "No grades published yet",
                body = "No published grades were found for your account. Pull down or retry to check again.",
                onRefresh = onRefresh,
            )
        }

        else -> GradesLoadingSkeleton(hasSemesterBar = hasSemesterBar)
    }
}

@Composable
private fun GradesLoadingSkeleton(hasSemesterBar: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = if (hasSemesterBar) 16.dp else 24.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(Modifier.width(104.dp).height(12.dp))
        SkeletonBlock(Modifier.width(176.dp).height(32.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBlock(Modifier.width(72.dp).height(12.dp))
            SkeletonBlock(Modifier.width(112.dp).height(12.dp))
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = AmriGo.SurfaceContainer,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SkeletonBlock(Modifier.width(112.dp).height(12.dp))
                    SkeletonBlock(Modifier.width(140.dp).height(32.dp))
                    SkeletonBlock(Modifier.width(180.dp).height(12.dp))
                }
                SkeletonBlock(Modifier.size(64.dp), TileShape)
            }
        }
        repeat(3) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                color = AmriGo.SurfaceContainer,
                border = BorderStroke(1.dp, AmriGo.Outline),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SkeletonBlock(Modifier.width(92.dp).height(16.dp))
                        SkeletonBlock(Modifier.width(170.dp).height(12.dp))
                        SkeletonBlock(Modifier.width(110.dp).height(10.dp))
                    }
                    SkeletonBlock(Modifier.size(64.dp, 54.dp), TileShape)
                }
            }
        }
    }
}

@Composable
private fun MarksLoadingSkeleton(hasSemesterBar: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = if (hasSemesterBar) 16.dp else 24.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(Modifier.width(96.dp).height(12.dp))
        SkeletonBlock(Modifier.width(176.dp).height(32.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBlock(Modifier.width(120.dp).height(12.dp))
            SkeletonBlock(Modifier.width(108.dp).height(12.dp))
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
                    SkeletonBlock(Modifier.width(84.dp).height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(2) {
                            SkeletonBlock(
                                Modifier
                                    .weight(1f)
                                    .height(64.dp),
                                TileShape,
                            )
                        }
                    }
                }
            }
        }
    }
}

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

// ---------------------------------------------------------------------------
// Grades: official CGPA/SGPA plus the credit-weighted SGPA estimate
// ---------------------------------------------------------------------------

@Composable
private fun GradesScaffold(
    report: GradesReport,
    error: GradesError?,
    hasSemesterBar: Boolean,
    creditOverrides: Map<String, Int>,
    onOpenCredits: () -> Unit,
    onRefresh: () -> Unit,
) {
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)
    val entries = report.entries
    val isEmpty = entries.isEmpty()
    val updated = rememberUpdatedLabel(report.fetchedAt)
    val topPadding = if (hasSemesterBar) 12.dp else 24.dp
    val sgpa = GradeCalculator.weightedSgpa(entries, creditOverrides)
    val sorted = GradeCalculator.sortForDisplay(entries)
    val backlogs = sorted.filter { entry -> GradeCalculator.isBacklog(entry.grade) }
    val creditsMeta = sgpa?.let { SgpaMeta(it.gradedCount, it.totalCredits) }
        ?: SgpaMeta(
            courses = entries.size,
            credits = entries.sumOf { entry ->
                GradeCalculator.creditFor(entry, creditOverrides)
                    .resolvedCredits
                    .coerceAtLeast(0)
            },
        )
    val creditsLine = if (isEmpty) null else semesterCreditsLine(creditsMeta)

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
        item(key = "grades-header") {
            ViewHeader(
                eyebrow = "GRADE REPORT",
                title = report.semesterLabel.ifBlank { "Grades" },
                subtitle = creditsLine,
                subtitleTrailing = creditsLine?.let { updated },
                actionLabel = null,
                actionIcon = Icons.AutoMirrored.Filled.List,
                onAction = null,
            )
        }

        if (error != null) {
            item(key = "grades-saved") {
                SavedDataBanner(
                    errorMessage = error.message(),
                    onRefresh = onRefresh,
                )
            }
        }

        if (isEmpty) {
            item(key = "grades-empty") {
                EmptyGradesMessage(
                    status = report.status,
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            if (backlogs.isNotEmpty()) {
                item(key = "grades-summary") {
                    SummaryRow(
                        primary = gradesBacklogLine(backlogs.size),
                        secondary = null,
                    )
                }
            }
            val officialCgpa = report.officialCgpa?.takeIf { value -> value > 0.0 }
            val officialSgpa = report.officialSgpa
            if (officialCgpa != null || officialSgpa != null || sgpa != null) {
                item(key = "grades-sgpa") {
                    GradeTiles(
                        officialCgpa = officialCgpa,
                        officialSgpa = officialSgpa,
                        estimatedSgpa = sgpa,
                        onOpenCredits = onOpenCredits,
                    )
                }
            }
            if (backlogs.isNotEmpty()) {
                item(key = "grades-backlog") {
                    BacklogBanner(backlogs = backlogs)
                }
            }
            item(key = "grades-label") {
                SectionTitle("Course grades")
            }
            itemsIndexed(
                items = sorted,
                key = { index, entry -> "grade:$index:${entry.courseCode}:${entry.grade}" },
            ) { _, entry ->
                GradeCard(entry = entry)
            }
        }
    }
}

@Composable
private fun GradeTiles(
    officialCgpa: Double?,
    officialSgpa: Double?,
    estimatedSgpa: WeightedSgpa?,
    onOpenCredits: () -> Unit,
) {
    // CGPA and SGPA always share one row when both are available; each
    // compact tile stacks its label + state pill above the value.
    if (officialCgpa != null && (officialSgpa != null || estimatedSgpa != null)) {
        PairedGradeTilesRow(
            officialCgpa = officialCgpa,
            officialSgpa = officialSgpa,
            estimatedSgpa = estimatedSgpa,
            onOpenCredits = onOpenCredits,
        )
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                officialCgpa != null -> GradeSummaryCard(
                    modifier = Modifier.fillMaxWidth(),
                    label = "CGPA",
                    tag = "official",
                    value = formatOfficialValue(officialCgpa),
                )

                officialSgpa != null -> GradeSummaryCard(
                    modifier = Modifier.fillMaxWidth(),
                    label = "SGPA",
                    tag = "official",
                    value = formatOfficialValue(officialSgpa),
                )

                estimatedSgpa != null -> GradeSummaryCard(
                    modifier = Modifier.fillMaxWidth(),
                    label = "SGPA",
                    tag = "expected",
                    value = estimatedSgpa.formatted,
                    prompt = sgpaWarningLines(estimatedSgpa)
                        .takeIf { it.isNotEmpty() }
                        ?.joinToString("\n"),
                    showChevron = true,
                    onClick = onOpenCredits,
                )
            }
        }
    }
}

@Composable
private fun PairedGradeTilesRow(
    officialCgpa: Double?,
    officialSgpa: Double?,
    estimatedSgpa: WeightedSgpa?,
    onOpenCredits: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (officialCgpa != null) {
            GradeSummaryCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "CGPA",
                tag = "official",
                value = formatOfficialValue(officialCgpa),
                compact = true,
            )
        }
        when {
            officialSgpa != null -> GradeSummaryCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "SGPA",
                tag = "official",
                value = formatOfficialValue(officialSgpa),
                compact = true,
            )

            estimatedSgpa != null -> GradeSummaryCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "SGPA",
                tag = "expected",
                value = estimatedSgpa.formatted,
                prompt = sgpaWarningLines(estimatedSgpa)
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString("\n"),
                showChevron = true,
                compact = true,
                onClick = onOpenCredits,
            )
        }
    }
}

@Composable
private fun BacklogBanner(backlogs: List<GradeEntry>) {
    val first = backlogs.first()
    val name = first.courseName.trim().ifBlank { first.courseCode }
    val code = first.courseCode.trim()
    val label = listOf(name, code.takeIf { it.isNotEmpty() }?.let { "($it)" })
        .filterNotNull()
        .joinToString(" ")
    val count = backlogs.size
    val title = if (count == 1) "1 backlog paper" else "$count backlog papers"
    val detail = if (count == 1) {
        "$label needs a supplementary exam to clear"
    } else {
        "$label and ${count - 1} more need a supplementary exam to clear"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = CardShape,
        color = AmriGo.Danger.copy(alpha = 0.08f),
        contentColor = AmriGo.Danger,
        border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Danger,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = AmriGoType.Title,
                    color = AmriGo.Danger,
                )
                Text(
                    text = detail,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GradeCard(entry: GradeEntry) {
    val code = entry.courseCode.ifBlank { "Course" }
    val name = entry.courseName.trim()
    val grade = entry.grade.trim()
    val backlog = GradeCalculator.isBacklog(grade)
    val meta = listOf(entry.type, entry.academicTermPeriod)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")
    val spoken = buildString {
        append(code)
        if (name.isNotEmpty()) append(", $name")
        append(": ")
        append(if (grade.isEmpty()) "no grade" else "grade $grade")
        if (backlog) append(", backlog")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(
            1.dp,
            if (backlog) AmriGo.Danger.copy(alpha = 0.40f) else AmriGo.Outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = code,
                        style = AmriGoType.Wordmark,
                        color = AmriGo.OnSurface,
                    )
                    if (backlog) {
                        BacklogPill()
                    }
                }
                if (name.isNotEmpty()) {
                    Text(
                        text = name,
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = AmriGoType.Caption,
                        color = AmriGo.Muted,
                    )
                }
            }
            GradeChip(grade = grade, backlog = backlog)
        }
    }
}

@Composable
private fun BacklogPill() {
    Surface(
        shape = PillShape,
        color = AmriGo.Danger.copy(alpha = 0.15f),
        contentColor = AmriGo.Danger,
        border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Danger,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "Backlog",
                style = AmriGoType.Chip,
                color = AmriGo.Danger,
                maxLines = 1,
            )
        }
    }
}

/**
 * Grade chip: deliberately wide with Manrope bold so a single "O" (Outstanding)
 * reads as a letter, not a zero.
 */
@Composable
private fun GradeChip(
    grade: String,
    backlog: Boolean,
) {
    val accent = if (backlog) AmriGo.Danger else AmriGo.OnSurface
    val container = if (backlog) AmriGo.Danger.copy(alpha = 0.12f) else AmriGo.Surface
    val border = if (backlog) AmriGo.Danger.copy(alpha = 0.35f) else AmriGo.OutlineSubtle
    Surface(
        shape = ControlShape,
        color = container,
        contentColor = accent,
        border = BorderStroke(1.dp, border),
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 64.dp)
                .heightIn(min = 54.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = grade.ifEmpty { "—" },
                style = AmriGoType.Grade,
                color = accent,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyGradesMessage(
    status: String,
    fetchedAt: Long?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusLower = status.lowercase()
    val notPublished = statusLower.contains("not published") ||
        statusLower.contains("no record") ||
        statusLower.contains("no data") ||
        statusLower.contains("not found")
    val title = if (notPublished) {
        "Result not published"
    } else {
        "No grades published for this semester"
    }
    val body = if (notPublished) {
        "The portal says grades for this semester aren't published yet. Pull down or retry to check again."
    } else {
        "Nothing has been posted yet. Pull down to check again."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIcon(icon = Icons.Filled.DateRange)
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val updated = rememberUpdatedLabel(fetchedAt)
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
        RefreshButton(onClick = onRefresh)
    }
}

// ---------------------------------------------------------------------------
// The marks report: header, summary, and the three views
// ---------------------------------------------------------------------------

@Composable
private fun ReportScaffold(
    report: MarksReport,
    error: MarksError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val courses = report.courses
    val components = report.components
    val isEmpty = courses.isEmpty() || components.isEmpty()
    val updated = rememberUpdatedLabel(report.fetchedAt)

    var detailIndex by rememberSaveable(report.semesterId) { mutableIntStateOf(-1) }
    var compareIndex by rememberSaveable(report.semesterId) { mutableIntStateOf(-1) }

    val openCourse = detailIndex.takeIf { index -> index in courses.indices }
    val openExam = compareIndex.takeIf { index -> index in components.indices }
    val isActive = LocalBlinkTabActive.current
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current

    BackHandler(enabled = isActive && (openCourse != null || openExam != null)) {
        detailIndex = -1
        compareIndex = -1
    }

    val modeKey = when {
        openCourse != null -> "detail:$openCourse"
        openExam != null -> "compare:$openExam"
        else -> "courses"
    }
    val listState = rememberLazyListState()
    LaunchedEffect(modeKey) { listState.scrollToItem(0) }
    ScrollToTopEffect(listState)

    val openCompare: () -> Unit = { compareIndex = defaultCompareIndex(components) }
    val openCompareAt: (Int) -> Unit = { componentIndex ->
        detailIndex = -1
        compareIndex = componentIndex
    }
    val topPadding = if (hasSemesterBar) 12.dp else 24.dp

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
        item(key = "header") {
            when {
                openCourse != null -> DetailHeader(
                    courseCode = courseCode(courses[openCourse], openCourse),
                    onBack = { detailIndex = -1 },
                )

                openExam != null -> ViewHeader(
                    eyebrow = "EXAM RESULTS",
                    title = "Compare",
                    actionLabel = "All courses",
                    actionIcon = Icons.AutoMirrored.Filled.ArrowBack,
                    onAction = { compareIndex = -1 },
                )

                else -> ViewHeader(
                    eyebrow = "EXAM RESULTS",
                    title = report.semesterLabel.ifBlank { "Marks" },
                    actionLabel = if (isEmpty) null else "Compare",
                    actionIcon = Icons.AutoMirrored.Filled.List,
                    onAction = if (isEmpty) null else openCompare,
                )
            }
        }

        if (error != null) {
            item(key = "saved") {
                SavedDataBanner(
                    errorMessage = error.message(),
                    onRefresh = onRefresh,
                )
            }
        }

        if (!isEmpty) {
            item(key = "summary") {
                val primary = if (openCourse != null) {
                    val entries = entriesFor(components, openCourse)
                    detailCountsLine(
                        reported = entries.count { entry -> entry.isReported },
                        waiting = entries.count { entry -> !entry.isReported },
                    )
                } else {
                    countsLine(courses.size, components.size)
                }
                SummaryRow(primary = primary, secondary = updated)
            }
        }

        if (isEmpty) {
            item(key = "empty") {
                EmptyReportMessage(
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else if (openCourse != null) {
            val code = courseCode(courses[openCourse], openCourse)
            val entries = entriesFor(components, openCourse)
            val reported = entries.filter { entry -> entry.isReported }
            val waiting = entries.filter { entry -> !entry.isReported }

            if (reported.isNotEmpty()) {
                item(key = "reported-label") {
                    GroupLabel(
                        title = "REPORTED MARKS",
                        trailing = "${reported.size} of ${entries.size}",
                    )
                }
                item(key = "reported-panel") {
                    ExamPanel(entries = reported, courseCode = code)
                }
            }

            if (waiting.isNotEmpty()) {
                item(key = "waiting-label") {
                    GroupLabel(
                        title = "WAITING FOR MARKS",
                        trailing = "${waiting.size} of ${entries.size}",
                    )
                }
                item(key = "waiting-panel") {
                    ExamPanel(entries = waiting, courseCode = code)
                }
            }

            if (entries.isEmpty()) {
                item(key = "detail-none") {
                    NotePanel(text = "No marks yet")
                }
            }
        } else if (openExam != null) {
            val component = components[openExam]
            item(key = "compare-label") {
                SectionTitle("Choose an exam")
            }
            item(key = "compare-chips") {
                ExamChipRow(
                    components = components,
                    selectedIndex = openExam,
                    onSelect = { index -> compareIndex = index },
                )
            }
            item(key = "compare-exam") {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = component.examName.ifBlank { "Exam ${openExam + 1}" },
                        style = AmriGoType.Wordmark,
                        color = AmriGo.OnSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    val meta = componentMeta(component)
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                }
            }
            item(key = "compare-panel") {
                ComparePanel(component = component, courses = courses)
            }
        } else {
            item(key = "courses-label") {
                SectionTitle("All courses")
            }
            itemsIndexed(
                items = courses,
                key = { index, course -> "course:$index:${course.code}" },
            ) { index, course ->
                CourseCard(
                    course = course,
                    courseIndex = index,
                    components = components,
                    onOpen = {
                        detailIndex = index
                        compareIndex = -1
                    },
                    onCompare = openCompareAt,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Headers and summary
// ---------------------------------------------------------------------------

@Composable
private fun ViewHeader(
    eyebrow: String,
    title: String,
    actionLabel: String?,
    actionIcon: ImageVector,
    onAction: (() -> Unit)?,
    subtitle: String? = null,
    subtitleTrailing: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                style = AmriGoType.Eyebrow,
                color = AmriGo.Primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = AmriGoType.Display,
                color = AmriGo.OnSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank() || !subtitleTrailing.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (!subtitleTrailing.isNullOrBlank()) {
                        Text(
                            text = subtitleTrailing,
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            HeaderAction(
                label = actionLabel,
                icon = actionIcon,
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun DetailHeader(
    courseCode: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            onClick = onBack,
            modifier = Modifier
                .size(40.dp)
                .semantics { contentDescription = "Back to all courses" },
            shape = CircleShape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurfaceVariant,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "EXAM DETAILS",
                style = AmriGoType.Eyebrow,
                color = AmriGo.Primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = courseCode,
                style = AmriGoType.Display,
                color = AmriGo.OnSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}

@Composable
private fun HeaderAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        shape = PillShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = AmriGoType.Label,
            )
        }
    }
}

@Composable
private fun SummaryRow(
    primary: String?,
    secondary: String?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!primary.isNullOrBlank()) {
                Text(
                    text = primary,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurface,
                )
            }
            Spacer(Modifier.weight(1f))
            if (!secondary.isNullOrBlank()) {
                Text(
                    text = secondary,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AmriGo.OutlineSubtle),
        )
    }
}

@Composable
private fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = AmriGoType.Title,
        color = AmriGo.OnSurface,
        modifier = modifier,
    )
}

@Composable
private fun GroupLabel(
    title: String,
    trailing: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            text = trailing,
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// All courses
// ---------------------------------------------------------------------------

@Composable
private fun CourseCard(
    course: MarksCourse,
    courseIndex: Int,
    components: List<MarksComponent>,
    onOpen: () -> Unit,
    onCompare: (Int) -> Unit,
) {
    val code = courseCode(course, courseIndex)
    val entries = entriesFor(components, courseIndex)
    val reported = entries.filter { entry -> entry.isReported }
    val notPublished = entries.filter { entry -> entry.cell.status == MarkCellStatus.NOT_PUBLISHED }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = code,
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                DetailsAction(courseCode = code, onClick = onOpen)
            }

            if (reported.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                ScoreTiles(
                    entries = reported,
                    courseCode = code,
                    onCompare = onCompare,
                )
            }

            CourseNotes(
                reportedCount = reported.size,
                notPublished = notPublished,
            )
        }
    }
}

@Composable
private fun ScoreTiles(
    entries: List<CourseEntry>,
    courseCode: String,
    onCompare: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 420.dp) 3 else 2
        val rows = entries.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                val wide = row.size == 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { entry ->
                        ScoreTile(
                            entry = entry,
                            courseCode = courseCode,
                            wide = wide,
                            onCompare = onCompare,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreTile(
    entry: CourseEntry,
    courseCode: String,
    wide: Boolean,
    onCompare: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val examName = entry.examName()
    val description = scoreDescription(
        cell = entry.cell,
        examName = examName,
        courseCode = courseCode,
    )

    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(TileShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Compare across courses",
                onClick = { onCompare(entry.componentIndex) },
            )
            .semantics { contentDescription = description },
        shape = TileShape,
        color = AmriGo.Surface,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.OutlineSubtle),
    ) {
        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = examName,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = entry.cell.display,
                    style = scoreStyle(),
                    color = AmriGo.OnSurface,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .clearAndSetSemantics {},
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = examName,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
                Text(
                    text = entry.cell.display,
                    style = scoreStyle(),
                    color = AmriGo.OnSurface,
                )
            }
        }
    }
}

@Composable
private fun CourseNotes(
    reportedCount: Int,
    notPublished: List<CourseEntry>,
) {
    if (reportedCount == 0 && notPublished.isEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = "No marks yet",
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
        return
    }

    if (notPublished.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            NotPublishedBadge()
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (notPublished.size == 1) {
                    notPublished.first().examName()
                } else {
                    "${notPublished.size} exams"
                },
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DetailsAction(
    courseCode: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(PillShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Show every exam for $courseCode",
                onClick = onClick,
            )
            .heightIn(min = 40.dp)
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Details",
            style = AmriGoType.Label,
            color = AmriGo.Primary,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AmriGo.Primary,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Course detail
// ---------------------------------------------------------------------------

@Composable
private fun ExamPanel(
    entries: List<CourseEntry>,
    courseCode: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AmriGo.OutlineSubtle),
                    )
                }
                ExamRow(entry = entry, courseCode = courseCode)
            }
        }
    }
}

@Composable
private fun ExamRow(
    entry: CourseEntry,
    courseCode: String,
) {
    val examName = entry.examName()
    val description = markDescription(
        cell = entry.cell,
        examName = examName,
        courseCode = courseCode,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = examName,
            style = AmriGoType.Body,
            color = AmriGo.OnSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        MarkValue(cell = entry.cell)
    }
}

@Composable
private fun NotePanel(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurfaceVariant,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Text(
            text = text,
            style = AmriGoType.Body,
            modifier = Modifier.padding(16.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Compare
// ---------------------------------------------------------------------------

@Composable
private fun ExamChipRow(
    components: List<MarksComponent>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (selectedIndex in components.indices) {
            listState.scrollToItem(selectedIndex)
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        itemsIndexed(
            items = components,
            key = { index, _ -> "exam-chip:$index" },
        ) { index, component ->
            ExamChip(
                label = component.examName.ifBlank { "Exam ${index + 1}" },
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun ExamChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        shape = PillShape,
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
                text = label,
                style = AmriGoType.Label,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ComparePanel(
    component: MarksComponent,
    courses: List<MarksCourse>,
) {
    val examName = component.examName.ifBlank { "Exam" }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            courses.forEachIndexed { index, course ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AmriGo.OutlineSubtle),
                    )
                }
                val cell = component.cells.getOrNull(index)
                    ?: MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
                CompareRow(
                    courseCode = courseCode(course, index),
                    cell = cell,
                    examName = examName,
                )
            }
        }
    }
}

@Composable
private fun CompareRow(
    courseCode: String,
    cell: MarkCell,
    examName: String,
) {
    val description = markDescription(
        cell = cell,
        examName = examName,
        courseCode = courseCode,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = courseCode,
            style = AmriGoType.Title,
            color = AmriGo.OnSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        MarkValue(cell = cell)
    }
}

// ---------------------------------------------------------------------------
// Shared value pieces
// ---------------------------------------------------------------------------

@Composable
private fun MarkValue(
    cell: MarkCell,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.widthIn(min = 72.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        when (cell.status) {
            MarkCellStatus.SCORE -> Text(
                text = cell.display,
                style = scoreStyle(),
                color = AmriGo.OnSurface,
                textAlign = TextAlign.End,
            )

            MarkCellStatus.OTHER -> Text(
                text = cell.display.ifBlank { "No mark" },
                style = AmriGoType.Title,
                color = AmriGo.OnSurfaceVariant,
                textAlign = TextAlign.End,
            )

            MarkCellStatus.NOT_PUBLISHED -> NotPublishedBadge()

            MarkCellStatus.EMPTY -> Text(
                text = "No mark",
                style = AmriGoType.BodySmall,
                color = AmriGo.OnSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun NotPublishedBadge() {
    Surface(
        shape = PillShape,
        color = AmriGo.Surface,
        contentColor = AmriGo.OnSurfaceVariant,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Text(
            text = "Not published",
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun scoreStyle(): TextStyle =
    AmriGoType.Wordmark.copy(fontFeatureSettings = "tnum")

// ---------------------------------------------------------------------------
// Errors and empty states
// ---------------------------------------------------------------------------

@Composable
private fun SavedDataBanner(
    errorMessage: String,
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
                        text = errorMessage,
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
    title: String,
    message: String,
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
                .background(AmriGo.Danger.copy(alpha = 0.12f), ControlShape),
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
            text = title,
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(label = "Retry", onClick = onRefresh)
    }
}

@Composable
private fun NoSemestersState(
    onRefresh: () -> Unit,
    title: String = "No marks published yet",
    body: String = "No published marks were found for your account. Pull down or retry to check again.",
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIcon(icon = Icons.Filled.DateRange)
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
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
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyIcon(icon = Icons.Filled.DateRange)
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No marks published for this semester",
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
        val updated = rememberUpdatedLabel(fetchedAt)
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
        RefreshButton(onClick = onRefresh)
    }
}

@Composable
private fun EmptyIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(AmriGo.SurfaceContainer, ControlShape),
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

@Composable
private fun RefreshButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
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

// ---------------------------------------------------------------------------
// Data helpers
// ---------------------------------------------------------------------------

/** One component's value for one course, keeping the component's portal index. */
private data class CourseEntry(
    val componentIndex: Int,
    val component: MarksComponent,
    val cell: MarkCell,
)

/**
 * A course's entries in portal component order. Components whose row is short
 * of this course's column are skipped rather than invented as blank marks.
 */
private fun entriesFor(
    components: List<MarksComponent>,
    courseIndex: Int,
): List<CourseEntry> = components.mapIndexedNotNull { index, component ->
    val cell = component.cells.getOrNull(courseIndex) ?: return@mapIndexedNotNull null
    CourseEntry(componentIndex = index, component = component, cell = cell)
}

/** A score or a reported non-numeric mark (for example "AB") is a real result. */
private val CourseEntry.isReported: Boolean
    get() = cell.status == MarkCellStatus.SCORE || cell.status == MarkCellStatus.OTHER

private fun CourseEntry.examName(): String =
    component.examName.ifBlank { "Exam ${componentIndex + 1}" }

private fun courseCode(course: MarksCourse, index: Int): String =
    course.code.ifBlank { "Course ${index + 1}" }

/**
 * Where Compare lands when opened from the header: the first exam that has at
 * least one score somewhere, so the comparison opens on something real.
 */
private fun defaultCompareIndex(components: List<MarksComponent>): Int {
    val withScore = components.indexOfFirst { component ->
        component.cells.any { cell -> cell.status == MarkCellStatus.SCORE }
    }
    return if (withScore >= 0) withScore else 0
}

// ---------------------------------------------------------------------------
// Copy and formatting
// ---------------------------------------------------------------------------

private fun countsLine(courseCount: Int, examCount: Int): String {
    val courses = if (courseCount == 1) "1 course" else "$courseCount courses"
    val exams = if (examCount == 1) "1 exam" else "$examCount exams"
    return "$courses · $exams"
}

private fun detailCountsLine(reported: Int, waiting: Int): String = when {
    reported == 0 && waiting == 0 -> "No marks yet"
    waiting == 0 -> "$reported reported"
    reported == 0 -> "$waiting waiting for marks"
    else -> "$reported reported · $waiting waiting"
}

private fun gradesBacklogLine(backlogCount: Int): String? = when {
    backlogCount <= 0 -> null
    backlogCount == 1 -> "1 backlog"
    else -> "$backlogCount backlogs"
}

private fun componentMeta(component: MarksComponent): String =
    listOf(component.academicPeriod, component.examType)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")

/** Spoken value of a mark, so no cell is ever read as a bare "NP" or dash. */
private fun spokenValue(cell: MarkCell): String = when (cell.status) {
    MarkCellStatus.SCORE -> cell.display.ifBlank { "no mark" }
    MarkCellStatus.OTHER -> cell.display.ifBlank { "no mark" }
    MarkCellStatus.NOT_PUBLISHED -> "not published"
    MarkCellStatus.EMPTY -> "no mark"
}

private fun markDescription(
    cell: MarkCell,
    examName: String,
    courseCode: String,
): String = "$examName, $courseCode: ${spokenValue(cell)}"

private fun scoreDescription(
    cell: MarkCell,
    examName: String,
    courseCode: String,
): String = "$examName, $courseCode: ${spokenValue(cell)}. Compare across courses"

private fun MarksError.message(): String = when (this) {
    MarksError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    MarksError.PORTAL_CHANGED ->
        "AUMS returned an unexpected marks page. The portal may have changed — try again in a bit."

    MarksError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    MarksError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    MarksError.UNKNOWN ->
        "Something went wrong while loading marks. Please try again."
}

private fun GradesError.message(): String = when (this) {
    GradesError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    GradesError.PORTAL_CHANGED ->
        "AUMS returned an unexpected grades page. The portal may have changed — try again in a bit."

    GradesError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    GradesError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    GradesError.UNKNOWN ->
        "Something went wrong while loading grades. Please try again."
}

/**
 * Relative "Updated …" label that ticks every 30 seconds, matching Home and
 * Attendance ("Updated just now", "Updated 2 min ago").
 */
@Composable
private fun rememberUpdatedLabel(fetchedAt: Long?): String? {
    val timestamp = fetchedAt?.takeIf { it > 0L } ?: return null
    val now by produceState(
        initialValue = System.currentTimeMillis(),
        key1 = timestamp,
    ) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    return RelativeTime.updatedLabel(now, timestamp)
}
