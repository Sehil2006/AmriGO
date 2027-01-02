// Shared utilities for AmriGO Web serverless API routes.
// Replicates the Android app's OkHttp + cookie-jar + Jsoup layer on Node.js,
// proxying all requests through the server so browsers (blocked by CORS on
// aumsam.amrita.edu) can still log in and fetch real AUMS data.

import { load as cheerioLoad } from 'cheerio';
import createFetch from 'fetch-cookie';
import { CookieJar } from 'tough-cookie';

export const BASE_URL = 'https://aumsam.amrita.edu';
export const PORTAL_COOKIE_HEADER = 'x-portal-cookies';
export const PORTAL_COOKIE_NAME = 'amrigo_portal_cookies';

// Portal endpoints (mirrors android-src/data/auth/PortalEndpoints.kt)
export const ENDPOINTS = {
  BASE_URL,
  portalHome: `${BASE_URL}/aums/Jsp/Core_Common/index.jsp?task=off`,
  casLogin: `${BASE_URL}/cas/login?service=${encodeURIComponent(
    `${BASE_URL}/aums/Jsp/Core_Common/index.jsp?task=off`
  )}`,
  fileUpload: `${BASE_URL}/aums/FileUploadServlet`,
  attendancePage: `${BASE_URL}/aums/Jsp/Attendance/AttendanceReportStudent.jsp?action=UMS-ATD_INIT_ATDREPORTSTUD_SCREEN&isMenu=true`,
  marksPage: `${BASE_URL}/aums/Jsp/Marks/ViewPublishedMark.jsp?action=UMS-EVAL_STUDMARKVIEW_INIT_SCREEN&isMenu=true`,
  gradesPage: `${BASE_URL}/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true`,
  portalLogin: `${BASE_URL}/portal/login`,
  sakaiPortal: `${BASE_URL}/portal`,
};

/** Default headers sent to AUMS (browser-like, matches Android OkHttp client). */
export function defaultHeaders(cookieHeader = '') {
  const headers = {
    'User-Agent':
      'Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36',
    'Accept':
      'text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8',
    'Accept-Language': 'en-US,en;q=0.9',
    'Accept-Encoding': 'gzip, deflate, br',
    'Connection': 'keep-alive',
    'Upgrade-Insecure-Requests': '1',
  };
  if (cookieHeader) headers.Cookie = cookieHeader;
  return headers;
}

/** Return the raw Set-Cookie header strings from a Fetch Response. */
export function getSetCookieHeaders(response) {
  if (typeof response.headers.getSetCookie === 'function') {
    return response.headers.getSetCookie();
  }
  const setCookie = response.headers.get('set-cookie');
  if (!setCookie) return [];
  return Array.isArray(setCookie) ? setCookie : [setCookie];
}

/** Extract Set-Cookie headers from a response into a simple cookie string. */
export function extractCookies(response) {
  return getSetCookieHeaders(response)
    .map((c) => c.split(';')[0]) // keep name=value, drop attributes
    .filter(Boolean)
    .join('; ');
}

/** Merge multiple Cookie header strings, deduplicating by name (later arguments override earlier). */
export function mergeCookies(...cookieHeaders) {
  const byName = new Map();
  for (const header of cookieHeaders) {
    if (!header) continue;
    for (const part of String(header).split(';')) {
      const trimmed = part.trim();
      if (!trimmed) continue;
      const eqIdx = trimmed.indexOf('=');
      if (eqIdx <= 0) continue;
      const name = trimmed.slice(0, eqIdx).trim();
      const value = trimmed.slice(eqIdx + 1).trim();
      if (name && name !== PORTAL_COOKIE_NAME) {
        byName.set(name, value);
      }
    }
  }
  return [...byName.entries()].map(([k, v]) => `${k}=${v}`).join('; ');
}

/** Return only cookie names (never values) from a Cookie header string. */
export function cookieNamesFromHeader(cookieHeader = '') {
  if (!cookieHeader) return [];
  return cookieHeader
    .split(';')
    .map((part) => part.trim())
    .filter(Boolean)
    .map((part) => part.split('=')[0].trim())
    .filter(Boolean);
}

