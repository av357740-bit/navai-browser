package com.navai.browser.engine

import com.navai.browser.core.BrandConfig
import java.util.UUID

/**
 * Immutable UI state model for a single browser tab.
 * Tracks parentTabId so native swipe-back on child tabs (window.open / RTPS forms)
 * returns seamlessly to the parent page instead of closing the browser.
 */
data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = BrandConfig.HOME_URI,
    val title: String = "Speed Dial",
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val hasSslError: Boolean = false,
    val parentTabId: String? = null,
    val groupName: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Long-press context menu request triggered from WebView HitTestResult.
 */
data class LinkContextMenuRequest(
    val tabId: String,
    val url: String,
    val isImage: Boolean = false,
    val linkLabel: String = "",
    val linkText: String = ""
)

/**
 * Lightweight recently-closed tab record (RAM-only, non-incognito only) for Quetta-style Recent Tabs.
 */
data class ClosedTabRecord(
    val title: String,
    val url: String,
    val closedAt: Long = System.currentTimeMillis()
)
