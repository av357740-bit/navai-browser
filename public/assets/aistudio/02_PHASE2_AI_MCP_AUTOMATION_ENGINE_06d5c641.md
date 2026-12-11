# MASTER AI PROMPT — PART 2 OF 5 (VERIFY PHASE 1 FIRST + BUILD PHASE 2: AI + MCP LIVE BROWSER AUTOMATION ENGINE)

> **HOW TO USE THIS PROMPT:** Paste this ENTIRE document into your coding AI agent AFTER Phase 1 is complete. The AI is STRICTLY forbidden from starting Phase 2 until it audits, verifies, and fixes 100% of Phase 1!

---

## 0. MANDATORY STEP ZERO: READ MISTAKES LOG & RUTHLESSLY VERIFY PHASE 1 FIRST!

**STOP! DO NOT WRITE A SINGLE LINE OF PHASE 2 CODE YET.**

AI models frequently miss edge cases, leave subtle bugs, or skip 20%–30% of details on the first pass. Therefore, your **FIRST MANDATORY DUTY** is to perform a 100% practical audit of Phase 1:

1. **Read `MISTAKES_LOG.md`, `MASTER_CHECKLIST.md`, and `UPDATES_LOG.md` immediately.**
2. **Audit EVERY Phase 1 Requirement Against Actual Code:**
   - [ ] Verify `.github/workflows/build-apk.yml` is valid YAML, runs unit tests, builds both Debug and Signed Release `.apk`, uses memory-safe Gradle args, and uploads the APK artifact cleanly.
   - [ ] Verify `NavWebViewClient` and `NavWebChromeClient` properly handle: clean Mobile Chrome UA (no `; wv)`), Desktop Site toggle, manual file upload (`onShowFileChooser` with proper cancel cleanup so it never locks!), fullscreen video, SSL state, and `DownloadListener`.
   - [ ] Verify `TabManager` destroys closed WebViews properly (zero memory leaks) and enforces strict Incognito isolation (zero history saved, cookies/cache wiped on closing last incognito tab).
   - [ ] Verify `BottomAddressBar`, `SpeedDialHome`, `TabSwitcherSheet`, `BrowserMenuSheet`, `FindInPageBar`, `Bookmarks/History`, `Downloads`, `Save Offline MHTML + PDF`, `Force Dark`, and `Settings` have ZERO dead buttons, ZERO `TODO` stubs, and ZERO UI overlap with Android system bars or IME keyboard.
   - [ ] Verify **ZERO personal identity data** is stored anywhere in the app.
   - [ ] Run `./gradlew testDebugUnitTest assembleDebug` (if Gradle is available in this environment) or strictly audit all imports, Kotlin types, Compose APIs, and XML resources.
3. **Fix EVERY Gap Found in Phase 1:** If ANY item above is incomplete, broken, or half-done, **fix it completely right now**, log the fix in `MISTAKES_LOG.md`, and update `MASTER_CHECKLIST.md`.
4. **ONLY AFTER Phase 1 is 100% verified and solid**, proceed to Phase 2 below!

---

## 1. PHASE 2 CORE MISSION: THE KILLER FEATURE — AI + MCP LIVE BROWSER AUTOMATION

We are now building the heart and soul of **`NavAI Browser`**: enabling the user to open **ANY website or Indian government/job/scholarship form** (e.g., Bihar RTPS Caste Certificate, UP e-District, SSC, RRB, NSP Scholarship, etc.) inside our real Android Chromium WebView browser, connect **ANY external AI model via standard MCP (Claude, ChatGPT, Gemini, Sarvam, Cursor, or any MCP client)** — OR use our built-in **Zero-MCP Copy/Paste JSON Mode** for free mobile AI apps — and watch the AI accurately fill text fields, dates, radio buttons, checkboxes, and cascading AJAX dropdowns **while ALWAYS pausing safely at CAPTCHA, OTP, Aadhaar/Biometric, Manual File Uploads, Payment, and Final Submit!**

