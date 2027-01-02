import { useCallback, useEffect, useMemo, useState } from 'react'
import { CheckCircleIcon, WarningIcon } from '../components/Icons'
import { cachePaths, readCachedResponse } from '../lib/api'
import { AttendanceRing, EmptyState, InlineNote, SemesterBar, Skeleton, cx } from '../components/ui'
import {
  classesCanMiss,
  classesNeededToRecover,
  formatClassCount,
  formatPercentageValue,
  roundPercentage,
  severityFor,
  SEVERITY_COLOR,
  SEVERITY_LABEL,
  sortCoursesByRisk,
  updatedLabel,
  weightedOverallPercentage,
} from '../lib/format'

function formatPercentageValueLocal(value) {
  if (value == null || Number.isNaN(value)) return '—'
  const rounded = Math.round(value * 10) / 10
  if (Math.abs(rounded - Math.round(rounded)) < 0.05) return `${Math.round(rounded)}%`
  return `${rounded.toFixed(1)}%`
}

function worstSeverity(courses) {
  const scored = courses.filter((c) => c.percentage != null && (c.classesHeld == null || c.classesHeld > 0))
  const severities = scored.map(severityFor)
  if (severities.includes('DANGER')) return 'DANGER'
  if (severities.includes('CAREFUL')) return 'CAREFUL'
  return 'SAFE'
}

function severityIcon(severity) {
  return severity === 'SAFE' ? CheckCircleIcon : WarningIcon
}

function AttendanceBar({ value, color }) {
  return (
    <div className="h-1.5 w-full overflow-hidden rounded-full bg-line-subtle" aria-hidden="true">
      <div
        className="h-full rounded-full transition-[width] duration-700 ease-out"
        style={{ width: `${Math.max(0, Math.min(100, value))}%`, backgroundColor: color }}
      />
    </div>
  )
}

function SeverityPill({ severity }) {
  const color = SEVERITY_COLOR[severity]
  const Icon = severityIcon(severity)
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full border px-2 py-[3px] text-[11px] font-bold leading-none"
      style={{ color, borderColor: `${color}59`, backgroundColor: `${color}26` }}
    >
      <Icon size={12} />
      {SEVERITY_LABEL[severity]}
    </span>
  )
}

function CourseCard({ course }) {
  const severity = severityFor(course)
  const held = course.classesHeld
  const attended = course.classesAttended
  const effectivePct = held == null || held > 0 ? course.percentage : null
  const rounded = roundPercentage(effectivePct)
  const accent = SEVERITY_COLOR[severity]
  const borderColor = severity === 'SAFE' ? '#2F3A3F' : `${accent}59`
  const Icon = severityIcon(severity)

  let riskText = ''
  let riskTone = 'text-ink-variant'
  if (effectivePct != null) {
    if (severity === 'DANGER') {
      const needed = classesNeededToRecover(course)
      const unit = needed === 1 ? 'class' : 'classes'
      riskText = `Attend the next ${needed} ${unit}`
      riskTone = 'text-danger'
    } else {
      const missable = classesCanMiss(course)
      if (missable != null) {
        if (missable === 0) riskText = "Can't miss any more"
        else if (missable === 1) riskText = 'Can miss 1 more class'
        else riskText = `Can miss ${missable} more classes`
      }
      riskTone = severity === 'CAREFUL' ? 'text-warning' : 'text-ink-variant'
    }
  }

  return (
    <article
      className="rounded-[24px] border bg-panel px-4 py-4"
      style={{ borderColor }}
      aria-label={`${course.code} ${course.name}: ${formatPercentageValueLocal(effectivePct)} attendance, ${SEVERITY_LABEL[severity]}${riskText ? `, ${riskText}` : ''}`}
    >
      <div className="flex items-start gap-3">
        <div className="min-w-0 flex-1">
          {course.code ? (
            <p className="truncate text-[11.5px] font-medium text-ink-variant">{course.code}</p>
          ) : null}
          <h3 className="mt-1 text-[15px] font-bold leading-snug text-ink">{course.name || 'Course'}</h3>
        </div>
        <div className="flex shrink-0 flex-col items-end gap-1.5">
          <span className="font-display text-[20px] font-bold leading-none tracking-[-0.02em]" style={{ color: accent }}>
            {formatPercentageValueLocal(effectivePct)}
          </span>
          <SeverityPill severity={severity} />
        </div>
      </div>

      {rounded != null ? (
        <div className="mt-3">
          <AttendanceBar value={rounded} color={accent} />
        </div>
      ) : null}

      {held != null && attended != null ? (
        <div className="mt-3 flex items-center justify-between gap-3">
          <span className="min-w-0 text-[11.5px] text-ink-variant">
            {formatClassCount(attended)} of {formatClassCount(held)} classes
          </span>
          {riskText ? (
            <span className={cx('shrink-0 text-right text-[11.5px] font-bold', riskTone)}>{riskText}</span>
          ) : null}
        </div>
      ) : null}
    </article>
  )
}

