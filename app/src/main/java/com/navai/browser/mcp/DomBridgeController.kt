package com.navai.browser.mcp

import android.content.Context
import android.webkit.WebView
import com.navai.browser.engine.PageLifecycleObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Safe controller for injecting and invoking app/src/main/assets/js/navai_dom_bridge.js
 * inside the authorized Android System WebView tab.
 *
 * Security design:
 * - Zero @JavascriptInterface methods exposed to arbitrary web pages.
 * - All commands run through WebView.evaluateJavascript on Main dispatcher.
 * - Async Promise results (cascading AJAX dropdowns) are collected via one-time request keys.
 */
class DomBridgeController(
    private val context: Context
) : PageLifecycleObserver {

    private val bridgeScript: String by lazy {
        context.assets.open("js/navai_dom_bridge.js").bufferedReader().use { it.readText() }
    }

    override fun onPageStarted(tabId: String, view: WebView, url: String) = Unit

    override fun onPageFinished(tabId: String, view: WebView, url: String) = Unit

    suspend fun ensureBridgeInjected(webView: WebView): Boolean = withContext(Dispatchers.Main) {
        val check = evalJsRaw(webView, "(function(){ return Boolean(window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version); })()")
        if (check == "true") return@withContext true

        evalJsRaw(webView, bridgeScript)
        val after = evalJsRaw(webView, "(function(){ return Boolean(window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version); })()")
        after == "true"
    }

    suspend fun getFormSnapshot(webView: WebView): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge failed to inject on this page")
        }
        val raw = evalJsRaw(webView, "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.getFormSnapshot())")
        return decodeJsonResult(raw)
    }

    suspend fun fillFields(webView: WebView, entries: JSONArray): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val encodedArg = JSONObject.quote(entries.toString())
        val raw = evalJsRaw(
            webView,
            "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.fillFields(JSON.parse($encodedArg)))"
        )
        return decodeJsonResult(raw)
    }

    suspend fun selectDropdown(
        webView: WebView,
        id: String,
        optionTextOrValue: String,
        waitForCascadeMs: Long = 2000L
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }

        val reqKey = "req_" + UUID.randomUUID().toString().replace("-", "")
        val clampedWait = waitForCascadeMs.coerceIn(300L, 4000L)
        val idArg = JSONObject.quote(id)
        val optArg = JSONObject.quote(optionTextOrValue)
        val keyArg = JSONObject.quote(reqKey)

        val triggerJs = """
            (function() {
              window.__navaiAsync = window.__navaiAsync || {};
              window.__NAVAI_DOM_BRIDGE__.selectDropdown($idArg, $optArg, $clampedWait)
                .then(function(res) { window.__navaiAsync[$keyArg] = JSON.stringify(res); })
                .catch(function(err) { window.__navaiAsync[$keyArg] = JSON.stringify({ ok: false, error: String(err) }); });
              return "started";
            })();
        """.trimIndent()

        evalJsRaw(webView, triggerJs)

        // Poll safely for async MutationObserver completion (no main-thread blocking)
        val deadline = System.currentTimeMillis() + clampedWait + 2500L
        while (System.currentTimeMillis() < deadline) {
            val pollJs = """
                (function() {
                  if (!window.__navaiAsync || !($keyArg in window.__navaiAsync)) return "__PENDING__";
                  var out = window.__navaiAsync[$keyArg];
                  delete window.__navaiAsync[$keyArg];
                  return out;
                })();
            """.trimIndent()
            val raw = evalJsRaw(webView, pollJs)
            val unwrapped = unwrapJsString(raw)
            if (unwrapped != "__PENDING__") {
                return runCatching { JSONObject(unwrapped) }.getOrElse {
                    JSONObject().put("ok", false).put("error", "Invalid dropdown bridge response")
                }
            }
            delay(80L)
        }

        return JSONObject()
            .put("ok", false)
            .put("error", "Timed out waiting for cascading dropdown update")
    }

    suspend fun clickElement(webView: WebView, id: String): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val idArg = JSONObject.quote(id)
        val raw = evalJsRaw(webView, "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.clickElement($idArg))")
        return decodeJsonResult(raw)
    }

    suspend fun scrollAndRead(webView: WebView, direction: String, amountPx: Int): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val dirArg = JSONObject.quote(direction)
        val raw = evalJsRaw(
            webView,
            "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.scrollAndRead($dirArg, $amountPx))"
        )
        return decodeJsonResult(raw)
    }

    suspend fun highlightForHuman(webView: WebView, id: String?, message: String) {
        if (!ensureBridgeInjected(webView)) return
        val idArg = if (id.isNullOrBlank()) "null" else JSONObject.quote(id)
        evalJsRaw(webView, "window.__NAVAI_DOM_BRIDGE__.highlightForHuman($idArg)")
    }

    suspend fun clearAllHighlights(webView: WebView?) {
        if (webView == null) return
        withContext(Dispatchers.Main) {
            runCatching {
                evalJsRaw(
                    webView,
                    "(function(){ if (window.__NAVAI_DOM_BRIDGE__) window.__NAVAI_DOM_BRIDGE__.clearAllHighlights(); })()"
                )
            }
        }
    }

    private suspend fun evalJsRaw(webView: WebView, script: String): String? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    webView.evaluateJavascript(script) { value ->
                        if (cont.isActive) cont.resume(value)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    private fun decodeJsonResult(raw: String?): JSONObject {
        val jsonStr = unwrapJsString(raw)
        if (jsonStr.isBlank()) {
            return JSONObject().put("ok", false).put("error", "Empty response from DOM bridge")
        }
        return runCatching { JSONObject(jsonStr) }.getOrElse {
            JSONObject().put("ok", false).put("error", "Malformed DOM bridge JSON")
        }
    }

    private fun unwrapJsString(raw: String?): String {
        if (raw == null || raw == "null" || raw == "undefined") return ""
        return runCatching {
            val parsed = JSONTokener(raw).nextValue()
            parsed?.toString() ?: ""
        }.getOrDefault(raw.trim('"'))
    }
}
