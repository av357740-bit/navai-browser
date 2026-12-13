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
import java.util.UUID

private val Context.browserSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "navai_ui_settings"
)

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    OLED_DARK("Deep Cyan Dark")
}

enum class SearchEngine(
    val label: String,
    val queryUrlTemplate: String,
    val shortCode: String,
    val badgeColorHex: Long
) {
    GOOGLE("Google", "https://www.google.com/search?q=%s", "G", 0xFF4285F4),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "D", 0xFFDE5833),
    BRAVE("Brave", "https://search.brave.com/search?q=%s", "Br", 0xFFFB542B),
    BING("Microsoft Bing", "https://www.bing.com/search?q=%s", "B", 0xFF008373),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=%s", "E", 0xFF2FA84F),
    YAHOO("Yahoo", "https://search.yahoo.com/search?p=%s", "Y!", 0xFF6001D2),
    YANDEX("Yandex", "https://yandex.com/search/?text=%s", "Ya", 0xFFFC3F1D)
}

/**
 * Non-PII browser UI, privacy & AI Connector metadata preferences only.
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
    val alwaysUseHttps: Boolean = false,
    val stopAppRedirects: Boolean = false,
    val webTextZoomPercent: Int = 100,
    val defaultTabViewGrid: Boolean = true,
    val mcpRelayUrl: String = "",
    val mcpUniversalKey: String = "",
    val mcpDeviceId: String = "",
    val mcpDeviceSecret: String = "",
    val mcpConnectorsJson: String = "[]",
    val mcpDefaultConnectorId: String = "",
    val mcpCustomApisJson: String = "[]",
    val mcpBridgeEnabled: Boolean = false,
    val customBlockedDomains: Set<String> = emptySet(),
    val customCosmeticRulesJson: String = "{}",
    val adBlockEnabled: Boolean = true,
    val adBlockPausedSites: Set<String> = emptySet(),
    val backgroundVideoAudioEnabled: Boolean = false,
    val privacyLockEnabled: Boolean = false,
    val blockScreenshotsInPrivateTabs: Boolean = true,
    val autoClearOnExitEnabled: Boolean = false,
    val otaAutoCheckEnabled: Boolean = true,
    val lastOtaCheckMillis: Long = 0L,
    val maxActiveWebViews: Int = 4,
    val keepScreenAwakeDuringAi: Boolean = true,
    val keepScreenAwakeManual: Boolean = false
) {
    /**
     * Effective AI Bridge base URL: uses user's Advanced custom URL if set,
     * otherwise falls back seamlessly to BrandConfig.DEFAULT_MCP_BRIDGE_URL.
     */
    val effectiveMcpBridgeUrl: String
        get() = mcpRelayUrl.trim().ifBlank { BrandConfig.DEFAULT_MCP_BRIDGE_URL }
}

