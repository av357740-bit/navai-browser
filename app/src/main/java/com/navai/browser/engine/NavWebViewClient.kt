package com.navai.browser.engine

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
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
 * Extensible Phase 3 hook for AdBlock and Media/Video Sniffer request interception.
 */
interface NetworkRequestInterceptor {
    /**
     * Return a non-null WebResourceResponse (e.g., empty 204 response) to block a request,
     * or return null to allow normal Chromium loading.
     */
    fun shouldIntercept(tabId: String, view: WebView, request: WebResourceRequest): WebResourceResponse?
}

/**
 * Extensible Phase 2 & Phase 3 hook for JS DOM Bridge injection and Userscripts.
 */
interface PageLifecycleObserver {
    fun onPageStarted(tabId: String, view: WebView, url: String) {}
    fun onPageFinished(tabId: String, view: WebView, url: String) {}
}

class NavWebViewClient(
    private val tabId: String,
    private val isIncognito: Boolean,
    private val forceDarkProvider: () -> Boolean,
    private val onUrlUpdated: (tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onLoadingChanged: (tabId: String, isLoading: Boolean) -> Unit,
    private val onSslStatusChanged: (tabId: String, hasSslError: Boolean) -> Unit,
    private val onPageCommittedForHistory: (tabId: String, title: String, url: String) -> Unit,
    private val onSslErrorChallenge: ((PendingSslError) -> Unit)? = null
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

        // Keep standard web and offline file URLs inside our Chromium WebView
        if (scheme == "http" || scheme == "https" || scheme == "file" || scheme == "about" || scheme == "blob") {
            return false
        }

        // Safely hand off external schemes (tel:, mailto:, upi:, intent:) to Android
        return try {
            val intent = if (scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            view.context.startActivity(intent)
            true
        } catch (_: Exception) {
            true
        }
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        val safeUrl = url ?: return
        onSslStatusChanged(tabId, false)
        onLoadingChanged(tabId, true)
        onUrlUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())
        lifecycleObservers.forEach { it.onPageStarted(tabId, view, safeUrl) }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        val safeUrl = url ?: return
        onLoadingChanged(tabId, false)
        onUrlUpdated(tabId, safeUrl, view.canGoBack(), view.canGoForward())

        // Persist session cookies immediately for NIC/RTPS redirects in non-incognito tabs
        if (!isIncognito) {
            runCatching { CookieManager.getInstance().flush() }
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

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        // Strict security default: show explicit user confirmation dialog if wired, otherwise cancel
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

    private fun injectForceDarkFallback(view: WebView) {
        val js = """
            (function() {
              if (document.getElementById('navai-force-dark-style')) return;
              var style = document.createElement('style');
              style.id = 'navai-force-dark-style';
              style.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #000 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }';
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