/** Return safe metadata (name, domain, path, flags; NEVER values) for all Set-Cookie headers. */
function describeSetCookieHeaders(setCookieList = []) {
  return setCookieList.map((raw) => {
    const parts = raw.split(';').map((p) => p.trim());
    const name = (parts[0] || '').split('=')[0] || '(unknown)';
    const attrs = parts.slice(1).filter((a) => !/^expires=/i.test(a) && !/^max-age=/i.test(a));
    return attrs.length ? `${name} (${attrs.join('; ')})` : name;
  });
}

/** Log every cookie in a tough-cookie jar safely (name, domain, path, flags — NEVER values). */
export function logSafeJar(label, jar) {
  try {
    const serialized = jar.serializeSync();
    const cookies = serialized?.cookies || [];
    console.log(`${label} jar cookie count=${cookies.length}:`);
    for (const c of cookies) {
      const flags = [
        c.secure ? 'Secure' : null,
        c.httpOnly ? 'HttpOnly' : null,
      ].filter(Boolean).join(',');
      console.log(
        `  name=${c.key} domain=${c.domain} path=${c.path}${flags ? ` flags=${flags}` : ''}`
      );
    }
  } catch (err) {
    console.log(`${label} jar inspection failed: ${err?.message || err}`);
  }
}

/**
 * Extract cookies from a tough-cookie jar appropriate for AUMS portal routes.
 * Includes cookies matching `/` and `/aums` (and any deeper path under `targetUrl`),
 * while excluding `/cas`-only cookies so they never shadow AUMS `JSESSIONID`.
 */
export function extractPortalCookies(jar, targetUrl = ENDPOINTS.portalHome) {
  const byName = new Map();
  const urlsToCheck = [targetUrl, ENDPOINTS.attendancePage, ENDPOINTS.portalHome, ENDPOINTS.sakaiPortal];
  for (const u of urlsToCheck) {
    let cookies = [];
    try {
      cookies = jar.getCookiesSync(u);
    } catch {
      continue;
    }
    // tough-cookie returns most-specific path first; keep the first match per name.
    for (const c of cookies) {
      if (!byName.has(c.key)) {
        byName.set(c.key, c);
      }
    }
  }
  const list = [...byName.values()];
  return {
    cookieHeader: list.map((c) => `${c.key}=${c.value}`).join('; '),
    cookieNames: list.map((c) => c.key),
    cookies: list,
  };
}

/** Return a deduplicated Cookie header for `url` (most-specific path wins per cookie name). */
function cookieHeaderForUrl(jar, url) {
  let cookies = [];
  try {
    cookies = jar.getCookiesSync(url);
  } catch {
    return '';
  }
  const byName = new Map();
  for (const c of cookies) {
    if (!byName.has(c.key)) byName.set(c.key, c);
  }
  return [...byName.values()].map((c) => `${c.key}=${c.value}`).join('; ');
}

/** Seed a cookie header string into a tough-cookie jar as host-only cookies at Path=/. */
function seedJar(jar, cookieHeader, baseUrl) {
  if (!cookieHeader) return;
  const origin = (() => {
    try {
      return new URL(baseUrl).origin;
    } catch {
      return BASE_URL;
    }
  })();

  for (const part of cookieHeader.split(';')) {
    const trimmed = part.trim();
    if (!trimmed) continue;
    const eqIdx = trimmed.indexOf('=');
    if (eqIdx <= 0) continue;
    const name = trimmed.slice(0, eqIdx).trim();
    const value = trimmed.slice(eqIdx + 1).trim();
    if (!name || name === PORTAL_COOKIE_NAME) continue;
    try {
      jar.setCookieSync(`${name}=${value}; Path=/`, origin, { ignoreError: true });
    } catch {
      // ignore malformed cookie entries
    }
  }
}

/**
 * Read AUMS portal session cookies from an incoming API Request.
 * Priority:
 *   1. `X-Portal-Cookies` header (used by browser fetch(), since `Cookie` is a forbidden header)
 *   2. `amrigo_portal_cookies` HttpOnly cookie (used by browser <a href> downloads)
 *   3. Raw `Cookie` header only if it contains AUMS cookies (for CLI/curl compatibility;
 *      avoids leaking unrelated localhost cookies like `auth` to AUMS).
 */
