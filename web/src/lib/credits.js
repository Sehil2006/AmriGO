// Credit-weighted SGPA calculator and a compact catalog of the AUMS course
// credits used by the demo data (mirrors the structure of the Android app's
// CurriculumCredits + GradeCalculator). Unknown codes fall back to 3 credits
// and can be overridden on the Course credits page.

export const DEFAULT_UNKNOWN_CREDITS = 3
export const MIN_OVERRIDE_CREDITS = 0
export const MAX_OVERRIDE_CREDITS = 20

const COURSES = {
  '19ENG111': { credits: 3, category: 'Core course' },
  '22ADM101': { credits: 2, category: 'Core course' },
  '22AVP103': { credits: 2, category: 'Core course' },
  '23AID101': { credits: 3, category: 'Core course' },
  '23AID201': { credits: 3, category: 'Core course' },
  '23AID431': { credits: 3, category: 'Professional elective' },
  '23BIO112': { credits: 3, category: 'Core course' },
  '23CHY115': { credits: 3, category: 'Core course' },
  '23CSE101': { credits: 4, category: 'Core course' },
  '23CSE102': { credits: 2, category: 'Core course' },
  '23CSE111': { credits: 4, category: 'Core course' },
  '23CSE201': { credits: 4, category: 'Core course' },
  '23CSE202': { credits: 4, category: 'Core course' },
  '23CSE203': { credits: 5, category: 'Core course' },
  '23CSE301': { credits: 4, category: 'Core course' },
  '23EEE103': { credits: 3, category: 'Core course' },
  '23EEE104': { credits: 3, category: 'Core course' },
  '23EEE184': { credits: 1, category: 'Core course' },
  '23ENG101': { credits: 3, category: 'Core course' },
  '23MAT106': { credits: 4, category: 'Core course' },
  '23MAT107': { credits: 4, category: 'Core course' },
  '23MAT112': { credits: 3, category: 'Core course' },
  '23MAT116': { credits: 4, category: 'Core course' },
  '23MAT117': { credits: 4, category: 'Core course' },
  '23MAT204': { credits: 3, category: 'Core course' },
  '23PHY104': { credits: 3, category: 'Core course' },
  '23PHY114': { credits: 3, category: 'Core course' },
  '23PHY115': { credits: 3, category: 'Core course' },
  '23PHY119': { credits: 3, category: 'Core course' },
  '23EEE101': { credits: 3, category: 'Core course' },
  '26AIE111': { credits: 4, category: 'Core course' },
  '26MAT121': { credits: 4, category: 'Core course' },
  '26CSE112': { credits: 2, category: 'Core course' },
  '26ENG101': { credits: 3, category: 'Core course' },
}

const EXCLUDED = {
  '19ENV300': 'P/F course',
  '19LAW300': 'P/F course',
  '23ENV300': 'P/F course',
  '23LAW300': 'P/F course',
  '23LIV390': 'Live-in-Labs',
  '23LIV490': 'Live-in-Labs',
  '23LSE201': 'P/F course',
  '26CCS201': 'P/F course',
}

// Amrita School of Computing B.Tech Regulations 2023, R.16.2.
// `RA` is kept as AUMS's portal label for a failed backlog.
const POINTS = {
  O: 10,
  'A+': 9.5,
  A: 9,
  'B+': 8,
  B: 7,
  C: 6,
  P: 5,
  F: 0,
  FA: 0,
  I: 0,
  RA: 0,
}

const BANDS = [
  ['O', 10],
  ['A+', 9.5],
  ['A', 9],
  ['B+', 8],
  ['B', 7],
  ['C', 6],
  ['P', 5],
]

const BACKLOG = new Set(['F', 'FA', 'RA'])
const INCOMPLETE = new Set(['I'])
const WITHHELD = new Set(['W'])

const ELECTIVE_HINTS = {
  'AI & DS': {
    3: [['Amrita Value Programme I', 1]],
    4: [['Elective 1', 3], ['Amrita Value Programme II', 1]],
    5: [['Elective 2', 3]],
    6: [['Elective 3', 3], ['Elective 4', 3], ['Elective 5', 3], ['Elective 6', 3]],
    7: [['Free Elective 1', 3], ['Free Elective 2', 3]],
  },
  'CSE AI': {
    3: [['Free Elective 1', 2], ['Amrita Values Program I', 1]],
    4: [['Amrita Values Program II', 1]],
    5: [['Professional Elective 1', 3]],
    6: [['Professional Elective 2', 3]],
    7: [['Professional Elective 3', 3], ['Professional Elective 4', 3], ['Free Elective 2', 3]],
  },
  'CSE CYS': {
    3: [['Amrita Value Programme I', 1]],
    4: [['Amrita Value Programme II', 1]],
    5: [['Humanities Elective', 2]],
    6: [['Professional Elective 1', 3]],
    7: [['Professional Elective 2', 3], ['Professional Elective 3', 3], ['Free Elective 1 - Management', 3]],
  },
  'CSE Core': {
    3: [['Amrita Value Programme I', 1]],
    4: [['Amrita Value Programme II', 1], ['Free Elective I', 2]],
    5: [['Professional Elective I', 3], ['Professional Elective II', 3]],
    6: [['Professional Elective III', 3]],
    7: [['Professional Elective IV', 3], ['Professional Elective V', 3], ['Professional Elective VI', 3], ['Free Elective II', 2]],
  },
  'CSE Quantum': {
    3: [['Amrita Value Programme I', 1]],
    4: [['Amrita Value Programme II', 1]],
    5: [['Professional Elective I', 3], ['Professional Elective II', 3]],
    6: [['Professional Elective III', 3]],
    7: [['Professional Elective IV', 3], ['Professional Elective V', 3], ['Professional Elective VI', 3], ['Free Elective I', 2]],
  },
}

