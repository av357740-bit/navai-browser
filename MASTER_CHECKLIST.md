# NavAI Browser v1.3.0 (`versionCode = 8`) — Master Execution Checklist

> **Governance Rules:**
> - Read `MISTAKES_LOG.md`, `MASTER_CHECKLIST.md`, and `UPDATES_LOG.md` before every edit.
> - **ZERO Firebase** (0% Firebase quota forever — 100% Free Cloudflare Workers + Free-Tier SQLite Durable Objects with WebSocket Hibernation).
> - **STRICT Zero-PII** (never persist personal details or form values on phone or cloud).
> - **100% Manual File / Photo / Signature Uploads** (AI marks `manualOnly: true` and pauses cleanly).
> - **NavAI Cyan-Sky-Blue Theme** everywhere (NEVER pink, NEVER black status bar).
> - **Architected & Powered by Pravej Ahmad** tastefully in 3–4 strategic places.

---

## v1.3.0 Release Checklist (`versionCode = 8`) — Completed & Verified
- [x] **1-Click Free Cloudflare AI Bridge & No Startup DNS Errors (`deploy-cloudflare-bridge.yml`, `McpSessionManager.kt`, `McpRelayClient.kt`):**
  - Removed startup `Connecting...` / `UnknownHostException` error banners; added explicit **`Connect & Test Bridge`** action (`GET /health`) + GitHub Actions **Deploy Free Cloudflare AI Bridge** workflow.
- [x] **Settings → AI Automation, Grok AI & Add Custom API (`SettingsScreen.kt`, `AiConnectorsScreen.kt`, `McpModels.kt`):**
  - Added prominent **AI Automation** row at top of Settings + wired Sparkles (✨) to **Quick AI Status Sheet**.
  - Added **Grok AI** preset, **Add Custom API** modal (`Name`, `Description`, `API host` HTTPS/wildcard check, `Bearer Token` / `Basic Authentication Header` / `Custom Header`, masked `Token`, `Use in my chats`), **Connected-Only AI Models** split + Default AI selector, separate **Ready Credentials** drawer, and hard permanent delete on **Terminate**.
- [x] **WebView Blank/Black Page Fix, 7 SVG Brand Logos, Long-Press `[N]`, 10-Item Context Menu, Widget & Download Notifications:**
  - Fixed WebView 90% blank/black scroll viewports (`LAYER_TYPE_HARDWARE` / layout sizing), added 7 crisp multi-color vector `<SearchEngineLogo>` marks (`SearchEngineIcons.kt`), added Long-Press `[N]` → New Tab, full 10-item Quetta Context Menu with `Preview page` + `Copy Text` + `Block element...`, **Quetta Home Screen Widget** (`NavAiSearchWidgetProvider`), and Android Download progress/complete notifications (`DownloadController.kt` + `POST_NOTIFICATIONS`).
- [x] **100% Free Windows `.exe` & Linux `.AppImage` PC Desktop Browser (`desktop/` + `build-pc-browser.yml`):**
  - Built multi-tab Electron Chromium shell sharing `navai_dom_bridge.js` (`v1.3.0`) with live Cyan AI Pointer + HUD, Sparkles Quick AI, Custom APIs, and native download notifications.
- [x] **Dual Mobile (Android) ↔ PC Desktop Browser Preview Canvas (`src/`):**
  - Added `DesktopBrowser.tsx`, `AiAutomationHub.tsx`, `AddCustomApiModal.tsx`, `SearchEngineIcons.tsx`, and synced `Mobile (Android)` / `PC Desktop Browser` workspace mode toggle in `App.tsx`.
- [x] **Verification & Parity Audit (`35/35` Unit Tests, Chromium E2E, `82` Kotlin + `12` XML Static Audit, Live Desktop `1440×900` + Mobile `390×844` Inspection):**
  - Passed `npx tsc --noEmit -p mcp-bridge-cloudflare/tsconfig.json`, `npx tsc -p desktop/tsconfig.json && node desktop/scripts/copy-assets.cjs`, `35/35` Vitest/Node tests, headless Chromium `navai_dom_bridge.js` (`v1.3.0`) live test, 0 console errors, and 0 horizontal overflow on desktop & mobile.