export function getRequestCookies(request) {
  const custom = (request.headers.get(PORTAL_COOKIE_HEADER) || '').trim();
  if (custom) return custom;

  const rawCookie = request.headers.get('cookie') || '';
  if (!rawCookie) return '';

  for (const part of rawCookie.split(';')) {
    const trimmed = part.trim();
    if (trimmed.startsWith(`${PORTAL_COOKIE_NAME}=`)) {
      const encoded = trimmed.slice(PORTAL_COOKIE_NAME.length + 1);
      try {
        const decoded = decodeURIComponent(encoded);
        if (decoded) return decoded;
      } catch {
        // ignore invalid encoding
      }
    }
  }

  // Fallback for direct curl/non-browser calls that send AUMS/Sakai cookies in Cookie header.
  if (/(?:^|;\s*)(?:JSESSIONID|authorized_token|SAKAI2SESSIONID)=/.test(rawCookie)) {
    return rawCookie;
  }

  return '';
}

/** Build Set-Cookie header that stores AUMS session cookies as an HttpOnly cookie for /api/*. */
export function buildPortalSetCookieHeader(cookieString) {
  if (!cookieString) return null;
  return `${PORTAL_COOKIE_NAME}=${encodeURIComponent(cookieString)}; HttpOnly; SameSite=Lax; Path=/`;
}

/** Build Set-Cookie header that clears the HttpOnly portal session cookie. */
export function clearPortalSetCookieHeader() {
  return `${PORTAL_COOKIE_NAME}=; HttpOnly; SameSite=Lax; Path=/; Max-Age=0`;
}

/** Create a fetch function with a persistent cookie jar.
 * Use this for login flows so cookies set during the redirect chain are
 * automatically sent on subsequent requests, exactly like OkHttp's cookie jar.
 */
export function createFetchWithCookies() {
  const jar = new CookieJar();
  const fetchWithCookieJar = createFetch(fetch, jar);
  return {
    fetch: fetchWithCookieJar,
    getCookieString: (url) => jar.getCookieStringSync(url),
    jar,
  };
}

const RETRYABLE_HTTP_STATUSES = new Set([502, 503, 504]);
const RETRYABLE_ERROR_CODES = new Set([
  'ECONNRESET',
  'ETIMEDOUT',
  'EAI_AGAIN',
  'ENOTFOUND',
  'UND_ERR_SOCKET',
  'UND_ERR_CONNECT_TIMEOUT',
  'UND_ERR_HEADERS_TIMEOUT',
  'UND_ERR_BODY_TIMEOUT',
]);

