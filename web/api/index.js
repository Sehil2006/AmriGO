// Single Vercel Serverless Function router for all /api/* endpoints.
// Consolidates 15 routes into 1 function to stay well under Vercel Hobby's
// 12-function limit while keeping faster warm starts and identical URLs.

import { corsOptions, jsonError } from './_utils.js';

import * as login from './_routes/login.js';
import * as session from './_routes/session.js';
import * as profile from './_routes/profile.js';
import * as attendanceSemesters from './_routes/attendance-semesters.js';
import * as attendanceReport from './_routes/attendance-report.js';
import * as marksSemesters from './_routes/marks-semesters.js';
import * as marksReport from './_routes/marks-report.js';
import * as gradesReport from './_routes/grades-report.js';
import * as sitesTerms from './_routes/sites-terms.js';
import * as sitesTools from './_routes/sites-tools.js';
import * as sitesResources from './_routes/sites-resources.js';
import * as sitesAssignments from './_routes/sites-assignments.js';
import * as sitesAssignment from './_routes/sites-assignment.js';
import * as sitesSubmit from './_routes/sites-submit.js';
import * as sitesDownload from './_routes/sites-download.js';

const ROUTES = {
  'login': login,
  'session': session,
  'profile': profile,
  'attendance-semesters': attendanceSemesters,
  'attendance-report': attendanceReport,
  'marks-semesters': marksSemesters,
  'marks-report': marksReport,
  'grades-report': gradesReport,
  'sites-terms': sitesTerms,
  'sites-tools': sitesTools,
  'sites-resources': sitesResources,
  'sites-assignments': sitesAssignments,
  'sites-assignment': sitesAssignment,
  'sites-submit': sitesSubmit,
  'sites-download': sitesDownload,
};

async function dispatch(request) {
  const url = new URL(request.url);
  const rewrittenRoute = url.searchParams.get('__route');
  let routeName = rewrittenRoute || url.pathname.replace(/^\/api\/?/, '').replace(/\/+$/, '');
  routeName = routeName.replace(/^\/+/, '').replace(/\.js$/, '');

  const mod = ROUTES[routeName];
  if (!mod) {
    return jsonError('NOT_FOUND', `API route not found: ${routeName}`, 404);
  }

  const method = request.method.toUpperCase();
  const handler = mod[method];
  if (typeof handler !== 'function') {
    if (method === 'OPTIONS') return corsOptions();
    return jsonError('METHOD_NOT_ALLOWED', `Method ${method} not allowed for ${routeName}`, 405);
  }

  if (rewrittenRoute !== null) {
    url.searchParams.delete('__route');
    const cleanRequest = new Request(url.href, {
      method: request.method,
      headers: request.headers,
      body: method === 'GET' || method === 'HEAD' || method === 'OPTIONS' ? undefined : request.body,
      duplex: 'half',
    });
    return handler(cleanRequest);
  }

  return handler(request);
}

export async function GET(request) {
  return dispatch(request);
}
export async function POST(request) {
  return dispatch(request);
}
export async function DELETE(request) {
  return dispatch(request);
}
export async function OPTIONS(request) {
  return dispatch(request);
}
