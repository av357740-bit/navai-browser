# Quetta Browser & Chromium Speed/Reliability Research Checklist (56 Techniques)

> **Purpose:** Deep research checklist analyzing what makes Quetta Browser and top Chromium-based mobile/desktop browsers load fast, eliminate blank pages on search result clicks, display rich website favicons everywhere, and feel effortless with one-handed gestures — adapted safely for **NavAI Browser** (Cyan-Sky-Blue identity, 0% Firebase, Zero-PII, 100% Free).

---

## Pillar A — Zero-Blank-Page Navigation & Search Result Click Reliability (Items 1–12)
- [x] **1. Unwrap Search Engine Redirect Wrappers (`/url?q=`, `uddg=`, `RU=`):** Decode Google `/url?q=`, `/url?url=`, DuckDuckGo `uddg=`, and Yahoo `RU=` redirect URLs directly into clean `https://` target URLs so navigation skips slow intermediate redirect hops and never stalls on blank redirect stubs.
- [x] **2. Handle `target="_blank"` & `rel="noopener"` Child Windows Without Blank Hangs:** Never rely solely on `view.hitTestResult.extra` (which returns `null` when users tap inner `<h3>`/`<div>`/`<span>` nodes inside Google/Bing/DDG SERP cards).
- [x] **3. Passive Pointer-Tap Href Capture (`__navaiLastTap`):** Attach a lightweight passive `pointerdown` listener on the parent WebView (`el.closest('a[href]')`) to remember the exact tapped link URL + timestamp for instant `onCreateWindow` recovery.
- [x] **4. Asynchronous `requestFocusNodeHref` Fallback:** Use Android WebView's native `requestFocusNodeHref(Message)` fallback when `hitTestResult.extra` is blank.
- [x] **5. Child Tab `about:blank` Watchdog Recovery:** Attach a short (~1.6s) watchdog to newly spawned child tabs (`WebViewTransport`); if the child stays on `about:blank` with zero load progress (common with `target="_blank" rel="noopener"`), automatically load the captured tapped URL or close cleanly back to parent.
- [x] **6. Immediate Viewport Layout Sizing on Window Attach:** Ensure `WebView` gets explicit `MATCH_PARENT × MATCH_PARENT`, `View.VISIBLE`, `requestLayout()`, and `invalidate()` on tab switch/attach so newly opened pages never render a 0px/blank surface.
- [x] **7. Theme-Matched WebView Canvas Background:** Match `webView.setBackgroundColor` to the active theme (`#071A26` in Deep Cyan Dark / Incognito vs `#FFFFFF` in Light) instead of hardcoded white, eliminating blinding flashes during transitions.
- [x] **8. Electron PC `did-fail-load` Recovery Page:** Handle Electron `did-fail-load` (ignoring `-3` `ERR_ABORTED`) with a crisp Cyan-Dark recovery card + Retry/Home buttons instead of leaving a dead white `WebContentsView`.
- [x] **9. Electron PC `setWindowOpenHandler` & `will-navigate` Unwrapping:** Cleanly unwrap search redirects and ignore rogue `about:blank` empty popups when creating new PC tabs.
- [x] **10. Live Clickable SERP Results in Web Preview (`portalPages.ts`):** Render real clickable search result cards with site URLs, snippets, and favicons inside Google/Bing/DDG/Brave preview pages so tapping any search result opens the destination site instead of staying on a dead stub.
- [x] **11. `onRenderProcessGone` Seamless Recovery:** Auto-replace crashed Chromium renderers with reload state rather than frozen blank white screens.
- [x] **12. Safe `intent://` & `browser_fallback_url` Routing:** Extract `S.browser_fallback_url` from Android `intent://` links when Stop App Redirects is active or no app matches, keeping users inside the page seamlessly.

