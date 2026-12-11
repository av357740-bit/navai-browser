export interface McpToolDefinition {
  name: string;
  description: string;
  inputSchema: Record<string, unknown>;
}

export const MCP_PROTOCOL_VERSION = '2025-03-26';

export const MCP_SERVER_INFO = {
  name: 'navai-browser-mcp',
  version: '0.2.0',
};

export const MCP_TOOLS_SCHEMA: McpToolDefinition[] = [
  {
    name: 'browser_get_active_tab',
    description:
      'Returns the currently authorized Android browser tab URL, title, loading state, and whether human pause is active.',
    inputSchema: {
      type: 'object',
      properties: {},
      additionalProperties: false,
    },
  },
  {
    name: 'browser_open_url',
    description:
      'Navigates the authorized tab to a safe http/https URL. Automatically blocks banking, UPI, and payment gateway domains.',
    inputSchema: {
      type: 'object',
      properties: {
        url: {
          type: 'string',
          description: 'Full http:// or https:// URL to open in the authorized browser tab.',
        },
      },
      required: ['url'],
      additionalProperties: false,
    },
  },
  {
    name: 'browser_get_form_snapshot',
    description:
      'Extracts a lightweight JSON snapshot of visible form fields, labels, dropdown options, validation errors, and manualOnly flags across the page and same-origin iframes. Password, OTP, CVV, and file fields are never read or automated.',
    inputSchema: {
      type: 'object',
      properties: {
        includeButtons: {
          type: 'boolean',
          description: 'Include visible non-destructive action buttons in the snapshot (default: true).',
        },
      },
      additionalProperties: false,
    },
  },
  {
    name: 'browser_fill_fields',
    description:
      'Batch fills safe text, number, email, tel, date, textarea, radio, and checkbox fields with live visual highlight. Automatically rejects password, OTP, CVV, card, and file upload inputs.',
    inputSchema: {
      type: 'object',
      properties: {
        fields: {
          type: 'array',
          description: 'List of field fill instructions keyed by navaiId from browser_get_form_snapshot.',
          items: {
            type: 'object',
            properties: {
              navaiId: { type: 'string', description: 'Element ID like n_1' },
              value: { type: 'string', description: 'Text, date (YYYY-MM-DD or DD/MM/YYYY), or boolean string ("true"/"false")' },
            },
            required: ['navaiId', 'value'],
            additionalProperties: false,
          },
        },
      },
      required: ['fields'],
      additionalProperties: false,
    },
  },
  {
    name: 'browser_select_dropdown',
    description:
      'Selects an option in a <select> dropdown by exact value, visible label, or fuzzy match, then waits up to 4 seconds via MutationObserver for cascading AJAX dropdowns (e.g., State -> District -> Block) and returns updated dropdown options.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Dropdown element ID from browser_get_form_snapshot' },
        valueOrLabel: { type: 'string', description: 'Option value or visible text (Hindi/English supported)' },
        waitMs: { type: 'number', description: 'Optional cascade wait timeout in ms (max 4000, default 4000)' },
      },
      required: ['navaiId', 'valueOrLabel'],
      additionalProperties: false,
    },
  },
  {
    name: 'browser_click_element',
    description:
      'Clicks safe navigation tabs, accordions, or next-section buttons. Automatically pauses for human approval on Final Submit, Payment, OTP Verify, or Delete buttons.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Element ID from browser_get_form_snapshot' },
      },
      required: ['navaiId'],
      additionalProperties: false,
    },
  },
  {
    name: 'browser_scroll_and_read',
    description:
      'Scrolls the page (up, down, top, bottom) and returns clean visible text summary, validation errors, and reference/application numbers.',
    inputSchema: {
      type: 'object',
      properties: {
        direction: {
          type: 'string',
          enum: ['up', 'down', 'top', 'bottom', 'none'],
          description: 'Scroll direction before reading visible text.',
        },
      },
      additionalProperties: false,
    },
  },
  {
    name: 'browser_wait_for_human_step',
    description:
      'Pauses AI automation and highlights the target element in green so the user can manually complete CAPTCHA, OTP, Aadhaar/Biometric, Photo/File Upload, Payment, or Final Submit, then tap Resume AI.',
    inputSchema: {
      type: 'object',
      properties: {
        reason: {
          type: 'string',
          enum: [
            'CAPTCHA',
            'OTP_VERIFICATION',
            'MANUAL_FILE_UPLOAD',
            'PAYMENT_OR_SUBMIT',
            'AADHAAR_BIOMETRIC',
            'USER_REVIEW',
          ],
          description: 'Reason for human-in-the-loop pause.',
        },
        message: {
          type: 'string',
          description: 'Clear instruction shown to the user (Hindi or English).',
        },
        targetNavaiId: {
          type: 'string',
          description: 'Optional element ID to highlight in pulsing green.',
        },
      },
      required: ['reason', 'message'],
      additionalProperties: false,
    },
  },
];
