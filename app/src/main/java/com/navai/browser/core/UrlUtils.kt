package com.navai.browser.core

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure JVM URL normalization, search routing, domain formatting, and Chrome User-Agent helpers.
 * Free of android.* dependencies so JVM unit tests run fast and deterministically.
 */
object UrlUtils {

    private val ipv4Regex = Regex(
        """^((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)(:\d{1,5})?(/.*)?$"""
    )

    private val localhostRegex = Regex(
        """^localhost(:\d{1,5})?(/.*)?$""",
        RegexOption.IGNORE_CASE
    )

    private val domainLikeRegex = Regex(
        """^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,24}(:\d{1,5})?(/.*)?$"""
    )

    private val chromeVersionRegex = Regex("""Chrome/([\d.]+)""")

    fun normalizeInputToUrl(
        rawInput: String,
        searchEngine: SearchEngine = SearchEngine.GOOGLE
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return BrandConfig.HOME_URI

        val lower = trimmed.lowercase()
        if (lower == BrandConfig.HOME_URI ||
            lower == "about:blank" ||
            lower.startsWith("file://") ||
            lower.startsWith("content://")
        ) {
            return trimmed
        }

        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed
        }

        // Localhost or raw IPv4 -> default to http://
        if (!trimmed.contains(' ') && (localhostRegex.matches(trimmed) || ipv4Regex.matches(trimmed))) {
            return "http://$trimmed"
        }

        // Domain-like input without whitespace -> default to https://
        if (!trimmed.contains(' ') && domainLikeRegex.matches(trimmed)) {
            return "https://$trimmed"
        }

        // Otherwise route to selected search engine
        val encodedQuery = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return String.format(searchEngine.queryUrlTemplate, encodedQuery)
    }

    fun extractDisplayHost(url: String): String {
        if (url.isBlank() || url == BrandConfig.HOME_URI) return "Speed Dial"
        if (url.startsWith("file://")) return "Offline Page"
        return try {
            val host = URI(url).host
            if (host.isNullOrBlank()) url else host.removePrefix("www.")
        } catch (_: Exception) {
            url.removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
        }
    }

    fun isSecureUrl(url: String): Boolean {
        return url.startsWith("https://", ignoreCase = true)
    }

    fun isHomeUrl(url: String): Boolean {
        return url.isBlank() || url.equals(BrandConfig.HOME_URI, ignoreCase = true)
    }

    /**
     * Strips the telltale "; wv" token from Android System WebView's default User-Agent
     * so government and banking portals recognize NavAI as real Mobile Chrome.
     */
    fun sanitizeMobileUserAgent(defaultUserAgent: String): String {
        val stripped = defaultUserAgent
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace("Version/4.0 ", "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        return if (stripped.contains("Chrome/")) {
            stripped
        } else {
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
    }

    /**
     * Generates a genuine Desktop Chrome User-Agent using the installed Chromium version.
     */
    fun buildDesktopUserAgent(defaultUserAgent: String): String {
        val chromeVersion = chromeVersionRegex.find(defaultUserAgent)?.groupValues?.getOrNull(1)
            ?: "131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
    }
}
