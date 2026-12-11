import test from 'node:test';
import assert from 'node:assert/strict';
import {
  StatelessSessionBridge,
  generatePairingCode,
  generateSessionToken,
} from '../src/sessionRelay';

test('MCP relay rejects missing or invalid session token with 401', async () => {
  const bridge = new StatelessSessionBridge();
  const sent: string[] = [];
  bridge.attachPhone({ send: (d) => sent.push(d), close: () => {} }, generateSessionToken(), generatePairingCode());

  const resMissing = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 1, method: 'tools/list' }, null);
  assert.equal(resMissing.status, 401);

  const resWrong = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 2, method: 'tools/list' }, 'invalid_token');
  assert.equal(resWrong.status, 401);
});

test('MCP relay handles initialize and tools/list with all 8 required NavAI tools', async () => {
  const bridge = new StatelessSessionBridge();
  const token = generateSessionToken();
  bridge.attachPhone({ send: () => {}, close: () => {} }, token, generatePairingCode());

  const initRes = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 1, method: 'initialize' }, token);
  assert.equal(initRes.status, 200);
  assert.equal((initRes.body.result as { serverInfo: { name: string } }).serverInfo.name, 'navai-browser-mcp');

  const listRes = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 2, method: 'tools/list' }, token);
  assert.equal(listRes.status, 200);
  const tools = (listRes.body.result as { tools: Array<{ name: string }> }).tools.map((t) => t.name);
  assert.deepEqual(tools, [
    'browser_get_active_tab',
    'browser_open_url',
    'browser_get_form_snapshot',
    'browser_fill_fields',
    'browser_select_dropdown',
    'browser_click_element',
    'browser_scroll_and_read',
    'browser_wait_for_human_step',
  ]);
});

test('MCP relay forwards tools/call over WebSocket to phone and returns tool result', async () => {
  const bridge = new StatelessSessionBridge();
  const token = generateSessionToken();

  bridge.attachPhone(
    {
      send: (raw) => {
        const msg = JSON.parse(raw);
        if (msg.type === 'tool_call') {
          bridge.handlePhoneMessage(
            JSON.stringify({
              type: 'tool_result',
              callId: msg.callId,
              ok: true,
              result: { url: 'https://serviceonline.bihar.gov.in', fieldsCount: 6 },
            })
          );
        }
      },
      close: () => {},
    },
    token,
    generatePairingCode()
  );

  const callRes = await bridge.handleMcpJsonRpc(
    {
      jsonrpc: '2.0',
      id: 99,
      method: 'tools/call',
      params: { name: 'browser_get_form_snapshot', arguments: { includeButtons: true } },
    },
    token
  );

  assert.equal(callRes.status, 200);
  const text = (callRes.body.result as { content: Array<{ text: string }> }).content[0].text;
  const parsed = JSON.parse(text);
  assert.equal(parsed.url, 'https://serviceonline.bihar.gov.in');
  assert.equal(parsed.fieldsCount, 6);
});

test('MCP relay revokes token immediately on emergency STOP and returns 401', async () => {
  const bridge = new StatelessSessionBridge();
  const token = generateSessionToken();
  bridge.attachPhone({ send: () => {}, close: () => {} }, token, generatePairingCode());

  bridge.handlePhoneMessage(JSON.stringify({ type: 'revoke' }));
  assert.equal(bridge.isConnected(), false);

  const afterStop = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 5, method: 'tools/list' }, token);
  assert.equal(afterStop.status, 401);
});

test('MCP relay rejects unknown tool names gracefully', async () => {
  const bridge = new StatelessSessionBridge();
  const token = generateSessionToken();
  bridge.attachPhone({ send: () => {}, close: () => {} }, token, generatePairingCode());

  const res = await bridge.handleMcpJsonRpc(
    {
      jsonrpc: '2.0',
      id: 7,
      method: 'tools/call',
      params: { name: 'browser_upload_file_secretly', arguments: {} },
    },
    token
  );
  assert.equal(res.status, 400);
  assert.ok(res.body.error?.message.includes('Unknown MCP tool'));
});

test('Universal Permanent MCP Link supports ON -> STOP (401 locked) -> ON reconnect on same device key', async () => {
  const { sanitizePersistentDeviceKey, deriveCodeFromKey } = await import('../src/sessionRelay');
  const universalKey = generateSessionToken();
  assert.equal(sanitizePersistentDeviceKey(universalKey), universalKey);
  assert.equal(sanitizePersistentDeviceKey('short'), null);
  assert.equal(sanitizePersistentDeviceKey('bad key with spaces!!'.repeat(2)), null);

  const code = deriveCodeFromKey(universalKey);
  assert.equal(code.length, 6);
  assert.equal(deriveCodeFromKey(universalKey), code);

  const bridge = new StatelessSessionBridge();
  // Connect #1
  bridge.attachPhone({ send: () => {}, close: () => {} }, universalKey, code);
  const res1 = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 1, method: 'tools/list' }, universalKey);
  assert.equal(res1.status, 200);

  // User turns bridge OFF (STOP) -> locked with 401
  bridge.handlePhoneMessage(JSON.stringify({ type: 'revoke' }));
  const resOff = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 2, method: 'tools/list' }, universalKey);
  assert.equal(resOff.status, 401);

  // User turns bridge ON again later -> SAME Universal MCP URL works immediately!
  bridge.attachPhone({ send: () => {}, close: () => {} }, universalKey, code);
  const res2 = await bridge.handleMcpJsonRpc({ jsonrpc: '2.0', id: 3, method: 'tools/list' }, universalKey);
  assert.equal(res2.status, 200);
});