function isTransientFetchError(err) {
  if (!err) return false;
  if (err.name === 'AbortError' || err.name === 'TimeoutError') return true;
  if (RETRYABLE_ERROR_CODES.has(err.code) || RETRYABLE_ERROR_CODES.has(err.cause?.code)) return true;
  const msg = `${err.message || ''} ${err.cause?.message || ''} ${err.cause?.name || ''}`;
  return /SocketError|other side closed|ECONNRESET|ETIMEDOUT|fetch failed|aborted/i.test(msg);
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/** Perform a single HTTP attempt with timeout and one transient retry (never retries 401/302). */
async function fetchAttemptWithRetry(fetchFn, url, fetchOpts, timeoutMs = 25000, maxRetries = 1) {
  let lastErr = null;
  for (let attempt = 0; attempt <= maxRetries; attempt += 1) {
    const controller = new AbortController();
    const signal = fetchOpts.signal || controller.signal;
    let timeoutId = null;
    if (!fetchOpts.signal) {
      timeoutId = setTimeout(() => controller.abort(), timeoutMs);
    }
    try {
      const res = await fetchFn(url, { ...fetchOpts, signal });
      if (RETRYABLE_HTTP_STATUSES.has(res.status) && attempt < maxRetries) {
        console.warn(`[AmriGO API] Transient HTTP ${res.status} on ${fetchOpts.method || 'GET'} ${url}; retrying once...`);
        await sleep(500);
        continue;
      }
      return res;
    } catch (err) {
      lastErr = err;
      if (isTransientFetchError(err) && attempt < maxRetries && !fetchOpts.signal?.aborted) {
        const code = err.cause?.code || err.code || err.name;
        console.warn(`[AmriGO API] Transient error (${code}) on ${fetchOpts.method || 'GET'} ${url}; retrying once in 500ms...`);
        await sleep(500);
        continue;
      }
      throw err;
    } finally {
      if (timeoutId) clearTimeout(timeoutId);
    }
  }
  throw lastErr;
}

/** Fetch with automatic redirect following (matching OkHttp) and cookie jar merging.
 * Follows redirects manually with `redirect: 'manual'` on the underlying fetch so we:
 *   - see and safely log every response in the redirect chain (status, Location, cookie names)
 *   - capture Set-Cookie headers from every hop into a tough-cookie jar
 *   - preserve and return the full merged AUMS cookie string
 *   - expose the accurate `finalUrl` after redirects (e.g. if redirected to /cas/login)
 *   - retry once on transient network/socket/timeout/5xx errors (never on 401 or 302)
 */
export async function fetchWithCookies(url, opts = {}) {
  const jar = new CookieJar();
  seedJar(jar, opts.cookie || '', url);

  const followRedirects = opts.redirect !== 'manual';
  const maxRedirects = opts.maxRedirects ?? 10;
  const timeoutMs = opts.timeoutMs ?? 25000;
  const maxRetries = opts.maxRetries ?? 1;

  try {
    const fetchFn = opts.fetchFn || fetch;
    let currentUrl = url;
    let currentMethod = (opts.method || 'GET').toUpperCase();
    let currentBody = opts.body;
    // Clone caller headers without any explicit Cookie override (jar handles Cookie per hop).
    const currentHeaders = {};
    if (opts.headers) {
      const entries = opts.headers instanceof Headers
        ? [...opts.headers.entries()]
        : Object.entries(opts.headers);
      for (const [k, v] of entries) {
        if (k.toLowerCase() !== 'cookie') currentHeaders[k] = v;
      }
    }

    let res = null;
    let hops = 0;

    while (true) {
      const cookieForHop = cookieHeaderForUrl(jar, currentUrl);
      const headers = { ...defaultHeaders(cookieForHop), ...currentHeaders };

      const fetchOpts = {
        method: currentMethod,
        signal: opts.signal,
        headers,
        redirect: 'manual',
      };
      if (currentBody !== undefined && currentMethod !== 'GET' && currentMethod !== 'HEAD') {
        fetchOpts.body = currentBody;
      }

      res = await fetchAttemptWithRetry(fetchFn, currentUrl, fetchOpts, timeoutMs, maxRetries);

      const setCookieList = getSetCookieHeaders(res);
      for (const raw of setCookieList) {
        try {
          jar.setCookieSync(raw, currentUrl, { ignoreError: true });
        } catch {
          // ignore malformed cookie
        }
      }

      const location = res.headers.get('location');
      const shortPath = (() => {
        try {
          const u = new URL(currentUrl);
          return `${u.pathname}${u.search ? '?…' : ''}`;
        } catch {
          return currentUrl;
        }
      })();
      const isRedirect = res.status === 301 || res.status === 302 || res.status === 303 || res.status === 307 || res.status === 308;
      if (isRedirect || res.status >= 400) {
        const sentNames = cookieNamesFromHeader(cookieForHop);
        console.log(
          `[AmriGO API] ${currentMethod} ${shortPath} -> ${res.status}${location ? ` loc=${location}` : ''} sent=[${sentNames.join(',')}] set=[${describeSetCookieHeaders(setCookieList).join(',')}]`
        );
      }
      if (!followRedirects || !isRedirect || !location || hops >= maxRedirects) {
        break;
      }

      hops += 1;
      const nextUrl = new URL(location, currentUrl).href;

      if (res.status === 301 || res.status === 302 || res.status === 303) {
        currentMethod = 'GET';
        currentBody = undefined;
        for (const k of Object.keys(currentHeaders)) {
          if (k.toLowerCase() === 'content-type' || k.toLowerCase() === 'content-length') {
            delete currentHeaders[k];
          }
        }
      }
      currentHeaders.Referer = currentUrl;
      currentUrl = nextUrl;
    }

    const contentType = res.headers.get('content-type') || '';
    const isText = /text|html|xml|json|javascript|form-urlencoded/i.test(contentType) || !contentType;
    const html = isText ? await res.clone().text().catch(() => '') : '';

    const { cookieHeader } = extractPortalCookies(jar, ENDPOINTS.portalHome);
    return { response: res, cookies: cookieHeader, html, finalUrl: currentUrl };
  } catch (fetchErr) {
    console.error(`[AmriGO API] FETCH ERROR ${opts.method || 'GET'} ${url}:`);
    console.error(`  ${fetchErr.name}: ${fetchErr.message}`);
    if (fetchErr.cause) console.error(`  cause: ${fetchErr.cause}`);
    if (fetchErr.code) console.error(`  code: ${fetchErr.code}`);
    throw fetchErr;
  }
}

/** Parse HTML with cheerio (server-side Jsoup equivalent). */
export function parseHtml(html) {
  return cheerioLoad(html);
}

/** CAS login form parsing (mirrors CasLoginParser.kt). */
export function parseLoginForm(html, baseUrl) {
  const $ = cheerioLoad(html);
  let form = $('form#fm1');
  if (form.length === 0) form = $('form:has(input[name=username])');
  if (form.length === 0) return null;

  const hasUsername = form.find('input[name=username]').length > 0;
  const hasPassword = form.find('input[name=password]').length > 0;
  if (!hasUsername || !hasPassword) return null;

  let action = form.attr('action');
  if (!action) action = baseUrl;
  // Resolve relative action against base URL
  try {
    action = new URL(action, baseUrl).href;
  } catch {
    // keep as-is
  }

  const fields = {};
  form.find('input[type=hidden]').each((_, el) => {
    const $el = $(el);
    const name = ($el.attr('name') || '').trim();
    if (name && name !== 'username' && name !== 'password') {
      fields[name] = $el.attr('value') || '';
    }
  });
  if (!('_eventId' in fields)) fields._eventId = 'submit';
  if (!('submit' in fields)) fields.submit = 'LOGIN';

  return { actionUrl: action, fields };
}

export function hasLoginForm(html) {
  const $ = cheerioLoad(html);
  return $('form#fm1').length > 0 || $('input[name=username]').length > 0;
}

export function hasInvalidCredentials(html) {
  return /invalid credentials/i.test(html);
}

export function hasSessionConflict(html) {
  const text = html.toLowerCase();
  const markers = [
    'already logged in', 'already signed in', 'another device',
    'another session', 'another computer', 'another browser',
    'other device', 'already active session',
    'only one active session', 'concurrent session',
    'session conflict', 'multiple sessions',
    'maximum number of sessions', 'logged in from another',
    'logged in elsewhere', 'signed in elsewhere',
    'session has been terminated', 'session was terminated',
  ];
  return markers.some((m) => text.includes(m));
}

/** Parse student profile from a single table row's normalized cells. */
function parseProfileFromCells(cells) {
  if (cells.length < 2) return null;
  let rollNumber = null;
  let name = null;
  let programBranch = null;
  let i = 0;
  while (i < cells.length) {
    const label = cells[i].replace(/:$/, '').trim().toLowerCase();
    const value = cells[i + 1];
    if (!value || value.trim() === '') {
      i += 1;
      continue;
    }
    if (label.startsWith('roll no') || label.startsWith('reg no') || label.startsWith('reg. no')) {
      rollNumber = value.trim();
      i += 2;
    } else if (label === 'name' || label === 'student name') {
      name = value.trim();
      i += 2;
    } else if (label.startsWith('academic program') || label.startsWith('program')) {
      programBranch = value.trim();
      i += 2;
    } else {
      i += 1;
    }
  }
  if (name && rollNumber) {
    return { name, rollNumber, programBranch: programBranch || '' };
  }
  return null;
}

/**
 * Shared student identity parser mirroring AttendanceParser.parseStudentProfile(),
 * plus handling AUMS's colon-less/adjacent markup (e.g.
 * "Roll NoAM.SC.U4AIE00001NameSample StudentAcademic Program & BranchB.Tech2026 AIESemester...").
 */
export function parseStudentProfile(html) {
  if (!html) return null;
  const $ = cheerioLoad(html);
  let profile = null;

  // Pass 1: exact Android leaf-row match (no nested <table>).
  $('tr').each((_, row) => {
    const $row = $(row);
    if ($row.find('table').length > 0) return;
    const found = parseProfileFromCells(rowCells($row));
    if (found) {
      profile = found;
      return false;
    }
  });
  if (profile) return profile;

  // Pass 2: direct td/th cells on any <tr> (handles malformed-HTML nesting differences).
  $('tr').each((_, row) => {
    const found = parseProfileFromCells(rowCells($(row)));
    if (found) {
      profile = found;
      return false;
    }
  });
  if (profile) return profile;

  // Pass 3: visible body text regex fallback (colon optional, handles adjacent labels with no spaces).
  const $clone = cheerioLoad(html);
  $clone('script, style, noscript, select, option, iframe').remove();
  const text = normalize($clone('body').text() || '');

  const rollMatch = /Roll\s*No\.?\s*:?\s*([A-Z]{2}\.[A-Z]{2}\.[A-Z0-9]+?|[A-Za-z0-9._/-]{6,30}?)(?=\s*(?:Name|Academic\s*Program|Program|Semester|Course|$))/i.exec(text)
    || /Reg\.?\s*No\.?\s*:?\s*([A-Za-z0-9._/-]{6,30}?)(?=\s*(?:Name|Academic\s*Program|Program|Semester|Course|$))/i.exec(text);
  const nameMatch = /(?:Student\s+)?Name\s*:?\s*(.+?)(?=\s*(?:Academic\s*Program|Program\s*&|Roll\s*No|Reg\.?\s*No|Semester|Course|$))/i.exec(text);
  const progMatch = /Academic\s*Program(?:\s*&\s*Branch)?\s*:?\s*(.+?)(?=\s*(?:Semester|Course|Attendance\s*Type|Roll\s*No|Name|$))/i.exec(text);

  if (rollMatch && nameMatch) {
    return {
      name: normalize(nameMatch[1]),
      rollNumber: normalize(rollMatch[1]),
      programBranch: progMatch ? normalize(progMatch[1]) : '',
    };
  }
  if (rollMatch || nameMatch) {
    return {
      name: nameMatch ? normalize(nameMatch[1]) : '',
      rollNumber: rollMatch ? normalize(rollMatch[1]) : '',
      programBranch: progMatch ? normalize(progMatch[1]) : '',
    };
  }
  return null;
}

/** Case-insensitive HTTPS check (fixes JS String.startsWith('https://', true) bug). */
export function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}

