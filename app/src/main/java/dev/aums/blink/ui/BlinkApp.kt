package dev.aums.blink.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.aums.blink.R
import dev.aums.blink.data.profile.ProgramBranchFormatter
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.ui.components.StudentAvatar
import dev.aums.blink.ui.home.LocalUsernameDecodeState
import dev.aums.blink.ui.home.rememberUsernameDecodeState
import dev.aums.blink.ui.settings.SettingsLayer
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/** Center of the fixed top-bar avatar in root coordinates, for Home's collapsing avatar. */
internal val LocalBlinkTopBarAvatarCenter = compositionLocalOf<Offset?> { null }

/**
 * Shared geometry and live scroll progress for Home's hero avatar, which
 * translates 1:1 from the hero slot into the fixed top-bar corner. Hoisted to
 * the app shell so the overlay draws above the fixed bar. `progressSource`
 * points at Home's derived scroll state, so the shell reads progress in the
 * same frame as the list scroll instead of waiting for a SideEffect pass.
 */
@Stable
internal class HomeAvatarFlightState {
    var startCenter by mutableStateOf<Offset?>(null)
    var progressSource by mutableStateOf<State<Float>?>(null)
    var pullOffsetSource by mutableStateOf<State<Float>?>(null)

    val progress: Float
        get() = progressSource?.value ?: 0f

    /** The hero's live on-screen center, including any pull-to-refresh shift. */
    val currentStartCenter: Offset?
        get() = startCenter?.let { center ->
            center.copy(y = center.y + (pullOffsetSource?.value ?: 0f))
        }
}

internal val LocalHomeAvatarFlight = compositionLocalOf<HomeAvatarFlightState?> { null }

/**
 * Per-tab one-shot smooth-scroll-to-top requests emitted by the shell when the
 * student taps the already-active tab in the floating pill.
 */
internal val LocalTabScrollToTop = compositionLocalOf<MutableSharedFlow<Unit>?> { null }

/**
 * True only while the pager is parked on Home (not mid-swipe and not while a
 * tab change is still animating). Home's avatar measurement and flight state
 * are gated on this so off-screen pager coordinates never leak into the top bar.
 */
internal val LocalBlinkHomeSettled = compositionLocalOf { false }

/**
 * The four destinations of the app, in bottom-bar order.
 * Home is the new landing tab; Settings moved behind the profile avatar.
 */
enum class BlinkTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(
        label = "Home",
        icon = Icons.Outlined.Home,
        selectedIcon = Icons.Filled.Home,
    ),
    Attendance(
        label = "Attendance",
        icon = Icons.Outlined.CheckCircle,
        selectedIcon = Icons.Filled.CheckCircle,
    ),
    Marks(
        label = "Marks",
        icon = AppIcons.ClipboardList,
        selectedIcon = AppIcons.ClipboardListFilled,
    ),
    Sites(
        label = "Sites",
        icon = AppIcons.OpenBook,
        selectedIcon = AppIcons.OpenBookFilled,
    ),
}

/**
 * Signed-in shell: swipeable tab pager behind a floating pill tab bar that
 * shrinks while content scrolls, plus the profile menu sheet. Settings opens
 * as a full-screen detail route from the profile menu with its own back arrow.
 */
