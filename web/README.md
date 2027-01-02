# AmriGO Web

A responsive, mobile-first, installable PWA web edition of **AmriGO** — an unofficial companion for the Amrita AUMS student portal covering **Home**, **Attendance**, **Marks & Grades**, and **Course Sites** (resources & assignments).

## Features
- **Direct AUMS CAS sign-in** via a consolidated Vercel Serverless Function proxy (`api/index.js`), keeping each student's session isolated in their own browser.
- **Full Sakai/Sites SSO handoff** (`SAKAI2SESSIONID`) for browsing course sites, resources, and assignments.
- **Instant navigation** with stale-while-revalidate caching (memory + `localStorage`, cleared on logout) and offline-friendly PWA asset/font precaching via `vite-plugin-pwa`.
- **Responsive layout** tuned for laptops, iPhones (safe-area insets, no iOS input auto-zoom), and Android phones.
- **Backend resilience** with Mumbai (`bom1`) Vercel region, 25s per-request timeout, and single retry on transient socket/5xx errors.

## Project Structure
- `src/` — React + Vite + Tailwind CSS frontend (screens, components, SWR API client, credit/SGPA calculators)
- `api/index.js` — Single Vercel Serverless Function router (fits within the Vercel Hobby 12-function limit)
- `api/_utils.js` — Shared cookie-jar (`tough-cookie` + `fetch-cookie`), redirect following, retry, and HTML parsing helpers
- `api/_routes/` — Individual endpoint handlers (`login`, `session`, `profile`, `attendance-*`, `marks-*`, `grades-report`, `sites-*`)
- `server.js` — Local development API server on port `3001` (mirrors `api/index.js`)
- `vercel.json` — Vercel configuration (`bom1` region, `maxDuration: 30`, API & SPA rewrites, PWA caching headers)

## Local Development
```bash
cd web
npm install

# Terminal 1: local API proxy on http://localhost:3001
node server.js

# Terminal 2: Vite frontend on http://localhost:3000 (proxies /api/* to :3001)
npm run dev
```

## Deploy on Vercel
1. Import the repository in Vercel and set **Root Directory** to `web`.
2. Framework preset: **Vite** (`buildCommand: npm run build`, `outputDirectory: dist`).
3. No environment variables or secrets are required — click **Deploy**.
4. Or deploy via CLI:
   ```bash
   cd web
   npx vercel --prod
   ```

## Privacy & Security
- Passwords are never stored or logged by the backend.
- Session cookies stay isolated per user browser (`localStorage` + `HttpOnly` cookie, sent via `X-Portal-Cookies` header and cleared on logout).
- Unofficial student-built client; not affiliated with Amrita Vishwa Vidyapeetham.

## License
MIT
