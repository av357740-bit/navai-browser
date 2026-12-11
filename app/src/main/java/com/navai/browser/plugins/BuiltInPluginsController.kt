package com.navai.browser.plugins

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONTokener

data class BuiltInPluginState(
    val readerModeActive: Boolean = false,
    val readerTheme: String = "sepia",
    val readerFontSizePx: Int = 18,
    val translatorActive: Boolean = false,
    val translatorTargetLang: String = "hi",
    val autoScrollActive: Boolean = false,
    val autoScrollSpeedPx: Int = 55
)

/**
 * Coordinates the 4 lightweight zero-bloat built-in mini plugins:
 * 1. Reader Mode (Light / Sepia / OLED Dark + font size)
 * 2. Hindi <-> English Page Translator (with lossless restore)
 * 3. Offline Android TextToSpeech Audio Reader (via TtsReaderManager)
 * 4. Smooth Auto-Scroll
 */
class BuiltInPluginsController(
    context: Context,
    val ttsReader: TtsReaderManager
) {
    private val appContext = context.applicationContext
    private val readerScript: String by lazy { loadAsset("js/reader_mode.js") }
    private val translatorScript: String by lazy { loadAsset("js/page_translator.js") }
    private val autoScrollScript: String by lazy { loadAsset("js/auto_scroll.js") }

    private val _state = MutableStateFlow(BuiltInPluginState())
    val state: StateFlow<BuiltInPluginState> = _state.asStateFlow()

    fun resetPerPageFlags() {
        _state.value = _state.value.copy(
            readerModeActive = false,
            translatorActive = false,
            autoScrollActive = false
        )
    }

    fun toggleReaderMode(webView: WebView?) {
        webView ?: return
        val nextActive = !_state.value.readerModeActive
        val theme = _state.value.readerTheme
        val size = _state.value.readerFontSizePx
        val call = if (nextActive) {
            "window.__NAVAI_READER__.enable('$theme', $size);"
        } else {
            "window.__NAVAI_READER__.disable();"
        }
        webView.evaluateJavascript("$readerScript\n$call", null)
        _state.value = _state.value.copy(readerModeActive = nextActive)
    }

    fun updateReaderTheme(webView: WebView?, theme: String) {
        _state.value = _state.value.copy(readerTheme = theme)
        if (_state.value.readerModeActive && webView != null) {
            webView.evaluateJavascript("$readerScript\nwindow.__NAVAI_READER__.setTheme('$theme');", null)
        }
    }

    fun updateReaderFontSize(webView: WebView?, fontSizePx: Int) {
        val clamped = fontSizePx.coerceIn(14, 28)
        _state.value = _state.value.copy(readerFontSizePx = clamped)
        if (_state.value.readerModeActive && webView != null) {
            webView.evaluateJavascript("$readerScript\nwindow.__NAVAI_READER__.setFontSize($clamped);", null)
        }
    }

    fun translatePage(webView: WebView?, targetLang: String) {
        webView ?: return
        val lang = if (targetLang == "en") "en" else "hi"
        webView.evaluateJavascript("$translatorScript\nwindow.__NAVAI_TRANSLATOR__.translate('$lang');", null)
        _state.value = _state.value.copy(translatorActive = true, translatorTargetLang = lang)
    }

    fun restoreOriginalPageText(webView: WebView?) {
        webView ?: return
        webView.evaluateJavascript("$translatorScript\nwindow.__NAVAI_TRANSLATOR__.restore();", null)
        _state.value = _state.value.copy(translatorActive = false)
    }

    fun startTtsForCurrentPage(webView: WebView?, languageTag: String) {
        webView ?: return
        webView.evaluateJavascript(
            "$readerScript\nwindow.__NAVAI_READER__.extractPlainText();"
        ) { rawJsonString ->
            val extracted = decodeJsString(rawJsonString)
            ttsReader.readArticleText(extracted, languageTag)
        }
    }

    fun toggleAutoScroll(webView: WebView?) {
        webView ?: return
        val next = !_state.value.autoScrollActive
        val speed = _state.value.autoScrollSpeedPx
        val call = if (next) {
            "window.__NAVAI_AUTOSCROLL__.start($speed);"
        } else {
            "window.__NAVAI_AUTOSCROLL__.stop();"
        }
        webView.evaluateJavascript("$autoScrollScript\n$call", null)
        _state.value = _state.value.copy(autoScrollActive = next)
    }

    fun setAutoScrollSpeed(webView: WebView?, speedPx: Int) {
        val clamped = speedPx.coerceIn(20, 220)
        _state.value = _state.value.copy(autoScrollSpeedPx = clamped)
        if (_state.value.autoScrollActive && webView != null) {
            webView.evaluateJavascript("$autoScrollScript\nwindow.__NAVAI_AUTOSCROLL__.setSpeed($clamped);", null)
        }
    }

    private fun loadAsset(path: String): String {
        return runCatching {
            appContext.assets.open(path).bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            JSONTokener(raw).nextValue()?.toString().orEmpty()
        }.getOrDefault(raw.trim('"'))
    }
}
