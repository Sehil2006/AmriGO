import { useCallback, useEffect, useMemo, useState } from 'react'
import { ChevronLeftIcon, MinusIcon, PlusIcon } from '../components/Icons'
import { EmptyState, InlineNote, SgpaMetaRow, Skeleton, cx } from '../components/ui'
import {
  MAX_OVERRIDE_CREDITS,
  MIN_OVERRIDE_CREDITS,
  creditDetailLine,
  creditForEntry,
  electiveHints,
  formatSgpaValue,
  letterFor,
  sgpaWarningLines,
  sortForDisplay,
  weightedSgpa,
} from '../lib/credits'

function SgpaPreviewCard({ sgpa }) {
  const lines = sgpa ? sgpaWarningLines(sgpa) : []
  return (
    <section
      className="rounded-[24px] border border-line bg-panel p-4 sm:p-5"
      aria-label="SGPA estimate"
    >
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="font-display text-[22px] font-bold leading-none tracking-[-0.02em] text-ink">
            SGPA
          </span>
          <span className="inline-flex items-center rounded-full border border-ink-variant/20 bg-ink-variant/10 px-2 py-[2px] text-[10px] font-bold leading-[14px] text-ink-variant">
            expected
          </span>
        </div>
        {sgpa ? (
          <span className="rounded-full border border-accent/25 bg-accent/12 px-2.5 py-1 text-[11px] font-bold text-accent">
            Grade {sgpa.letter}
          </span>
        ) : null}
      </div>

      <div className="mt-3 flex items-end justify-between gap-4">
        <div>
          <p className="font-display text-[40px] font-bold leading-none tracking-[-0.04em] text-ink">
            {sgpa ? sgpa.formatted : '—'}
          </p>
          {sgpa ? (
            <p className="mt-1.5 text-[11.5px] text-ink-variant">
              {formatSgpaValue(sgpa.value)} credit-weighted average · {sgpa.passedCount}{' '}
              {sgpa.passedCount === 1 ? 'course' : 'courses'} counted
              {sgpa.backlogCount > 0
                ? `, ${sgpa.backlogCount} ${sgpa.backlogCount === 1 ? 'backlog' : 'backlogs'}`
                : ''}
            </p>
          ) : null}
        </div>
      </div>

      {sgpa ? (
        <div className="mt-3">
          <SgpaMetaRow courses={sgpa.gradedCount} credits={sgpa.totalCredits} />
        </div>
      ) : (
        <p className="mt-2 text-[12.5px] text-ink-variant">No recognized grades to count</p>
      )}

      {lines.length > 0 ? (
        <div className="mt-3 space-y-1.5">
          {lines.map((line) => (
            <p key={line} className="text-[11.5px] leading-snug text-warning">
              {line}
            </p>
          ))}
        </div>
      ) : null}
    </section>
  )
}

function ElectiveHintsCard({ branchLabel, semesterLabel, hints }) {
  const context = [branchLabel, semesterLabel].filter(Boolean).join(' · ')
  return (
    <section className="rounded-[24px] border border-line bg-panel p-4 sm:p-5">
      <p className="eyebrow text-accent">ELECTIVE HINTS</p>
      {context ? <p className="mt-1 text-[11.5px] text-ink-variant">{context}</p> : null}
      <div className="mt-2.5 space-y-2">
        {hints.map((hint) => (
          <div key={hint.title} className="flex items-center justify-between gap-3">
            <span className="min-w-0 text-[12.5px] text-ink">{hint.title}</span>
            <span className="shrink-0 text-[11.5px] text-ink-variant">
              {hint.credits === 1 ? '1 credit' : `${hint.credits} credits`}
            </span>
          </div>
        ))}
      </div>
    </section>
  )
}

function CreditPill({ label, color }) {
  return (
    <span
      className="inline-flex items-center rounded-full border px-2 py-[2px] text-[10px] font-bold leading-[14px]"
      style={{ color, borderColor: `${color}55`, backgroundColor: `${color}1f` }}
    >
      {label}
    </span>
  )
}

