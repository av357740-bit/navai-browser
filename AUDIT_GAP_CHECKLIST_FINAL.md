# NavAI Browser — Deep Audit Gap Checklist (60% -> 100% Completion)

Created BEFORE fixing code after line-by-line inspection comparing `QUETTA_50_PLUS_RESEARCH_CHECKLIST.md` + `NAVAI_STRONG_UPGRADE_CHECKLIST.md` against all Android (`app/`), Electron PC (`desktop/`), and Web Preview (`src/`) source files.

## A. Android App (`app/`) Real Gaps
- [x] **A1 (`UrlUtils.kt`):** Enhance `unwrapSearchRedirectUrl` to also unwrap Google AMP wrappers (`/amp/s/<host>/<path>`) + add pure JVM `upgradeToHttpsIfEnabled(url, alwaysHttps)` helper.
- [x] **A2 (`NavWebChromeClient.kt` + `TabManager.kt`):** Wire real `requestFocusNodeHref(Message)` fallback inside `onCreateWindow` when `hitTestResult.extra` and `lastTappedHrefProvider` are both blank, preventing child tabs from sitting on `about:blank` for 3.8s on JS-wrapped search links.
- [x] **A3 (`NavWebViewClient.kt`):** Upgrade `injectTapHintTracker` to capture `pointerdown`, `touchstart`, and `click` on `a[href], [data-href], [data-url], [role="link"]` resolving relative links via `new URL(raw, location.href).href`.
- [x] **A4 (`NavWebViewClient.kt`):** Skip `WebViewClient.ERROR_UNKNOWN` (`-1` on API 23+) and `ERR_CACHE_MISS` in `onReceivedError` so benign redirect aborts do not overwrite loaded pages.
- [x] **A5 (`NavWebViewClient.kt` + `TabManager.kt`):** Make `retryHtml` theme-aware (Light vs Dark based on `forceDarkProvider()`) and include BOTH `"Try Again"` and `"Home"` (`navai://home` intercepted cleanly via `onGoHomeRequested`) buttons.
- [x] **A6 (`TabManager.kt`):** Unwrap search redirect URLs and honor `alwaysUseHttpsProvider()` inside `loadUrlInTab`.
- [x] **A7 (`TabManager.kt`):** Upgrade `warmUpPreconnectHosts` from DNS-only (`InetAddress.getByName`) to DNS + lightweight `HttpsURLConnection` `HEAD` TLS handshake warmup (1500ms timeout) so connections genuinely preconnect.
- [x] **A8 (`TabManager.kt`):** Persist real `android.os.Bundle` via `WebView.saveState(bundle)` on hibernation and restore via `WebView.restoreState(bundle)` (falling back to `loadUrl` if `null`, clearing bundles on `closeTab`/`closeAllTabs`/`destroyAll`).
- [x] **A9 (`UrlUtilsTest.kt`):** Add JVM unit tests for Google AMP `/amp/s/` unwrap and `upgradeToHttpsIfEnabled`.

## B. Electron PC Desktop (`desktop/`) Real Gaps
- [x] **B1 (`desktop/src/renderer/index.html` + `renderer.ts` + `styles.css`):** Separate `#btn-ai-automation` from `#btn-settings` (⚙ button) and build a genuine **Desktop Settings Modal** (7-engine switcher, Always HTTPS, Stop App Redirects, Offline AdBlock, Save History, Specific Clear History / Cookies / Cache / All, Custom Bridge URL, About v1.3.0).
- [x] **B2 (`desktop/src/main.ts` + `preload.ts`):** Persist `alwaysUseHttps`, `stopAppRedirects`, `saveHistoryEnabled` in `StoredConfig`, enforce `alwaysUseHttps` in `resolveUserNavigation` & `will-navigate`, enforce `stopAppRedirects` on non-http schemes, and implement real `navai:update-settings`, `navai:update-speed-dial`, `navai:clear-browsing-data` (`session.clearCache()` + `clearStorageData()`), and `navai:export-bookmarks`.
- [x] **B3 (`desktop/src/main.ts`):** Add `"Back to Home"` (`href="navai://home"`, intercepted in `will-navigate`) alongside `"Retry Page"` inside `buildLoadErrorHtml`, and unwrap Google `/amp/s/` links in `unwrapSearchRedirectUrl`.
- [x] **B4 (`desktop/src/main.ts`):** Add real startup `warmUpDesktopHosts()` (`dns.lookup` + short-timeout `HEAD` TLS preconnect for search engine & top Speed Dial hosts).
- [x] **B5 (`desktop/src/renderer/index.html` + `renderer.ts`):** Add **Edit Speed Dial** mode (pencil button on tile hover) + **Popular Sites Quick-Pin chips** inside Speed Dial Add/Edit modal, plus `Ctrl+D` (Bookmark), `Ctrl+H` (History), `Ctrl+J` (Downloads) shortcuts and Bookmark JSON Export button.
- [x] **B6 (`desktop/src/renderer/renderer.ts`):** Upgrade `createFaviconBadge` with crisp built-in SVG brand badges for offline/govt defaults + `naturalWidth <= 1` fallback guard so zero broken icons or grey globes appear.

