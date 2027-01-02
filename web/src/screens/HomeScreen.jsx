import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import {
  AttendanceIcon,
  CalendarIcon,
  CheckCircleIcon,
  ChevronRightIcon,
  ClipboardCheckIcon,
  ClockIcon,
  MarksIcon,
  StarIcon,
  WarningIcon,
} from '../components/Icons'
import {
  AttendanceRing,
  Emblem,
  EmptyState,
  Skeleton,
  cx,
} from '../components/ui'
import {
  elapsedLabel,
  formatBranch,
  formatClassCount,
  fmtPercent,
  greetingFor,
  updatedLabel,
} from '../lib/format'
import {
  classesCanMiss,
  classesNeededToRecover,
  formatPercentageValue,
  roundPercentage,
  severityFor,
  sortCoursesByRisk,
  orderSiteTerms,
  parseSemesterNumber,
  siteTermLabels,
  weightedOverallPercentage,
} from '../lib/format'
import { weightedSgpa } from '../lib/credits'
import { cachePaths, readCachedResponse } from '../lib/api'

const SEVERITY = {
  SAFE: { color: '#A6CAD3', label: 'Excellent', message: "You're well above the 75% mark. Keep up the great momentum!", Icon: CheckCircleIcon },
  CAREFUL: { color: '#E8C476', label: 'Careful', message: "You're close to the 75% limit. Attend the next classes to stay safe.", Icon: WarningIcon },
  DANGER: { color: '#F28B82', label: 'At risk', message: "You're below the 75% mark. Attend upcoming classes to recover.", Icon: WarningIcon },
}

function Hero({ profile, semesterLabel, availableSemesters = [], selectedSemesterId, onSelectSemester, now }) {
  const name = profile?.name || 'Student'
  const branch = formatBranch(profile?.programBranch)
  const greeting = greetingFor(now)
  const showSwitcher = availableSemesters.length > 1
  return (
    <section aria-label="Student summary">
      <p className="text-[13px] text-ink-variant">{greeting}</p>
      <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.08] tracking-[-0.035em] text-ink sm:text-[36px]">
        {name}
      </h1>
      {profile?.rollNumber ? (
        <p className="mt-1.5 font-mono text-[12px] tracking-wide text-ink-variant">
          {profile.rollNumber}
        </p>
      ) : null}
      <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-2">
        {branch ? <span className="text-[13px] text-ink-variant">{branch}</span> : null}
        {showSwitcher ? (
          <div className="relative inline-flex items-center">
            <select
              aria-label="Select semester"
              value={selectedSemesterId || ''}
              onChange={(e) => onSelectSemester?.(e.target.value)}
              className="appearance-none rounded-full border border-accent/35 bg-accent/15 py-1 pl-3 pr-7 text-[11.5px] font-bold leading-none text-accent transition hover:border-accent/60 focus:border-accent focus:outline-none"
            >
              {availableSemesters.map((s) => (
                <option key={s.id} value={s.id} className="bg-panel text-ink">
                  {s.label}
                </option>
              ))}
            </select>
            <ChevronRightIcon
              size={12}
              className="pointer-events-none absolute right-2 rotate-90 text-accent"
            />
          </div>
        ) : semesterLabel ? (
          <span className="rounded-full border border-accent/30 bg-accent/15 px-2.5 py-1 text-[11.5px] font-bold leading-none text-accent">
            {semesterLabel}
          </span>
        ) : null}
      </div>
    </section>
  )
}

function StatTile({ label, value, caption, onClick }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="card-interactive min-h-[112px] w-full px-4 py-4 text-left"
    >
      <p className="text-[12.5px] font-medium text-ink-variant">{label}</p>
      <p className="mt-2 font-display text-[28px] font-bold leading-none tracking-[-0.03em] text-ink">
        {value}
      </p>
      <p className="mt-2 truncate text-[11.5px] text-ink-variant">{caption || '\u00A0'}</p>
    </button>
  )
}

function AssignmentGlyph({ accent }) {
  return (
    <span
      aria-hidden="true"
      className="relative hidden h-[72px] w-[80px] shrink-0 items-center justify-center sm:flex"
    >
      <span
        className="absolute right-1 top-2 h-12 w-12 rounded-2xl border"
        style={{ borderColor: `${accent}33`, backgroundColor: `${accent}0d`, transform: 'rotate(8deg)' }}
      />
      <span
        className="absolute left-3 top-1 h-[58px] w-[48px] rounded-[14px] border bg-panel"
        style={{ borderColor: `${accent}45` }}
      >
        <span className="mx-auto mt-2.5 block h-1.5 w-5 rounded-full" style={{ backgroundColor: `${accent}66` }} />
        <span className="mx-auto mt-2 block h-1 w-7 rounded-full bg-line" />
        <span className="mx-auto mt-1.5 block h-1 w-6 rounded-full bg-line" />
        <span
          className="absolute -bottom-2 -right-2 inline-flex h-7 w-7 items-center justify-center rounded-full border-2 border-panel"
          style={{ backgroundColor: accent, color: '#0C171C' }}
        >
          <CheckCircleIcon size={15} />
        </span>
      </span>
    </span>
  )
}

