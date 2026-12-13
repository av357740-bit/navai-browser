/**
 * NavAI Browser v1.4.0 — Unified 32-Tool Distinct MCP + REST Schema
 * Covers all 371 real-world browser capabilities across 23 groups with zero lookalike tool names
 * and low-call quota efficiency ("many capabilities, few calls").
 *
 * Strict Zero-PII & Human-Only Safety Law:
 * - Passwords, OTPs, CAPTCHAs, File Uploads, Payments, and Final Submit are ALWAYS human-only.
 * - Backward-compatible aliases for v1.0-v1.3 `browser_*` tool names are preserved seamlessly.
 */

export interface McpToolDefinition {
  name: string;
  description: string;
  readOnly?: boolean;
  inputSchema: Record<string, unknown>;
}

export const NAVAI_BRIDGE_VERSION = '1.4.0';

export const NAVAI_MCP_TOOLS: McpToolDefinition[] = [
  // =========================================================================
  // 1. NAVIGATION & TAB MANAGEMENT (8 tools)
  // =========================================================================
  {
    name: 'navai_open_url',
    description:
      'Open an HTTPS URL (or search query) in the active browser tab, wait for the page to finish loading, and return the fresh title, URL, and compact screen state. Never navigates to blocked banking/UPI/Aadhaar domains.',
    inputSchema: {
      type: 'object',
      properties: {
        url: { type: 'string', description: 'Full https:// URL to open.' },
        waitTimeoutMs: { type: 'number', description: 'Max wait for page load (1500-15000ms, default 8000).' },
      },
      required: ['url'],
    },
  },
  {
    name: 'navai_browser_back_forward',
    description: 'Navigate backward or forward in the active tab history and return fresh title and URL.',
    inputSchema: {
      type: 'object',
      properties: {
        direction: { type: 'string', enum: ['back', 'forward'], description: 'History direction.' },
      },
      required: ['direction'],
    },
  },
  {
    name: 'navai_reload_page',
    description: 'Reload the active webpage (optionally bypassing cache) and return fresh screen state.',
    inputSchema: {
      type: 'object',
      properties: {
        hardReload: { type: 'boolean', description: 'Force fresh reload if true.' },
      },
    },
  },
  {
    name: 'navai_list_tabs',
    readOnly: true,
    description: 'List all open browser tabs with tab IDs, titles, URLs (Incognito tabs masked), and active tab ID.',
    inputSchema: { type: 'object', properties: {} },
  },
  {
    name: 'navai_open_tab',
    description: 'Open a new standard (non-incognito) browser tab, optionally loading an HTTPS URL immediately.',
    inputSchema: {
      type: 'object',
      properties: {
        url: { type: 'string', description: 'Optional https:// URL to load in the new tab.' },
      },
    },
  },
  {
    name: 'navai_switch_tab',
    description: 'Switch focus to another non-incognito tab by tabId.',
    inputSchema: {
      type: 'object',
      properties: {
        tabId: { type: 'string', description: 'Target tab ID from navai_list_tabs.' },
      },
      required: ['tabId'],
    },
  },
  {
    name: 'navai_close_tab',
    description: 'Close a specific non-incognito tab by tabId (or the current tab if omitted).',
    inputSchema: {
      type: 'object',
      properties: {
        tabId: { type: 'string', description: 'Tab ID to close.' },
      },
    },
  },
  {
    name: 'navai_close_duplicate_tabs',
    description: 'Clean up tab clutter by closing duplicate tabs that share the same URL while keeping one copy active.',
    inputSchema: { type: 'object', properties: {} },
  },

  // =========================================================================
  // 2. DEEP PAGE READING & EXTRACTION (8 tools — Read-Only, Auto-Retried 3x)
  // =========================================================================
  {
    name: 'navai_inspect_screen',
    readOnly: true,
    description:
      'Inspect the current webpage deeply: returns fresh document.title, URL, step heading, viewport bounds, all visible inputs/selects/checkboxes/radios, AND deep clickable targets (including Shadow DOM, ARIA buttons, Flipkart/Amazon Add-to-Cart/Buy-Now divs, cursor:pointer cards, same-origin iframes), validation errors, and reference numbers.',
    inputSchema: {
      type: 'object',
      properties: {
        includeButtons: { type: 'boolean', description: 'Include buttons, links, tabs, and clickable cards (default true).' },
        maxTextChars: { type: 'number', description: 'Max summary characters (300-5000, default 2000).' },
        viewportOnly: { type: 'boolean', description: 'Only include controls currently visible in viewport (default false).' },
      },
    },
  },
  {
    name: 'navai_read_viewport',
    readOnly: true,
    description:
      'Read ONLY the text currently visible inside the user viewport (deduplicated cleanly with scroll progress %) without duplicating text from earlier scroll positions.',
    inputSchema: {
      type: 'object',
      properties: {
        maxChars: { type: 'number', description: 'Max visible characters to return (default 2800).' },
      },
    },
  },
  {
    name: 'navai_read_full_page',
    readOnly: true,
    description:
      'Read structured full-page article/document content (headings, paragraphs, list items, alerts, reference numbers) cleanly stripped of repetitive nav/footer noise.',
    inputSchema: {
      type: 'object',
      properties: {
        maxChars: { type: 'number', description: 'Max text length (default 5500).' },
        sectionFilter: { type: 'string', description: 'Optional heading/keyword to focus on.' },
      },
    },
  },
  {
    name: 'navai_extract_table',
    readOnly: true,
    description:
      'Extract visible HTML and ARIA tables on the page as structured JSON headers and rows (ideal for exam results, timetables, price comparisons, train schedules, and mark sheets).',
    inputSchema: {
      type: 'object',
      properties: {
        tableIndex: { type: 'number', description: 'Optional 0-based table index (omit for all tables).' },
        maxRows: { type: 'number', description: 'Max rows per table (default 80).' },
      },
    },
  },
  {
    name: 'navai_extract_cards',
    readOnly: true,
    description:
      'Extract repeating product cards, search results, job listings, reviews, or mock-test question cards with title, price/rating/metadata, and clickable navaiIds.',
    inputSchema: {
      type: 'object',
      properties: {
        queryHint: { type: 'string', description: 'Optional keyword to filter relevant cards.' },
        maxCards: { type: 'number', description: 'Max cards to return (default 25).' },
      },
    },
  },
  {
    name: 'navai_extract_links_and_media',
    readOnly: true,
    description: 'Extract visible links, PDFs/download links, images (with alt text), and audio/video player metadata.',
    inputSchema: {
      type: 'object',
      properties: {
        filterText: { type: 'string', description: 'Optional substring to filter links/media.' },
        maxItems: { type: 'number', description: 'Max items per category (default 50).' },
      },
    },
  },
  {
    name: 'navai_read_pdf_or_canvas',
    readOnly: true,
    description:
      'Extract readable text from embedded PDF text layers, SVG text nodes, and ARIA/fallback descriptions of canvas charts or scoreboards.',
    inputSchema: {
      type: 'object',
      properties: {
        maxChars: { type: 'number', description: 'Max characters to return (default 4000).' },
      },
    },
  },
  {
    name: 'navai_get_page_diff',
    readOnly: true,
    description:
      'Compare the current webpage against the previous snapshot and return only newly appeared text, changed field values, new alerts/toasts, and updated URL/title.',
    inputSchema: { type: 'object', properties: {} },
  },

  // =========================================================================
  // 3. 4-DIRECTION SCROLL & VISIBILITY (2 tools)
  // =========================================================================
  {
    name: 'navai_scroll_page',
    description:
      'Scroll the page or a specific scrollable container/wide table in any of 4 directions (up, down, left, right, top, bottom) and return ONLY newly revealed deduplicated visible text + updated scroll coordinates.',
    inputSchema: {
      type: 'object',
      properties: {
        direction: {
          type: 'string',
          enum: ['down', 'up', 'left', 'right', 'top', 'bottom'],
          description: 'Scroll direction.',
        },
        amountPx: { type: 'number', description: 'Pixels to scroll (defaults to ~75% of viewport).' },
        containerId: { type: 'string', description: 'Optional navaiId of an inner scrollable div/table to pan horizontally or vertically.' },
      },
      required: ['direction'],
    },
  },
  {
    name: 'navai_scroll_to_element',
    description: 'Smoothly scroll a target element (by navaiId or visible text) into center view and highlight it with the glowing arrow cursor.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Element navaiId from navai_inspect_screen.' },
        textMatch: { type: 'string', description: 'Fallback visible text/label if navaiId is unknown or stale.' },
      },
    },
  },

  // =========================================================================
  // 4. VISIBLE STEP-BY-STEP INTERACTIONS (6 tools)
  // =========================================================================
  {
    name: 'navai_click_target',
    description:
      'Scroll target into view, glide the glowing arrow cursor visibly onto it, and perform click, double-click, right-click, long-press, or hover. Supports navaiId OR textMatch fallback for stale refs. Automatically pauses for human approval on Final Submit, Payment, or File Upload.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Element navaiId (e.g. n_12).' },
        textMatch: { type: 'string', description: 'Visible button/link text fallback (e.g. "Add to Cart", "Next").' },
        action: {
          type: 'string',
          enum: ['click', 'double_click', 'right_click', 'long_press', 'hover'],
          description: 'Pointer interaction type (default click).',
        },
        waitForNavigationMs: { type: 'number', description: 'Optional wait after click if page navigates (default 4500).' },
      },
    },
  },
  {
    name: 'navai_type_text',
    description:
      'Scroll an input, textarea, search box, or contenteditable field into view, glide the glowing arrow cursor to it, and type text (optionally pressing Enter to search). Automatically blocks passwords, OTPs, and CAPTCHAs for manual entry.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Target field navaiId.' },
        textMatch: { type: 'string', description: 'Fallback label/placeholder match if navaiId is stale.' },
        text: { type: 'string', description: 'Text to type.' },
        clearFirst: { type: 'boolean', description: 'Clear existing text before typing (default true).' },
        pressEnter: { type: 'boolean', description: 'Press Enter after typing (great for search boxes, default false).' },
      },
      required: ['text'],
    },
  },
  {
    name: 'navai_fill_form_steps',
    description:
      'Fill multiple form fields on the current page visibly step-by-step (scrolling each field into center view and moving the glowing arrow cursor so the human sees every field filled). Automatically pauses on password, OTP, CAPTCHA, or file upload.',
    inputSchema: {
      type: 'object',
      properties: {
        fields: {
          type: 'array',
          description: 'Ordered list of fields to fill visibly.',
          items: {
            type: 'object',
            properties: {
              navaiId: { type: 'string' },
              textMatch: { type: 'string' },
              value: { type: 'string' },
            },
            required: ['value'],
          },
        },
      },
      required: ['fields'],
    },
  },
  {
    name: 'navai_select_option',
    description:
      'Select an option in a native <select>, cascading AJAX dropdown (State -> District -> Block), custom React/ARIA combobox/dropdown, radio group, checkbox, or multi-select list.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Control navaiId.' },
        textMatch: { type: 'string', description: 'Fallback control label if navaiId is stale.' },
        valueOrLabel: { type: 'string', description: 'Option text or value to select.' },
        multiValues: {
          type: 'array',
          items: { type: 'string' },
          description: 'Optional list of values for multi-select controls.',
        },
        waitMs: { type: 'number', description: 'Wait time for cascading AJAX options (300-5000ms, default 4000).' },
      },
    },
  },
  {
    name: 'navai_set_date_or_slider',
    description:
      'Set a date, time, month, color, number stepper, or range slider value accurately with proper browser input/change events.',
    inputSchema: {
      type: 'object',
      properties: {
        navaiId: { type: 'string', description: 'Control navaiId.' },
        textMatch: { type: 'string', description: 'Fallback label match.' },
        value: { type: 'string', description: 'Normalized date (YYYY-MM-DD or DD/MM/YYYY) or numeric slider value.' },
      },
      required: ['value'],
    },
  },
  {
    name: 'navai_press_key',
    description: 'Send a keyboard key press (Enter, Escape, Tab, ArrowDown, ArrowUp, ArrowLeft, ArrowRight, Space, Backspace) to the active element or target navaiId.',
    inputSchema: {
      type: 'object',
      properties: {
        key: { type: 'string', description: 'Key name (e.g. Enter, Escape, Tab, ArrowDown).' },
        navaiId: { type: 'string', description: 'Optional target element navaiId to focus first.' },
        ctrl: { type: 'boolean' },
        shift: { type: 'boolean' },
        alt: { type: 'boolean' },
      },
      required: ['key'],
    },
  },

  // =========================================================================
  // 5. WAITS, MEDIA, FIND & DIAGNOSTICS (5 tools)
  // =========================================================================
  {
    name: 'navai_wait_for_condition',
    readOnly: true,
    description:
      'Wait dynamically until expected text appears, an element becomes visible, URL changes, or loading spinners disappear—preventing premature clicks on slow pages.',
    inputSchema: {
      type: 'object',
      properties: {
        textAppears: { type: 'string', description: 'Wait until this text is visible on screen.' },
        textDisappears: { type: 'string', description: 'Wait until this loading text disappears.' },
        urlContains: { type: 'string', description: 'Wait until window.location.href contains this substring.' },
        waitForLoadersGone: { type: 'boolean', description: 'Wait until spinners/skeletons finish.' },
        timeoutMs: { type: 'number', description: 'Max wait (500-15000ms, default 8000).' },
      },
    },
  },
  {
    name: 'navai_control_media',
    description: 'Control HTML5 video or audio playback on the page (play, pause, toggle, mute, unmute, volume, speed, seek, forward, backward, captions, status).',
    inputSchema: {
      type: 'object',
      properties: {
        action: {
          type: 'string',
          enum: ['status', 'play', 'pause', 'toggle', 'mute', 'unmute', 'volume', 'speed', 'seek', 'forward', 'backward', 'captions'],
          description: 'Media control command.',
        },
        value: { type: 'number', description: 'Numeric value for volume (0-1), speed (0.25-4), seek (seconds), or skip seconds.' },
      },
      required: ['action'],
    },
  },
  {
    name: 'navai_find_in_page',
    readOnly: true,
    description: 'Search the current webpage for a keyword, count matches, scroll to the matching occurrence, and return surrounding snippets.',
    inputSchema: {
      type: 'object',
      properties: {
        query: { type: 'string', description: 'Keyword or phrase to find.' },
        occurrence: { type: 'number', description: '1-based occurrence index to scroll to (default 1).' },
      },
      required: ['query'],
    },
  },
  {
    name: 'navai_get_clock_and_locale',
    readOnly: true,
    description: 'Return exact current device/browser local date, time, ISO timestamp, IANA timezone, locale, and viewport dimensions.',
    inputSchema: { type: 'object', properties: {} },
  },
  {
    name: 'navai_get_bridge_health',
    readOnly: true,
    description:
      'Return Zero-PII live connection health metrics (bridge version, socket status, total calls, reconnects, drops, queued deliveries, average latency).',
    inputSchema: { type: 'object', properties: {} },
  },

  // =========================================================================
  // 6. HUMAN SAFETY GATE, MULTI-STEP WORKFLOW & CLEANUP (3 tools)
  // =========================================================================
  {
    name: 'navai_request_human_step',
    description:
      'Pause automation visibly and ask the human user to complete a manual-only step (CAPTCHA, OTP, Password, File Upload, Payment, or Final Submit). Waits cleanly until user clicks Resume or Stop.',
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
            'FINAL_SUBMIT_CONFIRMATION',
            'AADHAAR_BIOMETRIC',
            'USER_REVIEW',
          ],
          description: 'Standardized safety pause reason.',
        },
        message: { type: 'string', description: 'Clear instruction shown to the user.' },
        navaiId: { type: 'string', description: 'Optional element navaiId to highlight in pulsing green.' },
      },
      required: ['reason', 'message'],
    },
  },
  {
    name: 'navai_execute_step_plan',
    description:
      'Execute a complete multi-step sequence on the current page in ONE quota-saving call (fill fields visibly, handle cascading dropdowns, scroll, press keys, click safe Next/Search buttons) while auto-pausing on any manual-only control.',
    inputSchema: {
      type: 'object',
      properties: {
        fill: {
          type: 'array',
          items: {
            type: 'object',
            properties: {
              navaiId: { type: 'string' },
              textMatch: { type: 'string' },
              value: { type: 'string' },
            },
            required: ['value'],
          },
        },
        dropdowns: {
          type: 'array',
          items: {
            type: 'object',
            properties: {
              navaiId: { type: 'string' },
              textMatch: { type: 'string' },
              valueOrLabel: { type: 'string' },
              waitMs: { type: 'number' },
            },
            required: ['valueOrLabel'],
          },
        },
        clickNextId: { type: 'string', description: 'Safe Next/Continue/Search navaiId to click after filling.' },
        clickNextText: { type: 'string', description: 'Fallback visible text for safe Next button.' },
        actions: {
          type: 'array',
          description: 'Optional ordered generic actions [{type, navaiId, textMatch, value, option, direction, key}].',
          items: { type: 'object' },
        },
      },
    },
  },
  {
    name: 'navai_clear_highlights',
    description: 'Clear active cursor highlights and visual outlines from the webpage when finishing a task.',
    inputSchema: { type: 'object', properties: {} },
  },
];