## Pillar B — Raw Speed, Preconnect Warmup & Memory Engineering (Items 13–24)
- [x] **13. Chromium Renderer Priority Boosting (`RENDERER_PRIORITY_IMPORTANT`):** Keep the active tab's Chromium renderer at `RENDERER_PRIORITY_IMPORTANT` (API 26+) so Android never throttles or kills the foreground tab mid-form or mid-scroll.
- [x] **14. Network-Aware Cache Switching (`LOAD_CACHE_ELSE_NETWORK` Offline):** Inspect `ConnectivityManager` `NetworkCapabilities`; when offline, switch WebView cache mode to `LOAD_CACHE_ELSE_NETWORK` so previously visited pages & assets open instantly without stalling.
- [x] **15. Startup Preconnect / DNS Warmup for Search Engine & Top Speed Dial Hosts:** Warm DNS + TLS connections (`HttpURLConnection` HEAD / socket preconnect in background IO + `<link rel="preconnect">`) for the active search engine and top pinned Speed Dial sites right at launch.
- [x] **16. Zero-Latency Local `WebResourceResponse` Ad/Tracker Interception:** Block tracker scripts/requests inside `shouldInterceptRequest` before TCP/TLS handshakes even start, cutting page weight and accelerating First Contentful Paint.
- [x] **17. Per-Tab WebView Hibernation Pool (`maxActiveWebViews`):** Keep active tabs responsive while hibernating idle background WebViews (saving `saveState` Bundle cleanly) so low-RAM devices stay silky smooth.
- [x] **18. Hardware Layer Acceleration (`LAYER_TYPE_HARDWARE`):** Force hardware-accelerated compositing when attached to window so scrolling and CSS animations stay locked at 60–120Hz.
- [x] **19. Non-Blocking Cookie Flushing (`CookieManager.flush()`):** Persist auth/session cookies across multi-step government forms (`RTPS Bihar`, `DigiLocker`, `NSP`) without blocking the UI thread.
- [x] **20. Modern WebView `WebSettings` Fast Path:** Enable `domStorageEnabled`, `databaseEnabled`, `useWideViewPort`, `loadWithOverviewMode`, `LayoutAlgorithm.TEXT_AUTOSIZING`, and `MIXED_CONTENT_COMPATIBILITY_MODE`.
- [x] **21. Static Request Eliminated Bloat:** Keep heavy media sniffers disabled by default so zero per-request DOM/regex bloat slows down normal browsing.
- [x] **22. Instant Desktop/Mobile User-Agent Toggle:** Switch cleanly between modern Mobile and Windows/Linux Desktop User-Agent strings per tab without breaking active auth cookies.
- [x] **23. Single-Pass Passive DOM Bridge Injection:** Inject `navai_dom_bridge.js` lazily only once per navigation without polling timers when AI Automation is idle.
- [x] **24. Smooth Scrolling & Pull-to-Refresh Sync (`setOnChildScrollUpCallback`):** Prevent accidental pull-to-refresh while scrolling up inside inner scrollable containers or PDF/form modals.

## Pillar C — Real Website Icons (Favicon Engine & Caching) (Items 25–32)
- [x] **25. Live Chromium `onReceivedIcon` Capture (Android):** Capture native favicons decoded by Chromium via `WebChromeClient.onReceivedIcon(view, bitmap)` and persist them immediately by host.
- [x] **26. Dedicated Two-Tier Favicon Cache (`LruCache` + `cacheDir/favicons/*.png`):** Store decoded crisp PNG icons in RAM + disk so Speed Dial Home, Bookmarks, History, and Tab Switcher render icons instantaneously with zero repeated network fetches.
- [x] **27. Multi-Source Favicon Fetcher (Default & Custom User-Saved Sites):** Automatically resolve icons for both default sites AND user-added custom bookmarks/Speed Dial entries using Google S2 (`sz=128`), DuckDuckGo IP3, and `/favicon.ico` fallbacks.
- [x] **28. Crisp Vector/Monogram Fallback Badge:** Whenever a site has no reachable icon or user is offline before cache warms, render a balanced brand-tinted rounded monogram badge (never broken-image icons).
- [x] **29. Real Favicons on Start Page Speed Dial Grid (Android, Web, PC):** Show authentic website icons on all pinned + custom-added Speed Dial shortcuts and Popular Site Suggestions.
- [x] **30. Real Favicons on Bookmarks/Favorites & History Rows:** Replace generic static icons with per-domain favicons across Library Favorites and History timelines.
- [x] **31. Real Favicons on Open Tab Cards & Long-Press Link Sheets:** Show site favicons in Tab Switcher cards and Link Context Menu headers for instant visual recognition across 10+ open tabs.
- [x] **32. Electron PC `page-favicon-updated` Capture + Persistent Store:** Capture live favicons inside Electron `WebContentsView`, persist `faviconUrl` on Bookmarks/History/Custom Speed Dial entries, and render crisp `<img>` + fallback badges in the PC renderer.

