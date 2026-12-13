import test from 'node:test';
import assert from 'node:assert/strict';
import worker, { extractDeviceIdFromToken } from '../src/index';
import { DeviceBridgeDO, DurableObjectStateLike, Env, SqlCursorLike } from '../src/deviceBridgeDo';

/**
 * Lightweight in-memory SQLite-table emulator for unit-testing DeviceBridgeDO
 * without needing wrangler/miniflare runtime or network access.
 */
class MockSqlStorage {
  tables: Record<string, Record<string, unknown>[]> = {
    device_meta: [],
    connectors: [],
    oauth_clients: [],
    oauth_codes: [],
    oauth_tokens: [],
    daily_usage: [],
    revoked_tokens: [],
  };

  exec(rawQuery: string, ...bindings: unknown[]): SqlCursorLike {
    const q = rawQuery.replace(/\s+/g, ' ').trim();
    if (q.startsWith('CREATE TABLE') || q.startsWith('ALTER TABLE')) return { toArray: () => [] };

    // device_meta
    if (q.startsWith('SELECT device_id, secret_hash FROM device_meta')) {
      return { toArray: () => this.tables.device_meta.slice() };
    }
    if (q.startsWith('SELECT device_id FROM device_meta')) {
      return { toArray: () => this.tables.device_meta.map((r) => ({ device_id: r.device_id })) };
    }
    if (q.startsWith('INSERT INTO device_meta')) {
      this.tables.device_meta = [{ id: 1, device_id: bindings[0], secret_hash: bindings[1], created_at: bindings[2] }];
      return { toArray: () => [] };
    }

    // connectors
    if (q.startsWith('INSERT INTO connectors')) {
      this.tables.connectors.push({
        id: bindings[0],
        label: bindings[1],
        model_hint: bindings[2],
        token_hash: bindings[3],
        token_prefix: bindings[4],
        oauth_client_id: bindings[5],
        oauth_client_secret_hash: bindings[6],
        status: 'ACTIVE',
        created_at: bindings[7],
        connected_at: null,
        last_used_at: null,
        total_calls: 0,
      });
      return { toArray: () => [] };
    }
    if (q.startsWith('SELECT id, label, status FROM connectors WHERE token_hash = ?')) {
      return { toArray: () => this.tables.connectors.filter((c) => c.token_hash === bindings[0]) };
    }
    if (q.startsWith('SELECT id, status FROM connectors WHERE id = ?')) {
      return { toArray: () => this.tables.connectors.filter((c) => c.id === bindings[0]) };
    }
    if (q.startsWith('SELECT token_hash FROM connectors WHERE id = ?')) {
      return {
        toArray: () =>
          this.tables.connectors
            .filter((c) => c.id === bindings[0])
            .map((c) => ({ token_hash: c.token_hash })),
      };
    }
    if (q.startsWith('SELECT id, oauth_client_secret_hash, status FROM connectors WHERE oauth_client_id = ?')) {
      return { toArray: () => this.tables.connectors.filter((c) => c.oauth_client_id === bindings[0]) };
    }
    if (q.startsWith("SELECT id, label, model_hint, token_prefix, oauth_client_id, status, created_at, connected_at, last_used_at, total_calls FROM connectors WHERE status = 'ACTIVE'") || q.startsWith('SELECT id, label, model_hint, token_prefix, oauth_client_id, status, created_at, connected_at, last_used_at, total_calls FROM connectors')) {
      return { toArray: () => this.tables.connectors.filter((c) => c.status === 'ACTIVE').slice().reverse() };
    }
    if (q.startsWith('UPDATE connectors SET connected_at = COALESCE(connected_at, ?) WHERE id = ?')) {
      const c = this.tables.connectors.find((r) => r.id === bindings[1]);
      if (c && c.connected_at == null) c.connected_at = bindings[0];
      return { toArray: () => [] };
    }
    if (q.startsWith('UPDATE connectors SET connected_at = COALESCE(connected_at, ?), last_used_at = ?, total_calls = total_calls + 1 WHERE id = ?')) {
      const c = this.tables.connectors.find((r) => r.id === bindings[2]);
      if (c) {
        if (c.connected_at == null) c.connected_at = bindings[0];
        c.last_used_at = bindings[1];
        c.total_calls = Number(c.total_calls || 0) + 1;
      }
      return { toArray: () => [] };
    }
    if (q.startsWith('UPDATE connectors SET token_hash = ?, token_prefix = ? WHERE id = ?')) {
      const c = this.tables.connectors.find((r) => r.id === bindings[2]);
      if (c) {
        c.token_hash = bindings[0];
        c.token_prefix = bindings[1];
      }
      return { toArray: () => [] };
    }
    if (q.startsWith("UPDATE connectors SET status = 'REVOKED' WHERE id = ?")) {
      const c = this.tables.connectors.find((r) => r.id === bindings[0]);
      if (c) c.status = 'REVOKED';
      return { toArray: () => [] };
    }
    if (q.startsWith('DELETE FROM connectors WHERE id = ?')) {
      this.tables.connectors = this.tables.connectors.filter((r) => r.id !== bindings[0]);
      return { toArray: () => [] };
    }
    if (q.startsWith('UPDATE connectors SET label = ? WHERE id = ?')) {
      const c = this.tables.connectors.find((r) => r.id === bindings[1]);
      if (c) c.label = bindings[0];
      return { toArray: () => [] };
    }

    // oauth_clients
    if (q.startsWith('INSERT INTO oauth_clients')) {
      this.tables.oauth_clients.push({
        client_id: bindings[0],
        client_name: bindings[1],
        redirect_uris_json: bindings[2],
        created_at: bindings[3],
      });
      return { toArray: () => [] };
    }

    // oauth_codes
    if (q.startsWith('INSERT INTO oauth_codes')) {
      this.tables.oauth_codes.push({
        code_hash: bindings[0],
        client_id: bindings[1],
        connector_id: bindings[2],
        redirect_uri: bindings[3],
        code_challenge: bindings[4],
        code_challenge_method: bindings[5],
        expires_at: bindings[6],
        used: 0,
      });
      return { toArray: () => [] };
    }
    if (q.startsWith('SELECT client_id, connector_id, redirect_uri, code_challenge, code_challenge_method, expires_at, used FROM oauth_codes WHERE code_hash = ?')) {
      return { toArray: () => this.tables.oauth_codes.filter((r) => r.code_hash === bindings[0]) };
    }
    if (q.startsWith('UPDATE oauth_codes SET used = 1 WHERE code_hash = ?')) {
      const c = this.tables.oauth_codes.find((r) => r.code_hash === bindings[0]);
      if (c) c.used = 1;
      return { toArray: () => [] };
    }
    if (q.startsWith('DELETE FROM oauth_codes WHERE connector_id = ?')) {
      this.tables.oauth_codes = this.tables.oauth_codes.filter((r) => r.connector_id !== bindings[0]);
      return { toArray: () => [] };
    }

    // oauth_tokens
    if (q.startsWith('INSERT INTO oauth_tokens')) {
      const tokenType = q.includes("'refresh'") ? 'refresh' : 'access';
      this.tables.oauth_tokens.push({
        token_hash: bindings[0],
        token_type: tokenType,
        client_id: bindings[1],
        connector_id: bindings[2],
        expires_at: bindings[3],
        revoked: 0,
      });
      return { toArray: () => [] };
    }
    if (q.includes('FROM oauth_tokens t JOIN connectors c ON c.id = t.connector_id')) {
      const isRefresh = q.includes("t.token_type = 'refresh'");
      const matched = this.tables.oauth_tokens
        .filter((t) => t.token_hash === bindings[0] && t.token_type === (isRefresh ? 'refresh' : 'access'))
        .map((t) => {
          const c = this.tables.connectors.find((x) => x.id === t.connector_id);
          return c ? { ...t, status: c.status, label: c.label } : null;
        })
        .filter((x): x is NonNullable<typeof x> => x !== null);
      return { toArray: () => matched };
    }
    if (q.startsWith('UPDATE oauth_tokens SET revoked = 1 WHERE connector_id = ?')) {
      for (const t of this.tables.oauth_tokens) {
        if (t.connector_id === bindings[0]) t.revoked = 1;
      }
      return { toArray: () => [] };
    }
    if (q.startsWith('SELECT token_hash FROM oauth_tokens WHERE connector_id = ?')) {
      return {
        toArray: () =>
          this.tables.oauth_tokens
            .filter((t) => t.connector_id === bindings[0])
            .map((t) => ({ token_hash: t.token_hash })),
      };
    }
    if (q.startsWith('DELETE FROM oauth_tokens WHERE connector_id = ?')) {
      this.tables.oauth_tokens = this.tables.oauth_tokens.filter((t) => t.connector_id !== bindings[0]);
      return { toArray: () => [] };
    }

    // revoked_tokens
    if (q.startsWith('SELECT connector_id FROM revoked_tokens WHERE token_hash = ?')) {
      return { toArray: () => this.tables.revoked_tokens.filter((r) => r.token_hash === bindings[0]) };
    }
    if (q.startsWith('INSERT OR REPLACE INTO revoked_tokens')) {
      this.tables.revoked_tokens = this.tables.revoked_tokens.filter((r) => r.token_hash !== bindings[0]);
      this.tables.revoked_tokens.push({
        token_hash: bindings[0],
        connector_id: bindings[1],
        revoked_at: bindings[2],
      });
      return { toArray: () => [] };
    }

    // daily_usage
    if (q.startsWith('SELECT call_count FROM daily_usage WHERE day_utc = ?')) {
      return { toArray: () => this.tables.daily_usage.filter((d) => d.day_utc === bindings[0]) };
    }
    if (q.startsWith('INSERT INTO daily_usage')) {
      this.tables.daily_usage.push({ day_utc: bindings[0], call_count: 1 });
      return { toArray: () => [] };
    }
    if (q.startsWith('UPDATE daily_usage SET call_count = call_count + 1 WHERE day_utc = ?')) {
      const row = this.tables.daily_usage.find((d) => d.day_utc === bindings[0]);
      if (row) row.call_count = Number(row.call_count || 0) + 1;
      return { toArray: () => [] };
    }

    throw new Error(`Unhandled SQL in mock: ${q}`);
  }
}