/**
 * Backward-compatible alias map from v1.0-v1.3 `browser_*` names to v1.4 `navai_*` names
 * so existing Sarvam / ChatGPT / Claude / Grok prompts continue working 100% seamlessly.
 */
export const LEGACY_TOOL_ALIASES: Record<string, string> = {
  browser_get_screen_state: 'navai_inspect_screen',
  browser_get_active_tab: 'navai_inspect_screen',
  browser_get_form_snapshot: 'navai_inspect_screen',
  browser_open_url: 'navai_open_url',
  browser_fill_page_batch: 'navai_fill_form_steps',
  browser_fill_fields: 'navai_fill_form_steps',
  browser_select_dropdown: 'navai_select_option',
  browser_click_element: 'navai_click_target',
  browser_execute_page_workflow: 'navai_execute_step_plan',
  browser_scroll_and_read: 'navai_scroll_page',
  browser_wait_for_page_load: 'navai_wait_for_condition',
  browser_request_human_permission: 'navai_request_human_step',
  browser_wait_for_human_step: 'navai_request_human_step',
};

export const READ_ONLY_TOOL_NAMES: Set<string> = new Set(
  NAVAI_MCP_TOOLS.filter((t) => t.readOnly).map((t) => t.name)
);

export function resolveCanonicalToolName(rawName: string): string | null {
  const clean = String(rawName || '').trim();
  if (!clean) return null;
  if (clean === 'browser_navigate_controls') return 'browser_navigate_controls';
  if (NAVAI_MCP_TOOLS.some((t) => t.name === clean)) return clean;
  return LEGACY_TOOL_ALIASES[clean] || null;
}

