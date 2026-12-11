import {
  SessionRelayDO,
  extractBearerOrQueryToken,
  generatePairingCode,
  generateSessionToken,
} from './sessionRelay';

export { SessionRelayDO };

interface Env {
  SESSION_RELAY: {
    idFromName(name: string): unknown;
    get(id: unknown): { fetch(request: Request): Promise<Response> };
  };
}

function corsHeaders(request: Request): HeadersInit {
  const origin = request.headers.get('Origin');
  return {
    ...(origin ? { 'Access-Control-Allow-Origin': origin, Vary: 'Origin' } : {}),
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Authorization, Content-Type, Mcp-Session-Id',
    'Cache-Control': 'no-store',
  };
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeaders(request) });
    }

    // Health check endpoint (zero PII, no secrets)
    if (url.pathname === '/' || url.pathname === '/health') {
      return new Response(
        JSON.stringify({
          service: 'NavAI Stateless MCP Relay',
          status: 'ok',
          privacy: 'stateless-ram-only-zero-pii',
          tier: 'cloudflare-workers-free',
        }),
        {
          status: 200,
          headers: { 'Content-Type': 'application/json', ...corsHeaders(request) },
        }
      );
    }

    // Phone browser creates/connects to an ephemeral Durable Object session keyed by token
    if (url.pathname === '/ws/device') {
      const token = generateSessionToken();
      const code = generatePairingCode();
      const doId = env.SESSION_RELAY.idFromName(token);
      const stub = env.SESSION_RELAY.get(doId);

      const forwardUrl = new URL(request.url);
      forwardUrl.searchParams.set('token', token);
      forwardUrl.searchParams.set('code', code);

      return stub.fetch(new Request(forwardUrl.toString(), request));
    }

    // External AI client calls /mcp?session=<token> or Authorization: Bearer <token>
    if (url.pathname === '/mcp') {
      const token = extractBearerOrQueryToken(request, url);
      if (!token || token.length < 32) {
        return new Response(
          JSON.stringify({
            jsonrpc: '2.0',
            id: null,
            error: { code: -32001, message: 'Unauthorized: missing or invalid MCP session token' },
          }),
          {
            status: 401,
            headers: { 'Content-Type': 'application/json', ...corsHeaders(request) },
          }
        );
      }

      const doId = env.SESSION_RELAY.idFromName(token);
      const stub = env.SESSION_RELAY.get(doId);
      const response = await stub.fetch(request);

      const headers = new Headers(response.headers);
      for (const [k, v] of Object.entries(corsHeaders(request))) {
        headers.set(k, v);
      }
      return new Response(response.body, { status: response.status, headers });
    }

    return new Response(JSON.stringify({ error: 'Not found' }), {
      status: 404,
      headers: { 'Content-Type': 'application/json', ...corsHeaders(request) },
    });
  },
};