class MockWebSocket {
  readyState = 1;
  onSent: (msg: string) => void;
  constructor(onSent: (msg: string) => void) {
    this.onSent = onSent;
  }
  send(data: string) {
    this.onSent(data);
  }
  close() {
    this.readyState = 3;
  }
}

function createHarness(maxDailyCalls = '400') {
  const instances = new Map<string, { doObj: DeviceBridgeDO; sql: MockSqlStorage; sockets: MockWebSocket[] }>();

  const env: Env = {
    MAX_DAILY_CALLS: maxDailyCalls,
    DEVICE_BRIDGE: {
      idFromName(name: string) {
        return name as unknown as DurableObjectId;
      },
      get(id: DurableObjectId) {
        const key = String(id);
        let entry = instances.get(key);
        if (!entry) {
          const sql = new MockSqlStorage();
          const sockets: MockWebSocket[] = [];
          const state: DurableObjectStateLike = {
            storage: { sql },
            acceptWebSocket(ws: WebSocket) {
              sockets.push(ws as unknown as MockWebSocket);
            },
            getWebSockets() {
              return sockets.filter((s) => s.readyState === 1) as unknown as WebSocket[];
            },
          };
          const doObj = new DeviceBridgeDO(state, env);
          entry = { doObj, sql, sockets };
          instances.set(key, entry);
        }
        return {
          fetch: (req: Request) => entry!.doObj.fetch(req),
        } as unknown as DurableObjectStub;
      },
    } as unknown as DurableObjectNamespace,
  };

  return { env, instances };
}