export function isReadOnlyTool(toolName: string): boolean {
  const canonical = resolveCanonicalToolName(toolName);
  return Boolean(canonical && READ_ONLY_TOOL_NAMES.has(canonical));
}

export const MCP_SYSTEM_INSTRUCTIONS = [
  'You are connected to NavAI Browser v1.4.0 (Strict Zero-PII, Powered by Pravej Ahmad).',
  'Always follow the NavAI Master Prompt: use distinct navai_* tools cleanly with few calls (quota-efficient).',
  '1) Inspect before acting with navai_inspect_screen; use navai_read_viewport for visible text or navai_extract_cards/navai_extract_table for structured data.',
  '2) Use navai_fill_form_steps or navai_execute_step_plan so the human watches every step via the glowing arrow cursor.',
  '3) NEVER fill passwords, OTPs, CAPTCHAs, file uploads, payments, or click Final Submit — ALWAYS pause with navai_request_human_step.',
  '4) If a tool returns HTTP 401 authorization_required (terminatedForever: true), STOP immediately and tell the user to re-authorize inside NavAI Browser.',
].join(' ');

export const ASSISTANT_GUIDANCE = MCP_SYSTEM_INSTRUCTIONS;

export const UNIFIED_BROWSER_TOOLS = NAVAI_MCP_TOOLS.map((t) => ({
  ...t,
  restSlug: t.name.replace(/^navai_/, '').replace(/_/g, '-'),
}));

