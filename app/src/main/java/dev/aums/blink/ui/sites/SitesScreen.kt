package dev.aums.blink.ui.sites

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.FileProvider
import dev.aums.blink.data.sites.AssignmentDetail
import dev.aums.blink.data.sites.AssignmentSummary
import dev.aums.blink.data.sites.CourseSite
import dev.aums.blink.data.sites.InstructionContent
import dev.aums.blink.data.sites.InstructionLink
import dev.aums.blink.data.sites.InstructionSegment
import dev.aums.blink.data.sites.OfficeToPdfConverter
import dev.aums.blink.data.sites.PendingSiteFile
import dev.aums.blink.data.sites.ResourceEntry
import dev.aums.blink.data.sites.SiteAttachment
import dev.aums.blink.data.sites.SiteListInfo
import dev.aums.blink.data.sites.SiteSection
import dev.aums.blink.data.sites.SiteTerm
import dev.aums.blink.data.sites.SiteTermSelection
import dev.aums.blink.data.sites.SitesError
import dev.aums.blink.data.sites.SitesUiState
import dev.aums.blink.data.sites.sitesErrorMessage
import dev.aums.blink.ui.DetailBackMotion
import dev.aums.blink.ui.DetailForwardMotion
import dev.aums.blink.ui.LocalBlinkTabBarBottomInset
import dev.aums.blink.ui.ScrollToTopEffect
import dev.aums.blink.ui.components.AmriGoLoadingIndicator
import dev.aums.blink.ui.components.AmriGoPullToRefreshBox
import dev.aums.blink.ui.components.FileTypeIcon
import dev.aums.blink.ui.components.FolderIcon
import dev.aums.blink.ui.components.InfoIcon
import dev.aums.blink.ui.components.SkeletonBlock
import dev.aums.blink.ui.marks.LiquidSegmentedMotion
import dev.aums.blink.ui.marks.LiquidTravel
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** User actions from the Sites UI. Kept in one holder so the screen stays state-hoisted. */
data class SitesActions(
    val ensureLoaded: () -> Unit,
    val refreshSites: () -> Unit,
    val selectTerm: (String) -> Unit,
    val openSite: (String) -> Unit,
    val closeSite: () -> Unit,
    val refreshSite: () -> Unit,
    val selectSection: (SiteSection) -> Unit,
    val refreshSection: () -> Unit,
    val openFolder: (ResourceEntry) -> Unit,
    val navigateResourceUp: () -> Unit,
    val openAssignment: (String) -> Unit,
    val closeAssignment: () -> Unit,
    val refreshAssignment: () -> Unit,
    val updateDraftText: (String) -> Unit,
    val addPendingFile: (String, String?, ByteArray) -> Unit,
    val removePendingFile: (String) -> Unit,
    val renamePendingFile: (String, String) -> Unit,
    val convertPendingFile: (String) -> Unit,
    val removeSubmittedAttachment: (SiteAttachment) -> Unit,
    val submitStep: () -> Unit,
    val openFile: (String, String) -> Unit,
    val openPendingFile: (String) -> Unit,
    val onFileOpenHandled: (Long, Boolean) -> Unit,
    val reportFileError: (String) -> Unit,
    val dismissFileError: () -> Unit,
)

private val CardShape = RoundedCornerShape(24.dp)
private val TileShape = RoundedCornerShape(16.dp)
private val ControlShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(50)
private val MenuShape = RoundedCornerShape(20.dp)
private val MenuItemShape = RoundedCornerShape(12.dp)
private const val MAX_UPLOAD_BYTES = 25 * 1024 * 1024
private const val MAX_ATTACHMENTS = 5

private val PaperclipIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Paperclip",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(16.5f, 6f)
            verticalLineTo(17.5f)
            curveTo(16.5f, 19.71f, 14.71f, 21.5f, 12.5f, 21.5f)
            reflectiveCurveTo(8.5f, 19.71f, 8.5f, 17.5f)
            verticalLineTo(5f)
            curveTo(8.5f, 3.62f, 9.62f, 2.5f, 11f, 2.5f)
            reflectiveCurveTo(13.5f, 3.62f, 13.5f, 5f)
            verticalLineTo(15.5f)
            curveTo(13.5f, 16.05f, 13.05f, 16.5f, 12.5f, 16.5f)
            reflectiveCurveTo(11.5f, 16.05f, 11.5f, 15.5f)
            verticalLineTo(6f)
            horizontalLineTo(10f)
            verticalLineTo(15.5f)
            curveTo(10f, 16.88f, 11.12f, 18f, 12.5f, 18f)
            reflectiveCurveTo(15f, 16.88f, 15f, 15.5f)
            verticalLineTo(5f)
            curveTo(15f, 2.79f, 13.21f, 1f, 11f, 1f)
            reflectiveCurveTo(7f, 2.79f, 7f, 5f)
            verticalLineTo(17.5f)
            curveTo(7f, 20.54f, 9.46f, 23f, 12.5f, 23f)
            reflectiveCurveTo(18f, 20.54f, 18f, 17.5f)
            verticalLineTo(6f)
            horizontalLineTo(16.5f)
            close()
        }
    }.build()
}

private val MoreVertOutlinedIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MoreVertOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            circle(12f, 6f, 1.5f)
            circle(12f, 12f, 1.5f)
            circle(12f, 18f, 1.5f)
        }
    }.build()
}

private val MoreVertFilledIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MoreVertFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            circle(12f, 6f, 2f)
            circle(12f, 12f, 2f)
            circle(12f, 18f, 2f)
        }
    }.build()
}

private fun PathBuilder.circle(cx: Float, cy: Float, radius: Float) {
    moveTo(cx + radius, cy)
    arcTo(
        horizontalEllipseRadius = radius,
        verticalEllipseRadius = radius,
        theta = 0f,
        isMoreThanHalf = true,
        isPositiveArc = true,
        x1 = cx - radius,
        y1 = cy,
    )
    arcTo(
        horizontalEllipseRadius = radius,
        verticalEllipseRadius = radius,
        theta = 0f,
        isMoreThanHalf = true,
        isPositiveArc = true,
        x1 = cx + radius,
        y1 = cy,
    )
    close()
}