async function pkceChallenge(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
  let bin = '';
  for (const b of new Uint8Array(digest)) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

test('extractDeviceIdFromToken resolves deviceId in O(1) across all token prefixes', () => {
  assert.equal(extractDeviceIdFromToken('navai_live_dev99ab_0123456789abcdef0123456789abcdef'), 'dev99ab');
  assert.equal(extractDeviceIdFromToken('navai_oat_dev99ab_0123456789abcdef0123456789abcdef'), 'dev99ab');
  assert.equal(extractDeviceIdFromToken('navai_cid_dev99ab_0123456789abcdef'), 'dev99ab');
  assert.equal(extractDeviceIdFromToken('invalid_token'), null);
});

test('Full E2E: Connector Create -> MCP 10 Tools -> OAuth 2.1 PKCE -> Sarvam REST -> Instant Terminate -> Zero PII', async () => {
  const { env, instances } = createHarness('5');
  const deviceId = 'dev1234567890ab';
  const deviceSecret = 'super_secret_device_key_998877665544';

  // 1. Health & OpenAPI 3.1.0 & RFC 8414 discovery
  const healthRes = await worker.fetch(new Request('https://bridge.navai.test/health'), env);
  assert.equal(healthRes.status, 200);
  const healthJson = (await healthRes.json()) as Record<string, unknown>;
  assert.equal(healthJson.firebase, 'none (0% Firebase)');

  const openApiRes = await worker.fetch(new Request('https://bridge.navai.test/openapi.json'), env);
  assert.equal(openApiRes.status, 200);
  const openApi = (await openApiRes.json()) as { openapi: string; paths: Record<string, unknown> };
  assert.equal(openApi.openapi, '3.1.0');
  assert.ok(Object.keys(openApi.paths).length >= 32, 'OpenAPI spec must expose all 32 navai_* tools');
  assert.ok(openApi.paths['/api/v1/browser/inspect-screen']);
  assert.ok(openApi.paths['/api/v1/browser/execute-step-plan']);

  // 2. Create permanent connector from Android phone
  const createRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/create', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Device-Id': deviceId,
        'X-Device-Secret': deviceSecret,
      },
      body: JSON.stringify({ label: 'Sarvam Samvaad', modelHint: 'Sarvam AI' }),
    }),
    env
  );
  assert.equal(createRes.status, 201);
  const created = (await createRes.json()) as {
    id: string;
    bearerToken: string;
    oauthClientId: string;
    oauthClientSecret: string;
    mcpUrl: string;
    mcpUrlShort: string;
  };
  assert.ok(created.bearerToken.startsWith(`navai_live_${deviceId}_`));
  assert.ok(created.oauthClientId.startsWith(`navai_cid_${deviceId}_`));
  assert.ok(created.oauthClientSecret.startsWith('navai_csec_'));
  assert.equal(created.mcpUrlShort, 'https://bridge.navai.test/mcp');

  // 3. When phone is offline, Sarvam REST returns graceful 503 offline guidance
  const offlineRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({}),
    }),
    env
  );
  assert.equal(offlineRes.status, 503);
  const offlineBody = (await offlineRes.json()) as { offline: boolean; error: string };
  assert.equal(offlineBody.offline, true);
  assert.match(offlineBody.error, /offline/i);

  // 4. Attach simulated live Android phone WebSocket
  const entry = instances.get(deviceId)!;
  const mockPhoneWs = new MockWebSocket((raw) => {
    const msg = JSON.parse(raw);
    if (msg.type === 'tool_call') {
      void entry.doObj.webSocketMessage(
        mockPhoneWs as unknown as WebSocket,
        JSON.stringify({
          type: 'tool_result',
          callId: msg.callId,
          ok: true,
          result: {
            url: 'https://serviceonline.bihar.gov.in/form-page-1',
            title: 'RTPS Bihar Form',
            step: 'Step 1 of 2',
            applicantNameNotStored: 'Pravej Test',
          },
        })
      );
    }
  });
  entry.sockets.push(mockPhoneWs);

  // 5. MCP initialize + tools/list + tools/call
  const listRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/mcp', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'tools/list' }),
    }),
    env
  );
  assert.equal(listRes.status, 200);
  const listJson = (await listRes.json()) as { result: { tools: { name: string }[] } };
  assert.equal(listJson.result.tools.length, 32);

  const callRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/mcp', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        jsonrpc: '2.0',
        id: 2,
        method: 'tools/call',
        params: { name: 'browser_get_screen_state', arguments: {} },
      }),
    }),
    env
  );
  assert.equal(callRes.status, 200);
  const callJson = (await callRes.json()) as { result: { content: { text: string }[] } };
  assert.match(callJson.result.content[0].text, /RTPS Bihar Form/);

  // 6. Full OAuth 2.1 PKCE flow (register -> authorize -> token -> MCP call with OAuth access token)
  const regRes = await worker.fetch(
    new Request(`https://bridge.navai.test/oauth/register?deviceId=${deviceId}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ client_name: 'ChatGPT', redirect_uris: ['https://chat.openai.com/aip/callback'] }),
    }),
    env
  );
  assert.equal(regRes.status, 201);
  const { client_id: clientId } = (await regRes.json()) as { client_id: string };

  const verifier = 'navai_pkce_verifier_1234567890_abcdefghijklmnopqrstuvwxyz';
  const challenge = await pkceChallenge(verifier);
  const authForm = new URLSearchParams({
    client_id: clientId,
    redirect_uri: 'https://chat.openai.com/aip/callback',
    state: 'xyz123',
    code_challenge: challenge,
    code_challenge_method: 'S256',
    bearer_token: created.bearerToken,
  });
  const authRes = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/authorize', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: authForm.toString(),
    }),
    env
  );
  assert.equal(authRes.status, 302);
  const redirectUrl = new URL(authRes.headers.get('Location')!);
  const authCode = redirectUrl.searchParams.get('code')!;
  assert.ok(authCode.startsWith(`navai_code_${deviceId}_`));

  const tokenRes = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'authorization_code',
        code: authCode,
        code_verifier: verifier,
        redirect_uri: 'https://chat.openai.com/aip/callback',
      }).toString(),
    }),
    env
  );
  assert.equal(tokenRes.status, 200);
  const tokenJson = (await tokenRes.json()) as { access_token: string; refresh_token: string };
  assert.ok(tokenJson.access_token.startsWith(`navai_oat_${deviceId}_`));

  // Call Sarvam REST via OAuth Access Token
  const sarvamRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${tokenJson.access_token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({}),
    }),
    env
  );
  assert.equal(sarvamRes.status, 200);
  const sarvamJson = (await sarvamRes.json()) as { ok: boolean; data: { title: string } };
  assert.equal(sarvamJson.ok, true);
  assert.equal(sarvamJson.data.title, 'RTPS Bihar Form');

  // 7. Verify ZERO PII anywhere in SQLite tables!
  const dump = JSON.stringify(entry.sql.tables);
  assert.equal(dump.includes('Pravej Test'), false, 'Zero PII must ever touch SQLite');
  assert.equal(dump.includes('serviceonline.bihar.gov.in'), false, 'Zero URLs must ever touch SQLite');

  // 8. Instant Terminate revokes BOTH Bearer Token AND OAuth Access Token immediately (401)
  const termRes = await worker.fetch(
    new Request(`https://bridge.navai.test/api/device/connectors/${created.id}`, {
      method: 'DELETE',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  assert.equal(termRes.status, 200);

  const afterTermBearer = await worker.fetch(
    new Request('https://bridge.navai.test/api/mcp', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ jsonrpc: '2.0', id: 3, method: 'tools/list' }),
    }),
    env
  );
  assert.equal(afterTermBearer.status, 401);
  const afterTermBody = (await afterTermBearer.json()) as { error?: string; terminatedForever?: boolean };
  assert.equal(afterTermBody.error, 'authorization_required');
  assert.equal(afterTermBody.terminatedForever, true);

  const afterTermOAuth = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${tokenJson.access_token}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({}),
    }),
    env
  );
  assert.equal(afterTermOAuth.status, 401);

  const afterTermRefresh = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'refresh_token',
        refresh_token: tokenJson.refresh_token,
      }).toString(),
    }),
    env
  );
  assert.equal(afterTermRefresh.status, 401);

  const afterTermClientCreds = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'client_credentials',
        client_id: created.oauthClientId,
        client_secret: created.oauthClientSecret,
      }).toString(),
    }),
    env
  );
  assert.equal(afterTermClientCreds.status, 401);

  const afterListRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/list', {
      method: 'GET',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  assert.equal(afterListRes.status, 200);
  const afterListJson = (await afterListRes.json()) as { connectors: unknown[] };
  assert.equal(afterListJson.connectors.length, 0);

  const pingRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/ping', {
      method: 'GET',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  assert.equal(pingRes.status, 200);
  const pingJson = (await pingRes.json()) as { ok: boolean; version: string };
  assert.equal(pingJson.ok, true);
  assert.equal(pingJson.version, '1.4.0');
});