class BrowserSettings(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FORCE_DARK = booleanPreferencesKey("force_dark_web_pages")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val ADDRESS_BAR_BOTTOM = booleanPreferencesKey("address_bar_at_bottom")
        val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh_enabled")
        val DEFAULT_DESKTOP = booleanPreferencesKey("default_desktop_mode")
        val SAVE_HISTORY = booleanPreferencesKey("save_history_enabled")
        val ALWAYS_USE_HTTPS = booleanPreferencesKey("always_use_https")
        val STOP_APP_REDIRECTS = booleanPreferencesKey("stop_app_redirects")
        val WEB_TEXT_ZOOM = intPreferencesKey("web_text_zoom_percent")
        val TAB_VIEW_GRID = booleanPreferencesKey("tab_view_grid")
        val MCP_RELAY_URL = stringPreferencesKey("mcp_relay_url")
        val MCP_UNIVERSAL_KEY = stringPreferencesKey("mcp_universal_key")
        val MCP_DEVICE_ID = stringPreferencesKey("mcp_device_id")
        val MCP_DEVICE_SECRET = stringPreferencesKey("mcp_device_secret")
        val MCP_CONNECTORS_JSON = stringPreferencesKey("mcp_connectors_json")
        val MCP_DEFAULT_CONNECTOR_ID = stringPreferencesKey("mcp_default_connector_id")
        val MCP_CUSTOM_APIS_JSON = stringPreferencesKey("mcp_custom_apis_json")
        val MCP_BRIDGE_ENABLED = booleanPreferencesKey("mcp_bridge_enabled")
        val CUSTOM_BLOCKED_DOMAINS = stringSetPreferencesKey("custom_blocked_domains")
        val CUSTOM_COSMETIC_RULES_JSON = stringPreferencesKey("custom_cosmetic_rules_json")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val ADBLOCK_PAUSED_SITES = stringSetPreferencesKey("adblock_paused_sites")
        val BACKGROUND_VIDEO_AUDIO = booleanPreferencesKey("background_video_audio")
        val PRIVACY_LOCK_ENABLED = booleanPreferencesKey("privacy_lock_enabled")
        val BLOCK_SCREENSHOTS_PRIVATE = booleanPreferencesKey("block_screenshots_private")
        val AUTO_CLEAR_ON_EXIT = booleanPreferencesKey("auto_clear_on_exit")
        val OTA_AUTO_CHECK = booleanPreferencesKey("ota_auto_check_enabled")
        val LAST_OTA_CHECK_MS = longPreferencesKey("last_ota_check_millis")
        val MAX_ACTIVE_WEBVIEWS = intPreferencesKey("max_active_webviews")
        val KEEP_AWAKE_DURING_AI = booleanPreferencesKey("keep_screen_awake_during_ai")
        val KEEP_AWAKE_MANUAL = booleanPreferencesKey("keep_screen_awake_manual")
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
                alwaysUseHttps = prefs[Keys.ALWAYS_USE_HTTPS] ?: false,
                stopAppRedirects = prefs[Keys.STOP_APP_REDIRECTS] ?: false,
                webTextZoomPercent = (prefs[Keys.WEB_TEXT_ZOOM] ?: 100).coerceIn(75, 200),
                defaultTabViewGrid = prefs[Keys.TAB_VIEW_GRID] ?: true,
                mcpRelayUrl = prefs[Keys.MCP_RELAY_URL].orEmpty(),
                mcpUniversalKey = prefs[Keys.MCP_UNIVERSAL_KEY].orEmpty(),
                mcpDeviceId = prefs[Keys.MCP_DEVICE_ID].orEmpty(),
                mcpDeviceSecret = prefs[Keys.MCP_DEVICE_SECRET].orEmpty(),
                mcpConnectorsJson = prefs[Keys.MCP_CONNECTORS_JSON] ?: "[]",
                mcpDefaultConnectorId = prefs[Keys.MCP_DEFAULT_CONNECTOR_ID].orEmpty(),
                mcpCustomApisJson = prefs[Keys.MCP_CUSTOM_APIS_JSON] ?: "[]",
                mcpBridgeEnabled = prefs[Keys.MCP_BRIDGE_ENABLED] ?: false,
                customBlockedDomains = prefs[Keys.CUSTOM_BLOCKED_DOMAINS].orEmpty(),
                customCosmeticRulesJson = prefs[Keys.CUSTOM_COSMETIC_RULES_JSON] ?: "{}",
                adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
                adBlockPausedSites = prefs[Keys.ADBLOCK_PAUSED_SITES].orEmpty(),
                backgroundVideoAudioEnabled = prefs[Keys.BACKGROUND_VIDEO_AUDIO] ?: false,
                privacyLockEnabled = prefs[Keys.PRIVACY_LOCK_ENABLED] ?: false,
                blockScreenshotsInPrivateTabs = prefs[Keys.BLOCK_SCREENSHOTS_PRIVATE] ?: true,
                autoClearOnExitEnabled = prefs[Keys.AUTO_CLEAR_ON_EXIT] ?: false,
                otaAutoCheckEnabled = prefs[Keys.OTA_AUTO_CHECK] ?: true,
                lastOtaCheckMillis = prefs[Keys.LAST_OTA_CHECK_MS] ?: 0L,
                maxActiveWebViews = (prefs[Keys.MAX_ACTIVE_WEBVIEWS] ?: 4).coerceIn(3, 6),
                keepScreenAwakeDuringAi = prefs[Keys.KEEP_AWAKE_DURING_AI] ?: true,
                keepScreenAwakeManual = prefs[Keys.KEEP_AWAKE_MANUAL] ?: false
            )
        }

    /**
     * Generates a cryptographically random Zero-PII Device ID (16-char base36-safe route)
     * and Device Secret (48-hex) once per installation so this phone has its own isolated
     * Cloudflare Durable Object namespace.
     */
    suspend fun ensureDeviceIdentity(): Pair<String, String> {
        val current = context.browserSettingsDataStore.data.first()
        val existingId = current[Keys.MCP_DEVICE_ID].orEmpty()
        val existingSecret = current[Keys.MCP_DEVICE_SECRET].orEmpty()
        if (existingId.length >= 12 && existingSecret.length >= 32) {
            return existingId to existingSecret
        }
        val newDeviceId = existingId.ifBlank {
            UUID.randomUUID().toString().replace("-", "").take(16).lowercase()
        }
        val newSecret = existingSecret.ifBlank { randomHex(24) }
        context.browserSettingsDataStore.edit {
            it[Keys.MCP_DEVICE_ID] = newDeviceId
            it[Keys.MCP_DEVICE_SECRET] = newSecret
        }
        return newDeviceId to newSecret
    }

    suspend fun ensureMcpUniversalKey(): String {
        val current = context.browserSettingsDataStore.data.first()[Keys.MCP_UNIVERSAL_KEY].orEmpty()
        if (current.length >= 32) return current
        return regenerateMcpUniversalKey()
    }

    suspend fun regenerateMcpUniversalKey(): String {
        val freshKey = randomHex(24)
        context.browserSettingsDataStore.edit { it[Keys.MCP_UNIVERSAL_KEY] = freshKey }
        return freshKey
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun saveMcpConnectorsJson(json: String) {
        context.browserSettingsDataStore.edit { it[Keys.MCP_CONNECTORS_JSON] = json }
    }

    suspend fun setMcpDefaultConnectorId(connectorId: String) {
        context.browserSettingsDataStore.edit { it[Keys.MCP_DEFAULT_CONNECTOR_ID] = connectorId.trim() }
    }

    suspend fun saveMcpCustomApisJson(json: String) {
        context.browserSettingsDataStore.edit { it[Keys.MCP_CUSTOM_APIS_JSON] = json }
    }

    suspend fun saveCustomCosmeticRulesJson(json: String) {
        context.browserSettingsDataStore.edit { it[Keys.CUSTOM_COSMETIC_RULES_JSON] = json }
    }

    suspend fun setMcpBridgeEnabled(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.MCP_BRIDGE_ENABLED] = enabled }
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

    suspend fun setAlwaysUseHttps(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.ALWAYS_USE_HTTPS] = enabled }
    }

    suspend fun setStopAppRedirects(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.STOP_APP_REDIRECTS] = enabled }
    }

    suspend fun setWebTextZoomPercent(percent: Int) {
        context.browserSettingsDataStore.edit { it[Keys.WEB_TEXT_ZOOM] = percent.coerceIn(75, 200) }
    }

    suspend fun setDefaultTabViewGrid(grid: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.TAB_VIEW_GRID] = grid }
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

    suspend fun setKeepScreenAwakeDuringAi(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.KEEP_AWAKE_DURING_AI] = enabled }
    }

    suspend fun setKeepScreenAwakeManual(enabled: Boolean) {
        context.browserSettingsDataStore.edit { it[Keys.KEEP_AWAKE_MANUAL] = enabled }
    }
}
