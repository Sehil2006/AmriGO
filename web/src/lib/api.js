// API client for AmriGO Web.
// All requests go through /api/* serverless functions that proxy to
// https://aumsam.amrita.edu. Session cookies are stored in localStorage and
// sent via X-Portal-Cookies (browsers forbid setting Cookie on fetch requests).
//
// Two-tier Stale-While-Revalidate (SWR) cache:
//   - Fast in-memory Map + localStorage persisted per username + path/semester
//   - Screens call readCachedResponse(path) to paint cached data in 0ms while
//     revalidating in the background
//   - Concurrent identical GETs are deduplicated
//   - Everything is cleared cleanly on logout

const COOKIE_KEY = 'amrigo.web.v1.cookies'
const CACHE_USER_KEY = 'amrigo.web.v1.cache-user'
const SWR_PREFIX = 'amrigo.web.v1.swr.'
const SOFT_TTL_MS = 3 * 60_000    // 3 min: skip re-fetching on tab switches unless forced
const HARD_TTL_MS = 24 * 60 * 60 * 1000 // 24 h: still usable as stale-while-revalidate

const memoryCache = new Map() // scopedKey -> { savedAt, value }
const inflightRequests = new Map() // scopedKey -> Promise

function safeStorageGet(key) {
  try {
    return typeof localStorage !== 'undefined' ? localStorage.getItem(key) : null
  } catch {
    return null
  }
}

function safeStorageSet(key, value) {
  try {
    if (typeof localStorage !== 'undefined') localStorage.setItem(key, value)
  } catch {
    // Ignore quota / private browsing errors
  }
}

function safeStorageRemove(key) {
  try {
    if (typeof localStorage !== 'undefined') localStorage.removeItem(key)
  } catch {
    // ignore
  }
}

let activeUser = safeStorageGet(CACHE_USER_KEY) || 'anon'

export function getApiCacheUser() {
  return activeUser && activeUser !== 'anon' ? activeUser : ''
}

export function setApiCacheUser(username) {
  const clean = String(username || '').trim().toLowerCase() || 'anon'
  if (clean !== activeUser) {
    memoryCache.clear()
    inflightRequests.clear()
    activeUser = clean
  }
  safeStorageSet(CACHE_USER_KEY, clean)
}

function scopedKey(path) {
  return `${SWR_PREFIX}${activeUser}:${path}`
}

/** Clear all SWR cache entries across memory and localStorage (called on logout). */
export function clearApiCache() {
  memoryCache.clear()
  inflightRequests.clear()
  try {
    if (typeof localStorage !== 'undefined') {
      const toRemove = []
      for (let i = 0; i < localStorage.length; i += 1) {
        const k = localStorage.key(i)
        if (k && k.startsWith(SWR_PREFIX)) toRemove.push(k)
      }
      toRemove.forEach((k) => localStorage.removeItem(k))
    }
  } catch {
    // ignore
  }
  safeStorageRemove(CACHE_USER_KEY)
}

export function getStoredCookies() {
  return safeStorageGet(COOKIE_KEY) || ''
}

export function storeCookies(cookies) {
  if (cookies) safeStorageSet(COOKIE_KEY, cookies)
}

export function clearCookies() {
  clearApiCache()
  safeStorageRemove(COOKIE_KEY)
  if (typeof fetch === 'function') {
    fetch('/api/session', { method: 'DELETE' }).catch(() => {})
  }
}

/** Read a cached GET entry synchronously (returns `{ ok, status, data, savedAt, stale }` or null). */
export function readCachedResponse(path) {
  const key = scopedKey(path)
  const mem = memoryCache.get(key)
  if (mem && Date.now() - mem.savedAt < HARD_TTL_MS) {
    return { ...mem.value, savedAt: mem.savedAt, stale: Date.now() - mem.savedAt > SOFT_TTL_MS }
  }
  const raw = safeStorageGet(key)
  if (!raw) return null
  try {
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed.savedAt !== 'number' || !parsed.data) return null
    if (Date.now() - parsed.savedAt > HARD_TTL_MS) {
      safeStorageRemove(key)
      return null
    }
    const entry = { ok: true, status: 200, data: parsed.data }
    memoryCache.set(key, { savedAt: parsed.savedAt, value: entry })
    return { ...entry, savedAt: parsed.savedAt, stale: Date.now() - parsed.savedAt > SOFT_TTL_MS }
  } catch {
    safeStorageRemove(key)
    return null
  }
}

function writeCachedResponse(path, data) {
  const key = scopedKey(path)
  const savedAt = Date.now()
  // Strip session cookies before persisting cached API payload to localStorage.
  const sanitized = data && typeof data === 'object' ? { ...data } : data
  if (sanitized && typeof sanitized === 'object' && 'cookies' in sanitized) {
    delete sanitized.cookies
  }
  const entry = { ok: true, status: 200, data: sanitized }
  memoryCache.set(key, { savedAt, value: entry })
  safeStorageSet(key, JSON.stringify({ savedAt, data: sanitized }))
}

