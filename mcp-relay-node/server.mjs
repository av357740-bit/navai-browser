import http from 'node:http';
import crypto from 'node:crypto';
import { WebSocketServer } from 'ws';

/**
 * 100% Free Backup Stateless Node.js MCP + Sarvam Custom REST Bridge (v1.2.0).
 * Zero Firebase, zero database, zero disk logging, zero PII storage — strictly in-memory.
 * Supports:
 * - MCP JSON-RPC 2.0 at POST /api/mcp & POST /mcp
 * - Sarvam Custom REST API at POST /api/v1/browser/{tool}
 * - OpenAPI 3.1.0 spec at GET /openapi.json
 */

const PORT = Number(process.env.PORT || 8787);
const SESSION_TTL_MS = 60 * 60 * 1000;
const CALL_TIMEOUT_MS = 90 * 1000;
const MAX_BODY_BYTES = 64 * 1024;

const ASSISTANT_GUIDANCE =
  'Inspect with browser_get_screen_state first. Use browser_fill_page_batch or browser_execute_page_workflow to fill all safe fields in one call. Continue across multi-page forms automatically, and ALWAYS call browser_request_human_permission before CAPTCHA, OTP, file/photo upload, or Final Submit.';

const TOOLS = [
  { name: 'browser_get_screen_state', slug: 'get_screen_state', description: 'Inspect current page URL, title, step, alerts, text, fields, dropdown options, and clickable buttons.' },
  { name: 'browser_open_url', slug: 'open_url', description: 'Open URL in active tab, wait for load, and return fresh screen_state.' },
  { name: 'browser_fill_page_batch', slug: 'fill_page_batch', description: 'Fill all safe inputs, dates, radios, checkboxes, and dropdowns on the current page in one call.' },
  { name: 'browser_select_dropdown', slug: 'select_dropdown', description: 'Select dropdown option with 5s MutationObserver wait for AJAX cascading dropdowns.' },
  { name: 'browser_click_element', slug: 'click_element', description: 'Click safe button/link/Next button and auto-wait for next page screen_state. Blocks Final Submit.' },
  { name: 'browser_execute_page_workflow', slug: 'execute_page_workflow', description: 'Fill fields -> cascading dropdowns -> safe Next click -> wait -> return Page 2 screen_state in one call.' },
  { name: 'browser_scroll_and_read', slug: 'scroll_and_read', description: 'Scroll page (down/up/top/bottom/element) and return readable text, alerts, and receipt numbers.' },
  { name: 'browser_navigate_controls', slug: 'navigate_controls', description: 'Browser controls: back, forward, reload, list_tabs, switch_tab, new_tab.' },
  { name: 'browser_wait_for_page_load', slug: 'wait_for_page_load', description: 'Wait cleanly up to 15s for slow government portal loads and return fresh screen_state.' },
  { name: 'browser_request_human_permission', slug: 'request_human_permission', description: 'Pause automation with pulsing green highlight and Allow/STOP banner for CAPTCHA, OTP, File Upload, or Final Submit.' },
];

const LEGACY_ALIASES = {
  browser_get_active_tab: 'browser_get_screen_state',
  browser_get_form_snapshot: 'browser_get_screen_state',
  browser_fill_fields: 'browser_fill_page_batch',
  browser_wait_for_human_step: 'browser_request_human_permission',
};

function resolveToolName(raw) {
  const clean = (raw || '').trim();
  if (!clean) return null;
  const direct = TOOLS.find((t) => t.name === clean || t.slug === clean);
  if (direct) return direct.name;
  return LEGACY_ALIASES[clean] || null;
}

/** @type {Map<string, { ws: import('ws').WebSocket, code: string, lastSeen: number, pending: Map<string, any> }>} */
const sessions = new Map();

function makeToken() {
  return crypto.randomBytes(24).toString('hex');
}

function makeCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = crypto.randomBytes(6);
  return Array.from(bytes, (b) => chars[b % chars.length]).join('');
}

function getTokenFromReq(req, url) {
  const auth = req.headers.authorization || '';
  if (auth.toLowerCase().startsWith('bearer ')) return auth.slice(7).trim();
  return url.searchParams.get('key')?.trim() || url.searchParams.get('session')?.trim() || null;
}

function cleanupSession(token, reason = 'Session closed') {
  const s = sessions.get(token);
  if (!s) return;
  for (const [, p] of s.pending) {
    clearTimeout(p.timer);
    p.reject(new Error(reason));
  }
  s.pending.clear();
  try {
    s.ws.close(1000, reason);
  } catch {
    // ignore
  }
  sessions.delete(token);
}

