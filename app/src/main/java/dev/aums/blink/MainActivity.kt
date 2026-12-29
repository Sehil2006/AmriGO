package dev.aums.blink

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.aums.blink.data.attendance.AttendanceViewModel
import dev.aums.blink.data.auth.AuthState
import dev.aums.blink.data.auth.AuthViewModel
import dev.aums.blink.data.home.HomeViewModel
import dev.aums.blink.data.marks.MarksSection
import dev.aums.blink.data.marks.MarksViewModel
import dev.aums.blink.data.settings.SettingsViewModel
import dev.aums.blink.data.sites.SitesViewModel
import dev.aums.blink.data.update.UpdateViewModel
import dev.aums.blink.ui.BlinkApp
import dev.aums.blink.ui.BlinkRoot
import dev.aums.blink.ui.BlinkTab
import dev.aums.blink.ui.DetailForwardMotion
import dev.aums.blink.ui.SessionViewModelStore
import dev.aums.blink.ui.attendance.AttendanceScreen
import dev.aums.blink.ui.blinkTabDotSignals
import dev.aums.blink.ui.reconcileTabDotAcks
import dev.aums.blink.ui.visibleTabDots
import dev.aums.blink.ui.home.HomeScreen
import dev.aums.blink.ui.marks.CourseCreditsLayer
import dev.aums.blink.ui.marks.MarksScreen
import dev.aums.blink.ui.settings.SettingsScreen
import dev.aums.blink.ui.sites.SitesActions
import dev.aums.blink.ui.sites.SitesDetailOverlay
import dev.aums.blink.ui.sites.SitesScreen
import dev.aums.blink.ui.splash.CenterOutRevealSplash
import dev.aums.blink.ui.theme.BlinkTheme

