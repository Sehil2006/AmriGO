// GET /api/marks/report?semesterId=X&semesterLabel=Y
// Fetches and parses the marks report for a semester.
// Mirrors MarksApi.fetchReport() + MarksParser.parseReport().

import {
  ENDPOINTS,
  fetchWithCookies,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  parseHtml,
  normalize,
  rowCells,
  parsePortalDate,
  json,
  jsonError,
  corsOptions,
  getRequestCookies,
  mergeCookies,
} from '../_utils.js';

const ACTION_SELECT_SEMESTER = 'UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN';

const nonCourseHeaders = new Set(['total', 'grade', 'result', 'credits']);


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const { searchParams } = new URL(request.url);
  const semesterId = searchParams.get('semesterId');
  const semesterLabel = searchParams.get('semesterLabel') || 'Semester';
  const cookie = getRequestCookies(request);

  if (!semesterId) {
    return jsonError('INVALID_REQUEST', 'semesterId is required.', 400);
  }

  try {
    // Step 1: GET the init page.
    const { response: initResp, cookies: initCookies } = await fetchWithCookies(
      ENDPOINTS.marksPage,
      { method: 'GET', cookie }
    );

    const initHtml = await initResp.text();
    const initFinalUrl = initResp.url;

    if (isCasLoginUrl(initFinalUrl) || hasLoginForm(initHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(initHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!initResp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    // Step 2: POST semester selection.
    const semesterCookies = mergeCookies(cookie, initCookies);
    const body = new URLSearchParams();
    body.append('Page_refIndex_hidden', '1');
    body.append('htmlPageTopContainer_action', ACTION_SELECT_SEMESTER);
    body.append('htmlPageTopContainer_selectStep', semesterId);
    body.append('htmlPageTopContainer_status', '');
    body.append('htmlPageTopContainer_notify', 'I');

    const { response: resp, cookies: respCookies } = await fetchWithCookies(
      ENDPOINTS.marksPage,
      {
        method: 'POST',
        body,
        cookie: semesterCookies,
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Referer': ENDPOINTS.marksPage,
        },
      }
    );

    const html = await resp.text();
    const finalUrl = resp.url;

    if (isCasLoginUrl(finalUrl) || hasLoginForm(html)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(html)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!resp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    const $ = parseHtml(html);

    const allRows = $('tr');

    // Find header row: leaf row with recognizable marks header.
    let headerRow = null;
    let header = null;
    allRows.each((_, row) => {
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      const h = headerFor(cells);
      if (h) {
        headerRow = $row;
        header = h;
        return false;
      }
    });

    if (!headerRow || !header) {
      // Mirrors MarksParser.isNoDataPage(): valid empty report when portal reports no data.
      const status = normalize($('input[name=htmlPageTopContainer_status]').attr('value') || '');
      const hasMarksSelect = $('select[name=htmlPageTopContainer_selectStep]').length > 0;
      const hasMarksContainer = $('#marks').length > 0;
      const bodyText = normalize($('body').text() || '').toLowerCase();
      const isNoData =
        /not published|no record|no data|not found/i.test(status) ||
        (hasMarksSelect && hasMarksContainer && status.length > 0) ||
        /result not published|no records found|no data found/i.test(bodyText);
      if (isNoData) {
        return json({
          semesterId,
          semesterLabel,
          courses: [],
          components: [],
          fetchedAt: Date.now(),
          status,
          cookies: mergeCookies(cookie, respCookies, initCookies) || cookie,
        });
      }
      return jsonError('PORTAL_CHANGED', 'Could not parse marks table from portal.', 502);
    }

    const table = headerRow.closest('table');
    const tableRows = table.find('tr').filter((_, row) => {
      return $(row).closest('table')[0] === table[0];
    });
    const headerIndex = tableRows.index(headerRow);

    const courseCodes = header.courseIndexes.map((idx) => {
      const cells = rowCells(headerRow);
      return cells[idx] || '';
    });

    const fetchedAt = Date.now();
    const components = [];

    tableRows.each((idx, row) => {
      if (idx <= headerIndex) return;
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      if (cells.length <= Math.max(header.exam, header.period, header.type)) return;
      // Skip header-like rows.
      if (headerFor(cells)) return;

      const examName = (cells[header.exam] || '').trim();
      const academicPeriod = (cells[header.period] || '').trim();
      const examType = (cells[header.type] || '').trim();
      if (!examName && !academicPeriod && !examType) return;
      if (examName.toLowerCase() === 'total') return;

      const values = header.courseIndexes.map((idx) => {
        return parseCell(cells[idx] || '');
      });

      components.push({
        examName,
        academicPeriod,
        examType,
        cells: values,
      });
    });

    const allCookies = mergeCookies(cookie, respCookies, initCookies);

    return json({
      semesterId,
      semesterLabel,
      courses: courseCodes.map((code) => ({ code: code.trim() })),
      components,
      fetchedAt,
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Marks report error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function headerFor(cells) {
  if (cells.length < 4) return null;
  const lower = cells.map((c) => c.toLowerCase());
  const find = (...terms) => {
    const exact = lower.findIndex((cell) => terms.some((t) => cell === t));
    if (exact >= 0) return exact;
    const partial = lower.findIndex((cell) =>
      cell.length <= 30 && terms.some((t) => cell.includes(t))
    );
    return partial >= 0 ? partial : null;
  };
  const exam = find('exam name', 'exam');
  if (exam == null) return null;
  const period = find('academic period', 'period');
  if (period == null) return null;
  const type = find('exam type');
  if (type == null) return null;
  if (new Set([exam, period, type]).size !== 3) return null;

  const valueStart = Math.max(exam, period, type) + 1;
  const courseIndexes = [];
  for (let i = valueStart; i < cells.length; i++) {
    const label = lower[i];
    if (label && !nonCourseHeaders.has(label)) {
      courseIndexes.push(i);
    }
  }
  if (courseIndexes.length === 0) return null;

  return { exam, period, type, courseIndexes };
}

function parseCell(raw) {
  const text = normalize(raw);
  if (!text) return { display: '', value: null, status: 'EMPTY' };
  if (text.toUpperCase() === 'NP' || /not published/i.test(text)) {
    return { display: text, value: null, status: 'NOT_PUBLISHED' };
  }
  const numeric = parseFloat(text.replace(/,/g, '').replace(/%/g, '').trim());
  if (!isNaN(numeric)) {
    return { display: text, value: numeric, status: 'SCORE' };
  }
  return { display: text, value: null, status: 'OTHER' };
}