function CourseCreditCard({ entry, resolution, onOverrideChange }) {
  const code = (entry.courseCode || '').trim() || 'Course'
  const name = (entry.courseName || '').trim()
  const assumed = resolution.assumed
  const detail = creditDetailLine(resolution)
  const current = resolution.resolvedCredits
  const catalog = resolution.catalogCredits

  const applyCredits = (next) => {
    const clamped = Math.min(MAX_OVERRIDE_CREDITS, Math.max(MIN_OVERRIDE_CREDITS, next))
    if (catalog != null && clamped === catalog) onOverrideChange(code, null)
    else onOverrideChange(code, clamped)
  }

  return (
    <article
      className="rounded-[22px] border bg-panel px-4 py-3.5"
      style={{ borderColor: assumed ? 'rgba(232,196,118,0.45)' : '#2F3A3F' }}
    >
      <div className="flex items-center gap-3">
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex flex-wrap items-center gap-1.5">
            <h3 className="font-display text-[16px] font-bold leading-none tracking-[-0.01em] text-ink">
              {code}
            </h3>
            {resolution.withheld ? (
              <CreditPill label="Withheld" color="#E8C476" />
            ) : assumed ? (
              <CreditPill label="Assumed" color="#E8C476" />
            ) : resolution.editable && resolution.overrideCredits != null ? (
              <CreditPill label="Custom" color="#A6CAD3" />
            ) : null}
          </div>
          {name ? <p className="text-[12px] leading-snug text-ink-variant">{name}</p> : null}
          <p className={cx('text-[11px] leading-snug', assumed ? 'text-warning' : 'text-muted')}>
            {detail}
          </p>
        </div>

        {resolution.locked ? (
          <span className="shrink-0 whitespace-nowrap text-[11.5px] font-bold text-muted">
            Not counted
          </span>
        ) : (
          <div className="flex shrink-0 items-center gap-1">
            <button
              type="button"
              onClick={() => applyCredits(current - 1)}
              disabled={current <= MIN_OVERRIDE_CREDITS}
              aria-label={`Decrease credits for ${code}`}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full border border-line bg-surface text-ink-variant transition hover:border-accent/50 hover:text-ink active:scale-95 disabled:opacity-35"
            >
              <MinusIcon size={15} />
            </button>
            <span
              className="w-6 text-center font-display text-[17px] font-bold tabular-nums text-ink"
              aria-live="polite"
            >
              {current}
            </span>
            <button
              type="button"
              onClick={() => applyCredits(current + 1)}
              disabled={current >= MAX_OVERRIDE_CREDITS}
              aria-label={`Increase credits for ${code}`}
              className="inline-flex h-9 w-9 items-center justify-center rounded-full border border-line bg-surface text-ink-variant transition hover:border-accent/50 hover:text-ink active:scale-95 disabled:opacity-35"
            >
              <PlusIcon size={15} />
            </button>
          </div>
        )}
      </div>
    </article>
  )
}

