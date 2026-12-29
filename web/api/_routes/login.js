// POST /api/login
// Replicates the Android app's AumsAuthClient.login() CAS flow:
//   1. GET /cas/login?service=...  (retrieve login form + hidden fields)
//   2. POST form action with credentials + hidden fields
//   3. Follow redirects manually, detecting invalid credentials / session conflict / success
// Returns session cookies that the client stores and sends back on every request.

import {
  BASE_URL,
  ENDPOINTS,
  defaultHeaders,
  getSetCookieHeaders,
  extractPortalCookies,
  logSafeJar,
  buildPortalSetCookieHeader,
  createFetchWithCookies,
  parseHtml,
  hasLoginForm,
  hasInvalidCredentials,
  hasSessionConflict,
  isCasLoginUrl,
  json,
  jsonError,
  corsOptions,
} from '../_utils.js';

export async function OPTIONS() {
  return corsOptions();
}

/** Extract the <title> from HTML, or null. */
function extractTitle(html) {
  const m = /<title[^>]*>([^<]*)<\/title>/i.exec(html);
  return m ? m[1].trim() : null;
}

/** Extract error messages from a CAS login page HTML. */
function extractCasError(html) {
  const $ = parseHtml(html);

  const selectors = [
    '#msg',
    '.errors',
    '.error',
    '.alert',
    '.alert-danger',
    '.alert-error',
    '.cas-error',
    '#casError',
    '#error',
    '.form-error',
    '[class*="error"]',
    '[id*="error"]',
  ];

  for (const sel of selectors) {
    const el = $(sel).first();
    if (el && el.length > 0) {
      const text = $(el).text().trim();
      if (text && !isStaticCookieWarning(text)) return text;
    }
  }

  const bodyText = $('body').text() || '';
  const lower = bodyText.toLowerCase();
  const keywords = [
    'invalid credentials',
    'invalid username',
    'invalid password',
    'authentication failed',
    'login failed',
    'access denied',
    'account locked',
    'account disabled',
  ];
  for (const kw of keywords) {
    if (lower.includes(kw)) {
      const idx = lower.indexOf(kw);
      const start = bodyText.lastIndexOf('.', idx);
      const end = bodyText.indexOf('.', idx + kw.length);
      const s = start >= 0 ? bodyText.slice(start + 1, end >= 0 ? end : bodyText.length).trim() : '';
      return s || bodyText.slice(idx, idx + 120).trim();
    }
  }

  return null;
}

/** Returns true if the text is just the static "Browser cookies disabled"
 * warning that CAS always renders, not a real error. */
function isStaticCookieWarning(text) {
  const lower = text.toLowerCase();
  return (
    lower.includes('browser cookies disabled') ||
    lower.includes('cookies disabled') ||
    lower.includes('single sign on will not work') ||
    lower.includes('your browser does not accept cookies')
  );
}

/** Describe Set-Cookie headers safely (name + attributes, NEVER values). */
function describeSetCookies(res) {
  const list = getSetCookieHeaders(res);
  if (!list.length) return '(none)';
  return list
    .map((raw) => {
      const parts = raw.split(';').map((p) => p.trim());
      const name = (parts[0] || '').split('=')[0] || '(unknown)';
      const attrs = parts.slice(1).filter((a) => !/^expires=/i.test(a) && !/^max-age=/i.test(a));
      return attrs.length ? `${name} (${attrs.join('; ')})` : name;
    })
    .join(' | ');
}

/** Log the key details of a portal response safely (never logs credentials or cookie values). */
function logResponse(label, res, url, html) {
  console.log(`[AmriGO Login] ${label}:`);
  console.log(`  url=${url}`);
  const location = res.headers.get('location');
  if (location) console.log(`  location=${location}`);
  console.log(`  setCookie=${describeSetCookies(res)}`);
  const casError = extractCasError(html);
  if (casError) console.log(`  casError=${casError}`);
}