test('Daily Fair-Use Rate Limiter returns 429 once limit is exceeded', async () => {
  const { env, instances } = createHarness('2');
  const deviceId = 'devratelimit01';
  const deviceSecret = 'rate_limit_secret_key_00112233445566';

  const createRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
      body: JSON.stringify({ label: 'Claude', modelHint: 'Claude' }),
    }),
    env
  );
  const { bearerToken } = (await createRes.json()) as { bearerToken: string };
  const entry = instances.get(deviceId)!;
  const mockWs = new MockWebSocket((raw) => {
    const msg = JSON.parse(raw);
    if (msg.type === 'tool_call') {
      void entry.doObj.webSocketMessage(
        mockWs as unknown as WebSocket,
        JSON.stringify({ type: 'tool_result', callId: msg.callId, ok: true, result: { ok: true } })
      );
    }
  });
  entry.sockets.push(mockWs);

  for (let i = 0; i < 2; i++) {
    const res = await worker.fetch(
      new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
        method: 'POST',
        headers: { Authorization: `Bearer ${bearerToken}`, 'Content-Type': 'application/json' },
        body: '{}',
      }),
      env
    );
    assert.equal(res.status, 200);
  }

  const third = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${bearerToken}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(third.status, 429);
});

test('OAuth Client ID/Secret (Basic & Post), Token Rotation, and connectedAt lifecycle', async () => {
  const { env, instances } = createHarness('20');
  const deviceId = 'devrotatetest01';
  const deviceSecret = 'rotate_secret_key_001122334455667788';

  const createRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
      body: JSON.stringify({ label: 'ChatGPT Pro', modelHint: 'ChatGPT' }),
    }),
    env
  );
  assert.equal(createRes.status, 201);
  const created = (await createRes.json()) as {
    id: string;
    bearerToken: string;
    oauthClientId: string;
    oauthClientSecret: string;
  };

  // Attach mock phone socket
  const entry = instances.get(deviceId)!;
  const mockWs = new MockWebSocket((raw) => {
    const msg = JSON.parse(raw);
    if (msg.type === 'tool_call') {
      void entry.doObj.webSocketMessage(
        mockWs as unknown as WebSocket,
        JSON.stringify({ type: 'tool_result', callId: msg.callId, ok: true, result: { step: 'ok' } })
      );
    }
  });
  entry.sockets.push(mockWs);

  // 1. Exchange client_id + client_secret via HTTP Basic Auth (client_secret_basic)
  const basicAuth = btoa(`${created.oauthClientId}:${created.oauthClientSecret}`);
  const ccRes = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/token', {
      method: 'POST',
      headers: {
        Authorization: `Basic ${basicAuth}`,
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body: new URLSearchParams({ grant_type: 'client_credentials' }).toString(),
    }),
    env
  );
  assert.equal(ccRes.status, 200);
  const ccJson = (await ccRes.json()) as { access_token: string };
  assert.ok(ccJson.access_token.startsWith(`navai_oat_${deviceId}_`));

  // Wrong secret must return 401
  const badRes = await worker.fetch(
    new Request('https://bridge.navai.test/oauth/token', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'client_credentials',
        client_id: created.oauthClientId,
        client_secret: 'navai_csec_wrongsecret0000',
      }).toString(),
    }),
    env
  );
  assert.equal(badRes.status, 401);

  // 2. Make a call and verify connectedAt + totalCalls are recorded in list
  const callRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${ccJson.access_token}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(callRes.status, 200);

  const listRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/list', {
      method: 'GET',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  const listJson = (await listRes.json()) as {
    connectors: Array<{ id: string; connectedAt: number | null; totalCalls: number; oauthClientId: string }>;
  };
  assert.equal(listJson.connectors[0].totalCalls, 1);
  assert.ok(listJson.connectors[0].connectedAt !== null);
  assert.equal(listJson.connectors[0].oauthClientId, created.oauthClientId);

  // 3. Rotate Bearer Token -> old Bearer & old OAuth access token both fail (401), new Bearer succeeds (200)
  const rotRes = await worker.fetch(
    new Request(`https://bridge.navai.test/api/device/connectors/${created.id}/rotate`, {
      method: 'POST',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  assert.equal(rotRes.status, 200);
  const rotJson = (await rotRes.json()) as { bearerToken: string };
  assert.notEqual(rotJson.bearerToken, created.bearerToken);

  const oldBearerCheck = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(oldBearerCheck.status, 401);

  const oldOAuthCheck = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${ccJson.access_token}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(oldOAuthCheck.status, 401);

  const newBearerCheck = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${rotJson.bearerToken}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(newBearerCheck.status, 200);
});

test('MCP initialize stamps connectedAt without tool call and revoke aborts in-flight call immediately', async () => {
  const { env, instances } = createHarness('20');
  const deviceId = 'devhandshakerev01';
  const deviceSecret = 'handshake_revoke_secret_1234567890';

  const createRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/create', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
      body: JSON.stringify({ label: 'Grok Live', modelHint: 'Grok AI' }),
    }),
    env
  );
  const created = (await createRes.json()) as { id: string; bearerToken: string };

  // MCP initialize stamps connectedAt even while totalCalls === 0
  const initRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/mcp', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ jsonrpc: '2.0', id: 1, method: 'initialize', params: {} }),
    }),
    env
  );
  assert.equal(initRes.status, 200);

  const listRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/list', {
      method: 'GET',
      headers: { 'X-Device-Id': deviceId, 'X-Device-Secret': deviceSecret },
    }),
    env
  );
  const listJson = (await listRes.json()) as {
    connectors: Array<{ connectedAt: number | null; totalCalls: number }>;
  };
  assert.ok(listJson.connectors[0].connectedAt !== null);
  assert.equal(listJson.connectors[0].totalCalls, 0);

  // Attach socket that sends revoke instead of tool_result
  const entry = instances.get(deviceId)!;
  const mockWs = new MockWebSocket((raw) => {
    const msg = JSON.parse(raw);
    if (msg.type === 'tool_call') {
      void entry.doObj.webSocketMessage(mockWs as unknown as WebSocket, JSON.stringify({ type: 'revoke' }));
    }
  });
  entry.sockets.push(mockWs);

  const abortedRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/get_screen_state', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: '{}',
    }),
    env
  );
  assert.equal(abortedRes.status, 502);
  const abortedJson = (await abortedRes.json()) as { error: string };
  assert.match(abortedJson.error, /Emergency STOP/i);
  assert.equal(mockWs.readyState, 3);
});