function OpenAssignmentsTile({ pending, onClick }) {
  const accent = pending <= 2 ? '#A6CAD3' : pending <= 5 ? '#E8C476' : '#F28B82'
  return (
    <button
      type="button"
      onClick={onClick}
      className="card-interactive col-span-2 w-full px-4 py-4 text-left"
      aria-label={
        pending > 0
          ? `Open assignments: ${pending} pending ${pending === 1 ? 'task' : 'tasks'}. View assignments`
          : 'Open assignments: all caught up'
      }
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <div className="flex items-center gap-2.5">
            <ClipboardCheckIcon size={21} style={{ color: accent }} />
            <span className="truncate text-[15px] font-bold text-ink">Open assignments</span>
          </div>
          {pending > 0 ? (
            <div className="mt-2.5 flex flex-wrap items-center gap-2.5">
              <span className="font-display text-[32px] font-bold leading-none tracking-[-0.03em] text-ink">
                {pending}
              </span>
              <span
                className="rounded-full border px-2.5 py-1 text-[11px] font-bold leading-none"
                style={{ color: accent, borderColor: `${accent}55`, backgroundColor: `${accent}1f` }}
              >
                {pending === 1 ? 'Pending task' : 'Pending tasks'}
              </span>
            </div>
          ) : (
            <>
              <p className="mt-3 font-display text-[21px] font-bold leading-tight tracking-[-0.02em] text-ink">
                You&apos;re all caught up!
              </p>
              <p className="mt-1 text-[12.5px] text-ink-variant">No pending assignments at the moment.</p>
            </>
          )}
        </div>
        <AssignmentGlyph accent={accent} />
      </div>

      <div className="mt-3 h-px w-full bg-line-subtle" />

      <div className="mt-2.5 flex items-center gap-2">
        {pending > 0 ? (
          <>
            <ClockIcon size={15} className="shrink-0 text-ink-variant" />
            <span className="min-w-0 flex-1 truncate text-[12.5px] text-ink-variant">
              {pending === 1 ? '1 task to finish' : `${pending} tasks to finish`}
            </span>
            <span className="text-[12px] font-bold" style={{ color: accent }}>
              View assignments
            </span>
            <ChevronRightIcon size={16} style={{ color: accent }} />
          </>
        ) : (
          <span
            className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[11px] font-bold"
            style={{ color: accent, borderColor: `${accent}55`, backgroundColor: `${accent}1f` }}
          >
            <CheckCircleIcon size={13} />
            All clear
          </span>
        )}
      </div>
    </button>
  )
}

function OverviewGrid({ overview, attendance, onOpenAttendance, onOpenSites }) {
  const attendedValue =
    attendance?.attendedClasses != null && attendance?.heldClasses != null
      ? `${formatClassCount(attendance.attendedClasses)}/${formatClassCount(attendance.heldClasses)}`
      : '—'
  const attendedCaption = attendance?.absentClasses != null ? `${formatClassCount(attendance.absentClasses)} absent` : null
  const pending = overview?.pendingAssignments ?? 0
  return (
    <div className="grid grid-cols-2 gap-3">
      <StatTile
        label="Courses"
        value={overview?.courseCount > 0 ? String(overview.courseCount) : '—'}
        caption={
          overview?.atRiskCount > 0
            ? `${overview.atRiskCount} need${overview.atRiskCount === 1 ? 's' : ''} attention`
            : overview?.courseCount > 0
              ? 'Current semester'
              : null
        }
        onClick={onOpenAttendance}
      />
      <StatTile
        label="Classes attended"
        value={attendedValue}
        caption={attendedCaption}
        onClick={onOpenAttendance}
      />
      <OpenAssignmentsTile pending={pending} onClick={onOpenSites} />
    </div>
  )
}

