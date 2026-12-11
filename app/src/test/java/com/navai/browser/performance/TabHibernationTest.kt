package com.navai.browser.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabHibernationTest {

    @Test
    fun `hibernates oldest idle tabs while NEVER hibernating active, MCP, or audio tabs`() {
        val records = listOf(
            TabActivityRecord(tabId = "tab-1-oldest", lastActiveAtMillis = 100L, isLiveWebView = true),
            TabActivityRecord(tabId = "tab-2-mcp", lastActiveAtMillis = 200L, isLiveWebView = true),
            TabActivityRecord(tabId = "tab-3-audio", lastActiveAtMillis = 300L, isLiveWebView = true),
            TabActivityRecord(tabId = "tab-4-idle", lastActiveAtMillis = 400L, isLiveWebView = true),
            TabActivityRecord(tabId = "tab-5-idle", lastActiveAtMillis = 500L, isLiveWebView = true),
            TabActivityRecord(tabId = "tab-6-active", lastActiveAtMillis = 600L, isLiveWebView = true)
        )

        // 6 live WebViews, max limit = 4 -> must hibernate 2 oldest unprotected tabs (tab-1-oldest & tab-4-idle)
        val toHibernate = TabHibernationPolicy.selectTabsToHibernate(
            records = records,
            maxActiveWebViews = 4,
            activeTabId = "tab-6-active",
            mcpAuthorizedTabId = "tab-2-mcp",
            backgroundAudioTabId = "tab-3-audio"
        )

        assertEquals(listOf("tab-1-oldest", "tab-4-idle"), toHibernate)
        assertFalse(toHibernate.contains("tab-6-active"))
        assertFalse(toHibernate.contains("tab-2-mcp"))
        assertFalse(toHibernate.contains("tab-3-audio"))
    }

    @Test
    fun `returns empty list when live WebViews are within configured RAM cap`() {
        val records = listOf(
            TabActivityRecord(tabId = "t1", lastActiveAtMillis = 10L, isLiveWebView = true),
            TabActivityRecord(tabId = "t2", lastActiveAtMillis = 20L, isLiveWebView = true),
            TabActivityRecord(tabId = "t3", lastActiveAtMillis = 30L, isLiveWebView = true)
        )

        val toHibernate = TabHibernationPolicy.selectTabsToHibernate(
            records = records,
            maxActiveWebViews = 4,
            activeTabId = "t3",
            mcpAuthorizedTabId = null
        )

        assertTrue(toHibernate.isEmpty())
    }
}
