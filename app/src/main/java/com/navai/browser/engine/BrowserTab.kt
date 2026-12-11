package com.navai.browser.engine

import com.navai.browser.core.BrandConfig
import java.util.UUID

/**
 * Immutable UI state model for a single browser tab.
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
    val createdAt: Long = System.currentTimeMillis()
)
