// Shared formatting, date and attendance helpers for AmriGO Web.

export const DAY_MS = 24 * 60 * 60 * 1000
export const MONTHS = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
]

const pad2 = (n) => String(n).padStart(2, '0')

/** Same shape AUMS renders dates in: `4 Jan, 2027 10:10 AM`. */
export function formatPortalDate(ms) {
  const d = new Date(ms)
  let h = d.getHours()
  const ap = h >= 12 ? 'PM' : 'AM'
  h = h % 12 || 12
  return `${d.getDate()} ${MONTHS[d.getMonth()]}, ${d.getFullYear()} ${h}:${pad2(d.getMinutes())} ${ap}`
}

/** Parses `4 Jan, 2027 10:10 AM` (or the comma-less variant). */
export function parsePortalDate(raw) {
  if (!raw) return null
  const m = String(raw)
    .trim()
    .match(/^(\d{1,2})\s+([A-Za-z]{3,})\s*,?\s*(\d{4})\s+(\d{1,2}):(\d{2})\s*(AM|PM)$/i)
  if (!m) return null
  const day = Number(m[1])
  const monthIdx = MONTHS.findIndex((mo) => mo.toLowerCase() === m[2].slice(0, 3).toLowerCase())
  if (monthIdx < 0) return null
  const year = Number(m[3])
  let hour = Number(m[4]) % 12
  if (m[6].toUpperCase() === 'PM') hour += 12
  const minute = Number(m[5])
  return new Date(year, monthIdx, day, hour, minute, 0, 0).getTime()
}

export function startOfDay(ms) {
  const d = new Date(ms)
  d.setHours(0, 0, 0, 0)
  return d.getTime()
}

/** `4 Jan` */
export function dayLabel(ms) {
  const d = new Date(ms)
  return `${d.getDate()} ${MONTHS[d.getMonth()]}`
}

/** `10:10 AM` */
export function timeLabel(ms) {
  const d = new Date(ms)
  let h = d.getHours()
  const ap = h >= 12 ? 'PM' : 'AM'
  h = h % 12 || 12
  return `${h}:${pad2(d.getMinutes())} ${ap}`
}

export function greetingFor(ms) {
  const hour = new Date(ms).getHours()
  if (hour <= 11) return 'Good morning'
  if (hour <= 16) return 'Good afternoon'
  return 'Good evening'
}

/** `Due today · 11:59 PM`, `Due tomorrow · 11:59 PM`, `Due 4 Jan · 11:59 PM`. */
export function dueLabel(now, dueAt) {
  const days = Math.round((startOfDay(dueAt) - startOfDay(now)) / DAY_MS)
  const time = timeLabel(dueAt)
  if (days === 0) return `Due today · ${time}`
  if (days === 1) return `Due tomorrow · ${time}`
  return `Due ${dayLabel(dueAt)} · ${time}`
}