setInterval(() => {
  const now = Date.now();
  for (const [token, s] of sessions.entries()) {
    if (now - s.lastSeen > SESSION_TTL_MS) {
      cleanupSession(token, 'Expired after idle');
    }
  }
}, 60_000).unref();

async function readJsonBody(req) {
  let raw = '';
  let byteCount = 0;
  for await (const chunk of req) {
    byteCount += Buffer.byteLength(chunk);
    if (byteCount > MAX_BODY_BYTES) return { error: 'too_large' };
    raw += chunk;
  }
  if (!raw.trim()) return { body: {} };
  try {
    return { body: JSON.parse(raw) };
  } catch {
    return { error: 'invalid_json' };
  }
}

function dispatchToPhone(session, toolName, args) {
  const callId = makeToken().slice(0, 16);
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      session.pending.delete(callId);
      reject(new Error(`Timeout waiting for phone on ${toolName}`));
    }, CALL_TIMEOUT_MS);
    session.pending.set(callId, { resolve, reject, timer });
    session.ws.send(JSON.stringify({ type: 'tool_call', callId, name: toolName, arguments: args || {} }));
  });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  const origin = req.headers.origin;
  const headers = {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    ...(origin ? { 'Access-Control-Allow-Origin': origin, Vary: 'Origin' } : { 'Access-Control-Allow-Origin': '*' }),
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Authorization, Content-Type, Mcp-Session-Id',
  };

  if (req.method === 'OPTIONS') {
    res.writeHead(204, headers);
    res.end();
    return;
  }

  if (url.pathname === '/' || url.pathname === '/health') {
    res.writeHead(200, headers);
    res.end(
      JSON.stringify({
        service: 'NavAI Backup Node MCP + Sarvam REST Bridge',
        version: '1.2.0',
        status: 'ok',
        firebase: 'none (0% Firebase)',
        privacy: 'stateless-ram-only',
      })
    );
    return;
  }

  if (url.pathname === '/openapi.json') {
    const paths = {};
    for (const tool of TOOLS) {
      paths[`/api/v1/browser/${tool.slug}`] = {
        post: {
          operationId: tool.name,
          description: tool.description,
          security: [{ BearerAuth: [] }],
          responses: { '200': { description: 'OK' } },
        },
      };
    }
    res.writeHead(200, headers);
    res.end(
      JSON.stringify({
        openapi: '3.1.0',
        info: { title: 'NavAI Browser Backup Node API', version: '1.2.0', description: ASSISTANT_GUIDANCE },
        servers: [{ url: url.origin }],
        components: { securitySchemes: { BearerAuth: { type: 'http', scheme: 'bearer' } } },
        paths,
      })
    );
    return;
  }

  if ((url.pathname === '/mcp' || url.pathname === '/api/mcp') && req.method === 'POST') {
    const token = getTokenFromReq(req, url);
    const session = token ? sessions.get(token) : null;
    if (!session) {
      res.writeHead(401, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32001, message: 'Unauthorized session token' } }));
      return;
    }

    const parsed = await readJsonBody(req);
    if (parsed.error === 'too_large') {
      res.writeHead(413, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32000, message: 'Payload too large (max 64KB)' } }));
      return;
    }
    if (parsed.error === 'invalid_json') {
      res.writeHead(400, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32700, message: 'Invalid JSON' } }));
      return;
    }

    const body = parsed.body;
    session.lastSeen = Date.now();
    const id = body.id ?? null;

    if (body.method === 'notifications/initialized') {
      res.writeHead(202, headers);
      res.end();
      return;
    }
    if (body.method === 'ping') {
      res.writeHead(200, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id, result: {} }));
      return;
    }
    if (body.method === 'initialize') {
      res.writeHead(200, headers);
      res.end(
        JSON.stringify({
          jsonrpc: '2.0',
          id,
          result: {
            protocolVersion: '2025-03-26',
            capabilities: { tools: { listChanged: false } },
            serverInfo: { name: 'navai-browser-mcp-node', version: '1.2.0' },
            instructions: ASSISTANT_GUIDANCE,
          },
        })
      );
      return;
    }
    if (body.method === 'tools/list') {
      res.writeHead(200, headers);
      res.end(
        JSON.stringify({
          jsonrpc: '2.0',
          id,
          result: { tools: TOOLS.map((t) => ({ name: t.name, description: t.description, inputSchema: { type: 'object' } })) },
        })
      );
      return;
    }
    if (body.method === 'tools/call') {
      const toolName = resolveToolName(body.params?.name);
      if (!toolName) {
        res.writeHead(400, headers);
        res.end(JSON.stringify({ jsonrpc: '2.0', id, error: { code: -32602, message: `Unknown tool: ${body.params?.name}` } }));
        return;
      }
      try {
        const result = await dispatchToPhone(session, toolName, body.params?.arguments || {});
        res.writeHead(200, headers);
        res.end(
          JSON.stringify({
            jsonrpc: '2.0',
            id,
            result: { content: [{ type: 'text', text: typeof result === 'string' ? result : JSON.stringify(result) }] },
          })
        );
      } catch (err) {
        res.writeHead(200, headers);
        res.end(
          JSON.stringify({
            jsonrpc: '2.0',
            id,
            result: { isError: true, content: [{ type: 'text', text: err.message || 'Tool failed' }] },
          })
        );
      }
      return;
    }

    res.writeHead(400, headers);
    res.end(JSON.stringify({ jsonrpc: '2.0', id, error: { code: -32601, message: 'Unsupported method' } }));
    return;
  }

  // Sarvam AI Custom REST API endpoint
  if (url.pathname.startsWith('/api/v1/browser/') && (req.method === 'POST' || req.method === 'GET')) {
    const token = getTokenFromReq(req, url);
    const session = token ? sessions.get(token) : null;
    if (!session) {
      res.writeHead(401, headers);
      res.end(JSON.stringify({ ok: false, error: 'Unauthorized or offline session token' }));
      return;
    }
    const slug = url.pathname.replace(/^\/api\/v1\/browser\//, '').replace(/\/+$/, '');
    const toolName = resolveToolName(slug);
    if (!toolName) {
      res.writeHead(404, headers);
      res.end(JSON.stringify({ ok: false, error: `Unknown tool: ${slug}` }));
      return;
    }
    const parsed = req.method === 'POST' ? await readJsonBody(req) : { body: {} };
    if (parsed.error) {
      res.writeHead(parsed.error === 'too_large' ? 413 : 400, headers);
      res.end(JSON.stringify({ ok: false, error: parsed.error }));
      return;
    }
    session.lastSeen = Date.now();
    try {
      const result = await dispatchToPhone(session, toolName, parsed.body || {});
      res.writeHead(200, headers);
      res.end(JSON.stringify({ ok: true, tool: toolName, data: result, assistantGuidance: ASSISTANT_GUIDANCE }));
    } catch (err) {
      res.writeHead(502, headers);
      res.end(JSON.stringify({ ok: false, tool: toolName, error: err.message || 'Tool failed' }));
    }
    return;
  }

  res.writeHead(404, headers);
  res.end(JSON.stringify({ error: 'Not found' }));
});