## C. Web Preview (`src/` & `index.html` & `tests/`) Real Gaps
- [x] **C1 (`src/core/urlUtils.ts` + `tests/urlUtilsAndRedirect.test.ts`):** Add Google AMP `/amp/s/` unwrap in `unwrapSearchRedirectUrl`, `upgradeToHttpsIfEnabled`, and `getFaviconCandidates` (`https://<domain>/favicon.ico` + fallback URLs) with passing Node tests.
- [x] **C2 (`src/components/SiteFavicon.tsx`):** Provide clean built-in vector emblems for official/govt Speed Dial portals (`serviceonline.bihar.gov.in`, `ssc.gov.in`, `irctc.co.in`, `scholarships.gov.in`, `digilocker.gov.in`, `google.com`, `duckduckgo.com`, `wikipedia.org`, `sarvam.ai`, `chatgpt.com`, `grok.com`, `github.com`) so Home Speed Dial emits **zero 404 console errors** and zero grey DDG globes, while **custom user-added sites** resolve real website favicons (`s2/favicons` -> `/favicon.ico` -> DDG -> crisp monogram on `onerror` or `naturalWidth <= 1`).
- [x] **C3 (`src/data/portalPages.ts` + `DesktopBrowser.tsx` + `InteractiveBrowser.tsx`):** Add interactive `actionLinks` inside portal pages so portal sub-actions navigate cleanly on both PC and Mobile.
- [x] **C4 (`src/components/DesktopBrowser.tsx` + `InteractiveBrowser.tsx` + `src/App.tsx`):**
  - Add Speed Dial **Edit** button + **Popular Quick-Pin Sites** chips in `DesktopBrowser.tsx` (and Popular Quick-Pin chips in `InteractiveBrowser.tsx` Web modal too).
  - Add Search Engine selector, `alwaysUseHttps`, `stopAppRedirects`, Specific Data Cleaners (History / Cache / Cookies / All), and Bookmarks JSON Export inside `DesktopBrowser.tsx` Settings/Library drawers & `InteractiveBrowser.tsx` Settings.
  - Add real Find-in-Page Prev/Next index navigation (`1/N`) inside `DesktopBrowser.tsx`.
- [x] **C5 (`/index.html`):** Add `<link rel="dns-prefetch">` hints for favicon/search CDNs.

## D. Practical End-to-End Verification Checklist (Both Viewports)
- [x] **D1:** Automated test suite passes (`tsx --test tests/*.test.ts src/core/*.test.ts mcp-bridge-cloudflare/test/*.test.ts`).
- [x] **D2:** Cloudflare Bridge (`tsc --noEmit -p mcp-bridge-cloudflare/tsconfig.json`) and Electron Desktop (`tsc -p desktop/tsconfig.json && node desktop/scripts/copy-assets.cjs`) build with 0 errors.
- [x] **D3:** Live Playwright Chromium test on **Desktop (`1440×900`)** & **Mobile (`390×844`)** passes: zero 404 console errors on Home Speed Dial, custom Speed Dial Add/Edit + icon display, Search -> Click Result -> Destination Portal + clickable portal links, Desktop Settings (Search engine, Always HTTPS, Clear Data), Find Prev/Next, Bookmarks Export, clean non-clipped visuals in screenshots.
- [x] **D4:** Web build + lint (`compile_applet` + `lint_applet`) passes cleanly after the final edit.