### Non-Negotiable Phase 2 Laws (ZERO EXCEPTIONS)
1. **100% FREE ARCHITECTURE (₹0 FOREVER):**
   - Cloud MCP Relay MUST run on **Cloudflare Workers Free Tier** (100,000 requests/day FREE, Durable Objects or free KV/WebSocket hibernation — specifically verify Cloudflare Workers Free Tier WebSocket Hibernation / Durable Objects free allowance OR provide an ultra-clean **dual free deployment option**: Cloudflare Workers Free Tier + fallback free Node.js/Deno Deploy/Render/Koyeb single-file relay so the user NEVER hits a paywall!).
   - *CRITICAL TECHNICAL CHECK ON CLOUDFLARE FREE TIER:* Cloudflare Workers Free Tier supports **Durable Objects (SQLite-backed Free Tier launched by Cloudflare)** with WebSocket Hibernation! Verify exact `wrangler.toml` config for Free Tier (`new_sqlite_classes` migration for free Durable Objects) AND also include a 1-file standard Node.js/Bun/Deno WebSocket+MCP relay server (`relay-server-node/`) as a 100% free backup (runs free on Koyeb/Render/Glitch/Oracle Free/local PC) so there is ZERO risk of a paid plan error!
2. **ZERO PERSONAL DATA PERSISTENCE (STRICT PRIVACY LAW):**
   - Relay server MUST be **100% STATELESS in-memory forwarding only**. ZERO database logging of form values, ZERO disk storage of PII, ZERO analytics!
   - Android app MUST NOT save user's form answers or personal profile on disk. Any values filled by AI live ONLY in transient RAM during that active form session and disappear when the tab closes.
3. **ZERO AUTOMATED FILE UPLOADS (STRICT MANUAL LAW):**
   - AI MUST NEVER access Android device storage, gallery, or files, and MUST NEVER attempt to automate `<input type="file">`.
   - Whenever the page has a file/photo/signature upload field, `browser_get_form_snapshot` marks it `manual_only: true`, and `browser_fill_fields` MUST reject/skip file inputs and trigger `browser_wait_for_human_step(reason = "MANUAL_FILE_UPLOAD")` so the user uploads files manually!
4. **HARD SECURITY GUARDRAILS:**
   - **Explicit Tab Consent:** AI can ONLY see and control the **single active tab** where the user explicitly tapped `Connect AI MCP`. Switching to another tab automatically pauses AI control unless the user explicitly approves the new tab.
   - **Hard Domain & Field Blacklist (NEVER OVERRIDABLE):**
     - NEVER expose values or allow automation on `<input type="password">`, OTP inputs (`autocomplete="one-time-code"` or label matching OTP/PIN/CVV/MPIN), Credit/Debit Card inputs, or UPI inputs.
     - NEVER allow MCP connection on **Incognito tabs** or known banking/payment gateway domains (`sbi.co.in`, `onlinesbi`, `hdfcbank`, `icicibank`, `axisbank`, `razorpay`, `paytm`, `phonepe`, `billdesk`, `ccavenue`, `payu`, `npci`, `uidai` login/auth OTP steps — customizable editable blacklist + hardcoded core banking blocklist).
   - **1-Tap Red Emergency STOP:** Always visible floating pill/bar whenever MCP is active. Tapping STOP immediately kills JS execution, cancels pending actions, and revokes the active session token in <100ms.

---

## 2. ARCHITECTURE TO BUILD IN PHASE 2

Add these clean modules without breaking anything from Phase 1:

