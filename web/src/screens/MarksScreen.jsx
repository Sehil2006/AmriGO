import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  CalendarIcon,
  ChevronLeftIcon,
  ChevronRightIcon,
  InfoIcon,
  ListIcon,
  WarningIcon,
} from '../components/Icons'
import {
  EmptyState,
  InlineNote,
  SemesterBar,
  SgpaMetaRow,
  Skeleton,
  cx,
} from '../components/ui'
import {
  formatOfficial,
  isBacklog,
  sgpaWarningLines,
  sortForDisplay,
  weightedSgpa,
} from '../lib/credits'
import { updatedLabel } from '../lib/format'
import { cachePaths, readCachedResponse } from '../lib/api'

function cellFor(component, courseIndex) {
  return (
    component.cells?.[courseIndex] || { display: '', value: null, status: 'EMPTY' }
  )
}

function entriesFor(components, courseIndex) {
  return components.map((component, componentIndex) => {
    const cell = cellFor(component, courseIndex)
    const isReported = cell.status === 'SCORE' || cell.status === 'OTHER'
    return { component, componentIndex, cell, isReported }
  })
}

const examTitle = (component, index) =>
  (component.examName || '').trim() || `Exam ${index + 1}`

const courseTitle = (course, index) =>
  (course?.code || '').trim() || `Course ${index + 1}`

function countsLine(courseCount, examCount) {
  const courses = courseCount === 1 ? '1 course' : `${courseCount} courses`
  const exams = examCount === 1 ? '1 exam' : `${examCount} exams`
  return `${courses} · ${exams}`
}

function detailCountsLine(reported, waiting) {
  if (reported === 0 && waiting === 0) return 'No marks yet'
  if (waiting === 0) return `${reported} reported`
  if (reported === 0) return `${waiting} waiting for marks`
  return `${reported} reported · ${waiting} waiting`
}

function componentMeta(component) {
  return [component.academicPeriod, component.examType]
    .map((v) => (v || '').trim())
    .filter(Boolean)
    .join(' · ')
}

function defaultCompareIndex(components) {
  const found = components.findIndex((c) => c.cells?.some((cell) => cell.status === 'SCORE'))
  return found >= 0 ? found : 0
}

function spokenValue(cell) {
  if (cell.status === 'NOT_PUBLISHED') return 'not published'
  if (cell.status === 'EMPTY') return 'no mark'
  return cell.display || 'no mark'
}

function SectionTitle({ children }) {
  return <h2 className="text-[15.5px] font-bold text-ink">{children}</h2>
}

function SummaryRow({ primary, secondary }) {
  return (
    <div>
      <div className="flex items-center justify-between gap-3 pb-2.5">
        <span className="text-[12.5px] text-ink">{primary}</span>
        {secondary ? <span className="text-[11px] text-ink-variant">{secondary}</span> : null}
      </div>
      <div className="h-px w-full bg-line-subtle" />
    </div>
  )
}

function NotPublishedBadge() {
  return (
    <span className="inline-flex whitespace-nowrap rounded-full border border-line bg-surface px-2.5 py-[3px] text-[11px] leading-tight text-ink-variant">
      Not published
    </span>
  )
}

function MarkValue({ cell }) {
  return (
    <span className="flex min-w-[72px] shrink-0 items-center justify-end text-right">
      {cell.status === 'SCORE' ? (
        <span className="font-display text-[19px] font-bold leading-none tabular-nums text-ink">
          {cell.display}
        </span>
      ) : cell.status === 'NOT_PUBLISHED' ? (
        <NotPublishedBadge />
      ) : cell.status === 'OTHER' ? (
        <span className="text-[14px] font-bold text-ink-variant">{cell.display || 'No mark'}</span>
      ) : (
        <span className="text-[12px] text-ink-variant">No mark</span>
      )}
    </span>
  )
}