## Pillar D — Quetta-Grade Gestures & Mobile/PC Ergonomics (Items 33–41)
- [x] **33. Address Bar Horizontal Swipe Tab Switching:** Swipe left/right directly on the bottom/top address bar pill (Quetta signature gesture!) to glide cleanly to the previous or next open tab.
- [x] **34. Address Bar Upward Swipe Tab Switcher:** Swipe up on the address bar pill to pop open the Quetta-style Tab Switcher directly from one-handed thumb position.
- [x] **35. Native Edge Swipe-Back with Smart Parent Tab Return:** Preserve Android predictive/edge swipe-back returning cleanly through `about:blank` -> `parentTabId` -> Home without premature app exit.
- [x] **36. Left-Corner Inline Search Engine Switcher:** 1-tap switcher icon inside the address/search bar supporting 7 engines with crisp brand vector icons.
- [x] **37. Inline `BasicTextField` Omnibox + Clear/Paste Actions:** Edit URLs directly inline inside the address bar with zero modal popups, plus instant domain/query recognition.
- [x] **38. Quetta "Add to Start Page" Sheet + PC Custom Speed Dial Modal:** Let users add custom websites (name + URL) or popular quick sites with automatic real favicon resolution on Mobile, Web Preview, AND Electron PC.
- [x] **39. Grid/List Tab Switcher with Normal / Incognito / Groups + Broom Quick-Clean:** Full Quetta tab manager ergonomics accessible with one hand.
- [x] **40. Keyboard Shortcuts on PC Desktop (`Ctrl+T`, `Ctrl+W`, `Ctrl+L`, `Ctrl+R`, `Ctrl+F`, `Ctrl+H`, `Ctrl+D`):** Fast desktop workflow matching Chrome/Quetta/Arc expectations.
- [x] **41. Live Find-in-Page Bar with Auto-Dismiss on Tab/Home Switch:** Instant match count + up/down stepping without cluttering Home or Incognito switches.

## Pillar E — Privacy, AdBlock, HTTPS & Stability Guard (Items 42–49)
- [x] **42. Host-Indexed Fast Ad & Tracker Blocker + Cosmetic Element Hider:** Built-in out-of-the-box AdBlock with per-site pause and right-click/long-press `Block element...`.
- [x] **43. Always-Use-HTTPS Upgrade Toggle (`shouldOverrideUrlLoading`):** Seamless upgrade of cleartext HTTP URLs when enabled, with smart local/portal exceptions.
- [x] **44. Stop Apps from Opening Unexpectedly (`stopAppRedirects`):** Prevent e-commerce/social links from hijacking users out of the browser unless user-approved.
- [x] **45. Incognito Mode with Screenshot Guard (`FLAG_SECURE`) & Zero History/Cache Leakage:** Isolated ephemeral cookie/history session plus biometric Privacy Vault protection.
- [x] **46. Zero-PII Local Architecture & 0% Firebase:** Zero cloud analytics, zero PII persistence, zero telemetry leaks.
- [x] **47. Algorithmic Dark Mode (`WebSettingsCompat.ALGORITHMIC_DARKENING`) + Deep Cyan OLED Theme:** Eye-friendly dark rendering across web content & browser chrome.
- [x] **48. Readable Page Zoom & Offline MHT/PDF Saving:** Instant 75%–200% zoom control plus offline page snapshot storage.
- [x] **49. Safe Crash Guard (`UncaughtExceptionHandler`) & User-Confirmed SSL Warning:** Recover cleanly from crashes and prompt clearly on untrusted certificates.

## Pillar F — Cross-Platform Parity (Android + PC Electron + Web Preview) (Items 50–56)
- [x] **50. Unified `UrlUtils` Parity (`unwrapSearchRedirectUrl`, `buildSearchUrl`, `extractRootDomain`, `getFaviconUrl`):** Identical URL handling rules tested across Kotlin JVM (`UrlUtilsTest`) and TypeScript (`tests/`).
- [x] **51. Desktop Browser Custom Speed Dial Parity (`DesktopBrowser.tsx` + `desktop/`):** PC users can add/remove custom Speed Dial bookmarks with real icons just like Mobile users.
- [x] **52. Unified 10-Item Context Menu Across Android, Web, and Electron PC:** `Open in new tab`, `Incognito`, `Preview page`, `Copy link`, `Copy text`, `Download`, `Share`, `Block element...`.
- [x] **53. Shared `navai_dom_bridge.js` (`v1.3.0`) + Cyan AI Pointer Across All Platforms:** Same real DOM automation capability on Mobile WebView, Electron PC, and Preview Canvas.
- [x] **54. Responsive Viewport Safety (`1440×900` PC & `390×844` Mobile):** Zero clipping, zero horizontal overflow, clean spacing across every modal and drawer.
- [x] **55. PWA Installability & Offline Service Worker (`manifest.webmanifest`, `sw.js`):** Instant app-like launch on supported desktop/mobile browsers.
- [x] **56. Automated Verification Gate (Unit Tests + TypeScript + Kotlin Audit + Live Chromium Inspection):** Every critical flow verified end-to-end before release.