const REST_SLUG_TO_TOOL: Record<string, string> = {
  screen: 'navai_inspect_screen',
  'screen-state': 'navai_inspect_screen',
  get_screen_state: 'navai_inspect_screen',
  get_active_tab: 'navai_inspect_screen',
  get_form_snapshot: 'navai_inspect_screen',
  open: 'navai_open_url',
  'open-url': 'navai_open_url',
  open_url: 'navai_open_url',
  fill: 'navai_fill_form_steps',
  'fill-batch': 'navai_fill_form_steps',
  fill_page_batch: 'navai_fill_form_steps',
  fill_fields: 'navai_fill_form_steps',
  dropdown: 'navai_select_option',
  'select-dropdown': 'navai_select_option',
  select_dropdown: 'navai_select_option',
  click: 'navai_click_target',
  'click-element': 'navai_click_target',
  click_element: 'navai_click_target',
  workflow: 'navai_execute_step_plan',
  'execute-workflow': 'navai_execute_step_plan',
  execute_page_workflow: 'navai_execute_step_plan',
  scroll: 'navai_scroll_page',
  'scroll-read': 'navai_scroll_page',
  scroll_and_read: 'navai_scroll_page',
  navigate: 'browser_navigate_controls',
  navigate_controls: 'browser_navigate_controls',
  wait: 'navai_wait_for_condition',
  wait_for_page_load: 'navai_wait_for_condition',
  'human-pause': 'navai_request_human_step',
  request_human_permission: 'navai_request_human_step',
  wait_for_human_step: 'navai_request_human_step',
  health: 'navai_get_bridge_health',
};