- [x] **100% Real-Functionality & Offline PWA Deep Completion Pass (All 4 Stacks):**
  - Fixed Cloudflare DO MCP `initialize`/OAuth handshake promotion + `revoke` in-flight abort; fixed Electron PC `executeDomTool` DOM bridge signatures + added Bookmarks/History/Downloads, Offline AdBlock + cosmetic CSS rules, 10-item right-click context menu, Find-in-Page, 7-credential Rotate/Rename, Custom API `Test`, and Free Copy-Paste AI; fixed Android `DownloadController` Room completion status, `WebView.onResume()`, Preview `WebView.destroy()`, Settings return routing, and real OkHttp Custom API `Test`; replaced Web mock Bridge timer with real `/api/device/ping`, fixed atomic `Open in new tab` + real Cosmetic Element Blocker + Desktop Library/Find/Bookmark/AdBlock/Settings + Animated Cyan AI Cursor Arrow; added complete Offline PWA (`manifest.webmanifest`, `sw.js`, 4 PNG icons, `PwaControls.tsx`).
- [x] **Quetta-Grade Speed, Zero-Blank Search Result Fix & Real Website Icons Everywhere (Double-Checklist Pass):**
  - Researched 56 Quetta/Chromium upgrades (`QUETTA_50_PLUS_RESEARCH_CHECKLIST.md`) and executed `NAVAI_STRONG_UPGRADE_CHECKLIST.md` without changing NavAI's core identity.
  - **Zero-Blank Search Link Fix:** Pure `unwrapSearchRedirectUrl` (Kotlin + TS) unwraps Google `/url?q=`, DDG `uddg=`, Yahoo `RU=`, Bing `/ck/a`; Android passive tap-href capture (`__navaiLinkHint`) + two-stage `about:blank` `WebViewTransport` watchdog (`TabManager.kt` / `NavWebChromeClient.kt`) + Electron `did-fail-load` / `setWindowOpenHandler` recovery (`desktop/src/main.ts`) + real clickable SERP `searchResults` across all 7 engines (`portalPages.ts`, `InteractiveBrowser.tsx`, `DesktopBrowser.tsx`).
  - **Real Website Favicons Everywhere (Default + Custom User-Saved):** Android two-tier `FaviconCache.kt` (`LruCache` + disk `favicons/*.png` + live `onReceivedIcon` + multi-source fallback) & `SiteFavicon.kt`; Web `SiteFavicon.tsx`; Electron `page-favicon-updated` persistence + custom Speed Dial modal; rendered across Home Speed Dial (default + user-added custom shortcuts), Popular Sites, Bookmarks, History, Open Tabs, and Link Context Menu.
  - **Quetta Ergonomics & Verification:** Added Android startup `warmUpPreconnectHosts()`, `RENDERER_PRIORITY_IMPORTANT`, offline `LOAD_CACHE_ELSE_NETWORK`, address-bar horizontal swipe tab switching + upward swipe tab switcher (`BottomAddressBar.kt`); verified **41/41** unit tests, clean `desktop/` + `mcp-bridge-cloudflare/` `tsc`, Kotlin static audit, and live Chromium (`1440×900` & `390×844`).

---

# NavAI Browser v1.2.0 (`versionCode = 7`) — Archive Checklist

---

## Step 0 — Audit & Planning
- [x] Read `MISTAKES_LOG.md`, `UPDATES_LOG.md`, and full upgrade spec (`06_UPGRADE_NEXTGENERA_STYLE_MCP_AND_SARVAM_API.md`).
- [x] Diagnose Back-gesture app-exit bug, RTPS Bihar / `about:blank` multi-window stall, and Video Sniffer per-request overhead.
- [x] Create `MASTER_CHECKLIST.md`.

## Step 1 — Bulletproof Engine Fixes & Bloat Removal
- [x] **1.1 Back Navigation Fix (`BrowserTab.kt`, `TabManager.kt`, `BrowserScreen.kt`, `MainActivity.kt`):**
  - Track `parentTabId: String?` & `groupName: String?` on `BrowserTab`.
  - Fix `TabManager.goBackInActiveTab()` so: (a) skips synthetic `about:blank` entries safely when calling `wv.goBack()`, (b) closes child `window.open()` tab and returns seamlessly to `parentTabId`, (c) returns to Speed Dial Home before exit, (d) double-back exits ONLY from Home.
  - Ensure native Android swipe-back gesture always triggers WebView back — ZERO on-screen back arrow buttons.
