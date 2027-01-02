// GET /api/attendance/report?semesterId=X&semesterLabel=Y
// Fetches and parses the attendance report for a semester.
// Mirrors AttendanceApi.fetchReport() + AttendanceParser.parseReport().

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
  parseStudentProfile,
} from '../_utils.js';

const ACTION_CHANGE_SEMESTER = 'UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN';
const ACTION_SHOW_SUMMARY = 'UMS-ATD_SHOW_ATDSUMMARY_SCREEN';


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
    // Step 1: GET the init page (establishes page state).
    const { response: initResp, cookies: initCookies } = await fetchWithCookies(
      ENDPOINTS.attendancePage,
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

    // Step 2: POST change semester action.
    const changeMergeCookies = mergeCookies(cookie, initCookies);
    const changeBody = new URLSearchParams();
    changeBody.append('Page_refIndex_hidden', '1');
    changeBody.append('htmlPageTopContainer_action', ACTION_CHANGE_SEMESTER);
    changeBody.append('htmlPageTopContainer_selectSem', semesterId);
    changeBody.append('htmlPageTopContainer_selectCourse', '0');
    changeBody.append('htmlPageTopContainer_selectType', '0');
    changeBody.append('htmlPageTopContainer_status', '');
    changeBody.append('htmlPageTopContainer_notify', 'I');

    const { response: changeResp, cookies: changeCookies } = await fetchWithCookies(
      ENDPOINTS.attendancePage,
      {
        method: 'POST',
        body: changeBody.toString(),
        cookie: changeMergeCookies,
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Referer': ENDPOINTS.attendancePage,
        },
      }
    );

    const changeHtml = await changeResp.text();
    const changeFinalUrl = changeResp.url;

    if (isCasLoginUrl(changeFinalUrl) || hasLoginForm(changeHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(changeHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!changeResp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    // Step 3: POST show summary action.
    const summaryMergeCookies = mergeCookies(cookie, changeCookies);
    const summaryBody = new URLSearchParams();
    summaryBody.append('Page_refIndex_hidden', '1');
    summaryBody.append('htmlPageTopContainer_action', ACTION_SHOW_SUMMARY);
    summaryBody.append('htmlPageTopContainer_selectSem', semesterId);
    summaryBody.append('htmlPageTopContainer_selectCourse', '0');
    summaryBody.append('htmlPageTopContainer_selectType', '0');
    summaryBody.append('htmlPageTopContainer_status', '');
    summaryBody.append('htmlPageTopContainer_notify', 'I');

    const { response: summaryResp, cookies: summaryCookies } = await fetchWithCookies(
      ENDPOINTS.attendancePage,
      {
        method: 'POST',
        body: summaryBody.toString(),
        cookie: summaryMergeCookies,
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          'Referer': ENDPOINTS.attendancePage,
        },
      }
    );

    const summaryHtml = await summaryResp.text();
    const summaryFinalUrl = summaryResp.url;

    if (isCasLoginUrl(summaryFinalUrl) || hasLoginForm(summaryHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(summaryHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!summaryResp.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    // Step 4: Parse the report.
    const $ = parseHtml(summaryHtml);

    const allRows = $('tr');

    // Find header row: leaf row (no nested table) with recognizable columns.
    let headerRow = null;
    let columns = null;
    allRows.each((_, row) => {
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      const cols = columnsFor(cells);
      if (cols) {
        headerRow = $row;
        columns = cols;
        return false; // break
      }
    });

    if (!headerRow || !columns) {
      return jsonError('PORTAL_CHANGED', 'Could not parse attendance table from portal.', 502);
    }

    const table = headerRow.closest('table');
    const tableRows = table.find('tr').filter((_, row) => {
      return $(row).closest('table')[0] === table[0];
    });
    const headerIndex = tableRows.index(headerRow);

    const fetchedAt = Date.now();
    const courses = [];

    tableRows.each((idx, row) => {
      if (idx <= headerIndex) return;
      const $row = $(row);
      if ($row.find('table').length > 0) return;
      const cells = rowCells($row);
      if (cells.length === 0) return;
      // Skip header-like rows and total rows.
      if (columnsFor(cells)) return;
      if (cells.some((c) => c.toLowerCase() === 'total')) return;

      const code = cells[columns.code] || '';
      const name = cells[columns.name] || '';
      if (!code.trim() && !name.trim()) return;

      const held = parseNumber(cells[columns.held] || '');
      const attended = parseNumber(cells[columns.attended] || '');
      let percentage = null;
      if (columns.percentage != null) {
        percentage = parseNumber(cells[columns.percentage] || '');
      }
      if (percentage == null && held != null && held > 0 && attended != null) {
        percentage = (attended / held) * 100;
      }

      courses.push({
        code: code.trim(),
        name: name.trim(),
        type: (cells[columns.type] || '').trim(),
        academicPeriod: (cells[columns.period] || '').trim(),
        examType: (cells[columns.examType] || '').trim(),
        classesHeld: held,
        classesAttended: attended,
        percentage,
      });
    });

    // Weighted overall percentage.
    let overallPercentage = null;
    const totalHeld = courses.reduce((sum, c) => sum + (c.classesHeld || 0), 0);
    const totalAttended = courses.reduce((sum, c) => sum + (c.classesAttended || 0), 0);
    if (totalHeld > 0) {
      overallPercentage = (totalAttended / totalHeld) * 100;
    }

    // Parse student profile from same page using shared parser (handles colon-less AUMS markup).
    const profile = parseStudentProfile(summaryHtml);

    const allCookies = mergeCookies(cookie, summaryCookies, changeCookies, initCookies);

    return json({
      semesterId,
      semesterLabel,
      courses,
      overallPercentage,
      fetchedAt,
      profile,
      cookies: allCookies || cookie,
    });
  } catch (err) {
    console.error('Attendance report error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function columnsFor(cells) {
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
  const code = find('course code', 'course  code', 'code');
  const name = find('course name', 'course');
  const held = find(
    'no of classes', 'no. of classes', 'no. of class',
    'classes held', 'total classes', 'hours'
  );
  const attended = find('class attended', 'classes attended', 'attended');
  if (code == null || name == null || held == null || attended == null) return null;
  if (new Set([code, name, held, attended]).size !== 4) return null;
  const percentage = find('percentage', '%');
  const examType = find('exam type');
  const typeIdx = lower.findIndex((cell) =>
    cell === 'type' || (cell.length <= 30 && cell.includes('type') && !cell.includes('exam'))
  );
  const type = typeIdx >= 0 ? typeIdx : null;
  const period = find('academic period', 'period');
  return { code, name, type, period, examType, held, attended, percentage };
}

function parseNumber(raw) {
  const cleaned = String(raw || '')
    .replace(/,/g, '')
    .replace(/%/g, '')
    .trim();
  if (!cleaned || cleaned === '-' || cleaned === '--' || cleaned.toUpperCase() === 'NP') return null;
  const n = parseFloat(cleaned);
  return isNaN(n) ? null : n;
}