/** Case-insensitive javascript: URL check. */
export function isJavascriptUrl(url) {
  return typeof url === 'string' && /^javascript:/i.test(url.trim());
}

/** Resolve a potentially relative href against baseUrl (replaces Jsoup's abs:href). */
export function resolveUrl(href, baseUrl) {
  const raw = String(href || '').trim();
  if (!raw) return '';
  try {
    return new URL(raw, baseUrl || BASE_URL).href;
  } catch {
    return raw;
  }
}

/**
 * Establish/verify a Sakai portal session.
 * When `SAKAI2SESSIONID` is already present from CAS SSO at login, hits `targetUrl`
 * directly (skips the 4-hop /portal/login redirect chain!). Falls back to
 * /portal/login only if `SAKAI2SESSIONID` is missing or the direct fetch hits login.
 */
export async function ensureSakaiPortal(cookie, targetUrl = ENDPOINTS.sakaiPortal) {
  const hasSakai = /(?:^|;\s*)SAKAI2SESSIONID=/.test(cookie || '');
  if (hasSakai) {
    const direct = await fetchWithCookies(targetUrl, { method: 'GET', cookie });
    const dUrl = direct.finalUrl || direct.response.url;
    if (!isCasLoginUrl(dUrl) && !hasLoginForm(direct.html) && !hasSessionConflict(direct.html) && direct.response.ok) {
      return direct;
    }
    console.log(`[AmriGO Sites] Direct fetch to ${targetUrl} needed SSO (status=${direct.response.status} finalUrl=${dUrl}); trying /portal/login`);
    cookie = mergeCookies(cookie, direct.cookies);
  }
  return fetchWithCookies(ENDPOINTS.portalLogin, { method: 'GET', cookie });
}

