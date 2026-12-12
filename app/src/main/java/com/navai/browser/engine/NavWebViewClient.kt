package com.navai.browser.engine

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.navai.browser.core.UrlUtils
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Pending user-confirmed SSL certificate prompt (e.g. legacy state NIC sub-portals).
 * Strict security default: never auto-bypasses without explicit user confirmation.
 */
data class PendingSslError(
    val tabId: String,
    val host: String,
    val primaryError: Int,
    val handler: SslErrorHandler
)

/**
 * Extensible hook for AdBlock request interception.
 */
interface NetworkRequestInterceptor {
    fun shouldIntercept(tabId: String, view: WebView, request: WebResourceRequest): WebResourceResponse?
}

/**
 * Extensible hook for JS DOM Bridge injection and lifecycle observers.
 */
interface PageLifecycleObserver {
    fun onPageStarted(tabId: String, view: WebView, url: String) {}
    fun onPageFinished(tabId: String, view: WebView, url: String) {}
}

class NavWebViewClient(
    private val tabId: String,
    private val isIncognito: Boolean,
    private val forceDarkProvider: () -> Boolean,
    private val alwaysUseHttpsProvider: () -> Boolean = { false },
    private val stopAppRedirectsProvider: () -> Boolean = { false },
    private val onUrlUpdated: (tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onLoadingChanged: (tabId: String, isLoading: Boolean) -> Unit,
    private val onSslStatusChanged: (tabId: String, hasSslError: Boolean) -> Unit,
    private val onPageCommittedForHistory: (tabId: String, title: String, url: String) -> Unit,
    private val onSslErrorChallenge: ((PendingSslError) -> Unit)? = null,
    private val onRenderCrashRecover: ((tabId: String) -> Unit)? = null,
    private val onGoHomeRequested: ((tabId: String) -> Unit)? = null
) : WebViewClient() {

    private val requestInterceptors = CopyOnWriteArrayList<NetworkRequestInterceptor>()
    private val lifecycleObservers = CopyOnWriteArrayList<PageLifecycleObserver>()

    fun addRequestInterceptor(interceptor: NetworkRequestInterceptor) {
        requestInterceptors.addIfAbsent(interceptor)
    }

    fun removeRequestInterceptor(interceptor: NetworkRequestInterceptor) {
        requestInterceptors.remove(interceptor)
    }

    fun addLifecycleObserver(observer: PageLifecycleObserver) {
        lifecycleObservers.addIfAbsent(observer)
    }

    fun removeLifecycleObserver(observer: PageLifecycleObserver) {
        lifecycleObservers.remove(observer)
    }

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest
    ): WebResourceResponse? {
        for (interceptor in requestInterceptors) {
            val intercepted = interceptor.shouldIntercept(tabId, view, request)
            if (intercepted != null) return intercepted
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val rawUrl = uri.toString()

        if (rawUrl.equals("navai://home", ignoreCase = true) || scheme == "navai") {
            onLoadingChanged(tabId, false)
            onGoHomeRequested?.invoke(tabId)
            return true
        }

        // Unwrap search engine redirect wrappers (/url?q=, uddg=, RU=, /ck/a, /amp/s/) on main frame
        // so tapping Google/Bing/DDG search results lands directly on the target site with zero blank stall.
        if ((scheme == "http" || scheme == "https") && request.isForMainFrame) {
            val unwrapped = UrlUtils.unwrapSearchRedirectUrl(rawUrl)
            if (unwrapped != rawUrl &&
                (unwrapped.startsWith("https://", ignoreCase = true) ||
                    unwrapped.startsWith("http://", ignoreCase = true))
            ) {
                val upgradedTarget = if (alwaysUseHttpsProvider() && unwrapped.startsWith("http://", ignoreCase = true)) {
                    val targetHost = runCatching { Uri.parse(unwrapped).host?.lowercase() }.getOrNull().orEmpty()
                    val isLocal = targetHost == "localhost" || targetHost == "127.0.0.1" ||
                        targetHost.startsWith("192.168.") || targetHost.startsWith("10.")
                    if (!isLocal && targetHost.isNotBlank()) "https://${unwrapped.removePrefix("http://")}" else unwrapped
                } else {
                    unwrapped
                }
                view.loadUrl(upgradedTarget)
                return true
            }
        }

        // Optional HTTPS-only upgrade for public web hosts (skips localhost / local IP)
        if (scheme == "http" && request.isForMainFrame && alwaysUseHttpsProvider()) {
            val host = uri.host?.lowercase().orEmpty()
            val isLocal = host == "localhost" || host == "127.0.0.1" || host.startsWith("192.168.") || host.startsWith("10.")
            if (!isLocal && host.isNotBlank()) {
                val upgraded = uri.buildUpon().scheme("https").build().toString()
                view.loadUrl(upgraded)
                return true
            }
        }

        // Keep ALL standard web, offline, blob, data, and javascript URLs inside Chromium WebView
        if (scheme == "http" || scheme == "https" || scheme == "file" ||
            scheme == "about" || scheme == "blob" || scheme == "data" || scheme == "javascript"
        ) {
            return false
        }

        // Handle intent:// links safely: try fallback URL if app isn't installed or app redirects are blocked
        if (scheme == "intent") {
            onLoadingChanged(tabId, false)
            return try {
                val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                if (stopAppRedirectsProvider()) {
                    if (!fallbackUrl.isNullOrBlank() &&
                        (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))
                    ) {
                        view.loadUrl(fallbackUrl)
                    }
                    return true
                }
                val canResolve = intent.resolveActivity(view.context.packageManager) != null
                if (canResolve) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    view.context.startActivity(intent)
                } else if (!fallbackUrl.isNullOrBlank() &&
                    (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))
                ) {
                    view.loadUrl(fallbackUrl)
                }
                true
            } catch (_: Exception) {
                true
            }
        }

        // Respect "Stop apps from opening" for non-essential third-party deep links (still allow tel/mailto/upi)
        val essentialExternal = scheme == "tel" || scheme == "mailto" || scheme == "sms" || scheme == "upi"
        if (stopAppRedirectsProvider() && !essentialExternal) {
            onLoadingChanged(tabId, false)
            return true
        }

        onLoadingChanged(tabId, false)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(view.context.packageManager) != null) {
                view.context.startActivity(intent)
            }
            true
        } catch (_: Exception) {
            true
        }
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        val safeUrl = url ?: return
        if (safeUrl == "about:blank") return
        // Critical for Single-Page Apps (React/Angular/NIC portals using pushState) so back state stays exact!
        onUrlUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val safeUrl = url ?: return
        if (safeUrl == "about:blank") return
        onSslStatusChanged(tabId, false)
        onLoadingChanged(tabId, true)
        onUrlUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
        injectTapHintTracker(view)
        lifecycleObservers.forEach { it.onPageStarted(tabId, view, safeUrl) }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        val safeUrl = url ?: return
        onLoadingChanged(tabId, false)
        if (safeUrl == "about:blank") return
        onUrlUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
        injectTapHintTracker(view)

        // Persist session cookies immediately for NIC/RTPS redirects in non-incognito tabs
        if (!isIncognito) {
            runCatching { CookieManager.getInstance().flush() }
        }

        // Improve mobile readability of oversized Bootstrap/NIC modal popups (e.g. RTPS ServicePlus popup)
        // so the close (X) button is never pushed off-screen on narrow phones.
        val host = runCatching { Uri.parse(safeUrl).host?.lowercase() }.getOrNull().orEmpty()
        if (host.endsWith(".gov.in") || host.endsWith(".nic.in")) {
            injectGovtModalViewportSafety(view)
        }

        // Apply CSS dark-mode fallback if Force Dark is enabled
        if (forceDarkProvider()) {
            injectForceDarkFallback(view)
        } else {
            removeForceDarkFallback(view)
        }

        // Record history strictly for non-incognito http(s) pages
        if (!isIncognito && (safeUrl.startsWith("http://") || safeUrl.startsWith("https://"))) {
            val pageTitle = view.title?.takeIf { it.isNotBlank() } ?: safeUrl
            onPageCommittedForHistory(tabId, pageTitle, safeUrl)
        }

        lifecycleObservers.forEach { it.onPageFinished(tabId, view, safeUrl) }
    }

    private fun injectTapHintTracker(view: WebView) {
        val js = """
            (function() {
              if (window.__navaiTapTrackerInstalled) return;
              window.__navaiTapTrackerInstalled = true;
              var reportTap = function(e) {
                try {
                  var bridge = window.__navaiLinkHint;
                  if (!bridge || typeof bridge.onTap !== 'function') return;
                  var el = e.target;
                  var targetEl = el && el.closest
                    ? el.closest('a[href], [data-href], [data-url], [role="link"]')
                    : null;
                  if (!targetEl) return;
                  var rawHref = targetEl.href
                    || targetEl.getAttribute('href')
                    || targetEl.getAttribute('data-href')
                    || targetEl.getAttribute('data-url')
                    || '';
                  if (!rawHref || rawHref.charAt(0) === '#' || /^javascript:/i.test(rawHref)) return;
                  var resolved = new URL(rawHref, location.href).href;
                  if (/^https?:\/\//i.test(resolved)) {
                    bridge.onTap(resolved);
                  }
                } catch(_) {}
              };
              document.addEventListener('pointerdown', reportTap, { capture: true, passive: true });
              document.addEventListener('touchstart', reportTap, { capture: true, passive: true });
              document.addEventListener('click', reportTap, { capture: true, passive: true });
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceError
    ) {
        super.onReceivedError(view, request, error)
        if (!request.isForMainFrame) return
        val failedUrl = request.url?.toString().orEmpty()
        if (failedUrl.isBlank() || failedUrl == "about:blank") return
        val errorCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) error.errorCode else 0
        val errorDesc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            error.description?.toString() ?: "Unable to connect"
        } else {
            "Unable to connect"
        }
        // Skip aborted / cancelled redirect preflights so they never blank out loaded pages
        if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && errorCode == ERROR_UNKNOWN) ||
            errorDesc.contains("ERR_ABORTED", ignoreCase = true) ||
            errorDesc.contains("ERR_BLOCKED_BY_CLIENT", ignoreCase = true) ||
            errorDesc.contains("ERR_CACHE_MISS", ignoreCase = true)
        ) {
            onLoadingChanged(tabId, false)
            return
        }
        onLoadingChanged(tabId, false)
        // Render a theme-aware Cyan-Blue offline/retry screen with both Try Again + Home buttons
        val isDarkErrorCard = forceDarkProvider() || isIncognito
        val bgHex = if (isDarkErrorCard) "#071A26" else "#F8FAFC"
        val cardHex = if (isDarkErrorCard) "#0D2737" else "#FFFFFF"
        val textHex = if (isDarkErrorCard) "#E6F7FF" else "#0F172A"
        val mutedHex = if (isDarkErrorCard) "#B8DCEB" else "#475569"
        val borderRgba = if (isDarkErrorCard) "rgba(0,212,255,.35)" else "#BAE6FD"
        val safeUrlHtml = failedUrl
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val safeDescHtml = errorDesc
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val retryHtml = """
            <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
            <style>
              body{font-family:system-ui,-apple-system,sans-serif;background:$bgHex;color:$textHex;margin:0;padding:32px 20px;display:flex;align-items:center;justify-content:center;min-height:85vh;}
              .card{max-width:420px;width:100%;background:$cardHex;border:1px solid $borderRgba;border-radius:18px;padding:24px;text-align:center;box-shadow:0 12px 32px rgba(2,132,199,.12);}
              h2{margin:0 0 8px;color:#0284C7;font-size:20px;}
              p{margin:8px 0;color:$mutedHex;font-size:14px;line-height:1.5;word-break:break-word;}
              .actions{display:flex;gap:10px;justify-content:center;margin-top:16px;flex-wrap:wrap;}
              .btn{display:inline-block;padding:11px 20px;background:#0284C7;color:#fff;border:none;border-radius:12px;font-size:14px;font-weight:600;text-decoration:none;}
              .btn-secondary{background:transparent;color:#0284C7;border:1px solid #0284C7;}
            </style></head><body><div class="card">
              <h2>Page couldn't load</h2>
              <p>$safeDescHtml</p>
              <p style="font-size:12px;opacity:.75;">$safeUrlHtml</p>
              <div class="actions">
                <a class="btn" href="$safeUrlHtml">Try Again</a>
                <a class="btn btn-secondary" href="navai://home">Home</a>
              </div>
            </div></body></html>
        """.trimIndent()
        view.loadDataWithBaseURL(failedUrl, retryHtml, "text/html", "UTF-8", failedUrl)
    }

    override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail?
    ): Boolean {
        // Prevent Android from crashing or freezing on a permanent white screen if renderer OOMs
        onRenderCrashRecover?.invoke(tabId)
        return true
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        onSslStatusChanged(tabId, true)
        val host = runCatching { Uri.parse(error.url).host }.getOrNull()
            ?: error.url?.takeIf { it.isNotBlank() }
            ?: "this website"
        val challengeCallback = onSslErrorChallenge
        if (challengeCallback != null) {
            challengeCallback(
                PendingSslError(
                    tabId = tabId,
                    host = host,
                    primaryError = error.primaryError,
                    handler = handler
                )
            )
        } else {
            handler.cancel()
        }
    }

    private fun injectGovtModalViewportSafety(view: WebView) {
        val js = """
            (function() {
              if (document.getElementById('navai-govt-modal-fit')) return;
              var style = document.createElement('style');
              style.id = 'navai-govt-modal-fit';
              style.textContent = '.modal-dialog, .modal-content, .popup, [role="dialog"] { max-width: 96vw !important; box-sizing: border-box !important; } .modal-body img, .modal-content img { max-width: 100% !important; height: auto !important; } .modal .close, .modal-header .close, .btn-close { position: relative !important; z-index: 9999 !important; opacity: 1 !important; }';
              (document.head || document.documentElement).appendChild(style);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    private fun injectForceDarkFallback(view: WebView) {
        val js = """
            (function() {
              if (document.getElementById('navai-force-dark-style')) return;
              try {
                var csMeta = document.querySelector('meta[name="color-scheme"]');
                if (csMeta && /dark/i.test(csMeta.content || '')) return;
                var bg = getComputedStyle(document.body || document.documentElement).backgroundColor || '';
                var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/);
                if (m) {
                  var alpha = m[4] === undefined ? 1 : parseFloat(m[4]);
                  var lum = (0.299 * +m[1] + 0.587 * +m[2] + 0.114 * +m[3]);
                  if (alpha > 0.2 && lum < 95) return;
                }
              } catch(e) {}
              var style = document.createElement('style');
              style.id = 'navai-force-dark-style';
              style.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #121212 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }';
              (document.head || document.documentElement).appendChild(style);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    private fun removeForceDarkFallback(view: WebView) {
        val js = """
            (function() {
              var el = document.getElementById('navai-force-dark-style');
              if (el) el.remove();
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }
}