function ViewHeader({ eyebrow, title, actionLabel, ActionIcon, onAction, backLabel, onBack }) {
  return (
    <div className="flex items-center gap-3">
      {onBack ? (
        <button
          type="button"
          onClick={onBack}
          aria-label={backLabel || 'Back'}
          className="icon-btn h-10 w-10 shrink-0"
        >
          <ChevronLeftIcon size={18} />
        </button>
      ) : null}
      <div className="min-w-0 flex-1">
        <p className="eyebrow text-accent">{eyebrow}</p>
        <h1 className="mt-1 font-display text-[28px] font-bold leading-[1.12] tracking-[-0.035em] text-ink sm:text-[32px]">
          {title}
        </h1>
      </div>
      {actionLabel && onAction ? (
        <button
          type="button"
          onClick={onAction}
          className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 rounded-full border border-line bg-panel px-3.5 text-[12.5px] font-bold text-ink transition hover:border-accent/45"
        >
          {ActionIcon ? <ActionIcon size={15} /> : null}
          {actionLabel}
        </button>
      ) : null}
    </div>
  )
}

function ScoreTile({ entry, courseCode, onCompare }) {
  const name = examTitle(entry.component, entry.componentIndex)
  const cell = entry.cell
  return (
    <button
      type="button"
      onClick={() => onCompare(entry.componentIndex)}
      aria-label={`${courseCode}, ${name}: ${spokenValue(cell)}. Compare across courses`}
      className="flex min-h-[68px] flex-col justify-between gap-2 rounded-[14px] border border-line-subtle bg-surface px-3 py-3 text-left transition hover:border-accent/40 active:scale-[0.985]"
    >
      <span className="line-clamp-1 text-[11px] text-ink-variant">{name}</span>
      <span className="font-display text-[20px] font-bold leading-none tabular-nums text-ink">
        {cell.display}
      </span>
    </button>
  )
}

function CourseCard({ course, index, components, onOpen, onCompare }) {
  const code = courseTitle(course, index)
  const entries = entriesFor(components, index)
  const reported = entries.filter((e) => e.isReported)
  const notPublished = entries.filter((e) => e.cell.status === 'NOT_PUBLISHED')

  return (
    <article className="rounded-[24px] border border-line bg-panel p-4">
      <div className="flex items-center justify-between gap-2">
        <h3 className="min-w-0 truncate font-display text-[17px] font-bold tracking-[-0.02em] text-ink">
          {code}
        </h3>
        <button
          type="button"
          onClick={onOpen}
          aria-label={`Show every exam for ${code}`}
          className="-mr-1 inline-flex min-h-[40px] shrink-0 items-center gap-0.5 rounded-full pl-2 pr-1 text-[12.5px] font-bold text-accent transition hover:bg-accent/10"
        >
          Details
          <ChevronRightIcon size={17} />
        </button>
      </div>

      {reported.length > 0 ? (
        <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-3">
          {reported.map((entry) => (
            <ScoreTile
              key={entry.componentIndex}
              entry={entry}
              courseCode={code}
              onCompare={onCompare}
            />
          ))}
        </div>
      ) : null}

      {reported.length === 0 && notPublished.length === 0 ? (
        <p className="mt-2.5 text-[12.5px] text-ink-variant">No marks yet</p>
      ) : null}

      {notPublished.length > 0 ? (
        <div className="mt-3 flex items-center gap-2">
          <NotPublishedBadge />
          <span className="min-w-0 flex-1 truncate text-[11px] text-ink-variant">
            {notPublished.length === 1
              ? examTitle(notPublished[0].component, notPublished[0].componentIndex)
              : `${notPublished.length} exams`}
          </span>
        </div>
      ) : null}
    </article>
  )
}

