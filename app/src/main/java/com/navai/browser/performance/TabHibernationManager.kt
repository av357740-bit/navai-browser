package com.navai.browser.performance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

data class TabActivityRecord(
    val tabId: String,
    val lastActiveAtMillis: Long,
    val isLiveWebView: Boolean
)

data class HibernatedTabSnapshot(
    val tabId: String,
    val url: String,
    val title: String,
    val scrollY: Int,
    val isDesktopMode: Boolean,
    val hibernatedAtMillis: Long = System.currentTimeMillis()
)

data class HibernationStats(
    val liveWebViewCount: Int = 0,
    val hibernatedCount: Int = 0,
    val maxActiveLimit: Int = 4,
    val lastTrimReason: String = ""
)

/**
 * Pure JVM tab hibernation policy — 100% deterministic & unit-testable.
 * HARD PROTECTION RULES:
 * 1. NEVER hibernate the currently active foreground tab.
 * 2. NEVER hibernate a tab with an active AI MCP automation session.
 * 3. NEVER hibernate a tab playing active Background Video Audio.
 */
object TabHibernationPolicy {

    fun selectTabsToHibernate(
        records: List<TabActivityRecord>,
        maxActiveWebViews: Int,
        activeTabId: String?,
        mcpAuthorizedTabId: String?,
        backgroundAudioTabId: String? = null
    ): List<String> {
        val safeLimit = maxActiveWebViews.coerceIn(1, 12)
        val liveRecords = records.filter { it.isLiveWebView }
        val excess = liveRecords.size - safeLimit
        if (excess <= 0) return emptyList()

        val protectedIds = setOfNotNull(activeTabId, mcpAuthorizedTabId, backgroundAudioTabId)

        return liveRecords
            .filterNot { it.tabId in protectedIds }
            .sortedBy { it.lastActiveAtMillis }
            .take(excess)
            .map { it.tabId }
    }
}

/**
 * Tracks last-active timestamps and lightweight scroll/URL snapshots of hibernated tabs
 * so 3GB–4GB RAM Android phones stay buttery smooth with zero background crashes.
 */
class TabHibernationManager(
    initialMaxActiveWebViews: Int = 4
) {
    @Volatile
    private var maxActiveLimit: Int = initialMaxActiveWebViews.coerceIn(3, 6)

    private val lastActiveByTab = ConcurrentHashMap<String, Long>()
    private val hibernatedSnapshots = ConcurrentHashMap<String, HibernatedTabSnapshot>()

    private val _stats = MutableStateFlow(HibernationStats(maxActiveLimit = maxActiveLimit))
    val stats: StateFlow<HibernationStats> = _stats.asStateFlow()

    fun setMaxActiveLimit(limit: Int) {
        maxActiveLimit = limit.coerceIn(3, 6)
        _stats.update { it.copy(maxActiveLimit = maxActiveLimit) }
    }

    fun getMaxActiveLimit(): Int = maxActiveLimit

    fun markTabTouched(tabId: String, nowMillis: Long = System.currentTimeMillis()) {
        lastActiveByTab[tabId] = nowMillis
    }

    fun isHibernated(tabId: String): Boolean = hibernatedSnapshots.containsKey(tabId)

    fun recordHibernatedSnapshot(snapshot: HibernatedTabSnapshot) {
        hibernatedSnapshots[snapshot.tabId] = snapshot
        refreshStats()
    }

    fun consumeHibernatedSnapshot(tabId: String): HibernatedTabSnapshot? {
        val removed = hibernatedSnapshots.remove(tabId)
        refreshStats()
        return removed
    }

    fun onTabClosed(tabId: String) {
        lastActiveByTab.remove(tabId)
        hibernatedSnapshots.remove(tabId)
        refreshStats()
    }

    fun computeCandidatesForLimit(
        liveTabIds: Collection<String>,
        activeTabId: String?,
        mcpAuthorizedTabId: String?,
        backgroundAudioTabId: String?,
        overrideLimit: Int = maxActiveLimit
    ): List<String> {
        val records = liveTabIds.map { id ->
            TabActivityRecord(
                tabId = id,
                lastActiveAtMillis = lastActiveByTab[id] ?: 0L,
                isLiveWebView = true
            )
        }
        return TabHibernationPolicy.selectTabsToHibernate(
            records = records,
            maxActiveWebViews = overrideLimit,
            activeTabId = activeTabId,
            mcpAuthorizedTabId = mcpAuthorizedTabId,
            backgroundAudioTabId = backgroundAudioTabId
        )
    }

    fun updateStats(liveCount: Int, trimReason: String = "") {
        _stats.update {
            it.copy(
                liveWebViewCount = liveCount,
                hibernatedCount = hibernatedSnapshots.size,
                maxActiveLimit = maxActiveLimit,
                lastTrimReason = trimReason.ifBlank { it.lastTrimReason }
            )
        }
    }

    private fun refreshStats() {
        _stats.update { it.copy(hibernatedCount = hibernatedSnapshots.size, maxActiveLimit = maxActiveLimit) }
    }
}
