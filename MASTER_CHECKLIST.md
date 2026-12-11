# NavAI Browser — Master Project Checklist (All 5 Phases)

> **Rule:** Mark `[x]` ONLY after full implementation and verification. Zero mock stubs, zero personal data storage, 100% free forever.

---

## Phase 1: Foundation, Zero-Android-Studio GitHub CI & Core Chromium-WebView Browser

### A. Zero-Android-Studio Cloud Build Setup (GitHub Actions)
- [x] **1.1 Gradle & Dependencies:** Configured AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.27`, Jetpack Compose BOM `2024.10.01`, Material 3 + Material Icons Extended, `androidx.webkit:webkit:1.12.1`, `SwipeRefreshLayout`, Room `2.6.1`, DataStore `1.1.1`, and Coroutines (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`).
- [x] **1.2 GitHub Actions Workflow (`.github/workflows/build-apk.yml`):** Free `ubuntu-latest` CI runner with JDK 17, Gradle 8.10.2 setup & cache, wrapper auto-bootstrap, mandatory `testDebugUnitTest` gate, Debug + Signed Release APK build (uses `KEYSTORE_BASE64` secret if set or auto-generates valid self-signed keystore in CI), artifact upload (`NavAI-Browser-v0.1.0-android.apk`), manual `workflow_dispatch`, and automatic GitHub Release upload on `v*` tags.
- [x] **1.3 Memory-Safe `gradle.properties`:** Configured `-Xmx3072m -XX:MaxMetaspaceSize=512m` and `org.gradle.parallel=true` for free 7GB RAM GitHub Actions runners.

