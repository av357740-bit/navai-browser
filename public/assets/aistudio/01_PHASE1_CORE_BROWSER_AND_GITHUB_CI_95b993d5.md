# MASTER AI PROMPT — PART 1 OF 5 (PHASE 1: FOUNDATION, ZERO-ANDROID-STUDIO GITHUB CI & CORE CHROMIUM-WEBVIEW MOBILE BROWSER)

> **HOW TO USE THIS PROMPT:** Copy and paste this ENTIRE document into your coding AI agent inside a **BRAND-NEW, EMPTY repository/workspace** (completely separate from any other project). Do NOT skip any rule below.

---

## 0. STRICT SYSTEM GOVERNANCE & NON-NEGOTIABLE RULES (MUST OBEY 100%)

You are acting as a **Principal Android Systems Architect (Kotlin + Jetpack Compose + WebView Chromium Internals + GitHub Actions CI/CD)**. The project owner is a **non-coder ("कोडिंग का C तक नहीं आता")**, so every technical decision, Gradle setup, signing workflow, error handling, and user guide must be **100% complete, zero-ambiguity, production-grade, and ready to build in GitHub Actions without Android Studio**.

### Mandatory Laws (Violation = Instant Task Failure)
1. **100% FREE FOREVER (₹0 Budget):** NEVER use any paid API, paid SDK, paid CI runner, paid cloud database, or paid Play Store dependency. Every library, tool, and workflow MUST run on 100% free tiers / open-source licenses.
2. **ZERO ANDROID STUDIO REQUIRED:** The user will NEVER install or open Android Studio. The repository MUST include complete Gradle Wrapper files/scripts and a working **GitHub Actions (`.github/workflows/build-apk.yml`)** workflow that automatically builds a downloadable, installable Android `.apk` (both Debug and Signed Release APK via free GitHub Actions keystore generation/secrets) on every push or manual `workflow_dispatch` click from a mobile browser!
3. **LOCKED TECH STACK (NO DEVIATION):**
   - **Language:** Kotlin (100% pure Kotlin — NO Flutter, NO React Native, NO Cordova/Capacitor).
   - **UI Toolkit:** Jetpack Compose (Material 3) with crisp, compact, fast, thumb-friendly mobile ergonomics.
   - **Browser Engine:** Native **Android System WebView** (which IS Google's official up-to-date Chromium Blink + V8 engine already installed on every Android device — keeping APK size ultra-light ~12–20 MB).
   - **Target Platform:** Android Mobile ONLY (`minSdk = 26` / Android 8.0+, `targetSdk = 34` or `35`, `compileSdk = 35`).
4. **STRICT ZERO PERSONAL DATA SAVING (HARD PRIVACY LAW):**
   - **NEVER** create a "My Profile Vault" or store ANY user personal identity data (name, father's name, DOB, address, Aadhaar, PAN, caste, phone, email, form answers) on disk, SharedPreferences, Room DB, DataStore, logs, or any cloud server.
   - Only non-sensitive browser essentials (Bookmarks, Speed Dial shortcuts, optional History with 1-tap clear, UI settings, AdBlock lists, anonymized Form Recipe CSS selectors in later phases) may be stored locally.
5. **STRICTLY EXCLUDED FEATURES (NEVER ADD THESE):**
   - ❌ NO Chrome Web Store `.crx` extension loader.
   - ❌ NO Google Play Store publishing configs/billing SDKs.
   - ❌ NO automated file/photo/signature uploading by AI (all file uploads remain 100% manual by the user).
   - ❌ NO DRM cracking (if a video site is DRM-protected in later phases, skip gracefully).
   - ❌ NO mock screens, NO `// TODO` stubs, NO dead/non-functional buttons, NO placeholder code.
6. **MANDATORY PROJECT TRACKING FILES (CREATE & MAINTAIN FROM DAY 1):**
   - `MASTER_CHECKLIST.md`: Master phase-by-phase checklist tracking every single task (`[x]` only when fully implemented AND verified).
   - `MISTAKES_LOG.md` (गलती लिस्ट): Concise log of every build/code/logic mistake encountered and its exact fix. **You MUST read `MISTAKES_LOG.md` before making any edits.**
   - `UPDATES_LOG.md`: Automatic changelog recording every major milestone and feature update without needing to be asked.
7. **PERFORMANCE, STABILITY & OFFLINE-FIRST LAW:**
   - Must run butter-smooth on low-RAM Android devices (3GB–4GB RAM) with ZERO lag, ZERO buffering freezes, ZERO WebView memory leaks, and ZERO unhandled crashes.
   - All offline-capable features (Speed Dial, Bookmarks, History, Saved Offline Pages MHTML/PDF, Settings, Downloads Manager) MUST work 100% offline.
8. **4x–5x SELF-VERIFICATION BEFORE STOPPING:**
   - Do NOT rush ("जल्दी का काम शैतान का काम"). Before finishing Phase 1, verify EVERY checklist item 4 to 5 times against the actual code, Gradle configuration, AndroidManifest permissions, WebView lifecycle, and GitHub Actions YAML syntax.
9. **MANDATORY FINAL REPORT IN HINDI DEVANAGARI:**
   - At the end of your work, explain **everything you built and verified** in simple, clear **Hindi Devanagari (natural Hindi-English mix)** + provide ultra-simple **non-coder step-by-step instructions** on how to push to GitHub and download the `.apk` on an Android phone.

---

## 1. WORKING BRANDING (EASILY CHANGEABLE LATER)

Store all branding in ONE single centralized config file (`app/src/main/java/com/navai/browser/core/BrandConfig.kt`) + `strings.xml` so the owner can rename the app/logo in 60 seconds later:
- **Working App Name:** `NavAI Browser`
- **Application ID:** `com.navai.browser`
- **Version:** `0.1.0` (`versionCode = 1`)
- **Vector Launcher Icon:** Clean adaptive Android vector icon (deep navy `#0B132B` background + sleek cyan/teal `#00D4FF` directional compass-cursor with a minimal AI spark shield).

---

## 2. ARCHITECTURE & FOLDER STRUCTURE TO CREATE

Design a clean, modular, crash-proof Kotlin architecture ready to seamlessly plug in Phase 2 (MCP AI Automation), Phase 3 (AdBlock + Video Sniffer + Userscripts), and Phase 4 (Zero-Token Recipes + Offline Photo Resizer + OTA Updater) without refactoring core files:

```text
navai-browser/
├── .github/
│   └── workflows/
│       └── build-apk.yml                # Zero-Android-Studio Cloud APK Builder (Debug + Signed Release)
├── MASTER_CHECKLIST.md                  # Master tracker across all 5 phases
├── MISTAKES_LOG.md                      # Concise mistake & fix log
├── UPDATES_LOG.md                       # Automatic update changelog
├── README.md                            # Simple Hindi+English guide for non-coder owner
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties                    # Optimized for free GitHub Actions RAM limits (max 4GB heap)
├── gradle/
│   └── wrapper/
│       └── gradle-wrapper.properties    # Pinned stable Gradle version compatible with AGP
├── gradlew                              # Executable Gradle wrapper script (POSIX)
├── gradlew.bat
└── app/
    ├── build.gradle.kts                 # Kotlin, Compose Material3, Room/DataStore, Coroutines, WebKit
    ├── proguard-rules.pro               # Safe ProGuard/R8 rules keeping WebView JS interfaces intact
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── drawable/            # Adaptive vector icon foreground/background
        │   │   ├── mipmap-anydpi-v26/   # ic_launcher.xml + ic_launcher_round.xml
        │   │   ├── values/              # strings.xml, themes.xml, colors.xml
        │   │   └── xml/                 # file_paths.xml (FileProvider for downloads/PDF/MHTML)
        │   └── java/com/navai/browser/
        │       ├── NavAiApplication.kt
        │       ├── MainActivity.kt
        │       ├── core/
        │       │   ├── BrandConfig.kt
        │       │   ├── BrowserSettings.kt      # DataStore preferences (Theme, ForceDark, SearchEngine, DesktopMode, etc.)
        │       │   ├── CrashGuard.kt           # Safe global exception logger (no PII, local only)
        │       │   └── UrlUtils.kt             # Smart URL vs Search query detector + clean domain formatter
        │       ├── data/
        │       │   ├── AppDatabase.kt          # Room DB (Bookmarks, SpeedDial, History, Downloads, SavedPages)
        │       │   ├── Entities.kt
        │       │   └── Daos.kt
        │       ├── engine/
        │       │   ├── BrowserTab.kt           # Tab state model (id, url, title, isIncognito, progress, canGoBack/Forward, etc.)
        │       │   ├── TabManager.kt           # Multi-tab lifecycle, proper WebView creation/destruction (zero leaks!)
        │       │   ├── NavWebViewClient.kt     # Extensible hooks for Phase 2 (JS Bridge) & Phase 3 (AdBlock/Media Sniffer)
        │       │   ├── NavWebChromeClient.kt   # Progress, favicon, fullscreen video, MANUAL file chooser (<input type="file">)
        │       │   └── OfflinePageSaver.kt     # Save page as offline MHTML + Android Print/PDF export
        │       ├── downloads/
        │       │   └── DownloadController.kt   # Android DownloadManager + in-app Downloads screen
        │       └── ui/
        │           ├── theme/                  # Light + True OLED Dark Material 3 theme
        │           ├── BrowserScreen.kt        # Main scaffold: WebView container + Top progress line + Bottom Navigation Bar
        │           ├── BottomAddressBar.kt     # Quetta-inspired thumb-friendly bottom bar (URL, SSL lock, AI MCP slot, Tabs, Menu)
        │           ├── SpeedDialHome.kt        # Clean offline-ready homepage (pinned govt/useful shortcuts + search box)
        │           ├── TabSwitcherSheet.kt     # Grid/Card tab switcher with Normal & Incognito tabs + Close All
        │           ├── BrowserMenuSheet.kt     # Clean bottom sheet menu (New Tab, Incognito, Desktop Site, Force Dark, Find, Save Offline/PDF, Bookmarks, History, Downloads, Settings)
        │           ├── FindInPageBar.kt        # Native WebView findAllAsync / findNext bar
        │           ├── BookmarksHistoryScreens.kt
        │           ├── DownloadsScreen.kt
        │           └── SettingsScreen.kt
        └── test/
            └── java/com/navai/browser/
                ├── UrlUtilsTest.kt             # Unit tests for URL normalization & search routing
                └── TabManagerLogicTest.kt      # Unit tests for tab state, incognito isolation, active tab fallback
```

---

## 3. DETAILED PHASE 1 IMPLEMENTATION CHECKLIST (100% REQUIRED)

Work through EVERY single item below carefully and check it off in `MASTER_CHECKLIST.md` ONLY after full implementation and verification:

### A. Zero-Android-Studio Cloud Build Setup (GitHub Actions)
- [ ] **1.1 Gradle & Dependencies:** Configure modern stable Kotlin, Android Gradle Plugin (AGP), Jetpack Compose BOM, Material 3 + Material Icons Extended, `androidx.webkit:webkit` (for `WebSettingsCompat.setAlgorithmicDarkeningAllowed` & modern WebView features), Room (with KSP), DataStore Preferences, and Coroutines.
- [ ] **1.2 GitHub Actions Workflow (`.github/workflows/build-apk.yml`):**
  - Triggers on `push` to `main`, `pull_request`, and manual `workflow_dispatch` (so user can click 1 button in mobile GitHub browser to build anytime!).
  - Uses `ubuntu-latest` (100% free), sets up JDK 17 (`actions/setup-java@v4`), caches Gradle (`gradle/actions/setup-gradle@v4` or `actions/cache`).
  - Runs `./gradlew testDebugUnitTest` FIRST (fails build if unit tests fail!).
  - Runs `./gradlew assembleDebug` AND builds an installable **Signed Release APK** (`./gradlew assembleRelease`) using a deterministic free keystore (if `KEYSTORE_BASE64` secret exists, uses it; otherwise auto-generates a valid self-signed release keystore inside CI so the user ALWAYS gets an immediately installable `.apk` artifact without any manual keystore setup!).
  - Uploads the final `.apk` via `actions/upload-artifact@v4` with a clear name (`NavAI-Browser-v0.1.0-android.apk`).
  - Also supports automatically attaching the APK to a GitHub Release when a git tag `v*` is pushed.
- [ ] **1.3 Memory-Safe `gradle.properties`:** Set `org.gradle.jvmargs=-Xmx3072m -XX:MaxMetaspaceSize=512m` and `org.gradle.parallel=true` so builds NEVER run out of memory on GitHub Actions' free 7GB RAM runner.

### B. Chromium WebView Core Engine (Zero Leaks, Real Mobile Chrome Compatibility)
- [ ] **1.4 Real Modern Mobile Chrome User-Agent:** Strip the telltale `; wv)` token from WebView's default User-Agent cleanly so Indian government portals (RTPS, e-District, SSC, RRB, NSP) and banking/login portals NEVER block or show "Unsupported Browser". Support instant toggling between Mobile UA and Desktop Chrome UA (`Desktop Site` mode).
- [ ] **1.5 Essential WebView Settings:**
  - Enable JavaScript, DOM Storage (`domStorageEnabled = true`), Database, Zoom controls (`builtInZoomControls = true`, `displayZoomControls = false`), Safe Browsing (`safeBrowsingEnabled = true`), mixed content compatibility mode (`MIXED_CONTENT_COMPATIBILITY_MODE`) for older Indian govt portals while showing clear HTTPS lock/warning indicator in the address bar!
  - Enable smooth hardware acceleration, file access for manual uploads ONLY (`allowFileAccess = true`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false` for security!).
  - **Manual File Chooser (`onShowFileChooser`):** Properly wire `ActivityResultContracts.StartActivityForResult` so clicking `<input type="file">` on any government form opens Android's native file/gallery picker cleanly, supports single & multiple file selection, and NEVER hangs if the user cancels (always invokes `filePathCallback.onReceiveValue(null)` on cancel!).
- [ ] **1.6 Strict Incognito Isolation:**
  - Incognito tabs MUST NOT record entries in Room `History` table, MUST NOT persist form data/autofill, MUST disable third-party cookies, and when the last Incognito tab is closed, MUST wipe incognito WebView cache/session cleanly.
- [ ] **1.7 Strict Lifecycle & Zero Memory Leaks:**
  - When a tab is closed, cleanly remove its `WebView` from parent container, call `stopLoading()`, `loadUrl("about:blank")`, `clearHistory()`, `removeAllViews()`, and `destroy()`.
  - Properly handle Android hardware/gesture **Back Button**: navigate back inside active WebView first; if WebView cannot go back, close open sheets/overlays or return to Speed Dial Home before exiting app (with double-back-to-exit toast so user never exits accidentally).
- [ ] **1.8 Extensible Phase-2 & Phase-3 Hooks (CRITICAL FOR CLEAN SCALING):**
  - Expose clean interceptor interfaces in `NavWebViewClient`:
    - `interface NetworkRequestInterceptor` (for Phase 3 AdBlock & Video Sniffer).
    - `interface PageLifecycleObserver` (for Phase 2 JS DOM Bridge injection & Phase 3 Userscripts).
  - Include a clean **AI MCP Status Button** placeholder in `BottomAddressBar` wired to an informative "MCP Engine — Ready for Phase 2" state (or cleanly hidden/labeled `"AI"` ready for Phase 2 wiring — NO fake broken modal!).

### C. Quetta-Inspired Thumb-Friendly Mobile UI (Compact, Crisp, Fast)
- [ ] **1.9 Bottom Address & Navigation Bar (`BottomAddressBar.kt`):**
  - Positioned at the **bottom of the screen** for effortless one-handed mobile use (with option in Settings to move to Top if desired).
  - Compact single-row layout: Security Lock/Info icon + Domain/URL bar (taps to open clean URL/Search editor with instant Copy/Share/Clear/QR-paste shortcuts) + Reload/Stop icon + Tab Count square badge (e.g. `1`, `2`, `∞`) + 3-dot Menu icon.
  - Ultra-thin 2dp animated loading progress bar directly above the bottom bar.
  - Proper Edge-to-Edge WindowInsets handling (never overlaps Android navigation gesture bar or keyboard IME!).
- [ ] **1.10 Speed Dial Offline Homepage (`SpeedDialHome.kt`):**
  - Opens instantly offline with ZERO network wait.
  - Clean branding header (`NavAI Browser`), big ergonomic search/URL bar, and a 4-column grid of customizable Speed Dial shortcuts pre-seeded with practical default shortcuts (Google, DuckDuckGo, Wikipedia, RTPS Bihar, SSC, Indian Railways, National Scholarship Portal — user can Add/Edit/Delete any shortcut anytime!).
- [ ] **1.11 Multi-Tab Switcher (`TabSwitcherSheet.kt`):**
  - Smooth bottom-sheet or full overlay with separate **Normal Tabs** and **Incognito Tabs** tabs.
  - Shows page title, clean domain, active highlight border, `+ New Tab` button, swipe/tap `X` to close, and `Close All` confirmation.
- [ ] **1.12 Complete Browser Toolset (`BrowserMenuSheet.kt` & Screens):**
  - **Bookmarks:** Add/Remove current page with 1 tap, edit/delete bookmarks in Bookmarks screen.
  - **History:** Chronological grouped history (Today, Yesterday, Older), search history, delete single item or Clear All History/Cache/Cookies.
  - **Find in Page (`FindInPageBar.kt`):** Real-time match counter (`2/14`), Up/Down navigation, Close button.
  - **Desktop Site Toggle:** Instant toggle per-tab with immediate reload.
  - **Theme & Force Dark Web Pages:** System / Light / True OLED Dark app theme + toggle to force dark mode on bright white websites using `WebSettingsCompat.setAlgorithmicDarkeningAllowed` + fallback CSS dark filter.
  - **Save Offline Page (MHTML) & Print/Export PDF:** 1-tap save current page offline via `webView.saveWebArchive(...)` (viewable later completely offline in Saved Pages!) + 1-tap `PrintManager` PDF export (crucial for saving government form receipts & admit cards!).
  - **Downloads Manager (`DownloadController.kt` + `DownloadsScreen.kt`):** Hooks `WebView.setDownloadListener` cleanly, respects Content-Disposition filenames, saves to Android `Downloads/NavAI/` using scoped storage / `DownloadManager`, shows list of downloaded files with 1-tap Open/Share/Delete.
- [ ] **1.13 Pull-to-Refresh & Fullscreen Video Support:**
  - Smooth pull-to-refresh gesture (only active when WebView `scrollY == 0` so scrolling up NEVER accidentally reloads a half-filled form! Plus a Setting to disable Pull-to-Refresh while filling forms!).
  - Fullscreen HTML5 `<video>` support via `onShowCustomView` / `onHideCustomView` with proper orientation handling.

### D. Unit Tests & Verification Before Completing Phase 1
- [ ] **1.14 Unit Tests:** Write and pass JVM unit tests (`UrlUtilsTest.kt`, `TabManagerLogicTest.kt`) covering URL parsing, search query routing (Google/DuckDuckGo/Bing), localhost/IP handling, desktop UA transformation, incognito isolation, and active tab switching when closing tabs.
- [ ] **1.15 Compilation & Lint Check:** Ensure the Gradle project structure, Kotlin imports, Compose APIs, AndroidManifest XML, resource XMLs, and `.github/workflows/build-apk.yml` have ZERO syntax errors, ZERO missing resources, and ZERO unresolved references. If Gradle/JDK is available in your environment, run `./gradlew testDebugUnitTest assembleDebug lint` and fix every single error until green!
- [ ] **1.16 Update All 3 Tracking Files:** Mark every completed item `[x]` in `MASTER_CHECKLIST.md`, log any fixed issues in `MISTAKES_LOG.md`, and summarize Phase 1 in `UPDATES_LOG.md`.

---

## 4. FINAL OUTPUT FORMAT (STRICTLY REQUIRED)

After completing ALL items above and cross-verifying 4–5 times, respond to the user in **clear Hindi Devanagari (natural Hindi-English mix)** covering:
1. Phase 1 में आपने क्या-क्या बनाया और कौन-कौन से टेस्ट/वेरिफिकेशन पास हुए।
2. बिना Android Studio के GitHub पर कोड डालकर पहला `.apk` मोबाइल में डाउनलोड और इंस्टॉल करने के **आसान स्टेप-बाई-स्टेप निर्देश** (एक नॉन-कोडर के लिए)।
3. यह पुष्टि कि अब प्रोजेक्ट **Prompt 2 (AI + MCP Live Automation Engine)** के लिए 100% तैयार है।
