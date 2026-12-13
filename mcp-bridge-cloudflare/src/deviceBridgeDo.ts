import { ASSISTANT_GUIDANCE, NAVAI_BRIDGE_VERSION, UNIFIED_BROWSER_TOOLS, isReadOnlyTool, resolveToolName } from './toolsSchema';
import { renderOAuthAuthorizePage } from './oauthHtml';

export interface Env {
  DEVICE_BRIDGE: DurableObjectNamespace;
  MAX_DAILY_CALLS?: string;
  OFFLINE_QUEUE_WAIT_MS?: string;
}

const DEFAULT_MAX_DAILY_CALLS = 600;
const MAX_PAYLOAD_BYTES = 64 * 1024; // 64KB
const TOOL_CALL_TIMEOUT_MS = 90_000;
const DEFAULT_OFFLINE_QUEUE_WAIT_MS = 60_000; // Hold calls up to 60s while browser reconnects cleanly
const ACCESS_TOKEN_TTL_MS = 365 * 24 * 60 * 60 * 1000; // 365 days pinned (revoked immediately on Terminate/Rotate)
const REFRESH_TOKEN_TTL_MS = 365 * 24 * 60 * 60 * 1000; // 365 days pinned (until Terminate)
const AUTH_CODE_TTL_MS = 5 * 60 * 1000; // 5 min

interface PendingCall {
  resolve: (value: unknown) => void;
  reject: (err: Error) => void;
  timer: ReturnType<typeof setTimeout>;
}

export interface SqlCursorLike {
  toArray(): Record<string, unknown>[];
}

export interface SqlStorageLike {
  exec(query: string, ...bindings: unknown[]): SqlCursorLike;
}

export interface DurableObjectStateLike {
  storage: {
    sql: SqlStorageLike;
  };
  acceptWebSocket(ws: WebSocket, tags?: string[]): void;
  getWebSockets(tag?: string): WebSocket[];
  setWebSocketAutoResponse?(pair: WebSocketRequestResponsePair): void;
}

function randomHex(byteLength: number): string {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

async function sha256Hex(input: string): Promise<string> {
  const encoded = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest('SHA-256', encoded);
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, '0')).join('');
}

async function sha256Base64Url(input: string): Promise<string> {
  const encoded = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest('SHA-256', encoded);
  let binary = '';
  for (const b of new Uint8Array(digest)) {
    binary += String.fromCharCode(b);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function timingSafeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function utcDayKey(now = Date.now()): string {
  return new Date(now).toISOString().slice(0, 10);
}

function corsHeaders(request: Request): Record<string, string> {
  const origin = request.headers.get('Origin');
  return {
    'Cache-Control': 'no-store',
    ...(origin ? { 'Access-Control-Allow-Origin': origin, Vary: 'Origin' } : { 'Access-Control-Allow-Origin': '*' }),
    'Access-Control-Allow-Methods': 'GET, POST, PATCH, DELETE, OPTIONS',
    'Access-Control-Allow-Headers': 'Authorization, Content-Type, Mcp-Session-Id, X-Device-Id, X-Device-Secret',
  };
}

function jsonResponse(request: Request, body: unknown, status = 200, extraHeaders: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      ...corsHeaders(request),
      ...extraHeaders,
    },
  });
}

async function readTextWithLimit(request: Request, maxBytes = MAX_PAYLOAD_BYTES): Promise<{ ok: true; text: string } | { ok: false }> {
  const lenHeader = Number(request.headers.get('Content-Length') || '0');
  if (Number.isFinite(lenHeader) && lenHeader > maxBytes) {
    return { ok: false };
  }
  const buf = await request.arrayBuffer();
  if (buf.byteLength > maxBytes) {
    return { ok: false };
  }
  return { ok: true, text: new TextDecoder().decode(buf) };
}

/**
 * Free-Tier SQLite Durable Object with WebSocket Hibernation API.
 * - ZERO Firebase (0% Firebase quota forever)
 * - ZERO PII stored in SQLite (strictly connector metadata, hashed tokens, OAuth state & daily counters)
 * - Instant Terminate kills both Bearer tokens and derived OAuth 2.1 tokens in O(1)
 */
export class DeviceBridgeDO {
  private readonly ctx: DurableObjectStateLike;
  private readonly env: Env;
  private readonly pendingCalls = new Map<string, PendingCall>();
  private readonly socketWaiters: Array<(ws: WebSocket | null) => void> = [];
  private readonly startedAt = Date.now();
  private totalCallsCount = 0;
  private reconnectsCount = 0;
  private dropsCount = 0;
  private queuedDeliveriesCount = 0;
  private totalLatencyMs = 0;
  private hasEverConnected = false;
  private initialized = false;