function AttendanceCard({ summary, onOpen, now }) {
  if (!summary) return null
  const sev = SEVERITY[summary.severity] || SEVERITY.SAFE
  const pct = summary.overallPercentage ?? 0
  const stats = []
  if (summary.heldClasses != null && summary.attendedClasses != null) {
    stats.push(`${formatClassCount(summary.attendedClasses)} of ${formatClassCount(summary.heldClasses)} classes`)
  }
  if (summary.absentClasses != null) {
    stats.push(`${formatClassCount(summary.absentClasses)} absent`)
  }
  const warningText = summary.severity === 'DANGER'
    ? `${summary.lowCourses?.length || 0} course${summary.lowCourses?.length === 1 ? '' : 's'} below 75%`
    : summary.severity === 'CAREFUL'
      ? `${summary.closeCourses?.length || 0} course${summary.closeCourses?.length === 1 ? '' : 's'} close to the 75% limit`
      : 'Every course is comfortably above the 75% minimum.'
  const missLabel =
    summary.classesCanMiss == null
      ? null
      : summary.classesCanMiss === 0
        ? "Can't miss any"
        : summary.classesCanMiss === 1
          ? 'Can miss 1 class'
          : `Can miss ${summary.classesCanMiss} classes`

  return (
    <button
      type="button"
      onClick={onOpen}
      aria-label={`Overall attendance ${fmtPercent(pct)}. ${sev.label}. ${sev.message} Open attendance.`}
      className="card-interactive block w-full px-4 py-4 text-left"
    >
      <div className="flex items-center justify-between gap-3">
        <span className="text-[15px] font-bold text-ink">Overall Attendance</span>
        <ChevronRightIcon size={18} className="text-muted" />
      </div>

      <div className="mt-3 flex items-center gap-4">
        <AttendanceRing value={pct} size={132} stroke={10} color={sev.color}>
          <span className="font-display text-[24px] font-bold leading-none tracking-[-0.03em]" style={{ color: sev.color }}>
            {Math.round(pct)}%
          </span>
          <span className="mt-1 text-[10px] text-ink-variant">75% min</span>
        </AttendanceRing>

        <div className="hidden h-[84px] w-px shrink-0 bg-line-subtle sm:block" />

        <div className="min-w-0 flex-1 space-y-2">
          <span
            className="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[11px] font-bold leading-none"
            style={{ color: sev.color, borderColor: `${sev.color}55`, backgroundColor: `${sev.color}1a` }}
          >
            <sev.Icon size={13} />
            {sev.label}
          </span>
          <span className="block text-[12.5px] leading-relaxed text-ink-variant">{sev.message}</span>
        </div>
      </div>

      {summary.severity !== 'SAFE' ? (
        <div
          className="mt-3.5 flex items-center gap-2 rounded-2xl border px-2.5 py-2"
          style={{ borderColor: `${sev.color}40`, backgroundColor: `${sev.color}14` }}
        >
          <WarningIcon size={15} style={{ color: sev.color }} className="shrink-0" />
          <span className="min-w-0 flex-1 text-[11.5px] font-medium leading-snug" style={{ color: sev.color }}>
            {warningText}
          </span>
        </div>
      ) : null}

      <div className="mt-3 flex items-center justify-between gap-3">
        <span className="min-w-0 truncate text-[11.5px] text-ink-variant">{stats.join(' · ')}</span>
        {missLabel ? (
          <span className="shrink-0 text-[11.5px] font-bold" style={{ color: sev.color }}>
            {missLabel}
          </span>
        ) : null}
      </div>
      <div className="mt-1.5 text-[11px] text-muted">{updatedLabel(now, summary.fetchedAt)}</div>
    </button>
  )
}

function UpdatesHeader({ now }) {
  return (
    <div className="flex items-baseline justify-between gap-3 pt-1">
      <h2 className="text-[17px] font-bold text-ink">Latest updates</h2>
      <span className="text-[11.5px] text-ink-variant">{updatedLabel(now, Date.now())}</span>
    </div>
  )
}

function statusClass(item) {
  if (item.status === 'SUBMITTED') return 'text-accent'
  if (item.status === 'DRAFT') return 'text-warning'
  if (item.status === 'PENDING') {
    return item.statusLabel?.startsWith('OVERDUE') ? 'text-danger' : 'text-secondary'
  }
  return 'text-ink-variant'
}

function NewBadge() {
  return (
    <span className="inline-flex items-center gap-1.5">
      <span className="h-2 w-2 rounded-full bg-accent" aria-hidden="true" />
      <span className="eyebrow text-accent">NEW</span>
    </span>
  )
}

function AssignmentFeedCard({ item, now, onClick }) {
  const overdue = item.statusLabel?.startsWith('OVERDUE')
  return (
    <button
      type="button"
      onClick={onClick}
      className="card-interactive w-full px-4 py-3.5 text-left"
    >
      <div className="flex items-start gap-3">
        <span
          className={cx(
            'mt-0.5 inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] border bg-surface',
            overdue ? 'border-danger/35 text-danger' : 'border-line-subtle text-accent',
          )}
        >
          <MarksIcon size={19} />
        </span>
        <span className="min-w-0 flex-1">
          <span className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <span className="text-[11.5px] font-bold tracking-wide text-ink-variant">
              {item.courseCode}
            </span>
            <span className={cx('text-[11.5px] font-bold', statusClass(item))}>{item.statusLabel}</span>
            {item.isNew ? <NewBadge /> : null}
          </span>
          <span className="mt-1 block text-[14.5px] font-bold leading-snug text-ink">
            {item.title}
          </span>
          {item.timeLabel ? (
            <span className="mt-1.5 block text-[11.5px] text-ink-variant">
              {elapsedLabel(now, item.eventAt)}
            </span>
          ) : null}
        </span>
        <ChevronRightIcon size={18} className="mt-2 shrink-0 text-muted" />
      </div>
    </button>
  )
}