async function apiRequest(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const isCacheableGet = method === 'GET' && !options.signal && path !== '/session'
  const key = scopedKey(path)

  if (isCacheableGet && !options.force) {
    const cached = readCachedResponse(path)
    if (cached && !cached.stale) {
      return cached
    }
    const inflight = inflightRequests.get(key)
    if (inflight) {
      return inflight
    }
  }

  const run = async () => {
    const cookies = getStoredCookies()
    const headers = { ...options.headers }
    if (cookies) headers['X-Portal-Cookies'] = cookies

    let res
    try {
      const fetchOptions = { ...options, headers, redirect: 'follow' }
      delete fetchOptions.force
      res = await fetch(`/api${path}`, fetchOptions)
    } catch (fetchErr) {
      const err = new Error(fetchErr.message || 'Network error')
      err.type = 'NETWORK'
      err.status = 0
      throw err
    }

    let data = null
    let bodyText = ''
    const contentType = res.headers.get('content-type') || ''
    if (contentType.includes('application/json')) {
      data = await res.json()
    } else {
      bodyText = await res.text()
      data = { message: bodyText || res.statusText }
    }

    if (data && data.cookies) {
      storeCookies(data.cookies)
    }

    if (!res.ok) {
      const err = new Error(data?.message || `Request failed with status ${res.status}`)
      err.type = data?.error || 'UNKNOWN'
      err.status = res.status
      err.body = bodyText
      throw err
    }

    if (isCacheableGet) {
      writeCachedResponse(path, data)
    }

    return { ok: res.ok, status: res.status, data }
  }

  if (!isCacheableGet) return run()

  const promise = run().finally(() => {
    inflightRequests.delete(key)
  })
  inflightRequests.set(key, promise)
  return promise
}

/* ------------------------------------------------------------------ */
/* Cache path helpers (shared with SWR screens)                       */
/* ------------------------------------------------------------------ */

export const cachePaths = {
  profile: () => '/profile',
  attendanceSemesters: () => '/attendance-semesters',
  attendanceReport: (id, label) =>
    `/attendance-report?semesterId=${encodeURIComponent(id)}&semesterLabel=${encodeURIComponent(label)}`,
  marksSemesters: () => '/marks-semesters',
  marksReport: (id, label) =>
    `/marks-report?semesterId=${encodeURIComponent(id)}&semesterLabel=${encodeURIComponent(label)}`,
  gradesReport: (id, label) =>
    `/grades-report?semesterId=${encodeURIComponent(id)}&semesterLabel=${encodeURIComponent(label)}`,
  sitesTerms: () => '/sites-terms',
  siteTools: (siteId) => `/sites-tools?siteId=${encodeURIComponent(siteId)}`,
}

/* ------------------------------------------------------------------ */
/* Auth                                                               */
/* ------------------------------------------------------------------ */

export async function login(username, password, rememberMe) {
  clearApiCache()
  setApiCacheUser(username)
  return apiRequest('/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password, rememberMe }),
  })
}

export async function validateSession(options = {}) {
  return apiRequest('/session', { method: 'GET', ...options })
}

/* ------------------------------------------------------------------ */
/* Profile                                                            */
/* ------------------------------------------------------------------ */

export async function fetchProfile(options = {}) {
  return apiRequest(cachePaths.profile(), { method: 'GET', ...options })
}

/* ------------------------------------------------------------------ */
/* Attendance                                                         */
/* ------------------------------------------------------------------ */

export async function fetchAttendanceSemesters(options = {}) {
  return apiRequest(cachePaths.attendanceSemesters(), { method: 'GET', ...options })
}

export async function fetchAttendanceReport(semesterId, semesterLabel, options = {}) {
  return apiRequest(cachePaths.attendanceReport(semesterId, semesterLabel), { method: 'GET', ...options })
}

/* ------------------------------------------------------------------ */
/* Marks                                                              */
/* ------------------------------------------------------------------ */

export async function fetchMarksSemesters(options = {}) {
  return apiRequest(cachePaths.marksSemesters(), { method: 'GET', ...options })
}

export async function fetchMarksReport(semesterId, semesterLabel, options = {}) {
  return apiRequest(cachePaths.marksReport(semesterId, semesterLabel), { method: 'GET', ...options })
}

/* ------------------------------------------------------------------ */
/* Grades                                                             */
/* ------------------------------------------------------------------ */

export async function fetchGradesReport(semesterId, semesterLabel, options = {}) {
  return apiRequest(cachePaths.gradesReport(semesterId, semesterLabel), { method: 'GET', ...options })
}

/* ------------------------------------------------------------------ */
/* Sites                                                              */
/* ------------------------------------------------------------------ */

export async function fetchSitesTerms(options = {}) {
  return apiRequest(cachePaths.sitesTerms(), { method: 'GET', ...options })
}

export async function fetchSiteTools(siteId, options = {}) {
  return apiRequest(cachePaths.siteTools(siteId), { method: 'GET', ...options })
}

export async function fetchResourceDirectory(url, path = '', options = {}) {
  return apiRequest(
    `/sites-resources?url=${encodeURIComponent(url)}&path=${encodeURIComponent(path)}`,
    { method: 'GET', ...options }
  )
}

export async function fetchAssignments(toolUrl, options = {}) {
  return apiRequest(
    `/sites-assignments?toolUrl=${encodeURIComponent(toolUrl)}`,
    { method: 'GET', ...options }
  )
}

export async function fetchAssignmentDetail(detailUrl, options = {}) {
  return apiRequest(
    `/sites-assignment?detailUrl=${encodeURIComponent(detailUrl)}`,
    { method: 'GET', ...options }
  )
}

export async function submitAssignment({ detailUrl, text, files = [], finalize = false, removeAttachmentIds = [] }) {
  clearApiCache()
  return apiRequest('/sites-submit', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ detailUrl, text, files, finalize, removeAttachmentIds }),
  })
}

export function downloadFileUrl(url) {
  return `/api/sites-download?url=${encodeURIComponent(url)}`
}

/* ------------------------------------------------------------------ */
/* Photo                                                              */
/* ------------------------------------------------------------------ */

export function photoProxyUrl(personId) {
  return `https://aumsam.amrita.edu/aums/FileUploadServlet?action=UMS-SRMHR_SHOW_PERSON_PHOTO&personId=${encodeURIComponent(personId)}`
}
