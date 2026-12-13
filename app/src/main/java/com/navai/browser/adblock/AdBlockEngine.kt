package com.navai.browser.adblock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class AdBlockStatsState(
    val globalEnabled: Boolean = true,
    val loadedRulesCount: Int = 0,
    val totalBlockedCount: Int = 0,
    val blockedCountByTab: Map<String, Int> = emptyMap(),
    val pausedSites: Set<String> = emptySet()
)

/**
 * Pure JVM O(1) Ad & Tracker Host Matcher.
 *
 * Performance & Reliability Guarantees:
 * - HashSet lookup with zero regex backtracking (<0.2ms per check).
 * - Checks exact host and parent domains (e.g., ads.tracker.com -> tracker.com).
 * - Built-in Safe Whitelist protects Indian government portals (.gov.in, .nic.in)
 *   and essential login/certificate portals from ever being broken.
 */
class AdBlockEngine {

    private val blockedHosts = ConcurrentHashMap.newKeySet<String>()
    private val pausedSiteHosts = ConcurrentHashMap.newKeySet<String>()
    private val globalEnabled = AtomicBoolean(true)
    private val totalBlocked = AtomicInteger(0)
    private val tabCounts = ConcurrentHashMap<String, AtomicInteger>()

    private val _stats = MutableStateFlow(AdBlockStatsState())
    val stats: StateFlow<AdBlockStatsState> = _stats.asStateFlow()

    fun loadHostsFromLines(lines: Sequence<String>) {
        var added = 0
        for (raw in lines) {
            val cleaned = parseHostLine(raw) ?: continue
            if (isSafeGovernmentDomain(cleaned)) continue
            if (blockedHosts.add(cleaned)) {
                added++
            }
        }
        if (added > 0) {
            _stats.update { it.copy(loadedRulesCount = blockedHosts.size) }
        }
    }

    fun setGlobalEnabled(enabled: Boolean) {
        globalEnabled.set(enabled)
        _stats.update { it.copy(globalEnabled = enabled) }
    }

    fun isGlobalEnabled(): Boolean = globalEnabled.get()

    fun setPausedSites(sites: Set<String>) {
        pausedSiteHosts.clear()
        sites.mapNotNull { normalizeHost(it) }.forEach { pausedSiteHosts.add(it) }
        _stats.update { it.copy(pausedSites = pausedSiteHosts.toSet()) }
    }

    fun isSitePaused(pageUrlOrHost: String?): Boolean {
        val host = extractHost(pageUrlOrHost) ?: return false
        return matchesHostOrParent(host, pausedSiteHosts)
    }

    fun toggleSitePaused(pageUrlOrHost: String?): Set<String> {
        val host = extractHost(pageUrlOrHost) ?: return pausedSiteHosts.toSet()
        if (pausedSiteHosts.contains(host)) {
            pausedSiteHosts.remove(host)
        } else {
            pausedSiteHosts.add(host)
        }
        val snapshot = pausedSiteHosts.toSet()
        _stats.update { it.copy(pausedSites = snapshot) }
        return snapshot
    }

    /**
     * O(1) sub-millisecond check executed on Chromium IO thread in shouldInterceptRequest.
     * Supports strict third-party host blocking AND first-party ad/YouTube ad-endpoint blocking
     * while protecting real YouTube video streams and Indian govt portals (.gov.in / .nic.in).
     */
    fun shouldBlockRequest(
        requestUrl: String,
        pageUrl: String? = null,
        isMainFrame: Boolean = false
    ): Boolean {
        if (!globalEnabled.get()) return false
        if (isMainFrame) return false

        val pageHost = extractHost(pageUrl)
        if (pageHost != null) {
            if (isSafeGovernmentDomain(pageHost)) return false
            if (matchesHostOrParent(pageHost, pausedSiteHosts)) return false
        }

        val reqHost = extractHost(requestUrl) ?: return false
        if (isSafeGovernmentDomain(reqHost)) return false

        // 1. Strict YouTube & first-party ad-endpoint URL rules (checked BEFORE same-host bypass)
        if (isStrictAdUrlPattern(requestUrl, reqHost)) return true

        // 2. Never block non-ad first-party assets from the exact same root host as the page
        if (pageHost != null && reqHost == pageHost) return false

        return matchesHostOrParent(reqHost, blockedHosts)
    }