```text
navai-browser/
├── mcp-relay-cloudflare/                 # 100% Free Cloudflare Workers MCP Relay (Stateless)
│   ├── wrangler.toml                     # Free-tier Durable Object (SQLite) + WebSocket config
│   ├── package.json
│   ├── tsconfig.json
│   ├── src/
│   │   ├── index.ts                      # Streamable HTTP / SSE MCP Endpoint + Pairing Router
│   │   ├── sessionRelay.ts               # Stateless Durable Object bridging Phone WebSocket <-> AI MCP JSON-RPC
│   │   └── mcpToolsSchema.ts             # Exact MCP Tool definitions (JSON Schema)
│   └── test/
│       └── relay.test.ts                 # Automated unit tests for MCP JSON-RPC protocol & pairing security
├── mcp-relay-node/                       # 100% Free Backup Relay (Standard Node.js / Koyeb / Render / Local)
│   ├── package.json
│   └── server.mjs                        # Zero-bloat stateless WebSocket <-> MCP HTTP/SSE relay
└── app/src/main/
    ├── assets/
    │   └── js/
    │       └── navai_dom_bridge.js       # Hardened In-Page DOM Snapshot + Action Executor + Visual Highlighter
    └── java/com/navai/browser/
        ├── mcp/
        │   ├── McpModels.kt              # Protocol DTOs, Tool requests/responses, SafetyPauseReason enum
        │   ├── SensitiveDomainGuard.kt   # Hardcoded + user-extensible Banking/Payment/Password/Incognito blocker
        │   ├── DomBridgeController.kt    # Injects navai_dom_bridge.js into WebView & executes async JS commands safely
        │   ├── McpRelayClient.kt         # OkHttp WebSocket client with exponential backoff, heartbeat, pairing token
        │   ├── McpKeepAliveService.kt    # Android Foreground Service so switching to Claude/ChatGPT app NEVER disconnects MCP!
        │   ├── McpSessionManager.kt      # Coordinates Relay <-> Guardrails <-> DomBridge <-> UI Overlay <-> Safety Pause
        │   └── ZeroMcpJsonRunner.kt      # Dual Mode: Copy lightweight Form Snapshot -> Paste AI JSON Action Plan -> Execute!
        └── ui/mcp/
            ├── McpConnectSheet.kt        # Bottom sheet: Connect/Disconnect, Pairing Code, Copy MCP URL, Relay URL setting, Zero-MCP Copy/Paste tab
            ├── McpLiveOverlay.kt         # Live floating mini status bar (current AI step + green/blue pulse + 1-Tap Red STOP button)
            └── HumanStepPauseDialog.kt   # Clear Hindi+English prompt when AI pauses at CAPTCHA / OTP / File Upload / Final Submit + "Resume AI" button
```

---

## 3. DETAILED PHASE 2 IMPLEMENTATION CHECKLIST (100% REQUIRED)

### A. Hardened In-Page JS DOM Automation Bridge (`assets/js/navai_dom_bridge.js`)
- [ ] **2.1 Clean, Token-Efficient Form Snapshot (`getFormSnapshot()`):**
  - Scans visible interactive elements (`input`, `select`, `textarea`, `button`, `a[role=button]`, custom ARIA comboboxes/radios/checkboxes) inside the main document AND same-origin iframes (critical because many Indian NIC/RTPS/e-District govt portals nest forms inside `<iframe>`!).
  - Assigns a stable temporary attribute `data-navai-id="n_1"`, `"n_2"`, etc. to each element.
  - Extracts human-readable label cleanly from: `<label for=...>`, parent `<label>`, `aria-label`, `placeholder`, preceding table cell `<td>` text (very common in Indian govt forms!), and `name`/`id` attributes.
  - Returns a **tiny, clean JSON object** (URL, page title, list of fields with `navaiId`, `tag`, `type`, `label`, `required`, `options` for `<select>`, `checked`, `disabled`, `manualOnly: true` for file/captcha/otp/password fields) — NEVER dumps raw bulky HTML!
  - **NEVER reads or transmits values of `type="password"` or OTP/CVV fields!**
- [ ] **2.2 Real Human-Like Field Filling (`fillFields(actions[])`):**
  - Properly sets values on standard HTML forms **AND** React/Angular/Vue/jQuery/NIC portals by using native prototype setters (`Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set`) + dispatching full event sequence (`focus`, `input`, `change`, `blur`, `keyup`).
  - Supports text, number, email, tel, date (`YYYY-MM-DD` with smart normalization for DD/MM/YYYY govt inputs!), textarea, radio buttons, and checkboxes.
  - Automatically skips and flags any `file`, `password`, `captcha`, `otp`, or `submit/payment` field — NEVER fills or submits them automatically!
- [ ] **2.3 Smart Cascading Dropdown Handler (`selectDropdown(navaiId, valueOrLabel)`):**
  - Matches `<option>` by exact value, exact visible text, or case-insensitive fuzzy/trimmed match (handles Hindi/English govt dropdowns like `"PATNA"`, `"Patna"`, `"पटना"`).
  - Dispatches `change` event AND activates a **Smart `MutationObserver` Wait (up to 4 seconds)** to detect newly populated cascading dropdowns (e.g., choosing **State** → waiting for **District** options to load via AJAX → returning the newly updated dropdown options directly to the AI in the tool response!).