export function normalizeCode(raw) {
  return String(raw || '')
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9]/g, '')
}

export function normalizeGrade(grade) {
  return String(grade || '').trim().toUpperCase()
}

export function pointsFor(grade) {
  const key = normalizeGrade(grade)
  return Object.prototype.hasOwnProperty.call(POINTS, key) ? POINTS[key] : null
}

export function isBacklog(grade) {
  return BACKLOG.has(normalizeGrade(grade))
}

export function isIncomplete(grade) {
  return INCOMPLETE.has(normalizeGrade(grade))
}

export function isWithheld(grade) {
  return WITHHELD.has(normalizeGrade(grade))
}

export function letterFor(sgpa) {
  const band = BANDS.find(([, min]) => sgpa >= min)
  return band ? band[0] : 'F'
}

export function formatOfficial(value) {
  return Number(value).toFixed(2)
}

export function formatSgpaValue(value) {
  return (Math.round((value + Number.EPSILON) * 100) / 100).toFixed(2)
}

export function excludedReasonFor(code) {
  return EXCLUDED[normalizeCode(code)] ?? null
}

export function creditForCode(rawCode, overrides = {}) {
  const code = normalizeCode(rawCode)
  const excludedReason = excludedReasonFor(code)
  const catalog = COURSES[code] ?? null
  const catalogCredits = catalog ? catalog.credits : null
  const category = catalog ? catalog.category : null
  const rawOverride = excludedReason == null ? overrides[code] : undefined
  const overrideCredits =
    rawOverride == null
      ? null
      : Math.min(MAX_OVERRIDE_CREDITS, Math.max(MIN_OVERRIDE_CREDITS, Number(rawOverride)))
  let resolvedCredits
  if (excludedReason != null) resolvedCredits = 0
  else if (overrideCredits != null) resolvedCredits = overrideCredits
  else if (catalogCredits != null) resolvedCredits = catalogCredits
  else resolvedCredits = DEFAULT_UNKNOWN_CREDITS
  const assumed = excludedReason == null && catalogCredits == null && overrideCredits == null
  return {
    code,
    catalogCredits,
    category,
    excludedReason,
    overrideCredits,
    resolvedCredits,
    assumed,
    gradeRecognized: true,
  }
}

export function creditForEntry(entry, overrides = {}) {
  const base = creditForCode(entry.courseCode, overrides)
  const grade = normalizeGrade(entry.grade)
  const excluded = base.excludedReason != null
  const points = pointsFor(grade)
  const withheld = !excluded && WITHHELD.has(grade)
  const incomplete = !excluded && INCOMPLETE.has(grade)
  const gradeRecognized = points != null
  const editable = base.excludedReason == null && gradeRecognized && !withheld
  return {
    ...base,
    gradeRecognized,
    withheld,
    incomplete,
    gradePoint: points,
    editable,
    locked: !editable,
    counted: editable && base.resolvedCredits > 0,
  }
}

export function weightedSgpa(entries, overrides = {}) {
  let weightedPoints = 0
  let totalCredits = 0
  let gradedCount = 0
  let passedCount = 0
  let backlogCount = 0
  const assumedCodes = []
  const withheldCodes = []
  const unsupportedCodes = []
  const incompleteCodes = []

  for (const entry of entries) {
    const resolution = creditForEntry(entry, overrides)
    if (resolution.excludedReason != null) continue
    const code = resolution.code || String(entry.courseCode || '').trim()
    if (resolution.withheld) {
      if (code && !withheldCodes.includes(code)) withheldCodes.push(code)
      continue
    }
    if (!resolution.gradeRecognized) {
      if (code && !unsupportedCodes.includes(code)) unsupportedCodes.push(code)
      continue
    }
    if (!resolution.counted) continue
    const points = resolution.gradePoint
    if (points == null) continue
    const credits = resolution.resolvedCredits
    weightedPoints += points * credits
    totalCredits += credits
    gradedCount += 1
    if (isBacklog(entry.grade)) backlogCount += 1
    else if (isIncomplete(entry.grade)) {
      if (code && !incompleteCodes.includes(code)) incompleteCodes.push(code)
    } else passedCount += 1
    if (resolution.assumed && code && !assumedCodes.includes(code)) assumedCodes.push(code)
  }

  if (gradedCount === 0 || totalCredits <= 0) return null
  const average = weightedPoints / totalCredits
  return {
    value: average,
    formatted: formatSgpaValue(average),
    letter: letterFor(average),
    gradedCount,
    passedCount,
    backlogCount,
    totalCredits,
    assumedCodes,
    withheldCodes,
    unsupportedCodes,
    incompleteCodes,
    hasAssumedCredits: assumedCodes.length > 0,
    isProvisional: withheldCodes.length > 0 || unsupportedCodes.length > 0,
  }
}

