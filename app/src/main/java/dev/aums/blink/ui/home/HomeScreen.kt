package dev.aums.blink.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.home.AttendanceSeverity
import dev.aums.blink.data.home.HomeAssignmentStatus
import dev.aums.blink.data.home.HomeAttendanceSummary
import dev.aums.blink.data.home.HomeFeedBuilder
import dev.aums.blink.data.home.HomeFeedItem
import dev.aums.blink.data.home.HomeOverview
import dev.aums.blink.data.home.HomeUiState
import dev.aums.blink.data.profile.ProgramBranchFormatter
import dev.aums.blink.data.update.UpdateUiState
import dev.aums.blink.data.update.formatApkSize
import dev.aums.blink.ui.LocalBlinkHomeSettled
import dev.aums.blink.ui.LocalBlinkTabActive
import dev.aums.blink.ui.LocalBlinkTabBarBottomInset
import dev.aums.blink.ui.LocalBlinkTopBarAvatarCenter
import dev.aums.blink.ui.LocalHomeAvatarFlight
import dev.aums.blink.ui.ScrollToTopEffect
import dev.aums.blink.ui.components.AmriGoLoadingIndicator
import dev.aums.blink.ui.components.AmriGoPullToRefreshBox
import dev.aums.blink.ui.components.RelativeTime
import dev.aums.blink.ui.components.StudentAvatar
import dev.aums.blink.ui.components.UpdateDownloadIcon
import dev.aums.blink.ui.components.rememberPullToRefreshContentOffsetPx
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect


private val CardShape = RoundedCornerShape(24.dp)
private val ControlShape = RoundedCornerShape(16.dp)

