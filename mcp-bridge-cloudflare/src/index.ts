import { DeviceBridgeDO, Env } from './deviceBridgeDo';
import { buildOpenApiSpec } from './openApiSpec';

export { DeviceBridgeDO };

/**
 * Extracts deviceId in O(1) from prefixed tokens/IDs without any global lookup database:
 * - navai_live_<deviceId>_<secret>
 * - navai_cid_<deviceId>_<random>
 * - navai_code_<deviceId>_<random>
 * - navai_oat_<deviceId>_<random>
 * - navai_ort_<deviceId>_<random>
 */
export function extractDeviceIdFromToken(raw: string | null | undefined): string | null {
  if (!raw) return null;
  const trimmed = raw.trim();
  const match = trimmed.match(/^navai_(?:live|cid|code|oat|ort)_([a-zA-Z0-9-]+)_[a-f0-9]{12,}$/);
  return match ? match[1] : null;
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

function json(request: Request, body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      ...corsHeaders(request),
    },
  });
}

async function resolveDeviceId(request: Request, url: URL): Promise<string | null> {
  const fromHeader = request.headers.get('X-Device-Id')?.trim();
  if (fromHeader) return fromHeader;

  const fromQuery = url.searchParams.get('deviceId')?.trim();
  if (fromQuery) return fromQuery;

  const auth = request.headers.get('Authorization') || '';
  if (auth.toLowerCase().startsWith('bearer ')) {
    const id = extractDeviceIdFromToken(auth.slice(7));
    if (id) return id;
  } else if (auth.toLowerCase().startsWith('basic ')) {
    try {
      const decoded = atob(auth.slice(6).trim());
      const colonIdx = decoded.indexOf(':');
      if (colonIdx > 0) {
        const id = extractDeviceIdFromToken(decoded.slice(0, colonIdx));
        if (id) return id;
      }
    } catch {
      // ignore malformed basic header
    }
  }

  for (const param of ['key', 'session', 'client_id', 'code', 'refresh_token']) {
    const id = extractDeviceIdFromToken(url.searchParams.get(param));
    if (id) return id;
  }

  // For POST form/JSON OAuth authorize & token endpoints, inspect cloned body safely
  if (request.method === 'POST' && (url.pathname === '/oauth/authorize' || url.pathname === '/oauth/token')) {
    try {
      const cloned = request.clone();
      const ct = cloned.headers.get('Content-Type') || '';
      const raw = await cloned.text();
      if (ct.includes('application/json')) {
        const parsed = JSON.parse(raw) as Record<string, string>;
        for (const k of ['bearer_token', 'code', 'refresh_token', 'client_id']) {
          const id = extractDeviceIdFromToken(parsed[k]);
          if (id) return id;
        }
      } else {
        const params = new URLSearchParams(raw);
        for (const k of ['bearer_token', 'code', 'refresh_token', 'client_id']) {
          const id = extractDeviceIdFromToken(params.get(k));
          if (id) return id;
        }
      }
    } catch {
      // fall through
    }
  }

  return null;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    const path = url.pathname;

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders(request) });
    }

    // Health check
    if (path === '/' || path === '/health' || path === '/api/health') {
      return json(request, {
        service: 'NavAI Browser Live Automation Bridge',
        version: '1.4.0',
        status: 'ok',
        toolsCount: 32,
        offlineQueueSeconds: 60,
        firebase: 'none (0% Firebase)',
        privacy: 'zero-pii-sqlite-hibernation',
        endpoints: {
          mcp: `${url.origin}/api/mcp`,
          sarvamRest: `${url.origin}/api/v1/browser/{tool}`,
          openApi: `${url.origin}/openapi.json`,
          oauthDiscovery: `${url.origin}/.well-known/oauth-authorization-server`,
          ping: `${url.origin}/api/device/ping`,
        },
        architectedBy: 'Pravej Ahmad',
      });
    }

    // OpenAPI 3.1.0 Spec for Sarvam AI Custom API & OpenAPI Agents
    if (path === '/openapi.json') {
      return json(request, buildOpenApiSpec(url.origin));
    }

    // RFC 8414 OAuth 2.1 Authorization Server Metadata
    if (path === '/.well-known/oauth-authorization-server') {
      return json(request, {
        issuer: url.origin,
        authorization_endpoint: `${url.origin}/oauth/authorize`,
        token_endpoint: `${url.origin}/oauth/token`,
        registration_endpoint: `${url.origin}/oauth/register`,
        response_types_supported: ['code'],
        grant_types_supported: ['authorization_code', 'refresh_token', 'client_credentials'],
        code_challenge_methods_supported: ['S256'],
        token_endpoint_auth_methods_supported: ['none', 'client_secret_post', 'client_secret_basic'],
        scopes_supported: ['browser:automate'],
      });
    }

    // RFC 9728 OAuth Protected Resource Metadata
    if (path === '/.well-known/oauth-protected-resource') {
      return json(request, {
        resource: `${url.origin}/api/mcp`,
        authorization_servers: [url.origin],
        bearer_methods_supported: ['header', 'query'],
        scopes_supported: ['browser:automate'],
      });
    }

    // OAuth Dynamic Client Registration can happen before a deviceId is known
    if (path === '/oauth/register' && request.method === 'POST') {
      const deviceId = (await resolveDeviceId(request, url)) || 'universal';
      const stub = env.DEVICE_BRIDGE.get(env.DEVICE_BRIDGE.idFromName(deviceId));
      return stub.fetch(request);
    }

    // GET /oauth/authorize can also render the Cyan-Blue consent page before bearer token is entered
    if (path === '/oauth/authorize' && request.method === 'GET') {
      const deviceId = (await resolveDeviceId(request, url)) || 'universal';
      const stub = env.DEVICE_BRIDGE.get(env.DEVICE_BRIDGE.idFromName(deviceId));
      return stub.fetch(request);
    }

    const deviceId = await resolveDeviceId(request, url);
    if (!deviceId) {
      return json(
        request,
        {
          error: 'Unauthorized: missing or unrecognized NavAI connector token or deviceId',
        },
        401
      );
    }

    const stub = env.DEVICE_BRIDGE.get(env.DEVICE_BRIDGE.idFromName(deviceId));
    return stub.fetch(request);
  },
};
