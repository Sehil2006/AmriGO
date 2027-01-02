// GET /api/sites/assignment?detailUrl=<encoded>
// Fetches and parses a single assignment's detail page.
// Mirrors SitesApi.fetchAssignmentDetail() + SitesParser.parseAssignmentDetail().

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
  const detailUrl = searchParams.get('detailUrl') || '';
  const cookie = getRequestCookies(request);

  if (!detailUrl) {
    return jsonError('INVALID_REQUEST', 'detailUrl is required.', 400);
  }

  try {
    const requestUrl = new URL(detailUrl);
    if (requestUrl.protocol !== 'https:') {
      return jsonError('PORTAL_CHANGED', 'Only HTTPS detail URLs are allowed.', 400);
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

    const { response: resp, cookies: respCookies } = await fetchWithCookies(detailUrl, {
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
      return jsonError('NOT_FOUND', 'Assignment detail page not found.', 404);
    }

    const $ = parseHtml(html, finalUrl);
    const detail = parseAssignmentDetail($, html, finalUrl, detailUrl);
    if (!detail) {
      return jsonError('PORTAL_CHANGED', 'Could not parse assignment detail from portal.', 502);
    }

    const allCookies = mergeCookies(cookie, respCookies, portalCookies);

    return json({
      ...detail,
      cookies: allCookies || mergedCookie,
    });
  } catch (err) {
    console.error('Sites assignment detail error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

function parseAssignmentDetail($, html, baseUrl, sourceUrl) {
  const body = $('.portletBody').first();
  if (body.length === 0) return null;

  // Parse item summary.
  const summary = parseItemSummary(body);

  const heading = normalize(
    body
      .find('h3')
      .filter((_, el) => {
        const text = normalize($(el).text());
        return text && text.toLowerCase() !== 'submission';
      })
      .first()
      .text() || ''
  );

  const summaryTitle = summaryValue(summary, 'Title');
  const title =
    summaryTitle ||
    (heading.substringBefore(' - ') || heading).trim() ||
    null;
  if (!title) return null;

  const status =
    summaryValue(summary, 'Status') ||
    statusFromHeading(heading, title) ||
    '';

  const form = parseSubmissionForm($, html, baseUrl);
  const submissionAttachments = parseSubmissionAttachments($, baseUrl);
  const instructions =
    sectionText(body, 'Instructions') ||
    sectionText(body, 'Assignment Text') ||
    '';
  const additionalResources = attachmentsAfterHeading(body, baseUrl, 'Additional resources for assignment');
  const errors = parseActionDetails($);

  return {
    sourceUrl,
    title,
    status,
    dueDate: summaryValue(summary, 'Due') || undefined,
    submittedDate: summaryValue(summary, 'Submitted Date') || undefined,
    submittedBy: summaryValue(summary, 'Student') || undefined,
    resubmissionsAllowed: summaryValue(summary, 'Number of resubmissions allowed') || undefined,
    acceptResubmissionUntil:
      summaryValue(summary, 'Accept Resubmission Until') || undefined,
    gradeScale: summaryValue(summary, 'Grade Scale') || undefined,
    instructions,
    additionalResources,
    submissionAttachments,
    submissionText: form?.textareaValue || '',
    allowTextSubmission: form?.hasTextarea === true,
    canSubmit: form != null && form.isConfirmation !== true,
    submissionForm: form,
    actionErrors: errors,
  };
}

function parseItemSummary(body) {
  const summary = {};
  body.find('.itemSummary .row').each((_, row) => {
    const $row = $(row);
    const header = normalize($row.find('.itemSummaryHeader').text()).replace(/:$/, '').trim();
    const value = normalize($row.find('.itemSummaryValue').text());
    if (header) summary[header] = value;
  });
  if (Object.keys(summary).length === 0) {
    body.find('.itemSummary tr').each((_, row) => {
      const $row = $(row);
      const headerNode = $row.find('th, .itemSummaryHeader').first();
      const valueNode = $row.find('td, .itemSummaryValue').first();
      if (!headerNode || !valueNode) return;
      const header = normalize(headerNode.text()).replace(/:$/, '').trim();
      const value = normalize(valueNode.text());
      if (header) summary[header] = value;
    });
  }
  if (Object.keys(summary).length === 0) {
    body.find('.itemSummaryHeader').each((_, el) => {
      const $el = $(el);
      const header = normalize($el.text()).replace(/:$/, '').trim();
      const parent = $el.parent();
      let valueNode = parent.find('.itemSummaryValue').first();
    if (valueNode.length === 0) valueNode = $el.next('.itemSummaryValue').first();
      const value = normalize(valueNode.text() || '');
      if (header) summary[header] = value;
    });
  }
  return summary;
}

function summaryValue(summary, key) {
  const entry = Object.entries(summary).find(([k]) => k.toLowerCase() === key.toLowerCase());
  return entry ? entry[1] : null;
}

function statusFromHeading(heading, title) {
  const prefix = title + ' - ';
  if (heading.toLowerCase().startsWith(prefix.toLowerCase())) {
    return heading.substring(prefix.length).trim() || null;
  }
  const parts = heading.split(' - ');
  if (parts.length > 1) {
    const last = parts.pop().trim();
    return last || null;
  }
  return null;
}

function parseSubmissionForm($, html, baseUrl) {
  const form = $('form#addSubmissionForm').first();
  if (form.length === 0) return null;

  const fields = {};
  form.find('input[type=hidden]').each((_, el) => {
    const $el = $(el);
    const name = ($el.attr('name') || '').trim();
    if (name) fields[name] = $el.attr('value') || '';
  });

  let textarea = form.find('textarea[name]').first();
  if (textarea.length === 0) textarea = form.find('textarea').first();
  const textareaName = textarea.attr('name') || undefined;
  const textareaValue = textarea.text()?.trim() || '';

  const csrf =
    fields['sakai_csrf_token'] ||
    form.find('input[name=sakai_csrf_token]').attr('value') ||
    undefined;

  let actionUrl = form.attr('abs:action') || form.attr('action') || '';
  actionUrl = actionUrl.trim();
  if (!actionUrl || !isHttpsUrl(actionUrl)) return null;

  return {
    actionUrl,
    fields,
    hasTextarea: textarea.length > 0,
    textareaName,
    textareaValue,
    hasFileInput: form.find('input[type=file]').length > 0,
    csrfToken: csrf,
    isConfirmation: form.find('input[name=post]').length > 0,
  };
}

function parseSubmissionAttachments($, baseUrl) {
  const panel = $('#attachmentspanel');
  if (panel.length > 0) {
    const rows = panel.find('tr');
    const attachments = [];
    rows.each((_, row) => {
      const $row = $(row);
      const anchor = $row.find('a[href]').filter((_, el) => {
        const href = $(el).attr('href') || '';
        return href && !href.startsWith('#') && !/^javascript:/i.test(href);
      }).first();
      if (!anchor || anchor.length === 0) return;
      let href = (anchor.attr('href') || '').trim();
      const name = normalize(anchor.text());
      if (!name) return;
      let url = null;
      try {
        url = new URL(href, baseUrl).href;
      } catch {
        url = href;
      }
      if (!isHttpsUrl(url)) return;
      const meta = normalize($row.find('.textPanelFooter').text()).replace(/^\(/, '').replace(/\)$/, '').trim() || undefined;
      let removeId = null;
      $row.find('[onclick], a[href]').each((_, el) => {
        if (removeId) return;
        const onclick = $(el).attr('onclick') || '';
        if (onclick) {
          const m = /removeAttachment['"]\s*,\s*['"]([^'"]+)['"]/.exec(onclick);
          if (m) { removeId = m[1]; return; }
        }
        const href2 = $(el).attr('href') || '';
        if (href2.toLowerCase().includes('remove')) {
          const m = /attachmentId=([^&#'"]+)/.exec(href2);
          if (m) removeId = m[1];
        }
      });
      attachments.push({ name, url, meta, removeId });
    });
    if (attachments.length > 0 || panel.find('ul.attachList').length === 0) {
      return attachments;
    }
  }

  const body = $('.portletBody').first();
  if (!body || body.length === 0) return [];
  return attachmentsAfterHeading(body, baseUrl, 'Submitted Attachments');
}

function attachmentsAfterHeading(body, baseUrl, headingText) {
  const heading = body.find('h4, h3').filter((_, el) => normalize($(el).text()).toLowerCase() === headingText.toLowerCase()).first();
  if (!heading || heading.length === 0) return [];

  let sibling = heading[0].nextElementSibling;
  while (sibling) {
    if (['H3', 'H4', 'FORM', 'HR'].includes(sibling.tagName)) break;
    const $sibling = $(sibling);
    let list = null;
    if ($sibling.hasClass('attachList')) {
      list = $sibling;
    } else {
      list = $sibling.find('ul.attachList, table.attachList').first();
    }
    if (list && list.length > 0) {
      return parseAttachmentList(list, baseUrl);
    }
    sibling = sibling.nextElementSibling;
  }
  return [];
}

function parseAttachmentList(list, baseUrl) {
  const $list = $(list);
  const items = $list[0].tagName === 'UL' ? $list.find('li') : $list.find('tr');
  const attachments = [];
  items.each((_, item) => {
    const anchor = $(item).find('a[href]').first();
    if (!anchor || anchor.length === 0) return;
    let href = (anchor.attr('href') || '').trim();
    if (!href || href.startsWith('#') || /^javascript:/i.test(href)) return;
    const name = normalize(anchor.text());
    if (!name) return;
    let url = null;
    try {
      url = new URL(href, baseUrl).href;
    } catch {
      url = href;
    }
    if (!isHttpsUrl(url)) return;
    const meta = normalize($(item).find('.textPanelFooter').text()).replace(/^\(/, '').replace(/\)$/, '').trim() || undefined;
    attachments.push({ name, url, meta });
  });
  return attachments;
}

function parseActionDetails($) {
  const errors = [];
  $('.sak-banner-error, .alertMessage').each((_, el) => {
    const $el = $(el);
    if ($el.closest('.modal').length > 0) return;
    if ($el.attr('id') === 'remove-error' || $el.attr('id') === 'upload-error') return;
    const text = normalize($el.text());
    if (
      text &&
      text.toLowerCase() !== 'error removing image' &&
      text.toLowerCase() !== 'error uploading image'
    ) {
      errors.push(text);
    }
  });
  return [...new Set(errors)];
}

function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}
