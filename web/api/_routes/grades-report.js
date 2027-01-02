// GET /api/grades/report?semesterId=X&semesterLabel=Y
// Fetches and parses the grades report for a semester.
// Mirrors GradesApi.fetchReport() + GradesParser.parseReport().

import {
  ENDPOINTS,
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
} from '../_utils.js';

const ACTION_SELECT_SEMESTER = 'UMS-EVAL_STUDPERFORMSURVEY_CHANGESEM_SCREEN';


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
    // Step 1: GET the init page (required before POST on grades page).
    const { response: initResp, cookies: initCookies } = await fetchWithCookies(
      ENDPOINTS.gradesPage,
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
      ENDPOINTS.gradesPage,
      {
        method: 'POST',
        body,
        cookie: semesterCookies,
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Referer': ENDPOINTS.gradesPage,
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

    const gradesContainer = $('#Grades');
    const isGradesPage =
      gradesContainer.length > 0 ||
      $('form[name=gradeForm]').length > 0 ||
      $('select[name=htmlPageTopContainer_selectStep]').length > 0;
    if (!isGradesPage) {
      return jsonError('PORTAL_CHANGED', 'Not a grades page.', 502);
    }

    const statusInput = $('input[name=htmlPageTopContainer_status]');
    const status = normalize(statusInput.attr('value') || '');
    const pageText = normalize($('body').text() || '');
    const pageSaysNoData =
      /not published|no record|no data|not found/i.test(status) ||
      /result not published/i.test(pageText);

    // Parse official CGPA.
    const cgpaMatch = /Current\s+CGPA\s*:\s*([0-9]+(?:\.[0-9]+)?)/i.exec(pageText);
    const officialCgpa = cgpaMatch ? parseFloat(cgpaMatch[1]) : null;
    const officialCgpaFinal = officialCgpa > 0 && isFinite(officialCgpa) ? officialCgpa : null;

    if (gradesContainer.length === 0) {
      if (pageSaysNoData) {
        return json({
          semesterId,
          semesterLabel,
          status,
          entries: [],
          fetchedAt: Date.now(),
          officialCgpa: officialCgpaFinal,
          cookies: respCookies || cookie,
        });
      }
      return jsonError('PORTAL_CHANGED', 'Could not parse grades page from portal.', 502);
    }

    // Find header row.
    let headerRow = null;
    let header = null;
    gradesContainer.find('tr').each((_, row) => {
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      const h = gradesHeaderFor(cells);
      if (h) {
        headerRow = $row;
        header = h;
        return false;
      }
    });

    if (!headerRow || !header) {
      const containerText = normalize(gradesContainer.text() || '');
      const containerSaysNoData =
        /result not published|no records found|no data found|no grades/i.test(containerText);
      if (pageSaysNoData || containerSaysNoData) {
        return json({
          semesterId,
          semesterLabel,
          status,
          entries: [],
          fetchedAt: Date.now(),
          officialCgpa: officialCgpaFinal,
          cookies: respCookies || cookie,
        });
      }
      return jsonError('PORTAL_CHANGED', 'Could not parse grades table from portal.', 502);
    }

    const table = headerRow.closest('table');
    const tableRows = table.find('tr').filter((_, row) => {
      return $(row).closest('table')[0] === table[0];
    });
    const headerIndex = tableRows.index(headerRow);

    const fetchedAt = Date.now();
    const entries = [];
    let officialSgpa = null;

    tableRows.each((idx, row) => {
      if (idx <= headerIndex) return;
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      if (cells.length === 0) return;

      const type = (cells[header.type] || '').trim();

      // SGPA row.
      if (type.toLowerCase() === 'sgpa') {
        const gradeCell = (cells[header.grade] || '').trim();
        const parsed = parseSgpaNumber(gradeCell);
        officialSgpa = parsed ?? null;
        if (!officialSgpa) {
          const allNumbers = cells.map((c) => parseSgpaNumber(c)).filter(Boolean);
          officialSgpa = allNumbers.length > 0 ? allNumbers[0] : null;
        }
        return;
      }

      const entry = {
        semester: (cells[header.sem] || '').trim(),
        courseCode: (cells[header.code] || '').trim(),
        courseName: (cells[header.name] || '').trim(),
        academicTermPeriod: (cells[header.period] || '').trim(),
        type,
        grade: (cells[header.grade] || '').trim(),
      };
      if (gradesHeaderFor(cells)) return;
      if (!entry.courseCode && !entry.courseName && !entry.grade) return;
      entries.push(entry);
    });

    const allCookies = mergeCookies(cookie, respCookies, initCookies);

    return json({
      semesterId,
      semesterLabel,
      status,
      entries,
      fetchedAt,
      officialCgpa: officialCgpaFinal,
      officialSgpa,
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Grades report error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function gradesHeaderFor(cells) {
  if (cells.length < 2) return null;
  const lower = cells.map((c) => c.toLowerCase());
  const find = (...terms) => {
    const exact = lower.findIndex((cell) => terms.some((t) => cell === t));
    if (exact >= 0) return exact;
    const partial = lower.findIndex((cell) =>
      cell.length <= 40 && terms.some((t) => cell.includes(t))
    );
    return partial >= 0 ? partial : null;
  };
  const grade = find('grade');
  if (grade == null) return null;
  const code = find('course code');
  if (code == null) return null;
  const name = find('course name');
  if (name == null) return null;
  const period = find('academic term period', 'academic period');
  if (period == null) return null;
  const type = find('type');
  if (type == null) return null;
  const sem = find('sem', 'semester');
  if (sem == null) return null;
  return { sem, code, name, period, type, grade };
}

function parseSgpaNumber(raw) {
  const value = String(raw || '').trim();
  if (!value || !/^\d+(?:\.\d+)?$|^\.\d+$/.test(value)) return null;
  const n = parseFloat(value);
  return isFinite(n) ? n : null;
}
