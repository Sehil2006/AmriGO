// GET /api/sites/assignments?toolUrl=<encoded>
// Fetches the assignments list for a course site.
// Mirrors SitesApi.fetchAssignments() + SitesParser.parseAssignments().

import {
  fetchWithCookies,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  parseHtml,
  normalize,
  rowCells,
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
  const toolUrl = searchParams.get('toolUrl') || '';
  const cookie = getRequestCookies(request);

  if (!toolUrl) {
    return jsonError('INVALID_REQUEST', 'toolUrl is required.', 400);
  }

  try {
    const requestUrl = new URL(toolUrl);
    if (requestUrl.protocol !== 'https:') {
      return jsonError('PORTAL_CHANGED', 'Only HTTPS tool URLs are allowed.', 400);
    }

    // Add doView_student to reset the Assignments tool to list view.
    requestUrl.searchParams.set('sakai_action', 'doView_student');
    const listUrl = requestUrl.href;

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

    const { response: resp, cookies: respCookies } = await fetchWithCookies(listUrl, {
      method: 'GET',
      cookie: mergedCookie,
    });
    const html = await resp.text();
    const finalUrl = resp.url;

    if (isCasLoginUrl(finalUrl) || hasLoginForm(html)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(html)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!resp.ok) {
      return jsonError('NOT_FOUND', 'Assignments page not found.', 404);
    }

    const $ = parseHtml(html, finalUrl);
    let body = $('.portletBody').first();
    if (body.length === 0) body = $('body');
    const bodyText = normalize(body.text() || '').toLowerCase();

    if (
      /there are currently no assignments at this location|there are no assignments/i.test(
        bodyText
      )
    ) {
      return json({
        assignments: [],
        cookies: respCookies || mergedCookie,
      });
    }

    let assignments = null;
    $('table').each((_, table) => {
      const $table = $(table);
      const rows = $table.find('tr').filter((_, row) => {
        return $(row).closest('table')[0] === $table[0];
      });
      const headerIndex = rows.indexOfFirstLeaf(rows, (row) => {
        const cells = rowCells($(row));
        return assignmentColumns(cells) != null;
      });
      if (headerIndex < 0) return;
      const columns = assignmentColumns(rowCells($(rows[headerIndex])));
      if (!columns) return;

      const found = [];
      rows.each((idx, row) => {
        if (idx <= headerIndex) return;
        const $row = $(row);
        if ($row.find('table').length > 0) return;
        const cells = rowCells($row);
        if (cells.length <= columns.title) return;
        const cellElements = $row.children('td, th');
        const titleCell = cellElements.eq(columns.title);
        const anchor = titleCell.find('a[href]').first();
        if (!anchor || anchor.length === 0) return;
        let href = (anchor.attr('href') || '').trim();
        if (!href || href.startsWith('#') || /^javascript:/i.test(href)) return;
        const title = normalize(anchor.text()) || (cells[columns.title] || '').trim();
        if (!title) return;
        let detailUrl = null;
        try {
          detailUrl = new URL(href, finalUrl).href;
        } catch {
          detailUrl = href;
        }
        if (!isHttpsUrl(detailUrl)) return;

        found.push({
          title,
          status: (cells[columns.status] || '').trim(),
          openDate: (columns.open != null ? (cells[columns.open] || '') : '').trim(),
          dueDate: (columns.due != null ? (cells[columns.due] || '') : '').trim(),
          detailUrl,
        });
      });
      assignments = found;
      return false; // break outer each
    });

    if (assignments == null) {
      return jsonError('PORTAL_CHANGED', 'Could not parse assignments table from portal.', 502);
    }

    const allCookies = mergeCookies(cookie, respCookies, portalCookies);

    return json({
      assignments,
      cookies: allCookies || mergedCookie,
    });
  } catch (err) {
    console.error('Sites assignments error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}

// Find first leaf row index matching a predicate.
function indexOfFirstLeaf(rows, predicate) {
  let found = -1;
  rows.each((idx, row) => {
    const $row = $(row);
    if ($row.find('table').length > 0) return;
    if (predicate(row)) {
      found = idx;
      return false;
    }
  });
  return found;
}

function assignmentColumns(cells) {
  if (cells.length < 3) return null;
  const lower = cells.map((c) => c.toLowerCase());
  const find = (...terms) => {
    const exact = lower.findIndex((cell) => terms.some((t) => cell === t));
    if (exact >= 0) return exact;
    const partial = lower.findIndex((cell) =>
      cell.length <= 40 && terms.some((t) => cell.includes(t))
    );
    return partial >= 0 ? partial : null;
  };
  const title = find('assignment title', 'title');
  const status = find('status');
  const open = find('open date');
  const due = find('due date');
  if (title == null || status == null) return null;
  const all = [title, status, open, due].filter((x) => x != null);
  if (new Set(all).size !== all.length) return null;
  return { title, status, open: open ?? undefined, due: due ?? undefined };
}
