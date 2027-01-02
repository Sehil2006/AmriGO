// GET /api/session
// Validates the current session against the AUMS portal home page.
// Mirrors AumsAuthClient.validateSession().

import {
  ENDPOINTS,
  fetchWithCookies,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  json,
  jsonError,
  corsOptions,
  getRequestCookies,
  clearPortalSetCookieHeader,
} from '../_utils.js';


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const cookie = getRequestCookies(request);

  try {
    const { response, cookies } = await fetchWithCookies(
      ENDPOINTS.portalHome,
      { method: 'GET', cookie }
    );

    const finalUrl = response.url;
    const html = await response.text();

    if (isCasLoginUrl(finalUrl)) {
      return json({ valid: false, reason: 'EXPIRED' });
    }
    if (hasSessionConflict(html)) {
      return json({ valid: false, reason: 'CONFLICT' }, 409);
    }
    if (hasLoginForm(html)) {
      return json({ valid: false, reason: 'EXPIRED' });
    }
    if (!response.ok) {
      return json({ valid: false, reason: 'UNKNOWN' }, 502);
    }

    return json({
      valid: true,
      cookies: cookies || cookie,
    });
  } catch (err) {
    console.error('Session validate error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

export async function DELETE() {
  return json({ cleared: true }, 200, { 'Set-Cookie': clearPortalSetCookieHeader() });
}
