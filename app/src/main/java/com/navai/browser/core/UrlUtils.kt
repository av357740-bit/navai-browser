package com.navai.browser.core

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Pure JVM URL normalization, search redirect unwrapping, favicon resolution, domain formatting,
 * and Chrome User-Agent helpers.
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

    /**
     * Extracts clean destination URLs from search engine redirect wrappers:
     * - Google /url?q=... or /url?url=...
     * - DuckDuckGo /l/?uddg=...
     * - Yahoo /RU=.../
     * - Bing /ck/a?...&u=a1<base64url>
     */
    fun unwrapSearchRedirectUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return trimmed
        return try {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase().orEmpty()
            val path = uri.path.orEmpty()
            val rawQuery = uri.rawQuery.orEmpty()

            // Google redirect: https://www.google.com/url?q=https://...
            if (host.contains("google.") && (path == "/url" || path.startsWith("/url/"))) {
                val target = extractQueryParam(rawQuery, "q")
                    ?: extractQueryParam(rawQuery, "url")
                if (isHttpScheme(target)) return target!!
            }

            // Google AMP wrapper: https://www.google.com/amp/s/example.com/article -> https://example.com/article
            if (host.contains("google.") && path.startsWith("/amp/s/")) {
                val tail = trimmed.substringAfter("/amp/s/")
                if (tail.isNotBlank() && tail.contains('.')) {
                    val candidate = "https://$tail"
                    if (isHttpScheme(candidate)) return candidate
                }
            }

            // DuckDuckGo redirect: https://duckduckgo.com/l/?uddg=https%3A%2F%2F...
            if (host.contains("duckduckgo.com") && path.startsWith("/l/")) {
                val target = extractQueryParam(rawQuery, "uddg")
                if (isHttpScheme(target)) return target!!
            }

            // Yahoo redirect: https://r.search.yahoo.com/.../RU=https%3a%2f%2f.../RK=...
            if (host.contains("search.yahoo.") && trimmed.contains("/RU=")) {
                val encodedTarget = trimmed.substringAfter("/RU=").substringBefore("/")
                val decoded = URLDecoder.decode(encodedTarget, StandardCharsets.UTF_8.name())
                if (isHttpScheme(decoded)) return decoded
            }

            // Bing click tracker: https://www.bing.com/ck/a?...&u=a1aHR0cHM...
            if (host.endsWith("bing.com") && path.startsWith("/ck/a")) {
                val rawU = extractQueryParam(rawQuery, "u")
                if (!rawU.isNullOrBlank() && rawU.startsWith("a1") && rawU.length > 4) {
                    val decoded = try {
                        String(
                            Base64.getUrlDecoder().decode(rawU.substring(2)),
                            StandardCharsets.UTF_8
                        )
                    } catch (_: Exception) {
                        null
                    }
                    if (isHttpScheme(decoded)) return decoded!!
                }
            }

            trimmed
        } catch (_: Exception) {
            trimmed
        }
    }

    /**
     * Upgrades public http:// URLs to https:// when Always Use HTTPS is enabled,
     * leaving localhost, LAN IPs, and internal schemes untouched.
     */
    fun upgradeToHttpsIfEnabled(url: String, alwaysUseHttps: Boolean): String {
        val trimmed = url.trim()
        if (!alwaysUseHttps || !trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed
        }
        return try {
            val host = URI(trimmed).host?.lowercase().orEmpty()
            val isLocal = host.isBlank() ||
                host == "localhost" ||
                host == "127.0.0.1" ||
                host.startsWith("192.168.") ||
                host.startsWith("10.")
            if (isLocal) trimmed else "https://${trimmed.substring(7)}"
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun extractQueryParam(rawQuery: String, key: String): String? {
        if (rawQuery.isBlank()) return null
        val pairs = rawQuery.split('&')
        for (pair in pairs) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val paramKey = pair.substring(0, eqIdx)
            if (paramKey.equals(key, ignoreCase = true)) {
                val rawVal = pair.substring(eqIdx + 1)
                return try {
                    URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
                } catch (_: Exception) {
                    rawVal
                }
            }
        }
        return null
    }

    private fun isHttpScheme(candidate: String?): Boolean {
        if (candidate.isNullOrBlank()) return false
        return candidate.startsWith("https://", ignoreCase = true) ||
            candidate.startsWith("http://", ignoreCase = true)
    }

    /**
     * Extracts clean normalized host without "www." or port for icon caching and domain checks.
     * Returns empty string for internal schemes like navai://, about:, file://, javascript:, data:.
     */
    fun extractRootDomain(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower.startsWith("navai://") ||
            lower.startsWith("about:") ||
            lower.startsWith("file://") ||
            lower.startsWith("content://") ||
            lower.startsWith("javascript:") ||
            lower.startsWith("data:")
        ) {
            return ""
        }
        return try {
            val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
            URI(withScheme).host
                ?.lowercase()
                ?.removePrefix("www.")
                ?.trim()
                .orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Ordered multi-source favicon URL candidates for a given website URL.
     */
    fun buildFaviconCandidates(url: String, sizePx: Int = 128): List<String> {
        val domain = extractRootDomain(url)
        if (domain.isBlank() || !domain.contains('.')) return emptyList()
        val encodedDomain = URLEncoder.encode(domain, StandardCharsets.UTF_8.name())
        return listOf(
            "https://www.google.com/s2/favicons?domain=$encodedDomain&sz=$sizePx",
            "https://icons.duckduckgo.com/ip3/$encodedDomain.ico",
            "https://$domain/favicon.ico"
        )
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
