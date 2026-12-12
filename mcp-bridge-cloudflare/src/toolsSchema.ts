/**
 * Unified 10-Tool Multi-Page Browser Toolkit shared across:
 * - MCP JSON-RPC 2.0 (/api/mcp & /mcp)
 * - Sarvam AI / Custom REST API (/api/v1/browser/{tool} & /openapi.json)
 * - Android DOM Bridge (navai_dom_bridge.js & McpSessionManager.kt)
 */

export interface McpToolDefinition {
  name: string;
  restSlug: string;
  description: string;
  inputSchema: Record<string, unknown>;
}

export const ASSISTANT_GUIDANCE = [
  '1. First inspect ANY webpage with browser_get_screen_state (works on search results, articles, portals, docs, and forms). Never guess element IDs.',
  '2. Use browser_click_element, browser_scroll_and_read, and browser_open_url to browse sites, click navigation links, read content, and operate controls — each action draws a live Cyan AI pointer arrow & HUD on the user screen.',
  '3. Use browser_fill_page_batch or browser_execute_page_workflow on forms/search bars to fill safe inputs cleanly in ONE call and save quota.',
  '4. NEVER attempt to fill CAPTCHA, OTP, password, payment, or file/photo uploads — always call browser_request_human_permission so the human completes that step manually.',
  '5. Before Final Submit or irreversible checkout/locking actions, ALWAYS pause via browser_request_human_permission(reason="FINAL_SUBMIT_CONFIRMATION").',
].join(' ');

