// POST /api/sites/submit
// Saves a draft or performs a final submission for an assignment.
// Mirrors SitesApi.mutateAssignment() / saveDraft() / submitFinal().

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
  ensureSakaiPortal,
} from '../_utils.js';


export async function OPTIONS() {
  return corsOptions();
}

export async function POST(request) {
  try {
    const body = await request.json();
    const {
      detailUrl,
      text,
      files = [],
      finalize = false,
      removeAttachmentIds = [],
      cookie: bodyCookie,
    } = body;
    const cookie = bodyCookie || getRequestCookies(request);

    if (!detailUrl) {
      return jsonError('INVALID_REQUEST', 'detailUrl is required.', 400);
    }

    const requestUrl = new URL(detailUrl);
    if (requestUrl.protocol !== 'https:') {
      return jsonError('PORTAL_CHANGED', 'Only HTTPS detail URLs are allowed.', 400);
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

    let currentCookie = [portalCookies, cookie].filter(Boolean).join('; ');

    // Load initial detail to get the submission form.
    const { response: detailResp, cookies: detailCookies, finalUrl: detailResolvedUrl } = await fetchWithCookies(detailUrl, {
      method: 'GET',
      cookie: currentCookie,
    });
    const detailHtml = await detailResp.text();
    const detailFinalUrl = detailResolvedUrl || detailResp.url;

    if (isCasLoginUrl(detailFinalUrl) || hasLoginForm(detailHtml)) {
      return jsonError('SESSION_EXPIRED', 'Session expired. Please sign in again.', 401);
    }
    if (hasSessionConflict(detailHtml)) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!detailResp.ok) {
      return jsonError('PORTAL_CHANGED', 'Assignment detail page unreachable.', 502);
    }

    currentCookie = [currentCookie, detailCookies].filter(Boolean).join('; ');

    const $ = parseHtml(detailHtml, detailFinalUrl);
    const form = parseSubmissionForm($, detailHtml, detailFinalUrl);
    if (!form) {
      return jsonError('ACTION_REJECTED', "Submission isn't available for this assignment.", 400);
    }

    let latestDetail = null;

    // Upload newly chosen files.
    for (const file of files) {
      const upload = await postMultipart(
        form,
        'cancel',
        null,
        form.textareaName,
        false,
        { sakai_action: 'doAttachUpload', panel: 'Main' },
        file,
        currentCookie,
        detailFinalUrl
      );
      if (upload.sessionExpired) {
        return jsonError('SESSION_EXPIRED', 'Your session expired during upload.', 401);
      }
      if (upload.sessionConflict) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      if (!upload.ok) {
        return jsonError(upload.error || 'ACTION_REJECTED', upload.message || 'Upload failed.', 400);
      }
      currentCookie = upload.cookies || currentCookie;
      const errors = parseActionDetails(upload.html);
      if (errors.length > 0) {
        return jsonError('ACTION_REJECTED', errors.join('\n'), 400);
      }
      const updatedForm = parseSubmissionForm($, upload.html, upload.finalUrl);
      if (!updatedForm || updatedForm.isConfirmation) {
        return jsonError('PORTAL_CHANGED', "The portal didn't accept the attached file.", 502);
      }
      form.actionUrl = updatedForm.actionUrl;
      form.fields = updatedForm.fields;
      currentCookie = upload.cookies || currentCookie;
    }

    // Stage removals.
    const pendingRemovalIds = removeAttachmentIds
      .map((id) => id.trim())
      .filter((id) => id)
      .filter((id, i, arr) => arr.indexOf(id) === i);

    for (const attachmentId of pendingRemovalIds) {
      const remove = await postMultipart(
        form,
        'removeAttachment',
        null,
        form.textareaName,
        false,
        {},
        null,
        { currentAttachment: attachmentId },
        currentCookie,
        detailFinalUrl
      );
      if (remove.sessionExpired) {
        return jsonError('SESSION_EXPIRED', 'Your session expired while removing a file.', 401);
      }
      if (remove.sessionConflict) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      if (!remove.ok) {
        return jsonError(remove.error || 'ACTION_REJECTED', remove.message || 'Remove failed.', 400);
      }
      currentCookie = remove.cookies || currentCookie;
      const removeErrors = parseActionDetails(remove.html);
      if (removeErrors.length > 0) {
        return jsonError('ACTION_REJECTED', removeErrors.join('\n'), 400);
      }
      const updatedForm = parseSubmissionForm($, remove.html, remove.finalUrl);
      if (updatedForm) {
        form.actionUrl = updatedForm.actionUrl;
        form.fields = updatedForm.fields;
      }
      currentCookie = remove.cookies || currentCookie;
    }

    if (!finalize) {
      // Save draft.
      const save = await postMultipart(
        form,
        'save',
        text || '',
        form.textareaName,
        form.hasTextarea,
        {},
        null,
        {},
        currentCookie,
        detailFinalUrl
      );
      if (save.sessionExpired) {
        return jsonError('SESSION_EXPIRED', 'Your session expired while saving the draft.', 401);
      }
      if (save.sessionConflict) {
        return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
      }
      if (!save.ok) {
        return jsonError(save.error || 'ACTION_REJECTED', save.message || 'Save failed.', 400);
      }
      currentCookie = save.cookies || currentCookie;
      const saveErrors = parseActionDetails(save.html);
      if (saveErrors.length > 0) {
        const removedExisting = 0; // we don't have initial attachments in this stateless flow
        const remaining = files.length;
        let message = saveErrors.join('\n');
        if (remaining <= 0 && saveErrors.some((e) => /at least one/i.test(e))) {
          message =
            pendingRemovalIds.length === 0
              ? 'AUMS requires at least one file on this assignment. Choose a file to upload before saving the draft.'
              : 'AUMS requires at least one file on this assignment, so the last attachment can\'t be removed. Add another file first.';
        }
        return jsonError('ACTION_REJECTED', message, 400);
      }
      const savedDetail = parseAssignmentDetailFromHtml(save.html, save.finalUrl, detailUrl);
      const refreshed = await refreshAfterMutation(detailUrl, currentCookie);
      const result = refreshed || savedDetail || fallbackAfterMutation(
        { status: 'Draft - In progress', submissionText: text || '', submissionAttachments: [], canSubmit: false },
        false,
        text || ''
      );
      return json({
        success: true,
        finalize: false,
        detail: result,
        cookies: currentCookie,
      });
    }

    // Final submission: first confirm, then post.
    const confirm = await postMultipart(
      form,
      'confirm',
      text || '',
      form.textareaName,
      form.hasTextarea,
      {},
      null,
      {},
      currentCookie,
      detailFinalUrl
    );
    if (confirm.sessionExpired) {
      return jsonError('SESSION_EXPIRED', 'Your session expired before final submission.', 401);
    }
    if (confirm.sessionConflict) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!confirm.ok) {
      return jsonError(confirm.error || 'ACTION_REJECTED', confirm.message || 'Confirm failed.', 400);
    }
    currentCookie = confirm.cookies || currentCookie;
    const confirmErrors = parseActionDetails(confirm.html);
    if (confirmErrors.length > 0) {
      return jsonError('ACTION_REJECTED', confirmErrors.join('\n'), 400);
    }
    const confirmationForm = parseSubmissionForm($, confirm.html, confirm.finalUrl);
    if (!confirmationForm || !confirmationForm.isConfirmation) {
      return jsonError('PORTAL_CHANGED', "The portal didn't show the submission confirmation. Your draft was saved.", 502);
    }

    const post = await postFormUrlEncoded(confirmationForm, 'post', currentCookie, confirm.finalUrl);
    if (post.sessionExpired) {
      return jsonError('SESSION_EXPIRED', 'Your session expired before final submission.', 401);
    }
    if (post.sessionConflict) {
      return jsonError('SESSION_CONFLICT', 'AUMS reported another active session.', 409);
    }
    if (!post.ok) {
      return jsonError(post.error || 'ACTION_REJECTED', post.message || 'Submit failed.', 400);
    }
    currentCookie = post.cookies || currentCookie;
    const postErrors = parseActionDetails(post.html);
    if (postErrors.length > 0) {
      return jsonError('ACTION_REJECTED', postErrors.join('\n'), 400);
    }
    const refreshed = await refreshAfterMutation(detailUrl, currentCookie);
    const result = refreshed || fallbackAfterMutation(
      { status: 'Submitted', submissionText: text || '', submissionAttachments: [], canSubmit: false },
      true,
      text || ''
    );
    return json({
      success: true,
      finalize: true,
      detail: result,
      cookies: currentCookie,
    });
  } catch (err) {
    console.error('Sites submit error:', err);
    return jsonError('NETWORK', 'Could not reach the AUMS portal.', 502);
  }
}

