import http from 'node:http';
import crypto from 'node:crypto';
import { WebSocketServer } from 'ws';

/**
 * 100% Free Backup Stateless Node.js MCP Relay (runs on Koyeb, Render, Oracle Free, or local PC).
 * Zero database, zero disk logging, zero PII storage — strictly in-memory WebSocket <-> MCP bridge.
 */

const PORT = Number(process.env.PORT || 8787);
const SESSION_TTL_MS = 30 * 60 * 1000;
const CALL_TIMEOUT_MS = 90 * 1000;
const MAX_BODY_BYTES = 512 * 1024;

const TOOLS = [
  'browser_get_active_tab',
  'browser_open_url',
  'browser_get_form_snapshot',
  'browser_fill_fields',
  'browser_select_dropdown',
  'browser_click_element',
  'browser_scroll_and_read',
  'browser_wait_for_human_step',
];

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
  return url.searchParams.get('session')?.trim() || null;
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

// Sweep idle sessions every 60s
setInterval(() => {
  const now = Date.now();
  for (const [token, s] of sessions.entries()) {
    if (now - s.lastSeen > SESSION_TTL_MS) {
      cleanupSession(token, 'Expired after 30 minutes idle');
    }
  }
}, 60_000).unref();

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  const origin = req.headers.origin;
  const headers = {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    ...(origin ? { 'Access-Control-Allow-Origin': origin, Vary: 'Origin' } : {}),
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
    res.end(JSON.stringify({ service: 'NavAI Backup Node MCP Relay', status: 'ok', privacy: 'stateless-ram-only' }));
    return;
  }

  if (url.pathname === '/mcp' && req.method === 'POST') {
    const token = getTokenFromReq(req, url);
    const session = token ? sessions.get(token) : null;
    if (!session) {
      res.writeHead(401, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32001, message: 'Unauthorized session token' } }));
      return;
    }

    let raw = '';
    let byteCount = 0;
    for await (const chunk of req) {
      byteCount += Buffer.byteLength(chunk);
      if (byteCount > MAX_BODY_BYTES) {
        res.writeHead(413, headers);
        res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32000, message: 'Payload too large (max 512KB)' } }));
        return;
      }
      raw += chunk;
    }
    let body;
    try {
      body = JSON.parse(raw);
    } catch {
      res.writeHead(400, headers);
      res.end(JSON.stringify({ jsonrpc: '2.0', id: null, error: { code: -32700, message: 'Invalid JSON' } }));
      return;
    }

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
            serverInfo: { name: 'navai-browser-mcp-node', version: '1.0.0' },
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
          result: { tools: TOOLS.map((name) => ({ name, inputSchema: { type: 'object' } })) },
        })
      );
      return;
    }

    if (body.method === 'tools/call') {
      const toolName = body.params?.name;
      if (!TOOLS.includes(toolName)) {
        res.writeHead(400, headers);
        res.end(JSON.stringify({ jsonrpc: '2.0', id, error: { code: -32602, message: `Unknown tool: ${toolName}` } }));
        return;
      }

      const callId = makeToken().slice(0, 16);
      try {
        const result = await new Promise((resolve, reject) => {
          const timer = setTimeout(() => {
            session.pending.delete(callId);
            reject(new Error(`Timeout waiting for phone on ${toolName}`));
          }, CALL_TIMEOUT_MS);
          session.pending.set(callId, { resolve, reject, timer });
          session.ws.send(JSON.stringify({ type: 'tool_call', callId, name: toolName, arguments: body.params?.arguments || {} }));
        });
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

  res.writeHead(404, headers);
  res.end(JSON.stringify({ error: 'Not found' }));
});

const wss = new WebSocketServer({ server, path: '/ws/device' });

wss.on('connection', (ws) => {
  const token = makeToken();
  const code = makeCode();
  const session = { ws, code, lastSeen: Date.now(), pending: new Map() };
  sessions.set(token, session);

  ws.send(JSON.stringify({ type: 'session_ready', token, pairingCode: code, mcpPath: '/mcp', expiresInSec: 1800 }));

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
  console.log(`NavAI Stateless Node MCP Relay listening on :${PORT}`);
});