/**
 * First landing tab: student hero, attendance ring with severity colouring,
 * and the latest-updates feed (deadlines, releases, grades, marks) built from
 * cached portal data with pull-to-refresh using the expressive indicator.
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenAssignment: (String) -> Unit,
    onOpenGrades: () -> Unit,
    onOpenMarks: () -> Unit,
    onOpenSites: () -> Unit,
    onMarkSeen: (Collection<String>) -> Unit,
    updateState: UpdateUiState,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val listState = rememberLazyListState()
    val pullState = rememberPullToRefreshState()
    val pullThresholdPx = with(LocalDensity.current) {
        PullToRefreshDefaults.PositionalThreshold.toPx()
    }
    val pullRefreshing = state.isRefreshing && !state.isInitialLoading
    val pullOffset = rememberPullToRefreshContentOffsetPx(
        state = pullState,
        isRefreshing = pullRefreshing,
        thresholdPx = pullThresholdPx,
    )
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current
    val headerAvatarCenter = LocalBlinkTopBarAvatarCenter.current
    val homeSettled = LocalBlinkHomeSettled.current
    val tabActive = LocalBlinkTabActive.current
    val avatarFlight = LocalHomeAvatarFlight.current

    ScrollToTopEffect(listState)
    var heroAvatarCenter by remember { mutableStateOf<Offset?>(null) }
    val heroCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }

    // Re-measure once the pager is parked on Home; during page swipes the
    // layout coordinates are off-screen/translating and must not be captured.
    LaunchedEffect(homeSettled) {
        if (homeSettled) {
            val coords = heroCoordsHolder[0]
            val atTop = listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset == 0
            // Only capture the hero slot in its resting geometry; while the
            // pull-to-refresh wrapper translates the list, boundsInRoot moves
            // with it and would corrupt the avatar flight baseline.
            if (coords != null && coords.isAttached && atTop && pullOffset.value == 0f) {
                heroAvatarCenter = coords.boundsInRoot().center
            }
        }
    }

    // Scroll-driven collapse: the distance the hero avatar travels is the same
    // distance the list scrolls, so the avatar is translated 1:1 with the
    // content while it scales down into the fixed top-bar corner. This is kept
    // as a live snapshot State read by the shell/overlay directly (no
    // SideEffect publication), so top-bar and flight updates land in the same
    // frame as the scroll instead of lagging behind by a composition pass.
    val collapseProgress = remember(headerAvatarCenter, listState, pullOffset) {
        derivedStateOf {
            val start = heroAvatarCenter
            val end = headerAvatarCenter
            val pull = pullOffset.value
            if (start != null && end != null) {
                val effectiveStartY = start.y + pull
                val distance = (effectiveStartY - end.y).coerceAtLeast(1f)
                val scrolled = if (listState.firstVisibleItemIndex > 0) {
                    distance
                } else {
                    listState.firstVisibleItemScrollOffset.toFloat()
                }
                (scrolled / distance).coerceIn(0f, 1f)
            } else {
                if (listState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    ((listState.firstVisibleItemScrollOffset + pull) / 240f)
                        .coerceIn(0f, 1f)
                }
            }
        }
    }
    // Only the visibility flip toggles; reading this derived boolean keeps
    // per-frame scroll work out of the Home/hero composition scopes.
    val showHeroAvatar = remember(collapseProgress) {
        derivedStateOf {
            heroAvatarCenter == null || collapseProgress.value <= 0.005f
        }
    }
    val now by produceState(
        initialValue = System.currentTimeMillis(),
        key1 = state.lastSyncedAt,
        key2 = state.isSyncing,
    ) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val displayName = state.profile?.name?.takeIf { it.isNotBlank() } ?: "Student"
    val greeting = HomeFeedBuilder.greetingFor(
        Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY),
    )

    // Pages stay composed off-screen for smooth pill switches, so only mark
    // feed items seen while Home is the active tab.
    LaunchedEffect(state.assignments, state.updates, tabActive) {
        if (!tabActive) return@LaunchedEffect
        val keys = (state.assignments + state.updates)
            .flatMap { it.memberKeys }
            .distinct()
        if (keys.isNotEmpty()) onMarkSeen(keys)
    }

    SideEffect {
        avatarFlight?.progressSource = collapseProgress
        avatarFlight?.pullOffsetSource = pullOffset
        avatarFlight?.startCenter = heroAvatarCenter
    }

    val heroGlow = AmriGo.Primary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface),
    ) {
        // Subtle radial glow behind the hero.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(288.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                heroGlow.copy(alpha = 0.09f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.22f, size.height * 0.28f),
                            radius = maxOf(size.width, size.height) * 0.68f,
                        ),
                    )
                },
        )

        Column(modifier = Modifier.fillMaxSize()) {
            AmriGoPullToRefreshBox(
                isRefreshing = pullRefreshing,
                onRefresh = onRefresh,
                state = pullState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 28.dp + tabBarBottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "hero") {
                        HeroBlock(
                            greeting = greeting,
                            name = displayName,
                            animateName = state.profile?.name?.isNotBlank() == true,
                            rollNumber = state.profile?.rollNumber.orEmpty(),
                            branch = ProgramBranchFormatter.format(
                                state.profile?.programBranch.orEmpty(),
                            ),
                            semester = state.attendance?.semesterLabel,
                            photo = state.photo,
                            showAvatarState = showHeroAvatar,
                            onOpenProfile = onOpenProfile,
                            onAvatarPositioned = { coords ->
                                heroCoordsHolder[0] = coords
                                val atTop = listState.firstVisibleItemIndex == 0 &&
                                    listState.firstVisibleItemScrollOffset == 0
                                if (homeSettled && atTop && pullOffset.value == 0f) {
                                    val center = coords.boundsInRoot().center
                                    if (heroAvatarCenter != center) {
                                        heroAvatarCenter = center
                                    }
                                }
                            },
                        )
                    }

                    if (!state.isInitialLoading) {
                        state.overview?.let { overview ->
                            item(key = "overview") {
                                OverviewGrid(
                                    overview = overview,
                                    attendance = state.attendance,
                                    onOpenAttendance = onOpenAttendance,
                                    onOpenSites = onOpenSites,
                                )
                            }
                        }
                    }

                    if (updateState.available != null) {
                        item(key = "update-banner") {
                            UpdateBanner(
                                state = updateState,
                                onDownload = onDownloadUpdate,
                                onInstall = onInstallUpdate,
                            )
                        }
                    }

                    item(key = "updates-header") {
                        UpdatesHeader(
                            isSyncing = state.isRefreshing,
                            updatedLabel = HomeFeedBuilder.updatedLabel(now, state.lastSyncedAt),
                        )
                    }

                    if (state.isInitialLoading) {
                        item(key = "skeleton-attendance") { AttendanceSkeleton() }
                        items(2) { SkeletonCard() }
                        item(key = "skeleton-grade") { SkeletonWideCard() }
                    } else {
                        val attendance = state.attendance
                        if (attendance == null &&
                            state.assignments.isEmpty() &&
                            state.updates.isEmpty()
                        ) {
                            item(key = "empty") { EmptyFeedCard() }
                        }

                        attendance?.let { summary ->
                            item(key = "attendance") {
                                AttendanceCard(
                                    summary = summary,
                                    onClick = onOpenAttendance,
                                )
                            }
                        }

                        if (state.assignments.isNotEmpty()) {
                            item(key = "assignments-label") { GroupLabel("Assignments") }
                            items(
                                count = state.assignments.size,
                                key = { index -> state.assignments[index].key },
                            ) { index ->
                                val item = state.assignments[index]
                                FeedCard(
                                    item = item,
                                    now = now,
                                    onClick = { onOpenAssignment(item.detailUrl) },
                                )
                            }
                        }

                        if (state.updates.isNotEmpty()) {
                            item(key = "updates-label") { GroupLabel("Marks & grades") }
                            items(
                                count = state.updates.size,
                                key = { index -> state.updates[index].key },
                            ) { index ->
                                FeedCard(
                                    item = state.updates[index],
                                    now = now,
                                    onClick = { item ->
                                        when (item) {
                                            is HomeFeedItem.MarksSummary -> onOpenMarks()
                                            is HomeFeedItem.GradesSummary -> onOpenGrades()
                                            else -> Unit
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBlock(
    greeting: String,
    name: String,
    animateName: Boolean,
    rollNumber: String,
    branch: String,
    semester: String?,
    photo: ByteArray?,
    showAvatarState: State<Boolean>,
    onOpenProfile: () -> Unit,
    onAvatarPositioned: (LayoutCoordinates) -> Unit,
) {
    val showAvatar by showAvatarState
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = greeting,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
                UsernameDecodeText(
                    name = name,
                    animate = animateName,
                    style = AmriGoType.Display,
                    color = AmriGo.OnSurface,
                    scrambleColor = AmriGo.Muted,
                )
                if (rollNumber.isNotBlank()) {
                    Text(
                        text = rollNumber,
                        style = AmriGoType.Mono,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }
            // Avatar slot: shows the avatar at rest; once scrolling starts the
            // shell-level flight overlay takes over from this exact center and
            // carries the same picture up into the fixed top-bar corner.
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .onGloballyPositioned { coords ->
                        onAvatarPositioned(coords)
                    },
            ) {
                if (showAvatar) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenProfile)
                            .semantics { contentDescription = "Open profile menu" },
                    ) {
                        StudentAvatar(photo = photo, name = name, size = 96.dp)
                    }
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (branch.isNotBlank()) {
                Text(
                    text = branch,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (!semester.isNullOrBlank()) {
                AccentPill(text = semester, color = AmriGo.Primary)
            }
        }
    }
}

@Composable
private fun OverviewGrid(
    overview: HomeOverview,
    attendance: HomeAttendanceSummary?,
    onOpenAttendance: () -> Unit,
    onOpenSites: () -> Unit,
) {
    val held = attendance?.heldClasses
    val attended = attendance?.attendedClasses
    val attendedValue = if (held != null && attended != null) {
        "${formatClassCount(attended)}/${formatClassCount(held)}"
    } else {
        "—"
    }
    val attendedCaption = attendance?.absentClasses?.let { absent ->
        "${formatClassCount(absent)} absent"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                modifier = Modifier.weight(1f),
                label = "Courses",
                value = if (overview.courseCount > 0) overview.courseCount.toString() else "—",
                caption = when {
                    overview.atRiskCount > 0 -> "${overview.atRiskCount} need attention"
                    overview.courseCount > 0 -> "Current semester"
                    else -> null
                },
                onClick = onOpenAttendance,
            )
            StatTile(
                modifier = Modifier.weight(1f),
                label = "Classes attended",
                value = attendedValue,
                caption = attendedCaption,
                onClick = onOpenAttendance,
            )
        }
        OpenAssignmentsTile(
            pending = overview.pendingAssignments,
            onClick = onOpenSites,
        )
    }
}

@Composable
private fun OpenAssignmentsTile(
    pending: Int,
    onClick: () -> Unit,
) {
    val accent = when {
        pending <= 2 -> AmriGo.Primary
        pending <= 5 -> AmriGo.Warning
        else -> AmriGo.Danger
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ClipboardCheckGlyph(
                            color = accent,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Open assignments",
                            style = AmriGoType.Title,
                            color = AmriGo.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (pending > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = pending.toString(),
                                style = AmriGoType.Display,
                                color = AmriGo.OnSurface,
                                maxLines = 1,
                            )
                            AccentPill(
                                text = if (pending == 1) "Pending task" else "Pending tasks",
                                color = accent,
                                verticalPadding = 4.dp,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "You're all caught up!",
                            style = AmriGoType.Wordmark.copy(
                                fontSize = 21.sp,
                                lineHeight = 26.sp,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = AmriGo.OnSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "No pending assignments at the moment.",
                            style = AmriGoType.BodySmall,
                            color = AmriGo.OnSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AssignmentIllustration(
                    pending = pending,
                    accent = accent,
                    modifier = Modifier.size(width = 88.dp, height = 84.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AmriGo.OutlineSubtle),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pending > 0) {
                    ClockGlyph(
                        color = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (pending == 1) "1 task to finish" else "$pending tasks to finish",
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "View assignments",
                        style = AmriGoType.Chip,
                        color = accent,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    AccentPill(
                        text = "All clear",
                        color = accent,
                        icon = Icons.Filled.CheckCircle,
                        verticalPadding = 4.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardCheckGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val surfaceContainer = AmriGo.SurfaceContainer
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = size.minDimension * 0.09f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.20f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.14f),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = surfaceContainer,
            topLeft = Offset(w * 0.34f, h * 0.04f),
            size = Size(w * 0.32f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.08f),
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.04f),
            size = Size(w * 0.32f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.08f),
            style = Stroke(width = stroke),
        )
        val check = Path().apply {
            moveTo(w * 0.33f, h * 0.55f)
            lineTo(w * 0.45f, h * 0.67f)
            lineTo(w * 0.68f, h * 0.42f)
        }
        drawPath(
            path = check,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun ClockGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension * 0.42f
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = size.minDimension * 0.09f
        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - radius * 0.55f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + radius * 0.45f, center.y + radius * 0.15f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun AssignmentIllustration(
    pending: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val badgeGround = AmriGo.SurfaceContainer
    val onAccent = AmriGo.OnPrimary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val unit = size.minDimension

        // Soft backdrop blobs
        drawCircle(
            color = accent.copy(alpha = 0.10f),
            radius = unit * 0.44f,
            center = Offset(w * 0.58f, h * 0.62f),
        )
        drawCircle(
            color = accent.copy(alpha = 0.08f),
            radius = unit * 0.28f,
            center = Offset(w * 0.80f, h * 0.42f),
        )

        if (pending > 0) {
            // Accent ticks top-right
            drawLine(
                color = accent,
                start = Offset(w * 0.80f, h * 0.06f),
                end = Offset(w * 0.86f, h * 0.16f),
                strokeWidth = unit * 0.035f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accent,
                start = Offset(w * 0.91f, h * 0.14f),
                end = Offset(w * 0.94f, h * 0.26f),
                strokeWidth = unit * 0.035f,
                cap = StrokeCap.Round,
            )
            // Clipboard, slightly tilted
            rotate(degrees = -8f, pivot = Offset(w * 0.48f, h * 0.52f)) {
                val bodyLeft = w * 0.22f
                val bodyTop = h * 0.16f
                val bodyWidth = w * 0.52f
                val bodyHeight = h * 0.70f
                val corner = CornerRadius(unit * 0.07f)
                drawRoundRect(
                    color = accent.copy(alpha = 0.16f),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = corner,
                    style = Stroke(width = unit * 0.035f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.38f, h * 0.07f),
                    size = Size(w * 0.20f, h * 0.17f),
                    cornerRadius = CornerRadius(unit * 0.05f),
                )
                val check = Path().apply {
                    moveTo(w * 0.33f, h * 0.44f)
                    lineTo(w * 0.42f, h * 0.53f)
                    lineTo(w * 0.56f, h * 0.36f)
                }
                drawPath(
                    path = check,
                    color = accent,
                    style = Stroke(width = unit * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(w * 0.34f, h * 0.64f),
                    end = Offset(w * 0.58f, h * 0.64f),
                    strokeWidth = unit * 0.04f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(w * 0.34f, h * 0.74f),
                    end = Offset(w * 0.52f, h * 0.74f),
                    strokeWidth = unit * 0.04f,
                    cap = StrokeCap.Round,
                )
            }
            // Clock badge
            val clockCenter = Offset(w * 0.74f, h * 0.72f)
            val clockRadius = unit * 0.20f
            drawCircle(
                color = badgeGround,
                radius = clockRadius + unit * 0.045f,
                center = clockCenter,
            )
            drawCircle(
                color = accent,
                radius = clockRadius,
                center = clockCenter,
            )
            drawLine(
                color = onAccent,
                start = clockCenter,
                end = Offset(clockCenter.x, clockCenter.y - clockRadius * 0.55f),
                strokeWidth = unit * 0.04f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = onAccent,
                start = clockCenter,
                end = Offset(clockCenter.x + clockRadius * 0.42f, clockCenter.y + clockRadius * 0.18f),
                strokeWidth = unit * 0.04f,
                cap = StrokeCap.Round,
            )
        } else {
            // Accent tick top-right
            drawLine(
                color = accent,
                start = Offset(w * 0.82f, h * 0.08f),
                end = Offset(w * 0.90f, h * 0.22f),
                strokeWidth = unit * 0.035f,
                cap = StrokeCap.Round,
            )
            // Clipboard, slightly tilted
            rotate(degrees = -8f, pivot = Offset(w * 0.50f, h * 0.52f)) {
                val bodyLeft = w * 0.24f
                val bodyTop = h * 0.16f
                val bodyWidth = w * 0.52f
                val bodyHeight = h * 0.70f
                val corner = CornerRadius(unit * 0.07f)
                drawRoundRect(
                    color = accent.copy(alpha = 0.20f),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = corner,
                    style = Stroke(width = unit * 0.035f),
                )
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(w * 0.40f, h * 0.07f),
                    size = Size(w * 0.20f, h * 0.17f),
                    cornerRadius = CornerRadius(unit * 0.05f),
                )
                val check = Path().apply {
                    moveTo(w * 0.35f, h * 0.46f)
                    lineTo(w * 0.44f, h * 0.55f)
                    lineTo(w * 0.58f, h * 0.38f)
                }
                drawPath(
                    path = check,
                    color = accent,
                    style = Stroke(width = unit * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(w * 0.36f, h * 0.66f),
                    end = Offset(w * 0.58f, h * 0.66f),
                    strokeWidth = unit * 0.04f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(w * 0.36f, h * 0.76f),
                    end = Offset(w * 0.52f, h * 0.76f),
                    strokeWidth = unit * 0.04f,
                    cap = StrokeCap.Round,
                )
            }
            drawSparkle(
                center = Offset(w * 0.16f, h * 0.32f),
                radius = unit * 0.065f,
                color = accent,
            )
            drawSparkle(
                center = Offset(w * 0.92f, h * 0.66f),
                radius = unit * 0.055f,
                color = accent,
            )
        }
    }
}

private fun DrawScope.drawSparkle(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.32f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    caption: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = AmriGoType.Wordmark,
                color = accent ?: AmriGo.OnSurface,
                maxLines = 1,
            )
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = AmriGoType.Caption,
                    color = accent ?: AmriGo.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun formatClassCount(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

@Composable
private fun UpdatesHeader(
    isSyncing: Boolean,
    updatedLabel: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Latest updates",
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
        )
        if (isSyncing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AmriGoLoadingIndicator(modifier = Modifier.size(14.dp))
                Text(
                    text = "Syncing…",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        } else {
            Text(
                text = updatedLabel,
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = AmriGoType.Eyebrow,
        color = AmriGo.OnSurfaceVariant,
    )
}

@Composable
private fun AttendanceCard(
    summary: HomeAttendanceSummary,
    onClick: () -> Unit,
) {
    val severityColor = when (summary.severity) {
        AttendanceSeverity.SAFE -> AmriGo.Primary
        AttendanceSeverity.CAREFUL -> AmriGo.Warning
        AttendanceSeverity.DANGER -> AmriGo.Danger
    }
    val badgeText = when (summary.severity) {
        AttendanceSeverity.SAFE -> "Excellent"
        AttendanceSeverity.CAREFUL -> "Careful"
        AttendanceSeverity.DANGER -> "At risk"
    }
    val badgeIcon = when (summary.severity) {
        AttendanceSeverity.SAFE -> Icons.Filled.CheckCircle
        AttendanceSeverity.CAREFUL, AttendanceSeverity.DANGER -> Icons.Filled.Warning
    }
    val message = when (summary.severity) {
        AttendanceSeverity.SAFE ->
            "You're well above the 75% mark. Keep up the great momentum!"

        AttendanceSeverity.CAREFUL ->
            "You're close to the 75% limit. Attend the next classes to stay safe."

        AttendanceSeverity.DANGER ->
            "You're below the 75% mark. Attend upcoming classes to recover."
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Overall Attendance",
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AttendanceRing(
                    percentage = summary.overallPercentage ?: 0.0,
                    color = severityColor,
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(84.dp)
                        .background(AmriGo.OutlineSubtle),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccentPill(
                        text = badgeText,
                        color = severityColor,
                        icon = badgeIcon,
                        verticalPadding = 4.dp,
                    )
                    Text(
                        text = message,
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }

            val warningText = when (summary.severity) {
                AttendanceSeverity.DANGER -> {
                    val codes = summary.lowCourses.joinToString(", ") { it.code }
                    val count = summary.lowCourses.size
                    "$count ${if (count == 1) "course" else "courses"} below 75% — $codes"
                }

                AttendanceSeverity.CAREFUL -> {
                    val codes = summary.closeCourses.joinToString(", ") { it.code }
                    val count = summary.closeCourses.size
                    "$count ${if (count == 1) "course" else "courses"} close to limit — $codes"
                }

                AttendanceSeverity.SAFE -> null
            }
            if (warningText != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = severityColor.copy(alpha = 0.10f),
                            shape = ControlShape,
                        )
                        .border(
                            width = 1.dp,
                            color = severityColor.copy(alpha = 0.25f),
                            shape = ControlShape,
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = severityColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = warningText,
                        style = AmriGoType.Caption,
                        color = severityColor,
                    )
                }
            }

            val stats = buildList {
                val held = summary.heldClasses
                val attended = summary.attendedClasses
                if (held != null && attended != null) {
                    add("${formatClassCount(attended)} of ${formatClassCount(held)} classes")
                }
                summary.absentClasses?.let { absent ->
                    add("${formatClassCount(absent)} absent")
                }
            }
            if (stats.isNotEmpty() || summary.classesCanMiss != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stats.joinToString(" · "),
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                    summary.classesCanMiss?.let { missable ->
                        Text(
                            text = when (missable) {
                                0 -> "Can't miss any"
                                1 -> "Can miss 1 class"
                                else -> "Can miss $missable classes"
                            },
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceRing(
    percentage: Double,
    color: Color,
) {
    val fraction = (percentage / 100.0).coerceIn(0.0, 1.0).toFloat()
    val trackColor = AmriGo.OutlineSubtle
    Box(
        modifier = Modifier.size(96.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            text = "${percentage.roundToInt()}%",
            style = AmriGoType.Wordmark,
            color = color,
        )
    }
}

@Composable
private fun UpdateBanner(
    state: UpdateUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
) {
    val release = state.available ?: return
    val downloaded = state.isDownloaded
    val progress = state.downloadProgress
    val size = formatApkSize(release.apkSizeBytes)
    val subtitle = buildString {
        append("v").append(release.versionName)
        if (size != null) append(" · ").append(size)
        when {
            downloaded -> append(" · Downloaded")
            state.isDownloading -> append(" · ").append(
                "${((progress ?: 0f) * 100).roundToInt()}%",
            )
        }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(AmriGo.Primary.copy(alpha = 0.15f), ControlShape)
                        .border(1.dp, AmriGo.Primary.copy(alpha = 0.30f), ControlShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = UpdateDownloadIcon,
                        contentDescription = null,
                        tint = AmriGo.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (downloaded) "Update ready to install" else "Update available",
                        style = AmriGoType.Title,
                        color = AmriGo.OnSurface,
                    )
                    Text(
                        text = subtitle,
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
                Surface(
                    onClick = { if (downloaded) onInstall() else onDownload() },
                    enabled = !state.isDownloading,
                    shape = ControlShape,
                    color = AmriGo.Primary,
                    contentColor = AmriGo.OnPrimary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.isDownloading) {
                            AmriGoLoadingIndicator(
                                modifier = Modifier.size(14.dp),
                                color = AmriGo.OnPrimary,
                            )
                        }
                        Text(
                            text = when {
                                state.isDownloading -> "Downloading"
                                downloaded -> "Install"
                                state.downloadError != null -> "Retry"
                                else -> "Download"
                            },
                            style = AmriGoType.Label,
                            color = AmriGo.OnPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (state.isDownloading) {
                LinearProgressIndicator(
                    progress = { progress ?: 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = AmriGo.Primary,
                    trackColor = AmriGo.OutlineSubtle,
                )
            }
            state.downloadError?.let { error ->
                Text(
                    text = error,
                    style = AmriGoType.Caption,
                    color = AmriGo.Danger,
                )
            }
        }
    }
}

@Composable
private fun AccentPill(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    verticalPadding: androidx.compose.ui.unit.Dp = 2.dp,
    strong: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = if (strong) 0.22f else 0.15f),
        contentColor = color,
        border = BorderStroke(1.dp, color.copy(alpha = if (strong) 0.50f else 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = text,
                style = AmriGoType.Chip,
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FeedCard(
    item: HomeFeedItem,
    now: Long,
    onClick: (HomeFeedItem) -> Unit,
) {
    when (item) {
        is HomeFeedItem.AssignmentUpdate -> AssignmentUpdateCard(item) { onClick(item) }
        is HomeFeedItem.MarksSummary -> PublishedSummaryCard(
            eyebrow = "MARKS PUBLISHED",
            icon = Icons.Filled.Star,
            semesterLabel = item.semesterLabel,
            courseCodes = item.courseCodes,
            courseCount = item.courseCount,
            eventAt = item.eventAt,
            isNew = item.isNew,
            now = now,
        ) { onClick(item) }

        is HomeFeedItem.GradesSummary -> PublishedSummaryCard(
            eyebrow = "GRADES PUBLISHED",
            icon = Icons.Filled.CheckCircle,
            semesterLabel = item.semesterLabel,
            courseCodes = item.courseCodes,
            courseCount = item.courseCount,
            eventAt = item.eventAt,
            isNew = item.isNew,
            now = now,
        ) { onClick(item) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignmentUpdateCard(
    item: HomeFeedItem.AssignmentUpdate,
    onClick: () -> Unit,
) {
    val active = item.status != HomeAssignmentStatus.SUBMITTED
    val accent = when (item.status) {
        HomeAssignmentStatus.SUBMITTED -> AmriGo.Primary
        HomeAssignmentStatus.DRAFT -> AmriGo.Warning
        HomeAssignmentStatus.PENDING -> AmriGo.Danger
    }
    val icon = when (item.status) {
        HomeAssignmentStatus.SUBMITTED -> Icons.Filled.CheckCircle
        HomeAssignmentStatus.DRAFT -> Icons.Filled.Create
        HomeAssignmentStatus.PENDING -> Icons.Filled.DateRange
    }
    val iconTint = if (active) accent else AmriGo.Muted
    val statusColor = if (active) accent else AmriGo.Muted
    val cardColor = if (active) {
        androidx.compose.ui.graphics.lerp(AmriGo.SurfaceContainer, accent, 0.07f)
    } else {
        AmriGo.Surface
    }
    val cardBorder = if (active) {
        BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
    } else {
        BorderStroke(1.dp, AmriGo.OutlineSubtle)
    }
    HomeCard(
        onClick = onClick,
        color = cardColor,
        border = cardBorder,
        contentPadding = if (active) 16.dp else 14.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconTile(
                icon = icon,
                tint = iconTint,
                containerColor = if (active) accent.copy(alpha = 0.14f) else AmriGo.SurfaceContainer,
                borderColor = if (active) accent.copy(alpha = 0.50f) else AmriGo.OutlineSubtle,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (item.courseCode.isNotBlank()) {
                        AccentPill(
                            text = item.courseCode,
                            color = if (active) AmriGo.Secondary else AmriGo.Muted,
                            strong = active,
                        )
                    }
                    AccentPill(
                        text = item.statusLabel,
                        color = statusColor,
                        strong = active,
                    )
                    if (item.isNew) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (active) AmriGo.Primary else AmriGo.Muted,
                                        CircleShape,
                                    ),
                            )
                            Text(
                                text = "NEW",
                                style = AmriGoType.Eyebrow,
                                color = if (active) AmriGo.Primary else AmriGo.Muted,
                            )
                        }
                    }
                }
                Text(
                    text = item.title,
                    style = AmriGoType.Title,
                    color = if (active) AmriGo.OnSurface else AmriGo.OnSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.timeLabel.isNullOrBlank()) {
                    Text(
                        text = item.timeLabel,
                        style = AmriGoType.Caption,
                        color = if (active) AmriGo.OnSurfaceVariant else AmriGo.Muted,
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (active) AmriGo.OnSurfaceVariant else AmriGo.Muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PublishedSummaryCard(
    eyebrow: String,
    icon: ImageVector,
    semesterLabel: String,
    courseCodes: List<String>,
    courseCount: Int,
    eventAt: Long,
    isNew: Boolean,
    now: Long,
    onClick: () -> Unit,
) {
    HomeCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconTile(icon = icon)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = eyebrow,
                        style = AmriGoType.Eyebrow,
                        color = AmriGo.Primary,
                    )
                    if (semesterLabel.isNotBlank()) {
                        AccentPill(text = semesterLabel, color = AmriGo.Secondary)
                    }
                    if (isNew) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(AmriGo.Primary, CircleShape),
                        )
                        Text(
                            text = "NEW",
                            style = AmriGoType.Eyebrow,
                            color = AmriGo.Primary,
                        )
                    }
                }
                Text(
                    text = courseCodes.joinToString(" · "),
                    style = AmriGoType.Title,
                    color = AmriGo.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(courseCount)
                        append(if (courseCount == 1) " course" else " courses")
                        append(" · ")
                        append(RelativeTime.elapsedLabel(now, eventAt))
                    },
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmriGo.OnSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun HomeCard(
    onClick: () -> Unit,
    color: Color = AmriGo.SurfaceContainer,
    border: BorderStroke = BorderStroke(1.dp, AmriGo.Outline),
    contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = color,
        contentColor = AmriGo.OnSurface,
        border = border,
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
private fun IconTile(
    icon: ImageVector,
    tint: Color = AmriGo.Primary,
    containerColor: Color = AmriGo.Surface,
    borderColor: Color = AmriGo.OutlineSubtle,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(color = containerColor, shape = ControlShape)
            .border(width = 1.dp, color = borderColor, shape = ControlShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun EmptyFeedCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(AmriGo.Surface, CircleShape)
                    .border(1.dp, AmriGo.OutlineSubtle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = AmriGo.Primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "All caught up — no new updates",
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "New attendance alerts, deadlines, and marks will appear here.",
                style = AmriGoType.BodySmall,
                color = AmriGo.OnSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Loading skeletons
// ---------------------------------------------------------------------------

@Composable
private fun skeletonColor(): Color {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeleton-alpha",
    )
    return AmriGo.Outline.copy(alpha = alpha)
}

@Composable
private fun SkeletonBlock(
    modifier: Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp),
) {
    Box(
        modifier = modifier
            .background(skeletonColor(), shape)
            .clip(shape),
    )
}

@Composable
private fun AttendanceSkeleton() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SkeletonBlock(Modifier.width(128.dp).height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeletonBlock(Modifier.width(76.dp).height(26.dp), RoundedCornerShape(50))
                    SkeletonBlock(Modifier.width(164.dp).height(12.dp))
                }
                SkeletonBlock(Modifier.size(72.dp), CircleShape)
            }
            SkeletonBlock(Modifier.fillMaxWidth().height(40.dp), ControlShape)
        }
    }
}

@Composable
private fun SkeletonCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SkeletonBlock(Modifier.size(40.dp), ControlShape)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SkeletonBlock(Modifier.width(140.dp).height(14.dp))
                SkeletonBlock(Modifier.width(200.dp).height(12.dp))
            }
        }
    }
}

@Composable
private fun SkeletonWideCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.width(96.dp).height(12.dp))
                SkeletonBlock(Modifier.width(196.dp).height(14.dp))
            }
            SkeletonBlock(Modifier.size(48.dp), ControlShape)
        }
    }
}
