# MASTER UPGRADE PROMPT — NEXTGENERA-STYLE PERMANENT MCP CONNECTOR + SARVAM CUSTOM API + MULTI-PAGE LIVE BROWSER AUTOMATION (ZERO FIREBASE, 100% FREE, PUBLIC-SAFE)

> **HOW TO USE THIS PROMPT:** Paste this ENTIRE prompt directly into your **`NavAI Browser`** coding AI agent. It upgrades the confusing DIY relay/copy-paste UI into an ultra-clean, **NextGenEra-style 1-Click Permanent AI Connector** supporting **ChatGPT, Claude, Gemini, Cursor, Grok (MCP + OAuth 2.1 + Direct `?key=`) AND Sarvam AI Custom API (OpenAPI REST)** — with **ZERO Firebase quota usage**, **maximum multi-page live screen automation**, and **strict checklist-driven verification**!

---

## 0. STRICT SYSTEM GOVERNANCE & MANDATORY PRE-WORK PROTOCOL

You are acting as a **Principal Android + MCP Protocol + Cloudflare Edge Systems Architect**. The project owner has **zero coding background ("कोडिंग का C तक नहीं आता")**.

### Mandatory Laws (ZERO EXCEPTIONS)
1. **READ TRACKING FILES FIRST:** Before changing a single line of code, read `MISTAKES_LOG.md`, `MASTER_CHECKLIST.md`, and `UPDATES_LOG.md`.
2. **STRICT CHECKLIST-DRIVEN EXECUTION:** Write a complete numbered Execution Checklist in `MASTER_CHECKLIST.md` BEFORE editing code, execute item-by-item, check off `[x]` ONLY after full implementation + practical verification, and update `MISTAKES_LOG.md` & `UPDATES_LOG.md` automatically.
3. **ZERO FIREBASE (0% FIREBASE QUOTA USAGE FOREVER!):**
   - Do **NOT** use Firebase Firestore, Realtime Database, or Firebase Auth anywhere in this browser or its relay!
   - All live bridging MUST run on **100% FREE Cloudflare Workers + Free-Tier SQLite Durable Objects with WebSocket Hibernation** (100,000 free requests/day, **0 idle requests**, **0 Firebase reads/writes**, **₹0 cost forever**!).