/** Backlog papers first, then course code ascending. */
export function sortForDisplay(entries) {
  return [...entries].sort((a, b) => {
    const ab = isBacklog(a.grade) ? 0 : 1
    const bb = isBacklog(b.grade) ? 0 : 1
    if (ab !== bb) return ab - bb
    return String(a.courseCode).toUpperCase().localeCompare(String(b.courseCode).toUpperCase())
  })
}

export function assumedCreditPrompt(codes) {
  const first = codes[0] || ''
  const extra = codes.length > 1 ? ` +${codes.length - 1} more` : ''
  return `Assuming 3 credits for ${first}${extra} · Tap to change`
}

export function sgpaWarningLines(sgpa) {
  if (!sgpa) return []
  const lines = []
  if (sgpa.withheldCodes.length > 0) {
    lines.push(`Withheld (W) on ${sgpa.withheldCodes.join(', ')} · check official result`)
  }
  if (sgpa.unsupportedCodes.length > 0) {
    lines.push(`Grade not in scale for ${sgpa.unsupportedCodes.join(', ')} · excluded`)
  }
  if (sgpa.incompleteCodes.length > 0) {
    lines.push(`Incomplete (I) on ${sgpa.incompleteCodes.join(', ')} · 0.0 grade points`)
  }
  if (sgpa.hasAssumedCredits) lines.push(assumedCreditPrompt(sgpa.assumedCodes))
  return lines
}

export function creditDetailLine(resolution) {
  if (resolution.excludedReason != null) {
    return `${resolution.excludedReason} · Excluded from SGPA`
  }
  if (resolution.withheld) return 'Withheld (W) · Grade point unavailable'
  if (!resolution.gradeRecognized) return 'Grade not in scale · Excluded from SGPA'
  if (resolution.incomplete) return 'Incomplete (I) · 0.0 grade points'
  let base
  if (resolution.assumed) base = `Not in catalog · Assumed ${resolution.resolvedCredits} credits`
  else if (resolution.catalogCredits == null) base = 'Not in catalog'
  else base = resolution.category || 'Catalog course'
  if (resolution.resolvedCredits === 0) return `${base} · Excluded from SGPA`
  if (resolution.overrideCredits != null && resolution.catalogCredits != null) {
    return `${base} · Custom`
  }
  return base
}

export function branchKeyFor(programBranch) {
  const raw = String(programBranch || '').trim().toUpperCase()
  if (!raw) return null
  const compact = raw.replace(/[^A-Z0-9]/g, '')
  if (raw.includes('CYBER') || compact.includes('CYS')) return 'CSE CYS'
  if (raw.includes('QUANTUM') || compact.includes('CSQ')) return 'CSE Quantum'
  if (
    raw.includes('DATA SCIENCE') ||
    raw.includes('AI & DS') ||
    raw.includes('AI&DS') ||
    /\bAID\b/.test(raw) ||
    /\bDS\b/.test(raw) ||
    compact.endsWith('DS')
  ) {
    return 'AI & DS'
  }
  if (
    raw.includes('ARTIFICIAL INTELLIGENCE') ||
    /\bAIE\b/.test(raw) ||
    /\bAIML\b/.test(raw) ||
    /\bAI\b/.test(raw)
  ) {
    return 'CSE AI'
  }
  if (raw.includes('COMPUTER SCIENCE') || /\bCSE\b/.test(raw)) return 'CSE Core'
  return null
}

export function semesterNumber(label) {
  const trimmed = String(label || '').trim().toUpperCase()
  if (!trimmed) return null
  const m = trimmed.match(/\b(\d{1,2})\b/)
  if (m) {
    const n = Number(m[1])
    if (n >= 1 && n <= 12) return n
  }
  const romans = [
    ['VIII', 8], ['VII', 7], ['VI', 6], ['IV', 4],
    ['V', 5], ['III', 3], ['II', 2], ['I', 1],
  ]
  const found = romans.find(([roman]) => new RegExp(`\\b${roman}\\b`).test(trimmed))
  return found ? found[1] : null
}

export function electiveHints(programBranch, semesterLabel) {
  const branch = branchKeyFor(programBranch)
  if (!branch) return []
  const sem = semesterNumber(semesterLabel)
  if (!sem) return []
  const rows = ELECTIVE_HINTS[branch]?.[sem] || []
  return rows.map(([title, credits]) => ({ title, credits }))
}
