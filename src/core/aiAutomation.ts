export type AiPresetId = 'Sarvam AI' | 'ChatGPT' | 'Claude' | 'Gemini' | 'Grok AI' | 'Cursor';

export type CustomApiAuthMethod = 'Bearer Token' | 'Basic Authentication Header' | 'Custom Header';

export interface AiConnectorRecord {
  id: string;
  label: string;
  modelHint: AiPresetId | string;
  bearerToken: string;
  oauthClientId: string;
  oauthClientSecret: string;
  mcpUrl: string;
  mcpUrlShort: string;
  mcpUrlWithKey: string;
  openApiSpecUrl: string;
  openApiUrl: string;
  sarvamRestBaseUrl: string;
  status: 'ACTIVE';
  createdAt: number;
  connectedAt: number | null;
  lastUsedAt: number | null;
  totalCalls: number;
}

export interface CustomApiProfile {
  id: string;
  name: string;
  description: string;
  apiHost: string;
  authMethod: CustomApiAuthMethod;
  headerName: string;
  tokenPreview: string;
  useInMyChats: boolean;
  createdAt: number;
}

export interface CosmeticBlockRule {
  host: string;
  selector: string;
}

export interface SharedAiAutomationState {
  bridgeUrl: string;
  bridgeReachable: boolean | null;
  isTestingBridge: boolean;
  bridgeTestMessage: string | null;
  connectors: AiConnectorRecord[];
  defaultConnectorId: string;
  customApis: CustomApiProfile[];
  customCosmeticRules: CosmeticBlockRule[];
}

export const AI_PRESETS: AiPresetId[] = [
  'Sarvam AI',
  'ChatGPT',
  'Claude',
  'Gemini',
  'Grok AI',
  'Cursor',
];

export const DEFAULT_BRIDGE_ORIGIN = 'https://navai-mcp-bridge.workers.dev';

const DEVICE_IDENTITY_KEY = 'navai_web_device_identity_v1';

export interface WebDeviceIdentity {
  deviceId: string;
  deviceSecret: string;
}

function randomHex(length: number): string {
  let out = '';
  while (out.length < length) {
    out += Math.random().toString(16).slice(2);
  }
  return out.slice(0, length);
}

export function getOrCreateWebDeviceIdentity(): WebDeviceIdentity {
  if (typeof window !== 'undefined' && window.localStorage) {
    try {
      const raw = window.localStorage.getItem(DEVICE_IDENTITY_KEY);
      if (raw) {
        const parsed = JSON.parse(raw) as Partial<WebDeviceIdentity>;
        if (parsed.deviceId && parsed.deviceSecret) {
          return { deviceId: parsed.deviceId, deviceSecret: parsed.deviceSecret };
        }
      }
      const created: WebDeviceIdentity = {
        deviceId: `dev_web_${randomHex(10)}`,
        deviceSecret: `dsec_${randomHex(32)}`,
      };
      window.localStorage.setItem(DEVICE_IDENTITY_KEY, JSON.stringify(created));
      return created;
    } catch {
      // Fallback when storage is unavailable
    }
  }
  return {
    deviceId: `dev_web_${randomHex(10)}`,
    deviceSecret: `dsec_${randomHex(32)}`,
  };
}