const wss = new WebSocketServer({ server, path: '/ws/device' });

wss.on('connection', (ws, req) => {
  const wsUrl = new URL(req.url || '/ws/device', 'http://localhost');
  const rawKey = wsUrl.searchParams.get('key')?.trim() || '';
  const isValidKey = /^[a-zA-Z0-9_-]{24,120}$/.test(rawKey);
  const token = isValidKey ? rawKey : makeToken();
  if (sessions.has(token)) {
    cleanupSession(token, 'Replaced by new device connection');
  }
  const code = makeCode();
  const session = { ws, code, lastSeen: Date.now(), pending: new Map() };
  sessions.set(token, session);

  ws.send(JSON.stringify({ type: 'session_ready', token, pairingCode: code, mcpPath: '/api/mcp', expiresInSec: 3600 }));

  ws.on('message', (data) => {
    session.lastSeen = Date.now();
    let msg;
    try {
      msg = JSON.parse(String(data));
    } catch {
      return;
    }
    if (msg.type === 'ping') {
      ws.send(JSON.stringify({ type: 'pong', ts: Date.now() }));
      return;
    }
    if (msg.type === 'revoke') {
      cleanupSession(token, 'Revoked by user STOP');
      return;
    }
    if (msg.type === 'tool_result' && msg.callId) {
      const pending = session.pending.get(msg.callId);
      if (!pending) return;
      session.pending.delete(msg.callId);
      clearTimeout(pending.timer);
      if (msg.ok === false) pending.reject(new Error(msg.error || 'Tool error'));
      else pending.resolve(msg.result);
    }
  });

  ws.on('close', () => cleanupSession(token, 'Device closed'));
});

server.listen(PORT, () => {
  console.log(`NavAI Stateless Node MCP + Sarvam REST Bridge v1.2.0 listening on :${PORT}`);
});