async function postMultipart(
  form,
  option,
  text,
  textareaName,
  includeText,
  extraQuery,
  file,
  fieldOverrides,
  cookie,
  refererUrl
) {
  const baseUrl = new URL(form.actionUrl);
  const urlBuilder = new URL(baseUrl);

  // Add CSRF token to query if present.
  const csrf = form.csrfToken || form.fields['sakai_csrf_token'];
  if (csrf) urlBuilder.searchParams.set('sakai_csrf_token', csrf);
  for (const [name, value] of Object.entries(extraQuery)) {
    urlBuilder.searchParams.set(name, value);
  }

  const fields = { ...form.fields, ...fieldOverrides, option };
  const body = new FormData();
  for (const [name, value] of Object.entries(fields)) {
    body.append(name, value);
  }
  if (includeText && textareaName) {
    body.append(textareaName, text || '');
  }
  if (file) {
    const mime = file.mimeType || 'application/octet-stream';
    const bytes = base64ToBytes(file.bytes || '');
    body.append('upload', new Blob([bytes], { type: mime }), file.name);
  }

  try {
    const { response, cookies } = await fetchWithCookies(urlBuilder.href, {
      method: 'POST',
      body,
      cookie,
      headers: { Referer: refererUrl },
    });
    const html = await response.text();
    return {
      ok: response.ok,
      sessionExpired: isCasLoginUrl(response.url) || hasLoginForm(html),
      sessionConflict: hasSessionConflict(html),
      error: response.ok ? undefined : (response.status === 403 || response.status === 404 ? 'NOT_FOUND' : 'UNKNOWN'),
      message: response.statusText,
      html,
      finalUrl: response.url,
      cookies,
    };
  } catch (err) {
    return { ok: false, error: 'NETWORK', message: err.message, html: '', finalUrl: urlBuilder.href, cookies };
  }
}