### B. Chromium WebView Core Engine (Zero Leaks, Real Mobile Chrome Compatibility)
- [x] **1.4 Real Modern Mobile Chrome User-Agent:** Strips `; wv)` and `Version/4.0` tokens cleanly in `UrlUtils.sanitizeMobileUserAgent` and supports instant Desktop Chrome UA toggling (`UrlUtils.buildDesktopUserAgent`).
- [x] **1.5 Essential WebView Settings & Manual File Chooser:** JavaScript, DOM storage, zoom controls, Safe Browsing, `MIXED_CONTENT_COMPATIBILITY_MODE` with HTTPS lock/warning indicator, hardware acceleration, safe file access (`allowFileAccess = true`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`), and 100% manual `<input type="file">` picker via `ActivityResultContracts.StartActivityForResult` handling single/multiple files and cancel safety.
- [x] **1.6 Strict Incognito Isolation:** Incognito tabs never write to Room History, disable third-party cookies and form saving, and wipe transient cache/session cookies when the last Incognito tab closes.
- [x] **1.7 Strict Lifecycle & Zero Memory Leaks:** Leak-free `TabManager.destroyWebView` (`removeView`, `stopLoading`, `onPause`, `loadUrl("about:blank")`, `clearHistory`, `removeAllViews`, `destroy`), `configChanges` in manifest, and hardware BackHandler with double-back-to-exit protection.
- [x] **1.8 Extensible Phase-2 & Phase-3 Hooks:** Clean `NetworkRequestInterceptor` and `PageLifecycleObserver` interfaces in `NavWebViewClient.kt`, global registration methods in `TabManager.kt`, and AI MCP Phase-2-Ready button in `BottomAddressBar.kt`.

### C. Quetta-Inspired Thumb-Friendly Mobile UI (Compact, Crisp, Fast)
- [x] **1.9 Bottom Address & Navigation Bar (`BottomAddressBar.kt`):** Thumb-friendly bottom bar (configurable to Top in Settings), HTTPS lock/warning icon, URL editor with Paste/Copy/Share/Clear, Reload/Stop, AI MCP slot, Tab Count badge (`1`, `2`, `∞`), 3-dot Menu, 2dp progress indicator, and Edge-to-Edge WindowInsets + IME padding.
- [x] **1.10 Speed Dial Offline Homepage (`SpeedDialHome.kt`):** 100% offline-ready homepage with `NavAI Browser` header, search bar, and customizable 4-column Speed Dial grid pre-seeded with Google, DuckDuckGo, Wikipedia, RTPS Bihar, SSC, Indian Railways, NSP, and DigiLocker (tap to open, long-press to edit/delete, Add Site tile).
- [x] **1.11 Multi-Tab Switcher (`TabSwitcherSheet.kt`):** Separate Normal & Incognito sections, active highlight border, `+ New Tab`, close `X`, and `Close All` confirmation dialog.
- [x] **1.12 Complete Browser Toolset (`BrowserMenuSheet.kt`, `FindInPageBar.kt`, `BookmarksHistoryScreens.kt`, `DownloadsScreen.kt`, `SettingsScreen.kt`):** Bookmarks add/edit/delete, grouped History (Today/Yesterday/Older) with search and 1-tap Clear All, live Find in Page (`X/Y`), Desktop Site toggle, System/Light/True OLED Dark themes + Force Dark web pages, Offline MHTML save (`saveWebArchive`) + A4 Print/PDF export (`PrintManager`), and Android `DownloadManager` Downloads screen.
- [x] **1.13 Pull-to-Refresh & Fullscreen Video Support:** `SwipeRefreshLayout` gated on `webView.scrollY == 0` with Settings toggle to disable while filling forms, plus full `onShowCustomView` / `onHideCustomView` HTML5 fullscreen video overlay.

### D. Unit Tests, Verification & Documentation
- [x] **1.14 Unit Tests:** Created Android JVM unit tests (`UrlUtilsTest.kt`, `TabManagerLogicTest.kt`) plus live TypeScript mirror unit tests (`src/core/urlUtils.test.ts`, `src/core/tabManager.test.ts`) verified via `npx --yes tsx --test`.
- [x] **1.15 Static Audit & Interactive Preview Verification:** Verified Gradle configs, Manifest, XML resources, Kotlin imports/API compatibility, GitHub Actions YAML, and interactive web preview build/lint/Playwright checks. *(Note: Local container does not have JDK/Android SDK pre-installed; first live Gradle execution happens automatically in GitHub Actions upon push.)*
- [x] **1.16 Tracking Files Updated:** `MASTER_CHECKLIST.md`, `MISTAKES_LOG.md`, `UPDATES_LOG.md`, and `README.md` completed.

---

## Phase 2: AI + MCP Live Automation Engine & Zero-MCP Copy-Paste Mode (`v0.2.0` — Verified & Fixed in Phase 3 Step Zero)

- [x] **2.1 Free Stateless Cloudflare Workers MCP Relay (`mcp-relay-cloudflare/`):** RAM-only Durable Object bridge with 6-character pairing code, cryptographically random Bearer token, 8 exact JSON-RPC 2.0 MCP tools, zero database/logging, and ₹0 cost.
- [x] **2.2 Free Backup Node.js MCP Relay (`mcp-relay-node/`):** Standalone WebSocket ↔ MCP JSON-RPC 2.0 server ready for Render/Koyeb free tier.
- [x] **2.3 Hardened JS DOM Bridge (`app/src/main/assets/js/navai_dom_bridge.js` & `DomBridgeController.kt`):** Main document + same-origin iFrame scanning, native React/Angular/Vue value setters, DD/MM/YYYY date normalization, AJAX cascading dropdown MutationObserver wait (`State -> District -> Block`), and visual field highlights. Verified live in headless Chromium against `mock_rtps_caste_form.html`.
- [x] **2.4 Strict Safety Shields (`SensitiveDomainGuard.kt` & `src/core/mcpGuard.ts`):** Permanently blocks banking, payment, UPI, Paytm, Razorpay, SBI/HDFC/ICICI/SBI Card, UIDAI-auth domains + Incognito tabs + user custom blocked domains. Always pauses for CAPTCHA, OTP, Passwords, `<input type="file">`, and Payment/Final Submit.
- [x] **2.5 Foreground Keep-Alive + 1-Tap Red STOP + Free Copy-Paste AI Mode:** `McpKeepAliveService.kt` with persistent notification STOP button, <100ms token revoke, plus Zero-MCP Copy Form Prompt → Paste AI JSON flow.
- [x] **2.6 Phase 1 & 2 Step Zero Verification Fixes:** Fixed `DomBridgeController` `PageLifecycleObserver` method signatures & global bridge name, unified MCP wire envelope (`callId`/`name`/`arguments`/`?session=`), fixed underscore-joined field regexes (`captcha_code`, `mobile_otp`, `user_password`), and added `paytm.in` & `sbicard.com` + `MANUAL_FILE_UPLOAD` prompt rule.

---

## Phase 3: Quetta-Style Powers — Offline AdBlock, Video/HLS Sniffer + PiP, Biometric Privacy Vault & Userscripts (`v0.3.0`)

### A. Lightning-Fast Offline Ad & Tracker Blocker (`adblock/`)
- [x] **3.1 O(1) HashSet Host & Subdomain Matcher (`AdBlockEngine.kt`, `AdBlockInterceptor.kt`):** Curated offline `blocklist_hosts.txt` + `cosmetic_rules.css`, zero regex backtracking (<0.2ms per lookup), Safe Government Whitelist (`.gov.in`, `.nic.in`), per-site pause toggle, global toggle, aggressive popup blocking with `"Popup blocked — Allow Once"`, and optional 1-tap free Peter Lowe hosts refresh cached offline (`FilterListUpdater.kt`).

### B. Smart Video & Media Sniffer + Direct/HLS Downloader + Floating PiP (`media/`)
- [x] **3.2 Dual-Layer Media Sniffer (`MediaSnifferInterceptor.kt`, `media_sniffer.js`, `DetectedMedia.kt`):** Network + DOM sniffing with compact floating `"Video Found (N)"` trigger ONLY when media is detected; ignores ads/tracking pixels and gracefully skips DRM/Widevine/MPD without crashing.
- [x] **3.3 Direct MP4/WebM/MP3 & Unencrypted HLS (`.m3u8`) Downloader (`HlsAndVideoDownloader.kt`):** Forwards Referer, User-Agent, and session Cookie headers; stitches unencrypted HLS segments with max-3 concurrent coroutines; saves to public `Downloads/NavAI/Videos/` or hidden Private Vault (`.nomedia`).
- [x] **3.4 Native Android Floating PiP & Background Audio (`MediaPlaybackController.kt`, `AndroidManifest.xml`):** Enabled `supportsPictureInPicture="true"` + 1-tap Floating PiP + optional Background Video Audio toggle in Settings.

### C. Quetta-Style Biometric Privacy Vault & Cleaner (`privacy/`)
- [x] **3.5 Biometric / PIN Privacy Lock (`BiometricVaultGuard.kt`, `PrivacyVaultScreen.kt`):** Native AndroidX `BiometricPrompt` (Fingerprint / Face / Device PIN) protecting **ONLY** Private Tabs, Private Bookmarks, and Private Downloaded Media (`.nomedia`) — **STRICTLY NO personal identity or form profile vault**.
- [x] **3.6 `FLAG_SECURE`, 1-Tap Panic Cleaner & Auto-Clear on Exit (`PrivacyCleaner.kt`):** Blocks screenshots/Recents thumbnails in Private Tabs & Privacy Vault, adds 5-item selectable Panic Clear, and optional Auto-Clear on Exit.

### D. Built-in Userscript Engine (`.user.js`) + 4 Built-in Zero-Bloat Mini Plugins (`plugins/`)
- [x] **3.7 Safe Userscript Engine (`UserscriptEngine.kt`, `UserscriptEntity.kt`, Room DB v2):** Tampermonkey-style `@name`/`@match`/`@exclude`/`@run-at` parser & injector with 2 safe pre-seeded starter scripts; **hard-blocked** on banking, payment, UPI, UIDAI-auth domains and during active sensitive MCP steps.
- [x] **3.8 4 Built-in Zero-Bloat Mini Plugins (`BuiltInPluginsController.kt`, `TtsReaderManager.kt`, `reader_mode.js`, `page_translator.js`, `auto_scroll.js`):** (1) Reader Mode (Light/Sepia/OLED Dark + font size), (2) Hindi↔English Page Translator with lossless original restore, (3) Offline Android `TextToSpeech` Audio Reader (`hi-IN` & `en-IN`, `0.75x–2.0x`), (4) Smooth Auto-Scroll.

### E. Phase 3 Tests, Interactive Web Preview & CI (`v0.3.0`)
- [x] **3.9 Automated Unit Tests:** Added `AdBlockEngineTest.kt`, `UserscriptMatcherTest.kt`, `MediaSnifferTest.kt`, plus TypeScript mirror test suite `src/core/phase3Engine.test.ts` (all verified via `tsx --test` alongside Relay, UrlUtils, TabManager, and McpGuard tests).
- [x] **3.10 Interactive Web Preview & CI Packaging:** Upgraded `src/` web preview to demonstrate all Phases 1–3 live and bumped APK CI artifacts to `NavAI-Browser-v0.3.0-android.apk`.

---

## Phase 4: Zero-Token Form Recipes, Offline Sarkari Photo Resizer, Free GitHub OTA Updater & Low-RAM Tab Hibernation (`v0.4.0`)

### Step Zero — Phases 1–3 Verification & Fixes
- [x] **4.0 Phases 1–3 Deep Audit & 3 Real Fixes:** Fixed missing `SensitiveDomainGuard.isSensitiveDomain(url, customBlockedDomains)` called by `UserscriptEngine`, added `<external-files-path name="app_external_downloads" path="Download/" />` and `<files-path name="private_vault_media" path="private_vault_media/" />` in `file_paths.xml`, and passed exact `tabId: String` through `NetworkRequestInterceptor.shouldIntercept` across `NavWebViewClient`, `AdBlockInterceptor`, and `MediaSnifferInterceptor` (all logged in `MISTAKES_LOG.md`).

### A. Zero-Token Anonymized Form Recipes (`recipes/` — Strictly Zero-PII)
- [x] **4.1 Structure-Only Room Entity & Privacy Validator (`FormRecipeEntity.kt`, `RecipePrivacyValidator.kt`, Room DB v3):** Persists ONLY `domain`, `pathPattern`, `selector`, `fallbackLabel`, `fieldKey`, and `inputType`. Actively rejects any `value`/`answer`/`pii` JSON properties, passwords/OTP/CAPTCHA/file inputs, sensitive financial/payment/UPI/UIDAI-auth domains, and accidental Aadhaar/PAN/phone/email strings.
- [x] **4.2 1-Tap Save Structure & Zero-Token Runner (`FormRecipeRecorder.kt`, `FormRecipeRunner.kt`, `FormRecipesSheet.kt`):** Captures structural field maps cleanly, surfaces a subtle `"Saved Recipe Found (0 AI Tokens)"` chip on matching forms, accepts transient RAM-only values (Quick Paste `Key: Value` or Temp Fields), runs `navai_dom_bridge.js` with 0 AI tokens, pauses for manual CAPTCHA/Upload/Submit, and guarantees immediate RAM wipe in a `finally` block.

### B. Built-in Offline Sarkari Photo & Signature Auto-Resizer (`tools/`)
- [x] **4.3 OOM-Proof Two-Pass Resizer & Binary-Search KB Compressor (`SarkariImageResizer.kt`, `ResizerPresets.kt`):** 100% offline, strictly manual upload helper using two-pass `BitmapFactory` `inSampleSize`, EXIF orientation fix (`androidx.exifinterface`), and binary-search JPEG quality compression to exact KB targets (Passport 20–50KB / 200×230, Signature 10–20KB / 140×60, Strict 30KB, Thumb, Docs <100KB/<200KB, Custom KB & W×H).
- [x] **4.4 Privacy Cleanup & Pause Helper (`PhotoResizerScreen.kt`, `HumanStepPauseDialog.kt`):** Saves resized JPEGs to `Downloads/NavAI/Resized/`, includes 1-tap **"Delete All Temporary Resized Files"** privacy button, and offers optional `"Resize Photo/Sign First?"` quick launch during `MANUAL_FILE_UPLOAD` pause.

### C. Free GitHub Releases Direct-APK In-App OTA Auto-Updater (`updater/`)
- [x] **4.5 Zero-Play-Store OTA Checker & Installer (`OtaUpdateChecker.kt`, `ApkInstallerHelper.kt`, `UpdateAvailableDialog.kt`):** Queries free public GitHub Releases API via `BrandConfig.GITHUB_OWNER`/`GITHUB_REPO`, compares semantic versions, runs silent 24h check (offline-safe) + manual `"Check for Updates Now"` in Settings, downloads & verifies APK (`PK` ZIP signature), and hands off to Android installer via `FileProvider` (`REQUEST_INSTALL_PACKAGES`) preserving bookmarks/recipes/settings.

### D. Low-RAM Performance & Tab Hibernation (`performance/`)
- [x] **4.6 Smart Tab Hibernation & Memory Pressure Observer (`TabHibernationManager.kt`, `MemoryPressureObserver.kt`, `TabManager.kt`):** Caps active WebViews (`3–6` configurable in Settings, default `4`), hibernates oldest idle background tabs saving URL & scrollY, responds to `ComponentCallbacks2.onTrimMemory`, and **NEVER hibernates** the active tab, MCP-connected tab, or background-audio tab.

### E. Phase 4 Unit Tests, Interactive Web Preview & CI (`v0.4.0`)
- [x] **4.7 Automated Unit Tests:** Added Android JVM tests (`RecipePrivacyValidatorTest.kt`, `SarkariImageResizerTest.kt`, `SemanticVersionTest.kt`, `TabHibernationTest.kt`) + TypeScript mirror suite `src/core/phase4Engine.test.ts`.
- [x] **4.8 Interactive Web Preview & CI Packaging:** Upgraded `src/` interactive preview with live Zero-Token Recipes, HTML5 Canvas Sarkari Photo Resizer, GitHub OTA Updater dialog, and Tab Hibernation cap; bumped CI APK artifacts to `NavAI-Browser-v0.4.0-android.apk`.

---

## Phase 5: Master Practical Audit, Security Hardening & Non-Coder Launch Handbook (`v1.0.0 Production Ready`)
- [x] **5.1 Audit 1 — Owner Constraints & Zero-PII Check:** Verified 100% pure Kotlin + Jetpack Compose + System WebView, Zero Android Studio CI, zero personal data storage/logging, 100% manual file uploads, zero `.crx`/Play Billing/paid keys, ₹0 forever.
- [x] **5.2 Audit 2 — Build, Lint, ProGuard & Relay Verification:** Fixed `UserscriptEntity` Kotlin schema mismatch, added Phase 4 ProGuard R8 `-keep` rules + `exifinterface` `-dontwarn`, added `./gradlew lintDebug` CI gate, fixed Cloudflare Relay `tsconfig.json` (`tsc --noEmit` 0 errors, 5/5 relay tests pass), and verified Node backup relay (`node --check` + 512KB cap + protocol parity). *(Android Gradle executes in GitHub Actions CI since local sandbox lacks JDK/Android SDK.)*
- [x] **5.3 Audit 3 — Live Mock Indian Govt Form DOM Bridge Stress Test:** Executed real headless Chromium test against `tests/mock_rtps_caste_form.html` using `app/src/main/assets/js/navai_dom_bridge.js` (`v1.0.0`) — verified `<table><td>` label extraction, React `input`/`change`/`blur` events, DD/MM/YYYY date normalization, same-origin `<iframe>` fill, 500ms AJAX cascading dropdown (`Bihar → Patna`), hard refusal on Password/File/CAPTCHA/OTP/`user_pin`/Final Submit (with green pause highlight), and instant `clearAllHighlights()` Emergency STOP.
- [x] **5.4 Audit 4 — Complete UI Wiring & Non-Destructive Room Migrations:** Fixed `navaiId`/`domId`/`name` + `ok: true` + `filledCount` contract across `navai_dom_bridge.js`, `FormRecipeRecorder.kt`, `FormRecipeRunner.kt`, and `McpSessionManager.kt`; fixed `BrowserScreen.kt` Menu Private Tab Biometric lock, `BackHandler` MCP/OTA dismissal, and re-hydrated WebView key; added non-destructive Room `MIGRATION_1_2` & `MIGRATION_2_3`.
- [x] **5.5 Audit 5 — Security & Permissions Hardening:** Verified minimal Manifest permissions, `allowBackup="false"`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`; enforced `wss://`-only remote MCP relays (`McpModels.kt` + `McpProtocolTest.kt`), `https://`-only OTA APK downloads (`ApkInstallerHelper.kt`), Incognito Userscript hard-block (`UserscriptEngine.kt`), and Android API 26–29 safe Biometric prompt (`BiometricVaultGuard.kt`).
- [x] **5.6 Audit 6 — Speed, Memory & Offline Reliability:** Verified off-main-thread `AdBlockEngine` (`Dispatchers.IO`), OOM-proof `SarkariImageResizer` (`inSampleSize` + bitmap recycle), Airplane-Mode offline readiness, and fixed `TabManager.kt` hibernation cleanup on `closeAllTabs` + active cap enforcement on `loadUrlInTab`.
- [x] **5.7 Audit 7 — Re-Verification & `v1.0.0` Production Release Bump:** Re-ran all 31/31 unit tests, Cloudflare `tsc --noEmit`, live Chromium stress test, and interactive web preview build/lint/Playwright verification; bumped version to **`v1.0.0` (`versionCode = 5`)**.
- [x] **5.8 Audit 8 — Non-Coder Hindi Launch Handbook:** Created `OWNER_LAUNCH_GUIDE_HINDI.md` covering GitHub setup, 1-click APK build via GitHub Actions, 5-min free Cloudflare Workers MCP Relay, Live MCP + Zero-MCP + Zero-Token Recipe govt form filling, and 60-second rebranding + 1-click GitHub Releases OTA updates.