function ExamPanel({ entries, courseCode }) {
  return (
    <div className="rounded-[24px] border border-line bg-panel px-4">
      {entries.map((entry, index) => {
        const name = examTitle(entry.component, entry.componentIndex)
        return (
          <div
            key={entry.componentIndex}
            className={cx(
              'flex min-h-[54px] items-center justify-between gap-3 py-2.5',
              index > 0 && 'border-t border-line-subtle',
            )}
            aria-label={`${courseCode}, ${name}: ${spokenValue(entry.cell)}`}
          >
            <span className="min-w-0 text-[14px] text-ink">{name}</span>
            <MarkValue cell={entry.cell} />
          </div>
        )
      })}
    </div>
  )
}

function ComparePanel({ component, courses }) {
  const examName = examTitle(component, 0)
  return (
    <div className="rounded-[24px] border border-line bg-panel px-4">
      {courses.map((course, index) => {
        const code = courseTitle(course, index)
        const cell = cellFor(component, index)
        return (
          <div
            key={`${code}-${index}`}
            className={cx(
              'flex min-h-[54px] items-center justify-between gap-3 py-2.5',
              index > 0 && 'border-t border-line-subtle',
            )}
            aria-label={`${code}, ${examName}: ${spokenValue(cell)}`}
          >
            <span className="min-w-0 truncate text-[15px] font-bold text-ink">{code}</span>
            <MarkValue cell={cell} />
          </div>
        )
      })}
    </div>
  )
}

function GradeTagPill({ tag }) {
  const official = tag === 'official'
  return (
    <span
      className={cx(
        'inline-flex shrink-0 items-center rounded-full border px-1.5 py-[1px] text-[9px] font-bold leading-[13px] tracking-wide',
        official
          ? 'border-accent/25 bg-accent/15 text-accent'
          : 'border-ink-variant/20 bg-ink-variant/10 text-ink-variant',
      )}
    >
      {tag}
    </span>
  )
}

function GradeSummaryCard({
  label,
  tag,
  value,
  meta,
  caption,
  prompt,
  showChevron = false,
  onClick,
}) {
  const Tag = onClick ? 'button' : 'div'
  return (
    <Tag
      type={onClick ? 'button' : undefined}
      onClick={onClick}
      className={cx(
        'flex h-full min-w-0 flex-col rounded-[22px] border border-line bg-panel px-3 py-3.5 text-left transition',
        onClick && 'hover:border-accent/45 active:scale-[0.99]',
      )}
    >
      <div className="flex items-center gap-1.5">
        <span className="font-display text-[20px] font-bold leading-none tracking-[-0.02em] text-ink">
          {label}
        </span>
        {tag ? <GradeTagPill tag={tag} /> : null}
      </div>
      <div className="mt-2.5 flex items-center justify-between gap-1">
        <span className="font-display text-[27px] font-bold leading-none tracking-[-0.035em] text-ink">
          {value}
        </span>
        {showChevron ? <ChevronRightIcon size={16} className="shrink-0 text-ink-variant" /> : null}
      </div>
      <div className="mt-2.5 min-w-0 flex-1">
        {meta ? (
          <SgpaMetaRow compact courses={meta.courses} credits={meta.credits} />
        ) : caption ? (
          <p className="text-[10.5px] leading-snug text-ink-variant">{caption}</p>
        ) : null}
        {prompt ? (
          <p className="mt-1.5 whitespace-pre-line text-[10px] leading-snug text-warning">{prompt}</p>
        ) : null}
      </div>
    </Tag>
  )
}

function BacklogBanner({ backlogs }) {
  const first = backlogs[0]
  const name = (first.courseName || '').trim() || first.courseCode
  const code = (first.courseCode || '').trim()
  const label = [name, code ? `(${code})` : null].filter(Boolean).join(' ')
  const count = backlogs.length
  const title = count === 1 ? '1 backlog paper' : `${count} backlog papers`
  const detail =
    count === 1
      ? `${label} needs a supplementary exam to clear`
      : `${label} and ${count - 1} more need a supplementary exam to clear`
  return (
    <div
      role="status"
      className="flex items-start gap-3 rounded-[24px] border border-danger/35 bg-danger/[0.08] px-4 py-3 text-danger"
    >
      <WarningIcon size={18} className="mt-0.5 shrink-0" />
      <div className="min-w-0 flex-1">
        <p className="text-[14.5px] font-bold">{title}</p>
        <p className="mt-0.5 text-[12.5px] leading-relaxed text-ink-variant">{detail}</p>
      </div>
    </div>
  )
}