- [ ] **2.4 Safe Element Click & Scroll (`clickElement`, `scrollAndRead`):**
  - `clickElement(navaiId)` checks button text/type FIRST: if button looks like **Final Submit / Pay Now / Confirm Payment / OTP Verify / Delete** (e.g., regex matching `submit|pay|payment|proceed to pay|final|lock|confirm|verify otp|भुगतान|सबमिट`), it **REFUSES auto-click**, scrolls the button into view, highlights it with a pulsing green border, and triggers `Human-in-the-Loop Pause` so the user clicks it manually!
  - Safe clicks (Next section, Tab switch, Add Row, Expand Accordion) work smoothly.
  - `scrollAndRead()` returns visible page text summary, validation errors (`.error`, `.invalid-feedback`, red text alerts), and confirmation/application numbers cleanly.
- [ ] **2.5 Live Visual Highlighter inside WebView:**
  - Injects a non-intrusive CSS highlight class (`navai-active-highlight`: glowing cyan/blue outline + smooth `scrollIntoView({ behavior: 'smooth', block: 'center' })`) around whichever field the AI is currently filling!
  - Injects a pulsing **green highlight** (`navai-human-pause-highlight`) around CAPTCHA / OTP / File Upload / Final Submit elements when pausing for the human!
  - Provides instant `clearAllHighlights()` on STOP or disconnect.

### B. Exact MCP Toolset Exposed to ANY AI Model
Implement standard **MCP (Model Context Protocol — JSON-RPC 2.0 over Streamable HTTP & SSE)** exposing these 8 tools cleanly:
- [ ] `browser_get_active_tab` — Returns active tab URL, title, loading state, and whether human pause is active.
- [ ] `browser_open_url` — Navigates the authorized tab to a specified URL (blocks sensitive banking domains!).
- [ ] `browser_get_form_snapshot` — Returns lightweight structured JSON of all interactive form fields, labels, dropdown options, validation errors, and `manualOnly` flags.
- [ ] `browser_fill_fields` — Batch fills multiple safe text/date/radio/checkbox fields with live visual highlight; returns per-field success/failure report.
- [ ] `browser_select_dropdown` — Selects dropdown option by text/value + waits for cascading AJAX dropdowns and returns newly loaded options!
- [ ] `browser_click_element` — Clicks non-destructive UI buttons/tabs/links (auto-pauses on Final Submit / Payment!).
- [ ] `browser_scroll_and_read` — Scrolls page (`up`/`down`/`top`/`bottom`) and extracts clean readable text / validation errors / application status.
- [ ] `browser_wait_for_human_step` — Explicitly pauses automation with a clear message to the user (e.g., *"कृपया CAPTCHA भरें / फोटो अपलोड करें / फॉर्म जांचकर Resume AI दबाएँ"*), highlights the target element in green, and waits until the user taps **"Resume AI"** (or cancels if user taps **STOP**).

### C. 100% Free Stateless Cloud MCP Relay (`mcp-relay-cloudflare/` + `mcp-relay-node/`)
- [ ] **2.6 Ephemeral Pairing Code & Token Security:**
  - Phone connects via outbound encrypted `wss://` WebSocket to `/ws/device` and receives a short-lived **6-character Pairing Code + cryptographic Bearer session token** (auto-expires after 30 minutes of inactivity or immediately on STOP/Disconnect).
  - External AI client connects to `https://<your-worker>.workers.dev/mcp?session=<token>` (or `Authorization: Bearer <token>`).
  - Relay forwards MCP `initialize`, `tools/list`, and `tools/call` JSON-RPC messages over the WebSocket to the phone and streams back the phone's result.
  - **ZERO storage of messages, ZERO logging of user form values.**
- [ ] **2.7 Complete Deployment Ready for Non-Coder:**
  - Include exact `wrangler.toml` for Cloudflare Workers Free Tier + automated unit test (`relay.test.ts`) verifying `initialize`, `tools/list`, `tools/call` roundtrip, invalid token rejection (`401`), and disconnected phone graceful error!
  - Also include `mcp-relay-node/server.mjs` as a zero-dependency-bloat backup relay with free deployment instructions.

