package com.navai.browser.privacy

import android.app.Activity
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.navai.browser.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ClearDataSelection(
    val clearHistory: Boolean = true,
    val clearCookies: Boolean = true,
    val clearCache: Boolean = true,
    val clearWebStorage: Boolean = true,
    val clearFormCache: Boolean = true
)

/**
 * Quetta-style Privacy Cleaner with selectable 1-tap Panic Clear,
 * Auto-Clear on Exit, and FLAG_SECURE screen-capture blocking for Private Tabs.
 */
object PrivacyCleaner {

    suspend fun clearSelectedData(
        database: AppDatabase,
        activeWebViews: List<WebView>,
        selection: ClearDataSelection
    ) {
        if (selection.clearHistory) {
            withContext(Dispatchers.IO) {
                database.historyDao().clearAll()
            }
        }

        withContext(Dispatchers.Main) {
            if (selection.clearCookies) {
                runCatching {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                }
            }
            if (selection.clearWebStorage) {
                runCatching { WebStorage.getInstance().deleteAllData() }
            }
            activeWebViews.forEach { wv ->
                if (selection.clearCache) runCatching { wv.clearCache(true) }
                if (selection.clearHistory) runCatching { wv.clearHistory() }
                if (selection.clearFormCache) runCatching { wv.clearFormData() }
            }
        }
    }

    /**
     * Toggles Android FLAG_SECURE so Recents previews and screenshots stay completely black
     * when viewing an Incognito/Private tab or the Privacy Vault.
     */
    fun applySecureScreenFlag(activity: Activity, blockScreenshots: Boolean) {
        if (blockScreenshots) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