function GradeCard({ entry }) {
  const code = (entry.courseCode || '').trim() || 'Course'
  const name = (entry.courseName || '').trim()
  const grade = (entry.grade || '').trim()
  const backlog = isBacklog(grade)
  const meta = [entry.type, entry.academicTermPeriod]
    .map((v) => (v || '').trim())
    .filter(Boolean)
    .join(' · ')

  return (
    <article
      className="flex items-center gap-3 rounded-[24px] border bg-panel px-4 py-4"
      style={{ borderColor: backlog ? 'rgba(242,139,130,0.40)' : '#2F3A3F' }}
      aria-label={`${code}${name ? `, ${name}` : ''}: ${grade ? `grade ${grade}` : 'no grade'}${backlog ? ', backlog' : ''}`}
    >
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
          <h3 className="font-display text-[16.5px] font-bold tracking-[-0.01em] text-ink">{code}</h3>
          {backlog ? (
            <span className="inline-flex items-center gap-1 rounded-full border border-danger/35 bg-danger/15 px-2 py-0.5 text-[10.5px] font-bold leading-none text-danger">
              <WarningIcon size={11} />
              Backlog
            </span>
          ) : null}
        </div>
        {name ? <p className="mt-1 text-[12.5px] leading-snug text-ink-variant">{name}</p> : null}
        {meta ? <p className="mt-1 text-[11px] text-muted">{meta}</p> : null}
      </div>
      <div
        className={cx(
          'flex min-h-[54px] min-w-[62px] shrink-0 items-center justify-center rounded-2xl border px-3 py-2',
          backlog
            ? 'border-danger/35 bg-danger/[0.12] text-danger'
            : 'border-line-subtle bg-surface text-ink',
        )}
      >
        <span className="font-display text-[24px] font-bold leading-none">{grade || '—'}</span>
      </div>
    </article>
  )
}

function GradesSection({ report, now, overrides, onOpenCredits, semesterId }) {
  const entries = report?.entries || []
  const isEmpty = entries.length === 0
  const sgpa = useMemo(() => weightedSgpa(entries, overrides), [entries, overrides])
  const sorted = useMemo(() => sortForDisplay(entries), [entries])
  const backlogs = sorted.filter((entry) => isBacklog(entry.grade))

  const officialCgpa = report?.officialCgpa > 0 ? report.officialCgpa : null
  const officialSgpa = report?.officialSgpa ?? null

  const promptLines = sgpa ? sgpaWarningLines(sgpa) : []
  const promptText = promptLines.length ? promptLines.join('\n') : null

  return (
    <div className="space-y-4">
      <ViewHeader eyebrow="GRADE REPORT" title={(report?.semesterLabel || 'Grades').trim() || 'Grades'} />

      {isEmpty ? (
        <div className="rounded-[24px] border border-line bg-panel">
          <EmptyState
            icon={ListIcon}
            title="No grades published yet"
            body="No published grades were found for your account. Choose another semester above or check again later."
          />
        </div>
      ) : (
        <>
          <SummaryRow
            primary={
              entries.length === 1 ? '1 course' : `${entries.length} courses`
            }
            secondary={updatedLabel(now, report.fetchedAt)}
          />

          {officialCgpa != null || officialSgpa != null || sgpa != null ? (
            <div className="grid grid-cols-2 items-stretch gap-3">
              {officialCgpa != null ? (
                <GradeSummaryCard
                  label="CGPA"
                  tag="official"
                  value={formatOfficial(officialCgpa)}
                  caption="Published by AUMS"
                />
              ) : null}
              {officialSgpa != null ? (
                <GradeSummaryCard
                  label="SGPA"
                  tag="official"
                  value={formatOfficial(officialSgpa)}
                />
              ) : sgpa != null ? (
                <GradeSummaryCard
                  label="SGPA"
                  tag="expected"
                  value={sgpa.formatted}
                  meta={{ courses: sgpa.gradedCount, credits: sgpa.totalCredits }}
                  prompt={promptText}
                  showChevron
                  onClick={() => onOpenCredits(semesterId)}
                />
              ) : null}
            </div>
          ) : null}

          {backlogs.length > 0 ? <BacklogBanner backlogs={backlogs} /> : null}

          <div className="space-y-3">
            <SectionTitle>Course grades</SectionTitle>
            {sorted.map((entry, index) => (
              <GradeCard key={`${entry.courseCode}-${entry.grade}-${index}`} entry={entry} />
            ))}
          </div>

          {sgpa ? (
            <InlineNote tone="info" icon={InfoIcon}>
              <strong className="font-bold text-ink">How SGPA is estimated:</strong> each grade point is
              weighted by the course credits ({sgpa.totalCredits} credits across {sgpa.gradedCount}{' '}
              {sgpa.gradedCount === 1 ? 'course' : 'courses'}). Tap the SGPA card to adjust credits.
              {sgpa.hasAssumedCredits ? ` Assuming 3 credits for some courses · Tap to change.` : ''}
            </InlineNote>
          ) : null}
        </>
      )}
    </div>
  )
}

