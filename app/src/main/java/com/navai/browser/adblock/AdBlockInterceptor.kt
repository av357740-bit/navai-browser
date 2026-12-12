package com.navai.browser.adblock

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.navai.browser.engine.NetworkRequestInterceptor
import com.navai.browser.engine.PageLifecycleObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Plugs AdBlockEngine directly into Phase 1's NetworkRequestInterceptor & PageLifecycleObserver.
 * Loads bundled offline hosts list asynchronously on Dispatchers.IO so UI startup stays instant.
 */
class AdBlockInterceptor(
    private val context: Context,
    private val engine: AdBlockEngine,
    scope: CoroutineScope,
    private val activeTabIdProvider: () -> String?
) : NetworkRequestInterceptor, PageLifecycleObserver {

    private val currentUrlByTab = ConcurrentHashMap<String, String>()

    private val cosmeticCss: String by lazy {
        runCatching {
            context.assets.open("adblock/cosmetic_rules.css").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    init {
        scope.launch(Dispatchers.IO) {
            runCatching {
                context.assets.open("adblock/blocklist_hosts.txt").bufferedReader().useLines { lines ->
                    engine.loadHostsFromLines(lines)
                }
            }
            // Also load optional locally cached refreshed hosts list if present (100% offline-safe)
            val cachedCustom = File(context.filesDir, FilterListUpdater.CACHED_LIST_FILE)
            if (cachedCustom.exists()) {
                runCatching {
                    cachedCustom.bufferedReader().useLines { lines ->
                        engine.loadHostsFromLines(lines)
                    }
                }
            }
        }
    }

    override fun shouldIntercept(tabId: String, view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val reqUrl = request.url?.toString() ?: return null
        val effectiveTabId = tabId.ifBlank { activeTabIdProvider() }
        val pageUrl = effectiveTabId?.let { currentUrlByTab[it] }
        val isMain = request.isForMainFrame

        if (engine.shouldBlockRequest(reqUrl, pageUrl, isMainFrame = isMain)) {
            if (effectiveTabId != null) {
                engine.recordBlocked(effectiveTabId)
            }
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                200,
                "OK",
                mapOf("X-NavAI-Blocked" to "1"),
                ByteArrayInputStream(ByteArray(0))
            )
        }
        return null
    }

    override fun onPageStarted(tabId: String, view: WebView, url: String) {
        currentUrlByTab[tabId] = url
        engine.resetTabCount(tabId)
    }

    override fun onPageFinished(tabId: String, view: WebView, url: String) {
        currentUrlByTab[tabId] = url
        if (!engine.isGlobalEnabled()) return
        if (engine.isSitePaused(url)) return
        val host = AdBlockEngine.extractHost(url)
        if (host != null && AdBlockEngine.isSafeGovernmentDomain(host)) return

        val customSiteCss = engine.getCosmeticCssForPage(url)
        val css = listOf(cosmeticCss, customSiteCss).filter { it.isNotBlank() }.joinToString("\n")
        if (css.isBlank()) return
        val quotedCss = JSONObject.quote(css)
        val js = """
            (function() {
              var existing = document.getElementById('navai-adblock-cosmetic');
              if (existing) { existing.textContent = $quotedCss; return; }
              var st = document.createElement('style');
              st.id = 'navai-adblock-cosmetic';
              st.textContent = $quotedCss;
              (document.head || document.documentElement).appendChild(st);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    fun onTabClosed(tabId: String) {
        currentUrlByTab.remove(tabId)
        engine.resetTabCount(tabId)
    }
}