/** Check if a URL is the CAS login URL. */
export function isCasLoginUrl(urlString) {
  try {
    const url = new URL(urlString);
    return url.pathname === '/cas/login' || url.pathname.startsWith('/cas/login/');
  } catch {
    return false;
  }
}

/** Normalize whitespace (matches Kotlin normalize). */
export function normalize(raw) {
  return String(raw || '')
    .replace(/\u00A0/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

/** Parse a portal date like "4 Jan, 2027 10:10 AM" (or comma-less). */
export function parsePortalDate(raw) {
  if (!raw) return null;
  const trimmed = String(raw).trim();
  const patterns = [
    'd MMM, yyyy h:mm a',
    'd MMM yyyy h:mm a',
  ];
  for (const pattern of patterns) {
    const parsed = tryParseDate(trimmed, pattern);
    if (parsed) return parsed;
  }
  return null;
}

function tryParseDate(raw, pattern) {
  // Minimal portal-date parser without Intl.DateTimeFormat locale quirks.
  // Supports: "4 Jan, 2027 10:10 AM" / "4 Jan 2027 10:10 AM"
  const m = raw.match(/^(\d{1,2})\s+([A-Za-z]{3,})\s*,?\s*(\d{4})\s+(\d{1,2}):(\d{2})\s*(AM|PM)$/i);
  if (!m) return null;
  const months = {
    jan: 0, feb: 1, mar: 2, apr: 3, may: 4, jun: 5,
    jul: 6, aug: 7, sep: 8, oct: 9, nov: 10, dec: 11,
  };
  const day = parseInt(m[1], 10);
  const month = months[m[2].toLowerCase().slice(0, 3)];
  const year = parseInt(m[3], 10);
  let hour = parseInt(m[4], 10) % 12;
  if (m[6].toUpperCase() === 'PM') hour += 12;
  const minute = parseInt(m[5], 10);
  const d = new Date(year, month, day, hour, minute, 0, 0);
  return isNaN(d.getTime()) ? null : d.getTime();
}

/** Build a portal form body (FormData) mirroring AttendanceEndpoints.formBody etc. */
export function portalFormBody(fields) {
  const fd = new FormData();
  for (const [k, v] of Object.entries(fields)) {
    fd.append(k, v);
  }
  return fd;
}

/** Recursively extract text from a domhandler node without needing a global $. */
function extractNodeText(node) {
  if (!node) return '';
  if (node.type === 'text') return node.data || '';
  if (Array.isArray(node.children)) return node.children.map(extractNodeText).join('');
  return '';
}

/** Extract text content from a cheerio element or domhandler node, normalized. */
export function cellText(el) {
  if (!el) return '';
  if (typeof el.text === 'function') return normalize(el.text());
  return normalize(extractNodeText(el));
}

/** Get cells (td/th) from a table row element. */
export function rowCells($row) {
  const cells = [];
  const $children = $row.children('td, th');
  for (let i = 0; i < $children.length; i += 1) {
    cells.push(normalize($children.eq(i).text()));
  }
  return cells;
}

/** Create a JSON error response. */
export function jsonError(error, message, status = 400) {
  return new Response(
    JSON.stringify({ error, message }),
    { status, headers: { 'Content-Type': 'application/json' } }
  );
}

/** Create a JSON success response. */
export function json(data, status = 200, extraHeaders = {}) {
  const headers = new Headers({ 'Content-Type': 'application/json' });
  for (const [k, v] of Object.entries(extraHeaders || {})) {
    if (v != null && v !== '') headers.append(k, v);
  }
  return new Response(JSON.stringify(data), { status, headers });
}

/** CORS preflight handler. */
export function corsOptions() {
  return new Response(null, {
    status: 204,
    headers: {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Methods': 'GET, POST, DELETE, OPTIONS',
      'Access-Control-Allow-Headers': 'Content-Type, Cookie, X-Portal-Cookies',
      'Access-Control-Allow-Credentials': 'true',
      'Access-Control-Max-Age': '86400',
    },
  });
}

/** Add CORS headers to a response. */
export function withCors(response) {
  const headers = new Headers(response.headers);
  headers.set('Access-Control-Allow-Origin', '*');
  headers.set('Access-Control-Allow-Credentials', 'true');
  return new Response(response.body, { status: response.status, headers });
}
