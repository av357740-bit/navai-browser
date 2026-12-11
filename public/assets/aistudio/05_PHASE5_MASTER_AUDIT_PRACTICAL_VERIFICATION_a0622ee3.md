# MASTER AI PROMPT — PART 5 OF 5 (THE ULTIMATE STRICT PRACTICAL AUDIT, END-TO-END TESTING, BUG FIXING & NON-CODER LAUNCH HANDBOOK)

> **HOW TO USE THIS PROMPT:** Paste this ENTIRE document into your coding AI agent AFTER Phases 1–4 are complete. This prompt does NOT ask for new bloated features — it forces the AI to **practically test, attack, audit, verify, and fix 100% of the entire application** so NOTHING is left 60%–70% done!

---

## 0. YOUR ROLE & ZERO-MERCY AUDIT MANDATE

You are now acting as a **Ruthless Senior Principal Android Engineer, Penetration Tester & QA Lead**. Assume that previous passes left hidden bugs, missing edge cases, unlinked buttons, memory leaks, Gradle build errors, or subtle privacy gaps — **YOUR JOB IS TO FIND EVERY SINGLE ONE OF THEM AND FIX THEM 100% COMPLETELY!**

### Hard Audit Rules
1. **Read `MISTAKES_LOG.md`, `MASTER_CHECKLIST.md`, and `UPDATES_LOG.md` FIRST.**
2. **NO FAKE VERIFICATION ("Paper Passing" is Strictly Forbidden):**
   - Do NOT just claim "everything looks good". Actually inspect EVERY file, trace EVERY button click from UI → ViewModel/Controller → Engine → OS/WebView, and **EXECUTE EVERY POSSIBLE BUILD, LINT, AND AUTOMATED TEST COMMAND** available in your environment!
3. **ZERO UNREQUESTED BLOAT:** Do NOT add random extra features the owner never asked for. Only fix defects, close gaps, strengthen security/performance, and verify 100% completion of Phases 1–4.
4. **4x–5x ITERATIVE FIX & RE-VERIFY LOOP:**
   - After fixing a batch of defects, **re-run the full audit and test suite from scratch** until you get **ZERO compiler errors, ZERO lint blockers, ZERO failing tests, ZERO `TODO`/`FIXME`/stubs, and ZERO privacy violations!**

---

## 1. COMPLETE 10-POINT PRACTICAL AUDIT & FIX PROTOCOL (EXECUTE EVERY SINGLE CHECK!)

