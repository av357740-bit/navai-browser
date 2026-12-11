package com.navai.browser.engine

import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * Handles loading progress, page titles, fullscreen HTML5 video,
 * real Chromium WebViewTransport multi-window handoff (critical for RTPS Bihar / NIC govt portals),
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
    private val onCreateNewTabForWindow: (isDialog: Boolean) -> WebView? = { null },
    private val onCloseWindowCallback: (tabId: String) -> Unit = {}
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(tabId, newProgress.coerceIn(0, 100))
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) {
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
        val isTrustedIndianPortal = currentHost.endsWith(".gov.in") ||
            currentHost.endsWith(".nic.in") ||
            currentHost.endsWith(".ac.in") ||
            currentHost.endsWith(".edu.in") ||
            currentHost.endsWith(".org.in")
        val hitUrl = view?.hitTestResult?.extra

        if (!isUserGesture && !isTrustedIndianPortal) {
            // Block aggressive script-triggered ad popups and offer Allow Once banner
            onPopupBlocked(tabId, hitUrl)
            return false
        }

        // Official Chromium WebViewTransport handoff: preserves JS window.open(), POST body,
        // Referer, and NIC/RTPS JSESSIONID cookies across tabs (fixes RTPS Bihar Jati/Awasiya/Aay).
        val transport = resultMsg?.obj as? WebView.WebViewTransport
        if (transport != null) {
            val targetWebView = onCreateNewTabForWindow(isDialog)
            if (targetWebView != null) {
                transport.webView = targetWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        if (!hitUrl.isNullOrBlank() && (hitUrl.startsWith("http://") || hitUrl.startsWith("https://"))) {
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
