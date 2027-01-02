// GET /api/sites/tools/:siteId
// Fetches tool links (Resources, Assignments) for a course site.
// Mirrors SitesApi.fetchTools() + SitesParser.parseTools().

import {
  ENDPOINTS,
  fetchWithCookies,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  parseHtml,
  normalize,
  json,
  jsonError,
  corsOptions,
  getRequestCookies,
  mergeCookies,
  ensureSakaiPortal,
} from '../_utils.js';

const scriptTitleRegex = /pageTitle\s*:\s*"([^"]+)"/;
const scriptLinkRegex = /pageLink\s*:\s*"([^"]+)"/;


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const { searchParams } = new URL(request.url);
  const siteId = searchParams.get('siteId') || '';
  const cookie = getRequestCookies(request);

  if (!siteId) {
    return jsonError('INVALID_REQUEST', 'siteId is required.', 400);
  }

  try {
    // Ensure portal session first.
    const { response: portalResp, cookies: portalCookies, finalUrl: portalResolvedUrl } = await ensureSakaiPortal(cookie);
    const portalHtml = await portalResp.text();
    const portalFinalUrl = (typeof portalResolvedUrl !== 'undefined' && portalResolvedUrl) || portalResp.url;
    if (isCasLoginUrl(portalFinalUrl) || hasLoginForm(portalHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(portalHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!portalResp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS portal login page unreachable.', 502);
    }

    const siteUrl = `${ENDPOINTS.BASE_URL}/portal/site/${encodeURIComponent(siteId.trim())}`;
    const baseUrl = new URL(siteUrl).origin;

    const { response: siteResp, cookies: siteCookies, finalUrl: siteResolvedUrl } = await fetchWithCookies(
      siteUrl,
      { method: 'GET', cookie: mergeCookies(cookie, portalCookies) }
    );
    const siteHtml = await siteResp.text();
    const siteFinalUrl = siteResolvedUrl || siteResp.url;

    if (isCasLoginUrl(siteFinalUrl) || hasLoginForm(siteHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(siteHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!siteResp.ok) {
      return jsonError('PORTAL_CHANGED', 'Site page unreachable.', 502);
    }

    const $ = parseHtml(siteHtml, siteFinalUrl);

    let resourcesUrl = null;
    let assignmentsUrl = null;

    const menu = $('#toolMenu');
    if (menu.length > 0) {
      menu.find('a[href]').each((_, anchor) => {
        const $a = $(anchor);
        const label = normalize($a.text());
        let absolute = (() => { const h = ($a.attr('href') || '').trim(); if (!h) return ''; try { return new URL(h, siteFinalUrl).href; } catch { return h; } })();
        if (!absolute || !isHttpsUrl(absolute)) return;
        if (label.toLowerCase() === 'resources' && !resourcesUrl) resourcesUrl = absolute;
        if (label.toLowerCase() === 'assignments' && !assignmentsUrl) assignmentsUrl = absolute;
      });

      // Recover current-tool links from menuMessage script.
      menu.find('script').each((_, script) => {
        const data = $(script).html() || '';
        const titleMatch = scriptTitleRegex.exec(data);
        if (!titleMatch) return;
        let label = normalize(titleMatch[1]);
        // Unescape basic HTML entities in the title using a cheerio scratch instance.
        try {
          const scratch = parseHtml(`<div>${titleMatch[1]}</div>`);
          label = normalize(scratch('div').text()) || label;
        } catch {
          // keep raw label
        }
        const linkMatch = scriptLinkRegex.exec(data);
        if (!linkMatch) return;
        let rawLink = linkMatch[1];
        let absolute = null;
        try {
          const resolved = new URL(rawLink, siteFinalUrl).href;
          absolute = resolved;
        } catch {
          absolute = rawLink;
        }
        if (!absolute || !isHttpsUrl(absolute)) return;
        if (label.toLowerCase() === 'resources' && !resourcesUrl) resourcesUrl = absolute;
        if (label.toLowerCase() === 'assignments' && !assignmentsUrl) assignmentsUrl = absolute;
      });
    }

    const allCookies = mergeCookies(cookie, siteCookies, portalCookies);

    return json({
      siteId,
      resourcesUrl,
      assignmentsUrl,
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Sites tools error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}
