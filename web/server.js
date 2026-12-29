// Simple local API server for development.
// Imports and calls the Vercel serverless functions in api/ directly,
// so login and data fetching work locally without `vercel dev` routing issues.
import { createServer } from 'http'

const API_DIR = new URL('./api/', import.meta.url)

function parseBody(req) {
  return new Promise((resolve, reject) => {
    let data = ''
    req.on('data', (chunk) => { data += chunk })
    req.on('end', () => {
      try {
        resolve(data ? JSON.parse(data) : {})
      } catch (e) {
        resolve(data) // not JSON, return as-is
      }
    })
    req.on('error', reject)
  })
}

async function handler(req, res) {
  const url = new URL(req.url, `http://${req.headers.host}`)
  const pathname = url.pathname

  // Only handle /api/* routes
  if (!pathname.startsWith('/api/')) {
    res.writeHead(404, { 'Content-Type': 'text/plain' })
    res.end('Not found')
    return
  }

  const routeName = pathname.replace(/^\/api\//, '').replace(/\?.*$/, '')
  const apiFile = new URL('index.js', API_DIR)

  let module
  try {
    module = await import(apiFile.href)
  } catch (e) {
    console.error(`[API Server] Failed to import ${apiFile.href}:`, e.message)
    res.writeHead(500, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'INTERNAL_ERROR', message: e.message }))
    return
  }

  // Determine the handler based on HTTP method
  const method = req.method.toUpperCase()
  const handlerFn = method === 'OPTIONS'
    ? module.OPTIONS
    : method === 'GET'
      ? module.GET
      : method === 'POST'
        ? module.POST
        : method === 'DELETE'
          ? module.DELETE
          : null

  if (!handlerFn) {
    res.writeHead(405, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'METHOD_NOT_ALLOWED', message: `Method ${method} not allowed for ${routeName}` }))
    return
  }

  // Parse request body for POST
  let body = {}
  if (method === 'POST') {
    try {
      body = await parseBody(req)
    } catch (e) {
      body = {}
    }
  }

  // Construct a Web Fetch Request object
  const headers = { ...req.headers }
  delete headers.host

  const fakeRequest = new Request(url.href, {
    method,
    headers,
    body: method === 'POST' ? JSON.stringify(body) : undefined,
  })

  // Call the handler
  try {
    const response = await handlerFn(fakeRequest)

    const status = response.status || 200
    const responseHeaders = {}
    if (response.headers && typeof response.headers.forEach === 'function') {
      response.headers.forEach((value, key) => {
        const lower = key.toLowerCase()
        if (lower === 'connection' || lower === 'transfer-encoding' || lower === 'content-encoding' || lower === 'content-length' || lower === 'set-cookie') {
          return
        }
        responseHeaders[key] = value
      })
      const setCookies = typeof response.headers.getSetCookie === 'function'
        ? response.headers.getSetCookie()
        : (response.headers.get('set-cookie') ? [response.headers.get('set-cookie')] : [])
      if (setCookies.length > 0) {
        responseHeaders['set-cookie'] = setCookies
      }
    }

    const buf = Buffer.from(await response.arrayBuffer())
    if (buf.length > 0) {
      responseHeaders['content-length'] = String(buf.length)
    }

    res.writeHead(status, responseHeaders)
    res.end(buf)
  } catch (e) {
    console.error(`[API Server] Handler error for ${routeName}:`, e)
    res.writeHead(500, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'INTERNAL_ERROR', message: e.message }))
  }
}

const PORT = process.env.PORT || 3001
const server = createServer(handler)
server.listen(PORT, () => {
  console.log(`[API Server] Listening on http://localhost:${PORT}`)
})
