// GET /api/attendance/semesters
// Fetches semester options from the attendance page.
// Mirrors AttendanceApi.fetchSemesterOptions() + AttendanceParser.parseSemesters().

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
} from '../_utils.js';


export async function OPTIONS() {
  return corsOptions();
}

export async function GET(request) {
  const cookie = getRequestCookies(request);

  try {
    const { response, cookies } = await fetchWithCookies(
      ENDPOINTS.attendancePage,
      { method: 'GET', cookie }
    );

    const finalUrl = response.url;
    const html = await response.text();

    if (isCasLoginUrl(finalUrl) || hasLoginForm(html)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(html)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!response.ok) {
      return jsonError('PORTAL_CHANGED', 'AUMS returned an unexpected page.', 502);
    }

    const $ = parseHtml(html);
    const semesterText = /semester|sem\s*\d/i;

    let select = $('select[name=htmlPageTopContainer_selectSem]');
    if (select.length === 0) {
      select = $("select[name*=selectSem], select[id*=selectSem]").first();
    }
    if (select.length === 0) {
      select = $('select').first().filter((_, el) => {
        const $el = $(el);
        return $el.find('option').toArray().some((o) =>
          semesterText.test(normalize($(o).text()))
        );
      });
    }
    if (select.length === 0) {
      return jsonError('PORTAL_CHANGED', 'Semester selector not found on portal.', 502);
    }

    const options = [];
    select.find('option').each((_, opt) => {
      const $opt = $(opt);
      const id = ($opt.attr('value') || '').trim();
      if (!id || id === '0') return;
      const label = normalize($opt.text());
      const resolvedLabel = label
        ? /^\d+$/.test(label)
          ? `Semester ${label}`
          : label
        : `Semester ${id}`;
      options.push({ id, label: resolvedLabel });
    });

    let selected = select.find('option[selected]').attr('value');
    if (!selected || selected === '0') {
      selected = $('input[name=htmlPageTopContainer_selectSem]').attr('value');
    }
    if (selected && selected !== '0') {
      selected = options.find((o) => o.id === selected)?.id || selected;
    }

    return json({
      semesters: options,
      selectedId: selected || null,
      cookies: cookies || cookie,
    });
  } catch (err) {
    console.error('Attendance semesters error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}
