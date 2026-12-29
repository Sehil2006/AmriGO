// GET /api/sites/resources?url=<encoded>&path=<path>
// Fetches a resource directory (folder contents) from a course site.
// Mirrors SitesApi.fetchResourceDirectory() + SitesParser.parseResourceDirectory().

import {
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


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const { searchParams } = new URL(request.url);
  const url = searchParams.get('url') || '';
  const path = searchParams.get('path') || '';
  const cookie = getRequestCookies(request);

  if (!url) {
    return jsonError('INVALID_REQUEST', 'url is required.', 400);
  }

  try {
    const requestUrl = new URL(url);
    if (requestUrl.protocol !== 'https:') {
      return jsonError('PORTAL_CHANGED', 'Only HTTPS resource URLs are allowed.', 400);
    }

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

    const mergedCookie = [portalCookies, cookie].filter(Boolean).join('; ');

    const { response: dirResp, cookies: dirCookies, finalUrl: dirResolvedUrl } = await fetchWithCookies(url, {
      method: 'GET',
      cookie: mergedCookie,
    });
    const dirHtml = await dirResp.text();
    const dirFinalUrl = dirResolvedUrl || dirResp.url;

    if (isCasLoginUrl(dirFinalUrl) || hasLoginForm(dirHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(dirHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!dirResp.ok) {
      return jsonError('NOT_FOUND', 'Resource directory not found.', 404);
    }

    const $ = parseHtml(dirHtml, dirFinalUrl);
    const container = $('.directoryIndex');
    if (container.length === 0) {
      return jsonError('PORTAL_CHANGED', 'Resource directory not found on portal.', 502);
    }

    const baseHttpUrl = new URL(dirFinalUrl);
    const directItems = container.find('ul > li').toArray();
    const entries = [];

    const seenUrls = new Set();
    for (const li of directItems) {
      const $li = $(li);
      let anchor = $li.find('a[href]').first();
    if (anchor.length === 0) anchor = $li.find('a[data-url]').first();
      if (!anchor || anchor.length === 0) continue;

      let rawHref = (anchor.attr('href') || '').trim();
      const hrefAttr =
        rawHref && !rawHref.startsWith('#') && !/^javascript:/i.test(rawHref)
          ? rawHref
          : '';
      let dataUrl = (anchor.attr('data-url') || '').trim();
      if (!dataUrl) dataUrl = ($li.attr('data-url') || '').trim();
      const href = hrefAttr || dataUrl;
      if (!href) continue;

      let name = normalize(anchor.text());
      if (!name) name = normalize($li[0].firstChild?.textContent || '');
      if (!name || name === '.' || name === '..') continue;

      let absoluteUrl;
      try {
        if (hrefAttr && anchor.length) {
          absoluteUrl = new URL(hrefAttr, dirFinalUrl).href;
        } else if (/^https?:\/\//i.test(href)) {
          absoluteUrl = href;
        } else {
          absoluteUrl = new URL(href, dirFinalUrl).href;
        }
      } catch {
        absoluteUrl = href;
      }

      if (!isHttpsUrl(absoluteUrl)) continue;

      const isFolder =
        $li.hasClass('folder') ||
        $li.attr('data-url') !== undefined ||
        anchor.hasClass('folder') ||
        anchor.attr('data-url') !== undefined ||
        $li.children('ul').length > 0 ||
        $li.attr('class').split(/\s+/).some((c) => c.toLowerCase().includes('folder')) ||
        anchor.attr('class').split(/\s+/).some((c) => c.toLowerCase().includes('folder')) ||
        href.endsWith('/');

      if (seenUrls.has(absoluteUrl)) continue;
      seenUrls.add(absoluteUrl);

      // Compute relative content path.
      let relativePath = '';
      try {
        const parsed = new URL(absoluteUrl);
        const prefix = '/access/content/group/';
        const marker = parsed.pathname.indexOf(prefix);
        if (marker >= 0) {
          const rest = parsed.pathname.substring(marker + prefix.length);
          const slash = rest.indexOf('/');
          relativePath = slash >= 0 ? rest.substring(slash + 1) : '';
          relativePath = decodeURIComponent(relativePath).replace(/\/+$/, '');
        }
      } catch {
        // keep empty
      }

      entries.push({
        name,
        url: absoluteUrl,
        relativePath,
        isFolder,
      });
    }

    const allCookies = mergeCookies(cookie, dirCookies, portalCookies);

    return json({
      path: path.replace(/\/+$/, ''),
      url: dirFinalUrl,
      entries,
      fetchedAt: Date.now(),
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Sites resources error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}