@Composable
fun SitesScreen(
    state: SitesUiState,
    actions: SitesActions,
    currentSemesterLabel: String? = null,
) {
    LaunchedEffect(Unit) {
        actions.ensureLoaded()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        state.fileError?.let { message ->
            FileErrorBanner(
                message = message,
                onDismiss = actions.dismissFileError,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            SitesListPane(
                state = state,
                actions = actions,
                currentSemesterLabel = currentSemesterLabel,
            )
        }
    }
}

/**
 * Full-screen Sites detail stack (course resources/assignments and an
 * assignment page). Mounted above the app shell so the top bar and tab pill
 * can return on the first frame of a close while the outgoing page finishes
 * its exit motion on top.
 */
@Composable
fun SitesDetailOverlay(
    state: SitesUiState,
    actions: SitesActions,
    currentSemesterLabel: String? = null,
    forwardMotion: DetailForwardMotion? = null,
    onOpenFinished: () -> Unit = {},
    onDetailExitStarted: () -> Unit = {},
) {
    val detailOpen = state.selectedSite != null || state.selectedAssignmentUrl != null
    if (!detailOpen) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val picked = readPickedFile(context, uri)) {
                    is PickedFileResult.Success -> actions.addPendingFile(
                        picked.file.name,
                        picked.file.mimeType,
                        picked.file.bytes,
                    )

                    is PickedFileResult.Failure -> actions.reportFileError(picked.message)
                }
            }
        }
    }

    // Open a downloaded/previewed file with the device's document viewer. The
    // ViewModel receives the result so a missing viewer shows a clear message.
    LaunchedEffect(state.fileToOpen?.id) {
        val request = state.fileToOpen ?: return@LaunchedEffect
        val opened = runCatching {
            val raw = request.uri
            val uri = if (raw.startsWith("content://") || raw.startsWith("file://")) {
                Uri.parse(raw)
            } else {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.files",
                    File(raw),
                )
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, request.mimeType.ifBlank { "application/octet-stream" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(request.name, uri)
            }
            context.startActivity(intent)
        }.isSuccess
        actions.onFileOpenHandled(request.id, opened)
    }

    val canHandleBack = detailOpen
    val detailKey = state.selectedAssignmentUrl?.let { "assignment:$it" }
        ?: state.selectedSite?.let { "site:${it.id}" }
    var openProgress by remember { mutableFloatStateOf(0f) }
    var openedOnce by remember { mutableStateOf(false) }
    var enterFromShell by remember { mutableStateOf(true) }
    var showInternalOutgoing by remember { mutableStateOf(false) }
    var lastDetailKey by remember { mutableStateOf<String?>(null) }
    var skipNextOpenAnimation by remember { mutableStateOf(false) }
    // Full-screen Sites detail back transition: a predictive-back gesture
    // drives [backProgress] directly while the destination layer waits
    // underneath; back arrows reuse the same geometry with a short exit tween.
    val backProgress = remember { Animatable(0f) }
    var backTransitionTarget by remember { mutableStateOf<SitesBackTarget?>(null) }
    var backCommitted by remember { mutableStateOf(false) }
    var backEdge by remember { mutableStateOf(SitesBackEdge.None) }
    var cancelJob by remember { mutableStateOf<Job?>(null) }
    var exitJob by remember { mutableStateOf<Job?>(null) }
    val backGeneration = remember { intArrayOf(0) }

    LaunchedEffect(detailKey) {
        val previousKey = lastDetailKey
        lastDetailKey = detailKey
        if (detailKey == null) {
            openProgress = 0f
            showInternalOutgoing = false
            return@LaunchedEffect
        }
        if (skipNextOpenAnimation) {
            skipNextOpenAnimation = false
            openProgress = 1f
            showInternalOutgoing = false
            enterFromShell = true
            if (backTransitionTarget == null && !backCommitted) onOpenFinished()
            return@LaunchedEffect
        }
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (!openedOnce) {
            openedOnce = true
            enterFromShell = true
            showInternalOutgoing = false
            if (scale == 0f) {
                openProgress = 1f
            } else {
                openProgress = 0f
                forwardMotion?.start()
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = DetailBackMotion.OPEN_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                ) { value, _ ->
                    openProgress = value
                    forwardMotion?.update(value)
                }
                openProgress = 1f
                forwardMotion?.update(1f)
            }
            // Keep chrome in place behind the fade for a stable backdrop; hide
            // it once this layer is fully opaque. If a close already started,
            // leave the early chrome restoration untouched.
            if (backTransitionTarget == null && !backCommitted) onOpenFinished()
        } else {
            // Forward navigation inside the detail stack (course -> assignment)
            // uses the same shared-axis slide + fade-through locally, keeping
            // the shell hidden beneath this opaque layer.
            enterFromShell = false
            val fromCourse = previousKey?.startsWith("site:") == true &&
                detailKey.startsWith("assignment:") &&
                state.selectedSite != null
            if (scale == 0f) {
                showInternalOutgoing = false
                openProgress = 1f
            } else {
                showInternalOutgoing = fromCourse
                openProgress = 0f
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = DetailBackMotion.OPEN_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                ) { value, _ ->
                    openProgress = value
                }
                openProgress = 1f
                showInternalOutgoing = false
            }
        }
    }


    fun finishBack(target: SitesBackTarget) {
        when (target) {
            SitesBackTarget.Assignment -> {
                // Returning to an underlying course detail restores that page
                // in place; don't replay its enter motion.
                if (state.selectedSite != null) skipNextOpenAnimation = true
                actions.closeAssignment()
            }
            SitesBackTarget.FolderUp -> actions.navigateResourceUp()
            SitesBackTarget.Site -> actions.closeSite()
        }
    }

    fun leavesFullscreen(target: SitesBackTarget): Boolean = when (target) {
        SitesBackTarget.Site -> true
        SitesBackTarget.Assignment -> state.selectedSite == null
        SitesBackTarget.FolderUp -> false
    }

    val startBackExit: (SitesBackTarget) -> Unit = { target ->
        if (backTransitionTarget == null && !state.isSubmitting) {
            ++backGeneration[0]
            cancelJob?.cancel()
            exitJob?.cancel()
            backEdge = SitesBackEdge.None
            backTransitionTarget = target
            val leaves = leavesFullscreen(target)
            backCommitted = leaves
            if (leaves) onDetailExitStarted()
            exitJob = scope.launch {
                backProgress.snapTo(0f)
                backProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = SitesBackMotion.EXIT_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
                backTransitionTarget = null
                backCommitted = false
                backEdge = SitesBackEdge.None
                backProgress.snapTo(0f)
                finishBack(target)
            }
        }
    }

    PredictiveBackHandler(enabled = canHandleBack) { progressFlow ->
        val target = SitesBackMotion.resolveTarget(
            hasAssignment = state.selectedAssignmentUrl != null,
            hasSite = state.selectedSite != null,
            section = state.section,
            resourcePath = state.resourcePath,
        )
        if (target == null || state.isSubmitting) {
            progressFlow.collect { }
            return@PredictiveBackHandler
        }
        val generation = ++backGeneration[0]
        cancelJob?.cancel()
        exitJob?.cancel()
        backEdge = SitesBackEdge.None
        backTransitionTarget = target
        backCommitted = false
        backProgress.snapTo(0f)
        try {
            progressFlow.collect { event ->
                val edge = when (event.swipeEdge) {
                    BackEventCompat.EDGE_LEFT -> SitesBackEdge.Left
                    BackEventCompat.EDGE_RIGHT -> SitesBackEdge.Right
                    else -> SitesBackEdge.None
                }
                if (edge != SitesBackEdge.None) backEdge = edge
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            val leaves = leavesFullscreen(target)
            backCommitted = leaves
            if (leaves) onDetailExitStarted()
            val current = backProgress.value
            if (current < 0.999f) {
                backProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = SitesBackMotion.commitDurationMs(current),
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            backTransitionTarget = null
            backCommitted = false
            backEdge = SitesBackEdge.None
            backProgress.snapTo(0f)
            finishBack(target)
        } catch (e: CancellationException) {
            // Cancelled gestures spring the page back to rest. Run that on
            // the screen scope so it survives this handler job's cancellation.
            if (generation == backGeneration[0]) {
                cancelJob = scope.launch {
                    if (generation != backGeneration[0]) return@launch
                    backProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = SitesBackMotion.cancelSpring(),
                    )
                    if (generation == backGeneration[0] && backProgress.value <= 0.001f) {
                        backTransitionTarget = null
                        backCommitted = false
                        backEdge = SitesBackEdge.None
                    }
                }
            }
            throw e
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val transitionTarget = backTransitionTarget
        if (transitionTarget != null && !backCommitted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AmriGo.Surface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    when (
                        SitesBackMotion.previewFor(
                            target = transitionTarget,
                            hasSite = state.selectedSite != null,
                        )
                    ) {
                        SitesBackPreview.CourseDetail -> SiteDetailPane(
                            state = state,
                            actions = actions,
                            onBack = {},
                        )

                        SitesBackPreview.SitesList -> SitesListPane(
                            state = state,
                            actions = actions,
                            currentSemesterLabel = currentSemesterLabel,
                        )

                        SitesBackPreview.Background -> Unit
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = SitesBackMotion.scrimAlpha(backProgress.value)
                        }
                        .background(Color.Black),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = backProgress.value
                    val open = openProgress
                    val slideSign = DetailBackMotion.forwardSlideSign(isRtl)
                    val distancePx =
                        DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP.dp.toPx()
                    alpha = SitesBackMotion.alpha(progress)
                    if (enterFromShell) {
                        alpha *= DetailBackMotion.incomingAlpha(open)
                        translationX =
                            DetailBackMotion.incomingSlideFraction(open) *
                                distancePx * -slideSign
                    }
                    if (transitionTarget != null) {
                        val scale = SitesBackMotion.scale(progress)
                        scaleX = scale
                        scaleY = scale
                        translationX +=
                            SitesBackMotion.translationFraction(progress, backEdge) *
                                size.width
                    }
                },
        ) {
            // Opaque ground; when entering from the shell the whole page
            // (ground + content) fades and slides in together so the outgoing
            // shell remains visible through the first 35% of the transition.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AmriGo.Surface),
            )
            if (showInternalOutgoing && state.selectedSite != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val open = openProgress
                            val slideSign = DetailBackMotion.forwardSlideSign(isRtl)
                            val distancePx =
                                DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP.dp.toPx()
                            alpha = DetailBackMotion.outgoingAlpha(open)
                            translationX =
                                DetailBackMotion.outgoingSlideFraction(open) *
                                    distancePx * slideSign
                        }
                        .statusBarsPadding(),
                ) {
                    SiteDetailPane(
                        state = state,
                        actions = actions,
                        onBack = {},
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!enterFromShell) {
                            val open = openProgress
                            val slideSign = DetailBackMotion.forwardSlideSign(isRtl)
                            val distancePx =
                                DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP.dp.toPx()
                            alpha = DetailBackMotion.incomingAlpha(open)
                            translationX =
                                DetailBackMotion.incomingSlideFraction(open) *
                                    distancePx * -slideSign
                        }
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    state.fileError?.let { message ->
                        FileErrorBanner(
                            message = message,
                            onDismiss = actions.dismissFileError,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        when {
                            state.selectedAssignmentUrl != null -> AssignmentDetailPane(
                                state = state,
                                actions = actions,
                                onPickFile = { filePicker.launch(arrayOf("*/*")) },
                                onBack = { startBackExit(SitesBackTarget.Assignment) },
                            )

                            state.selectedSite == null ->
                                SitesListPane(state, actions, currentSemesterLabel)

                            else -> SiteDetailPane(
                                state = state,
                                actions = actions,
                                onBack = { startBackExit(SitesBackTarget.Site) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Sites list
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SitesListPane(
    state: SitesUiState,
    actions: SitesActions,
    currentSemesterLabel: String?,
) {
    val tabBarBottomInset = LocalBlinkTabBarBottomInset.current
    val listState = rememberLazyListState()
    ScrollToTopEffect(listState)
    val selectedTermTitle = SiteTermSelection.resolve(state.terms, state.selectedTermTitle)
    val selectedTerm = state.terms.firstOrNull { term -> term.title == selectedTermTitle }
    val chipLabels = SiteTermSelection.chipLabels(state.terms, currentSemesterLabel)

    AmriGoPullToRefreshBox(
        isRefreshing = state.isRefreshing && state.terms.isNotEmpty(),
        onRefresh = actions.refreshSites,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 16.dp,
                bottom = 32.dp + tabBarBottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                PaneHeader(
                    eyebrow = "COURSE SITES",
                    title = "Sites",
                    subtitle = "Resources and assignments from your AUMS courses.",
                )
            }

            when {
                state.isLoadingSites && state.terms.isEmpty() -> item(key = "loading") {
                    SitesLoadingSkeleton()
                }

                state.sitesError != null && state.terms.isEmpty() -> item(key = "error") {
                    FullErrorBlock(
                        title = "Couldn't load course sites",
                        error = state.sitesError,
                        detail = state.sitesErrorMessage,
                        onRetry = actions.refreshSites,
                    )
                }

                state.terms.isEmpty() -> item(key = "empty") {
                    EmptyBlock(
                        title = "No course sites yet",
                        body = "Sites your AUMS account is enrolled in will appear here.",
                    )
                }

                else -> {
                    item(key = "semester-selector") {
                        SitesSemesterSelector(
                            terms = state.terms,
                            labels = chipLabels,
                            selectedTitle = selectedTermTitle,
                            onSelect = actions.selectTerm,
                        )
                    }
                    if (state.sitesError != null) {
                        item(key = "banner") {
                            InlineErrorBanner(
                                message = errorText(state.sitesError, state.sitesErrorMessage),
                                onRetry = actions.refreshSites,
                            )
                        }
                    }
                    if (selectedTerm != null) {
                        item(key = "term:${selectedTerm.title}") {
                            TermHeader(title = selectedTerm.title, count = selectedTerm.sites.size)
                        }
                        val orderedSites = SiteListInfo.prioritizeIncomplete(
                            selectedTerm.sites,
                            state.incompleteAssignmentSiteIds,
                        )
                        if (orderedSites.isEmpty()) {
                            item(key = "term-empty") {
                                EmptyBlock(
                                    title = "No sites this semester",
                                    body = "Choose another semester above to see its course sites.",
                                )
                            }
                        }
                        items(
                            items = orderedSites,
                            key = { site -> "site:${site.id}" },
                        ) { site ->
                            SiteCard(
                                site = site,
                                hasIncompleteAssignments =
                                    site.id in state.incompleteAssignmentSiteIds,
                                onClick = { actions.openSite(site.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SitesSemesterSelector(
    terms: List<SiteTerm>,
    labels: Map<String, String>,
    selectedTitle: String?,
    onSelect: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedIndex = terms.indexOfFirst { term -> term.title == selectedTitle }

    LaunchedEffect(selectedIndex, terms.size) {
        if (selectedIndex >= 0) {
            val selectedVisible = listState.layoutInfo.visibleItemsInfo
                .any { info -> info.index == selectedIndex }
            if (!selectedVisible) {
                listState.animateScrollToItem(selectedIndex)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "SEMESTER",
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = terms, key = { term -> term.title }) { term ->
                val selected = term.title == selectedTitle
                Surface(
                    selected = selected,
                    onClick = { onSelect(term.title) },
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
                            text = labels[term.title] ?: term.title,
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

@Composable
private fun PaneHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
) {
    Column {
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
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = AmriGoType.BodySmall,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

@Composable
private fun TermHeader(title: String, count: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = title,
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (count == 1) "1 site" else "$count sites",
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
            )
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
private fun SiteCard(
    site: CourseSite,
    hasIncompleteAssignments: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = site.displayTitle,
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hasIncompleteAssignments) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(AmriGo.Pending)
                        .semantics { contentDescription = "Incomplete assignment" },
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmriGo.OnSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Site detail
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SiteDetailPane(
    state: SitesUiState,
    actions: SitesActions,
    onBack: () -> Unit,
) {
    val site = state.selectedSite ?: return
    val tools = state.siteTools
    val tabBarBottomInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val listState = rememberLazyListState()
    val section = state.section

    LaunchedEffect(section, state.resourcePath) {
        listState.scrollToItem(0)
    }

    val refreshing = when (section) {
        SiteSection.RESOURCES ->
            (state.isLoadingTools || state.isLoadingResources) && state.resourceDirectory != null

        SiteSection.ASSIGNMENTS ->
            (state.isLoadingTools || state.isLoadingAssignments) && state.assignments != null
    }

    AmriGoPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (state.isLoadingTools) actions.refreshSite() else actions.refreshSection()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 12.dp,
                bottom = 32.dp + tabBarBottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "site-header") {
                SiteHeader(
                    site = site,
                    onBack = onBack,
                )
            }

            // Keep both sections reachable at all times, pinned while the
            // content below scrolls, without waiting for tool discovery.
            stickyHeader(key = "section-switcher") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmriGo.Surface)
                        .padding(vertical = 4.dp),
                ) {
                    SectionSwitcher(
                        selected = section,
                        onSelect = actions.selectSection,
                    )
                }
            }

            if (SiteListInfo.showToolsErrorBanner(
                    section = section,
                    tools = tools,
                    toolsError = state.toolsError,
                    resourceError = state.resourceError,
                    assignmentsError = state.assignmentsError,
                )
            ) {
                item(key = "tools-banner") {
                    InlineErrorBanner(
                        message = errorText(state.toolsError, state.toolsErrorMessage),
                        onRetry = actions.refreshSite,
                    )
                }
            }

            when (section) {
                SiteSection.RESOURCES -> {
                    if (tools != null && tools.resourcesUrl == null && !state.isLoadingTools) {
                        item(key = "resources-unavailable") {
                            EmptyBlock(
                                title = "Resources aren't available here",
                                body = "This site doesn't include a Resources tool for your account.",
                            )
                        }
                    } else {
                        resourcesItems(state, actions)
                    }
                }

                SiteSection.ASSIGNMENTS -> {
                    when {
                        tools == null && state.isLoadingTools -> item(key = "assignments-opening") {
                            DetailLoadingSkeleton()
                        }

                        tools == null && state.toolsError != null -> item(key = "assignments-tools-fail") {
                            FullErrorBlock(
                                title = "Couldn't load assignments",
                                error = state.toolsError,
                                detail = state.toolsErrorMessage,
                                onRetry = actions.refreshSite,
                            )
                        }

                        tools == null -> item(key = "assignments-wait") {
                            DetailLoadingSkeleton()
                        }

                        tools.assignmentsUrl == null && state.isLoadingTools ->
                            item(key = "assignments-tools-wait") {
                                DetailLoadingSkeleton()
                            }

                        tools.assignmentsUrl == null -> item(key = "assignments-unavailable") {
                            EmptyBlock(
                                title = "Assignments aren't available here",
                                body = "This site doesn't include an Assignments tool for your account.",
                            )
                        }

                        else -> assignmentsItems(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteHeader(
    site: CourseSite,
    onBack: () -> Unit,
) {
    val headingGap = with(LocalDensity.current) { AmriGoType.Eyebrow.lineHeight.toDp() * 2 }
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        BackButton(onClick = onBack, description = "Back to sites")
        Spacer(Modifier.height(headingGap))
        Text(
            text = "COURSE SITE",
            style = AmriGoType.Eyebrow,
            color = AmriGo.Primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = site.displayTitle,
            style = AmriGoType.Display,
            color = AmriGo.OnSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = site.termTitle,
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

@Composable
private fun SectionSwitcher(
    selected: SiteSection,
    onSelect: (SiteSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = SiteSection.entries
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

    Surface(
        modifier = modifier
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
                        SiteSection.RESOURCES -> "Resources"
                        SiteSection.ASSIGNMENTS -> "Assignments"
                    }
                    val icon: ImageVector = when (section) {
                        SiteSection.RESOURCES -> FolderIcon
                        SiteSection.ASSIGNMENTS -> Icons.AutoMirrored.Filled.List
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
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.resourcesItems(
    state: SitesUiState,
    actions: SitesActions,
) {
    item(key = "resource-path") {
        ResourcePathBar(
            path = state.resourcePath,
            onNavigateUp = actions.navigateResourceUp,
        )
    }

    val directory = state.resourceDirectory
    if (state.resourceError != null && directory != null) {
        item(key = "resource-error") {
            InlineErrorBanner(
                message = errorText(state.resourceError, state.resourceErrorMessage),
                onRetry = actions.refreshSection,
            )
        }
    }

    when {
        directory == null && state.resourceError != null -> item(key = "resource-fail") {
            FullErrorBlock(
                title = "Couldn't load resources",
                error = state.resourceError,
                detail = state.resourceErrorMessage,
                onRetry = actions.refreshSection,
            )
        }

        directory == null -> item(key = "resource-loading") {
            DetailLoadingSkeleton()
        }

        directory.entries.isEmpty() -> item(key = "resource-empty") {
            EmptyBlock(
                title = "Nothing here yet",
                body = if (state.resourcePath.isEmpty()) {
                    "No resource files have been shared on this site."
                } else {
                    "This folder is empty."
                },
            )
        }

        else -> items(
            items = directory.entries,
            key = { entry -> "resource:${entry.url}" },
        ) { entry ->
            ResourceRow(
                entry = entry,
                downloading = state.isDownloadingUrl == entry.url,
                onClick = {
                    if (entry.isFolder) {
                        actions.openFolder(entry)
                    } else {
                        actions.openFile(entry.url, entry.name)
                    }
                },
            )
        }
    }
}

@Composable
private fun ResourcePathBar(
    path: String,
    onNavigateUp: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    ) {
        Text(
            text = "RESOURCES",
            style = AmriGoType.Eyebrow,
            color = AmriGo.OnSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (path.isBlank()) {
                    "All files"
                } else {
                    "Resources / " + path.split('/').joinToString(" / ")
                },
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (path.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = onNavigateUp,
                    shape = PillShape,
                    color = AmriGo.SurfaceContainer,
                    contentColor = AmriGo.OnSurface,
                    border = BorderStroke(1.dp, AmriGo.Outline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Up",
                            style = AmriGoType.Chip,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceRow(
    entry: ResourceEntry,
    downloading: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(enabled = !downloading, onClick = onClick),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = TileShape,
                color = AmriGo.Surface,
                contentColor = if (entry.isFolder) AmriGo.Primary else AmriGo.OnSurfaceVariant,
                border = BorderStroke(1.dp, AmriGo.OutlineSubtle),
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (entry.isFolder) {
                        Icon(
                            imageVector = FolderIcon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        FileTypeIcon(
                            name = entry.name,
                            size = 28.dp,
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = AmriGoType.Title,
                    color = AmriGo.OnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (entry.isFolder) "Folder" else "Tap to open",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (downloading) {
                AmriGoLoadingIndicator(modifier = Modifier.size(18.dp))
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun LazyListScope.assignmentsItems(
    state: SitesUiState,
    actions: SitesActions,
) {
    item(key = "assignments-label") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        ) {
            Text(
                text = "ASSIGNMENTS",
                style = AmriGoType.Eyebrow,
                color = AmriGo.OnSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "All assignments",
                style = AmriGoType.Title,
                color = AmriGo.OnSurface,
            )
        }
    }

    val assignments = state.assignments
    if (state.assignmentsError != null && assignments != null) {
        item(key = "assignments-error") {
            InlineErrorBanner(
                message = errorText(state.assignmentsError, state.assignmentsErrorMessage),
                onRetry = actions.refreshSection,
            )
        }
    }

    when {
        assignments == null && state.assignmentsError != null -> item(key = "assignments-fail") {
            FullErrorBlock(
                title = "Couldn't load assignments",
                error = state.assignmentsError,
                detail = state.assignmentsErrorMessage,
                onRetry = actions.refreshSection,
            )
        }

        assignments == null -> item(key = "assignments-loading") {
            DetailLoadingSkeleton()
        }

        assignments.isEmpty() -> item(key = "assignments-empty") {
            EmptyBlock(
                title = "No assignments yet",
                body = "Assignments posted on this site will appear here.",
            )
        }

        else -> itemsIndexed(
            items = assignments,
            key = { _, assignment -> "assignment:${assignment.detailUrl}" },
        ) { _, assignment ->
            AssignmentCard(
                assignment = assignment,
                onClick = { actions.openAssignment(assignment.detailUrl) },
            )
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: AssignmentSummary,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = assignment.title,
                        style = AmriGoType.Title,
                        color = AmriGo.OnSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusChip(
                        status = assignment.status,
                        modifier = Modifier.widthIn(max = 150.dp),
                        compact = true,
                    )
                }
                if (assignment.dueDate.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = AmriGo.OnSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = assignment.dueDate,
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AmriGo.OnSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StatusChip(
    status: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val text = status.trim().ifBlank { "Status unavailable" }
    val submitted = text.startsWith("Submitted", ignoreCase = true)
    val draft = text.contains("Draft", ignoreCase = true)
    val container = when {
        submitted -> AmriGo.Primary.copy(alpha = 0.15f)
        draft -> AmriGo.Warning.copy(alpha = 0.15f)
        else -> AmriGo.Surface
    }
    val content = when {
        submitted -> AmriGo.Primary
        draft -> AmriGo.Warning
        else -> AmriGo.OnSurfaceVariant
    }
    val border = when {
        submitted -> AmriGo.Primary.copy(alpha = 0.35f)
        draft -> AmriGo.Warning.copy(alpha = 0.35f)
        else -> AmriGo.Outline
    }
    Surface(
        modifier = modifier,
        shape = PillShape,
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            style = if (compact) {
                AmriGoType.Chip.copy(fontSize = 11.sp, lineHeight = 15.sp)
            } else {
                AmriGoType.Chip
            },
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// Assignment detail & submission
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignmentDetailPane(
    state: SitesUiState,
    actions: SitesActions,
    onPickFile: () -> Unit,
    onBack: () -> Unit,
) {
    val detail = state.assignmentDetail
    val summary = state.assignments?.firstOrNull { assignment ->
        assignment.detailUrl == state.selectedAssignmentUrl
    }
    val tabBarBottomInset = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val listState = rememberLazyListState()
    var showSubmitDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.selectedAssignmentUrl) {
        listState.scrollToItem(0)
        showSubmitDialog = false
    }

    if (showSubmitDialog && detail != null) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isSubmitting) showSubmitDialog = false
            },
            containerColor = AmriGo.SurfaceRaised,
            titleContentColor = AmriGo.OnSurface,
            textContentColor = AmriGo.OnSurfaceVariant,
            title = { Text("Confirm final submission?") },
            text = {
                Text(
                    "This is the final submission for \"${detail.title}\". " +
                        "It will be sent to AUMS and you may not be able to edit it afterwards.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSubmitDialog = false
                        actions.submitStep()
                    },
                    enabled = !state.isSubmitting,
                ) {
                    Text("Confirm Submit", color = AmriGo.Primary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubmitDialog = false },
                    enabled = !state.isSubmitting,
                ) {
                    Text("Cancel", color = AmriGo.OnSurfaceVariant)
                }
            },
        )
    }

    AmriGoPullToRefreshBox(
        isRefreshing = state.isLoadingAssignment && detail != null,
        onRefresh = actions.refreshAssignment,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 12.dp,
                bottom = 36.dp + tabBarBottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "assignment-header") {
                AssignmentHeader(
                    eyebrow = "${state.selectedSite?.courseCode ?: "SITE"} · ASSIGNMENT",
                    title = detail?.title ?: summary?.title ?: "Assignment",
                    status = detail?.status ?: summary?.status.orEmpty(),
                    submitting = state.isSubmitting,
                    onBack = onBack,
                )
            }

            if (state.assignmentError != null && detail != null) {
                item(key = "assignment-banner") {
                    InlineErrorBanner(
                        message = errorText(state.assignmentError, state.assignmentErrorMessage),
                        onRetry = actions.refreshAssignment,
                    )
                }
            }

            when {
                detail == null && state.assignmentError != null -> item(key = "assignment-fail") {
                    FullErrorBlock(
                        title = "Couldn't load this assignment",
                        error = state.assignmentError,
                        detail = state.assignmentErrorMessage,
                        onRetry = actions.refreshAssignment,
                    )
                }

                detail == null -> item(key = "assignment-loading") {
                    DetailLoadingSkeleton()
                }

                else -> assignmentDetailItems(
                    state = state,
                    detail = detail,
                    actions = actions,
                    onPickFile = onPickFile,
                    onRequestSubmit = {
                        if (state.submitArmed) {
                            showSubmitDialog = true
                        } else {
                            actions.submitStep()
                        }
                    },
                )
            }
        }
    }
}

private fun LazyListScope.assignmentDetailItems(
    state: SitesUiState,
    detail: AssignmentDetail,
    actions: SitesActions,
    onPickFile: () -> Unit,
    onRequestSubmit: () -> Unit,
) {
    item(key = "assignment-summary") {
        AssignmentSummaryCard(detail)
    }

    if (detail.actionErrors.isNotEmpty()) {
        item(key = "portal-errors") {
            InlineErrorBanner(
                message = detail.actionErrors.joinToString("\n"),
                onRetry = null,
            )
        }
    }

    if (state.submissionError != null) {
        item(key = "submission-error") {
            InlineErrorBanner(
                message = state.submissionError,
                onRetry = null,
            )
        }
    }

    if (detail.instructions.isNotBlank()) {
        item(key = "instructions") {
            SectionCard(title = "INSTRUCTIONS") {
                InstructionBody(
                    text = detail.instructions,
                    links = detail.instructionLinks,
                    enabled = !state.isSubmitting,
                    onOpenPortalFile = actions.openFile,
                )
            }
        }
    }

    if (detail.additionalResources.isNotEmpty()) {
        item(key = "extra-resources") {
            AttachmentsCard(
                title = "ADDITIONAL RESOURCES",
                attachments = detail.additionalResources,
                downloadingUrl = state.isDownloadingUrl,
                enabled = !state.isSubmitting,
                onOpen = actions.openFile,
            )
        }
    }

    val visibleSubmitted = detail.submissionAttachments.filterNot { attachment ->
        attachment.removeId in state.removedAttachmentIds
    }

    if (detail.submissionAttachments.isNotEmpty()) {
        item(key = "submitted-files") {
            AttachmentsCard(
                title = "SUBMITTED FILES",
                attachments = visibleSubmitted,
                downloadingUrl = state.isDownloadingUrl,
                enabled = !state.isSubmitting,
                canRemove = detail.canSubmit && detail.submissionForm != null,
                emptyMessage = "No attachments yet. Choose a replacement file below, then tap Submit to save your draft.",
                onOpen = actions.openFile,
                onRemove = actions.removeSubmittedAttachment,
            )
        }
    }

    if (state.removedAttachmentIds.isNotEmpty()) {
        item(key = "staged-removal-notice") {
            NoticeBanner(
                text = "Removed files are hidden for now. Attach a replacement file, then tap Submit to save your draft.",
            )
        }
    }

    if (detail.allowTextSubmission) {
        item(key = "submission-text") {
            SectionCard(title = "SUBMISSION TEXT") {
                OutlinedTextField(
                    value = state.draftText,
                    onValueChange = actions.updateDraftText,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSubmitting,
                    label = { Text("Write your submission") },
                    minLines = 4,
                    maxLines = 10,
                    shape = ControlShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AmriGo.OnSurface,
                        unfocusedTextColor = AmriGo.OnSurface,
                        disabledTextColor = AmriGo.Muted,
                        focusedContainerColor = AmriGo.Surface,
                        unfocusedContainerColor = AmriGo.Surface,
                        disabledContainerColor = AmriGo.Surface,
                        cursorColor = AmriGo.Primary,
                        focusedBorderColor = AmriGo.Primary,
                        unfocusedBorderColor = AmriGo.Outline,
                        disabledBorderColor = AmriGo.OutlineSubtle,
                        focusedLabelColor = AmriGo.Primary,
                        unfocusedLabelColor = AmriGo.OnSurfaceVariant,
                        disabledLabelColor = AmriGo.Muted,
                    ),
                )
            }
        }
    }

    if (detail.submissionForm != null && detail.canSubmit) {
        item(key = "upload-files") {
            PendingFilesCard(
                pendingFiles = state.pendingFiles,
                existingCount = visibleSubmitted.size,
                isSubmitting = state.isSubmitting,
                convertingFileId = state.convertingPendingFileId,
                downloadingKey = state.isDownloadingUrl,
                onPickFile = onPickFile,
                onOpenPending = actions.openPendingFile,
                onRenamePending = actions.renamePendingFile,
                onConvertPending = actions.convertPendingFile,
                onRemovePending = actions.removePendingFile,
            )
        }
    }

    if (state.submissionNotice != null && !state.submitArmed) {
        item(key = "submission-notice") {
            SuccessBanner(state.submissionNotice)
        }
    }

    item(key = "submit-panel") {
        SubmitPanel(
            detail = detail,
            isLoading = state.isLoadingAssignment,
            isSubmitting = state.isSubmitting,
            enabled = !state.isSubmitting && state.convertingPendingFileId == null,
            submitArmed = state.submitArmed,
            onSubmit = onRequestSubmit,
        )
    }
}

@Composable
private fun AssignmentHeader(
    eyebrow: String,
    title: String,
    status: String,
    submitting: Boolean,
    onBack: () -> Unit,
) {
    val headingGap = with(LocalDensity.current) { AmriGoType.Eyebrow.lineHeight.toDp() * 2 }
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        BackButton(
            onClick = onBack,
            description = "Back to assignments",
            enabled = !submitting,
        )
        Spacer(Modifier.height(headingGap))
        Text(
            text = eyebrow,
            style = AmriGoType.Eyebrow,
            color = AmriGo.Primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = AmriGoType.Wordmark,
            color = AmriGo.OnSurface,
            modifier = Modifier.semantics { heading() },
        )
        if (status.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StatusChip(status = status)
        }
    }
}

@Composable
private fun AssignmentSummaryCard(detail: AssignmentDetail) {
    val rows = buildList {
        detail.dueDate?.let { add("Due" to it) }
        detail.submittedDate?.let { add("Submitted" to it) }
        detail.submittedBy?.let { add("Student" to it) }
        detail.resubmissionsAllowed?.let { add("Resubmissions allowed" to it) }
        detail.acceptResubmissionUntil?.let { add("Accept resubmission until" to it) }
        detail.gradeScale?.let { add("Grade scale" to it) }
    }
    if (rows.isEmpty()) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AmriGo.OutlineSubtle),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.weight(0.42f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = value,
                        style = AmriGoType.Body,
                        color = AmriGo.OnSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.58f),
                    )
                }
            }
        }
    }
}

/**
 * Renders the assignment instructions with working links. Real anchors parsed
 * from the portal HTML ("Questions here") and bare URLs typed in the text both
 * become underlined primary-coloured links. Portal content files are downloaded
 * with the AUMS session and opened in the document viewer; every other http(s)
 * link opens in the device browser.
 */
@Composable
private fun InstructionBody(
    text: String,
    links: List<InstructionLink>,
    enabled: Boolean,
    onOpenPortalFile: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val linkColor = AmriGo.Primary
    val linkStyle = SpanStyle(
        color = linkColor,
        textDecoration = TextDecoration.Underline,
    )
    val annotated = remember(text, links, enabled, onOpenPortalFile, linkStyle, linkColor) {
        val linkStyles = TextLinkStyles(
            style = linkStyle,
            pressedStyle = linkStyle.copy(color = linkColor.copy(alpha = 0.7f)),
        )
        buildAnnotatedString {
            InstructionContent.segments(text, links).forEach { segment ->
                when (segment) {
                    is InstructionSegment.PlainText -> append(segment.text)
                    is InstructionSegment.WebLink -> withLink(
                        LinkAnnotation.Clickable(
                            tag = segment.url,
                            styles = linkStyles,
                        ) {
                            if (!enabled) return@Clickable
                            if (InstructionContent.isPortalContentUrl(segment.url)) {
                                onOpenPortalFile(segment.url, segment.text)
                            } else {
                                openExternalLink(context, segment.url)
                            }
                        },
                    ) {
                        append(segment.text)
                    }
                }
            }
        }
    }
    Text(
        text = annotated,
        style = AmriGoType.Body,
        color = AmriGo.OnSurface,
    )
}

private fun openExternalLink(context: Context, url: String) {
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val scheme = parsed.scheme.orEmpty().lowercase()
    if (scheme != "https" && scheme != "http") return
    val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    if (runCatching { context.startActivity(intent) }.isFailure) {
        Toast.makeText(context, "No app available to open this link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = AmriGoType.Eyebrow,
                color = AmriGo.OnSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun AttachmentsCard(
    title: String,
    attachments: List<SiteAttachment>,
    downloadingUrl: String?,
    enabled: Boolean,
    canRemove: Boolean = false,
    emptyMessage: String? = null,
    onOpen: (String, String) -> Unit,
    onRemove: ((SiteAttachment) -> Unit)? = null,
) {
    SectionCard(title = title) {
        Column {
            if (attachments.isEmpty() && !emptyMessage.isNullOrBlank()) {
                Text(
                    text = emptyMessage,
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
            attachments.forEachIndexed { index, attachment ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AmriGo.OutlineSubtle),
                    )
                }
                val downloading = downloadingUrl == attachment.url
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .clickable(enabled = enabled && !downloading) {
                            onOpen(attachment.url, attachment.name)
                        }
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileTypeIcon(
                        name = attachment.name,
                        size = 28.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.name,
                            style = AmriGoType.Body,
                            color = AmriGo.OnSurface,
                        )
                        attachment.meta?.takeIf { it.isNotBlank() }?.let { meta ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = meta,
                                style = AmriGoType.Caption,
                                color = AmriGo.OnSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (downloading) {
                        AmriGoLoadingIndicator(modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            text = "Open",
                            style = AmriGoType.Chip,
                            color = AmriGo.Primary,
                        )
                    }
                    if (canRemove && attachment.removeId != null && onRemove != null) {
                        IconButton(
                            onClick = { onRemove(attachment) },
                            enabled = enabled && !downloading,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Remove ${attachment.name}",
                                tint = AmriGo.OnSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingFilesCard(
    pendingFiles: List<PendingSiteFile>,
    existingCount: Int,
    isSubmitting: Boolean,
    convertingFileId: String?,
    downloadingKey: String?,
    onPickFile: () -> Unit,
    onOpenPending: (String) -> Unit,
    onRenamePending: (String, String) -> Unit,
    onConvertPending: (String) -> Unit,
    onRemovePending: (String) -> Unit,
) {
    val total = existingCount + pendingFiles.size
    val canAddMore = total < MAX_ATTACHMENTS && !isSubmitting
    var renameTarget by remember { mutableStateOf<PendingSiteFile?>(null) }

    SectionCard(title = "ATTACHMENTS (${total.coerceAtMost(MAX_ATTACHMENTS)}/$MAX_ATTACHMENTS)") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (pendingFiles.isEmpty()) {
                Text(
                    text = "Choose files to upload with your draft. Tap a chosen file to preview it before submitting.",
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }

            pendingFiles.forEach { file ->
                val downloading = downloadingKey == "pending:${file.id}"
                val converting = convertingFileId == file.id
                val busy = downloading || converting
                var menuOpen by remember(file.id) { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(AmriGo.Surface)
                        .clickable(enabled = !isSubmitting && !busy) {
                            onOpenPending(file.id)
                        }
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (busy) {
                        AmriGoLoadingIndicator(modifier = Modifier.size(18.dp))
                    } else {
                        FileTypeIcon(
                            name = file.name,
                            mimeType = file.mimeType,
                            size = 28.dp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = AmriGoType.Body,
                            color = AmriGo.OnSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (converting) {
                                "Converting to PDF…"
                            } else {
                                "Tap to preview · uploads with your draft"
                            },
                            style = AmriGoType.Caption,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            enabled = !isSubmitting && !busy,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = if (menuOpen) {
                                    MoreVertFilledIcon
                                } else {
                                    MoreVertOutlinedIcon
                                },
                                contentDescription = "File options for ${file.name}",
                                tint = AmriGo.OnSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        PendingFileOptionsMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            canConvert = OfficeToPdfConverter.canConvert(file.name, file.mimeType),
                            renameEnabled = !isSubmitting,
                            convertEnabled = !isSubmitting && convertingFileId == null,
                            deleteEnabled = !isSubmitting,
                            onRename = {
                                menuOpen = false
                                renameTarget = file
                            },
                            onConvert = {
                                menuOpen = false
                                onConvertPending(file.id)
                            },
                            onDelete = {
                                menuOpen = false
                                onRemovePending(file.id)
                            },
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPickFile,
                enabled = canAddMore,
                modifier = Modifier.heightIn(min = 42.dp),
                shape = PillShape,
                border = BorderStroke(1.dp, AmriGo.Outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = AmriGo.OnSurface,
                    disabledContentColor = AmriGo.Muted,
                ),
            ) {
                Icon(
                    imageVector = PaperclipIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (total >= MAX_ATTACHMENTS) {
                        "Up to $MAX_ATTACHMENTS files"
                    } else {
                        "Choose file"
                    },
                    style = AmriGoType.Label,
                )
            }
        }
    }

    renameTarget?.let { target ->
        RenamePendingFileDialog(
            file = target,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenamePending(target.id, newName)
                renameTarget = null
            },
        )
    }
}

@Composable
private fun PendingFileOptionsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    canConvert: Boolean,
    renameEnabled: Boolean,
    convertEnabled: Boolean,
    deleteEnabled: Boolean,
    onRename: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit,
) {
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded
    if (!expandedState.currentState && !expandedState.targetState) return

    val positionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
        dropdownMenuAnchorPosition = MenuAnchorPosition.Below,
        offset = DpOffset(0.dp, 4.dp),
    )
    val liftDistance = with(LocalDensity.current) { 8.dp.toPx() }

    Popup(
        onDismissRequest = onDismissRequest,
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = true),
    ) {
        val transition = rememberTransition(expandedState, label = "PendingFileOptions")
        val scale by transition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    spring(dampingRatio = 0.74f, stiffness = 520f)
                } else {
                    tween(durationMillis = 120, easing = FastOutSlowInEasing)
                }
            },
            label = "PendingFileOptionsScale",
        ) { shown -> if (shown) 1f else 0.86f }
        val alpha by transition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    tween(durationMillis = 150, easing = FastOutSlowInEasing)
                } else {
                    tween(durationMillis = 100, easing = FastOutSlowInEasing)
                }
            },
            label = "PendingFileOptionsAlpha",
        ) { shown -> if (shown) 1f else 0f }
        val offsetY by transition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    spring(dampingRatio = 0.78f, stiffness = 480f)
                } else {
                    tween(durationMillis = 120, easing = FastOutSlowInEasing)
                }
            },
            label = "PendingFileOptionsLift",
        ) { shown -> if (shown) 0f else liftDistance }

        Surface(
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                translationY = offsetY
                transformOrigin = positionProvider.transformOrigin
            },
            shape = MenuShape,
            color = AmriGo.SurfaceRaised,
            contentColor = AmriGo.OnSurface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                PendingMenuAction(
                    text = "Rename",
                    onClick = onRename,
                    enabled = renameEnabled,
                    colors = pendingMenuColors(),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
                if (canConvert) {
                    PendingMenuAction(
                        text = "Convert to PDF",
                        onClick = onConvert,
                        enabled = convertEnabled,
                        colors = pendingMenuColors(),
                        icon = {
                            FileTypeIcon(
                                name = "file.pdf",
                                mimeType = "application/pdf",
                                size = 20.dp,
                                modifier = Modifier.alpha(if (convertEnabled) 1f else 0.45f),
                            )
                        },
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = AmriGo.OutlineSubtle,
                )
                PendingMenuAction(
                    text = "Delete",
                    onClick = onDelete,
                    enabled = deleteEnabled,
                    colors = pendingMenuColors(
                        textColor = AmriGo.Danger,
                        iconColor = AmriGo.Danger,
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PendingMenuAction(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    colors: MenuItemColors,
    icon: @Composable () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = AmriGoType.Label,
            )
        },
        onClick = onClick,
        shape = MenuItemShape,
        leadingIcon = icon,
        enabled = enabled,
        colors = colors,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    )
}

@Composable
private fun pendingMenuColors(
    textColor: Color = AmriGo.OnSurface,
    iconColor: Color = AmriGo.OnSurfaceVariant,
): MenuItemColors = MenuItemColors(
    textColor = textColor,
    leadingIconColor = iconColor,
    trailingIconColor = iconColor,
    disabledTextColor = AmriGo.Muted,
    disabledLeadingIconColor = AmriGo.Muted,
    disabledTrailingIconColor = AmriGo.Muted,
)

@Composable
private fun RenamePendingFileDialog(
    file: PendingSiteFile,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(file.id) { mutableStateOf(file.name) }
    val trimmed = name.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmriGo.SurfaceRaised,
        titleContentColor = AmriGo.OnSurface,
        textContentColor = AmriGo.OnSurfaceVariant,
        title = { Text("Rename attachment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value -> name = value.replace('\n', ' ') },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("File name") },
                    shape = ControlShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AmriGo.OnSurface,
                        unfocusedTextColor = AmriGo.OnSurface,
                        cursorColor = AmriGo.Primary,
                        focusedBorderColor = AmriGo.Primary,
                        unfocusedBorderColor = AmriGo.Outline,
                        focusedLabelColor = AmriGo.Primary,
                        unfocusedLabelColor = AmriGo.OnSurfaceVariant,
                    ),
                )
                Text(
                    text = "Keep the file extension so it opens and uploads correctly.",
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotEmpty(),
            ) {
                Text("Rename", color = AmriGo.Primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AmriGo.OnSurfaceVariant)
            }
        },
    )
}

@Composable
private fun SubmitPanel(
    detail: AssignmentDetail,
    isLoading: Boolean,
    isSubmitting: Boolean,
    enabled: Boolean,
    submitArmed: Boolean,
    onSubmit: () -> Unit,
) {
    val formReady = detail.submissionForm != null && detail.canSubmit
    if (!formReady) {
        val submitted = detail.status.trim().startsWith("Submitted", ignoreCase = true)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when {
                        isLoading -> "Checking submission options…"
                        submitted -> "Submission recorded"
                        else -> "Submission unavailable"
                    },
                    style = AmriGoType.Title,
                    color = AmriGo.OnSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        isLoading ->
                            "Refreshing this assignment with AUMS before enabling submission."

                        submitted ->
                            "This assignment shows as submitted on AUMS. No further changes are open here."

                        else -> "AUMS isn't accepting a submission for this assignment right now."
                    },
                    style = AmriGoType.BodySmall,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
        }
        return
    }

    if (submitArmed) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CardShape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.32f)),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = InfoIcon,
                        contentDescription = null,
                        tint = AmriGo.Primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Draft saved",
                            style = AmriGoType.Title,
                            color = AmriGo.OnSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Review your work, then tap Final Submit to confirm.",
                            style = AmriGoType.BodySmall,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(AmriGo.OutlineSubtle),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = AmriGo.Warning,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = "Editing text or changing files starts a new draft step.",
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onSubmit,
                    enabled = enabled && !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmriGo.Primary,
                        contentColor = AmriGo.OnPrimary,
                        disabledContainerColor = AmriGo.Primary.copy(alpha = 0.5f),
                        disabledContentColor = AmriGo.OnPrimary.copy(alpha = 0.6f),
                    ),
                ) {
                    if (isSubmitting) {
                        AmriGoLoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = AmriGo.OnPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(text = "Submitting…", style = AmriGoType.Button)
                    } else {
                        Text(text = "Final Submit", style = AmriGoType.Button)
                    }
                }
            }
        }
        return
    }

    Button(
        onClick = onSubmit,
        enabled = enabled && !isSubmitting,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AmriGo.Primary,
            contentColor = AmriGo.OnPrimary,
            disabledContainerColor = AmriGo.Primary.copy(alpha = 0.5f),
            disabledContentColor = AmriGo.OnPrimary.copy(alpha = 0.6f),
        ),
    ) {
        if (isSubmitting) {
            AmriGoLoadingIndicator(
                modifier = Modifier.size(18.dp),
                color = AmriGo.OnPrimary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Saving draft…",
                style = AmriGoType.Button,
            )
        } else {
            Text(
                text = "Submit",
                style = AmriGoType.Button,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        text = "First tap saves your draft to AUMS. You'll review it and confirm before final submission.",
        style = AmriGoType.Caption,
        color = AmriGo.OnSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

// ---------------------------------------------------------------------------
// Loading skeletons
// ---------------------------------------------------------------------------

@Composable
private fun SitesLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBlock(Modifier.width(160.dp).height(14.dp))
            SkeletonBlock(Modifier.width(48.dp).height(12.dp))
        }
        repeat(5) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                color = AmriGo.SurfaceContainer,
                border = BorderStroke(1.dp, AmriGo.Outline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBlock(Modifier.width(120.dp).height(18.dp))
                    Spacer(Modifier.weight(1f))
                    SkeletonBlock(Modifier.size(18.dp), CircleShape)
                }
            }
        }
    }
}

@Composable
private fun DetailLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBlock(Modifier.width(96.dp).height(12.dp))
        SkeletonBlock(Modifier.width(150.dp).height(16.dp))
        repeat(3) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = CardShape,
                color = AmriGo.SurfaceContainer,
                border = BorderStroke(1.dp, AmriGo.Outline),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBlock(Modifier.size(44.dp), TileShape)
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkeletonBlock(Modifier.width(150.dp).height(14.dp))
                        SkeletonBlock(Modifier.width(80.dp).height(10.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared controls, states & banners
// ---------------------------------------------------------------------------

@Composable
private fun BackButton(
    onClick: () -> Unit,
    description: String,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = if (enabled) {
                AmriGo.OnSurface
            } else {
                AmriGo.OnSurfaceVariant.copy(alpha = 0.4f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FullErrorBlock(
    title: String,
    error: SitesError,
    detail: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 32.dp),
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
            text = errorText(error, detail),
            style = AmriGoType.Body,
            color = AmriGo.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.height(46.dp),
            shape = ControlShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = AmriGo.Primary,
                contentColor = AmriGo.OnPrimary,
            ),
        ) {
            Text("Try again", style = AmriGoType.Label)
        }
    }
}

@Composable
private fun EmptyBlock(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
    }
}

@Composable
private fun InlineErrorBanner(
    message: String,
    onRetry: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ControlShape,
        color = AmriGo.Danger.copy(alpha = 0.10f),
        contentColor = AmriGo.Danger,
        border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Danger,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = AmriGoType.BodySmall,
                color = AmriGo.Danger,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("Retry", style = AmriGoType.Label, color = AmriGo.Danger)
                }
            }
        }
    }
}

@Composable
private fun NoticeBanner(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ControlShape,
        color = AmriGo.Warning.copy(alpha = 0.10f),
        contentColor = AmriGo.Warning,
        border = BorderStroke(1.dp, AmriGo.Warning.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Warning,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = AmriGoType.BodySmall,
                color = AmriGo.Warning,
            )
        }
    }
}

@Composable
private fun FileErrorBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp),
        shape = ControlShape,
        color = AmriGo.Danger.copy(alpha = 0.10f),
        contentColor = AmriGo.Danger,
        border = BorderStroke(1.dp, AmriGo.Danger.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = AmriGo.Danger,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = AmriGoType.BodySmall,
                color = AmriGo.Danger,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss",
                    tint = AmriGo.Danger,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SuccessBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ControlShape,
        color = AmriGo.Primary.copy(alpha = 0.12f),
        contentColor = AmriGo.Primary,
        border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.30f)),
    ) {
        Text(
            text = message,
            style = AmriGoType.Body,
            color = AmriGo.Primary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

private fun errorText(error: SitesError?, detail: String?): String {
    val safeError = error ?: SitesError.UNKNOWN
    return sitesErrorMessage(safeError, detail)
}

// ---------------------------------------------------------------------------
// File picker helpers
// ---------------------------------------------------------------------------

private data class PickedFile(
    val name: String,
    val mimeType: String?,
    val bytes: ByteArray,
)

private sealed interface PickedFileResult {
    data class Success(val file: PickedFile) : PickedFileResult
    data class Failure(val message: String) : PickedFileResult
}

private suspend fun readPickedFile(context: Context, uri: Uri): PickedFileResult =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val name = displayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: "file"
            val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() }
            val stream = resolver.openInputStream(uri)
                ?: return@withContext PickedFileResult.Failure(
                    "Couldn't open that file. Try choosing it again.",
                )
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            stream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        return@withContext PickedFileResult.Failure(
                            "That file is larger than 25 MB. Choose a smaller file.",
                        )
                    }
                    out.write(buffer, 0, read)
                }
            }
            PickedFileResult.Success(
                PickedFile(name = name, mimeType = mimeType, bytes = out.toByteArray()),
            )
        } catch (_: SecurityException) {
            PickedFileResult.Failure("Couldn't read that file. Try choosing it again.")
        } catch (_: Exception) {
            PickedFileResult.Failure("Couldn't read that file. Try choosing it again.")
        }
    }

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() } else null
        } else {
            null
        }
    }
}.getOrNull()