  constructor(ctx: DurableObjectStateLike, env: Env) {
    this.ctx = ctx;
    this.env = env;
    if (typeof this.ctx.setWebSocketAutoResponse === 'function' && typeof WebSocketRequestResponsePair !== 'undefined') {
      try {
        this.ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('ping', 'pong'));
      } catch {
        // Ignore in mock test environments
      }
    }
  }

  private ensureSchema(): void {
    if (this.initialized) return;
    const sql = this.ctx.storage.sql;
    sql.exec(`
      CREATE TABLE IF NOT EXISTS device_meta (
        id INTEGER PRIMARY KEY CHECK (id = 1),
        device_id TEXT NOT NULL,
        secret_hash TEXT NOT NULL,
        created_at INTEGER NOT NULL
      )
    `);
    sql.exec(`
      CREATE TABLE IF NOT EXISTS connectors (
        id TEXT PRIMARY KEY,
        label TEXT NOT NULL,
        model_hint TEXT NOT NULL,
        token_hash TEXT NOT NULL UNIQUE,
        token_prefix TEXT NOT NULL,
        oauth_client_id TEXT,
        oauth_client_secret_hash TEXT,
        status TEXT NOT NULL DEFAULT 'ACTIVE',
        created_at INTEGER NOT NULL,
        connected_at INTEGER,
        last_used_at INTEGER,
        total_calls INTEGER NOT NULL DEFAULT 0
      )
    `);
    // Safe additive migrations for existing Durable Object SQLite tables
    for (const alterSql of [
      'ALTER TABLE connectors ADD COLUMN oauth_client_id TEXT',
      'ALTER TABLE connectors ADD COLUMN oauth_client_secret_hash TEXT',
      'ALTER TABLE connectors ADD COLUMN connected_at INTEGER',
    ]) {
      try {
        sql.exec(alterSql);
      } catch {
        // Column already exists
      }
    }
    sql.exec(`
      CREATE TABLE IF NOT EXISTS oauth_clients (
        client_id TEXT PRIMARY KEY,
        client_name TEXT NOT NULL,
        redirect_uris_json TEXT NOT NULL,
        created_at INTEGER NOT NULL
      )
    `);
    sql.exec(`
      CREATE TABLE IF NOT EXISTS oauth_codes (
        code_hash TEXT PRIMARY KEY,
        client_id TEXT NOT NULL,
        connector_id TEXT NOT NULL,
        redirect_uri TEXT NOT NULL,
        code_challenge TEXT NOT NULL,
        code_challenge_method TEXT NOT NULL,
        expires_at INTEGER NOT NULL,
        used INTEGER NOT NULL DEFAULT 0
      )
    `);
    sql.exec(`
      CREATE TABLE IF NOT EXISTS oauth_tokens (
        token_hash TEXT PRIMARY KEY,
        token_type TEXT NOT NULL,
        client_id TEXT NOT NULL,
        connector_id TEXT NOT NULL,
        expires_at INTEGER NOT NULL,
        revoked INTEGER NOT NULL DEFAULT 0
      )
    `);
    sql.exec(`
      CREATE TABLE IF NOT EXISTS daily_usage (
        day_utc TEXT PRIMARY KEY,
        call_count INTEGER NOT NULL DEFAULT 0
      )
    `);
    sql.exec(`
      CREATE TABLE IF NOT EXISTS revoked_tokens (
        token_hash TEXT PRIMARY KEY,
        connector_id TEXT NOT NULL,
        revoked_at INTEGER NOT NULL
      )
    `);
    this.initialized = true;
  }

  private getOfflineQueueWaitMs(): number {
    const parsed = Number(this.env.OFFLINE_QUEUE_WAIT_MS || DEFAULT_OFFLINE_QUEUE_WAIT_MS);
    return Number.isFinite(parsed) && parsed >= 0 ? Math.min(parsed, 60_000) : DEFAULT_OFFLINE_QUEUE_WAIT_MS;
  }

  private buildHealthSnapshot(): Record<string, unknown> {
    const online = this.getActiveDeviceSocket() !== null;
    const avgLatencyMs =
      this.totalCallsCount > 0 ? Math.round(this.totalLatencyMs / this.totalCallsCount) : 0;
    return {
      ok: true,
      version: NAVAI_BRIDGE_VERSION,
      online,
      socketState: online ? 'connected' : this.socketWaiters.length > 0 ? 'reconnecting_queue' : 'offline',
      queuedRequestsWaiting: this.socketWaiters.length,
      totalCalls: this.totalCallsCount,
      reconnects: this.reconnectsCount,
      drops: this.dropsCount,
      queuedDeliveries: this.queuedDeliveriesCount,
      avgLatencyMs,
      uptimeMs: Math.max(0, Date.now() - this.startedAt),
      zeroPii: true,
    };
  }

  private notifySocketWaiters(ws: WebSocket): void {
    while (this.socketWaiters.length > 0) {
      const resolve = this.socketWaiters.shift();
      if (resolve) resolve(ws);
    }
  }

  private waitForDeviceSocket(timeoutMs: number): Promise<WebSocket | null> {
    const existing = this.getActiveDeviceSocket();
    if (existing) return Promise.resolve(existing);
    if (timeoutMs <= 0) return Promise.resolve(null);

    return new Promise<WebSocket | null>((resolve) => {
      let settled = false;
      const done = (ws: WebSocket | null) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        const idx = this.socketWaiters.indexOf(onReady);
        if (idx >= 0) this.socketWaiters.splice(idx, 1);
        resolve(ws);
      };
      const onReady = (ws: WebSocket | null) => done(ws);
      const timer = setTimeout(() => done(null), timeoutMs);
      this.socketWaiters.push(onReady);
    });
  }

  private getMaxDailyCalls(): number {
    const parsed = Number(this.env.MAX_DAILY_CALLS || DEFAULT_MAX_DAILY_CALLS);
    return Number.isFinite(parsed) && parsed > 0 ? parsed : DEFAULT_MAX_DAILY_CALLS;
  }

  private async verifyOrBindDeviceSecret(deviceId: string, deviceSecret: string): Promise<boolean> {
    if (!deviceId || !/^[a-z0-9_-]{8,36}$/i.test(deviceId)) return false;
    if (!deviceSecret || deviceSecret.length < 24 || deviceSecret.length > 128) return false;
    const incomingHash = await sha256Hex(deviceSecret);
    const rows = this.ctx.storage.sql.exec('SELECT device_id, secret_hash FROM device_meta WHERE id = 1').toArray();
    if (rows.length === 0) {
      this.ctx.storage.sql.exec(
        'INSERT INTO device_meta (id, device_id, secret_hash, created_at) VALUES (1, ?, ?, ?)',
        deviceId,
        incomingHash,
        Date.now()
      );
      return true;
    }
    const storedHash = String(rows[0].secret_hash || '');
    const storedDeviceId = String(rows[0].device_id || '');
    return storedDeviceId === deviceId && timingSafeEqual(storedHash, incomingHash);
  }

  private getStoredDeviceId(fallback = ''): string {
    const rows = this.ctx.storage.sql.exec('SELECT device_id FROM device_meta WHERE id = 1').toArray();
    return rows.length > 0 ? String(rows[0].device_id || fallback) : fallback;
  }

  private extractBearerOrQueryToken(request: Request, url: URL): string | null {
    const auth = request.headers.get('Authorization') || '';
    if (auth.toLowerCase().startsWith('bearer ')) {
      const t = auth.slice(7).trim();
      if (t) return t;
    }
    const qKey = url.searchParams.get('key')?.trim() || url.searchParams.get('session')?.trim();
    return qKey || null;
  }

  private async authenticateConnectorToken(
    rawToken: string | null
  ): Promise<
    | { ok: true; connectorId: string; label: string; via: 'bearer' | 'oauth' }
    | { ok: false; terminatedForever: boolean }
  > {
    if (!rawToken) return { ok: false, terminatedForever: false };
    const hash = await sha256Hex(rawToken);

    const revokedRows = this.ctx.storage.sql
      .exec('SELECT connector_id FROM revoked_tokens WHERE token_hash = ?', hash)
      .toArray();
    if (revokedRows.length > 0) {
      return { ok: false, terminatedForever: true };
    }

    if (rawToken.startsWith('navai_oat_')) {
      const tokenRows = this.ctx.storage.sql
        .exec(
          `SELECT t.connector_id, t.expires_at, t.revoked, c.status, c.label
           FROM oauth_tokens t
           JOIN connectors c ON c.id = t.connector_id
           WHERE t.token_hash = ? AND t.token_type = 'access'`,
          hash
        )
        .toArray();
      if (tokenRows.length === 0) return { ok: false, terminatedForever: false };
      const row = tokenRows[0];
      if (Number(row.revoked) !== 0 || String(row.status) !== 'ACTIVE') {
        return { ok: false, terminatedForever: true };
      }
      if (Number(row.expires_at) < Date.now()) return { ok: false, terminatedForever: false };
      return {
        ok: true,
        connectorId: String(row.connector_id),
        label: String(row.label || 'OAuth AI'),
        via: 'oauth',
      };
    }

    const connRows = this.ctx.storage.sql
      .exec('SELECT id, label, status FROM connectors WHERE token_hash = ?', hash)
      .toArray();
    if (connRows.length === 0) return { ok: false, terminatedForever: false };
    const conn = connRows[0];
    if (String(conn.status) !== 'ACTIVE') return { ok: false, terminatedForever: true };
    return {
      ok: true,
      connectorId: String(conn.id),
      label: String(conn.label || 'AI Connector'),
      via: 'bearer',
    };
  }

  private checkAndIncrementDailyQuota(): { allowed: boolean; used: number; limit: number } {
    const day = utcDayKey();
    const limit = this.getMaxDailyCalls();
    const rows = this.ctx.storage.sql.exec('SELECT call_count FROM daily_usage WHERE day_utc = ?', day).toArray();
    const current = rows.length > 0 ? Number(rows[0].call_count || 0) : 0;
    if (current >= limit) {
      return { allowed: false, used: current, limit };
    }
    if (rows.length === 0) {
      this.ctx.storage.sql.exec('INSERT INTO daily_usage (day_utc, call_count) VALUES (?, 1)', day);
    } else {
      this.ctx.storage.sql.exec('UPDATE daily_usage SET call_count = call_count + 1 WHERE day_utc = ?', day);
    }
    return { allowed: true, used: current + 1, limit };
  }

  private recordConnectorHandshake(connectorId: string): void {
    const now = Date.now();
    this.ctx.storage.sql.exec(
      'UPDATE connectors SET connected_at = COALESCE(connected_at, ?) WHERE id = ?',
      now,
      connectorId
    );
  }

  private recordConnectorUsage(connectorId: string): void {
    const now = Date.now();
    this.ctx.storage.sql.exec(
      'UPDATE connectors SET connected_at = COALESCE(connected_at, ?), last_used_at = ?, total_calls = total_calls + 1 WHERE id = ?',
      now,
      now,
      connectorId
    );
  }

  private getActiveDeviceSocket(): WebSocket | null {
    const sockets = this.ctx.getWebSockets('device');
    for (let i = sockets.length - 1; i >= 0; i--) {
      const ws = sockets[i];
      // WebSocket.OPEN === 1 (some runtimes don't expose readyState on hibernated sockets cleanly)
      if (typeof ws.readyState !== 'number' || ws.readyState === 1) {
        return ws;
      }
    }
    return null;
  }

  private async dispatchSingleAttempt(
    ws: WebSocket,
    connector: { connectorId: string; label: string },
    toolName: string,
    args: Record<string, unknown>
  ): Promise<unknown> {
    const callId = randomHex(8);
    return new Promise<unknown>((resolve, reject) => {
      const timer = setTimeout(() => {
        this.pendingCalls.delete(callId);
        reject(new Error(`Timeout waiting for NavAI Browser on ${toolName}`));
      }, TOOL_CALL_TIMEOUT_MS);
      this.pendingCalls.set(callId, { resolve, reject, timer });
      ws.send(
        JSON.stringify({
          type: 'tool_call',
          callId,
          name: toolName,
          arguments: args || {},
          connectorId: connector.connectorId,
          connectorLabel: connector.label,
        })
      );
    });
  }

  private async dispatchToolToDevice(
    connector: { connectorId: string; label: string },
    toolName: string,
    args: Record<string, unknown>
  ): Promise<{ ok: true; data: unknown } | { ok: false; offline?: boolean; error: string }> {
    // Handle zero-PII bridge health directly even during transient browser sleep
    if (toolName === 'navai_get_bridge_health') {
      this.recordConnectorUsage(connector.connectorId);
      return { ok: true, data: this.buildHealthSnapshot() };
    }

    const startedMs = Date.now();
    const canRetryRead = isReadOnlyTool(toolName);
    const maxAttempts = canRetryRead ? 3 : 1;
    const backoffDelays = [350, 850];
    const queueBudgetMs = this.getOfflineQueueWaitMs();

    let lastError = 'Tool execution failed';
    let wasOffline = false;

    for (let attempt = 0; attempt < maxAttempts; attempt++) {
      let ws = this.getActiveDeviceSocket();
      if (!ws) {
        ws = await this.waitForDeviceSocket(queueBudgetMs);
        if (ws) {
          this.queuedDeliveriesCount += 1;
        }
      }

      if (!ws) {
        wasOffline = true;
        lastError =
          'NavAI Browser stayed offline beyond the 60-second reconnect window. Open NavAI Browser on your Android phone or PC Desktop and tap Connect Live Bridge.';
        break;
      }

      try {
        const result = await this.dispatchSingleAttempt(ws, connector, toolName, args);
        const elapsed = Math.max(1, Date.now() - startedMs);
        this.totalCallsCount += 1;
        this.totalLatencyMs += elapsed;
        this.recordConnectorUsage(connector.connectorId);
        return { ok: true, data: result };
      } catch (err) {
        lastError = err instanceof Error ? err.message : 'Tool execution failed';
        // Never retry if user pressed Emergency STOP
        if (lastError.includes('Emergency STOP')) {
          return { ok: false, error: lastError };
        }
        if (attempt < maxAttempts - 1) {
          const waitMs = backoffDelays[attempt] || 850;
          await new Promise((r) => setTimeout(r, waitMs));
        }
      }
    }

    return { ok: false, offline: wasOffline, error: lastError };
  }

  async fetch(request: Request): Promise<Response> {
    this.ensureSchema();
    const url = new URL(request.url);
    const path = url.pathname;

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders(request) });
    }

    // 1. Android Phone WebSocket Pairing (Hibernation API)
    if (path === '/ws/device') {
      const upgrade = request.headers.get('Upgrade') || '';
      if (upgrade.toLowerCase() !== 'websocket') {
        return jsonResponse(request, { error: 'Expected WebSocket upgrade' }, 426);
      }
      const deviceId =
        url.searchParams.get('deviceId')?.trim() || request.headers.get('X-Device-Id')?.trim() || '';
      const deviceSecret =
        url.searchParams.get('secret')?.trim() || request.headers.get('X-Device-Secret')?.trim() || '';
      const authorized = await this.verifyOrBindDeviceSecret(deviceId, deviceSecret);
      if (!authorized) {
        return jsonResponse(request, { error: 'Invalid device credentials' }, 401);
      }

      // Close stale device sockets cleanly
      for (const oldWs of this.ctx.getWebSockets('device')) {
        try {
          oldWs.close(1000, 'Replaced by fresh device connection');
        } catch {
          // ignore
        }
      }

      const pair = new WebSocketPair();
      const [client, server] = Object.values(pair);
      this.ctx.acceptWebSocket(server, ['device']);
      if (this.hasEverConnected) {
        this.reconnectsCount += 1;
      }
      this.hasEverConnected = true;
      server.send(
        JSON.stringify({
          type: 'bridge_connected',
          deviceId,
          protocol: `navai-v${NAVAI_BRIDGE_VERSION}`,
          zeroPii: true,
          ts: Date.now(),
        })
      );
      this.notifySocketWaiters(server);
      return new Response(null, { status: 101, webSocket: client });
    }

    // 2. Device Connector Management Endpoints (Authenticated via X-Device-Id + X-Device-Secret)
    if (path.startsWith('/api/device/')) {
      return this.handleDeviceManagement(request, url);
    }

    // 3. OAuth 2.1 PKCE Endpoints
    if (path === '/oauth/register' && request.method === 'POST') {
      return this.handleOAuthRegister(request, url);
    }
    if (path === '/oauth/authorize') {
      return this.handleOAuthAuthorize(request, url);
    }
    if (path === '/oauth/token' && request.method === 'POST') {
      return this.handleOAuthToken(request, url);
    }

    // 4. Universal MCP JSON-RPC 2.0 Streamable HTTP (/api/mcp & /mcp)
    if (path === '/api/mcp' || path === '/mcp') {
      return this.handleMcpEndpoint(request, url);
    }

    // 5. Sarvam AI & Universal Custom REST API (/api/v1/browser/{tool})
    if (path.startsWith('/api/v1/browser/')) {
      return this.handleRestToolEndpoint(request, url);
    }

    return jsonResponse(request, { error: 'Route not found in DeviceBridgeDO' }, 404);
  }

  private async handleDeviceManagement(request: Request, url: URL): Promise<Response> {
    const deviceId = request.headers.get('X-Device-Id')?.trim() || url.searchParams.get('deviceId')?.trim() || '';
    const deviceSecret =
      request.headers.get('X-Device-Secret')?.trim() || url.searchParams.get('secret')?.trim() || '';

    const ok = await this.verifyOrBindDeviceSecret(deviceId, deviceSecret);
    if (!ok) {
      return jsonResponse(request, { error: 'Unauthorized device management call' }, 401);
    }

    const path = url.pathname;

    // GET /api/device/ping (Explicit reachability & bridge health check)
    if (path === '/api/device/ping' && request.method === 'GET') {
      return jsonResponse(request, {
        ok: true,
        service: 'navai-mcp-bridge',
        version: NAVAI_BRIDGE_VERSION,
        deviceId,
        online: this.getActiveDeviceSocket() !== null,
        health: this.buildHealthSnapshot(),
        serverTime: Date.now(),
      });
    }

    // POST /api/device/connectors/create
    if (path === '/api/device/connectors/create' && request.method === 'POST') {
      const read = await readTextWithLimit(request);
      if (!read.ok) return jsonResponse(request, { error: 'Payload too large' }, 413);
      let body: Record<string, unknown> = {};
      try {
        body = read.text ? JSON.parse(read.text) : {};
      } catch {
        return jsonResponse(request, { error: 'Invalid JSON' }, 400);
      }
      const label = String(body.label || 'Universal AI Connector').trim().slice(0, 60) || 'Universal AI Connector';
      const modelHint = String(body.modelHint || 'Universal AI').trim().slice(0, 40) || 'Universal AI';

      const connectorId = `conn_${randomHex(6)}`;
      const secretPart = randomHex(16);
      const bearerToken = `navai_live_${deviceId}_${secretPart}`;
      const tokenHash = await sha256Hex(bearerToken);
      const tokenPrefix = `${bearerToken.slice(0, 18)}...${bearerToken.slice(-4)}`;
      const oauthClientId = `navai_cid_${deviceId}_${randomHex(8)}`;
      const oauthClientSecret = `navai_csec_${randomHex(16)}`;
      const oauthClientSecretHash = await sha256Hex(oauthClientSecret);
      const now = Date.now();

      this.ctx.storage.sql.exec(
        `INSERT INTO connectors (id, label, model_hint, token_hash, token_prefix, oauth_client_id, oauth_client_secret_hash, status, created_at, connected_at, last_used_at, total_calls)
         VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, NULL, NULL, 0)`,
        connectorId,
        label,
        modelHint,
        tokenHash,
        tokenPrefix,
        oauthClientId,
        oauthClientSecretHash,
        now
      );

      const origin = url.origin;
      return jsonResponse(
        request,
        {
          id: connectorId,
          label,
          modelHint,
          status: 'ACTIVE',
          createdAt: now,
          connectedAt: null,
          tokenPrefix,
          bearerToken,
          oauthClientId,
          oauthClientSecret,
          mcpUrl: `${origin}/api/mcp`,
          mcpUrlShort: `${origin}/mcp`,
          mcpUrlWithKey: `${origin}/api/mcp?key=${encodeURIComponent(bearerToken)}`,
          sarvamRestBaseUrl: `${origin}/api/v1/browser`,
          openApiSpecUrl: `${origin}/openapi.json`,
          oauthAuthorizeUrl: `${origin}/oauth/authorize`,
          oauthTokenUrl: `${origin}/oauth/token`,
        },
        201
      );
    }

    // GET /api/device/connectors/list
    if (path === '/api/device/connectors/list' && request.method === 'GET') {
      const rows = this.ctx.storage.sql
        .exec(
          `SELECT id, label, model_hint, token_prefix, oauth_client_id, status, created_at, connected_at, last_used_at, total_calls
           FROM connectors WHERE status = 'ACTIVE' ORDER BY created_at DESC`
        )
        .toArray();
      const day = utcDayKey();
      const usageRows = this.ctx.storage.sql
        .exec('SELECT call_count FROM daily_usage WHERE day_utc = ?', day)
        .toArray();
      const usedToday = usageRows.length > 0 ? Number(usageRows[0].call_count || 0) : 0;

      return jsonResponse(request, {
        deviceId,
        online: this.getActiveDeviceSocket() !== null,
        dailyQuota: { used: usedToday, limit: this.getMaxDailyCalls() },
        connectors: rows.map((r) => ({
          id: String(r.id),
          label: String(r.label),
          modelHint: String(r.model_hint),
          tokenPrefix: String(r.token_prefix),
          oauthClientId: r.oauth_client_id == null ? '' : String(r.oauth_client_id),
          status: String(r.status),
          createdAt: Number(r.created_at),
          connectedAt: r.connected_at == null ? null : Number(r.connected_at),
          lastUsedAt: r.last_used_at == null ? null : Number(r.last_used_at),
          totalCalls: Number(r.total_calls || 0),
        })),
      });
    }

    // POST /api/device/connectors/:id/rotate (Rotate Bearer Token & invalidate old tokens immediately)
    const rotateMatch = path.match(/^\/api\/device\/connectors\/([a-zA-Z0-9_-]+)\/rotate$/);
    if (rotateMatch && request.method === 'POST') {
      const connectorId = rotateMatch[1];
      const existing = this.ctx.storage.sql
        .exec('SELECT id, status FROM connectors WHERE id = ?', connectorId)
        .toArray();
      if (existing.length === 0 || String(existing[0].status) !== 'ACTIVE') {
        return jsonResponse(request, { error: 'Active connector not found' }, 404);
      }

      const freshBearer = `navai_live_${deviceId}_${randomHex(16)}`;
      const freshHash = await sha256Hex(freshBearer);
      const freshPrefix = `${freshBearer.slice(0, 18)}...${freshBearer.slice(-4)}`;

      const prevTokens = this.ctx.storage.sql
        .exec('SELECT token_hash FROM connectors WHERE id = ?', connectorId)
        .toArray();
      const nowRotate = Date.now();
      for (const row of prevTokens) {
        if (row.token_hash) {
          this.ctx.storage.sql.exec(
            'INSERT OR REPLACE INTO revoked_tokens (token_hash, connector_id, revoked_at) VALUES (?, ?, ?)',
            String(row.token_hash),
            connectorId,
            nowRotate
          );
        }
      }
      const prevOauth = this.ctx.storage.sql
        .exec('SELECT token_hash FROM oauth_tokens WHERE connector_id = ?', connectorId)
        .toArray();
      for (const row of prevOauth) {
        if (row.token_hash) {
          this.ctx.storage.sql.exec(
            'INSERT OR REPLACE INTO revoked_tokens (token_hash, connector_id, revoked_at) VALUES (?, ?, ?)',
            String(row.token_hash),
            connectorId,
            nowRotate
          );
        }
      }

      this.ctx.storage.sql.exec(
        'UPDATE connectors SET token_hash = ?, token_prefix = ? WHERE id = ?',
        freshHash,
        freshPrefix,
        connectorId
      );
      this.ctx.storage.sql.exec('UPDATE oauth_tokens SET revoked = 1 WHERE connector_id = ?', connectorId);

      const origin = url.origin;
      return jsonResponse(request, {
        ok: true,
        id: connectorId,
        bearerToken: freshBearer,
        tokenPrefix: freshPrefix,
        mcpUrlWithKey: `${origin}/api/mcp?key=${encodeURIComponent(freshBearer)}`,
      });
    }

    // DELETE /api/device/connectors/:id (Permanent Terminate — records hashes in revoked_tokens & purges forever)
    const deleteMatch = path.match(/^\/api\/device\/connectors\/([a-zA-Z0-9_-]+)$/);
    if (deleteMatch && request.method === 'DELETE') {
      const connectorId = deleteMatch[1];
      const nowTerm = Date.now();
      const connHashes = this.ctx.storage.sql
        .exec('SELECT token_hash FROM connectors WHERE id = ?', connectorId)
        .toArray();
      for (const row of connHashes) {
        if (row.token_hash) {
          this.ctx.storage.sql.exec(
            'INSERT OR REPLACE INTO revoked_tokens (token_hash, connector_id, revoked_at) VALUES (?, ?, ?)',
            String(row.token_hash),
            connectorId,
            nowTerm
          );
        }
      }
      const oauthHashes = this.ctx.storage.sql
        .exec('SELECT token_hash FROM oauth_tokens WHERE connector_id = ?', connectorId)
        .toArray();
      for (const row of oauthHashes) {
        if (row.token_hash) {
          this.ctx.storage.sql.exec(
            'INSERT OR REPLACE INTO revoked_tokens (token_hash, connector_id, revoked_at) VALUES (?, ?, ?)',
            String(row.token_hash),
            connectorId,
            nowTerm
          );
        }
      }
      this.ctx.storage.sql.exec('DELETE FROM oauth_tokens WHERE connector_id = ?', connectorId);
      this.ctx.storage.sql.exec('DELETE FROM oauth_codes WHERE connector_id = ?', connectorId);
      this.ctx.storage.sql.exec('DELETE FROM connectors WHERE id = ?', connectorId);
      return jsonResponse(request, {
        ok: true,
        id: connectorId,
        status: 'TERMINATED',
        terminatedForever: true,
        deleted: true,
      });
    }

    // PATCH /api/device/connectors/:id/rename
    const renameMatch = path.match(/^\/api\/device\/connectors\/([a-zA-Z0-9_-]+)\/rename$/);
    if (renameMatch && (request.method === 'PATCH' || request.method === 'POST')) {
      const connectorId = renameMatch[1];
      const read = await readTextWithLimit(request);
      if (!read.ok) return jsonResponse(request, { error: 'Payload too large' }, 413);
      let body: Record<string, unknown> = {};
      try {
        body = JSON.parse(read.text || '{}');
      } catch {
        return jsonResponse(request, { error: 'Invalid JSON' }, 400);
      }
      const newLabel = String(body.label || '').trim().slice(0, 60);
      if (!newLabel) return jsonResponse(request, { error: 'label required' }, 400);
      this.ctx.storage.sql.exec('UPDATE connectors SET label = ? WHERE id = ?', newLabel, connectorId);
      return jsonResponse(request, { ok: true, id: connectorId, label: newLabel });
    }

    return jsonResponse(request, { error: 'Unknown device management endpoint' }, 404);
  }

  private async handleOAuthRegister(request: Request, url: URL): Promise<Response> {
    const read = await readTextWithLimit(request);
    if (!read.ok) return jsonResponse(request, { error: 'Payload too large' }, 413);
    let body: Record<string, unknown> = {};
    try {
      body = read.text ? JSON.parse(read.text) : {};
    } catch {
      return jsonResponse(request, { error: 'Invalid JSON' }, 400);
    }

    const deviceId =
      url.searchParams.get('deviceId')?.trim() ||
      request.headers.get('X-Device-Id')?.trim() ||
      this.getStoredDeviceId('global');
    const clientName = String(body.client_name || 'AI MCP Client').trim().slice(0, 80);
    const redirectUris = Array.isArray(body.redirect_uris)
      ? body.redirect_uris.filter((u): u is string => typeof u === 'string' && u.startsWith('http'))
      : [];

    const clientId = `navai_cid_${deviceId}_${randomHex(8)}`;
    this.ctx.storage.sql.exec(
      'INSERT INTO oauth_clients (client_id, client_name, redirect_uris_json, created_at) VALUES (?, ?, ?, ?)',
      clientId,
      clientName,
      JSON.stringify(redirectUris),
      Date.now()
    );

    return jsonResponse(
      request,
      {
        client_id: clientId,
        client_name: clientName,
        redirect_uris: redirectUris,
        token_endpoint_auth_method: 'none',
        grant_types: ['authorization_code', 'refresh_token'],
        response_types: ['code'],
      },
      201
    );
  }

  private async handleOAuthAuthorize(request: Request, url: URL): Promise<Response> {
    if (request.method === 'GET') {
      const clientId = url.searchParams.get('client_id') || '';
      const redirectUri = url.searchParams.get('redirect_uri') || '';
      const state = url.searchParams.get('state') || '';
      const codeChallenge = url.searchParams.get('code_challenge') || '';
      const codeChallengeMethod = url.searchParams.get('code_challenge_method') || 'S256';
      const scope = url.searchParams.get('scope') || 'browser:automate';

      if (!clientId || !redirectUri || !codeChallenge) {
        return jsonResponse(request, { error: 'invalid_request', error_description: 'Missing client_id, redirect_uri, or code_challenge' }, 400);
      }

      const html = renderOAuthAuthorizePage({
        clientId,
        redirectUri,
        state,
        codeChallenge,
        codeChallengeMethod,
        scope,
      });
      return new Response(html, {
        status: 200,
        headers: { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' },
      });
    }

    if (request.method === 'POST') {
      const read = await readTextWithLimit(request);
      if (!read.ok) return jsonResponse(request, { error: 'Payload too large' }, 413);
      const contentType = request.headers.get('Content-Type') || '';
      let fields: Record<string, string> = {};
      if (contentType.includes('application/json')) {
        try {
          fields = JSON.parse(read.text || '{}');
        } catch {
          return jsonResponse(request, { error: 'Invalid JSON' }, 400);
        }
      } else {
        const params = new URLSearchParams(read.text);
        params.forEach((v, k) => {
          fields[k] = v;
        });
      }

      const clientId = (fields.client_id || '').trim();
      const redirectUri = (fields.redirect_uri || '').trim();
      const state = (fields.state || '').trim();
      const codeChallenge = (fields.code_challenge || '').trim();
      const codeChallengeMethod = (fields.code_challenge_method || 'S256').trim();
      const scope = (fields.scope || 'browser:automate').trim();
      const bearerToken = (fields.bearer_token || '').trim();

      if (!redirectUri || !codeChallenge || !bearerToken) {
        return jsonResponse(request, { error: 'invalid_request' }, 400);
      }

      const connector = await this.authenticateConnectorToken(bearerToken);
      if (!connector.ok) {
        if (contentType.includes('application/json')) {
          return jsonResponse(
            request,
            {
              error: connector.terminatedForever ? 'authorization_required' : 'invalid_token',
              terminatedForever: connector.terminatedForever,
              error_description: 'Invalid or revoked NavAI Bearer Token',
            },
            401
          );
        }
        const html = renderOAuthAuthorizePage({
          clientId,
          redirectUri,
          state,
          codeChallenge,
          codeChallengeMethod,
          scope,
          errorMessage: 'Invalid or terminated Bearer Token. Generate a fresh Connector in NavAI Browser.',
        });
        return new Response(html, { status: 401, headers: { 'Content-Type': 'text/html; charset=utf-8' } });
      }

      const deviceId = this.getStoredDeviceId();
      const rawCode = `navai_code_${deviceId}_${randomHex(16)}`;
      const codeHash = await sha256Hex(rawCode);
      this.ctx.storage.sql.exec(
        `INSERT INTO oauth_codes (code_hash, client_id, connector_id, redirect_uri, code_challenge, code_challenge_method, expires_at, used)
         VALUES (?, ?, ?, ?, ?, ?, ?, 0)`,
        codeHash,
        clientId,
        connector.connectorId,
        redirectUri,
        codeChallenge,
        codeChallengeMethod,
        Date.now() + AUTH_CODE_TTL_MS
      );

      const target = new URL(redirectUri);
      target.searchParams.set('code', rawCode);
      if (state) target.searchParams.set('state', state);

      return new Response(null, {
        status: 302,
        headers: { Location: target.toString(), 'Cache-Control': 'no-store' },
      });
    }

    return jsonResponse(request, { error: 'Method not allowed' }, 405);
  }

  private async handleOAuthToken(request: Request, _url: URL): Promise<Response> {
    const read = await readTextWithLimit(request);
    if (!read.ok) return jsonResponse(request, { error: 'Payload too large' }, 413);
    const contentType = request.headers.get('Content-Type') || '';
    let fields: Record<string, string> = {};
    if (contentType.includes('application/json')) {
      try {
        fields = JSON.parse(read.text || '{}');
      } catch {
        return jsonResponse(request, { error: 'invalid_request' }, 400);
      }
    } else {
      const params = new URLSearchParams(read.text);
      params.forEach((v, k) => {
        fields[k] = v;
      });
    }

    const grantType = fields.grant_type || '';
    const deviceId = this.getStoredDeviceId();

    // Parse optional client_secret_basic (Authorization: Basic base64(client_id:client_secret)) or client_secret_post
    let suppliedClientId = (fields.client_id || '').trim();
    let suppliedClientSecret = (fields.client_secret || '').trim();
    const authHeader = request.headers.get('Authorization') || '';
    if (authHeader.toLowerCase().startsWith('basic ')) {
      try {
        const decoded = atob(authHeader.slice(6).trim());
        const colonIdx = decoded.indexOf(':');
        if (colonIdx > 0) {
          suppliedClientId = decoded.slice(0, colonIdx).trim();
          suppliedClientSecret = decoded.slice(colonIdx + 1).trim();
        }
      } catch {
        return jsonResponse(request, { error: 'invalid_client', error_description: 'Malformed Basic auth header' }, 401);
      }
    }

    // Verify client_secret against connector's stored hash when provided
    const verifyClientSecret = async (
      cid: string,
      csec: string
    ): Promise<{ ok: true; connectorId: string } | { ok: false }> => {
      if (!cid || !csec) return { ok: false };
      const rows = this.ctx.storage.sql
        .exec(
          'SELECT id, oauth_client_secret_hash, status FROM connectors WHERE oauth_client_id = ?',
          cid
        )
        .toArray();
      if (rows.length === 0) return { ok: false };
      const row = rows[0];
      if (String(row.status) !== 'ACTIVE') return { ok: false };
      const storedHash = String(row.oauth_client_secret_hash || '');
      if (!storedHash) return { ok: false };
      const incomingHash = await sha256Hex(csec);
      if (!timingSafeEqual(storedHash, incomingHash)) return { ok: false };
      return { ok: true, connectorId: String(row.id) };
    };

    if (grantType === 'client_credentials') {
      const verified = await verifyClientSecret(suppliedClientId, suppliedClientSecret);
      if (!verified.ok) {
        return jsonResponse(
          request,
          { error: 'invalid_client', error_description: 'Invalid or revoked OAuth Client ID / Secret' },
          401
        );
      }
      return this.issueOAuthTokenPair(request, deviceId, suppliedClientId, verified.connectorId);
    }

    if (grantType === 'authorization_code') {
      const code = (fields.code || '').trim();
      const codeVerifier = (fields.code_verifier || '').trim();
      const redirectUri = (fields.redirect_uri || '').trim();
      if (!code || (!codeVerifier && !suppliedClientSecret)) {
        return jsonResponse(
          request,
          { error: 'invalid_request', error_description: 'Missing code or code_verifier/client_secret' },
          400
        );
      }

      const codeHash = await sha256Hex(code);
      const rows = this.ctx.storage.sql
        .exec(
          `SELECT client_id, connector_id, redirect_uri, code_challenge, code_challenge_method, expires_at, used
           FROM oauth_codes WHERE code_hash = ?`,
          codeHash
        )
        .toArray();
      if (rows.length === 0) {
        return jsonResponse(request, { error: 'invalid_grant' }, 400);
      }
      const row = rows[0];
      if (Number(row.used) !== 0 || Number(row.expires_at) < Date.now()) {
        return jsonResponse(request, { error: 'invalid_grant', error_description: 'Code expired or already used' }, 400);
      }
      if (redirectUri && String(row.redirect_uri) !== redirectUri) {
        return jsonResponse(request, { error: 'invalid_grant', error_description: 'redirect_uri mismatch' }, 400);
      }

      // If client_secret was supplied, verify it matches the connector's secret
      if (suppliedClientSecret) {
        const cidToCheck = suppliedClientId || String(row.client_id);
        const secretCheck = await verifyClientSecret(cidToCheck, suppliedClientSecret);
        if (!secretCheck.ok) {
          return jsonResponse(request, { error: 'invalid_client', error_description: 'Client secret mismatch' }, 401);
        }
      }

      // PKCE S256 verification (mandatory whenever a code_challenge was recorded)
      const expectedChallenge = String(row.code_challenge || '');
      if (expectedChallenge) {
        if (!codeVerifier) {
          return jsonResponse(request, { error: 'invalid_grant', error_description: 'Missing code_verifier' }, 400);
        }
        const method = String(row.code_challenge_method || 'S256');
        const computed = method === 'plain' ? codeVerifier : await sha256Base64Url(codeVerifier);
        if (!timingSafeEqual(computed, expectedChallenge)) {
          return jsonResponse(request, { error: 'invalid_grant', error_description: 'PKCE verification failed' }, 400);
        }
      }

      this.ctx.storage.sql.exec('UPDATE oauth_codes SET used = 1 WHERE code_hash = ?', codeHash);

      const connectorId = String(row.connector_id);
      const clientId = String(row.client_id);
      return this.issueOAuthTokenPair(request, deviceId, clientId, connectorId);
    }

    if (grantType === 'refresh_token') {
      const refreshToken = (fields.refresh_token || '').trim();
      if (!refreshToken) return jsonResponse(request, { error: 'invalid_request' }, 400);
      const hash = await sha256Hex(refreshToken);
      const rows = this.ctx.storage.sql
        .exec(
          `SELECT t.client_id, t.connector_id, t.expires_at, t.revoked, c.status
           FROM oauth_tokens t
           JOIN connectors c ON c.id = t.connector_id
           WHERE t.token_hash = ? AND t.token_type = 'refresh'`,
          hash
        )
        .toArray();
      if (rows.length === 0) return jsonResponse(request, { error: 'invalid_grant' }, 401);
      const row = rows[0];
      if (Number(row.revoked) !== 0 || String(row.status) !== 'ACTIVE' || Number(row.expires_at) < Date.now()) {
        return jsonResponse(request, { error: 'invalid_grant', error_description: 'Connector terminated or expired' }, 401);
      }
      return this.issueOAuthTokenPair(request, deviceId, String(row.client_id), String(row.connector_id));
    }

    return jsonResponse(request, { error: 'unsupported_grant_type' }, 400);
  }

  private async issueOAuthTokenPair(
    request: Request,
    deviceId: string,
    clientId: string,
    connectorId: string
  ): Promise<Response> {
    const accessToken = `navai_oat_${deviceId}_${randomHex(16)}`;
    const refreshToken = `navai_ort_${deviceId}_${randomHex(16)}`;
    const now = Date.now();

    this.ctx.storage.sql.exec(
      `INSERT INTO oauth_tokens (token_hash, token_type, client_id, connector_id, expires_at, revoked)
       VALUES (?, 'access', ?, ?, ?, 0)`,
      await sha256Hex(accessToken),
      clientId,
      connectorId,
      now + ACCESS_TOKEN_TTL_MS
    );
    this.ctx.storage.sql.exec(
      `INSERT INTO oauth_tokens (token_hash, token_type, client_id, connector_id, expires_at, revoked)
       VALUES (?, 'refresh', ?, ?, ?, 0)`,
      await sha256Hex(refreshToken),
      clientId,
      connectorId,
      now + REFRESH_TOKEN_TTL_MS
    );

    this.recordConnectorHandshake(connectorId);

    return jsonResponse(request, {
      access_token: accessToken,
      token_type: 'Bearer',
      expires_in: Math.floor(ACCESS_TOKEN_TTL_MS / 1000),
      refresh_token: refreshToken,
      scope: 'browser:automate',
    });
  }

  private async handleMcpEndpoint(request: Request, url: URL): Promise<Response> {
    const token = this.extractBearerOrQueryToken(request, url);
    const authResult = await this.authenticateConnectorToken(token);
    if (!authResult.ok) {
      const msg = authResult.terminatedForever
        ? 'Connector was permanently terminated by user. Re-authorize in NavAI Browser.'
        : 'Unauthorized or unrecognized NavAI connector token.';
      return jsonResponse(
        request,
        {
          error: 'authorization_required',
          terminatedForever: authResult.terminatedForever,
          jsonrpc: '2.0',
          id: null,
          errorDetail: { code: -32001, message: msg },
        },
        401,
        {
          'WWW-Authenticate': `Bearer error="invalid_token", resource_metadata="${url.origin}/.well-known/oauth-protected-resource"`,
        }
      );
    }
    const connector = authResult;

    // Streamable HTTP SSE support for clients that open GET /api/mcp
    if (request.method === 'GET') {
      this.recordConnectorHandshake(connector.connectorId);
      const encoder = new TextEncoder();
      const stream = new ReadableStream({
        start(controller) {
          controller.enqueue(
            encoder.encode(
              `event: ready\ndata: ${JSON.stringify({ service: 'navai-browser-mcp', version: NAVAI_BRIDGE_VERSION, connector: connector.label })}\n\n`
            )
          );
          controller.close();
        },
      });
      return new Response(stream, {
        status: 200,
        headers: {
          'Content-Type': 'text/event-stream; charset=utf-8',
          ...corsHeaders(request),
        },
      });
    }

    if (request.method !== 'POST') {
      return jsonResponse(request, { error: 'Method not allowed' }, 405);
    }

    const read = await readTextWithLimit(request);
    if (!read.ok) {
      return jsonResponse(
        request,
        { jsonrpc: '2.0', id: null, error: { code: -32000, message: 'Payload too large (max 64KB)' } },
        413
      );
    }

    let body: { jsonrpc?: string; id?: unknown; method?: string; params?: Record<string, unknown> };
    try {
      body = JSON.parse(read.text);
    } catch {
      return jsonResponse(request, { jsonrpc: '2.0', id: null, error: { code: -32700, message: 'Parse error' } }, 400);
    }

    const id = body.id ?? null;
    const method = body.method || '';

    if (method === 'notifications/initialized') {
      return new Response(null, { status: 202, headers: corsHeaders(request) });
    }

    if (method === 'ping') {
      return jsonResponse(request, { jsonrpc: '2.0', id, result: {} });
    }

    if (method === 'initialize') {
      this.recordConnectorHandshake(connector.connectorId);
      return jsonResponse(request, {
        jsonrpc: '2.0',
        id,
        result: {
          protocolVersion: '2025-03-26',
          capabilities: { tools: { listChanged: false } },
          serverInfo: {
            name: 'navai-browser-live-bridge',
            version: NAVAI_BRIDGE_VERSION,
          },
          instructions: ASSISTANT_GUIDANCE,
        },
      });
    }

    if (method === 'tools/list') {
      this.recordConnectorHandshake(connector.connectorId);
      return jsonResponse(request, {
        jsonrpc: '2.0',
        id,
        result: {
          tools: UNIFIED_BROWSER_TOOLS.map((t) => ({
            name: t.name,
            description: t.description,
            inputSchema: t.inputSchema,
          })),
        },
      });
    }

    if (method === 'tools/call') {
      const quota = this.checkAndIncrementDailyQuota();
      if (!quota.allowed) {
        return jsonResponse(
          request,
          {
            jsonrpc: '2.0',
            id,
            error: {
              code: -32029,
              message: `Daily fair-use limit (${quota.limit} calls/day) reached for this device. Resets at midnight UTC.`,
            },
          },
          429
        );
      }

      const rawToolName = String(body.params?.name || '');
      const resolvedName = resolveToolName(rawToolName);
      if (!resolvedName) {
        return jsonResponse(
          request,
          { jsonrpc: '2.0', id, error: { code: -32602, message: `Unknown browser tool: ${rawToolName}` } },
          400
        );
      }

      const args = (body.params?.arguments as Record<string, unknown>) || {};
      const outcome = await this.dispatchToolToDevice(connector, resolvedName, args);
      if (!outcome.ok) {
        return jsonResponse(request, {
          jsonrpc: '2.0',
          id,
          result: {
            isError: true,
            content: [{ type: 'text', text: outcome.error }],
          },
        });
      }

      const serialized =
        typeof outcome.data === 'string'
          ? outcome.data
          : JSON.stringify({ ...((outcome.data as Record<string, unknown>) || {}), assistantGuidance: ASSISTANT_GUIDANCE });

      return jsonResponse(request, {
        jsonrpc: '2.0',
        id,
        result: {
          content: [{ type: 'text', text: serialized }],
        },
      });
    }

    return jsonResponse(
      request,
      { jsonrpc: '2.0', id, error: { code: -32601, message: `Unsupported MCP method: ${method}` } },
      400
    );
  }

  private async handleRestToolEndpoint(request: Request, url: URL): Promise<Response> {
    if (request.method !== 'POST' && request.method !== 'GET') {
      return jsonResponse(request, { ok: false, error: 'Use POST or GET' }, 405);
    }

    const token = this.extractBearerOrQueryToken(request, url);
    const authResult = await this.authenticateConnectorToken(token);
    if (!authResult.ok) {
      return jsonResponse(
        request,
        {
          ok: false,
          error: 'authorization_required',
          terminatedForever: authResult.terminatedForever,
          message: authResult.terminatedForever
            ? 'Connector was permanently terminated by user. Re-authorize in NavAI Browser.'
            : 'Unauthorized or unrecognized NavAI connector token.',
        },
        401
      );
    }
    const connector = authResult;

    const slug = url.pathname.replace(/^\/api\/v1\/browser\//, '').replace(/\/+$/, '');
    const resolvedTool = resolveToolName(slug);
    if (!resolvedTool) {
      return jsonResponse(request, { ok: false, error: `Unknown tool endpoint: ${slug}` }, 404);
    }

    const quota = this.checkAndIncrementDailyQuota();
    if (!quota.allowed) {
      return jsonResponse(
        request,
        { ok: false, error: `Daily fair-use limit (${quota.limit}/day) reached.`, quota },
        429
      );
    }

    let args: Record<string, unknown> = {};
    if (request.method === 'POST') {
      const read = await readTextWithLimit(request);
      if (!read.ok) return jsonResponse(request, { ok: false, error: 'Payload too large (max 64KB)' }, 413);
      if (read.text.trim()) {
        try {
          args = JSON.parse(read.text);
        } catch {
          return jsonResponse(request, { ok: false, error: 'Invalid JSON body' }, 400);
        }
      }
    }

    const outcome = await this.dispatchToolToDevice(connector, resolvedTool, args);
    if (!outcome.ok) {
      return jsonResponse(
        request,
        { ok: false, offline: Boolean(outcome.offline), tool: resolvedTool, error: outcome.error },
        outcome.offline ? 503 : 502
      );
    }

    return jsonResponse(request, {
      ok: true,
      tool: resolvedTool,
      data: outcome.data,
      assistantGuidance: ASSISTANT_GUIDANCE,
      quota,
    });
  }

  // WebSocket Hibernation API handlers
  async webSocketMessage(ws: WebSocket, message: string | ArrayBuffer): Promise<void> {
    if (this.socketWaiters.length > 0) {
      this.notifySocketWaiters(ws);
    }
    const raw = typeof message === 'string' ? message : new TextDecoder().decode(message);
    if (raw === 'ping') {
      ws.send('pong');
      return;
    }
    let msg: Record<string, unknown>;
    try {
      msg = JSON.parse(raw);
    } catch {
      return;
    }

    if (msg.type === 'ping') {
      ws.send(JSON.stringify({ type: 'pong', ts: Date.now() }));
      return;
    }

    if (msg.type === 'revoke') {
      for (const [callId, pending] of this.pendingCalls.entries()) {
        clearTimeout(pending.timer);
        pending.reject(new Error('Automation stopped by user (Emergency STOP)'));
        this.pendingCalls.delete(callId);
      }
      try {
        ws.close(1000, 'Emergency STOP');
      } catch {
        // ignore
      }
      return;
    }

    if (msg.type === 'tool_result' && typeof msg.callId === 'string') {
      const pending = this.pendingCalls.get(msg.callId);
      if (!pending) return;
      this.pendingCalls.delete(msg.callId);
      clearTimeout(pending.timer);
      if (msg.ok === false) {
        pending.reject(new Error(String(msg.error || 'Browser tool failed')));
      } else {
        pending.resolve(msg.result);
      }
    }
  }

  async webSocketClose(_ws: WebSocket, _code: number, _reason: string, _wasClean: boolean): Promise<void> {
    this.dropsCount += 1;
    for (const [callId, pending] of this.pendingCalls.entries()) {
      clearTimeout(pending.timer);
      pending.reject(new Error('NavAI Browser disconnected from live bridge'));
      this.pendingCalls.delete(callId);
    }
  }

  async webSocketError(_ws: WebSocket, _error: unknown): Promise<void> {
    this.dropsCount += 1;
    for (const [callId, pending] of this.pendingCalls.entries()) {
      clearTimeout(pending.timer);
      pending.reject(new Error('NavAI Browser WebSocket error'));
      this.pendingCalls.delete(callId);
    }
  }
}
