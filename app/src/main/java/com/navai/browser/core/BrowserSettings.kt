package com.navai.browser.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.browserSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "navai_ui_settings"
)

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    OLED_DARK("Deep Cyan Dark")
}

enum class SearchEngine(val label: String, val queryUrlTemplate: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s")
}

/**
 * Non-PII browser UI & behavior preferences only.
 * STRICT PRIVACY LAW: Never store personal identity, credentials, or form answers here.
 */
data class BrowserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val forceDarkWebPages: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val addressBarAtBottom: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val defaultDesktopMode: Boolean = false,
    val saveHistoryEnabled: Boolean = true,
    val mcpRelayUrl: String = "",
    val mcpUniversalKey: String = "",
    val customBlockedDomains: Set<String> = emptySet(),
    val adBlockEnabled: Boolean = true,
    val adBlockPausedSites: Set<String> = emptySet(),
    val backgroundVideoAudioEnabled: Boolean = false,
    val privacyLockEnabled: Boolean = false,
    val blockScreenshotsInPrivateTabs: Boolean = true,
    val autoClearOnExitEnabled: Boolean = false,
    val otaAutoCheckEnabled: Boolean = true,
    val lastOtaCheckMillis: Long = 0L,
    val maxActiveWebViews: Int = 4
)

class BrowserSettings(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FORCE_DARK = booleanPreferencesKey("force_dark_web_pages")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val ADDRESS_BAR_BOTTOM = booleanPreferencesKey("address_bar_at_bottom")
        val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh_enabled")
        val DEFAULT_DESKTOP = booleanPreferencesKey("default_desktop_mode")
        val SAVE_HISTORY = booleanPreferencesKey("save_history_enabled")
        val MCP_RELAY_URL = stringPreferencesKey("mcp_relay_url")
        val MCP_UNIVERSAL_KEY = stringPreferencesKey("mcp_universal_key")
        val CUSTOM_BLOCKED_DOMAINS = stringSetPreferencesKey("custom_blocked_domains")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val ADBLOCK_PAUSED_SITES = stringSetPreferencesKey("adblock_paused_sites")
        val BACKGROUND_VIDEO_AUDIO = booleanPreferencesKey("background_video_audio")
        val PRIVACY_LOCK_ENABLED = booleanPreferencesKey("privacy_lock_enabled")
        val BLOCK_SCREENSHOTS_PRIVATE = booleanPreferencesKey("block_screenshots_private")
        val AUTO_CLEAR_ON_EXIT = booleanPreferencesKey("auto_clear_on_exit")
        val OTA_AUTO_CHECK = booleanPreferencesKey("ota_auto_check_enabled")
        val LAST_OTA_CHECK_MS = longPreferencesKey("last_ota_check_millis")
        val MAX_ACTIVE_WEBVIEWS = intPreferencesKey("max_active_webviews")
    }

    val preferencesFlow: Flow<BrowserPreferences> =
        context.browserSettingsDataStore.data.map { prefs ->
            BrowserPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                    AppThemeMode.entries.firstOrNull { it.name == raw }
                } ?: AppThemeMode.SYSTEM,
                forceDarkWebPages = prefs[Keys.FORCE_DARK] ?: false,
                searchEngine = prefs[Keys.SEARCH_ENGINE]?.let { raw ->
                    SearchEngine.entries.firstOrNull { it.name == raw }
                } ?: SearchEngine.GOOGLE,
                addressBarAtBottom = prefs[Keys.ADDRESS_BAR_BOTTOM] ?: true,
                pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH] ?: true,
                defaultDesktopMode = prefs[Keys.DEFAULT_DESKTOP] ?: false,
                saveHistoryEnabled = prefs[Keys.SAVE_HISTORY] ?: true,
                mcpRelayUrl = prefs[Keys.MCP_RELAY_URL].orEmpty(),
                mcpUniversalKey = prefs[Keys.MCP_UNIVERSAL_KEY].orEmpty(),
                customBlockedDomains = prefs[Keys.CUSTOM_BLOCKED_DOMAINS].orEmpty(),
                adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
                adBlockPausedSites = prefs[Keys.ADBLOCK_PAUSED_SITES].orEmpty(),
                backgroundVideoAudioEnabled = prefs[Keys.BACKGROUND_VIDEO_AUDIO] ?: false,
                privacyLockEnabled = prefs[Keys.PRIVACY_LOCK_ENABLED] ?: false,
                blockScreenshotsInPrivateTabs = prefs[Keys.BLOCK_SCREENSHOTS_PRIVATE] ?: true,
                autoClearOnExitEnabled = prefs[Keys.AUTO_CLEAR_ON_EXIT] ?: false,
                otaAutoCheckEnabled = prefs[Keys.OTA_AUTO_CHECK] ?: true,
                lastOtaCheckMillis = prefs[Keys.LAST_OTA_CHECK_MS] ?: 0L,
                maxActiveWebViews = (prefs[Keys.MAX_ACTIVE_WEBVIEWS] ?: 4).coerceIn(3, 6)
            )
        }

    suspend fun ensureMcpUniversalKey(): String {
        val current = context.browserSettingsDataStore.data.first()[Keys.MCP_UNIVERSAL_KEY].orEmpty()
        if (current.length >= 32) return current
        return regenerateMcpUniversalKey()
    }

    suspend fun regenerateMcpUniversalKey(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val freshKey = bytes.joinToString("") { "%02x".format(it) }
        context.browserSettingsDataStore.edit { it[Keys.MCP_UNIVERSAL_KEY] = freshKey }
        return freshKey
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.browserSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setForceDarkWebPages(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.FORCE_DARK] = enabled }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserSettingsDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setAddressBarAtBottom(atBottom: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.ADDRESS_BAR_BOTTOM] = atBottom }
    }

    suspend fun setPullToRefreshEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.PULL_TO_REFRESH] = enabled }
    }

    suspend fun setDefaultDesktopMode(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.DEFAULT_DESKTOP] = enabled }
    }

    suspend fun setSaveHistoryEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setMcpRelayUrl(url: String) {
        context.browserSettingsDataStore.edit { it[Keys.MCP_RELAY_URL] = url.trim() }
    }

    suspend fun setCustomBlockedDomains(domains: Set<String>) {
        val cleaned = domains.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        context.browserSettingsDataStore.edit { it[Keys.CUSTOM_BLOCKED_DOMAINS] = cleaned }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.ADBLOCK_ENABLED] = enabled }
    }

    suspend fun setAdBlockPausedSites(sites: Set<String>) {
        val cleaned = sites.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        context.browserSettingsDataStore.edit { it[Keys.ADBLOCK_PAUSED_SITES] = cleaned }
    }

    suspend fun setBackgroundVideoAudioEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.BACKGROUND_VIDEO_AUDIO] = enabled }
    }

    suspend fun setPrivacyLockEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.PRIVACY_LOCK_ENABLED] = enabled }
    }

    suspend fun setBlockScreenshotsInPrivateTabs(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.BLOCK_SCREENSHOTS_PRIVATE] = enabled }
    }

    suspend fun setAutoClearOnExitEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.AUTO_CLEAR_ON_EXIT] = enabled }
    }

    suspend fun setOtaAutoCheckEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.OTA_AUTO_CHECK] = enabled }
    }

    suspend fun setLastOtaCheckMillis(timestamp: Long) {
        context.browserSettingsDataStore.edit { it[Keys.LAST_OTA_CHECK_MS] = timestamp }
    }

    suspend fun setMaxActiveWebViews(limit: Int) {
        context.browserSettingsDataStore.edit { it[Keys.MAX_ACTIVE_WEBVIEWS] = limit.coerceIn(3, 6) }
    }
}
