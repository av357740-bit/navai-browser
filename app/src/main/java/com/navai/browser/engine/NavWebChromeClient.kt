package com.navai.browser.engine

import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * Handles loading progress, page titles, fullscreen HTML5 video,
 * rock-solid multi-window link & JS window.open() handoff (critical for RTPS Bihar / NIC govt portals),
 * and 100% MANUAL file chooser (<input type="file">) for government portals.
 */
class NavWebChromeClient(
    private val tabId: String,
    private val onProgressChangedCallback: (tabId: String, progress: Int) -> Unit,
    private val onTitleChangedCallback: (tabId: String, title: String) -> Unit,
    private val onShowCustomVideoView: (view: View, callback: CustomViewCallback) -> Unit,
    private val onHideCustomVideoView: () -> Unit,
    private val onLaunchManualFileChooser: (
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams
    ) -> Boolean,
    private val onPopupBlocked: (tabId: String, popupUrl: String?) -> Unit = { _, _ -> },
    private val onOpenUrlInChildTab: (url: String) -> Unit = {},
    private val onCreateNewTabForWindow: (isDialog: Boolean) -> WebView? = { null },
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
        val hitUrl = view?.hitTestResult?.extra?.trim()
        val looksLikeAdPopup = !hitUrl.isNullOrBlank() && AD_POPUP_REGEX.containsMatchIn(hitUrl)

        // Block unsolicited popup dialogs and obvious background ad popunders,
        // while allowing user-initiated or modern async SPA navigation clicks cleanly.
        if (looksLikeAdPopup || (isDialog && !isUserGesture && !isTrustedPortal)) {
            onPopupBlocked(tabId, hitUrl)
            return false
        }

        // Fast, zero-stall path for standard <a target="_blank" href="https://..."> links:
        // opens directly in a real child tab with parentTabId linked (never stalls on about:blank!)
        if (!isDialog && !hitUrl.isNullOrBlank() &&
            (hitUrl.startsWith("http://", ignoreCase = true) || hitUrl.startsWith("https://", ignoreCase = true))
        ) {
            onOpenUrlInChildTab(hitUrl)
            return false
        }

        // Official Chromium WebViewTransport handoff for JS onclick="window.open(...)" & POST target="_blank"
        // Preserves Referer, window.opener, POST body, and NIC/RTPS JSESSIONID cookies across tabs.
        val transport = resultMsg?.obj as? WebView.WebViewTransport
        if (transport != null) {
            val targetWebView = onCreateNewTabForWindow(isDialog)
            if (targetWebView != null) {
                transport.webView = targetWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        if (!hitUrl.isNullOrBlank() &&
            (hitUrl.startsWith("http://", ignoreCase = true) || hitUrl.startsWith("https://", ignoreCase = true))
        ) {
            view.loadUrl(hitUrl)
            return false
        }
        onPopupBlocked(tabId, hitUrl)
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