/** `just now`, `2 min ago`, `3 hrs ago`, `2 days ago`, `4 Jan`. */
export function elapsedLabel(now, timestamp) {
  const diff = Math.max(0, now - timestamp)
  const minutes = Math.floor(diff / 60000)
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes} min ago`
  if (minutes < 24 * 60) {
    const hours = Math.floor(minutes / 60)
    return `${hours} ${hours === 1 ? 'hr' : 'hrs'} ago`
  }
  if (minutes < 7 * 24 * 60) {
    const days = Math.floor(minutes / (24 * 60))
    return `${days} ${days === 1 ? 'day' : 'days'} ago`
  }
  return dayLabel(timestamp)
}

export function updatedLabel(now, timestamp) {
  if (!timestamp) return 'Not synced yet'
  return `Updated ${elapsedLabel(now, timestamp)}`
}

export function formatUpdated(ms) {
  if (!ms) return null
  const d = new Date(ms)
  return `Updated ${d.getDate()} ${MONTHS[d.getMonth()]}, ${timeLabel(ms)}`
}

export function formatClassCount(value) {
  if (value == null || Number.isNaN(value)) return '—'
  const rounded = Math.round(value * 10) / 10
  if (Math.abs(rounded - Math.round(rounded)) < 0.05) return String(Math.round(rounded))
  return rounded.toFixed(1)
}

export function fmtPercent(value) {
  if (value == null || Number.isNaN(value)) return '—'
  return `${value.toFixed(1)}%`
}

/** Port of ProgramBranchFormatter: `B-Tech2026 AIE` -> `B.Tech · AIE`. */
export function formatBranch(raw) {
  const trimmed = (raw || '').trim()
  if (!trimmed) return ''
  let text = trimmed.replace(/(?:19|20)\d{2}/g, ' ')
  const patterns = [
    [/\bb[\s.-]?tech\b/gi, 'B.Tech'],
    [/\bm[\s.-]?tech\b/gi, 'M.Tech'],
    [/\bb[\s.-]?sc\b/gi, 'B.Sc'],
    [/\bm[\s.-]?sc\b/gi, 'M.Sc'],
    [/\bb[\s.-]?com\b/gi, 'B.Com'],
    [/\bm[\s.-]?com\b/gi, 'M.Com'],
    [/\bb[\s.-]?ca\b/gi, 'BCA'],
    [/\bm[\s.-]?ca\b/gi, 'MCA'],
    [/\bb[\s.-]?ba\b/gi, 'BBA'],
    [/\bm[\s.-]?ba\b/gi, 'MBA'],
  ]
  patterns.forEach(([re, replacement]) => {
    text = text.replace(re, replacement)
  })
  const seen = new Set()
  const tokens = []
  text
    .split(/[\s·]+/)
    .map((t) => t.trim().replace(/^[.,-]+|[.,-]+$/g, ''))
    .filter(Boolean)
    .forEach((t) => {
      const token = t.charAt(0).toUpperCase() + t.slice(1)
      if (!seen.has(token)) {
        seen.add(token)
        tokens.push(token)
      }
    })
  return tokens.join(' · ')
}

export function initialsOf(name) {
  const parts = String(name || 'Student')
    .trim()
    .split(/\s+/)
    .filter(Boolean)
  if (parts.length === 0) return 'ST'
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase()
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
}

/* ------------------------------------------------------------------ */
/* Attendance rules (shared by Home and Attendance)                    */
/* ------------------------------------------------------------------ */

/** Weighted overall: attended / held across every row. */
export function weightedOverallPercentage(courses) {
  const held = courses.reduce((sum, c) => sum + (c.classesHeld ?? 0), 0)
  const attended = courses.reduce((sum, c) => sum + (c.classesAttended ?? 0), 0)
  if (held <= 0) return null
  return (attended / held) * 100
}

/** How many classes a course can still miss while staying at or above 75%. */
export function classesCanMiss(course) {
  const held = course.classesHeld
  const attended = course.classesAttended
  if (held == null || attended == null || held <= 0) return null
  const maxHeld = Math.floor((attended * 4) / 3)
  return Math.max(0, maxHeld - held)
}

/** Consecutive classes needed to bring a below-75% course back to 75%. */
export function classesNeededToRecover(course) {
  const held = course.classesHeld
  const attended = course.classesAttended
  if (held == null || attended == null) return 1
  return Math.max(1, Math.ceil(3 * held - 4 * attended))
}

export function severityFor(course) {
  const pct = course.percentage
  if (pct == null) return 'SAFE'
  if (pct < 75) return 'DANGER'
  const missable = classesCanMiss(course)
  return missable != null && missable <= 1 ? 'CAREFUL' : 'SAFE'
}

/** Round a percentage to one decimal, dropping trailing .0. */
export function roundPercentage(value) {
  if (value == null || Number.isNaN(value)) return null
  return Math.round(value * 10) / 10
}

/** Format a percentage value for display (e.g. "88.9%" or "89%"). */
export function formatPercentageValue(value) {
  if (value == null || Number.isNaN(value)) return '—'
  const rounded = roundPercentage(value)
  if (Math.abs(rounded - Math.round(rounded)) < 0.05) return `${Math.round(rounded)}%`
  return `${rounded.toFixed(1)}%`
}

export const SEVERITY_COLOR = {
  SAFE: '#A6CAD3',
  CAREFUL: '#E8C476',
  DANGER: '#F28B82',
}

export const SEVERITY_LABEL = {
  SAFE: 'Safe',
  CAREFUL: 'Careful',
  DANGER: 'Danger',
}

/** Worst severity across scored courses. */
export function worstSeverity(courses) {
  const states = courses
    .filter((c) => c.percentage != null && (c.classesHeld == null || c.classesHeld > 0))
    .map(severityFor)
  if (states.includes('DANGER')) return 'DANGER'
  if (states.includes('CAREFUL')) return 'CAREFUL'
  return 'SAFE'
}

export function sortCoursesByRisk(courses) {
  const rank = { DANGER: 0, CAREFUL: 1, SAFE: 2 }
  return [...courses].sort((a, b) => {
    const ra = rank[severityFor(a)] ?? 3
    const rb = rank[severityFor(b)] ?? 3
    if (ra !== rb) return ra - rb
    return (a.percentage ?? Number.MAX_VALUE) - (b.percentage ?? Number.MAX_VALUE)
  })
}

/** Home attendance summary mirroring HomeFeedBuilder.attendanceSummary. */
export function buildAttendanceSummary(report) {
  if (!report) return null
  const courses = report.courses || []
  const scored = courses.filter((c) => c.percentage != null)
  if (scored.length === 0 && report.overallPercentage == null) return null
  const low = scored.filter((c) => (c.percentage ?? 0) < 75)
  const close = scored.filter(
    (c) => (c.percentage ?? 0) >= 75 && (classesCanMiss(c) ?? Number.MAX_VALUE) <= 1,
  )
  const severity = low.length > 0 ? 'DANGER' : close.length > 0 ? 'CAREFUL' : 'SAFE'
  const overall =
    report.overallPercentage ??
    weightedOverallPercentage(courses) ??
    scored.reduce((s, c) => s + (c.percentage ?? 0), 0) / Math.max(1, scored.length)
  const held = courses.reduce((s, c) => s + (c.classesHeld ?? 0), 0)
  const attended = courses.reduce((s, c) => s + (c.classesAttended ?? 0), 0)
  const hasTotals = held > 0
  const missables = scored.map((c) => classesCanMiss(c)).filter((v) => v != null)
  return {
    overallPercentage: overall,
    severity,
    lowCourses: low,
    closeCourses: close,
    semesterLabel: report.semesterLabel,
    fetchedAt: report.fetchedAt,
    attendedClasses: hasTotals ? attended : null,
    heldClasses: hasTotals ? held : null,
    absentClasses: hasTotals ? Math.max(0, held - attended) : null,
    classesCanMiss: missables.length > 0 ? Math.min(...missables) : null,
  }
}

/** Plain-language line for Home's attendance card. */
export function attendanceSummaryLine(summary) {
  if (!summary) return ''
  if (summary.severity === 'DANGER') {
    const codes = summary.lowCourses.map((c) => c.code).join(', ')
    const count = summary.lowCourses.length
    return `${count} ${count === 1 ? 'course' : 'courses'} below 75% — ${codes}`
  }
  if (summary.severity === 'CAREFUL') {
    const codes = summary.closeCourses.map((c) => c.code).join(', ')
    const count = summary.closeCourses.length
    return `${count} ${count === 1 ? 'course' : 'courses'} close to the 75% limit — ${codes}`
  }
  return 'Every course is comfortably above the 75% minimum.'
}

/* ------------------------------------------------------------------ */
/* Site term ordering, dynamic Semester X labels & course code helper */
/* Mirrors android-src SiteTermOrder.kt and SiteTermSelection.kt.      */
/* ------------------------------------------------------------------ */

const MAX_SEMESTER = 12
const COURSE_CODE_RE = /^[0-9]{2}[A-Z]{2,}[0-9]{2,}[A-Z0-9]*$/i
const COURSE_CODE_TAIL_RE = /([0-9]{2}[A-Z]{2,}[0-9]{2,}[A-Z0-9]*)$/i

/** Extract just the subject code (e.g. `B.Tech..2026.R.AIE.2.22ADM111` -> `22ADM111`). */
export function extractCourseCode(siteOrTitle) {
  const siteCode =
    siteOrTitle && typeof siteOrTitle === 'object' ? String(siteOrTitle.courseCode || '').trim() : ''
  if (siteCode && COURSE_CODE_RE.test(siteCode)) return siteCode.toUpperCase()

  const rawTitle =
    siteOrTitle && typeof siteOrTitle === 'object'
      ? String(siteOrTitle.title || '').trim()
      : String(siteOrTitle || '').trim()
  if (!rawTitle) return ''

  const afterDot = rawTitle.split('.').pop()?.trim() || ''
  if (afterDot && COURSE_CODE_RE.test(afterDot)) return afterDot.toUpperCase()

  const match = COURSE_CODE_TAIL_RE.exec(rawTitle)
  if (match) return match[1].toUpperCase()

  return rawTitle
}

/** Parse numeric semester from labels like `Semester 2` or `2`. */
export function parseSemesterNumber(label) {
  if (!label) return null
  const m = /(\d+)/.exec(String(label))
  if (!m) return null
  const n = Number(m[1])
  return Number.isInteger(n) && n >= 1 && n <= MAX_SEMESTER ? n : null
}

/** Infer 4-digit admission/batch year from roll number (`U4CSE25001` -> 2026) or program (`B.Tech2026 AIE`). */
export function batchYearFromProfile({ rollNumber, programBranch } = {}) {
  const prog = String(programBranch || '')
  const progMatch = /\b(20\d{2})\b/.exec(prog) || /(20\d{2})/.exec(prog)
  if (progMatch) return Number(progMatch[1])

  const roll = String(rollNumber || '')
  // Standard Amrita roll numbers like AM.SC.U4CSE25001 encode the 2-digit admission year before the final 3 digits.
  const rollMatch = /[A-Z](\d{2})\d{3}\s*$/i.exec(roll.trim())
  if (rollMatch) {
    const yy = Number(rollMatch[1])
    if (yy >= 10 && yy <= 99) return 2000 + yy
  }
  return null
}

function termStartYear(title) {
  const m = /(\d{4})/.exec(String(title || ''))
  return m ? Number(m[1]) : null
}

function termParity(title) {
  const lower = String(title || '').toLowerCase()
  if (lower.includes('even')) return 'even'
  if (lower.includes('odd')) return 'odd'
  if (lower.includes('summer')) return 'summer'
  return null
}

function termRank(title) {
  const year = termStartYear(title)
  const parity = termParity(title)
  if (year == null || (parity !== 'odd' && parity !== 'even')) return null
  return year * 2 + (parity === 'even' ? 1 : 0)
}

function shortTermLabel(title) {
  const years = /(\d{4})\s*[-–]\s*(\d{2,4})/.exec(String(title || ''))
  const parity = termParity(title)
  if (!years || !parity) return String(title || '')
  const start = years[1]
  const endRaw = years[2]
  const end = endRaw.length === 2 ? endRaw : endRaw.slice(-2)
  const cap = parity.charAt(0).toUpperCase() + parity.slice(1)
  return `${start}-${end} ${cap}`
}

/** Order site terms newest-first (`2026-2027 Even Semester` before `2026-2027 Odd Semester`). */
export function orderSiteTerms(terms) {
  const parityRank = { summer: 0, even: 1, odd: 2 }
  return [...(terms || [])].sort((a, b) => {
    const ay = termStartYear(a?.title) ?? -Infinity
    const by = termStartYear(b?.title) ?? -Infinity
    if (by !== ay) return by - ay
    const ap = parityRank[termParity(a?.title)] ?? 99
    const bp = parityRank[termParity(b?.title)] ?? 99
    return ap - bp
  })
}

/**
 * Map raw AUMS term titles (`2026-2027 Odd Semester`, `2026-2027 Even Semester`)
 * to clean labels (`Semester 1`, `Semester 2`, ...).
 * Uses the student's batch/admission year first, falling back to Android's
 * currentSemesterLabel anchor logic, then short year labels.
 */
export function siteTermLabels(terms, { currentSemesterLabel, rollNumber, programBranch } = {}) {
  const ordered = orderSiteTerms(terms)
  const map = {}
  if (ordered.length === 0) return map

  const years = ordered.map((t) => termStartYear(t.title)).filter((y) => y != null)
  const batchYear = batchYearFromProfile({ rollNumber, programBranch }) ?? (years.length > 0 ? Math.min(...years) : null)
  if (batchYear != null) {
    let allMapped = true
    for (const term of ordered) {
      const startYear = termStartYear(term.title)
      const parity = termParity(term.title)
      if (startYear == null || (parity !== 'odd' && parity !== 'even')) {
        allMapped = false
        break
      }
      const num = (startYear - batchYear) * 2 + (parity === 'even' ? 2 : 1)
      if (num >= 1 && num <= MAX_SEMESTER) {
        map[term.title] = `Semester ${num}`
      } else {
        allMapped = false
        break
      }
    }
    if (allMapped) return map
  }

  // Fallback: mirror Android SiteTermSelection.chipLabels() relative to currentSemesterLabel.
  const currentNum = parseSemesterNumber(currentSemesterLabel)
  if (currentNum != null) {
    const wantedParity = currentNum % 2 === 0 ? 'even' : 'odd'
    const anchor = ordered.find((t) => termParity(t.title) === wantedParity) || ordered[0]
    const anchorRank = anchor ? termRank(anchor.title) : null
    for (const term of ordered) {
      const rank = termRank(term.title)
      const num = rank != null && anchorRank != null ? currentNum - (anchorRank - rank) : null
      map[term.title] = num != null && num >= 1 && num <= MAX_SEMESTER
        ? `Semester ${num}`
        : shortTermLabel(term.title)
    }
    return map
  }

  for (const term of ordered) {
    map[term.title] = shortTermLabel(term.title)
  }
  return map
}