### Audit 1: Strict Non-Negotiable Owner Constraints Audit
Grep and inspect the ENTIRE repository to guarantee 100% compliance:
- [ ] **100% Kotlin + Jetpack Compose + Android System WebView** (ZERO Flutter, ZERO React Native, ZERO heavy C++ Chromium fork).
- [ ] **ZERO Android Studio Required:** Verify `.github/workflows/build-apk.yml` has valid syntax, exact JDK 17 + Gradle Wrapper setup, memory-safe heap settings (`-Xmx3072m`), runs unit tests before building, builds an immediately installable signed `.apk`, and uploads it cleanly as an artifact + Release asset on `v*` tags!
- [ ] **ZERO Personal Data Persistence Audit (CRITICAL!):**
  - Inspect EVERY Room `@Entity`, EVERY `DataStore` key, EVERY `SharedPreferences` call, EVERY `Log.d`/`println`, AND EVERY line of `mcp-relay-cloudflare/` and `mcp-relay-node/`.
  - Confirm **ZERO** "Profile Vault" exists and **ZERO** user personal details (name, father's name, DOB, address, Aadhaar, PAN, form answers) are ever written to disk, database, logs, or cloud relay!
  - Confirm `FormRecipeRunner` wipes its transient RAM map immediately after form fill or dismissal!
- [ ] **ZERO Automated File Upload Audit (CRITICAL!):**
  - Confirm `navai_dom_bridge.js` and `DomBridgeController.kt` NEVER attempt to read device files or auto-fill `<input type="file">`, and ALWAYS pause with `MANUAL_FILE_UPLOAD` so the user manually selects & uploads files/photos/signatures!
- [ ] **ZERO Excluded Features:** Confirm NO `.crx` Chrome Web Store code, NO Google Play Billing/Play Store upload plugins, and NO paid API keys or paid services exist anywhere.

### Audit 2: Practical Build, Lint & Unit Test Execution
Run ALL automated verification suites (and fix every single error until 100% GREEN!):
- [ ] **Android Unit Tests:** Run `./gradlew testDebugUnitTest --stacktrace` — verify EVERY test class passes (URL utils, TabManager, SensitiveDomainGuard, ZeroMcpJsonRunner, AdBlockEngine, UserscriptMatcher, MediaSniffer, RecipePrivacyValidator, SarkariImageResizer, SemanticVersion, TabHibernation).
- [ ] **Android APK Compilation:** Run `./gradlew assembleDebug assembleRelease` (or debug + release lint/compile check) — verify BOTH compile cleanly with ProGuard/R8 rules (`proguard-rules.pro`) preserving all `@JavascriptInterface` methods, Kotlinx Serialization / JSON DTOs, Room DAOs, and OkHttp/WebSocket classes!
  - *CRITICAL PROGUARD CHECK:* Verify `@JavascriptInterface` methods and MCP JSON DTOs are explicitly `@Keep`ed in `proguard-rules.pro` so Release APK NEVER crashes or silently breaks JS Bridge / MCP after R8 minification!
- [ ] **Android Static Lint:** Run `./gradlew lintDebug` and fix every Fatal / Error / Security / MissingPermission / Lifecycle leak warning.
- [ ] **Cloudflare & Node MCP Relay Verification:** Run `npm test` (and TypeScript typecheck `npx tsc --noEmit`) inside `mcp-relay-cloudflare/` and verify `mcp-relay-node/server.mjs` syntax (`node --check server.mjs`) + live local roundtrip test!

### Audit 3: Practical End-to-End Mock Indian Government Form Simulation (DOM Bridge Stress Test)
Write and run an automated practical test (using Node.js + JSDOM/Playwright or JVM JS test runner) that loads a realistic **Mock Indian Government Form (`mock_rtps_caste_form.html`)** containing ALL real-world Indian portal traps:
- [ ] Standard text inputs inside `<table><td>` rows without explicit `<label for=...>` (like NIC/RTPS portals!).
- [ ] React/controlled-style input listeners verifying `input` + `change` + `blur` events actually update app state!
- [ ] A **same-origin `<iframe>`** containing nested form fields.
- [ ] **Cascading AJAX Dropdowns:** Selecting `State = Bihar` dynamically populates `District = Patna / Bhojpur / Gaya` after a 500ms delay → verify `selectDropdown` waits via `MutationObserver` and returns the newly loaded District options!
- [ ] **Radio Buttons & Checkboxes** (e.g., Gender Male/Female, Declaration Checkbox).
- [ ] **Hard Security Traps (MUST REFUSE / PAUSE!):**
  - `<input type="password">` → verify value is NEVER read and NEVER filled!
  - `<input type="file" name="applicantPhoto">` → verify marked `manualOnly: true` and triggers `MANUAL_FILE_UPLOAD` pause!
  - CAPTCHA box (`id="txtCaptcha"`) → verify triggers `CAPTCHA_REQUIRED` pause + green highlight!
  - OTP input (`name="mobileOtp"`) → verify triggers `OTP_REQUIRED` pause!
  - Final Submit button (`<button>Final Submit & Proceed to Pay</button>`) → verify `clickElement` REFUSES auto-click, highlights button in green, and triggers `FINAL_SUBMIT_CONFIRMATION` pause!
- [ ] Verify **Emergency STOP** cancels active action queue and removes all highlights immediately!

### Audit 4: Complete UI Wiring & "Zero Dead Buttons" Inspection
Walk through EVERY Composable screen and bottom sheet line-by-line:
- [ ] `BrowserScreen` + `BottomAddressBar` (URL edit, SSL icon, Shield badge, AI MCP button, Reload/Stop, Tab badge, Menu, Progress bar, Edge-to-Edge WindowInsets + IME keyboard overlap check!).
- [ ] `SpeedDialHome` (Add/Edit/Delete shortcut, tap shortcut opens URL, works 100% offline).
- [ ] `TabSwitcherSheet` (Normal & Incognito tabs, New Tab, Close single tab, Close all tabs, Incognito wipe on closing last incognito tab).
- [ ] `BrowserMenuSheet` (Every single menu option wired to a working action/screen — ZERO dead clicks!).
- [ ] `McpConnectSheet` + `McpLiveOverlay` + `HumanStepPauseDialog` (Live MCP tab + Zero-MCP Copy-Paste tab + non-blocking Resume AI + Red Emergency STOP + Foreground Notification STOP button).
- [ ] `ShieldAndMediaSheet` (AdBlock per-site toggle, blocked counter, detected video download, PiP trigger, graceful DRM skip).
- [ ] `PrivacyVaultScreen` (Biometric/PIN gate works with fallback when device has no fingerprint enrolled; locks ONLY Private Tabs/Bookmarks/Private Media — ZERO personal identity storage!).
- [ ] `PluginsAndScriptsScreen` (Add/Edit/Toggle/Delete `.user.js` + toggle Reader Mode, Hindi↔English Translator, Offline Hindi/English TTS, Auto-Scroll).
- [ ] `FormRecipesSheet` (View/Delete recipes, Run 0-Token Recipe with transient RAM-only input + immediate RAM clear).
- [ ] `PhotoResizerScreen` (Manual gallery pick, presets + custom KB/dimensions, live Before/After KB preview, offline processing, Save + 1-tap Delete).
- [ ] `SettingsScreen` + `UpdateAvailableDialog` (Theme, Force Dark, Bottom/Top bar, Search Engine, Pull-to-Refresh toggle, Background Audio toggle, Auto-Clear on Exit, Tab Hibernation limit, Check for Updates via GitHub Releases).

### Audit 5: Security & Permissions Hardening Audit
- [ ] Verify `AndroidManifest.xml` has ONLY strictly necessary permissions (NO `READ_CONTACTS`, NO `ACCESS_FINE_LOCATION`, NO `READ_SMS`, NO `CALL_PHONE`, NO `MANAGE_EXTERNAL_STORAGE`).
- [ ] Verify `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `FileProvider` paths are tightly scoped, and `android:allowBackup="false"` (so private browser data is never leaked to cloud backups!).
- [ ] Verify Banking/UPI domains & Incognito tabs are hard-blocked from BOTH MCP automation AND Userscript injection!
- [ ] Verify `McpRelayClient` only connects over `wss://` (except explicit local debug testing if enabled) and expires pairing tokens cleanly on disconnect/STOP.

### Audit 6: Speed, Memory & Offline Reliability Audit
- [ ] Verify `AdBlockEngine` loads off the Main Thread (`Dispatchers.IO`) so app cold-start is instant (<1 second).
- [ ] Verify `TabManager` + `TabHibernationManager` properly detach & destroy WebViews with ZERO `Activity` context leaks.
- [ ] Verify `SarkariImageResizer` downsamples large bitmaps with `inSampleSize` and recycles intermediate bitmaps to guarantee ZERO `OutOfMemoryError` on 3GB RAM phones.
- [ ] Verify the app starts cleanly and works smoothly in **Airplane Mode (100% Offline)** for Speed Dial, Bookmarks, History, Saved Offline MHTML/PDF pages, Downloads, Photo/Signature Resizer, Form Recipes, Settings, and Offline TTS!

### Audit 7: Fix Every Defect Found & Re-Verify (4–5x Loop)
- [ ] Fix EVERY issue discovered in Audits 1–6 completely (no shortcuts, no workarounds).
- [ ] Re-run ALL build, lint, unit, relay, and mock-govt-form DOM tests after fixes until 100% GREEN.
- [ ] Update `MISTAKES_LOG.md` (with every bug found & fixed), `MASTER_CHECKLIST.md` (verify every single Phase 1–5 box is genuinely `[x]`), and `UPDATES_LOG.md` (mark v1.0.0 Production Ready!).

### Audit 8: Create Ultra-Simple Non-Coder Hindi Launch Handbook (`OWNER_LAUNCH_GUIDE_HINDI.md`)
Create ONE crystal-clear file in the repo root named **`OWNER_LAUNCH_GUIDE_HINDI.md`** written specifically for someone with ZERO coding experience, containing simple numbered steps:
1. **GitHub पर फ्री अकाउंट बनाकर कोड कैसे अपलोड करें** (मोबाइल या PC से)।
2. **बिना Android Studio के GitHub Actions से 1 क्लिक में `.apk` कैसे डाउनलोड करें** और फोन के **Home Screen** पर इंस्टॉल करें।
3. **100% फ्री Cloudflare Workers पर MCP Relay कैसे चालू करें** (5 मिनट का आसान तरीका) और अपने `NavAI Browser` में URL कैसे डालें।
4. **Live MCP Mode (Claude/ChatGPT/Gemini/Sarvam)** और **Zero-MCP Copy-Paste Mode** से जाति प्रमाण पत्र या कोई भी सरकारी फॉर्म कैसे भरें।
5. **भविष्य में नाम या लोगो बदलना हो**, या नया अपडेट फोन में 1 क्लिक में इंस्टॉल करना हो, तो क्या करना है।

---

## 2. FINAL AUDIT REPORT FORMAT (STRICTLY REQUIRED — HINDI DEVANAGARI)

After finishing ALL 8 audits and confirming 100% green verification across the board, present a clear, honest report in **Hindi Devanagari (natural Hindi-English mix)** containing:
1. **प्रैक्टिकल वेरिफिकेशन रिजल्ट्स:** कौन-कौन से बिल्ड, लिंट, यूनिट टेस्ट, Relay टेस्ट और Mock सरकारी फॉर्म टेस्ट चलाए गए और सबका रिजल्ट क्या रहा।
2. **क्या-क्या कमियाँ/बग्स पकड़े गए और उन्हें कैसे 100% ठीक किया गया।**
3. **प्राइवेसी व सिक्योरिटी गारंटी वेरिफिकेशन:** पुष्टि कि ज़ीरो पर्सनल डेटा सेव होता है, फाइल अपलोड 100% मैन्युअल है, बैंकिंग/पासवर्ड/OTP/CAPTCHA हार्ड-प्रोटेक्टेड हैं, और ₹0 खर्च है।
4. **`OWNER_LAUNCH_GUIDE_HINDI.md`** का लोकेशन और अगले 3 आसान स्टेप्स जिनसे यूज़र तुरंत अपना `.apk` फोन में इंस्टॉल करके चला सके!