function MarksSection({ report, now, openCourse, setOpenCourse, openExam, setOpenExam }) {
  const courses = report.courses || []
  const components = report.components || []
  const isEmpty = courses.length === 0 && components.length === 0

  const courseIndex = openCourse != null && openCourse < courses.length ? openCourse : null
  const examIndex = openExam != null && openExam < components.length ? openExam : null

  let header
  if (courseIndex != null) {
    header = (
      <ViewHeader
        eyebrow="EXAM DETAILS"
        title={courseTitle(courses[courseIndex], courseIndex)}
        onBack={() => setOpenCourse(null)}
        backLabel="Back to all courses"
      />
    )
  } else if (examIndex != null) {
    header = (
      <ViewHeader
        eyebrow="EXAM RESULTS"
        title="Compare"
        actionLabel="All courses"
        ActionIcon={ChevronLeftIcon}
        onAction={() => setOpenExam(null)}
      />
    )
  } else {
    header = (
      <ViewHeader
        eyebrow="EXAM RESULTS"
        title={(report.semesterLabel || 'Marks').trim() || 'Marks'}
        actionLabel={isEmpty ? null : 'Compare'}
        ActionIcon={ListIcon}
        onAction={
          isEmpty
            ? null
            : () => {
                setOpenCourse(null)
                setOpenExam(defaultCompareIndex(components))
              }
        }
      />
    )
  }

  if (isEmpty) {
    return (
      <div className="space-y-4">
        {header}
        <div className="rounded-[24px] border border-line bg-panel">
          <EmptyState
            icon={CalendarIcon}
            title="No marks published yet"
            body="No published marks were found for this account. Choose another semester above or check again later."
          />
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-4">
      {header}
      <SummaryRow
        primary={courseIndex != null
          ? detailCountsLine(
              entriesFor(components, courseIndex).filter((e) => e.isReported).length,
              entriesFor(components, courseIndex).filter((e) => !e.isReported).length,
            )
          : countsLine(courses.length, components.length)
        }
        secondary={updatedLabel(now, report.fetchedAt)}
      />

      {courseIndex != null ? (
        <CourseDetail
          courseCode={courseTitle(courses[courseIndex], courseIndex)}
          entries={entriesFor(components, courseIndex)}
        />
      ) : examIndex != null ? (
        <div className="space-y-3">
          <SectionTitle>Choose an exam</SectionTitle>
          <div className="no-scrollbar -mx-1 flex gap-2 overflow-x-auto px-1 pb-1">
            {components.map((component, index) => {
              const selected = index === examIndex
              return (
                <button
                  key={index}
                  type="button"
                  onClick={() => setOpenExam(index)}
                  aria-pressed={selected}
                  className={cx(
                    'inline-flex min-h-[40px] shrink-0 items-center whitespace-nowrap rounded-full border px-4 text-[12.5px] font-bold transition',
                    selected
                      ? 'border-accent bg-accent text-accent-deep'
                      : 'border-line bg-panel text-ink-variant hover:border-accent/40 hover:text-ink',
                  )}
                >
                  {examTitle(component, index)}
                </button>
              )
            })}
          </div>

          <div className="pt-1">
            <h2 className="font-display text-[19px] font-bold tracking-[-0.02em] text-ink">
              {examTitle(components[examIndex], examIndex)}
            </h2>
            {componentMeta(components[examIndex]) ? (
              <p className="mt-1 text-[11.5px] text-ink-variant">
                {componentMeta(components[examIndex])}
              </p>
            ) : null}
          </div>
          <ComparePanel component={components[examIndex]} courses={courses} />
        </div>
      ) : (
        <div className="space-y-3">
          <SectionTitle>All courses</SectionTitle>
          {courses.map((course, index) => (
            <CourseCard
              key={`${courseTitle(course, index)}-${index}`}
              course={course}
              index={index}
              components={components}
              onOpen={() => {
                setOpenExam(null)
                setOpenCourse(index)
              }}
              onCompare={(componentIndex) => {
                setOpenCourse(null)
                setOpenExam(componentIndex)
              }}
            />
          ))}
        </div>
      )}
    </div>
  )
}

function CourseDetail({ courseCode, entries }) {
  const reported = entries.filter((e) => e.isReported)
  const waiting = entries.filter((e) => !e.isReported)
  if (entries.length === 0) {
    return (
      <div className="rounded-[24px] border border-line bg-panel p-4 text-[14px] text-ink-variant">
        No marks yet
      </div>
    )
  }
  return (
    <div className="space-y-4">
      {reported.length > 0 ? (
        <div className="space-y-2.5">
          <SectionTitle trailing={`${reported.length} of ${entries.length}`}>REPORTED MARKS</SectionTitle>
          <ExamPanel entries={reported} courseCode={courseCode} />
        </div>
      ) : null}
      {waiting.length > 0 ? (
        <div className="space-y-2.5">
          <SectionTitle trailing={`${waiting.length} of ${entries.length}`}>WAITING FOR MARKS</SectionTitle>
          <ExamPanel entries={waiting} courseCode={courseCode} />
        </div>
      ) : null}
    </div>
  )
}

export default function MarksScreen({
  fetchMarksSemesters,
  fetchMarksReport,
  fetchGradesReport,
  intent,
  overrides,
  onOpenCredits,
}) {
  const initialSemCache = useMemo(() => readCachedResponse(cachePaths.marksSemesters()), [])
  const initialSems = initialSemCache?.data?.semesters || []
  const initialSelId = initialSemCache?.data?.selectedId || initialSems[0]?.id || null
  const initialSelLabel = initialSems.find((s) => s.id === initialSelId)?.label || 'Marks'
  const initialMarksCache = useMemo(
    () => (initialSelId ? readCachedResponse(cachePaths.marksReport(initialSelId, initialSelLabel)) : null),
    [initialSelId, initialSelLabel]
  )
  const initialGradesCache = useMemo(
    () => (initialSelId ? readCachedResponse(cachePaths.gradesReport(initialSelId, initialSelLabel)) : null),
    [initialSelId, initialSelLabel]
  )

  const [semesterId, setSemesterId] = useState(initialSelId)
  const [semesterLabel, setSemesterLabel] = useState(initialSelLabel)
  const [semesters, setSemesters] = useState(initialSems)
  const [section, setSection] = useState('marks')
  const [openCourse, setOpenCourse] = useState(null)
  const [openExam, setOpenExam] = useState(null)
  const [marksReport, setMarksReport] = useState(initialMarksCache?.data || null)
  const [gradesReport, setGradesReport] = useState(initialGradesCache?.data || null)
  const [loading, setLoading] = useState(!initialMarksCache?.data && !initialGradesCache?.data)
  const [switching, setSwitching] = useState(false)
  const [staleWarning, setStaleWarning] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    if (!intent) return
    if (intent.section === 'marks' || intent.section === 'grades') {
      setSection(intent.section)
    }
  }, [intent?.nonce])

  useEffect(() => {
    setOpenCourse(null)
    setOpenExam(null)
  }, [semesterId, section])

  const loadReports = useCallback(async (id, label, { isSwitch = false, force = false } = {}) => {
    if (!id) return
    const mCache = readCachedResponse(cachePaths.marksReport(id, label))
    const gCache = readCachedResponse(cachePaths.gradesReport(id, label))
    const hasCached = Boolean(mCache?.data || gCache?.data)
    if (hasCached && !force) {
      if (mCache?.data) setMarksReport(mCache.data)
      if (gCache?.data) setGradesReport(gCache.data)
      setLoading(false)
      setError(null)
    }
    if (isSwitch) setSwitching(!hasCached || force)
    setStaleWarning(null)
    try {
      const opts = force ? { force: true } : {}
      const [mRes, gRes] = await Promise.allSettled([
        fetchMarksReport(id, label, opts),
        fetchGradesReport(id, label, opts),
      ])
      if (mRes.status === 'fulfilled' && mRes.value.ok && mRes.value.data) {
        setMarksReport(mRes.value.data)
      } else if (mRes.status === 'rejected' && !mCache?.data) {
        setMarksReport(null)
      }
      if (gRes.status === 'fulfilled' && gRes.value.ok && gRes.value.data) {
        setGradesReport(gRes.value.data)
      } else if (gRes.status === 'rejected' && !gCache?.data) {
        setGradesReport(null)
      }
      if (mRes.status === 'rejected' && gRes.status === 'rejected') {
        if (hasCached) {
          setStaleWarning("Couldn't refresh — showing last saved data")
        } else {
          setError(mRes.reason?.message || gRes.reason?.message || 'Failed to load marks/grades')
        }
      } else if (mRes.status === 'rejected' || gRes.status === 'rejected') {
        setStaleWarning("Couldn't refresh part of your results — showing last saved data")
      }
    } finally {
      setSwitching(false)
      setLoading(false)
    }
  }, [fetchMarksReport, fetchGradesReport])

  const loadData = useCallback(async (force = false) => {
    const cachedSems = readCachedResponse(cachePaths.marksSemesters())
    if (cachedSems?.data?.semesters?.length && !force) {
      const sems = cachedSems.data.semesters
      const selected = cachedSems.data.selectedId || sems[0]?.id
      const label = sems.find((s) => s.id === selected)?.label || 'Semester 1'
      setSemesters(sems)
      setSemesterId(selected)
      setSemesterLabel(label)
      loadReports(selected, label, { force: false })
      fetchMarksSemesters().then((res) => {
        if (res.ok && res.data?.semesters) setSemesters(res.data.semesters)
      }).catch(() => {})
      return
    }
    if (!marksReport && !gradesReport) setLoading(true)
    setError(null)
    setStaleWarning(null)
    try {
      const mSemRes = await fetchMarksSemesters(force ? { force: true } : {})
      if (mSemRes.ok && mSemRes.data?.semesters) {
        const sems = mSemRes.data.semesters
        setSemesters(sems)
        const selected = mSemRes.data.selectedId || sems[0]?.id
        const label = sems.find((s) => s.id === selected)?.label || 'Semester 1'
        setSemesterId(selected)
        setSemesterLabel(label)
        await loadReports(selected, label, { force })
      }
    } catch (err) {
      if (marksReport || gradesReport) {
        setStaleWarning("Couldn't refresh — showing last saved data")
      } else {
        setError(err.message || 'Failed to load marks/grades')
      }
    } finally {
      setLoading(false)
    }
  }, [fetchMarksSemesters, loadReports])

  useEffect(() => {
    loadData(false)
  }, [loadData])

  const handleSelectSemester = useCallback((id) => {
    if (id === semesterId) return
    const s = semesters.find((x) => x.id === id)
    const label = s?.label || `Semester ${id}`
    setSemesterId(id)
    setSemesterLabel(label)
    loadReports(id, label, { isSwitch: true, force: false })
  }, [semesterId, semesters, loadReports])

  const handleRetry = useCallback(() => {
    if (semesterId) loadReports(semesterId, semesterLabel, { isSwitch: true, force: true })
    else loadData(true)
  }, [semesterId, semesterLabel, loadReports, loadData])

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-[1000px] space-y-4">
        <Skeleton className="h-10 w-64 rounded-full" />
        <Skeleton className="h-9 w-48" />
        <Skeleton className="h-[136px] rounded-[24px]" />
        <Skeleton className="h-[136px] rounded-[24px]" />
      </div>
    )
  }

  if (error) {
    return (
      <div className="mx-auto w-full max-w-[1000px]">
        <SemesterBar options={semesters} selectedId={semesterId} onSelect={handleSelectSemester} label="SEMESTER" />
        <div className="card mt-5">
          <EmptyState icon={WarningIcon} title="Unable to load marks" body={error} action={<button type="button" className="btn-primary" onClick={handleRetry}>Retry</button>} />
        </div>
      </div>
    )
  }

  const activeReport = section === 'marks' ? marksReport : gradesReport

  return (
    <div className={cx("mx-auto w-full max-w-[1000px] transition-opacity", switching && "opacity-60")}>
      <SemesterBar
        options={semesters}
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
      <div className="no-scrollbar mt-4 flex items-center justify-between gap-3">
        <span className="eyebrow text-ink-variant">RESULT TYPE</span>
        <div className="inline-grid grid-cols-2 gap-1 rounded-full border border-line bg-panel p-1">
          {[
            { id: 'marks', label: 'Marks' },
            { id: 'grades', label: 'Grades' },
          ].map((item) => {
            const active = section === item.id
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setSection(item.id)}
                aria-pressed={active}
                className={cx(
                  'min-h-[36px] rounded-full px-5 text-[13px] font-bold transition-colors',
                  active ? 'bg-accent text-accent-deep' : 'text-ink-variant hover:text-ink',
                )}
              >
                {item.label}
              </button>
            )
          })}
        </div>
      </div>

      <div className="mt-5">
        {section === 'marks' ? (
          marksReport ? (
            <MarksSection
              report={marksReport}
              now={Date.now()}
              openCourse={openCourse}
              setOpenCourse={setOpenCourse}
              openExam={openExam}
              setOpenExam={setOpenExam}
            />
          ) : (
            <div className="space-y-4">
              <ViewHeader eyebrow="EXAM RESULTS" title="Marks" />
              <div className="rounded-[24px] border border-line bg-panel">
                <EmptyState icon={CalendarIcon} title="No marks published yet" body="Choose another semester above." />
              </div>
            </div>
          )
        ) : (
          activeReport ? (
            <GradesSection
              report={activeReport}
              now={Date.now()}
              overrides={overrides}
              onOpenCredits={onOpenCredits}
              semesterId={semesterId}
            />
          ) : (
            <div className="space-y-4">
              <ViewHeader eyebrow="GRADE REPORT" title="Grades" />
              <div className="rounded-[24px] border border-line bg-panel">
                <EmptyState icon={ListIcon} title="No grades published yet" body="Choose another semester above." />
              </div>
            </div>
          )
        )}
      </div>
    </div>
  )
}