export const UNIFIED_BROWSER_TOOLS: McpToolDefinition[] = [
  {
    name: 'browser_get_screen_state',
    restSlug: 'get_screen_state',
    description:
      'THE EYES OF THE AI across ANY webpage (articles, search engines, web apps, portals, forms). Returns active tab URL, title, loading state, headings, visible alerts, readable page text, AND all visible interactive inputs, search boxes, dropdowns (with options), radios, checkboxes, manualOnly file/CAPTCHA/OTP fields, and clickable buttons/navigation links (including same-origin iframes).',
    inputSchema: {
      type: 'object',
      properties: {
        includeButtons: { type: 'boolean', description: 'Include clickable buttons/links (default true).' },
        maxTextChars: { type: 'number', description: 'Max readable page text chars (default 2200).' },
      },
    },
  },
  {
    name: 'browser_open_url',
    restSlug: 'open_url',
    description:
      'Opens any normal http(s) URL in the active tab, waits for the page to load, shows live HUD feedback, and returns the fresh screen_state. Blacklisted banking/UPI/Incognito tabs are blocked for safety.',
    inputSchema: {
      type: 'object',
      required: ['url'],
      properties: {
        url: { type: 'string', description: 'Target http(s) URL to open.' },
        waitTimeoutMs: { type: 'number', description: 'Max wait for load in ms (default 8000).' },
      },
    },
  },
  {
    name: 'browser_fill_page_batch',
    restSlug: 'fill_page_batch',
    description:
      'QUOTA-SAVER SUPER TOOL. Fills an entire page of fields (text, number, email, tel, date YYYY-MM-DD/DD/MM/YYYY, textarea, radio, checkbox, and non-cascading dropdowns) in ONE single call with glowing highlight and React/Angular/NIC event dispatch. Automatically skips & flags password/OTP/CAPTCHA/file fields.',
    inputSchema: {
      type: 'object',
      required: ['fields'],
      properties: {
        fields: {
          type: 'array',
          description: 'List of { navaiId, value } entries to fill.',
          items: {
            type: 'object',
            required: ['navaiId', 'value'],
            properties: {
              navaiId: { type: 'string' },
              value: { type: 'string' },
            },
          },
        },
      },
    },
  },
  {
    name: 'browser_select_dropdown',
    restSlug: 'select_dropdown',
    description:
      'Selects a dropdown option by exact value or fuzzy Hindi/English label, activates a MutationObserver wait (up to 5s) for AJAX cascading dropdowns (State -> District -> Block -> Caste), and immediately returns newly populated dependent dropdown options.',
    inputSchema: {
      type: 'object',
      required: ['navaiId', 'valueOrLabel'],
      properties: {
        navaiId: { type: 'string', description: 'navaiId of the <select> element.' },
        valueOrLabel: { type: 'string', description: 'Option value or visible text.' },
        waitMs: { type: 'number', description: 'Max cascade wait in ms (300-5000, default 4500).' },
      },
    },
  },
  {
    name: 'browser_click_element',
    restSlug: 'click_element',
    description:
      'Clicks a safe button, link, tab, accordion, checkbox, or Save & Next / Continue button. Automatically waits up to 8s if clicking triggers navigation/next-page load and returns the new page screen_state. HARD GUARD: refuses Final Submit / Pay Now / Verify OTP / Lock Application and triggers Human Permission Gate.',
    inputSchema: {
      type: 'object',
      required: ['navaiId'],
      properties: {
        navaiId: { type: 'string', description: 'navaiId of the button/link to click.' },
        waitForNavigationMs: { type: 'number', description: 'Wait up to ms for page transition (default 6000).' },
      },
    },
  },
  {
    name: 'browser_execute_page_workflow',
    restSlug: 'execute_page_workflow',
    description:
      'ULTRA-FAST MULTI-STEP BATCH. Runs fill fields -> cascading dropdowns -> safe Next/Continue click -> waits for Page 2 -> returns Page 2 fresh screen_state in ONE round-trip (cuts API/MCP calls by 80%-90%).',
    inputSchema: {
      type: 'object',
      properties: {
        fill: {
          type: 'array',
          items: {
            type: 'object',
            required: ['navaiId', 'value'],
            properties: {
              navaiId: { type: 'string' },
              value: { type: 'string' },
            },
          },
        },
        dropdowns: {
          type: 'array',
          items: {
            type: 'object',
            required: ['navaiId', 'valueOrLabel'],
            properties: {
              navaiId: { type: 'string' },
              valueOrLabel: { type: 'string' },
              waitMs: { type: 'number' },
            },
          },
        },
        clickNextId: { type: 'string', description: 'Optional safe Next/Continue button navaiId.' },
      },
    },
  },
  {
    name: 'browser_scroll_and_read',
    restSlug: 'scroll_and_read',
    description:
      'Scrolls the active page (down, up, top, bottom, or to a specific navaiId) and returns readable text, tables, alerts, and detected reference/receipt numbers.',
    inputSchema: {
      type: 'object',
      properties: {
        direction: { type: 'string', enum: ['down', 'up', 'top', 'bottom', 'element'], default: 'down' },
        navaiId: { type: 'string', description: 'Optional element navaiId when direction="element".' },
        amountPx: { type: 'number', description: 'Scroll pixels for up/down.' },
      },
    },
  },
  {
    name: 'browser_navigate_controls',
    restSlug: 'navigate_controls',
    description:
      'Browser navigation controls: back, forward, reload, list_tabs, switch_tab (non-incognito tabs only), or new_tab.',
    inputSchema: {
      type: 'object',
      required: ['action'],
      properties: {
        action: { type: 'string', enum: ['back', 'forward', 'reload', 'list_tabs', 'switch_tab', 'new_tab'] },
        tabId: { type: 'string', description: 'Required when action="switch_tab".' },
        url: { type: 'string', description: 'Optional URL when action="new_tab".' },
      },
    },
  },
  {
    name: 'browser_wait_for_page_load',
    restSlug: 'wait_for_page_load',
    description:
      'Waits cleanly (up to 15s) while a slow government portal finishes loading or spinning, then returns the fresh screen_state.',
    inputSchema: {
      type: 'object',
      properties: {
        timeoutMs: { type: 'number', description: 'Max wait time in ms (1000-15000, default 10000).' },
      },
    },
  },
  {
    name: 'browser_request_human_permission',
    restSlug: 'request_human_permission',
    description:
      'SAFETY & PERMISSION GATE. Pauses automation cleanly for FINAL_SUBMIT_CONFIRMATION, CAPTCHA, OTP_VERIFICATION, MANUAL_FILE_UPLOAD, PAYMENT_OR_SUBMIT, or USER_REVIEW. Highlights target element in pulsing green, displays a Hindi+English Allow/STOP banner on phone, and waits until user responds.',
    inputSchema: {
      type: 'object',
      required: ['reason'],
      properties: {
        reason: {
          type: 'string',
          enum: [
            'FINAL_SUBMIT_CONFIRMATION',
            'CAPTCHA',
            'OTP_VERIFICATION',
            'MANUAL_FILE_UPLOAD',
            'PAYMENT_OR_SUBMIT',
            'AADHAAR_BIOMETRIC',
            'USER_REVIEW',
          ],
        },
        message: { type: 'string', description: 'Clear Hindi/English instruction for the human user.' },
        targetNavaiId: { type: 'string', description: 'Optional element navaiId to highlight in pulsing green.' },
      },
    },
  },
];

// Backward-compatible legacy tool aliases mapped to unified 10-tool names
export const LEGACY_TOOL_ALIASES: Record<string, string> = {
  browser_get_active_tab: 'browser_get_screen_state',
  browser_get_form_snapshot: 'browser_get_screen_state',
  browser_fill_fields: 'browser_fill_page_batch',
  browser_wait_for_human_step: 'browser_request_human_permission',
};

export function resolveToolName(rawName: string): string | null {
  const clean = (rawName || '').trim();
  if (!clean) return null;
  if (UNIFIED_BROWSER_TOOLS.some((t) => t.name === clean)) return clean;
  const bySlug = UNIFIED_BROWSER_TOOLS.find((t) => t.restSlug === clean);
  if (bySlug) return bySlug.name;
  if (LEGACY_TOOL_ALIASES[clean]) return LEGACY_TOOL_ALIASES[clean];
  return null;
}