/**
 * Single-activity host for AUMS Blink.
 *
 * Auth state decides whether the student sees the login screen, the startup
 * session check, or the signed-in app shell. Attendance and marks ViewModels
 * are both created as soon as sign-in completes, so their cache-first loads
 * and background refreshes run in parallel. Inset handling lives in Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must be installed before super.onCreate(). The launcher theme keeps the
        // system splash pure black with a blank icon; the Compose overlay below
        // owns the 700 ms center-outward logo reveal after the first frame.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as BlinkApplication
        val repository = app.authRepository
        val updateFactory = UpdateViewModel.Factory(app)

        setContent {
            BlinkTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Box(modifier = Modifier.fillMaxSize()) {
                val factory = remember(repository) { AuthViewModel.Factory(repository) }
                val authViewModel: AuthViewModel = viewModel(factory = factory)
                val state by authViewModel.state.collectAsStateWithLifecycle()

                // FLAG_SECURE is scoped to the Marks section (Marks, Grades and
                // the course-credits page) so other tabs stay screenshot-friendly.
                val setSecureContent: (Boolean) -> Unit = remember(window) {
                    { enabled ->
                        if (enabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                }
                LaunchedEffect(state) {
                    if (state !is AuthState.SignedIn) setSecureContent(false)
                }

                // Signed-in view models live in a child store that is dropped
                // whenever auth leaves SignedIn (including logout and session
                // conflict), so no student data lingers in memory for the next
                // sign-in. Rotation keeps the holder and its store.
                val sessionStore: SessionViewModelStore = viewModel()
                LaunchedEffect(state) {
                    if (state is AuthState.SignedOut) sessionStore.reset()
                }

                BlinkRoot(
                    state = state,
                    onLogin = authViewModel::login,
                    onLogout = authViewModel::logout,
                    signedInContent = { username ->
                        val sessionOwner = remember(sessionStore.generation) {
                            object : ViewModelStoreOwner {
                                override val viewModelStore: ViewModelStore = sessionStore.store
                            }
                        }
                        CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner) {
                            val attendanceFactory = remember(username) {
                                AttendanceViewModel.Factory(app.attendanceRepository(username))
                            }
                            val attendanceViewModel: AttendanceViewModel = viewModel(
                                key = "attendance:$username",
                                factory = attendanceFactory,
                            )
                            val attendanceState by
                                attendanceViewModel.state.collectAsStateWithLifecycle()

                            val marksFactory = remember(username) {
                                MarksViewModel.Factory(
                                    repository = app.marksRepository(username),
                                    gradesRepository = app.gradesRepository(username),
                                )
                            }
                            val marksViewModel: MarksViewModel = viewModel(
                                key = "marks:$username",
                                factory = marksFactory,
                            )
                            val marksState by marksViewModel.state.collectAsStateWithLifecycle()
                            val creditOverrideStore = remember(app) { app.creditOverrideStore }
                            var creditOverrides by remember(username) {
                                mutableStateOf(emptyMap<String, Int>())
                            }
                            val activeSemesterId = marksState.grades.report?.semesterId
                                ?: marksState.grades.semesterId
                            LaunchedEffect(username, activeSemesterId) {
                                creditOverrides = activeSemesterId?.let { semesterId ->
                                    creditOverrideStore.getOverrides(username, semesterId)
                                }.orEmpty()
                            }
                            var creditsOpen by rememberSaveable(username) {
                                mutableStateOf(false)
                            }
                            val creditsPageOpen = creditsOpen &&
                                marksState.section == MarksSection.GRADES &&
                                marksState.grades.report != null
                            var creditsChromeHidden by remember(username) {
                                mutableStateOf(creditsPageOpen)
                            }
                            val detailForwardMotion = remember { DetailForwardMotion() }
                            LaunchedEffect(creditsPageOpen) {
                                if (!creditsPageOpen) {
                                    creditsOpen = false
                                    creditsChromeHidden = false
                                }
                            }

                            val sitesFactory = remember(username) {
                                SitesViewModel.Factory(
                                    repository = app.sitesRepository(username),
                                    fileStore = app.siteFileStore,
                                    downloadStore = app.siteDownloadStore,
                                )
                            }
                            val sitesViewModel: SitesViewModel = viewModel(
                                key = "sites:$username",
                                factory = sitesFactory,
                            )
                            val sitesState by sitesViewModel.state.collectAsStateWithLifecycle()
                            val sitesActions = remember(sitesViewModel) {
                                SitesActions(
                                    ensureLoaded = sitesViewModel::ensureLoaded,
                                    refreshSites = sitesViewModel::refreshSites,
                                    selectTerm = sitesViewModel::selectTerm,
                                    openSite = sitesViewModel::openSite,
                                    closeSite = sitesViewModel::closeSite,
                                    refreshSite = sitesViewModel::refreshSite,
                                    selectSection = sitesViewModel::selectSection,
                                    refreshSection = sitesViewModel::refreshSiteSection,
                                    openFolder = sitesViewModel::openFolder,
                                    navigateResourceUp = sitesViewModel::navigateResourceUp,
                                    openAssignment = sitesViewModel::openAssignment,
                                    closeAssignment = sitesViewModel::closeAssignment,
                                    refreshAssignment = sitesViewModel::refreshAssignment,
                                    updateDraftText = sitesViewModel::updateDraftText,
                                    addPendingFile = sitesViewModel::addPendingFile,
                                    removePendingFile = sitesViewModel::removePendingFile,
                                    renamePendingFile = sitesViewModel::renamePendingFile,
                                    convertPendingFile = sitesViewModel::convertPendingFile,
                                    removeSubmittedAttachment =
                                        sitesViewModel::removeSubmittedAttachment,
                                    submitStep = sitesViewModel::submitStep,
                                    openFile = sitesViewModel::openFile,
                                    openPendingFile = sitesViewModel::openPendingFile,
                                    onFileOpenHandled = sitesViewModel::onFileOpenHandled,
                                    reportFileError = sitesViewModel::reportFileError,
                                    dismissFileError = sitesViewModel::dismissFileError,
                                )
                            }

                            val settingsFactory = remember(username) {
                                val photoRepository = app.studentPhotoRepository(username)
                                SettingsViewModel.Factory(
                                    authRepository = app.authRepository,
                                    profileFlow = app.observeStudentProfile(username),
                                    photoFlow = app.observeStudentPhoto(username),
                                    refreshPhoto = photoRepository::refresh,
                                    downloadStore = app.siteDownloadStore,
                                    onClearCache = {
                                        app.clearCaches()
                                        attendanceViewModel.refreshSilently()
                                        marksViewModel.onCacheCleared()
                                        sitesViewModel.onCacheCleared()
                                        photoRepository.refresh()
                                    },
                                )
                            }
                            val settingsViewModel: SettingsViewModel = viewModel(
                                key = "settings:$username",
                                factory = settingsFactory,
                            )
                            val settingsState by
                                settingsViewModel.state.collectAsStateWithLifecycle()

                            val homeFactory = remember(username) {
                                HomeViewModel.Factory(
                                    accountKey = username.trim().lowercase(),
                                    profileFlow = app.observeStudentProfile(username),
                                    photoFlow = app.observeStudentPhoto(username),
                                    attendanceState = attendanceViewModel.state,
                                    attendanceRepository = app.attendanceRepository(username),
                                    marksState = marksViewModel.state,
                                    sitesRepository = app.sitesRepository(username),
                                    seenDao = app.database.homeSeenDao(),
                                    refreshAttendance = attendanceViewModel::refreshSilently,
                                    refreshMarks = marksViewModel::refreshSilently,
                                    refreshSites = sitesViewModel::refreshSitesSilently,
                                )
                            }
                            val homeViewModel: HomeViewModel = viewModel(
                                key = "home:$username",
                                factory = homeFactory,
                            )
                            val homeState by homeViewModel.state.collectAsStateWithLifecycle()
                            val tabDotAckStore = remember(app) { app.tabDotAckStore }
                            val acknowledgedTabDots = remember(username) {
                                mutableStateOf(tabDotAckStore.acknowledged(username))
                            }
                            val tabDotSignals = remember(
                                homeState.attendance,
                                homeState.updates,
                                sitesState.incompleteAssignmentKeys,
                            ) {
                                blinkTabDotSignals(
                                    attendance = homeState.attendance,
                                    updates = homeState.updates,
                                    incompleteAssignmentKeys = sitesState.incompleteAssignmentKeys,
                                )
                            }
                            val reconciledTabDotAcks = remember(
                                tabDotSignals,
                                acknowledgedTabDots.value,
                            ) {
                                reconcileTabDotAcks(
                                    signals = tabDotSignals,
                                    acknowledged = acknowledgedTabDots.value,
                                )
                            }
                            val tabDots = remember(tabDotSignals, reconciledTabDotAcks) {
                                visibleTabDots(
                                    signals = tabDotSignals,
                                    acknowledged = reconciledTabDotAcks,
                                )
                            }
                            // Persist the reconciled acknowledgements: stale
                            // Marks/Sites entries are dropped, while the first
                            // attendance report is stored as the baseline and
                            // later value changes keep the dot lit until viewed.
                            LaunchedEffect(username, tabDotSignals, reconciledTabDotAcks) {
                                if (reconciledTabDotAcks != acknowledgedTabDots.value) {
                                    tabDotAckStore.sync(username, reconciledTabDotAcks)
                                    acknowledgedTabDots.value = reconciledTabDotAcks
                                }
                            }

                            val updateViewModel: UpdateViewModel = viewModel(
                                key = "update:$username",
                                factory = updateFactory,
                            )
                            val updateState by
                                updateViewModel.state.collectAsStateWithLifecycle()

                            val sitesDetailOpen = sitesState.selectedSite != null ||
                                sitesState.selectedAssignmentUrl != null
                            var sitesChromeHidden by remember(username) {
                                mutableStateOf(sitesDetailOpen)
                            }
                            LaunchedEffect(sitesDetailOpen) {
                                if (!sitesDetailOpen) sitesChromeHidden = false
                            }

                            BlinkApp(
                                profile = homeState.profile ?: settingsState.profile,
                                photo = homeState.photo ?: settingsState.photo,
                                username = username,
                                semesterLabel = homeState.attendance?.semesterLabel,
                                onLogout = authViewModel::logout,
                                onSecureContentChanged = setSecureContent,
                                homeContent = { onOpenProfile, onSelectTab ->
                                    HomeScreen(
                                        state = homeState,
                                        onRefresh = {
                                            homeViewModel.refresh()
                                            updateViewModel.check()
                                        },
                                        onOpenProfile = onOpenProfile,
                                        onOpenAttendance = {
                                            onSelectTab(BlinkTab.Attendance)
                                        },
                                        onOpenAssignment = { detailUrl ->
                                            sitesViewModel.openAssignment(detailUrl)
                                            onSelectTab(BlinkTab.Sites)
                                        },
                                        onOpenGrades = {
                                            marksViewModel.selectSection(MarksSection.GRADES)
                                            onSelectTab(BlinkTab.Marks)
                                        },
                                        onOpenMarks = {
                                            marksViewModel.selectSection(MarksSection.MARKS)
                                            onSelectTab(BlinkTab.Marks)
                                        },
                                        onOpenSites = {
                                            onSelectTab(BlinkTab.Sites)
                                        },
                                        onMarkSeen = homeViewModel::markSeen,
                                        updateState = updateState,
                                        onDownloadUpdate = updateViewModel::downloadUpdate,
                                        onInstallUpdate =
                                            updateViewModel::installDownloadedUpdate,
                                    )
                                },
                                attendanceContent = {
                                    AttendanceScreen(
                                        state = attendanceState,
                                        onSelectSemester = attendanceViewModel::selectSemester,
                                        onRefresh = attendanceViewModel::refresh,
                                    )
                                },
                                marksContent = {
                                    MarksScreen(
                                        state = marksState,
                                        onSelectSemester = marksViewModel::selectSemester,
                                        onSelectSection = marksViewModel::selectSection,
                                        onRefresh = marksViewModel::refresh,
                                        creditOverrides = creditOverrides,
                                        onOpenCredits = {
                                            creditsOpen = true
                                        },
                                    )
                                },
                                sitesContent = {
                                    SitesScreen(
                                        state = sitesState,
                                        actions = sitesActions,
                                        currentSemesterLabel = homeState.attendance?.semesterLabel
                                            ?: attendanceState.semesters.lastOrNull()?.label,
                                    )
                                },
                                tabDots = tabDots,
                                onTabShown = { tab ->
                                    // Sites stays dotted until its incomplete
                                    // assignment dots clear, so only Attendance
                                    // and Marks are acknowledged by viewing.
                                    if (tab != BlinkTab.Sites) {
                                        val signal = tabDotSignals[tab]
                                        if (signal != null &&
                                            acknowledgedTabDots.value[tab] != signal
                                        ) {
                                            tabDotAckStore.acknowledge(username, tab, signal)
                                            acknowledgedTabDots.value =
                                                acknowledgedTabDots.value + (tab to signal)
                                        }
                                    }
                                },
                                detailChromeHidden = sitesChromeHidden || creditsChromeHidden,
                                detailForwardMotion = detailForwardMotion,
                                overlayContent = {
                                    val branch = (homeState.profile ?: settingsState.profile)
                                        ?.programBranch.orEmpty()
                                    val creditsReport = marksState.grades.report
                                    if (creditsPageOpen && creditsReport != null) {
                                        CourseCreditsLayer(
                                            report = creditsReport,
                                            overrides = creditOverrides,
                                            programBranch = branch,
                                            onOverrideChange = { code, credits ->
                                                val semesterId = creditsReport.semesterId
                                                creditOverrideStore.setOverride(
                                                    accountKey = username,
                                                    semesterId = semesterId,
                                                    code = code,
                                                    credits = credits,
                                                )
                                                creditOverrides = creditOverrideStore
                                                    .getOverrides(username, semesterId)
                                            },
                                            onResetOverrides = {
                                                val semesterId = creditsReport.semesterId
                                                creditOverrideStore.clearOverrides(
                                                    username,
                                                    semesterId,
                                                )
                                                creditOverrides = emptyMap()
                                            },
                                            forwardMotion = detailForwardMotion,
                                            onOpenFinished = {
                                                creditsChromeHidden = true
                                                detailForwardMotion.reset()
                                            },
                                            onExitStarted = {
                                                creditsChromeHidden = false
                                                detailForwardMotion.reset()
                                            },
                                            onClose = {
                                                creditsOpen = false
                                                creditsChromeHidden = false
                                                detailForwardMotion.reset()
                                            },
                                        )
                                    }
                                    if (sitesDetailOpen) {
                                        SitesDetailOverlay(
                                            state = sitesState,
                                            actions = sitesActions,
                                            currentSemesterLabel = homeState.attendance
                                                ?.semesterLabel
                                                ?: attendanceState.semesters.lastOrNull()?.label,
                                            forwardMotion = detailForwardMotion,
                                            onOpenFinished = {
                                                sitesChromeHidden = true
                                                detailForwardMotion.reset()
                                            },
                                            onDetailExitStarted = {
                                                sitesChromeHidden = false
                                                detailForwardMotion.reset()
                                            },
                                        )
                                    }
                                },
                                settingsContent = { onBack, onOpenProfile ->
                                    SettingsScreen(
                                        username = username,
                                        state = settingsState,
                                        semesterLabel = homeState.attendance?.semesterLabel
                                            ?: attendanceState.semesters.lastOrNull()?.label,
                                        onBack = onBack,
                                        onOpenProfile = onOpenProfile,
                                        onLogout = authViewModel::logout,
                                        onDisableAutoLogin = settingsViewModel::disableAutoLogin,
                                        onEnableAutoLogin = settingsViewModel::enableAutoLogin,
                                        onClearAutoLoginError =
                                            settingsViewModel::clearAutoLoginError,
                                        onClearCache = settingsViewModel::clearCache,
                                        onPhotoNeeded = settingsViewModel::ensurePhoto,
                                        onSelectDownloadFolder = settingsViewModel::selectDownloadFolder,
                                        onUseDefaultDownloadFolder =
                                            settingsViewModel::useDefaultDownloadFolder,
                                        updateState = updateState,
                                        onCheckUpdate = updateViewModel::check,
                                        onDownloadUpdate = updateViewModel::downloadUpdate,
                                        onInstallUpdate =
                                            updateViewModel::installDownloadedUpdate,
                                    )
                                },
                            )
                        }
                    },
                )

                if (showSplash) {
                    CenterOutRevealSplash(
                        modifier = Modifier.fillMaxSize(),
                        onDismissed = { showSplash = false },
                    )
                }
                }
            }
        }
    }
}