export default function AttendanceScreen({
  fetchAttendanceSemesters,
  fetchAttendanceReport,
  onProfileLoaded,
  onSemesterLoaded,
}) {
  const initialSemCache = useMemo(() => readCachedResponse(cachePaths.attendanceSemesters()), [])
  const initialSems = initialSemCache?.data?.semesters || []
  const initialSelId = initialSemCache?.data?.selectedId || initialSems[0]?.id || null
  const initialSelLabel = initialSems.find((s) => s.id === initialSelId)?.label || 'Attendance'
  const initialReportCache = useMemo(
    () => (initialSelId ? readCachedResponse(cachePaths.attendanceReport(initialSelId, initialSelLabel)) : null),
    [initialSelId, initialSelLabel]
  )

  const [semesterId, setSemesterId] = useState(initialSelId)
  const [semesterLabel, setSemesterLabel] = useState(initialSelLabel)
  const [report, setReport] = useState(initialReportCache?.data || null)
  const [semesters, setSemesters] = useState(initialSems)
  const [loading, setLoading] = useState(!initialReportCache?.data)
  const [switching, setSwitching] = useState(false)
  const [staleWarning, setStaleWarning] = useState(null)
  const [error, setError] = useState(null)
  const now = Date.now()

  const loadReport = useCallback(async (id, label, { isSwitch = false, force = false } = {}) => {
    if (!id) return
    const cached = readCachedResponse(cachePaths.attendanceReport(id, label))
    if (cached?.data && !force) {
      setReport(cached.data)
      if (cached.data.profile) onProfileLoaded?.(cached.data.profile)
      if (label) onSemesterLoaded?.(label)
      setLoading(false)
      setError(null)
    }
    if (isSwitch) setSwitching(!cached?.data || force)
    setStaleWarning(null)
    try {
      const rRes = await fetchAttendanceReport(id, label, force ? { force: true } : {})
      if (rRes.ok && rRes.data) {
        setReport(rRes.data)
        setError(null)
        setStaleWarning(null)
        if (rRes.data.profile) onProfileLoaded?.(rRes.data.profile)
        if (label) onSemesterLoaded?.(label)
      }
    } catch (err) {
      if (cached?.data) {
        setStaleWarning("Couldn't refresh — showing last saved data")
      } else {
        setReport(null)
        setError(err.message || 'Failed to load attendance')
      }
    } finally {
      setSwitching(false)
      setLoading(false)
    }
  }, [fetchAttendanceReport, onProfileLoaded, onSemesterLoaded])

  const loadInitial = useCallback(async (force = false) => {
    const cachedSems = readCachedResponse(cachePaths.attendanceSemesters())
    if (cachedSems?.data?.semesters?.length && !force) {
      const sems = cachedSems.data.semesters
      const selected = cachedSems.data.selectedId || sems[0]?.id
      const label = sems.find((s) => s.id === selected)?.label || 'Semester 1'
      setSemesters(sems)
      setSemesterId(selected)
      setSemesterLabel(label)
      loadReport(selected, label, { force: false })
      // Silently refresh semester list in background
      fetchAttendanceSemesters().then((res) => {
        if (res.ok && res.data?.semesters) setSemesters(res.data.semesters)
      }).catch(() => {})
      return
    }
    if (!report) setLoading(true)
    setError(null)
    setStaleWarning(null)
    try {
      const res = await fetchAttendanceSemesters(force ? { force: true } : {})
      if (res.ok && res.data?.semesters) {
        const sems = res.data.semesters
        setSemesters(sems)
        const selected = res.data.selectedId || sems[0]?.id
        const label = sems.find((s) => s.id === selected)?.label || 'Semester 1'
        setSemesterId(selected)
        setSemesterLabel(label)
        await loadReport(selected, label, { force })
      }
    } catch (err) {
      if (report) {
        setStaleWarning("Couldn't refresh — showing last saved data")
      } else {
        setError(err.message || 'Failed to load attendance')
      }
    } finally {
      setLoading(false)
    }
  }, [fetchAttendanceSemesters, loadReport])

  useEffect(() => {
    loadInitial(false)
  }, [loadInitial])

  const handleSelectSemester = useCallback((id) => {
    if (id === semesterId) return
    const s = semesters.find((x) => x.id === id)
    const label = s?.label || `Semester ${id}`
    setSemesterId(id)
    setSemesterLabel(label)
    loadReport(id, label, { isSwitch: true, force: false })
  }, [semesterId, semesters, loadReport])

  const handleRetry = useCallback(() => {
    if (semesterId) loadReport(semesterId, semesterLabel, { isSwitch: true, force: true })
    else loadInitial(true)
  }, [semesterId, semesterLabel, loadReport, loadInitial])

  const computed = useMemo(() => {
    if (!report) return null
    const courses = report.courses
    const scored = courses.filter((c) => c.percentage != null)
    const overall =
      report.overallPercentage ??
      weightedOverallPercentage(courses) ??
      (scored.length
        ? scored.reduce((sum, c) => sum + (c.percentage ?? 0), 0) / scored.length
        : null)
    const severity = worstSeverity(courses)
    const sorted = sortCoursesByRisk(courses)
    const held = courses.reduce((sum, c) => sum + (c.classesHeld ?? 0), 0)
    const attended = courses.reduce((sum, c) => sum + (c.classesAttended ?? 0), 0)
    const totals = held > 0 ? { held, attended, absent: Math.max(0, held - attended) } : null
    return { overall, severity, sorted, totals }
  }, [report])

  const copy = useMemo(() => {
    if (!computed) return null
    const { severity, overall, sorted } = computed
    const scored = sorted.filter((c) => c.percentage != null)
    const accent = SEVERITY_COLOR[severity]

    let statusText, suggestion
    if (severity === 'DANGER') {
      const count = scored.filter((c) => severityFor(c) === 'DANGER').length
      statusText = count === 1 ? '1 course in danger' : `${count} courses in danger`
      const worst = scored
        .filter((c) => severityFor(c) === 'DANGER')
        .sort((a, b) => (a.percentage ?? 0) - (b.percentage ?? 0))[0]
      const needed = worst ? classesNeededToRecover(worst) : 1
      suggestion = `Attend the next ${needed} ${needed === 1 ? 'class' : 'classes'} in ${worst?.code || ''} to reach 75%`
    } else if (severity === 'CAREFUL') {
      const close = scored.filter((c) => severityFor(c) === 'CAREFUL')
      statusText = close.length === 1 ? '1 course close to limit' : `${close.length} courses close to limit`
      const worst = [...close].sort(
        (a, b) => (classesCanMiss(a) ?? Number.MAX_VALUE) - (classesCanMiss(b) ?? Number.MAX_VALUE),
      )[0]
      const missable = worst ? classesCanMiss(worst) : null
      if (!worst) suggestion = 'Every course is close to the 75% minimum'
      else if (missable == null || missable <= 0) suggestion = `Don't miss any more classes in ${worst.code} to stay at 75%`
      else if (missable === 1) suggestion = `Don't miss more than 1 class in ${worst.code} to stay at 75%`
      else suggestion = `Don't miss more than ${missable} classes in ${worst.code} to stay at 75%`
    } else {
      statusText = `All ${sorted.length} courses are safe`
      const minMissable = Math.min(
        ...scored.map((c) => classesCanMiss(c)).filter((v) => v != null),
      )
      suggestion =
        Number.isFinite(minMissable) && minMissable >= 2
          ? `You can miss at least ${minMissable} classes in every course`
          : 'Every course is comfortably above the 75% minimum'
    }

    let banner = null
    if (severity === 'CAREFUL') {
      const close = scored.filter((c) => severityFor(c) === 'CAREFUL')
      const worst = [...close].sort(
        (a, b) => (classesCanMiss(a) ?? Number.MAX_VALUE) - (classesCanMiss(b) ?? Number.MAX_VALUE),
      )[0]
      const missable = worst ? classesCanMiss(worst) : 0
      const count = close.length
      const detail =
        count === 1 && worst
          ? `${worst.name} (${worst.code}) ${missable <= 0 ? "can't miss another class" : missable === 1 ? 'can miss 1 more class' : `can miss ${missable} more classes`}`
          : worst
            ? `${worst.name} (${worst.code}) and ${count - 1} more can miss at most ${missable === 1 ? '1 class' : `${missable} classes`}`
            : 'Every course is close to the 75% minimum'
      banner = {
        severity,
        title: count === 1 ? '1 course close to limit' : `${count} courses close to limit`,
        detail,
      }
    } else if (severity === 'SAFE') {
      banner = {
        severity,
        title: sorted.length === 1 ? '1 course is safe' : `All ${sorted.length} courses are safe`,
        detail: 'Every course is comfortably above the 75% minimum',
      }
    }

    const rounded = overall != null ? Math.round(overall * 100) / 100 : null
    return { statusText, suggestion, banner, accent, rounded, severity }
  }, [computed])

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-[1000px]">
        <p className="eyebrow text-accent">ATTENDANCE</p>
        <h1 className="mt-1 font-display text-[30px] font-bold tracking-[-0.03em] text-ink">Attendance</h1>
        <div className="card mt-5">
          <Skeleton className="h-[232px]" />
        </div>
      </div>
    )
  }

  if (error) {
    return (
      <div className="mx-auto w-full max-w-[1000px]">
        {semesters.length > 0 ? (
          <SemesterBar
            options={semesters.map((s) => ({ id: s.id, label: s.label }))}
            selectedId={semesterId}
            onSelect={handleSelectSemester}
            label="SEMESTER"
          />
        ) : null}
        <p className="eyebrow mt-4 text-accent">ATTENDANCE</p>
        <h1 className="mt-1 font-display text-[30px] font-bold tracking-[-0.03em] text-ink">Attendance</h1>
        <div className="card mt-5">
          <EmptyState icon={WarningIcon} title="Unable to load attendance" body={error} action={<button type="button" className="btn-primary" onClick={handleRetry}>Retry</button>} />
        </div>
      </div>
    )
  }

  if (!report || !computed || !copy || (report.courses || []).length === 0) {
    return (
      <div className="mx-auto w-full max-w-[1000px]">
        <SemesterBar
          options={semesters.map((s) => ({ id: s.id, label: s.label }))}
          selectedId={semesterId}
          onSelect={handleSelectSemester}
          label="SEMESTER"
        />
        <div className="card mt-5">
          <EmptyState
            icon={CheckCircleIcon}
            title="No attendance published yet"
            body="Nothing has been posted for this semester."
          />
        </div>
      </div>
    )
  }

  const BannerIcon = severityIcon(copy.banner?.severity || copy.severity)
  const showBanner = Boolean(copy.banner)

  return (
    <div className="mx-auto w-full max-w-[1000px]">
      <SemesterBar
        options={semesters.map((s) => ({ id: s.id, label: s.label }))}
        selectedId={semesterId}
        onSelect={handleSelectSemester}
        label="SEMESTER"
      />

      {staleWarning ? (
        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-warning/35 bg-warning/10 px-3.5 py-2 text-[12px] text-warning">
          <span>{staleWarning}</span>
          <button type="button" onClick={handleRetry} className="font-bold underline">Retry</button>
        </div>
      ) : null}
      <div className="mt-4">
        <p className="eyebrow text-accent">ATTENDANCE</p>
        <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
          {report.semesterLabel || semesterLabel}
        </h1>
      </div>

      <div className={cx("mt-5 grid gap-4 transition-opacity xl:grid-cols-[minmax(0,0.95fr)_minmax(0,1.05fr)] xl:items-start", switching && "opacity-60")}>
        <div className="space-y-4">
          <section
            className="rounded-[24px] border bg-panel p-5"
            style={{ borderColor: '#2F3A3F' }}
            aria-label="Overall attendance summary"
          >
            <p className="text-[14px] text-ink-variant">Overall attendance</p>

            <div className="relative mt-2 flex h-[212px] items-center justify-center">
              <AttendanceRing
                value={copy.rounded ?? 0}
                size={188}
                stroke={13}
                color={copy.accent}
                track="#253338"
              >
                <span
                  className="font-display text-[30px] font-bold leading-none tracking-[-0.03em]"
                  style={{ color: copy.accent }}
                >
                  {formatPercentageValueLocal(computed.overall)}
                </span>
                {computed.totals ? (
                  <span className="mt-1.5 text-[10.5px] text-ink-variant">
                    {formatClassCount(computed.totals.attended)} of {formatClassCount(computed.totals.held)} classes
                  </span>
                ) : null}
              </AttendanceRing>
              <span className="pointer-events-none absolute left-0.5 top-1/2 -translate-y-1/2 text-[10.5px] leading-tight text-ink-variant">
                75% min
              </span>
            </div>

            <div className="mt-1 flex flex-col items-center gap-1 text-center">
              <div className="flex items-center gap-1.5">
                <BannerIcon size={17} style={{ color: copy.accent }} />
                <span className="text-[15px] font-bold" style={{ color: copy.accent }}>
                  {copy.statusText}
                </span>
              </div>
              <p className="text-[12.5px] leading-relaxed text-ink">{copy.suggestion}</p>
            </div>

            <div className="mt-4 h-px w-full bg-line-subtle" />

            <div className="mt-3 flex items-center justify-between gap-3">
              <span className="text-[11px] text-ink-variant">
                {computed.totals ? `${formatClassCount(computed.totals.absent)} absent` : ''}
              </span>
              <span className="text-[11px] text-ink-variant">{updatedLabel(now, report.fetchedAt)}</span>
            </div>
          </section>

          {showBanner ? (
            <div
              className="flex items-start gap-3 rounded-[24px] border bg-panel px-4 py-3"
              style={{
                borderColor:
                  copy.banner.severity === 'CAREFUL'
                    ? 'rgba(232,196,118,0.35)'
                    : copy.banner.severity === 'DANGER'
                      ? 'rgba(242,139,130,0.35)'
                      : '#2F3A3F',
              }}
            >
              <BannerIcon
                size={18}
                className="mt-0.5 shrink-0"
                style={{ color: SEVERITY_COLOR[copy.banner.severity] }}
              />
              <div className="min-w-0 flex-1">
                <p className="text-[14.5px] font-bold" style={{ color: SEVERITY_COLOR[copy.banner.severity] }}>
                  {copy.banner.title}
                </p>
                <p className="mt-0.5 text-[12.5px] leading-relaxed text-ink-variant">
                  {copy.banner.detail}
                </p>
              </div>
            </div>
          ) : null}
        </div>

        <div className="space-y-3">
          <div className="flex items-center justify-between gap-3 pt-1">
            <h2 className="eyebrow text-ink-variant">COURSES · MOST AT RISK</h2>
            <span className="text-[11.5px] text-ink-variant">
              {computed.sorted.length === 1 ? '1 course' : `${computed.sorted.length} courses`}
            </span>
          </div>

          {computed.sorted.map((course, index) => (
            <CourseCard key={`${course.code}|${course.name}|${course.type}|${index}`} course={course} />
          ))}

          <div className="pt-2">
            <InlineNote tone="info">
              <strong className="font-bold text-ink">How this is calculated:</strong> the overall ring
              weights every class equally ({formatClassCount(computed.totals?.attended ?? 0)} of{' '}
              {formatClassCount(computed.totals?.held ?? 0)} across all courses). AUMS requires 75% per
              course.
            </InlineNote>
          </div>
        </div>
      </div>
    </div>
  )
}
