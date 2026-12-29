// GET /api/sites/download?url=<encoded>
// Proxies a file download from the AUMS portal, returning the binary with the
// correct Content-Type and Content-Disposition headers.
// Mirrors SitesApi.download().

import {
  fetchWithCookies,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  json,
  jsonError,
  corsOptions,
  getRequestCookies,
  ensureSakaiPortal,
} from '../_utils.js';

const MAX_BINARY_BYTES = 50 * 1024 * 1024;


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const { searchParams } = new URL(request.url);
  const url = searchParams.get('url') || '';
  const cookie = getRequestCookies(request);

  if (!url) {
    return jsonError('INVALID_REQUEST', 'url is required.', 400);
  }

  try {
    const requestUrl = new URL(url);
    if (requestUrl.protocol !== 'https:') {
      return jsonError('PORTAL_CHANGED', 'Only HTTPS download URLs are allowed.', 400);
    }

    // Ensure portal session.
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

    const { response, cookies } = await fetchWithCookies(url, {
      method: 'GET',
      cookie: mergedCookie,
    });
    const finalUrl = response.url;

    if (isCasLoginUrl(finalUrl)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (!response.ok) {
      const status = response.status === 403 || response.status === 404 ? 'NOT_FOUND' : 'UNKNOWN';
      return jsonError(status, `Download failed with HTTP ${response.status}.`, response.status);
    }

    const contentType = response.headers.get('Content-Type') || '';
    const mime = contentType.split(';')[0].trim() || 'application/octet-stream';

    // If it's HTML, check for session issues before treating as a file.
    if (/text\/html/i.test(mime)) {
      const text = await response.text();
      if (hasSessionConflict(text)) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      if (hasLoginForm(text)) {
        return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
      }
    }

    const bytes = await response.arrayBuffer();
    if (bytes.byteLength > MAX_BINARY_BYTES) {
      return jsonError('UNKNOWN', 'This file is too large to download.', 413);
    }

    const disposition = response.headers.get('Content-Disposition') || '';
    let name = filenameFromDisposition(disposition);
    if (!name) {
      name = finalUrl.pathname.split('/').pop() || 'download';
    }

    return new Response(bytes, {
      status: 200,
      headers: {
        'Content-Type': mime,
        'Content-Disposition': `attachment; filename="${name}"`,
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Credentials': 'true',
      },
    });
  } catch (err) {
    console.error('Sites download error:', err);
    return jsonError('NETWORK', 'Could not download the file.', 502);
  }
}

function filenameFromDisposition(disposition) {
  if (!disposition) return null;
  const star = /filename\*\s*=\s*([^']*)'[^']*'([^;]+)/i.exec(disposition);
  if (star) {
    const charset = star[1] || 'UTF-8';
    const encoded = star[2].trim().replace(/^"|"$/g, '');
    try {
      const decoded = decodeURIComponent(encoded.replace(/%([0-9A-F]{2})/g, (_, hex) => String.fromCharCode(parseInt(hex, 16))));
      if (decoded) return decoded;
    } catch {
      // fall through
    }
  }
  const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(disposition);
  if (plain) return plain[1].trim();
  return null;
}