function PublishedFeedCard({ item, now, onClick }) {
  const isGrades = item.kind === 'grades'
  const Icon = isGrades ? StarIcon : CalendarIcon
  return (
    <button type="button" onClick={onClick} className="card-interactive w-full px-4 py-3.5 text-left">
      <div className="flex items-center gap-3.5">
        <span className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-[14px] border border-line-subtle bg-surface text-accent">
          <Icon size={19} />
        </span>
        <span className="min-w-0 flex-1">
          <span className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <span className="eyebrow text-accent">{item.eyebrow}</span>
            {item.semesterLabel ? (
              <span className="rounded-full border border-secondary/25 bg-secondary/15 px-2 py-0.5 text-[10px] font-bold leading-tight text-secondary">
                {item.semesterLabel}
              </span>
            ) : null}
            {item.isNew ? <NewBadge /> : null}
          </span>
          <span className="mt-1 block text-[14.5px] font-bold leading-snug text-ink">
            {item.courseCodes.join(' · ')}
          </span>
          <span className="mt-0.5 block text-[11.5px] text-ink-variant">
            {item.courseCount} {item.courseCount === 1 ? 'course' : 'courses'} ·{' '}
            {elapsedLabel(now, item.eventAt)}
          </span>
        </span>
        <ChevronRightIcon size={18} className="shrink-0 text-muted" />
      </div>
    </button>
  )
}

function GroupLabel({ children }) {
  return <h3 className="px-0.5 pt-1 text-[14px] font-bold text-ink">{children}</h3>
}

function HomeSkeleton() {
  return (
    <div className="space-y-4" aria-label="Loading home">
      <Skeleton className="h-9 w-56" />
      <div className="grid grid-cols-2 gap-3">
        <Skeleton className="h-[112px]" />
        <Skeleton className="h-[112px]" />
        <Skeleton className="col-span-2 h-[128px]" />
      </div>
      <Skeleton className="h-[232px]" />
    </div>
  )
}