test('v1.4.0 Offline Queue holds request until device reconnects & never auto-retries write tools', async () => {
  const { env, instances } = createHarness('50');
  const deviceId = 'devqueue12345678';
  const deviceSecret = 'queue_secret_key_998877665544';

  const createRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/device/connectors/create', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'X-Device-Id': deviceId,
        'X-Device-Secret': deviceSecret,
      },
      body: JSON.stringify({ label: 'Queue Test Agent', modelHint: 'Claude' }),
    }),
    env
  );
  const created = (await createRes.json()) as { id: string; bearerToken: string };
  const entry = instances.get(deviceId)!;

  // 1. Call read-only navai_inspect_screen while device is temporarily offline (0 sockets)
  const queuedPromise = worker.fetch(
    new Request('https://bridge.navai.test/api/mcp', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        jsonrpc: '2.0',
        id: 10,
        method: 'tools/call',
        params: { name: 'navai_inspect_screen', arguments: {} },
      }),
    }),
    env
  );

  // 2. Simulate browser reconnecting 250ms later
  setTimeout(() => {
    const ws = new MockWebSocket((raw) => {
      const msg = JSON.parse(raw);
      if (msg.type === 'tool_call') {
        void entry.doObj.webSocketMessage(
          ws as unknown as WebSocket,
          JSON.stringify({
            type: 'tool_result',
            callId: msg.callId,
            ok: true,
            result: { title: 'Recovered After Offline Queue' },
          })
        );
      }
    });
    entry.sockets.push(ws);
    // Notify any waiter polling getWebSockets()
    void entry.doObj.webSocketMessage(ws as unknown as WebSocket, JSON.stringify({ type: 'ping' }));
  }, 250);

  const queuedRes = await queuedPromise;
  assert.equal(queuedRes.status, 200);
  const queuedJson = (await queuedRes.json()) as { result: { content: { text: string }[] } };
  assert.match(queuedJson.result.content[0].text, /Recovered After Offline Queue/);

  // 3. Verify write tool (navai_click_target) does NOT auto-retry if socket drops mid-flight
  let clickAttempts = 0;
  entry.sockets.length = 0;
  const flakyWriteWs = new MockWebSocket((raw) => {
    const msg = JSON.parse(raw);
    if (msg.type === 'tool_call') {
      clickAttempts += 1;
      flakyWriteWs.close();
      void entry.doObj.webSocketClose(flakyWriteWs as unknown as WebSocket, 1006, 'drop', false);
    }
  });
  entry.sockets.push(flakyWriteWs);

  const writeRes = await worker.fetch(
    new Request('https://bridge.navai.test/api/v1/browser/click_target', {
      method: 'POST',
      headers: { Authorization: `Bearer ${created.bearerToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ navaiId: 'n1' }),
    }),
    env
  );
  assert.equal(writeRes.status, 502);
  assert.equal(clickAttempts, 1, 'Write tools must NEVER be auto-retried after a socket drop');
});