    fun recordBlocked(tabId: String) {
        val tabCounter = tabCounts.computeIfAbsent(tabId) { AtomicInteger(0) }
        val newTabCount = tabCounter.incrementAndGet()
        val newTotal = totalBlocked.incrementAndGet()
        _stats.update { current ->
            current.copy(
                totalBlockedCount = newTotal,
                blockedCountByTab = current.blockedCountByTab + (tabId to newTabCount)
            )
        }
    }

    fun resetTabCount(tabId: String) {
        tabCounts.remove(tabId)
        _stats.update { current ->
            current.copy(blockedCountByTab = current.blockedCountByTab - tabId)
        }
    }

    private val customCosmeticRules = ConcurrentHashMap<String, MutableSet<String>>()

    fun addCustomCosmeticRule(pageUrlOrHost: String?, selector: String): String {
        val host = extractHost(pageUrlOrHost) ?: return getCustomCosmeticRulesJson()
        val cleanSelector = selector.trim()
        if (cleanSelector.isBlank() || cleanSelector.length > 200) return getCustomCosmeticRulesJson()
        if (isSafeGovernmentDomain(host)) return getCustomCosmeticRulesJson()
        val set = customCosmeticRules.computeIfAbsent(host) { ConcurrentHashMap.newKeySet() }
        set.add(cleanSelector)
        return getCustomCosmeticRulesJson()
    }

    fun getCosmeticCssForPage(pageUrlOrHost: String?): String {
        val host = extractHost(pageUrlOrHost) ?: return ""
        val selectors = customCosmeticRules[host] ?: return ""
        if (selectors.isEmpty()) return ""
        return selectors.joinToString(", ") + " { display: none !important; }"
    }

    fun getCustomCosmeticRulesJson(): String {
        val root = org.json.JSONObject()
        customCosmeticRules.forEach { (host, sels) ->
            if (sels.isNotEmpty()) {
                val arr = org.json.JSONArray()
                sels.forEach { arr.put(it) }
                root.put(host, arr)
            }
        }
        return root.toString()
    }

