import { MCP_PROTOCOL_VERSION, MCP_SERVER_INFO, MCP_TOOLS_SCHEMA } from './mcpToolsSchema';

export interface JsonRpcRequest {
  jsonrpc: '2.0';
  id?: string | number | null;
  method: string;
  params?: Record<string, unknown>;
}

export interface JsonRpcResponse {
  jsonrpc: '2.0';
  id: string | number | null;
  result?: unknown;
  error?: { code: number; message: string; data?: unknown };
}

export interface PhoneSocketLike {
  send(data: string): void;
  close(code?: number, reason?: string): void;
}

const SESSION_IDLE_TTL_MS = 30 * 60 * 1000; // 30 minutes auto-expiry
const TOOL_CALL_TIMEOUT_MS = 90 * 1000; // Allows time for human-in-the-loop Resume AI

/**
 * Constant-time string comparison to prevent timing side-channel token guesses.
 */
export function constantTimeEqual(a: string, b: string): boolean {
  if (!a || !b || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i += 1) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

export function generatePairingCode(): string {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = new Uint8Array(6);
  crypto.getRandomValues(bytes);
  let code = '';
  for (let i = 0; i < bytes.length; i += 1) {
    code += alphabet[bytes[i] % alphabet.length];
  }
  return code;
}

export function generateSessionToken(): string {
  const bytes = new Uint8Array(24);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
}

const PERSISTENT_KEY_RE = /^[a-zA-Z0-9_-]{32,96}$/;

export function sanitizePersistentDeviceKey(raw: string | null | undefined): string | null {
  if (!raw) return null;
  const trimmed = raw.trim();
  return PERSISTENT_KEY_RE.test(trimmed) ? trimmed : null;
}

export function deriveCodeFromKey(key: string): string {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  for (let i = 0; i < 6; i += 1) {
    const ch = key.charCodeAt((i * 5) % key.length) ^ (i * 31);
    code += alphabet[Math.abs(ch) % alphabet.length];
  }
  return code;
}

/**
 * Pure, 100% stateless in-memory MCP Session Bridge.
 * Used directly inside Cloudflare Durable Objects AND Node.js backup relay + unit tests.
 * ZERO logging of form values, ZERO disk persistence.
 */
export class StatelessSessionBridge {
  private phoneSocket: PhoneSocketLike | null = null;
  private sessionToken: string | null = null;
  private pairingCode: string | null = null;
  private lastActivityMs = 0;
  private pendingCalls = new Map<
    string,
    {
      resolve: (value: unknown) => void;
      reject: (reason: Error) => void;
      timer: ReturnType<typeof setTimeout>;
    }
  >();

  attachPhone(socket: PhoneSocketLike, sessionToken: string, pairingCode: string): void {
    this.detachPhone('Replaced by new device connection');
    this.phoneSocket = socket;
    this.sessionToken = sessionToken;
    this.pairingCode = pairingCode;
    this.lastActivityMs = Date.now();
  }

  detachPhone(reason = 'Phone disconnected'): void {
    for (const [, pending] of this.pendingCalls) {
      clearTimeout(pending.timer);
      pending.reject(new Error(reason));
    }
    this.pendingCalls.clear();
    if (this.phoneSocket) {
      try {
        this.phoneSocket.close(1000, reason);
      } catch {
        // Ignore already-closed socket
      }
    }
    this.phoneSocket = null;
    this.sessionToken = null;
    this.pairingCode = null;
  }

  isExpired(nowMs = Date.now()): boolean {
    if (!this.sessionToken) return true;
    return nowMs - this.lastActivityMs > SESSION_IDLE_TTL_MS;
  }

  isConnected(nowMs = Date.now()): boolean {
    return this.phoneSocket !== null && !this.isExpired(nowMs);
  }

  verifyToken(candidateToken: string | null | undefined, nowMs = Date.now()): boolean {
    if (!candidateToken || !this.sessionToken || this.isExpired(nowMs)) {
      if (this.isExpired(nowMs) && this.phoneSocket) {
        this.detachPhone('Session expired after 30 minutes of inactivity');
      }
      return false;
    }
    return constantTimeEqual(candidateToken, this.sessionToken);
  }

  getPairingInfo(): { pairingCode: string; expiresInSec: number } | null {
    if (!this.pairingCode || !this.sessionToken || this.isExpired()) return null;
    const remainingMs = Math.max(0, SESSION_IDLE_TTL_MS - (Date.now() - this.lastActivityMs));
    return { pairingCode: this.pairingCode, expiresInSec: Math.floor(remainingMs / 1000) };
  }

  handlePhoneMessage(rawText: string): void {
    this.lastActivityMs = Date.now();
    let msg: {
      type?: string;
      callId?: string;
      ok?: boolean;
      result?: unknown;
      error?: string;
    };
    try {
      msg = JSON.parse(rawText);
    } catch {
      return;
    }

    if (msg.type === 'ping') {
      this.phoneSocket?.send(JSON.stringify({ type: 'pong', ts: Date.now() }));
      return;
    }

    if (msg.type === 'revoke') {
      this.detachPhone('Revoked by user emergency STOP');
      return;
    }

    if (msg.type === 'tool_result' && msg.callId) {
      const pending = this.pendingCalls.get(msg.callId);
      if (!pending) return;
      this.pendingCalls.delete(msg.callId);
      clearTimeout(pending.timer);
      if (msg.ok === false) {
        pending.reject(new Error(msg.error || 'Browser tool execution failed'));
      } else {
        pending.resolve(msg.result);
      }
    }
  }

  async handleMcpJsonRpc(
    request: JsonRpcRequest,
    token: string | null | undefined
  ): Promise<{ status: number; body: JsonRpcResponse }> {
    const id = request.id ?? null;

    if (!this.verifyToken(token)) {
      return {
        status: 401,
        body: {
          jsonrpc: '2.0',
          id,
          error: { code: -32001, message: 'Unauthorized: invalid or expired MCP session token' },
        },
      };
    }

    this.lastActivityMs = Date.now();

    if (request.method === 'initialize') {
      return {
        status: 200,
        body: {
          jsonrpc: '2.0',
          id,
          result: {
            protocolVersion: MCP_PROTOCOL_VERSION,
            capabilities: { tools: { listChanged: false } },
            serverInfo: MCP_SERVER_INFO,
          },
        },
      };
    }

    if (request.method === 'notifications/initialized' || request.method === 'ping') {
      return {
        status: 200,
        body: { jsonrpc: '2.0', id, result: {} },
      };
    }

    if (request.method === 'tools/list') {
      return {
        status: 200,
        body: {
          jsonrpc: '2.0',
          id,
          result: { tools: MCP_TOOLS_SCHEMA },
        },
      };
    }

    if (request.method === 'tools/call') {
      if (!this.phoneSocket) {
        return {
          status: 503,
          body: {
            jsonrpc: '2.0',
            id,
            error: {
              code: -32002,
              message: 'Phone browser is disconnected. Tap Connect AI MCP in NavAI Browser.',
            },
          },
        };
      }

      const params = request.params ?? {};
      const toolName = typeof params.name === 'string' ? params.name : '';
      const toolArgs =
        params.arguments && typeof params.arguments === 'object' ? params.arguments : {};

      const isKnownTool = MCP_TOOLS_SCHEMA.some((t) => t.name === toolName);
      if (!isKnownTool) {
        return {
          status: 400,
          body: {
            jsonrpc: '2.0',
            id,
            error: { code: -32602, message: `Unknown MCP tool: ${toolName}` },
          },
        };
      }

      try {
        const toolPayload = await this.forwardToolCallToPhone(toolName, toolArgs);
        return {
          status: 200,
          body: {
            jsonrpc: '2.0',
            id,
            result: {
              content: [
                {
                  type: 'text',
                  text:
                    typeof toolPayload === 'string'
                      ? toolPayload
                      : JSON.stringify(toolPayload),
                },
              ],
            },
          },
        };
      } catch (err) {
        return {
          status: 200,
          body: {
            jsonrpc: '2.0',
            id,
            result: {
              isError: true,
              content: [
                {
                  type: 'text',
                  text: err instanceof Error ? err.message : 'Browser tool failed',
                },
              ],
            },
          },
        };
      }
    }

    return {
      status: 400,
      body: {
        jsonrpc: '2.0',
        id,
        error: { code: -32601, message: `Unsupported MCP method: ${request.method}` },
      },
    };
  }

  private forwardToolCallToPhone(toolName: string, args: unknown): Promise<unknown> {
    return new Promise((resolve, reject) => {
      if (!this.phoneSocket) {
        reject(new Error('Phone disconnected'));
        return;
      }

      const callId = generateSessionToken().slice(0, 16);
      const timer = setTimeout(() => {
        this.pendingCalls.delete(callId);
        reject(new Error(`Timed out waiting for phone browser response on ${toolName}`));
      }, TOOL_CALL_TIMEOUT_MS);

      this.pendingCalls.set(callId, { resolve, reject, timer });

      try {
        this.phoneSocket.send(
          JSON.stringify({
            type: 'tool_call',
            callId,
            name: toolName,
            arguments: args,
          })
        );
      } catch {
        clearTimeout(timer);
        this.pendingCalls.delete(callId);
        reject(new Error('Failed to send command to phone WebSocket'));
      }
    });
  }
}

/**
 * Cloudflare Durable Object wrapping StatelessSessionBridge (100% RAM-only, zero DB writes).
 */
export class SessionRelayDO {
  private readonly bridge = new StatelessSessionBridge();

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);

    // 1. Outbound Phone WebSocket Upgrade (/ws/device)
    if (url.pathname === '/ws/device') {
      const upgradeHeader = request.headers.get('Upgrade');
      if (upgradeHeader?.toLowerCase() !== 'websocket') {
        return new Response('Expected WebSocket upgrade', { status: 426 });
      }

      const token = url.searchParams.get('token') || generateSessionToken();
      const pairingCode = url.searchParams.get('code') || generatePairingCode();

      const pair = new (globalThis as unknown as { WebSocketPair: new () => [WebSocket, WebSocket] }).WebSocketPair();
      const [client, server] = pair;
      (server as unknown as { accept(): void }).accept();

      this.bridge.attachPhone(
        {
          send: (data: string) => server.send(data),
          close: (code?: number, reason?: string) => server.close(code, reason),
        },
        token,
        pairingCode
      );

      server.addEventListener('message', (event: MessageEvent) => {
        if (typeof event.data === 'string') {
          this.bridge.handlePhoneMessage(event.data);
        }
      });

      server.addEventListener('close', () => {
        this.bridge.detachPhone('Device socket closed');
      });

      server.send(
        JSON.stringify({
          type: 'session_ready',
          token,
          pairingCode,
          expiresInSec: 1800,
        })
      );

      return new Response(null, {
        status: 101,
        webSocket: client,
      } as ResponseInit);
    }

    // 2. External AI MCP Endpoint (Streamable HTTP JSON-RPC 2.0)
    if (url.pathname === '/mcp' && request.method === 'POST') {
      const token = extractBearerOrQueryToken(request, url);
      let rpcBody: JsonRpcRequest;
      try {
        rpcBody = (await request.json()) as JsonRpcRequest;
      } catch {
        return jsonResponse(
          { jsonrpc: '2.0', id: null, error: { code: -32700, message: 'Parse error' } },
          400
        );
      }

      const { status, body } = await this.bridge.handleMcpJsonRpc(rpcBody, token);
      return jsonResponse(body, status);
    }

    // 3. Optional SSE handshake for legacy MCP clients
    if (url.pathname === '/mcp' && request.method === 'GET') {
      const token = extractBearerOrQueryToken(request, url);
      if (!this.bridge.verifyToken(token)) {
        return jsonResponse({ error: 'Unauthorized' }, 401);
      }
      const encoder = new TextEncoder();
      const stream = new ReadableStream<Uint8Array>({
        start(controller: ReadableStreamDefaultController<Uint8Array>) {
          controller.enqueue(
            encoder.encode(`event: endpoint\ndata: /mcp?session=${encodeURIComponent(token!)}\n\n`)
          );
        },
      });
      return new Response(stream, {
        status: 200,
        headers: {
          'Content-Type': 'text/event-stream',
          'Cache-Control': 'no-store',
        },
      });
    }

    return jsonResponse({ error: 'Not found' }, 404);
  }
}

export function extractBearerOrQueryToken(request: Request, url: URL): string | null {
  const auth = request.headers.get('Authorization');
  if (auth && auth.toLowerCase().startsWith('bearer ')) {
    const token = auth.slice(7).trim();
    if (token) return token;
  }
  const queryToken = (url.searchParams.get('session') || url.searchParams.get('token'))?.trim();
  return queryToken || null;
}

function jsonResponse(payload: unknown, status: number): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store',
    },
  });
}
