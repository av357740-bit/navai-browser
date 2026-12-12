# NavAI Browser — Strong Upgrade & Cross-Verification Checklist

> **Execution Checklist (Checklist 2 of 2):** Concrete engineering deliverables derived from `QUETTA_50_PLUS_RESEARCH_CHECKLIST.md` to eliminate blank pages on search result clicks, display real website favicons everywhere (default + user custom-saved), and add Quetta-grade speed & thumb gestures across Android (`app/`), Web Preview (`src/`), and PC Desktop (`desktop/`) **without changing NavAI's core identity**.

---

## 1. Pure URL Logic & Automated Tests (Kotlin + TypeScript)
- [x] **1.1** Add pure-JVM `unwrapSearchRedirectUrl(rawUrl)`, `extractRootDomain(rawUrl)`, and `buildFaviconCandidates(rawUrl)` in `app/src/main/java/com/navai/browser/core/UrlUtils.kt` (zero `android.*` imports).
- [x] **1.2** Add matching unit tests in `app/src/test/java/com/navai/browser/UrlUtilsTest.kt` for Google `/url?q=`, `/url?url=`, DuckDuckGo `uddg=`, Yahoo `RU=`, root domain extraction, and favicon URL candidates.
- [x] **1.3** Add matching pure TypeScript helpers `unwrapSearchRedirectUrl`, `extractRootDomain`, `getFaviconUrl`, and `getFaviconFallbackUrl` in `src/core/urlUtils.ts`.
- [x] **1.4** Add automated Vitest/Node test file `tests/urlUtilsAndRedirect.test.ts` and verify all Node/TS tests pass cleanly.

## 2. Android Core Blank-Page Fix & Speed Engine (`app/`)
- [x] **2.1** Upgrade `NavWebChromeClient.kt`:
  - Wire live `onReceivedIcon(view, icon)` callback into `TabManager` -> `FaviconCache`.
  - Add passive pointer-tap href recovery + `requestFocusNodeHref` fallback when `hitTestResult.extra` is `null` on search results.
  - Unwrap redirect URLs cleanly before creating child tabs.
- [x] **2.2** Upgrade `TabManager.kt`:
  - Inject lightweight passive `pointerdown`/`click` href capture (`window.__navaiLastTap`) on page lifecycle so Google/Bing/DDG nested cards never drop link targets.
  - Add `about:blank` child-tab watchdog (~1.6s) in `createWebViewForWindow` that rescues stalled `target="_blank" rel="noopener"` tabs using captured href or closes dead blank child tabs cleanly.
  - Set `RENDERER_PRIORITY_IMPORTANT` (API 26+) on active WebViews, theme-matched background color (`#071A26` dark/incognito vs `#FFFFFF` light), and `LOAD_CACHE_ELSE_NETWORK` when offline via `ConnectivityManager`.
  - Add background `warmUpPreconnectHosts()` for the active Search Engine + top Speed Dial domains on startup.
  - Add `switchToAdjacentTab(delta: Int)` for smooth Quetta-style address bar swipe tab switching.
- [x] **2.3** Upgrade `NavWebViewClient.kt`:
  - Unwrap search redirect URLs inside `shouldOverrideUrlLoading` (`/url?q=`, `uddg=`, `RU=`) directly to target URLs.
  - Ensure error recovery page matches active light/dark theme cleanly and ignores benign `ERROR_UNKNOWN`/`net::ERR_ABORTED` transitions.
- [x] **2.4** Upgrade `BrowserScreen.kt` & `BottomAddressBar.kt`:
  - Ensure `activeWebView` gets explicit `MATCH_PARENT` layout params, `VISIBLE`, `requestLayout()`, and `invalidate()` on attach/tab-switch so WebViews never stall blank.
  - Add horizontal swipe left/right on `BottomAddressBar` to switch tabs + upward swipe to open Tab Switcher.

## 3. Android Real Website Icons (Favicons Everywhere)
- [x] **3.1** Create `app/src/main/java/com/navai/browser/core/FaviconCache.kt` (two-tier `LruCache` + `cacheDir/favicons/*.png` disk cache, `storeLiveFavicon`, and IO multi-source fetcher with Google S2 + DuckDuckGo IP3 + `/favicon.ico`).
- [x] **3.2** Create composable `app/src/main/java/com/navai/browser/ui/SiteFavicon.kt` displaying real cached/fetched favicons with crisp brand-tinted rounded monogram fallback.
- [x] **3.3** Wire `SiteFavicon` into:
  - `SpeedDialHome.kt` (both default & user custom-saved Speed Dial grid tiles + `PopularSiteSuggestion` rows).
  - `BookmarksHistoryScreens.kt` (Favorites & History rows).
  - `TabSwitcherSheet.kt` (Open Tab cards).
  - `BrowserScreen.kt` (Long-press Link Context Menu header).

