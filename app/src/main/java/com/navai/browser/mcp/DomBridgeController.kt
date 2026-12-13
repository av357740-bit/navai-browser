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
 * Safe controller for injecting and invoking app/src/main/assets/js/navai_dom_bridge.js (v1.2.0)
 * inside the authorized Android System WebView tab.
 *
 * Security design:
 * - Zero @JavascriptInterface methods exposed to arbitrary web pages.
 * - All commands run through WebView.evaluateJavascript on Main dispatcher.
 * - Async Promise results (cascading AJAX dropdowns & multi-step workflows) use one-time request keys.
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
        val check = evalJsRaw(
            webView,
            "(function(){ return Boolean(window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version === '1.4.0'); })()"
        )
        if (check == "true") return@withContext true

        evalJsRaw(webView, bridgeScript)
        val after = evalJsRaw(
            webView,
            "(function(){ return Boolean(window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version); })()"
        )
        after == "true"
    }

    suspend fun getScreenState(
        webView: WebView,
        includeButtons: Boolean = true,
        maxTextChars: Int = 1600
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge failed to inject on this page")
        }
        val opts = JSONObject()
            .put("includeButtons", includeButtons)
            .put("maxTextChars", maxTextChars.coerceIn(300, 4000))
        val encoded = JSONObject.quote(opts.toString())
        val raw = evalJsRaw(
            webView,
            "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.getScreenState(JSON.parse($encoded)))"
        )
        return decodeJsonResult(raw)
    }

    suspend fun getFormSnapshot(webView: WebView): JSONObject = getScreenState(webView)

    suspend fun fillPageBatch(webView: WebView, entries: JSONArray): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val encodedArg = JSONObject.quote(entries.toString())
        val raw = evalJsRaw(
            webView,
            "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.fillPageBatch(JSON.parse($encodedArg)))"
        )
        return decodeJsonResult(raw)
    }

    suspend fun fillFields(webView: WebView, entries: JSONArray): JSONObject = fillPageBatch(webView, entries)

    suspend fun selectDropdown(
        webView: WebView,
        id: String,
        optionTextOrValue: String,
        waitForCascadeMs: Long = 4500L
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }

        val reqKey = "req_" + UUID.randomUUID().toString().replace("-", "")
        val clampedWait = waitForCascadeMs.coerceIn(300L, 5000L)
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
        return pollAsyncResult(webView, reqKey, clampedWait + 2500L, "Timed out waiting for cascading dropdown update")
    }

    suspend fun executePageWorkflow(
        webView: WebView,
        fill: JSONArray?,
        dropdowns: JSONArray?,
        clickNextId: String?
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }

        val plan = JSONObject().apply {
            if (fill != null) put("fill", fill)
            if (dropdowns != null) put("dropdowns", dropdowns)
            if (!clickNextId.isNullOrBlank()) put("clickNextId", clickNextId)
        }
        val reqKey = "wf_" + UUID.randomUUID().toString().replace("-", "")
        val planArg = JSONObject.quote(plan.toString())
        val keyArg = JSONObject.quote(reqKey)

        val triggerJs = """
            (function() {
              window.__navaiAsync = window.__navaiAsync || {};
              window.__NAVAI_DOM_BRIDGE__.executePageWorkflow(JSON.parse($planArg))
                .then(function(res) { window.__navaiAsync[$keyArg] = JSON.stringify(res); })
                .catch(function(err) { window.__navaiAsync[$keyArg] = JSON.stringify({ ok: false, error: String(err) }); });
              return "started";
            })();
        """.trimIndent()

        evalJsRaw(webView, triggerJs)
        val dropdownBudget = ((dropdowns?.length() ?: 0) * 4500L).coerceAtMost(14_000L)
        return pollAsyncResult(webView, reqKey, 3500L + dropdownBudget, "Timed out running page workflow")
    }

    suspend fun waitForPageLoad(webView: WebView, timeoutMs: Long = 10_000L): JSONObject {
        val clamped = timeoutMs.coerceIn(1000L, 15_000L)
        val deadline = System.currentTimeMillis() + clamped
        while (System.currentTimeMillis() < deadline) {
            val ready = evalJsRaw(webView, "document.readyState")
            val progress = withContext(Dispatchers.Main) { runCatching { webView.progress }.getOrDefault(100) }
            if (unwrapJsString(ready) == "complete" && progress >= 90) {
                delay(250L)
                break
            }
            delay(200L)
        }
        return getScreenState(webView)
    }

    suspend fun clickElement(webView: WebView, id: String): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val idArg = JSONObject.quote(id)
        val raw = evalJsRaw(webView, "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.clickElement($idArg))")
        return decodeJsonResult(raw)
    }

    suspend fun scrollAndRead(
        webView: WebView,
        direction: String,
        amountPx: Int
    ): JSONObject = scrollAndRead(webView, direction, navaiId = null, amountPx = amountPx)

    suspend fun scrollAndRead(
        webView: WebView,
        direction: String,
        navaiId: String?,
        amountPx: Int
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable")
        }
        val dirArg = JSONObject.quote(direction)
        val idArg = if (navaiId.isNullOrBlank()) "null" else JSONObject.quote(navaiId)
        val raw = evalJsRaw(
            webView,
            "JSON.stringify(window.__NAVAI_DOM_BRIDGE__.scrollAndRead($dirArg, $idArg, $amountPx))"
        )
        return decodeJsonResult(raw)
    }

    suspend fun highlightForHuman(webView: WebView, id: String?, message: String) {
        if (!ensureBridgeInjected(webView)) return
        val idArg = if (id.isNullOrBlank()) "null" else JSONObject.quote(id)
        val msgArg = JSONObject.quote(message)
        evalJsRaw(webView, "window.__NAVAI_DOM_BRIDGE__.highlightForHuman($idArg, $msgArg)")
    }

    suspend fun invokeBridgeTool(
        webView: WebView,
        toolName: String,
        args: JSONObject,
        timeoutMs: Long = 12_000L
    ): JSONObject {
        if (!ensureBridgeInjected(webView)) {
            return JSONObject().put("ok", false).put("error", "DOM bridge unavailable on this page")
        }
        val reqKey = "inv_" + UUID.randomUUID().toString().replace("-", "")
        val toolArg = JSONObject.quote(toolName)
        val argsArg = JSONObject.quote(args.toString())
        val keyArg = JSONObject.quote(reqKey)

        val triggerJs = """
            (function() {
              window.__navaiAsync = window.__navaiAsync || {};
              Promise.resolve(window.__NAVAI_DOM_BRIDGE__.invoke($toolArg, JSON.parse($argsArg)))
                .then(function(res) { window.__navaiAsync[$keyArg] = JSON.stringify(res || { ok: true }); })
                .catch(function(err) { window.__navaiAsync[$keyArg] = JSON.stringify({ ok: false, error: String(err) }); });
              return "started";
            })();
        """.trimIndent()

        evalJsRaw(webView, triggerJs)
        return pollAsyncResult(webView, reqKey, timeoutMs.coerceIn(2500L, 18_000L), "Timed out running $toolName")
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

    private suspend fun pollAsyncResult(
        webView: WebView,
        reqKey: String,
        timeoutMs: Long,
        timeoutMsg: String
    ): JSONObject {
        val keyArg = JSONObject.quote(reqKey)
        val deadline = System.currentTimeMillis() + timeoutMs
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
                    JSONObject().put("ok", false).put("error", "Invalid async bridge response")
                }
            }
            delay(90L)
        }
        return JSONObject().put("ok", false).put("error", timeoutMsg)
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
