import { ASSISTANT_GUIDANCE, UNIFIED_BROWSER_TOOLS } from './toolsSchema';

/**
 * Generates an OpenAPI 3.1.0 specification at GET /openapi.json
 * for 1-click import into Sarvam AI Custom API, Custom GPTs, and OpenAPI agents.
 */
export function buildOpenApiSpec(origin: string): Record<string, unknown> {
  const cleanOrigin = origin.replace(/\/+$/, '');
  const paths: Record<string, unknown> = {};

  for (const tool of UNIFIED_BROWSER_TOOLS) {
    const endpoint = `/api/v1/browser/${tool.restSlug}`;
    paths[endpoint] = {
      post: {
        operationId: tool.name,
        summary: tool.name.replace(/^browser_/, '').replace(/_/g, ' '),
        description: tool.description,
        security: [{ BearerAuth: [] }, { QueryKeyAuth: [] }],
        requestBody: {
          required: false,
          content: {
            'application/json': {
              schema: tool.inputSchema,
            },
          },
        },
        responses: {
          '200': {
            description: 'Live browser tool execution result from NavAI Browser',
            content: {
              'application/json': {
                schema: {
                  type: 'object',
                  properties: {
                    ok: { type: 'boolean' },
                    tool: { type: 'string' },
                    data: { type: 'object' },
                    assistantGuidance: { type: 'string' },
                  },
                },
              },
            },
          },
          '401': { description: 'Unauthorized or terminated connector token' },
          '429': { description: 'Daily fair-use rate limit exceeded' },
        },
      },
    };
  }

  return {
    openapi: '3.1.0',
    info: {
      title: 'NavAI Browser Live Automation API (Sarvam, Grok & Universal AI)',
      version: '1.3.0',
      description: `Zero-PII live browser screen automation bridge powered by NavAI Browser (Architected by Pravej Ahmad). ${ASSISTANT_GUIDANCE}`,
    },
    servers: [{ url: cleanOrigin, description: 'NavAI Browser Free Cloudflare Bridge' }],
    components: {
      securitySchemes: {
        BearerAuth: {
          type: 'http',
          scheme: 'bearer',
          description: 'Permanent Connector Bearer Token (navai_live_...) from NavAI Browser -> AI Connectors',
        },
        QueryKeyAuth: {
          type: 'apiKey',
          in: 'query',
          name: 'key',
          description: 'Alternative query parameter token (?key=navai_live_...)',
        },
      },
    },
    paths,
  };
}