export default function CourseCreditsScreen({
  report,
  overrides,
  programBranch,
  onOverrideChange,
  onResetOverrides,
  onBack,
  onDone,
  semesterId,
  fetchGradesReport,
}) {
  const [fetchedEntries, setFetchedEntries] = useState([])
  const [fetchedSgpa, setFetchedSgpa] = useState(null)
  const [fetchedHints, setFetchedHints] = useState([])
  const [branchLabel, setBranchLabel] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const loadData = useCallback(async () => {
    if (!fetchGradesReport || !semesterId) {
      setLoading(false)
      return
    }
    try {
      setLoading(true)
      const label = semesterId === 'sem1' ? 'Semester 1' : 'Semester 2'
      const res = await fetchGradesReport(semesterId, label)
      if (res.ok && res.data) {
        const dataEntries = res.data.entries || []
        const sortedEntries = sortForDisplay(dataEntries)
        const computedSgpa = weightedSgpa(sortedEntries, overrides || {})
        const hintsList = electiveHints(programBranch || '', res.data.semesterLabel || '')

        const raw = String(programBranch || '').trim().toUpperCase()
        let branch = null
        if (!raw) {
          branch = null
        } else if (raw.includes('CYBER') || raw.replace(/[^A-Z0-9]/g, '').includes('CYS')) {
          branch = 'CSE CYS'
        } else if (raw.includes('QUANTUM') || raw.replace(/[^A-Z0-9]/g, '').includes('CSQ')) {
          branch = 'CSE Quantum'
        } else if (
          raw.includes('DATA SCIENCE') ||
          raw.includes('AI & DS') ||
          /\bAID\b/.test(raw) ||
          /\bDS\b/.test(raw)
        ) {
          branch = 'AI & DS'
        } else if (/ARTIFICIAL INTELLIGENCE|\bAIE\b|\bAI\b/.test(raw)) {
          branch = 'CSE AI'
        } else if (raw.includes('COMPUTER SCIENCE') || /\bCSE\b/.test(raw)) {
          branch = 'CSE Core'
        }

        setFetchedEntries(sortedEntries)
        setFetchedSgpa(computedSgpa)
        setFetchedHints(hintsList)
        setBranchLabel(branch)
      }
    } catch (err) {
      setError(err.message || 'Failed to load grades')
    } finally {
      setLoading(false)
    }
  }, [fetchGradesReport, semesterId, programBranch, overrides])

  useEffect(() => {
    loadData()
  }, [loadData])

  const sgpa = useMemo(() => {
    if (fetchedSgpa) return fetchedSgpa
    const entries = fetchedEntries.length > 0 ? fetchedEntries : (report?.entries || [])
    return weightedSgpa(entries, overrides || {})
  }, [fetchedSgpa, fetchedEntries, report, overrides])

  const hints = useMemo(() => {
    if (fetchedHints.length > 0) return fetchedHints
    return electiveHints(programBranch || '', report?.semesterLabel || '')
  }, [fetchedHints, programBranch, report])

  const branch = useMemo(() => {
    if (branchLabel) return branchLabel
    const raw = String(programBranch || '').trim().toUpperCase()
    if (!raw) return null
    if (raw.includes('CYBER') || raw.replace(/[^A-Z0-9]/g, '').includes('CYS')) return 'CSE CYS'
    if (raw.includes('QUANTUM') || raw.replace(/[^A-Z0-9]/g, '').includes('CSQ')) return 'CSE Quantum'
    if (
      raw.includes('DATA SCIENCE') ||
      raw.includes('AI & DS') ||
      /\bAID\b/.test(raw) ||
      /\bDS\b/.test(raw)
    ) return 'AI & DS'
    if (/ARTIFICIAL INTELLIGENCE|\bAIE\b|\bAI\b/.test(raw)) return 'CSE AI'
    if (raw.includes('COMPUTER SCIENCE') || /\bCSE\b/.test(raw)) return 'CSE Core'
    return null
  }, [branchLabel, programBranch])

  const entries = useMemo(() => {
    if (fetchedEntries.length > 0) return fetchedEntries
    return sortForDisplay(report?.entries || [])
  }, [fetchedEntries, report])

  if (loading) {
    return (
      <div className="min-h-dvh bg-surface">
        <div className="safe-top mx-auto w-full max-w-[720px] px-5 pb-14 pt-4 sm:px-8 sm:pt-6">
          <button
            type="button"
            onClick={onBack}
            aria-label="Back to grades"
            className="icon-btn h-10 w-10"
          >
            <ChevronLeftIcon size={19} />
          </button>
          <header className="mt-5">
            <p className="eyebrow text-accent">COURSE CREDITS</p>
            <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
              Course credits
            </h1>
          </header>
          <div className="mt-5 space-y-4">
            <Skeleton className="h-[200px]" />
            <Skeleton className="h-[120px]" />
            <Skeleton className="h-[80px]" />
            <Skeleton className="h-[80px]" />
          </div>
        </div>
      </div>
    )
  }

  if (error) {
    return (
      <div className="min-h-dvh bg-surface">
        <div className="safe-top mx-auto w-full max-w-[720px] px-5 pb-14 pt-4 sm:px-8 sm:pt-6">
          <button
            type="button"
            onClick={onBack}
            aria-label="Back to grades"
            className="icon-btn h-10 w-10"
          >
            <ChevronLeftIcon size={19} />
          </button>
          <header className="mt-5">
            <p className="eyebrow text-accent">COURSE CREDITS</p>
            <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
              Course credits
            </h1>
          </header>
          <div className="mt-5">
            <div className="card">
              <EmptyState icon={WarningIcon} title="Unable to load credits" body={error} />
            </div>
          </div>
        </div>
      </div>
    )
  }

  const hasOverrides = Object.keys(overrides || {}).length > 0

  return (
    <div className="min-h-dvh bg-surface">
      <div className="safe-top mx-auto w-full max-w-[720px] px-5 pb-14 pt-4 sm:px-8 sm:pt-6">
        <button
          type="button"
          onClick={onBack}
          aria-label="Back to grades"
          className="icon-btn h-10 w-10"
        >
          <ChevronLeftIcon size={19} />
        </button>

        <header className="mt-5">
          <p className="eyebrow text-accent">COURSE CREDITS</p>
          <h1 className="mt-1 font-display text-[30px] font-bold leading-[1.1] tracking-[-0.035em] text-ink sm:text-[34px]">
            Course credits
          </h1>
          <p className="mt-1.5 text-[12px] text-ink-variant">
            {semesterId === 'sem1' ? 'Semester 1' : 'Semester 2'} · SGPA estimate
          </p>
        </header>

        <div className="mt-5 space-y-4">
          <SgpaPreviewCard sgpa={sgpa} />

          <InlineNote tone="info">
            <strong className="font-bold text-ink">Credit-weighted SGPA:</strong> O = 10, A+ = 9.5, A =
            9, B+ = 8, B = 7, C = 6, P = 5, F/FA/I/RA = 0. P/F courses and Live-in-Labs are excluded.
            Adjust a course below if AUMS lists different credits.
          </InlineNote>

          {hints.length > 0 ? (
            <ElectiveHintsCard
              branchLabel={branch}
              semesterLabel={semesterId === 'sem1' ? 'Semester 1' : 'Semester 2'}
              hints={hints}
            />
          ) : null}

          <div className="flex items-center justify-between gap-3 pt-1">
            <h2 className="eyebrow text-ink-variant">COURSES</h2>
            <span className="text-[11.5px] text-ink-variant">
              {entries.length === 1 ? '1 course' : `${entries.length} courses`}
            </span>
          </div>

          <div className="space-y-2.5">
            {entries.map((entry, index) => (
              <CourseCreditCard
                key={`${entry.courseCode}-${entry.grade}-${index}`}
                entry={entry}
                resolution={creditForEntry(entry, overrides || {})}
                onOverrideChange={onOverrideChange}
              />
            ))}
          </div>

          {sgpa ? (
            <p className="text-center text-[11.5px] text-muted">
              Letter grade from SGPA: {sgpa.letter} · estimated, pending official AUMS results.
            </p>
          ) : null}

          <div className="space-y-3 pt-2">
            <button
              type="button"
              onClick={onResetOverrides}
              disabled={!hasOverrides}
              className="btn-outline w-full"
            >
              Reset to curriculum credits
            </button>
            <button type="button" onClick={onDone} className="btn-primary w-full">
              Done
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