- [x] **1.2 RTPS Bihar & Blank-Link Fix (`NavWebChromeClient.kt`, `NavWebViewClient.kt`, `TabManager.kt`, `BrowserScreen.kt`):**
  - Upgrade `NavWebChromeClient.onCreateWindow`: directly open HTTP(S) `hitUrl` in a real child tab; for JS `window.open()` use reliable `WebViewTransport` handoff without mid-load `AndroidView` detachment/recreation.
  - Fix `BrowserScreen.kt` `AndroidView` keying (`remember(activeTab.id)`) so `hibernationStats.liveWebViewCount` never detaches the live WebView mid-navigation.
  - Upgrade `NavWebViewClient.kt`: add `onRenderProcessGone` (auto-recover crashed renderer instead of permanent white screen), `onReceivedError` (clean Cyan-Blue Retry page instead of blank screen), `intent://` `browser_fallback_url` loading, `data:`/`javascript:` scheme safety, `alwaysUseHttps` & `stopAppRedirects` settings, and guaranteed `.gov.in`/`.nic.in` safe handling.
  - Improve viewport & text-autosizing (`LayoutAlgorithm.TEXT_AUTOSIZING` + pinch zoom + `injectGovtModalViewportSafety`) so legacy fixed-width NIC/RTPS popups (like ServicePlus Mobile App banner) fit cleanly and remain scrollable/closable.
- [x] **1.3 Long-Press Link/Image Context Menu (`TabManager.kt`, `BrowserScreen.kt`):**
  - Wire `WebView.setOnLongClickListener` with `hitTestResult` (`SRC_ANCHOR_TYPE`, `SRC_IMAGE_ANCHOR_TYPE`, `IMAGE_TYPE`) to show a Cyan-Blue context sheet (`Open in new tab`, `Open in Incognito tab`, `Copy link address`, `Share link`, `Download`).
- [x] **1.4 Expand Search Engines to 7 (`BrowserSettings.kt`, `UrlUtils.kt`):**
  - Support `Google`, `DuckDuckGo`, `Brave`, `Microsoft Bing`, `Ecosia`, `Yahoo`, `Yandex` (+ custom search URL support).
- [x] **1.5 Remove Video Download / Video Sniffer / Booklist / Extensions / Password / Sync Bloat (`MainActivity.kt`, `BrowserScreen.kt`, `BrowserMenuSheet.kt`, `ShieldAndMediaSheet.kt`, `SettingsScreen.kt`):**
  - Unregister `MediaSnifferInterceptor` & `HlsAndVideoDownloader` from `MainActivity.kt` (eliminating per-request regex/DOM overhead for noticeably faster page loads!).
  - Streamline `ShieldAndMediaSheet.kt` into clean AdBlock & Privacy Shield (zero video detector/downloader/playlist).

## Step 2 — Quetta-Style Cyan-Sky-Blue UI & Deep Sub-Screens
- [x] **2.1 Inline Address Bar + Left-Corner Search Engine Switcher (`BottomAddressBar.kt`):**
  - Keep direct inline `BasicTextField` (zero popup dialog) + seamless Cyan-Sky-Blue status bar.
  - Add clickable left-corner Search Engine icon & dropdown menu (`Google`, `DuckDuckGo`, `Brave`, `Bing`, `Ecosia`, `Yahoo`, `Yandex`) right inside the search bar!
- [x] **2.2 Start Page / Home Dashboard & "Add to Start Page" Sheet (`SpeedDialHome.kt`):**
  - Slogan: `Next-Generation AI Browser · Smart Form Automation`.
  - Subtle footer: `Powered by Pravej Ahmad`.
  - Quick Hub tiles (`Favorites`, `History`, `Downloads`, `Form Recipes`, `Photo Resizer`) + pinned sites + `+ Add` opening full Quetta-style "Add to Start Page" sheet (`POPULAR WEBSITES` + `FEATURE SHORTCUTS`, zero Extensions/Booklist/Playlist).
