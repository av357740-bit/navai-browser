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
}