@Composable
fun BlinkApp(
    profile: StudentProfile?,
    photo: ByteArray?,
    username: String,
    semesterLabel: String?,
    onLogout: () -> Unit,
    homeContent: @Composable (
        onOpenProfile: () -> Unit,
        onSelectTab: (BlinkTab) -> Unit,
    ) -> Unit,
    attendanceContent: @Composable () -> Unit,
    marksContent: @Composable () -> Unit,
    sitesContent: @Composable () -> Unit,
    tabDots: Set<BlinkTab> = emptySet(),
    onTabShown: (BlinkTab) -> Unit = {},
    detailChromeHidden: Boolean = false,
    detailForwardMotion: DetailForwardMotion? = null,
    overlayContent: @Composable () -> Unit = {},
    settingsContent: @Composable (
        onBack: () -> Unit,
        onOpenProfile: () -> Unit,
    ) -> Unit,
    onSecureContentChanged: (Boolean) -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableStateOf(BlinkTab.Home) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var settingsChromeHidden by remember { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    val detailOpen = detailChromeHidden || settingsChromeHidden
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Settings opens as a full-screen layer above the retained shell, the same
    // way the course-credits page and Sites detail stack do, so the shell
    // keeps its scroll position and the top bar / tab pill return on the first
    // frame of a close while the outgoing layer finishes its exit motion.
    val settingsForwardMotion = remember { DetailForwardMotion() }

    val avatarFlight = remember { HomeAvatarFlightState() }
    val homeTitleCollapsed = remember { mutableStateOf(false) }
    val usernameDecodeState = rememberUsernameDecodeState()
    val tabScrollToTop = remember {
        BlinkTab.entries.associateWith {
            MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        }
    }

    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: username

    val openSettings = {
        showSettings = true
    }

    val pagerState = rememberPagerState(
        initialPage = selectedTab.ordinal,
        pageCount = { BlinkTab.entries.size },
    )
    val hazeState = rememberHazeState()
    var pendingProgrammaticPage by remember { mutableStateOf<Int?>(null) }

    val density = LocalDensity.current
    val shrinkThresholdPx = remember(density) { with(density) { 24.dp.toPx() } }
    val shrinkState = remember(shrinkThresholdPx) {
        TabBarShrinkState(shrinkThresholdPx)
    }
    val compactState = remember { mutableStateOf(false) }
    val nestedScrollConnection = remember(shrinkThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y != 0f) {
                    compactState.value = shrinkState.onVerticalScroll(consumed.y)
                }
                return Offset.Zero
            }
        }
    }
    val navBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val tabBarBottomInset = blinkTabBarBottomInset(navBarBottom)
    val compact = compactState.value
    var topBarAvatarCenter by remember { mutableStateOf<Offset?>(null) }
    val pagerSettledOnHome by remember(pagerState) {
        derivedStateOf {
            pagerState.settledPage == BlinkTab.Home.ordinal &&
                pagerState.currentPage == BlinkTab.Home.ordinal &&
                pagerState.currentPageOffsetFraction == 0f
        }
    }
    val homeSettled = selectedTab == BlinkTab.Home && pagerSettledOnHome
    val onHome = selectedTab == BlinkTab.Home

    // Read the pager position outside composition so swiping/animating the
    // pager never recomposes the shell every frame; FLAG_SECURE still updates
    // as soon as Marks becomes visible or fully leaves the viewport.
    LaunchedEffect(pagerState, selectedTab, showSettings, settingsChromeHidden) {
        snapshotFlow {
            isSecureContentVisible(
                selectedTab = selectedTab,
                pagerPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                settingsOpen = showSettings && settingsChromeHidden,
            )
        }
            .distinctUntilChanged()
            .collect { onSecureContentChanged(it) }
    }
    DisposableEffect(Unit) {
        onDispose { onSecureContentChanged(false) }
    }

    val currentOnTabShown by rememberUpdatedState(onTabShown)
    LaunchedEffect(selectedTab, tabDots) {
        if (selectedTab in tabDots) currentOnTabShown(selectedTab)
    }

    // Hysteresis picks the bar identity in two discrete steps so slow or
    // wavering scrolls cannot flicker; a short time-based tween then plays the
    // brand -> name swap and gear fade once per crossing. Other tabs snap to
    // the name+avatar bar immediately instead of animating on tab switches.
    HomeTitleLatchSync(
        flight = avatarFlight,
        onHome = onHome,
        collapsedState = homeTitleCollapsed,
    )
    val homeTitleProgress by animateFloatAsState(
        targetValue = if (homeTitleCollapsed.value) 1f else 0f,
        animationSpec = tween(
            durationMillis = 180,
            easing = FastOutSlowInEasing,
        ),
        label = "homeTopBarTitle",
    )
    val topBarTitleProgress = if (onHome) homeTitleProgress else 1f

    // Tab clicks/deep links drive the pager; stopped swipes reconcile back.
    var programmaticTabRequest by remember { mutableStateOf(false) }
    val selectTab: (BlinkTab) -> Unit = { tab ->
        if (tab != selectedTab) {
            programmaticTabRequest = true
            selectedTab = tab
        }
    }
    LaunchedEffect(selectedTab) {
        shrinkState.reset()
        compactState.value = false
        val target = selectedTab.ordinal
        val fromTabTap = programmaticTabRequest
        programmaticTabRequest = false
        if (!fromTabTap && pagerState.isScrollInProgress) return@LaunchedEffect
        if (pagerState.currentPage == target &&
            pagerState.currentPageOffsetFraction == 0f
        ) {
            return@LaunchedEffect
        }
        pendingProgrammaticPage = target
        try {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = tween(
                    durationMillis = 280,
                    easing = FastOutSlowInEasing,
                ),
            )
        } finally {
            if (pendingProgrammaticPage == target) pendingProgrammaticPage = null
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (pendingProgrammaticPage == null) {
                val tab = BlinkTab.entries.getOrNull(page) ?: return@collect
                if (selectedTab != tab) selectedTab = tab
            }
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling && pendingProgrammaticPage == null) {
                val tab = BlinkTab.entries.getOrNull(pagerState.currentPage)
                    ?: return@collect
                if (selectedTab != tab) selectedTab = tab
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface),
    ) {
        // The outgoing shell follows Material's shared-axis X forward
        // transition (30dp slide + fade-through). Detail layers live in
        // the sibling overlay below so they are never transformed here.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val motion = detailForwardMotion?.takeIf { it.isDriving }
                        ?: settingsForwardMotion.takeIf { it.isDriving }
                    if (motion != null) {
                        val open = motion.progress
                        val slideSign =
                            DetailBackMotion.forwardSlideSign(isRtl)
                        alpha = DetailBackMotion.outgoingAlpha(open)
                        translationX =
                            DetailBackMotion.outgoingSlideFraction(open) *
                                DetailBackMotion.FORWARD_SLIDE_DISTANCE_DP.dp.toPx() *
                                slideSign
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AmriGo.Surface),
            ) {
                // Shared top bar stays fixed while the pages below swipe. Sites
                // detail and the Marks course-credits page are full-screen and
                // hide both bars.
                if (!detailOpen) {
                    AmriGoTopBar(
                        name = displayName,
                        photo = photo,
                        onHome = onHome,
                        homeSettled = homeSettled,
                        collapsedState = homeTitleCollapsed,
                        titleProgress = topBarTitleProgress,
                        flight = avatarFlight,
                        onOpenProfile = { showProfileSheet = true },
                        onOpenSettings = openSettings,
                        onAvatarPositioned = { center ->
                            if (topBarAvatarCenter != center) topBarAvatarCenter = center
                        },
                    )
                }
                CompositionLocalProvider(
                    LocalBlinkTabBarBottomInset provides
                        if (detailOpen) navBarBottom else tabBarBottomInset,
                    LocalBlinkTopBarAvatarCenter provides topBarAvatarCenter,
                    LocalHomeAvatarFlight provides avatarFlight,
                    LocalBlinkHomeSettled provides homeSettled,
                    LocalUsernameDecodeState provides usernameDecodeState,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .hazeSource(hazeState)
                            .nestedScroll(nestedScrollConnection),
                        userScrollEnabled = !detailOpen,
                        // Keep all four tab pages warm so switching pills moves
                        // already-composed screens instead of remounting heavy lists.
                        beyondViewportPageCount = BlinkTab.entries.lastIndex,
                    ) { page ->
                        val tab = BlinkTab.entries[page]
                        CompositionLocalProvider(
                            LocalBlinkTabActive provides (selectedTab == tab),
                            LocalTabScrollToTop provides tabScrollToTop.getValue(tab),
                        ) {
                            when (tab) {
                                BlinkTab.Home -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    homeContent(
                                        { showProfileSheet = true },
                                        { selected -> selectTab(selected) },
                                    )
                                }

                                BlinkTab.Attendance -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    attendanceContent()
                                }

                                BlinkTab.Marks -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    marksContent()
                                }

                                BlinkTab.Sites -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    sitesContent()
                                }
                            }
                        }
                    }
                }
            }

            HomeFlyingAvatarHost(
                flight = avatarFlight,
                onHome = homeSettled,
                endCenter = topBarAvatarCenter,
                photo = photo,
                name = displayName,
                onOpenProfile = { showProfileSheet = true },
                modifier = Modifier.align(Alignment.TopStart),
            )

            if (!detailOpen) {
                BlinkTabBar(
                    selected = selectedTab,
                    hazeState = hazeState,
                    position = {
                        pagerState.currentPage + pagerState.currentPageOffsetFraction
                    },
                    isScrollInProgress = { pagerState.isScrollInProgress },
                    compact = compact,
                    onSelect = { tab ->
                        val settledOnTab = selectedTab == tab &&
                            pagerState.settledPage == tab.ordinal &&
                            pagerState.currentPage == tab.ordinal &&
                            pagerState.currentPageOffsetFraction == 0f
                        if (settledOnTab) {
                            tabScrollToTop.getValue(tab).tryEmit(Unit)
                        }
                        selectTab(tab)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    notificationTabs = tabDots,
                )
            }
        }

        // Full-screen detail layers render above the restored shell chrome,
        // so the top bar and tab pill can return on the first frame of a
        // close while the outgoing page finishes its exit motion on top.
        CompositionLocalProvider(
            LocalBlinkTabBarBottomInset provides
                if (detailOpen) navBarBottom else tabBarBottomInset,
        ) {
            overlayContent()
            if (showSettings) {
                SettingsLayer(
                    forwardMotion = settingsForwardMotion,
                    onOpenFinished = {
                        settingsChromeHidden = true
                        settingsForwardMotion.reset()
                    },
                    onExitStarted = {
                        settingsChromeHidden = false
                        settingsForwardMotion.reset()
                    },
                    onClose = {
                        showSettings = false
                        settingsChromeHidden = false
                        settingsForwardMotion.reset()
                    },
                    onOpenProfile = { showProfileSheet = true },
                ) { onBack, onOpenProfile ->
                    settingsContent(onBack, onOpenProfile)
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileMenuSheet(
            profile = profile,
            photo = photo,
            username = username,
            semesterLabel = semesterLabel,
            onDismiss = { showProfileSheet = false },
            onOpenSettings = {
                showProfileSheet = false
                openSettings()
            },
            onLogout = {
                showProfileSheet = false
                onLogout()
            },
        )
    }
}

/**
 * Hysteresis bounds for Home's top-bar collapse, measured as the scroll
 * progress of the hero avatar's flight. The bar swaps early (about halfway
 * along the flight) so the settings gear is gone long before the flying avatar
 * reaches the top-right corner, and returns only once the avatar has traveled
 * back well below the bar. The wide dead band keeps a finger wobbling around
 * the midpoint from flickering the title between "AmriGO" and the name.
 */
private const val HomeCollapseEnter = 0.5f
private const val HomeCollapseExit = 0.3f

/**
 * Whether the window should carry FLAG_SECURE. Marks (including Grades and
 * the course-credits page inside the same page) is protected, along with any
 * swipe/transition frame where the Marks page is still visible. Once Settings
 * fully covers the shell, protection drops so Settings can be captured.
 */
internal fun isSecureContentVisible(
    selectedTab: BlinkTab,
    pagerPosition: Float,
    settingsOpen: Boolean,
): Boolean {
    if (settingsOpen) return false
    if (selectedTab == BlinkTab.Marks) return true
    val marksIndex = BlinkTab.Marks.ordinal.toFloat()
    return pagerPosition > marksIndex - 1f && pagerPosition < marksIndex + 1f
}

/**
 * Pure hysteresis step for the Home top-bar latch. Progress has to cross the
 * far side of the dead band before the bar changes identity, so a finger
 * wobbling around the collapse point toggles the bar at most once instead of
 * flickering between "AmriGO" and the student name.
 */
internal fun nextHomeTitleCollapsed(current: Boolean, progress: Float): Boolean =
    when {
        progress >= HomeCollapseEnter -> true
        progress <= HomeCollapseExit -> false
        else -> current
    }

/**
 * Drives Home's discrete top-bar latch from the live scroll progress. Only
 * hysteresis threshold crossings change state, so slow or wavering scrolls
 * cannot flicker the title; the shell's short time-based tween then plays the
 * brand/name and gear transition once per crossing.
 */
@Composable
private fun HomeTitleLatchSync(
    flight: HomeAvatarFlightState,
    onHome: Boolean,
    collapsedState: MutableState<Boolean>,
) {
    LaunchedEffect(flight, onHome) {
        if (!onHome) return@LaunchedEffect
        snapshotFlow { flight.progress }.collect { progress ->
            val next = nextHomeTitleCollapsed(collapsedState.value, progress)
            if (next != collapsedState.value) collapsedState.value = next
        }
    }
}

/**
 * Hosts Home's flying avatar overlay while the pager is parked on Home. The
 * overlay owns the avatar from the first scrolled pixel until it rests in the
 * top-bar corner, so there is no handoff gap between the hero, the flight,
 * and the top-bar avatar.
 */
@Composable
private fun HomeFlyingAvatarHost(
    flight: HomeAvatarFlightState,
    onHome: Boolean,
    endCenter: Offset?,
    photo: ByteArray?,
    name: String,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible by remember(flight, onHome, endCenter) {
        derivedStateOf {
            onHome &&
                endCenter != null &&
                flight.startCenter != null &&
                flight.progress > 0.005f
        }
    }
    if (visible && endCenter != null) {
        HomeFlyingAvatar(
            flight = flight,
            endCenter = endCenter,
            photo = photo,
            name = name,
            onOpenProfile = onOpenProfile,
            modifier = modifier,
        )
    }
}

@Composable
private fun HomeFlyingAvatar(
    flight: HomeAvatarFlightState,
    endCenter: Offset,
    photo: ByteArray?,
    name: String,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val avatarSizePx = with(density) { 96.dp.toPx() }
    Box(
        modifier = modifier
            .offset {
                // Fall back to the top-bar slot rather than TopStart if the
                // hero baseline is ever momentarily unavailable, so the avatar
                // can never flash in the screen's top-left corner.
                val start = flight.currentStartCenter ?: endCenter
                val p = flight.progress.coerceIn(0f, 1f)
                val startX = start.x
                val startY = start.y
                val centerX = startX + (endCenter.x - startX) * p
                val centerY = startY + (endCenter.y - startY) * p
                IntOffset(
                    (centerX - avatarSizePx / 2f).roundToInt(),
                    (centerY - avatarSizePx / 2f).roundToInt(),
                )
            }
            .size(96.dp)
            .graphicsLayer {
                val progress = flight.progress.coerceIn(0f, 1f)
                val scale = 1f + (36f / 96f - 1f) * progress
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onOpenProfile)
            .semantics { contentDescription = "Open profile menu" },
    ) {
        StudentAvatar(photo = photo, name = name, size = 96.dp)
    }
}

@Composable
private fun AmriGoTopBar(
    name: String,
    photo: ByteArray?,
    onHome: Boolean,
    homeSettled: Boolean,
    collapsedState: State<Boolean>,
    titleProgress: Float,
    flight: HomeAvatarFlightState,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onAvatarPositioned: (Offset) -> Unit,
) {
    // Animated transition between the two bar identities: AmriGO fades/slides
    // up first, then the student name fades/slides in while the settings gear
    // fades, scales and slides away. The latch decides when; the tween keeps
    // the swap crisp instead of lingering at partial alpha while scrolling.
    val brandAlpha = (1f - titleProgress / 0.45f).coerceIn(0f, 1f)
    val nameAlpha = ((titleProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
    val gearAlpha = (1f - titleProgress / 0.5f).coerceIn(0f, 1f)
    val gearInsetDp = (1f - titleProgress) * 48f
    // While Home is settled with a measured hero start, the flight overlay
    // renders the avatar everywhere from the hero to the top-bar corner.
    val showAvatar by remember(onHome, homeSettled, collapsedState, flight) {
        derivedStateOf {
            when {
                !onHome -> true
                homeSettled && flight.startCenter != null -> false
                else -> collapsedState.value
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmriGo.Surface)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.amrigo_emblem),
                contentDescription = null,
                colorFilter = ColorFilter.tint(AmriGo.EmblemTint),
                modifier = Modifier.size(28.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AmriGO",
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandAlpha
                        translationY = -titleProgress * 10.dp.toPx()
                    },
                )
                Text(
                    text = name,
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = nameAlpha
                        translationY = (1f - titleProgress) * 10.dp.toPx()
                    },
                )
            }
        }
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(40.dp),
        ) {
            if (gearAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = gearInsetDp.dp)
                        .size(40.dp)
                        .graphicsLayer {
                            alpha = gearAlpha
                            val scale = 0.7f + 0.3f * gearAlpha
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .semantics { contentDescription = "Open settings" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp)
                    .onGloballyPositioned { coords ->
                        onAvatarPositioned(coords.boundsInRoot().center)
                    }
                    .then(
                        if (showAvatar) {
                            Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onOpenProfile)
                                .semantics { contentDescription = "Open profile menu" }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (showAvatar) {
                    StudentAvatar(photo = photo, name = name, size = 36.dp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileMenuSheet(
    profile: StudentProfile?,
    photo: ByteArray?,
    username: String,
    semesterLabel: String?,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: username
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .background(AmriGo.Outline, RoundedCornerShape(50)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StudentAvatar(photo = photo, name = displayName, size = 56.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = displayName,
                        style = AmriGoType.Wordmark,
                        color = AmriGo.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!profile?.rollNumber.isNullOrBlank()) {
                        Text(
                            text = profile?.rollNumber.orEmpty(),
                            style = AmriGoType.Mono,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!profile?.programBranch.isNullOrBlank()) {
                            Text(
                                text = ProgramBranchFormatter.format(
                                    profile?.programBranch.orEmpty(),
                                ),
                                style = AmriGoType.Caption,
                                color = AmriGo.OnSurfaceVariant,
                            )
                        }
                        if (!semesterLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AmriGo.Primary.copy(alpha = 0.15f),
                                contentColor = AmriGo.Primary,
                                border = BorderStroke(
                                    1.dp,
                                    AmriGo.Primary.copy(alpha = 0.30f),
                                ),
                            ) {
                                Text(
                                    text = semesterLabel,
                                    style = AmriGoType.Chip,
                                    modifier = Modifier.padding(
                                        horizontal = 8.dp,
                                        vertical = 2.dp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetAction(
                    label = "Settings",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                )
                SheetAction(
                    label = "Log out",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    danger = true,
                    onClick = onLogout,
                )
            }
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = if (danger) AmriGo.Danger else AmriGo.OnSurface
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (danger) AmriGo.Danger.copy(alpha = 0.10f) else AmriGo.Surface,
        contentColor = accent,
        border = BorderStroke(
            1.dp,
            if (danger) AmriGo.Danger.copy(alpha = 0.30f) else AmriGo.Outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (danger) AmriGo.Danger else AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = AmriGoType.Label,
                    color = accent,
                )
            }
            if (!danger) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