export default function HomeScreen({
  fetchProfile,
  fetchAttendanceSemesters,
  fetchAttendanceReport,
  fetchMarksSemesters,
  fetchMarksReport,
  fetchGradesReport,
  fetchSitesTerms,
  onOpenAttendance,
  onOpenMarks,
  onOpenGrades,
  onOpenSites,
  onOpenAssignment,
  onMarkSeen,
  submissions,
  onSaveSubmission,
  onProfileLoaded,
  onSemesterLoaded,
}) {
  const [now, setNow] = useState(Date.now())
  /** Compute active semesters (only ones the student has actually reached/has data for), sorted oldest->newest. */
  const resolveActiveSemesters = useCallback((aSems, sTerms, prof, extraNums = []) => {
    if (!aSems.length) return { active: [], latest: null }
    const nums = new Set(extraNums)
    const tLabels = siteTermLabels(sTerms, {
      rollNumber: prof?.rollNumber,
      programBranch: prof?.programBranch,
    })
    for (const term of sTerms) {
      const n = parseSemesterNumber(tLabels[term.title])
      if (n != null) nums.add(n)
    }
    // Fall back to cached attendance/marks semester numbers if Sites hasn't returned yet.
    if (nums.size === 0) {
      for (const s of aSems) {
        const cached = readCachedResponse(cachePaths.attendanceReport(s.id, s.label))?.data
        if (cached?.courses?.length > 0) {
          const n = parseSemesterNumber(s.label)
          if (n != null) nums.add(n)
        }
      }
    }
    let active = nums.size > 0
      ? aSems.filter((s) => nums.has(parseSemesterNumber(s.label)))
      : aSems.slice(0, 1)
    if (active.length === 0) active = aSems.slice(0, 1)
    // Sort chronologically (Semester 1, Semester 2, ...) so latest is last.
    active = [...active].sort(
      (a, b) => (parseSemesterNumber(a.label) ?? 99) - (parseSemesterNumber(b.label) ?? 99)
    )
    return { active, latest: active[active.length - 1] || null }
  }, [])

  const initialHome = useMemo(() => {
    const aSemData = readCachedResponse(cachePaths.attendanceSemesters())?.data
    const aSems = aSemData?.semesters || []
    const sTerms = orderSiteTerms(readCachedResponse(cachePaths.sitesTerms())?.data?.terms || [])
    const cachedProf = aSems.reduce((acc, s) => {
      if (acc) return acc
      return readCachedResponse(cachePaths.attendanceReport(s.id, s.label))?.data?.profile || null
    }, null)

    // Pick latest active semester from Sites terms (e.g. Semester 2 when Even 2026-27 exists).
    const tLabels = siteTermLabels(sTerms, {
      rollNumber: cachedProf?.rollNumber,
      programBranch: cachedProf?.programBranch,
    })
    const activeNums = new Set()
    for (const term of sTerms) {
      const n = parseSemesterNumber(tLabels[term.title])
      if (n != null) activeNums.add(n)
    }
    let active = activeNums.size > 0
      ? aSems.filter((s) => activeNums.has(parseSemesterNumber(s.label)))
      : []
    if (active.length === 0) {
      active = aSems.filter((s) => readCachedResponse(cachePaths.attendanceReport(s.id, s.label))?.data?.courses?.length > 0)
    }
    if (active.length === 0 && aSems.length > 0) active = [aSems[0]]
    active.sort((a, b) => (parseSemesterNumber(a.label) ?? 99) - (parseSemesterNumber(b.label) ?? 99))

    const latest = active[active.length - 1] || null
    const selId = latest?.id || aSemData?.selectedId || aSems[0]?.id || null
    const selLbl = latest?.label || aSems.find((s) => s.id === selId)?.label || ''
    const aRep = selId ? readCachedResponse(cachePaths.attendanceReport(selId, selLbl))?.data || null : null
    const gRep = selId ? readCachedResponse(cachePaths.gradesReport(selId, selLbl))?.data || null : null

    const mSemData = readCachedResponse(cachePaths.marksSemesters())?.data
    const mSems = mSemData?.semesters || []
    const mMatch = mSems.find((s) => parseSemesterNumber(s.label) === parseSemesterNumber(selLbl)) || mSems[0] || null
    const mRep = mMatch ? readCachedResponse(cachePaths.marksReport(mMatch.id, mMatch.label))?.data || null : null

    return {
      profile: aRep?.profile || cachedProf || null,
      semesterId: selId,
      semesterLabel: selLbl,
      availableSemesters: active,
      attendanceReport: aRep,
      marksReport: mRep,
      gradesReport: gRep,
      attendanceSemesters: aSems,
      marksSemesters: mSems,
      sitesTerms: sTerms,
      hasData: Boolean(aRep || mRep || gRep || sTerms.length),
    }
  }, [])

  const [profile, setProfile] = useState(initialHome.profile)
  const [selectedSemesterId, setSelectedSemesterId] = useState(initialHome.semesterId)
  const [semesterLabel, setSemesterLabel] = useState(initialHome.semesterLabel)
  const [availableSemesters, setAvailableSemesters] = useState(initialHome.availableSemesters)
  const [attendanceReport, setAttendanceReport] = useState(initialHome.attendanceReport)
  const [marksReport, setMarksReport] = useState(initialHome.marksReport)
  const [gradesReport, setGradesReport] = useState(initialHome.gradesReport)
  const [attendanceSemesters, setAttendanceSemesters] = useState(initialHome.attendanceSemesters)
  const [marksSemesters, setMarksSemesters] = useState(initialHome.marksSemesters)
  const [sitesTerms, setSitesTerms] = useState(initialHome.sitesTerms)
  const [loading, setLoading] = useState(!initialHome.hasData)
  const [switchingSem, setSwitchingSem] = useState(false)
  const [staleWarning, setStaleWarning] = useState(null)
  const [error, setError] = useState(null)
  const [seen, setSeen] = useState({})
  const userPickedSemester = useRef(false)

  // Keep App shell synced with synchronously hydrated profile & semester.
  useEffect(() => {
    if (initialHome.profile) onProfileLoaded?.(initialHome.profile)
    if (initialHome.semesterLabel) onSemesterLoaded?.(initialHome.semesterLabel)
  }, [])

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 30000)
    return () => clearInterval(timer)
  }, [])

  const loadReportsForSemester = useCallback(async (attSem, allMarksSems, { force = false, isSwitch = false } = {}) => {
    if (!attSem) return
    const targetNum = parseSemesterNumber(attSem.label)
    const marksSem = allMarksSems.find((s) => parseSemesterNumber(s.label) === targetNum) || null

    if (isSwitch) {
      const aCache = readCachedResponse(cachePaths.attendanceReport(attSem.id, attSem.label))?.data || null
      const gCache = readCachedResponse(cachePaths.gradesReport(attSem.id, attSem.label))?.data || null
      const mCache = marksSem ? readCachedResponse(cachePaths.marksReport(marksSem.id, marksSem.label))?.data || null : null
      if (aCache || gCache || mCache) {
        setAttendanceReport(aCache)
        setGradesReport(gCache)
        setMarksReport(mCache)
      } else {
        setSwitchingSem(true)
      }
    }

    const opts = force ? { force: true } : {}
    const [aRepSettled, mRepSettled, gRepSettled] = await Promise.allSettled([
      fetchAttendanceReport(attSem.id, attSem.label, opts),
      marksSem ? fetchMarksReport(marksSem.id, marksSem.label, opts) : Promise.resolve(null),
      fetchGradesReport(attSem.id, attSem.label, opts),
    ])

    let gotProfile = false
    let anyReport = false
    if (aRepSettled.status === 'fulfilled' && aRepSettled.value?.ok && aRepSettled.value.data) {
      setAttendanceReport(aRepSettled.value.data)
      if (aRepSettled.value.data.profile) {
        setProfile(aRepSettled.value.data.profile)
        onProfileLoaded?.(aRepSettled.value.data.profile)
        gotProfile = true
      }
      anyReport = true
    } else if (isSwitch) {
      setAttendanceReport(null)
    }

    if (mRepSettled.status === 'fulfilled' && mRepSettled.value?.ok && mRepSettled.value.data) {
      setMarksReport(mRepSettled.value.data)
      anyReport = true
    } else {
      setMarksReport(null)
    }

    if (gRepSettled.status === 'fulfilled' && gRepSettled.value?.ok && gRepSettled.value.data) {
      setGradesReport(gRepSettled.value.data)
      anyReport = true
    } else {
      setGradesReport(null)
    }

    setSwitchingSem(false)
    return { gotProfile, anyReport, firstErr: aRepSettled.status === 'rejected' ? aRepSettled.reason : null }
  }, [fetchAttendanceReport, fetchMarksReport, fetchGradesReport, onProfileLoaded])

  const loadData = useCallback(async (force = false) => {
    if (force) setLoading(true)
    setError(null)
    setStaleWarning(null)
    let anySuccess = false
    let firstError = null
    try {
      const opts = force ? { force: true } : {}
      const [aSemSettled, mSemSettled, sTermsSettled] = await Promise.allSettled([
        fetchAttendanceSemesters(opts),
        fetchMarksSemesters(opts),
        fetchSitesTerms(opts),
      ])

      const aSems =
        aSemSettled.status === 'fulfilled' && aSemSettled.value.ok && aSemSettled.value.data?.semesters
          ? aSemSettled.value.data.semesters
          : attendanceSemesters
      if (aSemSettled.status === 'fulfilled' && aSemSettled.value.ok && aSemSettled.value.data?.semesters) {
        setAttendanceSemesters(aSems)
        anySuccess = true
      } else if (aSemSettled.status === 'rejected') {
        firstError = firstError || aSemSettled.reason
      }

      const mSems =
        mSemSettled.status === 'fulfilled' && mSemSettled.value.ok && mSemSettled.value.data?.semesters
          ? mSemSettled.value.data.semesters
          : marksSemesters
      if (mSemSettled.status === 'fulfilled' && mSemSettled.value.ok && mSemSettled.value.data?.semesters) {
        setMarksSemesters(mSems)
        anySuccess = true
      }

      const sTerms =
        sTermsSettled.status === 'fulfilled' && sTermsSettled.value.ok && sTermsSettled.value.data?.terms
          ? orderSiteTerms(sTermsSettled.value.data.terms)
          : sitesTerms
      if (sTermsSettled.status === 'fulfilled' && sTermsSettled.value.ok && sTermsSettled.value.data?.terms) {
        setSitesTerms(sTerms)
        anySuccess = true
      }

      // Dynamically determine active semesters from Sites terms (no hardcoded semester numbers).
      const { active, latest } = resolveActiveSemesters(aSems, sTerms, profile)
      setAvailableSemesters(active)

      // Keep user's explicit selection if valid, otherwise default to the LATEST active semester (e.g. Semester 2).
      const targetSem =
        (userPickedSemester.current && active.find((s) => s.id === selectedSemesterId)) ||
        latest ||
        aSems[0] ||
        null

      let gotProfile = false
      if (targetSem) {
        setSelectedSemesterId(targetSem.id)
        setSemesterLabel(targetSem.label)
        onSemesterLoaded?.(targetSem.label)
        const repRes = await loadReportsForSemester(targetSem, mSems, { force, isSwitch: false })
        if (repRes?.gotProfile) gotProfile = true
        if (repRes?.anyReport) anySuccess = true
        if (!anySuccess && repRes?.firstErr) firstError = repRes.firstErr

        // Opportunistically check if the next semester (e.g. Semester 3 later) already has attendance published.
        const latestNum = parseSemesterNumber(latest?.label)
        const nextSem = latestNum != null ? aSems.find((s) => parseSemesterNumber(s.label) === latestNum + 1) : null
        if (nextSem) {
          fetchAttendanceReport(nextSem.id, nextSem.label)
            .then((nRes) => {
              if (nRes?.ok && nRes.data?.courses?.length > 0) {
                setAvailableSemesters((prev) => {
                  if (prev.some((s) => s.id === nextSem.id)) return prev
                  return [...prev, nextSem].sort(
                    (a, b) => (parseSemesterNumber(a.label) ?? 99) - (parseSemesterNumber(b.label) ?? 99)
                  )
                })
              }
            })
            .catch(() => {})
        }
      }

      // Fallback to /api/profile only if attendanceReport didn't already include the student identity header.
      if (!gotProfile && !profile) {
        fetchProfile()
          .then((pRes) => {
            if (pRes?.ok && pRes.data?.profile) {
              setProfile(pRes.data.profile)
              onProfileLoaded?.(pRes.data.profile)
            }
          })
          .catch(() => {})
      }

      if (!anySuccess && firstError) {
        if (attendanceReport || marksReport || gradesReport || sitesTerms.length > 0) {
          setStaleWarning("Couldn't refresh — showing last saved data")
        } else {
          setError(firstError.message || 'Failed to load data')
        }
      }
    } catch (err) {
      setError(err.message || 'Failed to load data')
    } finally {
      setLoading(false)
    }
  }, [fetchProfile, fetchAttendanceSemesters, fetchAttendanceReport, fetchMarksSemesters, fetchSitesTerms, resolveActiveSemesters, loadReportsForSemester, onProfileLoaded, onSemesterLoaded])

  const handleSelectSemester = useCallback((id) => {
    const sem = availableSemesters.find((s) => s.id === id) || attendanceSemesters.find((s) => s.id === id)
    if (!sem || sem.id === selectedSemesterId) return
    userPickedSemester.current = true
    setSelectedSemesterId(sem.id)
    setSemesterLabel(sem.label)
    onSemesterLoaded?.(sem.label)
    loadReportsForSemester(sem, marksSemesters, { force: false, isSwitch: true })
  }, [availableSemesters, attendanceSemesters, selectedSemesterId, marksSemesters, loadReportsForSemester, onSemesterLoaded])

  useEffect(() => {
    loadData(false)
  }, [loadData])

  /* Build feed from fetched data */
  const feed = useMemo(() => {
    if (!attendanceReport && !marksReport && !gradesReport && sitesTerms.length === 0) return null

    const now = Date.now()
    const updates = []
    const assignments = []

    // Marks summary
    if (marksReport) {
      const codes = marksReport.courses.map((c) => c.code)
      updates.push({
        key: `marks-summary:${marksReport.semesterId}:${codes.join(',')}`,
        eventAt: marksReport.fetchedAt || now,
        isNew: !seen[`marks-summary:${marksReport.semesterId}`],
        kind: 'marks',
        eyebrow: 'MARKS PUBLISHED',
        semesterLabel: marksReport.semesterLabel,
        courseCodes: codes,
        courseCount: codes.length,
      })
    }

    // Grades summary
    if (gradesReport && gradesReport.entries.length > 0) {
      const codes = Array.from(new Set(gradesReport.entries.map((e) => e.courseCode)))
      updates.push({
        key: `grades-summary:${gradesReport.semesterId}:${codes.join(',')}`,
        eventAt: gradesReport.fetchedAt || now,
        isNew: !seen[`grades-summary:${gradesReport.semesterId}`],
        kind: 'grades',
        eyebrow: 'GRADES PUBLISHED',
        semesterLabel: gradesReport.semesterLabel,
        courseCodes: codes,
        courseCount: codes.length,
      })
    }

    updates.sort((a, b) => b.eventAt - a.eventAt)

    // Attendance summary for feed
    let attendance = null
    if (attendanceReport) {
      const scored = attendanceReport.courses.filter((c) => c.percentage != null)
      const low = scored.filter((c) => (c.percentage ?? 0) < 75)
      const close = scored.filter((c) => (c.percentage ?? 0) >= 75 && (classesCanMiss(c) ?? Number.MAX_VALUE) <= 1)
      const severity = low.length > 0 ? 'DANGER' : close.length > 0 ? 'CAREFUL' : 'SAFE'
      const held = attendanceReport.courses.reduce((s, c) => s + (c.classesHeld ?? 0), 0)
      const attended = attendanceReport.courses.reduce((s, c) => s + (c.classesAttended ?? 0), 0)
      attendance = {
        overallPercentage: attendanceReport.overallPercentage ?? weightedOverallPercentage(attendanceReport.courses),
        severity,
        lowCourses: low,
        closeCourses: close,
        semesterLabel: attendanceReport.semesterLabel,
        fetchedAt: attendanceReport.fetchedAt,
        attendedClasses: held > 0 ? attended : null,
        heldClasses: held > 0 ? held : null,
        absentClasses: held > 0 ? Math.max(0, held - attended) : null,
        classesCanMiss: scored.map((c) => classesCanMiss(c)).filter((v) => v != null).length > 0
          ? Math.min(...scored.map((c) => classesCanMiss(c)).filter((v) => v != null))
          : null,
      }
    }

    const termLabels = siteTermLabels(sitesTerms, {
      currentSemesterLabel: semesterLabel,
      rollNumber: profile?.rollNumber,
      programBranch: profile?.programBranch,
    })
    const matchingTerm = sitesTerms.find((t) => parseSemesterNumber(termLabels[t.title]) === parseSemesterNumber(semesterLabel))
    const currentSites = matchingTerm?.sites || []
    const pendingAssignments = 0 // Will be populated from submissions

    const overview = {
      courseCount: attendanceReport?.courses?.length || currentSites.length || 0,
      atRiskCount: attendance ? attendance.lowCourses.length + attendance.closeCourses.length : 0,
      pendingAssignments,
    }

    return {
      attendance,
      assignments,
      updates,
      lastSyncedAt: Date.now(),
      overview,
      allKeys: updates.map((u) => u.key),
    }
  }, [attendanceReport, marksReport, gradesReport, sitesTerms, semesterLabel, profile, seen])

  /* Mark feed items as seen after a delay */
  useEffect(() => {
    if (!feed) return
    const timer = setTimeout(() => {
      const keys = feed.allKeys.filter((k) => !seen[k])
      if (keys.length > 0) {
        onMarkSeen(keys)
        setSeen((prev) => {
          const next = { ...prev }
          keys.forEach((k) => { next[k] = Date.now() })
          return next
        })
      }
    }, 2600)
    return () => clearTimeout(timer)
  }, [feed, onMarkSeen, seen])

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-[880px]">
        <Hero profile={{ name: 'Student' }} semesterLabel={semesterLabel} now={now} />
        <div className="mt-6 grid grid-cols-2 gap-3">
          <Skeleton className="h-[112px]" />
          <Skeleton className="h-[112px]" />
          <Skeleton className="col-span-2 h-[128px]" />
        </div>
        <Skeleton className="h-[232px]" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="mx-auto w-full max-w-[880px] py-10">
        <div className="card">
          <EmptyState
            icon={WarningIcon}
            title="Unable to load data"
            body={error}
            action={<button type="button" className="btn-primary" onClick={() => loadData(true)}>Retry</button>}
          />
        </div>
      </div>
    )
  }

  const hasAnything =
    feed?.attendance != null || (feed?.assignments?.length ?? 0) > 0 || (feed?.updates?.length ?? 0) > 0

  return (
    <div className="mx-auto w-full max-w-[880px] xl:max-w-none">
      {staleWarning ? (<div className="mb-3 flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-warning/35 bg-warning/10 px-3.5 py-2 text-[12px] text-warning"><span>{staleWarning}</span><button type="button" onClick={() => loadData(true)} className="font-bold underline">Retry</button></div>) : null}
      <Hero profile={profile} semesterLabel={semesterLabel} availableSemesters={availableSemesters} selectedSemesterId={selectedSemesterId} onSelectSemester={handleSelectSemester} now={now} />

      <div className="mt-6 grid gap-x-8 gap-y-5 xl:grid-cols-[minmax(0,0.92fr)_minmax(0,1.08fr)]">
        <div className="space-y-4">
          <div className={cx("transition-opacity", switchingSem && "opacity-60")}><OverviewGrid
            overview={feed?.overview}
            attendance={feed?.attendance}
            onOpenAttendance={onOpenAttendance}
            onOpenSites={onOpenSites}
          /></div>
          {semesterLabel ? (
            <AttendanceCard
              summary={feed?.attendance}
              onOpen={onOpenAttendance}
              now={now}
            />
          ) : null}
        </div>

        <div className="min-w-0 space-y-3">
          <UpdatesHeader now={now} />

          {!hasAnything ? (
            <div className="card">
              <EmptyState
                icon={CheckCircleIcon}
                title="All caught up — no new updates"
                body="New attendance alerts, deadlines, and marks will appear here once you sign in and sync from AUMS."
              />
            </div>
          ) : null}

          {(feed?.assignments?.length ?? 0) > 0 ? (
            <div className="space-y-2.5 pt-1">
              <GroupLabel>Assignments</GroupLabel>
              {feed.assignments.map((item) => (
                <AssignmentFeedCard
                  key={item.key}
                  item={item}
                  now={now}
                  onClick={() => onOpenAssignment(item.detailUrl || item.key)}
                />
              ))}
            </div>
          ) : null}

          {(feed?.updates?.length ?? 0) > 0 ? (
            <div className="space-y-2.5 pt-1">
              <GroupLabel>Marks & grades</GroupLabel>
              {feed.updates.map((item) => (
                <PublishedFeedCard
                  key={item.key}
                  item={item}
                  now={now}
                  onClick={item.kind === 'grades' ? onOpenGrades : onOpenMarks}
                />
              ))}
            </div>
          ) : null}

          <div className="flex items-center justify-center gap-2 pt-3 text-[11px] text-muted">
            <Emblem size={14} />
            <span>Live data from AUMS portal</span>
          </div>
        </div>
      </div>
    </div>
  )
}