- [x] **2.3 Unified Library Hub (`BookmarksHistoryScreens.kt` + `DownloadsScreen.kt`):**
  - Top 3-pill switcher (`Favorites` | `History` | `Downloads`) in NavAI Cyan-Blue, search bar, collapsible date groups (`Today`, `Yesterday`, older), Favorites Export/Import JSON, and Downloads + Saved Offline Pages.
- [x] **2.4 Quetta-Style Tab Switcher (`TabSwitcherSheet.kt`):**
  - Search Tabs bar, 3-pill switch (`Normal [N]` | `Incognito` | `Tab Groups`), 3-dot menu (`Recent Tabs`, `Select tabs`, `New tab`, `New Incognito tab`, `New tab group`, `Close all tabs`, `Delete browsing data`), Grid/List view toggle, Broom quick-delete dialog (Last 15 min / 1 hr / 24 hrs / All time), Close All confirmation dialog.
- [x] **2.5 Clean 3-Dot Menu (`BrowserMenuSheet.kt`):**
  - Remove `Detected Videos` / `Booklist` / `Extensions`; keep Quetta 3-card Cyan-Blue layout (`Favorites`, `History`, `Downloads`, `Resizer`, `Settings`; Site card with `Translate to Hindi`, `Show Reader`, `Page Zoom`, `Find on Page`, `Request Desktop Site`, `Form Recipes`, `Save Offline / Print PDF / Vault Save`; Bottom 5-icon bar).
- [x] **2.6 Dedicated Settings Sub-Screens (`SettingsScreen.kt` + `BrowserSettings.kt`):**
  - Top-level Quetta-style Settings navigating to dedicated sub-screens: `Search Engine`, `Appearance`, `Download Settings`, `Accessibility & Performance`, `Privacy Guard` (incl. `Always use HTTPS` + `Stop apps from opening` + `AdBlock`), `Lock Access`, `Manage Data` (incl. `Delete Specific Data`), `Advanced` (tucked-away Custom AI Bridge Server URL override), `About` (`Architected & Powered by Pravej Ahmad` + Free GitHub OTA).

## Step 3 — Zero-Firebase Cloudflare Bridge + Node Backup Relay
- [x] **3.1 Create `mcp-bridge-cloudflare/`:**
  - `wrangler.toml` (`new_sqlite_classes = ["DeviceBridgeDO"]` — Free-Tier SQLite Durable Objects, 0% Firebase!).
  - `src/toolsSchema.ts` (Exact 10 unified browser tools + embedded `assistantGuidance`).
  - `src/openApiSpec.ts` (Auto-generated OpenAPI 3.1 schema at `GET /openapi.json` for Sarvam AI & Custom GPTs).
  - `src/oauthHtml.ts` (Clean 1-tap OAuth 2.1 PKCE approval page).
  - `src/deviceBridgeDo.ts` (WebSocket Hibernation `state.acceptWebSocket(ws)`, SQLite metadata-only connectors table with ZERO PII, OAuth 2.1 PKCE `/oauth/register` `/oauth/authorize` `/oauth/token`, MCP JSON-RPC 2.0 `/api/mcp` & `/mcp` + SSE + `?key=` + `Bearer`, Sarvam REST `/api/v1/browser/{tool}`, 400/day per-device fair-use rate limiter, 64KB cap, instant Terminate -> `401`, graceful offline message).
  - `src/index.ts` (O(1) `navai_live_<deviceRoute>_<secret>` token routing + CORS + `.well-known/oauth-authorization-server` + `.well-known/oauth-protected-resource` + `/openapi.json`).
  - `test/bridge.test.ts` (Automated tests for pairing, connector creation, MCP, OAuth 2.1 PKCE, Sarvam REST + OpenAPI, Terminate -> 401, Rate Limiter, Zero PII in SQLite).
- [x] **3.2 Upgrade `mcp-relay-node/server.mjs`:**
  - Parity with all 10 tools + `/api/mcp` + `/mcp` + `/api/v1/browser/{tool}` + `/openapi.json`.

## Step 4 — Upgrade 10-Tool DOM Bridge & NextGenEra-Style Android AI Connectors
- [x] **4.1 Upgrade `app/src/main/assets/js/navai_dom_bridge.js` (`v1.2.0`):**
  - Implement all 10 unified tools (`browser_get_screen_state`, `browser_fill_page_batch`, `browser_select_dropdown`, `browser_click_element`, `browser_execute_page_workflow`, `browser_scroll_and_read`, etc.) with same-origin `<iframe>` support, cascading `MutationObserver` up to 5s, glowing cyan active highlight, pulsing green human-permission highlight, hard blocks on Password/OTP/CAPTCHA/Manual File Upload/Final Submit, and embedded `assistantGuidance`.
