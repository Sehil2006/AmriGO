// GET /api/profile
// Extracts the student profile (name, roll number, program/branch) from the
// attendance page HTML, mirroring AttendanceParser.parseStudentProfile().

import {
  ENDPOINTS,
  fetchWithCookies,
  getRequestCookies,
  mergeCookies,
  buildPortalSetCookieHeader,
  isCasLoginUrl,
  hasLoginForm,
  hasSessionConflict,
  parseHtml,
  parseStudentProfile,
  normalize,
  rowCells,
  json,
  jsonError,
  corsOptions,
} from '../_utils.js';

const ACTION_CHANGE_SEMESTER = 'UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN';
const ACTION_SHOW_SUMMARY = 'UMS-ATD_SHOW_ATDSUMMARY_SCREEN';

export async function OPTIONS() {
  return corsOptions();
}

function hasAttendanceCourses(html) {
  const $ = parseHtml(html);
  let count = 0;
  $('tr').each((_, row) => {
    const $row = $(row);
    if ($row.find('table').length > 0) return;
    const cells = rowCells($row);
    if (cells.length >= 6 && /\d/.test(cells[5] || '') && !/no of classes/i.test(cells[5] || '')) {
      count += 1;
    }
  });
  return count > 0;
}

function getSemesterCandidates(html) {
  const $ = parseHtml(html);
  const semesterText = /semester|sem\s*\d/i;

  let select = $('select[name=htmlPageTopContainer_selectSem]');
  if (select.length === 0) {
    select = $('select[name*=selectSem], select[id*=selectSem]').first();
  }
  if (select.length === 0) {
    select = $('select').filter((_, el) => {
      return $(el).find('option').toArray().some((o) =>
        semesterText.test(normalize($(o).text()))
      );
    }).first();
  }
  if (select.length === 0) return [];

  const options = [];
  select.find('option').each((_, opt) => {
    const id = ($(opt).attr('value') || '').trim();
    if (id && id !== '0') options.push(id);
  });

  let selectedId = (select.find('option[selected]').attr('value') || '').trim();
  if (!selectedId || selectedId === '0') {
    selectedId = ($('input[name=htmlPageTopContainer_selectSem]').attr('value') || '').trim();
  }

  const candidates = [];
  if (selectedId && options.includes(selectedId)) candidates.push(selectedId);
  for (const id of options) {
    if (!candidates.includes(id)) candidates.push(id);
  }
  return candidates;
}

function attendanceFormBody(action, semesterId) {
  const params = new URLSearchParams();
  params.append('Page_refIndex_hidden', '1');
  params.append('htmlPageTopContainer_action', action);
  params.append('htmlPageTopContainer_selectSem', semesterId);
  params.append('htmlPageTopContainer_selectCourse', '0');
  params.append('htmlPageTopContainer_selectType', '0');
  params.append('htmlPageTopContainer_status', '');
  params.append('htmlPageTopContainer_notify', 'I');
  return params.toString();
}

export async function GET(request) {
  const cookie = getRequestCookies(request);

  try {
    const { response, cookies, html, finalUrl } = await fetchWithCookies(
      ENDPOINTS.attendancePage,
      { method: 'GET', cookie }
    );

    const resolvedUrl = finalUrl || response.url;
    if (isCasLoginUrl(resolvedUrl) || hasLoginForm(html)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(html)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!response.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    let currentCookies = mergeCookies(cookie, cookies);
    let profile = parseStudentProfile(html);

    if (!profile) {
      const candidates = getSemesterCandidates(html);
      let populatedCount = 0;

      for (let i = 0; i < candidates.length && i < 6; i += 1) {
        const semesterId = candidates[i];

        if (i === 0) {
          const changeRes = await fetchWithCookies(ENDPOINTS.attendancePage, {
            method: 'POST',
            body: attendanceFormBody(ACTION_CHANGE_SEMESTER, semesterId),
            cookie: currentCookies,
            headers: {
              'Content-Type': 'application/x-www-form-urlencoded',
              Referer: ENDPOINTS.attendancePage,
            },
          });
          if (isCasLoginUrl(changeRes.finalUrl || changeRes.response.url) || hasLoginForm(changeRes.html)) {
            return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
          }
          if (hasSessionConflict(changeRes.html)) {
            return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
          }
          currentCookies = mergeCookies(currentCookies, changeRes.cookies);
          profile = parseStudentProfile(changeRes.html);
          if (profile) break;
        }

        const summaryRes = await fetchWithCookies(ENDPOINTS.attendancePage, {
          method: 'POST',
          body: attendanceFormBody(ACTION_SHOW_SUMMARY, semesterId),
          cookie: currentCookies,
          headers: {
            'Content-Type': 'application/x-www-form-urlencoded',
            Referer: ENDPOINTS.attendancePage,
          },
        });
        if (isCasLoginUrl(summaryRes.finalUrl || summaryRes.response.url) || hasLoginForm(summaryRes.html)) {
          return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
        }
        if (hasSessionConflict(summaryRes.html)) {
          return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
        }
        currentCookies = mergeCookies(currentCookies, summaryRes.cookies);

        profile = parseStudentProfile(summaryRes.html);
        if (profile) break;

        if (hasAttendanceCourses(summaryRes.html)) {
          populatedCount += 1;
          if (populatedCount >= 2) break;
        }
      }
    }

    const setCookie = buildPortalSetCookieHeader(currentCookies);
    return json(
      {
        profile: profile || null,
        ...(profile ? {} : { warning: 'PROFILE_NOT_FOUND' }),
        cookies: currentCookies,
      },
      200,
      setCookie ? { 'Set-Cookie': setCookie } : {}
    );
  } catch (err) {
    console.error('Profile error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}