/** Follow redirects manually with jarFetch (matching OkHttp followRedirects=true). */
async function followRedirectsWithJar(jarFetch, startUrl, startRes, startHtml, label, maxHops = 10) {
  let currentUrl = startUrl;
  let currentRes = startRes;
  let currentHtml = startHtml;
  let hops = 0;

  while (
    (currentRes.status === 301 ||
      currentRes.status === 302 ||
      currentRes.status === 303 ||
      currentRes.status === 307 ||
      currentRes.status === 308) &&
    hops < maxHops
  ) {
    const location = currentRes.headers.get('location');
    if (!location) break;
    hops += 1;
    const nextUrl = new URL(location, currentUrl).href;
    // Keep redirect chain quiet in production logs

    const res = await jarFetch(nextUrl, {
      method: 'GET',
      redirect: 'manual',
      headers: {
        ...defaultHeaders(),
        Referer: currentUrl,
      },
    });
    const html = await res.text();
    if (res.status >= 400) console.warn(`[AmriGO Login] ${label} hop ${hops} status=${res.status} url=${nextUrl}`);
    currentRes = res;
    currentHtml = html;
    currentUrl = nextUrl;
  }

  return { res: currentRes, html: currentHtml, url: currentUrl };
}

export async function POST(request) {
  try {
    const body = await request.json();
    const { username, password, rememberMe } = body;

    if (!username || !username.trim() || !password) {
      return jsonError('INVALID_CREDENTIALS', 'Username and password are required.', 400);
    }

    const cleanUsername = username.trim();

    // Shared cookie jar for the entire CAS login flow, mirroring OkHttp's cookie jar.
    const { fetch: jarFetch, jar } = createFetchWithCookies();

    // Step 1: GET the CAS login page, following redirects manually via the cookie jar.
    const initResp = await jarFetch(ENDPOINTS.casLogin, {
      method: 'GET',
      redirect: 'manual',
      headers: defaultHeaders(),
    });
    const initHtml = await initResp.text();
    logResponse('GET /cas/login', initResp, initResp.url || ENDPOINTS.casLogin, initHtml);

    const { res: pageResp, html: pageHtml, url: pageUrl } = await followRedirectsWithJar(
      jarFetch,
      initResp.url || ENDPOINTS.casLogin,
      initResp,
      initHtml,
      'GET /cas/login'
    );

    // Already authenticated: CAS redirected straight to the service.
    if (!isCasLoginUrl(pageUrl) && !hasLoginForm(pageHtml)) {
      if (hasSessionConflict(pageHtml)) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      logSafeJar('[AmriGO Login] (already authed)', jar);
      const { cookieHeader, cookieNames } = extractPortalCookies(jar, ENDPOINTS.portalHome);
      console.log(`[AmriGO Login] Final portal cookie names: ${cookieNames.join(', ') || '(none)'}`);
      const setCookie = buildPortalSetCookieHeader(cookieHeader);
      return json(
        {
          success: true,
          username: cleanUsername,
          cookies: cookieHeader,
        },
        200,
        setCookie ? { 'Set-Cookie': setCookie } : {}
      );
    }

    // Parse the login form (mirrors CasLoginParser.kt in android-src)
    const $ = parseHtml(pageHtml);
    let form = $('form#fm1');
    if (form.length === 0) form = $('form:has(input[name=username])');
    if (form.length === 0) {
      console.error('[AmriGO Login] Could not parse login form. HTML head:');
      console.error(pageHtml.slice(0, 1000));
      return jsonError('PORTAL_CHANGED', 'AUMS login form not found. The portal may have changed.', 502);
    }

    const hasUsername = form.find('input[name=username]').length > 0;
    const hasPassword = form.find('input[name=password]').length > 0;
    if (!hasUsername || !hasPassword) {
      return jsonError('PORTAL_CHANGED', 'AUMS login form missing username/password fields.', 502);
    }

    let action = form.attr('action');
    if (!action) action = pageUrl;
    try {
      action = new URL(action, pageUrl).href;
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

    console.log('[AmriGO Login] Parsed form:', {
      actionUrl: action,
      fields: Object.keys(fields),
      fieldLengths: Object.fromEntries(Object.entries(fields).map(([k, v]) => [k, v.length])),
    });
    logSafeJar('[AmriGO Login] Before POST', jar);

    // Step 2: POST the login form with credentials + hidden fields.
    const formData = new URLSearchParams();
    for (const [name, value] of Object.entries(fields)) {
      formData.append(name, value);
    }
    formData.set('username', cleanUsername);
    formData.set('password', password);
    const formBody = formData.toString();

    const actionCookies = jar.getCookiesSync(action).map((c) => c.key);
    console.log(`[AmriGO Login] POST cookie names matching action URL: ${actionCookies.join(', ') || '(none)'}`);
    console.log('[AmriGO Login] POST body keys:', [...formData.keys()]);

    const postResp = await jarFetch(action, {
      method: 'POST',
      body: formBody,
      redirect: 'manual',
      headers: {
        ...defaultHeaders(),
        'Content-Type': 'application/x-www-form-urlencoded',
        'Referer': pageUrl,
        'Origin': BASE_URL,
      },
    });
    const postHtml = await postResp.text();
    const postStartUrl = postResp.url || action;
    logResponse('POST login form', postResp, postStartUrl, postHtml);

    const { res: finalPostRes, html: finalPostHtml, url: finalPostUrl } = await followRedirectsWithJar(
      jarFetch,
      postStartUrl,
      postResp,
      postHtml,
      'POST'
    );
    logResponse('POST login form (final)', finalPostRes, finalPostUrl, finalPostHtml);

    // Still on CAS login page -> failure.
    if (isCasLoginUrl(finalPostUrl)) {
      const casError = extractCasError(finalPostHtml);
      if (hasInvalidCredentials(finalPostHtml) || casError?.toLowerCase().includes('invalid')) {
        return jsonError('INVALID_CREDENTIALS', casError || 'Username or password is incorrect.', 401);
      }
      if (hasSessionConflict(finalPostHtml)) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      return jsonError(
        'PORTAL_CHANGED',
        `AUMS returned an unexpected page after login. status=${finalPostRes.status} url=${finalPostUrl} title=${extractTitle(finalPostHtml) || '(none)'}`,
        502
      );
    }

    // Session conflict detected in the response body.
    if (hasSessionConflict(finalPostHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }

    // Complete Sakai/Sites SSO handoff while the jar still holds CAS `TGC` (Path=/cas/).
    // Android OkHttp keeps `TGC` so `/portal/login` silently mints an authenticated
    // `SAKAI2SESSIONID` (Path=/); doing it right here avoids storing `TGC` in the browser
    // and keeps `/cas` JSESSIONID separate from AUMS `/` JSESSIONID.
    try {
      const sakaiInit = await jarFetch(ENDPOINTS.portalLogin, {
        method: 'GET',
        redirect: 'manual',
        headers: defaultHeaders(),
      });
      const sakaiInitHtml = await sakaiInit.text();
      logResponse('GET /portal/login (Sakai SSO)', sakaiInit, sakaiInit.url || ENDPOINTS.portalLogin, sakaiInitHtml);
      const sakaiFinal = await followRedirectsWithJar(
        jarFetch,
        sakaiInit.url || ENDPOINTS.portalLogin,
        sakaiInit,
        sakaiInitHtml,
        'Sakai SSO'
      );
      console.log(
        `[AmriGO Login] Sakai SSO final: status=${sakaiFinal.res.status} url=${sakaiFinal.url} isCasLogin=${isCasLoginUrl(sakaiFinal.url)}`
      );
    } catch (sakaiErr) {
      // Non-fatal: Home, Attendance, Marks, and Grades still work without Sakai.
      console.warn('[AmriGO Login] Sakai SSO handoff skipped:', sakaiErr?.message || sakaiErr);
    }

    // Inspect the entire jar safely (no cookie values) and extract AUMS + Sakai cookies
    // (includes `/`, `/aums`, `/portal` paths; excludes `/cas`-only cookies).
    logSafeJar('[AmriGO Login] After redirects', jar);
    const { cookieHeader: allCookies, cookieNames } = extractPortalCookies(jar, ENDPOINTS.portalHome);
    console.log(`[AmriGO Login] Final portal cookie names: ${cookieNames.join(', ') || '(none)'}`);

    const setCookie = buildPortalSetCookieHeader(allCookies);
    return json(
      {
        success: true,
        username: cleanUsername,
        rememberMe: rememberMe === true,
        cookies: allCookies,
      },
      200,
      setCookie ? { 'Set-Cookie': setCookie } : {}
    );
  } catch (err) {
    const errMsg = err?.message || String(err);
    const errCause = err?.cause ? ` | cause: ${err.cause}` : '';
    const errCode = err?.code ? ` | code: ${err.code}` : '';
    console.error('[AmriGO Login] Error:', errMsg, errCode, errCause, err?.name);
    if (err.stack) console.error('[AmriGO Login] Stack:', err.stack);
    return jsonError('NETWORK', `Could not reach AUMS: ${errMsg}${errCause}${errCode}`, 502);
  }
}