for (const tool of UNIFIED_BROWSER_TOOLS) {
  const shortUnderscore = tool.name.replace(/^navai_/, '');
  REST_SLUG_TO_TOOL[tool.restSlug] = tool.name;
  REST_SLUG_TO_TOOL[shortUnderscore] = tool.name;
  REST_SLUG_TO_TOOL[tool.name] = tool.name;
}

export function resolveToolName(rawName: string): string | null {
  const clean = String(rawName || '').trim().replace(/^tool\//i, '');
  if (!clean) return null;
  const direct = resolveCanonicalToolName(clean);
  if (direct) return direct;
  const lower = clean.toLowerCase();
  return (
    REST_SLUG_TO_TOOL[lower] ||
    REST_SLUG_TO_TOOL[lower.replace(/-/g, '_')] ||
    REST_SLUG_TO_TOOL[lower.replace(/_/g, '-')] ||
    null
  );
}

export function buildOpenApiSpec(origin: string): Record<string, unknown> {
  const cleanOrigin = origin.replace(/\/+$/, '');
  const paths: Record<string, unknown> = {
    '/api/v1/browser/tool/{toolName}': {
      post: {
        operationId: 'invokeNavaiTool',
        summary: 'Invoke any of the 32 NavAI Browser v1.4.0 tools by name (Sarvam AI / Custom API)',
        parameters: [
          {
            name: 'toolName',
            in: 'path',
            required: true,
            schema: { type: 'string', enum: NAVAI_MCP_TOOLS.map((t) => t.name) },
          },
        ],
        requestBody: {
          content: { 'application/json': { schema: { type: 'object' } } },
        },
        responses: {
          '200': { description: 'Tool result JSON' },
          '401': { description: 'Unauthorized or permanently terminated connector' },
        },
      },
    },
  };

  for (const tool of UNIFIED_BROWSER_TOOLS) {
    paths[`/api/v1/browser/${tool.restSlug}`] = {
      post: {
        operationId: tool.name,
        summary: tool.name.replace(/^navai_/, '').replace(/_/g, ' '),
        description: tool.description,
        security: [{ BearerAuth: [] }, { QueryKeyAuth: [] }],
        requestBody: {
          required: false,
          content: { 'application/json': { schema: tool.inputSchema } },
        },
        responses: {
          '200': { description: 'Live browser tool execution result from NavAI Browser' },
          '401': { description: 'Unauthorized or permanently terminated connector token' },
          '429': { description: 'Daily fair-use rate limit exceeded' },
        },
      },
    };
  }

  return {
    openapi: '3.1.0',
    info: {
      title: 'NavAI Browser Live Bridge API (Sarvam AI, ChatGPT, Claude, Grok & Custom API)',
      version: NAVAI_BRIDGE_VERSION,
      description: MCP_SYSTEM_INSTRUCTIONS,
    },
    servers: [{ url: cleanOrigin, description: 'NavAI Browser Free Cloudflare Bridge' }],
    components: {
      securitySchemes: {
        BearerAuth: { type: 'http', scheme: 'bearer' },
        QueryKeyAuth: { type: 'apiKey', in: 'query', name: 'key' },
      },
    },
    security: [{ BearerAuth: [] }],
    paths,
  };
}