export function normalizeAndValidateHttpsHost(
  rawHost: string
): { ok: true; host: string } | { ok: false; error: string } {
  const clean = rawHost
    .trim()
    .replace(/^https?:\/\//i, '')
    .split('/')[0]
    .toLowerCase();

  if (!clean || clean.includes(' ') || !clean.includes('.')) {
    return {
      ok: false,
      error: 'Public HTTPS host only. Use *.example.com for subdomains.',
    };
  }

  const bare = clean.replace(/^\*\./, '');
  if (
    bare === 'localhost' ||
    bare.startsWith('127.') ||
    bare.startsWith('10.') ||
    bare.startsWith('192.168.')
  ) {
    return {
      ok: false,
      error: 'Public HTTPS host only (localhost/private IPs not allowed).',
    };
  }

  return { ok: true, host: clean };
}

export function maskTokenPreview(rawToken: string): string {
  const clean = rawToken.trim();
  if (clean.length <= 8) return '••••••••';
  return `${clean.slice(0, 4)}••••••••${clean.slice(-4)}`;
}

export function createCustomApiProfile(input: {
  name: string;
  description?: string;
  apiHost: string;
  authMethod: CustomApiAuthMethod;
  headerName?: string;
  token: string;
  useInMyChats: boolean;
}): { ok: true; profile: CustomApiProfile } | { ok: false; error: string } {
  const name = input.name.trim();
  const token = input.token.trim();
  if (!name) return { ok: false, error: 'Name is required.' };
  if (!token) return { ok: false, error: 'Token is required.' };

  const hostResult = normalizeAndValidateHttpsHost(input.apiHost);
  if (!hostResult.ok) return hostResult;

  return {
    ok: true,
    profile: {
      id: `api-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 6)}`,
      name,
      description: (input.description || '').trim(),
      apiHost: hostResult.host,
      authMethod: input.authMethod,
      headerName:
        input.authMethod === 'Custom Header'
          ? (input.headerName || 'X-API-Key').trim() || 'X-API-Key'
          : 'Authorization',
      tokenPreview: maskTokenPreview(token),
      useInMyChats: input.useInMyChats,
      createdAt: Date.now(),
    },
  };
}

export function isLiveConnectedConnector(connector: AiConnectorRecord): boolean {
  return (
    connector.status === 'ACTIVE' &&
    (connector.totalCalls > 0 || connector.connectedAt !== null || connector.lastUsedAt !== null)
  );
}

export function splitConnectorsByLiveState(connectors: AiConnectorRecord[]): {
  connectedModels: AiConnectorRecord[];
  awaitingHandshake: AiConnectorRecord[];
} {
  const connectedModels: AiConnectorRecord[] = [];
  const awaitingHandshake: AiConnectorRecord[] = [];
  for (const c of connectors) {
    if (isLiveConnectedConnector(c)) {
      connectedModels.push(c);
    } else {
      awaitingHandshake.push(c);
    }
  }
  return { connectedModels, awaitingHandshake };
}

export function removeConnectorAndReassignDefault(
  connectors: AiConnectorRecord[],
  defaultConnectorId: string,
  targetId: string
): { connectors: AiConnectorRecord[]; defaultConnectorId: string } {
  const next = connectors.filter((c) => c.id !== targetId);
  const { connectedModels } = splitConnectorsByLiveState(next);
  const nextDefault =
    defaultConnectorId === targetId
      ? connectedModels[0]?.id || ''
      : connectedModels.some((c) => c.id === defaultConnectorId)
        ? defaultConnectorId
        : connectedModels[0]?.id || '';
  return { connectors: next, defaultConnectorId: nextDefault };
}

export function hydrateConnectorUrls(
  connector: AiConnectorRecord,
  bridgeOrigin: string
): AiConnectorRecord {
  const cleanOrigin = (bridgeOrigin || DEFAULT_BRIDGE_ORIGIN).trim().replace(/\/+$/, '');
  const mcpUrlShort = `${cleanOrigin}/api/mcp`;
  const openApiUrl = `${cleanOrigin}/openapi.json`;
  const sarvamRestBaseUrl = `${cleanOrigin}/api/v1/browser`;
  return {
    ...connector,
    mcpUrl: mcpUrlShort,
    mcpUrlShort,
    mcpUrlWithKey: `${mcpUrlShort}?key=${connector.bearerToken}`,
    openApiSpecUrl: openApiUrl,
    openApiUrl,
    sarvamRestBaseUrl,
  };
}

export function rotateConnectorTokenRecord(
  connector: AiConnectorRecord,
  bridgeOrigin: string
): AiConnectorRecord {
  const freshToken = `navai_live_${randomHex(20)}`;
  return hydrateConnectorUrls(
    {
      ...connector,
      bearerToken: freshToken,
    },
    bridgeOrigin
  );
}

export function renameConnectorRecord(
  connectors: AiConnectorRecord[],
  id: string,
  newLabel: string
): AiConnectorRecord[] {
  const clean = newLabel.trim();
  if (!clean) return connectors;
  return connectors.map((c) => (c.id === id ? { ...c, label: clean } : c));
}

export function addCosmeticBlockRule(
  rules: CosmeticBlockRule[],
  host: string,
  selector: string
): CosmeticBlockRule[] {
  const cleanHost = host.trim().toLowerCase();
  const cleanSelector = selector.trim();
  if (!cleanHost || !cleanSelector) return rules;
  const exists = rules.some(
    (r) => r.host.toLowerCase() === cleanHost && r.selector === cleanSelector
  );
  if (exists) return rules;
  return [...rules, { host: cleanHost, selector: cleanSelector }];
}

export function createConnectorRecord(
  origin: string,
  label: string,
  modelHint: AiPresetId | string,
  markConnectedImmediately = false
): AiConnectorRecord {
  const cleanOrigin = (origin || DEFAULT_BRIDGE_ORIGIN).trim().replace(/\/+$/, '');
  const rnd = randomHex(16);
  const id = `conn_${rnd.slice(0, 8)}`;
  const token = `navai_live_dev88a9_${rnd}`;
  const now = Date.now();
  return hydrateConnectorUrls(
    {
      id,
      label: label.trim() || `${modelHint} Agent`,
      modelHint,
      bearerToken: token,
      oauthClientId: `navai_cid_dev88a9_${rnd.slice(0, 10)}`,
      oauthClientSecret: `navai_csec_${rnd}`,
      mcpUrl: `${cleanOrigin}/api/mcp`,
      mcpUrlShort: `${cleanOrigin}/api/mcp`,
      mcpUrlWithKey: `${cleanOrigin}/api/mcp?key=${token}`,
      openApiSpecUrl: `${cleanOrigin}/openapi.json`,
      openApiUrl: `${cleanOrigin}/openapi.json`,
      sarvamRestBaseUrl: `${cleanOrigin}/api/v1/browser`,
      status: 'ACTIVE',
      createdAt: now,
      connectedAt: markConnectedImmediately ? now : null,
      lastUsedAt: markConnectedImmediately ? now : null,
      totalCalls: markConnectedImmediately ? 1 : 0,
    },
    cleanOrigin
  );
}
