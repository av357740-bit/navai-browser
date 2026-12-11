package com.navai.browser.media

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.navai.browser.engine.NetworkRequestInterceptor
import com.navai.browser.engine.PageLifecycleObserver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual-Layer Media Sniffer (Network Request observation + lightweight DOM scan).
 * Deduplicates detected downloadable media per tab, ignores ads & DRM, and clears on navigation/close.
 */
class MediaSnifferInterceptor(
    private val context: Context,
    private val activeTabIdProvider: () -> String?
) : NetworkRequestInterceptor, PageLifecycleObserver {

    private val mediaSnifferScript: String by lazy {
        runCatching {
            context.assets.open("js/media_sniffer.js").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    private val currentUrlByTab = ConcurrentHashMap<String, String>()
    private val currentTitleByTab = ConcurrentHashMap<String, String>()

    private val _mediaByTab = MutableStateFlow<Map<String, List<DetectedMedia>>>(emptyMap())
    val mediaByTab: StateFlow<Map<String, List<DetectedMedia>>> = _mediaByTab.asStateFlow()

    override fun shouldIntercept(tabId: String, view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val reqUrl = request.url?.toString() ?: return null
        val effectiveTabId = tabId.ifBlank { activeTabIdProvider() } ?: return null
        val accept = request.requestHeaders["Accept"]
        val classification = MediaUrlClassifier.classify(reqUrl, accept)
        if (classification is MediaClassification.Downloadable) {
            recordDetectedMedia(
                tabId = effectiveTabId,
                url = reqUrl,
                mimeType = classification.mimeType,
                qualityLabel = classification.qualityLabel,
                isHls = classification.isHls,
                referer = currentUrlByTab[effectiveTabId].orEmpty(),
                title = currentTitleByTab[effectiveTabId].orEmpty()
            )
        }
        // Always return null — passive sniffer never blocks media loading!
        return null
    }

    override fun onPageStarted(tabId: String, view: WebView, url: String) {
        currentUrlByTab[tabId] = url
        clearTabMedia(tabId)
    }

    override fun onPageFinished(tabId: String, view: WebView, url: String) {
        currentUrlByTab[tabId] = url
        currentTitleByTab[tabId] = view.title.orEmpty()
        scanDomInWebView(tabId, view, url)
    }

    fun scanDomInWebView(tabId: String, webView: WebView, pageUrl: String) {
        val script = mediaSnifferScript
        if (script.isBlank()) return
        webView.evaluateJavascript(script) {
            webView.evaluateJavascript(
                "JSON.stringify(window.__NAVAI_MEDIA_SNIFFER__ ? window.__NAVAI_MEDIA_SNIFFER__.scanDomMedia() : {media:[]})"
            ) { raw ->
                val jsonStr = runCatching { JSONTokener(raw ?: "").nextValue()?.toString() }.getOrNull()
                    ?: return@evaluateJavascript
                val obj = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return@evaluateJavascript
                val arr = obj.optJSONArray("media") ?: return@evaluateJavascript
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val mediaUrl = item.optString("url")
                    val kind = item.optString("kind")
                    val quality = item.optString("qualityHint")
                    val pageTitle = item.optString("pageTitle").ifBlank { currentTitleByTab[tabId].orEmpty() }
                    val classified = MediaUrlClassifier.classify(mediaUrl, if (kind.contains("/")) kind else null)
                    if (classified is MediaClassification.Downloadable) {
                        recordDetectedMedia(
                            tabId = tabId,
                            url = mediaUrl,
                            mimeType = classified.mimeType,
                            qualityLabel = quality.ifBlank { classified.qualityLabel },
                            isHls = classified.isHls,
                            referer = pageUrl,
                            title = pageTitle
                        )
                    }
                }
            }
        }
    }

    fun clearTabMedia(tabId: String) {
        _mediaByTab.update { it - tabId }
    }

    fun onTabClosed(tabId: String) {
        currentUrlByTab.remove(tabId)
        currentTitleByTab.remove(tabId)
        clearTabMedia(tabId)
    }

    private fun recordDetectedMedia(
        tabId: String,
        url: String,
        mimeType: String,
        qualityLabel: String,
        isHls: Boolean,
        referer: String,
        title: String
    ) {
        val cleanTitle = title.ifBlank {
            url.substringAfterLast('/').substringBefore('?').ifBlank { "Detected Media" }
        }.take(64)

        val item = DetectedMedia(
            url = url,
            title = cleanTitle,
            mimeType = mimeType,
            qualityLabel = qualityLabel,
            isHls = isHls,
            fileSizeHint = if (isHls) "HLS Stream" else "Direct File",
            tabId = tabId,
            refererUrl = referer
        )

        _mediaByTab.update { map ->
            val existing = map[tabId].orEmpty()
            if (existing.any { it.url == url }) return@update map
            map + (tabId to (existing + item).takeLast(12))
        }
    }
}