4. **ZERO PERSONAL DATA PERSISTENCE (STRICT PRIVACY LAW):**
   - NEVER store user personal details (name, father's name, DOB, address, Aadhaar, PAN, caste, form answers) on phone storage OR on the cloud relay!
   - The Cloudflare Durable Object stores ONLY hashed connector keys (`keyHash`), connector labels, OAuth client credentials, connection timestamps, and call counts — NEVER any webpage content or form values!
5. **100% MANUAL FILE / PHOTO / SIGNATURE UPLOADS:**
   - AI MUST NEVER read device storage or auto-upload files. Whenever `<input type="file">` appears, AI marks it `manual_only: true` and pauses cleanly with `browser_request_human_permission` so the user manually uploads the file (optionally using our built-in offline Photo/Signature Resizer first).
6. **NO UGLY DIY SETUP ON MAIN SCREEN:**
   - **REMOVE** any confusing user-facing prompts like *"Enter your Cloudflare/Node Relay URL"* or *"Universal Live MCP — Save your permanent universal link in once cloud ChatGPT cursor"* from the main connector UI!
   - Pre-configure the public bridge base URL cleanly inside `BrandConfig.kt` (`DEFAULT_MCP_BRIDGE_URL`, with an optional tucked-away `"Advanced Server URL"` field inside Settings only). On the main **AI Connectors** screen, the user simply taps **"Generate AI Connector"** — just like **NextGenEra AI Cyber Portal**!
7. **4x–5x CROSS-VERIFICATION & ZERO SLOWNESS:**
   - Never leave dead buttons, half-working OAuth routes, broken Sarvam OpenAPI endpoints, or memory leaks. Verify 4–5 times practically before finishing!
8. **FINAL RESPONSE IN HINDI DEVANAGARI:**
   - Summarize everything built, fixed, and verified in simple **Hindi Devanagari (natural Hindi-English mix)** + provide a super-simple non-coder guide for the one-time free Cloudflare bridge publish and connecting **Sarvam Custom API / ChatGPT / Claude / Gemini**.

---

## 1. EXACT UX TARGET: NEXTGENERA-STYLE PERMANENT AI CONNECTOR PANEL (INSIDE ANDROID BROWSER)

Replace/upgrade the browser's AI Connector sheet/screen (`AiConnectorsScreen.kt` / `McpConnectSheet.kt`) so it looks, feels, and works **just like NextGenEra AI Cyber Portal's Connector Panel** — clean, one-handed, zero jargon, 100% permanent until terminated:

### A. Top Live Connection Status Bar
- Shows a crisp live indicator right at the top:
  - **`● CONNECTION LIVE`** (pulsing emerald green dot) — *"Browser Screen Bridge Active • AI can see & control active page"* + shows currently active page title/domain + **1-Tap Red `PAUSE / STOP AI` button**.
  - When offline/disconnected: **`● Reconnecting...`** or **`○ Bridge Paused`** with a **1-Tap `Go Live`** switch.
- Auto-connects silently whenever the browser opens if the user has at least 1 active (non-terminated) AI Connector! (Uses Android Foreground Service ONLY while active so switching to Sarvam / Claude / ChatGPT / Gemini app NEVER drops the live bridge!)

### B. 1-Click "Generate Permanent AI Connector" Card
- User enters a simple **Custom Name** (e.g., `Sarvam Form AI`, `ChatGPT Live Browser`, `Claude Form Filler`, `Gemini Assistant`) and taps **"Generate Connector"**!
- Immediately generates a **PERMANENT** connector (stays active forever across browser restarts, phone restarts, and website page changes until the user explicitly taps **Terminate**!) displaying **7 clean 1-tap Copy fields**:
  1. **`1. Custom Name`** — e.g., `Sarvam Form AI`
  2. **`2. Remote MCP URL (Primary)`** — `https://<bridge-domain>/api/mcp` *(plus short alias `/mcp`)*
  3. **`3. OAuth Client ID`** — e.g., `navai_cid_...`
  4. **`4. OAuth Client Secret`** — e.g., `navai_csec_...`
  5. **`5. Direct Full Link (?key=)`** — `https://<bridge-domain>/api/mcp?key=<bearer_token>` *(1-click paste for clients that support URL key!)*
  6. **`6. Bearer Token`** — `navai_live_...` *(stored securely in Android EncryptedSharedPreferences/Keystore on user's own phone so user can Reveal / Copy / Rotate anytime!)*
  7. **`7. Sarvam AI / Custom REST API`** —
     - **Base API URL:** `https://<bridge-domain>/api/v1/browser`
     - **OpenAPI 3.1 Schema URL (1-Click Import for Sarvam / Custom GPTs):** `https://<bridge-domain>/openapi.json`
     - **Auth Header:** `Authorization: Bearer <6. Bearer Token>` (or `?key=<6. Bearer Token>`)
- Include clean collapsible **1-Tap Setup Guides** inside the sheet for: **Sarvam AI (Custom API)**, **ChatGPT (MCP)**, **Claude (MCP)**, **Gemini (MCP)**, and **Cursor / Grok**!
- *(Keep "Free Copy-Paste AI Mode" ONLY as a neat secondary tab at the bottom for users who have a free AI app without MCP/Custom API — NEVER clutter the main screen with it!)*

### C. "Connected AI Models" List (Permanent Until Terminated!)
- Displays every generated AI connector cleanly in two groups (just like NextGenEra):
  - **Connected & Live AI Models** (Green pulsing dot `LIVE`, Name, Connected date/time in IST, Last Active time, Total Tool Calls count, `Reveal / Copy Bearer Token`, `Copy Direct Link`, `Copy Sarvam API`, `Rename`, and **Red `Terminate` button** with confirmation).
  - **Generated — Awaiting First Call** (Amber dot, collapsible tray with all copy buttons & `Terminate`).
- **Tapping `Terminate`:** Immediately destroys that connector's `keyHash`, OAuth Client ID/Secret, and any active OAuth access tokens on BOTH the Cloudflare Bridge and the phone — that AI can NEVER access the browser again!

---

## 2. MAXIMUM MULTI-PAGE LIVE BROWSER CAPABILITIES (UNIFIED FOR BOTH MCP & SARVAM CUSTOM API!)

Once an AI is connected (via MCP OR Sarvam Custom API), it MUST be able to **see whatever page is currently open on the browser screen**, fill an entire multi-page form automatically (**Page 1 → Click Next → Auto-Read Page 2 → Fill Page 2 → Click Next → Page 3...**), remember context naturally, and **ALWAYS ask user permission before Final Submit / Payment / CAPTCHA / OTP / Manual Photo-Signature Upload!**

### Exact 10-Tool Unified Browser Toolkit
Expose the **EXACT SAME 10 tools** via:
- **MCP JSON-RPC 2.0** (`/api/mcp` & `/mcp`, Streamable HTTP + SSE + OAuth 2.1 PKCE + `?key=` + `Authorization: Bearer`)
- **Sarvam / Custom REST API** (`/api/v1/browser/<tool_name>` POST endpoints + auto-generated `/openapi.json` 3.1 schema with crystal-clear descriptions so Sarvam AI calls them accurately on the very first try!)

| # | Tool Name (MCP & REST `/api/v1/browser/...`) | Purpose & Maximum Capability |
| :-: | :--- | :--- |
| 1 | `browser_get_screen_state` | **THE EYES OF THE AI!** Returns in **1 single lightweight call**: active tab URL, page title, loading state, detected step/page heading (e.g., *"Step 2 of 4: Address Details"*), visible alerts/validation errors, concise readable page text, AND a clean structured list of ALL visible interactive inputs, dropdowns (with options), radio buttons, checkboxes, file inputs (`manualOnly: true`), CAPTCHA hints, and clickable buttons/links (including inside same-origin `<iframe>`s!). |
| 2 | `browser_open_url` | Opens ANY URL in the active tab (waits for page load automatically & returns the new page's `screen_state` so AI saves an extra call!). Blocks blacklisted banking/UPI domains. |
| 3 | `browser_fill_page_batch` | **QUOTA-SAVER SUPER TOOL!** Fills an ENTIRE page's fields (text, number, email, tel, date `YYYY-MM-DD`/`DD/MM/YYYY`, textarea, radio, checkbox, AND non-cascading dropdowns) in **ONE single call** with live glowing blue highlight on each field, proper React/Angular/Vue/NIC event dispatching, and returns exact per-field status + any validation errors! Automatically skips & flags password/OTP/CAPTCHA/file fields. |
| 4 | `browser_select_dropdown` | Selects an option by exact value OR fuzzy visible text (Hindi/English) + activates a **Smart `MutationObserver` Wait (up to 5s)** for cascading AJAX dropdowns (e.g., State → District → Sub-Division → Block → Panchayat → Caste) and returns the newly loaded dependent dropdown options immediately! |
| 5 | `browser_click_element` | Clicks ANY safe button, link, tab, accordion, checkbox, or **"Save & Next / Continue / अगला"** button! Automatically waits up to 8 seconds if clicking triggers navigation or AJAX next-page load, and **automatically returns the NEW page's `screen_state`** so multi-page forms flow smoothly! **HARD GUARD:** If the button matches Final Submit / Pay Now / Confirm Payment / Verify OTP / Lock Application, it **REFUSES auto-click**, highlights the button in pulsing green, and triggers Human Permission Gate! |
| 6 | `browser_execute_page_workflow` | **ULTRA-FAST MULTI-STEP BATCH:** Lets AI send `{ fill: [...], dropdowns: [...], clickNextId?: "n_42" }` in ONE single round-trip! Executes fills → cascading dropdowns → safe Next click → waits for next page → returns Page 2's full `screen_state`! Cuts API/MCP calls by **80%–90%**! |
| 7 | `browser_scroll_and_read` | Scrolls (`down`, `up`, `top`, `bottom`, or to a specific `navaiId`) and returns visible text, tables, status messages, error alerts, or receipt/application numbers. |
| 8 | `browser_navigate_controls` | Supports `back`, `forward`, `reload`, `list_tabs`, `switch_tab` (non-incognito tabs only), and `new_tab` so AI has full navigation control across the browser! |
| 9 | `browser_wait_for_page_load` | Waits cleanly (up to 15s) when a slow Indian government portal is loading/spinning, then returns the fresh `screen_state`. |
| 10 | `browser_request_human_permission` | **SAFETY & PERMISSION GATE:** Pauses automation cleanly for **Final Submit Confirmation**, **CAPTCHA**, **OTP**, **Manual Photo/Signature/Document Upload**, or **Payment**. Scrolls to the target element, highlights it with a pulsing green border, displays a non-blocking Hindi+English permission card on screen (with **"आगे बढ़ें / Allow & Resume AI"** and **"रुकें / STOP"** buttons), and waits cleanly until the user responds! |

### Automatic AI Instructions Embedded in Tool Responses (Built-In Smart Guidance!)
Every `initialize` response and `browser_get_screen_state` response MUST include a concise `assistantGuidance` field telling ANY connected AI (ChatGPT, Claude, Gemini, Sarvam):
1. *"First inspect the current page with `browser_get_screen_state`. Never guess field IDs."*
2. *"Use `browser_fill_page_batch` or `browser_execute_page_workflow` to fill all safe fields on the current page in ONE call to save quota and speed up execution."*
3. *"If the form has multiple pages, click Next/Continue via `browser_click_element` and automatically continue filling Page 2, Page 3, etc. until all pages are complete."*
4. *"NEVER attempt to fill CAPTCHA, OTP, password, payment, or file/photo uploads — always call `browser_request_human_permission` so the human completes that step manually and clicks Resume."*
5. *"Before Final Submit, ALWAYS pause via `browser_request_human_permission(reason='FINAL_SUBMIT_CONFIRMATION')` so the human can review every filled detail and approve submission."*

---

## 3. ZERO-FIREBASE, PUBLIC-SAFE, ULTRA-LOW-QUOTA CLOUD BRIDGE ARCHITECTURE (`mcp-bridge-cloudflare/`)

Build/upgrade the **100% FREE Cloudflare Workers Bridge** so that even if **hundreds of public users** install the APK on their own phones, **Firebase quota is 0% touched** and Cloudflare's **100,000 free requests/day** lasts effortlessly!

### How Multi-User Public Isolation & Quota Saving Works
1. **Unique Device Namespace (`deviceId`):**
   - Each installed browser app automatically generates a cryptographically random `deviceId` (UUIDv4) stored locally in Android Keystore on first launch.
   - Each phone connects to its OWN isolated Durable Object instance (`env.DEVICE_BRIDGE.idFromName(deviceId)`) via **1 persistent outbound WebSocket** using **Cloudflare WebSocket Hibernation (`state.acceptWebSocket(ws)`)**!
   - **CRITICAL QUOTA MAGIC:** Because of **WebSocket Hibernation**, a permanently connected browser that is idle consumes **ZERO (0) billable requests and ZERO CPU time!** Requests are counted ONLY when an AI actively calls a tool!
2. **Permanent Connector Keys + Full OAuth 2.1 PKCE (Exact NextGenEra Compatibility!):**
   - When user taps **"Generate Connector"** in the Android app, the phone calls `/api/device/connectors/create` (authenticated by the phone's private `deviceSecret`!).
   - The Durable Object's **Free-Tier SQLite storage** saves ONLY: `connectorId`, `label`, `tokenHash` (SHA-256), `oauthClientId`, `oauthClientSecretHash`, `createdAt`, `connectedAt`, `lastUsedAt`, `totalCalls`, `revoked: false`. (**ZERO personal form data!**)
   - Supports ALL 4 authentication methods seamlessly (just like NextGenEra):
     1. **OAuth 2.1 PKCE** (`/.well-known/oauth-authorization-server`, `/.well-known/oauth-protected-resource`, `/oauth/register`, `/oauth/authorize` clean one-tap Bearer Token approval page, `/oauth/token` with persistent refresh/access tokens!) → **ChatGPT, Claude, Gemini connect effortlessly!**
     2. **Direct Full Link (`?key=<token>`)** → `/api/mcp?key=...` and `/mcp?key=...`
     3. **Authorization Bearer Header** → `Authorization: Bearer <token>`
     4. **Sarvam Custom REST API** → `POST /api/v1/browser/{tool}` with `Authorization: Bearer <token>` or `?key=<token>`, plus public `GET /openapi.json`!
   - Token format encodes a routing prefix (e.g., `navai_live_<base36DeviceRoute>_<randomSecret>`) so the Cloudflare Worker routes ANY incoming AI request directly to the EXACT user's phone Durable Object in **O(1) with ZERO central database lookup!**
3. **Public Anti-Abuse & Quota-Saving Shield:**
   - **Per-Device Fair-Use Rate Limiter:** Default `400` active tool calls/day per public `deviceId` (plenty for filling 20–40 multi-page forms/day per user thanks to batching!), preventing any single public user or runaway AI loop from exhausting the free tier!
   - **Payload Size Guard:** Cap tool snapshots cleanly (max 64KB trimmed JSON) so requests stay ultra-fast (<300ms roundtrip) and memory-safe.
   - **Instant Terminate:** Tapping `Terminate` on phone calls `/api/device/connectors/:id` (`DELETE`) → immediately marks key revoked in SQLite & rejects all future MCP, OAuth, and Sarvam API calls with `401 Unauthorized`!
   - **Graceful Offline Handling:** If the phone browser is closed when an AI calls a tool, return a helpful structured message (`"NavAI Browser is currently closed on your phone. Please open NavAI Browser so the Live Bridge reconnects automatically, then retry."`) — NEVER hang or crash!

---

## 4. COMPLETE IMPLEMENTATION CHECKLIST (FOLLOW STEP-BY-STEP!)

- [ ] **Step 1 — Audit Existing Code & Clean Up Confusing UI:**
  - Read `MISTAKES_LOG.md`, `MASTER_CHECKLIST.md`, `UPDATES_LOG.md`.
  - Remove confusing user-facing `"Enter Cloudflare URL"` / `"Universal Live MCP"` text from main AI Connectors UI; move custom bridge URL override neatly into `Settings -> Advanced`.
- [ ] **Step 2 — Upgrade Cloudflare Free Bridge (`mcp-bridge-cloudflare/`):**
  - Implement O(1) token-routed Worker (`index.ts`) + Free-Tier SQLite Durable Object with **WebSocket Hibernation** (`deviceBridgeDo.ts`).
  - Implement **Full OAuth 2.1 PKCE** (`/.well-known/oauth-authorization-server`, `/oauth/authorize`, `/oauth/token`, `/oauth/register`) + **MCP Streamable HTTP/SSE** (`/api/mcp` & `/mcp`) + **Sarvam Custom REST API** (`/api/v1/browser/*` & `/openapi.json`).
  - Implement Per-Device Fair-Use Rate Limiter (quota saver), Instant Terminate, and **ZERO personal data storage/logging**.
  - Update `mcp-relay-node/server.mjs` backup relay to support the exact same MCP + Sarvam REST endpoints!
- [ ] **Step 3 — Upgrade In-Page JS DOM Bridge (`assets/js/navai_dom_bridge.js`):**
  - Upgrade to all **10 unified tools**, adding `browser_get_screen_state`, `browser_fill_page_batch`, `browser_execute_page_workflow`, smart multi-page navigation detection, same-origin `<iframe>` support, cascading dropdown `MutationObserver` wait, React/Angular/NIC event compatibility, glowing blue active highlight, pulsing green human-permission highlight, and hard blocks on Password / OTP / CAPTCHA / Manual File Upload / Final Submit / Banking domains!
- [ ] **Step 4 — Upgrade Android Connector UI & Engine (`mcp/` + `ui/mcp/`):**
  - Auto-generate persistent `deviceId` + `deviceSecret` in Android Keystore on first run.
  - Build NextGenEra-style **`AiConnectorsScreen.kt`**: Live Green **`● CONNECTION LIVE`** bar, 1-Click **"Generate Permanent Connector"**, 7-field Copy Card (Name, Remote MCP URL, OAuth Client ID, OAuth Client Secret, Direct Full Link `?key=`, Bearer Token, Sarvam REST API + OpenAPI URL), Connected AI Models list with live stats, Reveal/Copy/Rotate, Rename, and **Red `Terminate` button**, plus 1-tap Setup Guides for **Sarvam AI, ChatGPT, Claude, Gemini, Cursor**.
  - Keep `McpKeepAliveService` (Android Foreground Service) active while bridge is live with 1-tap notification `STOP` button.
  - Keep `McpLiveOverlay` (live step ticker + 1-tap red `STOP`) and non-blocking `HumanPermissionBanner` (Allow/Resume AI + STOP).
- [ ] **Step 5 — Practical Automated Testing & 4–5x Cross-Verification:**
  - Write & run automated tests for:
    1. Cloudflare Bridge Worker (`bridge.test.ts`): Device WebSocket pairing, Connector creation, MCP `initialize`/`tools/list`/`tools/call`, **OAuth 2.1 PKCE flow**, **Sarvam REST `/api/v1/browser/get_screen_state` + `/openapi.json`**, **Terminate -> 401**, Fair-Use Rate Limiter, and **ZERO PII stored in SQLite**!
    2. Multi-Page Mock Govt Form E2E Test (`mock_multipage_govt_form.html`): Verifies AI reads Page 1 → batch-fills Page 1 → clicks Next → automatically receives Page 2 state → handles cascading State/District dropdowns → pauses cleanly on Manual Photo Upload & CAPTCHA & Final Submit!
    3. Android Gradle build + unit tests + ProGuard `@Keep` check (`./gradlew testDebugUnitTest assembleDebug lintDebug`).
  - Cross-verify every item 4–5 times until 100% green, then update `MASTER_CHECKLIST.md`, `MISTAKES_LOG.md`, and `UPDATES_LOG.md`.

---

## 5. FINAL OUTPUT FORMAT (STRICTLY REQUIRED — HINDI DEVANAGARI)

After completing ALL steps and passing ALL tests, reply in clear **Hindi Devanagari (natural Hindi-English mix)**:
1. कौन-कौन से बदलाव और टेस्ट पूरे हुए (NextGenEra जैसा Permanent Connector, Sarvam Custom API + OpenAPI, 10-Tool Multi-Page Live Automation, Zero-Firebase WebSocket Hibernation Bridge)।
2. एक नॉन-कोडर के लिए **एक बार फ्री Cloudflare Bridge लाइव करने** और फिर **Sarvam AI Custom API / ChatGPT / Claude / Gemini** में 1 क्लिक में जोड़ने के आसान स्टेप-बाई-स्टेप निर्देश।