## 4. Web Preview (`src/`) Search Results + Real Favicons + PC Custom Speed Dial
- [x] **4.1** Create `src/components/SiteFavicon.tsx` rendering real site favicons (`google.com/s2/favicons` -> `icons.duckduckgo.com/ip3` -> crisp monogram fallback).
- [x] **4.2** Upgrade `src/data/portalPages.ts`:
  - Add structured clickable `searchResults` list to search engine portals (`google.com`, `duckduckgo.com`, `bing.com`, `search.brave.com`, `ecosia.org`, `yahoo.com`, `yandex.com`) matching user queries dynamically (RTPS Bihar, SSC, Wikipedia, DigiLocker, IRCTC, NSP, Sarvam AI, ChatGPT, Grok, plus smart general results for any query).
  - Add portal cards for `chatgpt.com`, `sarvam.ai`, `grok.com`, `digilocker.gov.in`.
- [x] **4.3** Upgrade `src/components/InteractiveBrowser.tsx` & `src/components/DesktopBrowser.tsx`:
  - Render clickable SERP result cards with `SiteFavicon` so tapping any search result opens the destination site cleanly (zero dead/blank results!).
  - Render `SiteFavicon` on Speed Dial tiles (default + custom user-saved), Bookmarks/Favorites, History, Open Tabs, and Link Context Menu.
  - Add "+ Add Site" custom Speed Dial modal & delete action on `DesktopBrowser.tsx` matching Mobile Speed Dial capability.

## 5. Electron PC Browser (`desktop/`) Blank-Page Prevention, Custom Speed Dial & Real Favicons
- [x] **5.1** Upgrade `desktop/src/main.ts`:
  - Add `did-fail-load` recovery HTML page (ignoring `-3` `ERR_ABORTED`) so failed loads never show a blank white frame.
  - Unwrap Google `/url?q=`, DDG `uddg=`, Yahoo `RU=` redirects in `will-navigate` and `setWindowOpenHandler`, and safely guard empty `about:blank` popups.
  - Capture `page-favicon-updated` events onto tabs, History entries, Bookmarks, and Speed Dial shortcuts; persist customizable `speedDial` array in `StoredConfig` with `DEFAULT_PC_SPEED_DIAL`.
  - Expose `getSpeedDial`, `addSpeedDial`, `removeSpeedDial` over IPC + `preload.ts`.
- [x] **5.2** Upgrade `desktop/src/preload.ts`, `desktop/src/renderer/index.html`, `desktop/src/renderer/renderer.ts`, and `desktop/src/renderer/styles.css`:
  - Render real favicons (`<img>` with clean fallback badge) on Start Page Speed Dial tiles (default + custom user-added), Bookmarks, History, and Tabs.
  - Wire "+ Add Site" modal on the PC Start Page so custom bookmarks show real site icons cleanly.

## 6. Practical Verification, Cross-Checking & Final Build
- [x] **6.1** Run Node/TypeScript tests (`npx --yes tsx --test tests/*.test.ts mcp-bridge-cloudflare/test/*.test.ts`), `npx tsc --noEmit -p mcp-bridge-cloudflare/tsconfig.json`, and `npx tsc -p desktop/tsconfig.json && node desktop/scripts/copy-assets.cjs`.
- [x] **6.2** Run static cross-file audit across all Kotlin files in `app/src/` (checking zero `break`/`continue` in lambdas, zero `android.*` in `UrlUtils.kt`, exact symbol alignment across `FaviconCache`, `SiteFavicon`, `TabManager`, `NavWebChromeClient`, `NavWebViewClient`, `BottomAddressBar`, `SpeedDialHome`, `BookmarksHistoryScreens`, `TabSwitcherSheet`, `BrowserScreen`).
- [x] **6.3** Restart dev server (`restart_dev_server`), open running app in headless Chromium (`playwright-cli`), test practically on Desktop (`1440×900`) and Mobile (`390×844`):
  - Verify real favicons on Home Speed Dial (default + newly added custom site!) and Bookmarks.
  - Search a query -> click a search result link -> confirm destination portal loads cleanly (NOT blank!).
  - Verify zero console errors and zero horizontal overflow/clipping.
- [x] **6.4** Check off every completed item in both checklists, update `MASTER_CHECKLIST.md`, `MISTAKES_LOG.md`, and `UPDATES_LOG.md`, and co-execute `compile_applet` + `lint_applet`.
