package com.navai.browser

import com.navai.browser.core.BrandConfig
import com.navai.browser.engine.BrowserTab
import com.navai.browser.engine.TabStateReducer
import com.navai.browser.engine.TabsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabManagerLogicTest {

    @Test
    fun createTab_setsNewTabAsActiveAndSeparatesIncognito() {
        val (s1, normalTab) = TabStateReducer.createTab(TabsState(), "https://ssc.gov.in", isIncognito = false)
        val (s2, incogTab) = TabStateReducer.createTab(s1, "https://duckduckgo.com", isIncognito = true)

        assertEquals(2, s2.tabs.size)
        assertEquals(1, s2.normalTabs.size)
        assertEquals(1, s2.incognitoTabs.size)
        assertEquals(incogTab.id, s2.activeTabId)
        assertEquals(normalTab.id, s2.normalTabs.first().id)
    }

    @Test
    fun closeLastIncognitoTab_signalsWipeAndFallsBackToNormalTab() {
        val (s1, normalTab) = TabStateReducer.createTab(TabsState(), "https://ssc.gov.in", isIncognito = false)
        val (s2, incogTab) = TabStateReducer.createTab(s1, "https://duckduckgo.com", isIncognito = true)

        val (afterClose, wipedLastIncognito, removed) = TabStateReducer.closeTab(s2, incogTab.id)

        assertTrue(removed)
        assertTrue("Closing the final incognito tab must trigger incognito wipe", wipedLastIncognito)
        assertEquals(1, afterClose.tabs.size)
        assertEquals(normalTab.id, afterClose.activeTabId)
    }

    @Test
    fun closeOnlyTab_createsFreshSpeedDialHomeTab() {
        val (s1, onlyTab) = TabStateReducer.createTab(TabsState(), "https://ssc.gov.in", isIncognito = false)
        val (afterClose, wipedIncognito, removed) = TabStateReducer.closeTab(s1, onlyTab.id)

        assertTrue(removed)
        assertFalse(wipedIncognito)
        assertEquals(1, afterClose.tabs.size)
        assertNotNull(afterClose.activeTab)
        assertEquals(BrandConfig.HOME_URI, afterClose.activeTab!!.url)
        assertFalse(afterClose.activeTab!!.isIncognito)
    }

    @Test
    fun closeAllIncognitoOnly_preservesNormalTabsAndWipesIncognito() {
        val (s1, normal1) = TabStateReducer.createTab(TabsState(), "https://ssc.gov.in", isIncognito = false)
        val (s2, _) = TabStateReducer.createTab(s1, "https://duckduckgo.com", isIncognito = true)
        val (s3, _) = TabStateReducer.createTab(s2, "https://en.wikipedia.org", isIncognito = true)

        val (afterCloseAll, wipedIncognito) = TabStateReducer.closeAllTabs(s3, incognitoOnly = true)

        assertTrue(wipedIncognito)
        assertEquals(1, afterCloseAll.tabs.size)
        assertEquals(0, afterCloseAll.incognitoTabs.size)
        assertEquals(normal1.id, afterCloseAll.activeTabId)
    }

    @Test
    fun shouldRecordHistory_blocksIncognitoAndNonHttpUrls() {
        val normalTab = BrowserTab(isIncognito = false)
        val incognitoTab = BrowserTab(isIncognito = true)

        assertTrue(TabStateReducer.shouldRecordHistory(normalTab, true, "https://serviceonline.bihar.gov.in"))
        assertFalse(TabStateReducer.shouldRecordHistory(incognitoTab, true, "https://serviceonline.bihar.gov.in"))
        assertFalse(TabStateReducer.shouldRecordHistory(normalTab, false, "https://serviceonline.bihar.gov.in"))
        assertFalse(TabStateReducer.shouldRecordHistory(normalTab, true, BrandConfig.HOME_URI))
        assertFalse(TabStateReducer.shouldRecordHistory(normalTab, true, "file:///offline/test.mht"))
    }

    @Test
    fun closeChildTab_returnsDirectlyToParentTab() {
        val (s1, parent) = TabStateReducer.createTab(TabsState(), "https://serviceonline.bihar.gov.in", isIncognito = false)
        val (s2, other) = TabStateReducer.createTab(s1, "https://ssc.gov.in", isIncognito = false)
        val (s3, child) = TabStateReducer.createTab(
            state = s2,
            url = "https://serviceonline.bihar.gov.in/form",
            isIncognito = false,
            parentTabId = parent.id
        )
        assertEquals(child.id, s3.activeTabId)

        val (afterClose, _, removed) = TabStateReducer.closeTab(s3, child.id)
        assertTrue(removed)
        assertEquals(parent.id, afterClose.activeTabId)
        assertEquals(2, afterClose.tabs.size)
        assertTrue(afterClose.tabs.any { it.id == other.id })
    }

    @Test
    fun assignGroup_groupsNormalTabsAndSkipsIncognito() {
        val (s1, t1) = TabStateReducer.createTab(TabsState(), "https://serviceonline.bihar.gov.in", isIncognito = false)
        val (s2, t2) = TabStateReducer.createTab(s1, "https://ssc.gov.in", isIncognito = false)
        val (s3, incog) = TabStateReducer.createTab(s2, "https://duckduckgo.com", isIncognito = true)

        val grouped = TabStateReducer.assignGroup(s3, setOf(t1.id, t2.id, incog.id), "Govt Forms")
        assertEquals(2, grouped.tabGroups["Govt Forms"]?.size)
        assertEquals(null, grouped.incognitoTabs.first().groupName)
    }
}