### D. Android MCP UI, Foreground Keep-Alive & Dual Mode
- [ ] **2.8 Android Foreground Service (`McpKeepAliveService.kt`):**
  - Declared properly in `AndroidManifest.xml` (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `POST_NOTIFICATIONS` on Android 13+).
  - Starts ONLY while MCP is actively connected; shows a crisp persistent notification (`"NavAI MCP Active — Connected to Tab"`) with a direct **"STOP MCP"** notification action button!
  - Prevents Android from killing the WebSocket when the user switches to Claude / ChatGPT / Gemini app on the same phone!
- [ ] **2.9 Live Visual Action Overlay (`McpLiveOverlay.kt`) & Human Pause Dialog (`HumanStepPauseDialog.kt`):**
  - Compact floating status strip above the bottom bar showing live action text (e.g., `"AI भर रहा है: जिला → Patna"`) + animated dot + **bright red 1-tap `STOP` button**.
  - When `HumanStepPause` triggers, displays a clear non-blocking bottom banner/card (so the user can still interact with the CAPTCHA/OTP/File Upload box on the webpage!) with a green **"मैंने कर दिया — Resume AI"** button and red **"STOP"** button.
- [ ] **2.10 Dual Mode — Zero-MCP Copy/Paste JSON Mode (`ZeroMcpJsonRunner.kt`):**
  - Inside `McpConnectSheet`, provide a second tab: **"Free Copy-Paste AI Mode (No MCP Needed)"**.
  - Button 1: **"1. Copy Form Prompt for Any AI"** → Automatically copies a ready-made prompt containing the page's clean `getFormSnapshot()` JSON + strict instruction telling ChatGPT/Gemini/Sarvam free app to reply with a clean JSON fill plan (excluding CAPTCHA/OTP/files).
  - Button 2: **"2. Paste AI JSON & Auto-Fill"** → User pastes the AI's JSON reply and taps Run → Browser executes the exact same `DomBridgeController` with live visual highlights, cascading dropdown waits, and Human-in-the-Loop Safety Shield!
  - This guarantees the user can automate forms **immediately on Day 1** even before deploying Cloudflare Relay or if using any free AI app without MCP!

### E. Practical Testing & Verification (Phase 2)
- [ ] **2.11 Automated Tests:**
  - Kotlin unit tests for `SensitiveDomainGuardTest.kt` (verifies banking/payment/password/incognito blocking), `ZeroMcpJsonRunnerTest.kt` (verifies safe JSON parsing & file/password rejection), and `McpProtocolTest.kt`.
  - Relay automated test (`relay.test.ts`) verifying MCP JSON-RPC `initialize`, `tools/list`, `tools/call`, and `401` auth enforcement.
  - Mock Indian Govt Form HTML test fixture (`app/src/test/resources/mock_rtps_caste_form.html`) verifying `navai_dom_bridge.js` handles text fields, cascading State→District→Block dropdowns, file upload manual pause, CAPTCHA pause, and Final Submit pause!
- [ ] **2.12 Build & Tracking Update:** Run build/tests, cross-verify 4–5 times, update `MASTER_CHECKLIST.md`, `MISTAKES_LOG.md`, and `UPDATES_LOG.md`.

---

## 4. FINAL OUTPUT FORMAT (STRICTLY REQUIRED)

Respond in clear **Hindi Devanagari (natural Hindi-English mix)**:
1. Phase 1 की वेरिफिकेशन में क्या मिला और क्या फिक्स किया।
2. Phase 2 में पूरा AI + MCP ऑटोमेशन इंजन, Safety Shield, Keep-Alive Service, Cloudflare Relay और Zero-MCP Copy-Paste Mode कैसे बना।
3. एक नॉन-कोडर के लिए **फ्री Cloudflare Workers पर Relay डिप्लॉय करने** और **किसी भी AI (Claude/ChatGPT/Gemini/Sarvam) से कनेक्ट करने** के आसान स्टेप-बाई-स्टेप निर्देश।
4. पुष्टि कि अब प्रोजेक्ट **Prompt 3 (Quetta Core Powers: AdBlock, Video Sniffer, Privacy Lock & Userscripts)** के लिए तैयार है।