async function postFormUrlEncoded(form, option, cookie, refererUrl) {
  const baseUrl = new URL(form.actionUrl);
  const body = new URLSearchParams();
  for (const [name, value] of Object.entries(form.fields)) {
    body.append(name, value);
  }
  body.append('option', option);

  try {
    const { response, cookies } = await fetchWithCookies(baseUrl.href, {
      method: 'POST',
      body,
      cookie,
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
        Referer: refererUrl,
      },
    });
    const html = await response.text();
    return {
      ok: response.ok,
      sessionExpired: isCasLoginUrl(response.url) || hasLoginForm(html),
      sessionConflict: hasSessionConflict(html),
      error: response.ok ? undefined : (response.status === 403 || response.status === 404 ? 'NOT_FOUND' : 'UNKNOWN'),
      message: response.statusText,
      html,
      finalUrl: response.url,
      cookies,
    };
  } catch (err) {
    return { ok: false, error: 'NETWORK', message: err.message, html: '', finalUrl: baseUrl.href, cookies };
  }
}

function base64ToBytes(base64) {
  if (!base64) return new Uint8Array(0);
  const bin = atob(base64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

async function refreshAfterMutation(detailUrl, cookie) {
  try {
    const { response, cookies } = await fetchWithCookies(detailUrl, { method: 'GET', cookie });
    const html = await response.text();
    const finalUrl = response.url;
    if (isCasLoginUrl(finalUrl) || hasLoginForm(html) || hasSessionConflict(html)) return null;
    if (!response.ok) return null;
    const $ = parseHtml(html, finalUrl);
    return parseAssignmentDetailFromHtml(html, finalUrl, detailUrl);
  } catch {
    return null;
  }
}

function parseAssignmentDetailFromHtml(html, baseUrl, sourceUrl) {
  try {
    const $ = parseHtml(html, baseUrl);
    const body = $('.portletBody').first();
    if (!body || body.length === 0) return null;
    const summary = parseItemSummary(body);
    const heading = normalize(
      body.find('h3').filter((_, el) => normalize($(el).text()).toLowerCase() !== 'submission').first().text() || ''
    );
    const summaryTitle = summaryValue(summary, 'Title');
    const title = summaryTitle || (heading.substringBefore(' - ') || heading).trim() || null;
    if (!title) return null;
    const status = summaryValue(summary, 'Status') || statusFromHeading(heading, title) || '';
    const form = parseSubmissionForm($, html, baseUrl);
    return {
      sourceUrl,
      title,
      status,
      dueDate: summaryValue(summary, 'Due') || undefined,
      submittedDate: summaryValue(summary, 'Submitted Date') || undefined,
      submittedBy: summaryValue(summary, 'Student') || undefined,
      resubmissionsAllowed: summaryValue(summary, 'Number of resubmissions allowed') || undefined,
      acceptResubmissionUntil: summaryValue(summary, 'Accept Resubmission Until') || undefined,
      gradeScale: summaryValue(summary, 'Grade Scale') || undefined,
      instructions: sectionText(body, 'Instructions') || sectionText(body, 'Assignment Text') || '',
      additionalResources: attachmentsAfterHeading(body, baseUrl, 'Additional resources for assignment'),
      submissionAttachments: parseSubmissionAttachments($, baseUrl),
      submissionText: form?.textareaValue || '',
      allowTextSubmission: form?.hasTextarea === true,
      canSubmit: form != null && form.isConfirmation !== true,
      submissionForm: form,
      actionErrors: parseActionDetails($),
    };
  } catch {
    return null;
  }
}

function summaryValue(summary, key) {
  const entry = Object.entries(summary).find(([k]) => k.toLowerCase() === key.toLowerCase());
  return entry ? entry[1] : null;
}

function statusFromHeading(heading, title) {
  const prefix = title + ' - ';
  if (heading.toLowerCase().startsWith(prefix.toLowerCase())) return heading.substring(prefix.length).trim() || null;
  const parts = heading.split(' - ');
  if (parts.length > 1) return parts.pop().trim() || null;
  return null;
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
  return summary;
}

function parseSubmissionForm($, html, baseUrl) {
  const form = $('form#addSubmissionForm').first();
  if (!form || form.length === 0) return null;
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
  const csrf = fields['sakai_csrf_token'] || form.find('input[name=sakai_csrf_token]').attr('value') || undefined;
  let actionUrl = form.attr('abs:action') || form.attr('action') || '';
  actionUrl = actionUrl.trim();
  if (!actionUrl || !isHttpsUrl(actionUrl)) return null;
  return {
    actionUrl, fields, hasTextarea: textarea.length > 0, textareaName, textareaValue,
    hasFileInput: form.find('input[type=file]').length > 0, csrfToken: csrf,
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
      try { url = new URL(href, baseUrl).href; } catch { url = href; }
      if (!isHttpsUrl(url)) return;
      const meta = normalize($row.find('.textPanelFooter').text()).replace(/^\(/, '').replace(/\)$/, '').trim() || undefined;
      attachments.push({ name, url, meta });
    });
    if (attachments.length > 0 || panel.find('ul.attachList').length === 0) return attachments;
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
    let list = $sibling.hasClass('attachList') ? $sibling : $sibling.find('ul.attachList, table.attachList').first();
    if (list && list.length > 0) return parseAttachmentList(list, baseUrl);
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
    try { url = new URL(href, baseUrl).href; } catch { url = href; }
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
    if (text && text.toLowerCase() !== 'error removing image' && text.toLowerCase() !== 'error uploading image') {
      errors.push(text);
    }
  });
  return [...new Set(errors)];
}