- [x] **4.2 Upgrade Android `mcp/` Engine (`McpModels.kt`, `DomBridgeController.kt`, `McpRelayClient.kt`, `McpSessionManager.kt`):**
  - Persistent `deviceId` + `deviceSecret` + saved connectors metadata (zero PII!) via DataStore.
  - Pre-configured `BrandConfig.DEFAULT_MCP_BRIDGE_URL` (override tucked in `Settings -> Advanced`).
  - Support all 10 tools including multi-page navigation wait + automatic fresh `screen_state` return, `browser_navigate_controls`, `browser_wait_for_page_load`, `browser_request_human_permission`.
  - Auto-connect silently on app launch when ≥1 active connector exists + 1-tap Red `PAUSE / STOP AI`.
- [x] **4.3 Build NextGenEra-Style `AiConnectorsScreen.kt` (and keep `McpConnectSheet.kt` wrapper):**
  - Top `● CONNECTION LIVE` pulsing emerald green bar + active page title + Red `PAUSE / STOP AI`.
  - 1-Click **"Generate Permanent AI Connector"** (Custom Name -> 7 clean 1-tap Copy fields: Name, Remote MCP URL, OAuth Client ID, OAuth Client Secret, Direct Full Link `?key=`, Bearer Token, Sarvam REST API + OpenAPI URL).
  - Collapsible 1-tap Setup Guides: **Sarvam AI (Custom API)**, **ChatGPT (MCP)**, **Claude (MCP)**, **Gemini (MCP)**, **Cursor / Grok**.
  - **"Connected AI Models"** list (Connected & Live + Awaiting First Call) with IST timestamps, call counts, Reveal/Copy/Rotate, Rename, and **Red `Terminate`** button.
  - Secondary `"Free Copy-Paste AI"` tab neatly tucked away + subtle `Powered by Pravej Ahmad` footer.

## Step 5 — Version Bump (`v1.2.0`, `versionCode = 7`) & Full Verification
- [x] Bump `app/build.gradle.kts`, `BrandConfig.kt`, `.github/workflows/build-apk.yml`, `src/core/urlUtils.ts`.
- [x] Create `tests/mock_multipage_govt_form.html` & `tests/dom_bridge_multipage.test.mjs` and verify 10-tool DOM bridge contract + multi-page safe Next vs Final Submit separation.
- [x] Run `npx tsc --noEmit -p mcp-bridge-cloudflare/tsconfig.json`, `npx --yes tsx --test mcp-bridge-cloudflare/test/bridge.test.ts tests/dom_bridge_multipage.test.mjs src/core/*.test.ts`, `node --check mcp-relay-node/server.mjs` (**31/31 PASS**, 0 errors — includes OAuth Client ID/Secret Basic+Post, Token Rotation -> 401, `connectedAt` lifecycle).
- [x] Run **LIVE Headless Chromium E2E test** of `navai_dom_bridge.js` on `tests/mock_multipage_govt_form.html` (caught & fixed stale hidden-step `data-navai-id` collision across Step 1 -> Step 2; verified AJAX cascading `Bihar -> Patna`, safe `Save & Next`, `manualOnly` file/CAPTCHA pause, `FINAL_SUBMIT_CONFIRMATION` block, and pulsing green highlight).
- [x] Run **LIVE Headless Chromium verification** of the upgraded v1.2.0 Web Preview (`http://localhost:3000` desktop 1440×900 & mobile 390×844, 0 console errors, 7-engine inline switcher, NextGenEra AI Connectors 7-field card, RTPS Bihar portal, zero horizontal overflow).
- [x] Run full lexer-based Kotlin static audit across ALL 80 `app/src/` `.kt` files (**0 syntax/delimiter errors, 0 Firebase imports, 100% signature alignment**).
- [x] Co-execute `compile_applet` and `lint_applet`.
- [x] Update `MASTER_CHECKLIST.md`, `MISTAKES_LOG.md`, and `UPDATES_LOG.md`.