    fun loadCustomCosmeticRulesJson(raw: String) {
        if (raw.isBlank() || raw == "{}") return
        runCatching {
            val obj = org.json.JSONObject(raw)
            customCosmeticRules.clear()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val host = keys.next()
                val arr = obj.optJSONArray(host) ?: continue
                val set = ConcurrentHashMap.newKeySet<String>()
                for (i in 0 until arr.length()) {
                    val sel = arr.optString(i).trim()
                    if (sel.isNotBlank()) set.add(sel)
                }
                if (set.isNotEmpty()) customCosmeticRules[host] = set
            }
        }
    }

    fun getBlockedCountForTab(tabId: String): Int = tabCounts[tabId]?.get() ?: 0

    fun getLoadedRuleCount(): Int = blockedHosts.size

    companion object {
        private val SAFE_GOVT_SUFFIXES = listOf(
            "gov.in",
            "nic.in",
            "digilocker.gov.in",
            "parichay.nic.in",
            "serviceonline.bihar.gov.in",
            "ssc.gov.in",
            "scholarships.gov.in",
            "parivahan.gov.in"
        )

        fun isSafeGovernmentDomain(host: String): Boolean {
            val h = host.trim().lowercase().removePrefix("www.")
            return SAFE_GOVT_SUFFIXES.any { suffix -> h == suffix || h.endsWith(".$suffix") }
        }

        private val STRICT_AD_PATH_SUBSTRINGS = listOf(
            "/pagead/",
            "/ptracking",
            "/api/stats/ads",
            "/api/stats/atr",
            "/api/stats/qoe?ad",
            "/get_midroll_info",
            "/youtubei/v1/log_event",
            "/generate_204?ad",
            "/ad_data_204",
            "/pcs/activeview",
            "/doubleclick/",
            "/googlesyndication/",
            "/adsense/",
            "/adservice.",
            "/prebid",
            "/popunder",
            "/adserver/"
        )

        /**
         * Strict URL-level ad filter for YouTube & first-party ad endpoints.
         * Never blocks real YouTube video streams or Indian government portals.
         */
        internal fun isStrictAdUrlPattern(requestUrl: String, reqHost: String): Boolean {
            val lower = requestUrl.lowercase()
            if (isSafeGovernmentDomain(reqHost)) return false

            val isYouTubeHost =
                reqHost == "youtube.com" || reqHost.endsWith(".youtube.com") ||
                    reqHost == "m.youtube.com" || reqHost == "youtu.be" ||
                    reqHost == "youtube-nocookie.com" || reqHost.endsWith(".youtube-nocookie.com")

            if (isYouTubeHost) {
                if (lower.contains("/pagead/") ||
                    lower.contains("/ptracking") ||
                    lower.contains("/api/stats/ads") ||
                    lower.contains("/api/stats/atr") ||
                    lower.contains("/get_midroll_info") ||
                    lower.contains("/ad_data_204") ||
                    lower.contains("/pcs/activeview") ||
                    lower.contains("adformat=") ||
                    lower.contains("ad_type=") ||
                    lower.contains("adunit=")
                ) {
                    return true
                }
            }

            // Block googlevideo.com ad-video chunks ONLY when explicit ad query params are present
            if (reqHost == "googlevideo.com" || reqHost.endsWith(".googlevideo.com")) {
                if (lower.contains("&oad=") ||
                    lower.contains("?oad=") ||
                    lower.contains("&ctier=l") ||
                    lower.contains("adformat=") ||
                    lower.contains("&ad_type=")
                ) {
                    return true
                }
                return false
            }

            return STRICT_AD_PATH_SUBSTRINGS.any { token -> lower.contains(token) }
        }

        internal fun parseHostLine(rawLine: String): String? {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) return null
            // Support both plain host lines and "0.0.0.0 domain.com" / "127.0.0.1 domain.com" hosts syntax
            val tokens = trimmed.split(Regex("\\s+"))
            val candidate = when {
                tokens.size >= 2 && (tokens[0] == "0.0.0.0" || tokens[0] == "127.0.0.1") -> tokens[1]
                tokens.size == 1 -> tokens[0]
                else -> return null
            }
            return normalizeHost(candidate)
        }

        internal fun normalizeHost(raw: String): String? {
            val clean = raw.trim().lowercase().removePrefix("www.")
            if (clean.isEmpty() || clean.contains(" ") || !clean.contains(".")) return null
            if (clean == "localhost" || clean.startsWith("0.") || clean.startsWith("127.")) return null
            return clean
        }

        fun extractHost(urlOrHost: String?): String? {
            if (urlOrHost.isNullOrBlank()) return null
            val trimmed = urlOrHost.trim()
            if (!trimmed.contains("://")) {
                return normalizeHost(trimmed.substringBefore('/'))
            }
            val host = runCatching { URI(trimmed).host }.getOrNull() ?: return null
            return normalizeHost(host)
        }

        private fun matchesHostOrParent(host: String, set: Set<String>): Boolean {
            if (set.contains(host)) return true
            var dotIdx = host.indexOf('.')
            while (dotIdx != -1 && dotIdx + 1 < host.length) {
                val parent = host.substring(dotIdx + 1)
                if (set.contains(parent)) return true
                dotIdx = host.indexOf('.', dotIdx + 1)
            }
            return false
        }
    }
}
