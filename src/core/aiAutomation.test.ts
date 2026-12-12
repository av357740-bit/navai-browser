import test from 'node:test';
import assert from 'node:assert/strict';
import {
  addCosmeticBlockRule,
  createConnectorRecord,
  createCustomApiProfile,
  hydrateConnectorUrls,
  normalizeAndValidateHttpsHost,
  removeConnectorAndReassignDefault,
  renameConnectorRecord,
  rotateConnectorTokenRecord,
  splitConnectorsByLiveState,
} from './aiAutomation';

test('normalizeAndValidateHttpsHost validates public HTTPS and wildcard domains cleanly', () => {
  assert.deepEqual(normalizeAndValidateHttpsHost('https://api.sarvam.ai/v1/chat'), {
    ok: true,
    host: 'api.sarvam.ai',
  });
  assert.deepEqual(normalizeAndValidateHttpsHost('*.example.com'), {
    ok: true,
    host: '*.example.com',
  });
  assert.equal(normalizeAndValidateHttpsHost('localhost:3000').ok, false);
  assert.equal(normalizeAndValidateHttpsHost('192.168.1.5').ok, false);
  assert.equal(normalizeAndValidateHttpsHost('invalid host').ok, false);
});

test('createCustomApiProfile masks token and enforces required fields', () => {
  const missing = createCustomApiProfile({
    name: '',
    apiHost: 'api.x.ai',
    authMethod: 'Bearer Token',
    token: 'sk-live-1234567890',
    useInMyChats: true,
  });
  assert.equal(missing.ok, false);

  const valid = createCustomApiProfile({
    name: 'Grok xAI',
    description: 'Real-time Grok automation endpoint',
    apiHost: 'https://api.x.ai',
    authMethod: 'Bearer Token',
    token: 'xai-live-secret-9876',
    useInMyChats: true,
  });
  assert.equal(valid.ok, true);
  if (valid.ok) {
    assert.equal(valid.profile.apiHost, 'api.x.ai');
    assert.equal(valid.profile.tokenPreview.includes('••••••••'), true);
    assert.equal(valid.profile.tokenPreview.includes('secret'), false);
  }
});

test('splitConnectorsByLiveState separates awaiting credentials from connected live AIs', () => {
  const awaiting = createConnectorRecord('https://bridge.workers.dev', 'Grok AI', 'Grok AI', false);
  const live = createConnectorRecord('https://bridge.workers.dev', 'Sarvam AI', 'Sarvam AI', true);

  const split = splitConnectorsByLiveState([awaiting, live]);
  assert.equal(split.connectedModels.length, 1);
  assert.equal(split.connectedModels[0].id, live.id);
  assert.equal(split.awaitingHandshake.length, 1);
  assert.equal(split.awaitingHandshake[0].id, awaiting.id);
});

test('removeConnectorAndReassignDefault permanently deletes connector and updates default', () => {
  const first = createConnectorRecord('https://bridge.workers.dev', 'Sarvam AI', 'Sarvam AI', true);
  const second = createConnectorRecord('https://bridge.workers.dev', 'Grok AI', 'Grok AI', true);

  const next = removeConnectorAndReassignDefault([first, second], first.id, first.id);
  assert.equal(next.connectors.length, 1);
  assert.equal(next.connectors[0].id, second.id);
  assert.equal(next.defaultConnectorId, second.id);
});

test('hydrateConnectorUrls, rotateConnectorTokenRecord, renameConnectorRecord, and addCosmeticBlockRule work deterministically', () => {
  const base = createConnectorRecord('https://bridge.workers.dev/', 'Grok AI', 'Grok AI', true);
  const hydrated = hydrateConnectorUrls(base, 'https://custom.workers.dev/');
  assert.equal(hydrated.mcpUrlShort, 'https://custom.workers.dev/api/mcp');
  assert.equal(hydrated.sarvamRestBaseUrl, 'https://custom.workers.dev/api/v1/browser');
  assert.equal(hydrated.openApiUrl, 'https://custom.workers.dev/openapi.json');
  assert.equal(hydrated.mcpUrlWithKey.startsWith('https://custom.workers.dev/api/mcp?key='), true);

  const rotated = rotateConnectorTokenRecord(base, 'https://bridge.workers.dev');
  assert.notEqual(rotated.bearerToken, base.bearerToken);
  assert.equal(rotated.mcpUrlWithKey.includes(rotated.bearerToken), true);

  const renamed = renameConnectorRecord([rotated], rotated.id, 'Grok Form Agent');
  assert.equal(renamed[0].label, 'Grok Form Agent');

  const rules1 = addCosmeticBlockRule([], 'serviceonline.bihar.gov.in', 'section:Notice');
  const rules2 = addCosmeticBlockRule(rules1, 'SERVICEONLINE.BIHAR.GOV.IN', 'section:Notice');
  assert.equal(rules2.length, 1);
});
