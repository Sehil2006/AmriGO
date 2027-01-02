// GET /api/sites-terms
// Fetches course site terms from the Sakai portal.
// Mirrors SitesApi.fetchSites() + SitesParser.parseSites().

import {
  ENDPOINTS,
  ensureSakaiPortal,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  parseHtml,
  normalize,
  isJavascriptUrl,
  resolveUrl,
  cookieNamesFromHeader,
  json,
  jsonError,
  corsOptions,
  getRequestCookies,
  mergeCookies,
} from '../_utils.js';

const sitePathRegex = /\/portal\/site\/([^/?#]+)/;
const courseCodePattern = /^[A-Z0-9]{4,}$/;

export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const cookie = getRequestCookies(request);
  const sentNames = cookieNamesFromHeader(cookie);

  try {
    // Hit /portal directly when SAKAI2SESSIONID is already authenticated (fast path),
    // otherwise follow /portal/login to establish the Sakai session.
    const { response: portalResp, cookies: portalCookies, html: portalHtml, finalUrl: portalFinalUrlRaw } =
      await ensureSakaiPortal(cookie, ENDPOINTS.sakaiPortal);
    const portalFinalUrl = portalFinalUrlRaw || portalResp.url;

    const title = /<title[^>]*>([^<]*)<\/title>/i.exec(portalHtml)?.[1]?.trim() || '(none)';

    if (isCasLoginUrl(portalFinalUrl) || hasLoginForm(portalHtml)) {
      const hasSakai = /(?:^|;\s*)SAKAI2SESSIONID=/.test(cookie);
      console.warn(`[AmriGO Sites] Redirected to login (hadSakaiCookie=${hasSakai})`);
      return jsonError(
        'SESSION_EXPIRED',
        hasSakai
          ? 'Your Sites session expired. Please sign out and sign in again.'
          : 'Please sign out and sign in again to activate Sites access.',
        401
      );
    }
    if (hasSessionConflict(portalHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!portalResp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS portal login page unreachable.', 502);
    }

    const $ = parseHtml(portalHtml);
    const termNodes = $('.fav-sites-term');
    if (termNodes.length === 0) {
      console.warn(`[AmriGO Sites] No .fav-sites-term nodes found at ${portalFinalUrl} (title=${title})`);
      return jsonError('PORTAL_CHANGED', 'Site terms not found on portal.', 502);
    }

    const terms = [];
    termNodes.each((_, termNode) => {
      const $term = $(termNode);
      const termTitle = normalize(
        $term.find('h3.favorites-term-header').text() ||
        $term.find('h3').first().text() ||
        ''
      );
      if (!termTitle || termTitle.toLowerCase() === 'other') return;

      const sites = [];
      $term.find('.fav-sites-entry').each((_, entry) => {
        const $entry = $(entry);
        if ($entry.hasClass('my-workspace')) return;
        let anchor = $entry.find('.fav-title a[href]').first();
        if (anchor.length === 0) anchor = $entry.find('a[href]').first();
        if (anchor.length === 0) return;

        const href = (anchor.attr('href') || '').trim();
        if (!href || isJavascriptUrl(href) || href === '#') return;
        const absoluteUrl = resolveUrl(href, portalFinalUrl);
        const siteIdMatch = sitePathRegex.exec(absoluteUrl);
        if (!siteIdMatch) return;
        const siteId = decodeURIComponent(siteIdMatch[1]);
        const fullTitle = normalize(anchor.attr('title') || '') || normalize(anchor.text());
        if (!fullTitle || fullTitle.toLowerCase() === 'home') return;

        let courseCode = null;
        const lastSegment = fullTitle.split('.').pop()?.trim() || '';
        if (
          lastSegment.length >= 4 &&
          courseCodePattern.test(lastSegment) &&
          /[A-Z]/.test(lastSegment) &&
          /[0-9]/.test(lastSegment)
        ) {
          courseCode = lastSegment;
        }
        sites.push({ id: siteId, title: fullTitle, courseCode, termTitle });
      });

      if (sites.length > 0) {
        terms.push({ title: termTitle, sites });
      }
    });

    // Order terms: Even semester first, then odd (mirrors SiteTermOrder).
    terms.sort((a, b) => {
      const aEven = /Even/i.test(a.title);
      const bEven = /Even/i.test(b.title);
      if (aEven && !bEven) return -1;
      if (!aEven && bEven) return 1;
      return 0;
    });


    const allCookies = mergeCookies(cookie, portalCookies);
    return json({
      terms,
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Sites terms error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}
