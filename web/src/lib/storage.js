// Browser-storage equivalents of the Android app's Room cache + Keystore store.
// Everything is namespaced under `amrigo.web.v1.` and wrapped in try/catch so
// private browsing / storage quotas can never crash the UI.

const PREFIX = 'amrigo.web.v1.'

export const STORAGE_KEYS = {
  session: `${PREFIX}session`,
  autoLogin: `${PREFIX}autologin`,
  overrides: `${PREFIX}credit-overrides`,
  submissions: `${PREFIX}submissions`,
  seen: `${PREFIX}seen`,
}

function safeGet(key) {
  try {
    return window.localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSet(key, value) {
  try {
    window.localStorage.setItem(key, value)
    return true
  } catch {
    return false
  }
}

function safeRemove(key) {
  try {
    window.localStorage.removeItem(key)
  } catch {
    // ignore
  }
}

export function readJson(key, fallback) {
  const raw = safeGet(key)
  if (raw == null) return fallback
  try {
    const parsed = JSON.parse(raw)
    return parsed == null ? fallback : parsed
  } catch {
    return fallback
  }
}

export function writeJson(key, value) {
  return safeSet(key, JSON.stringify(value))
}

export function removeKey(key) {
  safeRemove(key)
}

export function loadInitialStore() {
  const session = readJson(STORAGE_KEYS.session, null)
  const autoLogin = readJson(STORAGE_KEYS.autoLogin, false) === true
  const overrides = readJson(STORAGE_KEYS.overrides, {})
  const submissions = readJson(STORAGE_KEYS.submissions, {})
  const seen = readJson(STORAGE_KEYS.seen, {})
  return {
    session: session && typeof session === 'object' ? session : null,
    autoLogin,
    overrides: overrides && typeof overrides === 'object' ? overrides : {},
    submissions: submissions && typeof submissions === 'object' ? submissions : {},
    seen: seen && typeof seen === 'object' ? seen : {},
  }
}

export function persistSession(session) {
  if (session) writeJson(STORAGE_KEYS.session, session)
  else removeKey(STORAGE_KEYS.session)
}

export function persistAutoLogin(enabled) {
  writeJson(STORAGE_KEYS.autoLogin, enabled === true)
}

export function persistOverrides(overrides) {
  writeJson(STORAGE_KEYS.overrides, overrides)
}

export function persistSubmissions(submissions) {
  writeJson(STORAGE_KEYS.submissions, submissions)
}

export function persistSeen(seen) {
  // Keep storage tidy: retain only the most recent 250 seen keys.
  const entries = Object.entries(seen || {})
    .sort((a, b) => b[1] - a[1])
    .slice(0, 250)
  writeJson(STORAGE_KEYS.seen, Object.fromEntries(entries))
}

/** Clears cached portal data (credits, submissions, seen flags) but keeps the session. */
export function clearCachedData() {
  removeKey(STORAGE_KEYS.overrides)
  removeKey(STORAGE_KEYS.submissions)
  removeKey(STORAGE_KEYS.seen)
}

/** Full sign-out: clears session, auto-login, and every cached byte. */
export function clearEverything() {
  Object.values(STORAGE_KEYS).forEach(removeKey)
}

export function downloadBlob(filename, text, mime = 'text/plain') {
  try {
    const blob = new Blob([text], { type: mime })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    document.body.appendChild(link)
    link.click()
    link.remove()
    setTimeout(() => URL.revokeObjectURL(url), 1500)
    return true
  } catch {
    return false
  }
}
