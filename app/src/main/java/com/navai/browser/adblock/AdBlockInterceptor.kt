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
        injectStrictProtection(view, url)
    }

    override fun onPageFinished(tabId: String, view: WebView, url: String) {
        currentUrlByTab[tabId] = url
        injectStrictProtection(view, url)
    }

    private fun injectStrictProtection(view: WebView, url: String) {
        if (!engine.isGlobalEnabled()) return
        if (engine.isSitePaused(url)) return
        val host = AdBlockEngine.extractHost(url) ?: return
        if (AdBlockEngine.isSafeGovernmentDomain(host)) return

        val customSiteCss = engine.getCosmeticCssForPage(url)
        val css = listOf(cosmeticCss, customSiteCss).filter { it.isNotBlank() }.joinToString("\n")
        val quotedCss = JSONObject.quote(css)
        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be"

        val js = """
            (function() {
              try {
                if ($quotedCss) {
                  var existing = document.getElementById('navai-adblock-cosmetic');
                  if (existing) {
                    if (existing.textContent !== $quotedCss) existing.textContent = $quotedCss;
                  } else {
                    var st = document.createElement('style');
                    st.id = 'navai-adblock-cosmetic';
                    st.textContent = $quotedCss;
                    (document.head || document.documentElement).appendChild(st);
                  }
                }
                if ($isYouTube && !window.__NAVAI_YT_ADSHIELD__) {
                  window.__NAVAI_YT_ADSHIELD__ = true;
                  var stripAds = function(obj) {
                    if (!obj || typeof obj !== 'object') return;
                    if (Array.isArray(obj.adPlacements)) obj.adPlacements = [];
                    if (Array.isArray(obj.playerAds)) obj.playerAds = [];
                    if (Array.isArray(obj.adSlots)) obj.adSlots = [];
                    if (obj.auxiliaryUi && obj.auxiliaryUi.messageRenderers && obj.auxiliaryUi.messageRenderers.bkaEnforcementMessageViewModel) {
                      delete obj.auxiliaryUi.messageRenderers.bkaEnforcementMessageViewModel;
                    }
                  };
                  try { stripAds(window.ytInitialPlayerResponse); } catch (_) {}
                  if (typeof window.fetch === 'function' && !window.fetch.__navaiWrapped) {
                    var origFetch = window.fetch.bind(window);
                    var wrappedFetch = function(input, init) {
                      var reqUrl = typeof input === 'string' ? input : (input && input.url) || '';
                      if (reqUrl.indexOf('/youtubei/v1/player') !== -1) {
                        return origFetch(input, init).then(function(resp) {
                          try {
                            var cloned = resp.clone();
                            return cloned.json().then(function(data) {
                              stripAds(data);
                              return new Response(JSON.stringify(data), {
                                status: resp.status,
                                statusText: resp.statusText,
                                headers: resp.headers
                              });
                            }).catch(function() { return resp; });
                          } catch (_) { return resp; }
                        });
                      }
                      return origFetch(input, init);
                    };
                    wrappedFetch.__navaiWrapped = true;
                    window.fetch = wrappedFetch;
                  }
                  var sweepYtAds = function() {
                    try {
                      stripAds(window.ytInitialPlayerResponse);
                      var skipBtns = document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, button[id^="skip-button"]');
                      skipBtns.forEach(function(btn) { try { btn.click(); } catch (_) {} });
                      var player = document.querySelector('.html5-video-player');
                      if (player && (player.classList.contains('ad-showing') || player.classList.contains('ad-interrupting'))) {
                        var v = player.querySelector('video');
                        if (v) {
                          v.muted = true;
                          if (isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.1) {
                            v.currentTime = v.duration;
                          }
                          v.playbackRate = 16;
                        }
                      }
                      document.querySelectorAll('ytd-enforcement-message-view-model').forEach(function(el) {
                        var dlg = el.closest('tp-yt-paper-dialog') || el;
                        dlg.remove();
                        var v = document.querySelector('video');
                        if (v && v.paused) { try { v.play(); } catch (_) {} }
                      });
                    } catch (_) {}
                  };
                  sweepYtAds();
                  var lastSweep = 0;
                  var obs = new MutationObserver(function() {
                    var now = Date.now();
                    if (now - lastSweep < 180) return;
                    lastSweep = now;
                    sweepYtAds();
                  });
                  obs.observe(document.documentElement || document, { childList: true, subtree: true, attributes: true, attributeFilter: ['class'] });
                }
              } catch (_) {}
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    fun onTabClosed(tabId: String) {
        currentUrlByTab.remove(tabId)
        engine.resetTabCount(tabId)
    }
}