function fallbackAfterMutation(detail, finalize, text) {
  return {
    ...detail,
    status: finalize ? 'Submitted' : 'Draft - In progress',
    submissionText: text,
    submissionAttachments: [],
    canSubmit: false,
    submissionForm: null,
    actionErrors: [],
  };
}

function sectionText(body, headingText) {
  const heading = body.find('h4, h3').filter((_, el) => normalize($(el).text()).toLowerCase() === headingText.toLowerCase()).first();
  if (!heading || heading.length === 0) return '';
  const parts = [];
  let sibling = heading[0].nextElementSibling;
  while (sibling) {
    if (['H3', 'H4', 'FORM', 'HR'].includes(sibling.tagName)) break;
    const text = normalizeBlock($(sibling));
    if (text) parts.push(text);
    sibling = sibling.nextElementSibling;
  }
  return parts.join('\n\n').trim();
}

function normalizeBlock($el) {
  return normalize($el.text().split('\n').map((line) => normalize(line)).filter(Boolean).join('\n'));
}

function isHttpsUrl(url) {
  return typeof url === 'string' && /^https:\/\//i.test(url.trim());
}

String.prototype.substringBefore = function (sep) {
  const idx = this.indexOf(sep);
  return idx >= 0 ? this.substring(0, idx) : this;
};
