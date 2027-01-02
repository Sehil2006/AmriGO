import { Component, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { AppShell } from './components/AppShell'
import { Toast } from './components/ui'
import {
  validateSession,
  login,
  fetchProfile,
  fetchAttendanceSemesters,
  fetchAttendanceReport,
  fetchMarksSemesters,
  fetchMarksReport,
  fetchGradesReport,
  fetchSitesTerms,
  fetchSiteTools,
  fetchResourceDirectory,
  fetchAssignments,
  fetchAssignmentDetail,
  clearCookies,
  getStoredCookies,
  getApiCacheUser,
  setApiCacheUser,
} from './lib/api'
import { SessionSplash, default as LoginScreen } from './screens/LoginScreen'
import HomeScreen from './screens/HomeScreen'
import AttendanceScreen from './screens/AttendanceScreen'
import MarksScreen from './screens/MarksScreen'
import CourseCreditsScreen from './screens/CourseCreditsScreen'
import SitesScreen from './screens/SitesScreen'
import SettingsScreen from './screens/SettingsScreen'

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

class ScreenErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { error: null }
  }
  static getDerivedStateFromError(error) {
    return { error }
  }
  componentDidCatch(error) {
    console.error('[AmriGO] Screen error:', error)
  }
  componentDidUpdate(prevProps) {
    if (prevProps.resetKey !== this.props.resetKey && this.state.error) {
      this.setState({ error: null })
    }
  }
  render() {
    if (this.state.error) {
      return (
        <div className="card mx-auto mt-8 max-w-md p-6 text-center">
          <h2 className="font-display text-[20px] font-bold text-ink">Something went wrong</h2>
          <p className="mt-2 text-[13px] text-ink-variant">{this.state.error.message || 'Unable to render this screen.'}</p>
          <button
            type="button"
            className="btn-primary mt-5"
            onClick={() => this.setState({ error: null })}
          >
            Try again
          </button>
        </div>
      )
    }
    return this.props.children
  }
}

