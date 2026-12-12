package com.navai.browser.engine

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.navai.browser.core.UrlUtils

/**
 * Handles loading progress, page titles, live favicons, fullscreen HTML5 video,
 * rock-solid multi-window link & JS window.open() handoff (Search results + RTPS Bihar / NIC govt portals),
 * and 100% MANUAL file chooser (<input type="file">) for government portals.
 */
class NavWebChromeClient(
    private val tabId: String,
    private val onProgressChangedCallback: (tabId: String, progress: Int) -> Unit,
    private val onTitleChangedCallback: (tabId: String, title: String) -> Unit,
    private val onIconReceivedCallback: (tabId: String, pageUrl: String?, icon: Bitmap?) -> Unit = { _, _, _ -> },
    private val lastTappedHrefProvider: (tabId: String) -> String? = { null },
    private val onShowCustomVideoView: (view: View, callback: CustomViewCallback) -> Unit,
    private val onHideCustomVideoView: () -> Unit,
    private val onLaunchManualFileChooser: (
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams
    ) -> Boolean,
    private val onPopupBlocked: (tabId: String, popupUrl: String?) -> Unit = { _, _ -> },
    private val onOpenUrlInChildTab: (url: String) -> Unit = {},
    private val onCreateNewTabForWindow: (isDialog: Boolean, fallbackUrl: String?) -> WebView? = { _, _ -> null },
    private val onFocusNodeHrefResolved: (targetWebView: WebView, resolvedUrl: String) -> Unit = { _, _ -> },
    private val onCloseWindowCallback: (tabId: String) -> Unit = {}
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(tabId, newProgress.coerceIn(0, 100))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank() && title != "about:blank") {
            onTitleChangedCallback(tabId, title)
        }
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        super.onReceivedIcon(view, icon)
        if (icon != null && !icon.isRecycled) {
            onIconReceivedCallback(tabId, view?.url, icon)
        }
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: android.os.Message?
    ): Boolean {
        val currentHost = view?.url
            ?.let { runCatching { Uri.parse(it).host?.lowercase() }.getOrNull() }
            .orEmpty()
        val isTrustedPortal = currentHost.endsWith(".gov.in") ||
            currentHost.endsWith(".nic.in") ||
            currentHost.endsWith(".ac.in") ||
            currentHost.endsWith(".edu.in") ||
            currentHost.endsWith(".org.in")
        val rawHitUrl = view?.hitTestResult?.extra?.trim().orEmpty()
        val rawTappedUrl = lastTappedHrefProvider(tabId)?.trim().orEmpty()
        val candidateUrl = (if (rawHitUrl.isNotBlank()) rawHitUrl else rawTappedUrl)
            .let { if (it.isNotBlank()) UrlUtils.unwrapSearchRedirectUrl(it) else "" }
        val looksLikeAdPopup = candidateUrl.isNotBlank() && AD_POPUP_REGEX.containsMatchIn(candidateUrl)

        // Block unsolicited popup dialogs and obvious background ad popunders,
        // while allowing user-initiated or modern async SPA navigation clicks cleanly.
        if (looksLikeAdPopup || (isDialog && !isUserGesture && !isTrustedPortal)) {
            onPopupBlocked(tabId, candidateUrl.ifBlank { null })
            return false
        }

        val isHttpCandidate = candidateUrl.startsWith("http://", ignoreCase = true) ||
            candidateUrl.startsWith("https://", ignoreCase = true)
        val isSearchEnginePage = currentHost.contains("google.") ||
            currentHost.contains("bing.") ||
            currentHost.contains("duckduckgo.") ||
            currentHost.contains("brave.") ||
            currentHost.contains("ecosia.") ||
            currentHost.contains("yahoo.") ||
            currentHost.contains("yandex.")

        // Fast, zero-stall path for search result links & standard <a target="_blank" href="https://...">:
        // opens directly in a real child tab with parentTabId linked (never stalls on about:blank!)
        if (!isDialog && isHttpCandidate && (rawHitUrl.isNotBlank() || isSearchEnginePage)) {
            onOpenUrlInChildTab(candidateUrl)
            return false
        }

        // Official Chromium WebViewTransport handoff for JS onclick="window.open(...)" & POST target="_blank"
        // Includes fallbackUrl + requestFocusNodeHref async DOM rescue so stalled blank popups never hang on about:blank.
        val transport = resultMsg?.obj as? WebView.WebViewTransport
        if (transport != null) {
            val targetWebView = onCreateNewTabForWindow(isDialog, candidateUrl.takeIf { isHttpCandidate })
            if (targetWebView != null) {
                if (!isHttpCandidate && view != null) {
                    val focusHandler = Handler(Looper.getMainLooper()) { msg ->
                        val focusedUrl = msg.data?.getString("url")?.trim().orEmpty()
                        val unwrapped = if (focusedUrl.isNotBlank()) {
                            UrlUtils.unwrapSearchRedirectUrl(focusedUrl)
                        } else ""
                        if (unwrapped.startsWith("http://", ignoreCase = true) ||
                            unwrapped.startsWith("https://", ignoreCase = true)
                        ) {
                            onFocusNodeHrefResolved(targetWebView, unwrapped)
                        }
                        true
                    }
                    runCatching { view.requestFocusNodeHref(Message.obtain(focusHandler)) }
                }
                transport.webView = targetWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        if (isHttpCandidate && view != null) {
            view.loadUrl(candidateUrl)
            return false
        }
        onPopupBlocked(tabId, candidateUrl.ifBlank { null })
        return false
    }

    override fun onCloseWindow(window: WebView?) {
        super.onCloseWindow(window)
        onCloseWindowCallback(tabId)
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onShowCustomVideoView(view, callback)
        } else {
            super.onShowCustomView(view, callback)
        }
    }

    override fun onHideCustomView() {
        onHideCustomVideoView()
        super.onHideCustomView()
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?
    ): Boolean {
        if (filePathCallback == null || fileChooserParams == null) {
            return false
        }
        return onLaunchManualFileChooser(filePathCallback, fileChooserParams)
    }

    companion object {
        private val AD_POPUP_REGEX = Regex(
            "(doubleclick\\.net|googlesyndication|popads|popcash|propellerads|adsterra|exoclick|clickadu|adserver)",
            RegexOption.IGNORE_CASE
        )

        fun buildFileChooserIntent(params: FileChooserParams): Intent {
            val baseIntent = try {
                params.createIntent()
            } catch (_: Exception) {
                Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
            }
            if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                baseIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            return Intent.createChooser(baseIntent, "Select file to upload")
        }
    }
}