export default function App() {
  const initialCookies = getStoredCookies()
  const initialUser = getApiCacheUser()
  const [checking, setChecking] = useState(false)
  const [session, setSession] = useState(() => (initialCookies ? { username: initialUser || 'student' } : null))
  const [profile, setProfile] = useState(null)
  const [autoLogin, setAutoLogin] = useState(false)
  const [overrides, setOverrides] = useState({})
  // overrides persist via localStorage in CourseCreditsScreen
  const [submissions, setSubmissions] = useState({})
  const [seen, setSeen] = useState({})
  const [tab, setTab] = useState('home')
  const [previousTab, setPreviousTab] = useState('home')
  const [creditsOpen, setCreditsOpen] = useState(false)
  const [creditsSemesterId, setCreditsSemesterId] = useState('sem2')
  const [semesterLabel, setSemesterLabel] = useState('')
  const [profileOpen, setProfileOpen] = useState(false)
  const [marksIntent, setMarksIntent] = useState(null)
  const [sitesIntent, setSitesIntent] = useState(null)
  const [toast, setToast] = useState(null)
  const toastTimer = useRef(null)

  /* Startup: validate saved session in the background without blocking cached UI (0ms cold open). */
  useEffect(() => {
    const storedCookies = getStoredCookies()
    if (!storedCookies) return
    let mounted = true
    const controller = new AbortController()
    const timeoutId = setTimeout(() => controller.abort(), 8000)

    validateSession({ signal: controller.signal })
      .then((res) => {
        if (!mounted) return
        if (res.ok && res.data?.valid === false) {
          // Portal explicitly expired the session — clear stale cookies and return to sign-in.
          clearCookies()
          setSession(null)
          setProfile(null)
        } else if (res.ok && res.data?.valid) {
          const savedUser = res.data.username || getApiCacheUser() || 'student'
          setApiCacheUser(savedUser)
          setSession((prev) => prev || { username: savedUser })
          setAutoLogin(true)
        }
      })
      .catch((err) => {
        // Transient network error / timeout: keep cached session visible instead of kicking out.
        console.warn('[AmriGO] Background session check failed:', err.message)
      })
      .finally(() => {
        clearTimeout(timeoutId)
      })

    return () => {
      mounted = false
      clearTimeout(timeoutId)
      controller.abort()
    }
  }, [])

  /* Keep relative timestamps fresh */
  useEffect(() => {
    const timer = setInterval(() => {}, 30000)
    return () => clearInterval(timer)
  }, [])

  /* Scroll to top when switching tabs / layers */
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'auto' })
  }, [tab, creditsOpen])

  const addToast = useCallback((message, tone = 'accent') => {
    if (toastTimer.current) clearTimeout(toastTimer.current)
    setToast({ message, tone, id: Date.now() })
    toastTimer.current = setTimeout(() => setToast(null), 3600)
  }, [])

  useEffect(
    () => () => {
      if (toastTimer.current) clearTimeout(toastTimer.current)
    },
    []
  )

  /* ------------------------------------------------------------------ */
  /* Auth                                                               */
  /* ------------------------------------------------------------------ */

  const handleLogin = useCallback(
    async (username, password, remember) => {
      await wait(300)
      const res = await login(username, password, remember)
      if (!res.ok) {
        const err = new Error(res.data.message || 'Login failed')
        err.type = res.data.error || 'UNKNOWN'
        err.status = res.status
        err.message = res.data.message || 'Login failed'
        throw err
      }
      const loggedInUser = res.data.username || username
      setApiCacheUser(loggedInUser)
      setSession({ username: loggedInUser })
      setAutoLogin(remember === true)
      setTab('home')
      setProfileOpen(false)
      // Profile loads automatically alongside HomeScreen's attendance report (saves a duplicate AUMS round-trip).
    },
    []
  )

  const handleLogout = useCallback(() => {
    clearCookies()
    setSession(null)
    setAutoLogin(false)
    setProfile(null)
    setOverrides({})
    setSubmissions({})
    setSeen({})
    setTab('home')
    setCreditsOpen(false)
    setProfileOpen(false)
    setMarksIntent(null)
    setSitesIntent(null)
  }, [])

  const handleEnableAutoLogin = useCallback(
    async (password) => {
      await wait(520)
      if (!password || !password.trim()) return false
      const res = await login(session?.username || '', password, true)
      if (!res.ok) return false
      setAutoLogin(true)
      addToast('Auto-login enabled on this browser.')
      return true
    },
    [session, addToast]
  )

  const handleDisableAutoLogin = useCallback(() => {
    setAutoLogin(false)
    clearCookies()
    addToast('Auto-login turned off.')
  }, [addToast])

  const handleClearCache = useCallback(async () => {
    await wait(650)
    setOverrides({})
    setSubmissions({})
    setSeen({})
    addToast('Cache cleared. Data refreshes from the portal on next sync.')
  }, [addToast])

  /* ------------------------------------------------------------------ */
  /* Credits, submissions, feed                                         */
  /* ------------------------------------------------------------------ */

  const handleOverrideChange = useCallback((code, credits) => {
    setOverrides((prev) => {
      const next = { ...prev }
      if (credits == null) delete next[code]
      else next[code] = credits
      return next
    })
  }, [])

  const handleResetOverrides = useCallback(() => {
    setOverrides({})
    addToast('Course credits reset to curriculum values.')
  }, [addToast])

  const handleSaveSubmission = useCallback((assignmentId, patch) => {
    setSubmissions((prev) => {
      const merged = {
        ...(prev[assignmentId] || {}),
        ...patch,
        updatedAt: Date.now(),
      }
      if (patch.kind === 'draft') merged.submittedAt = null
      const next = { ...prev, [assignmentId]: merged }
      return next
    })
  }, [])

  const handleMarkSeen = useCallback((keys) => {
    if (!keys?.length) return
    setSeen((prev) => {
      let changed = false
      const next = { ...prev }
      const ts = Date.now()
      keys.forEach((key) => {
        if (!(key in next)) {
          next[key] = ts
          changed = true
        }
      })
      if (!changed) return prev
      return next
    })
  }, [])

  /* ------------------------------------------------------------------ */
  /* Navigation                                                         */
  /* ------------------------------------------------------------------ */

  const selectTab = useCallback((nextTab) => {
    setTab((current) => {
      if (nextTab === 'settings') return current
      setPreviousTab(nextTab)
      return nextTab
    })
    setCreditsOpen(false)
    setProfileOpen(false)
  }, [])

  const openSettings = useCallback(() => {
    setTab((current) => {
      if (current !== 'settings') setPreviousTab(current)
      return 'settings'
    })
    setProfileOpen(false)
    setCreditsOpen(false)
  }, [])

  const closeSettings = useCallback(() => {
    setTab(previousTab || 'home')
  }, [previousTab])

  const openAttendance = useCallback(() => selectTab('attendance'), [selectTab])

  const openMarks = useCallback(() => {
    setMarksIntent({ section: 'marks', nonce: Date.now() })
    selectTab('marks')
  }, [selectTab])

  const openGrades = useCallback(() => {
    setMarksIntent({ section: 'grades', nonce: Date.now() })
    selectTab('marks')
  }, [selectTab])

  const openSitesList = useCallback(() => {
    setSitesIntent({ view: 'list', nonce: Date.now() })
    selectTab('sites')
  }, [selectTab])

  const openAssignment = useCallback(
    (assignmentId) => {
      setSitesIntent({ assignmentId, nonce: Date.now() })
      selectTab('sites')
    },
    [selectTab]
  )

  const openCredits = useCallback(
    (semesterId) => {
      setCreditsSemesterId(semesterId || 'sem2')
      setCreditsOpen(true)
    },
    []
  )

  /* ------------------------------------------------------------------ */
  /* Render                                                             */
  /* ------------------------------------------------------------------ */

  if (checking) {
    return (
      <>
        <SessionSplash />
        <Toast toast={toast} />
      </>
    )
  }

  if (!session) {
    return (
      <>
        <LoginScreen onLogin={handleLogin} />
        <Toast toast={toast} />
      </>
    )
  }

  const profileDisplay = {
    name: profile?.name || session.username,
    rollNumber: profile?.rollNumber,
    programBranch: profile?.programBranch,
    photo: null,
  }

  if (creditsOpen) {
    return (
      <>
        <CourseCreditsScreen
          report={null}
          overrides={overrides}
          programBranch={profileDisplay.programBranch}
          onOverrideChange={handleOverrideChange}
          onResetOverrides={handleResetOverrides}
          onBack={() => setCreditsOpen(false)}
          onDone={() => setCreditsOpen(false)}
          semesterId={creditsSemesterId}
          fetchGradesReport={fetchGradesReport}
        />
        <Toast toast={toast} />
      </>
    )
  }

  if (tab === 'settings') {
    return (
      <>
        <SettingsScreen
          profile={profileDisplay}
          username={session.username}
          autoLogin={autoLogin}
          onBack={closeSettings}
          onEnableAutoLogin={handleEnableAutoLogin}
          onDisableAutoLogin={handleDisableAutoLogin}
          onLogout={handleLogout}
          onClearCache={handleClearCache}
          addToast={addToast}
          fetchProfile={fetchProfile}
        />
        <Toast toast={toast} />
      </>
    )
  }

  return (
    <>
      <AppShell
        tab={tab}
        onTabChange={selectTab}
        profile={profileDisplay}
        username={session.username}
        semesterLabel={semesterLabel || 'Student'}
        profileOpen={profileOpen}
        onOpenProfile={() => setProfileOpen(true)}
        onCloseProfile={() => setProfileOpen(false)}
        onOpenSettings={openSettings}
        onLogout={handleLogout}
      >
        <ScreenErrorBoundary resetKey={tab}>
        {tab === 'home' ? (
          <HomeScreen
            onProfileLoaded={setProfile}
            onSemesterLoaded={setSemesterLabel}
            fetchProfile={fetchProfile}
            fetchAttendanceSemesters={fetchAttendanceSemesters}
            fetchAttendanceReport={fetchAttendanceReport}
            fetchMarksSemesters={fetchMarksSemesters}
            fetchMarksReport={fetchMarksReport}
            fetchGradesReport={fetchGradesReport}
            fetchSitesTerms={fetchSitesTerms}
            onOpenAttendance={openAttendance}
            onOpenMarks={openMarks}
            onOpenGrades={openGrades}
            onOpenSites={openSitesList}
            onOpenAssignment={openAssignment}
            onMarkSeen={handleMarkSeen}
            submissions={submissions}
            onSaveSubmission={handleSaveSubmission}
          />
        ) : null}

        {tab === 'attendance' ? (
          <AttendanceScreen
            onProfileLoaded={setProfile}
            onSemesterLoaded={setSemesterLabel}
            fetchAttendanceSemesters={fetchAttendanceSemesters}
            fetchAttendanceReport={fetchAttendanceReport}
          />
        ) : null}

        {tab === 'marks' ? (
          <MarksScreen
            fetchMarksSemesters={fetchMarksSemesters}
            fetchMarksReport={fetchMarksReport}
            fetchGradesReport={fetchGradesReport}
            intent={marksIntent}
            overrides={overrides}
            onOpenCredits={openCredits}
          />
        ) : null}

        {tab === 'sites' ? (
          <SitesScreen
            profile={profileDisplay}
            username={session.username}
            semesterLabel={semesterLabel}
            fetchSitesTerms={fetchSitesTerms}
            fetchSiteTools={fetchSiteTools}
            fetchResourceDirectory={fetchResourceDirectory}
            fetchAssignments={fetchAssignments}
            fetchAssignmentDetail={fetchAssignmentDetail}
            onSaveSubmission={async (id, patch) => {
              handleSaveSubmission(id, patch)
              addToast(patch.kind === 'submitted' ? 'Assignment submitted.' : 'Draft saved.')
            }}
            submissions={submissions}
            intent={sitesIntent}
            addToast={addToast}
            downloadFileUrl={(url) => `${window.location.origin}/api/sites-download?url=${encodeURIComponent(url)}`}
          />
        ) : null}
        </ScreenErrorBoundary>
      </AppShell>
      <Toast toast={toast} />
    </>
  )
}
