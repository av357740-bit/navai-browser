package com.navai.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.AppThemeMode
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.BrowserPreferences
import com.navai.browser.core.SearchEngine
import com.navai.browser.ui.theme.NavBarDark
import com.navai.browser.ui.theme.NavBarLight
import kotlin.math.roundToInt

private enum class SettingsSubScreen(val title: String) {
    ROOT("Settings"),
    SEARCH_ENGINE("Search Engine"),
    APPEARANCE("Appearance"),
    DOWNLOADS("Download Settings"),
    ACCESSIBILITY("Accessibility & Performance"),
    PRIVACY_GUARD("Privacy Guard"),
    LOCK_ACCESS("Lock Access"),
    MANAGE_DATA("Manage Data"),
    DELETE_SPECIFIC_DATA("Delete Specific Data"),
    ADVANCED("Advanced"),
    UPDATES("App Updates"),
    ABOUT("About ${BrandConfig.APP_NAME}")
}

/**
 * Full Quetta-style Settings with dedicated deep sub-screens styled in NavAI Cyan-Sky-Blue.
 * Strictly excludes Video Options, Extensions, Password Manager, Sync Account, and Playlist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: BrowserPreferences,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onForceDarkChange: (Boolean) -> Unit,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onAddressBarPositionChange: (Boolean) -> Unit,
    onPullToRefreshChange: (Boolean) -> Unit,
    onDefaultDesktopChange: (Boolean) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit,
    onAlwaysUseHttpsChange: (Boolean) -> Unit = {},
    onStopAppRedirectsChange: (Boolean) -> Unit = {},
    onWebTextZoomChange: (Int) -> Unit = {},
    onDefaultTabViewGridChange: (Boolean) -> Unit = {},
    onAdBlockChange: (Boolean) -> Unit = {},
    onPrivacyLockChange: (Boolean) -> Unit = {},
    onBlockScreenshotsChange: (Boolean) -> Unit = {},
    onAutoClearOnExitChange: (Boolean) -> Unit = {},
    onOtaAutoCheckChange: (Boolean) -> Unit = {},
    onMaxActiveWebViewsChange: (Int) -> Unit = {},
    onKeepScreenAwakeDuringAiChange: (Boolean) -> Unit = {},
    onKeepScreenAwakeManualChange: (Boolean) -> Unit = {},
    onSaveCustomBridgeUrl: (String) -> Unit = {},
    isCheckingForUpdate: Boolean = false,
    hibernatedTabsCount: Int = 0,
    onCheckForUpdatesNow: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onDeleteSpecificHistory: () -> Unit = {},
    onDeleteSpecificCookies: () -> Unit = {},
    onDeleteSpecificCaches: () -> Unit = {},
    onDeleteSpecificFavorites: () -> Unit = {},
    onClearAllBrowsingData: () -> Unit,
    openAdvancedOnLaunch: Boolean = false,
    aiAutomationSubtitle: String = "MCP Bridge · Custom API · Sarvam · ChatGPT · Claude · Grok",
    onOpenAiAutomation: () -> Unit = {},
    onBack: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDark) NavBarDark else NavBarLight
    val accentCyan = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    var subScreen by remember(openAdvancedOnLaunch) {
        mutableStateOf(if (openAdvancedOnLaunch) SettingsSubScreen.ADVANCED else SettingsSubScreen.ROOT)
    }

    val navigateBack: () -> Unit = {
        when (subScreen) {
            SettingsSubScreen.DELETE_SPECIFIC_DATA -> subScreen = SettingsSubScreen.MANAGE_DATA
            SettingsSubScreen.ROOT -> onBack()
            else -> subScreen = SettingsSubScreen.ROOT
        }
    }

    BackHandler(enabled = subScreen != SettingsSubScreen.ROOT) {
        navigateBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = headerBg,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = { Text(subScreen.title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .padding(bottom = 28.dp)
        ) {
            when (subScreen) {
                SettingsSubScreen.ROOT -> {
                    // Brand Identity Card with Pravej Ahmad credit
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accentCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = BrandConfig.APP_NAME,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "v${BrandConfig.VERSION_NAME} · ${BrandConfig.DEVELOPER_ATTRIBUTION}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    SettingsGroupLabel("AI & AUTOMATION")
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            NavSettingsRow(
                                Icons.Default.AutoAwesome,
                                "AI Automation",
                                aiAutomationSubtitle,
                                accentCyan
                            ) { onOpenAiAutomation() }
                        }
                    }

                    SettingsGroupLabel("GENERAL")
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            NavSettingsRow(Icons.Default.Search, "Search Engine", prefs.searchEngine.label, accentCyan) {
                                subScreen = SettingsSubScreen.SEARCH_ENGINE
                            }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(
                                Icons.Default.Palette,
                                "Appearance",
                                "${prefs.themeMode.label} · ${if (prefs.addressBarAtBottom) "Bottom Bar" else "Top Bar"}",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.APPEARANCE }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(Icons.Default.Download, "Download Settings", "Saved to Downloads/NavAI", accentCyan) {
                                subScreen = SettingsSubScreen.DOWNLOADS
                            }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(
                                Icons.Default.AccessibilityNew,
                                "Accessibility & Performance",
                                "Text ${prefs.webTextZoomPercent}% · Awake ${if (prefs.keepScreenAwakeManual) "ON" else if (prefs.keepScreenAwakeDuringAi) "Auto-AI" else "Off"}",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.ACCESSIBILITY }
                        }
                    }

                    SettingsGroupLabel("PRIVACY & SECURITY")
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            NavSettingsRow(
                                Icons.Default.Shield,
                                "Privacy Guard",
                                if (prefs.adBlockEnabled) "AdBlock ON · .gov.in safe" else "AdBlock Paused",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.PRIVACY_GUARD }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(
                                Icons.Default.Lock,
                                "Lock Access",
                                if (prefs.privacyLockEnabled) "Biometric / PIN Vault ON" else "Unlocked",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.LOCK_ACCESS }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(Icons.Default.CleaningServices, "Manage Data", "History, Cookies, Caches & Zero-PII", accentCyan) {
                                subScreen = SettingsSubScreen.MANAGE_DATA
                            }
                        }
                    }

                    SettingsGroupLabel("ADVANCED & ABOUT")
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            NavSettingsRow(
                                Icons.Default.Tune,
                                "Advanced",
                                if (prefs.mcpRelayUrl.isBlank()) "Default Free AI Bridge" else "Custom AI Bridge URL",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.ADVANCED }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(
                                Icons.Default.SystemUpdate,
                                "App Updates (Free GitHub OTA)",
                                if (isCheckingForUpdate) "Checking…" else "v${BrandConfig.VERSION_NAME}",
                                accentCyan
                            ) { subScreen = SettingsSubScreen.UPDATES }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(Icons.Default.Share, "Share ${BrandConfig.APP_NAME}", "Invite friends to NavAI Browser", accentCyan) {
                                onShareApp()
                            }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(Icons.Default.Info, "About ${BrandConfig.APP_NAME}", "v${BrandConfig.VERSION_NAME} · ${BrandConfig.DEVELOPER_NAME}", accentCyan) {
                                subScreen = SettingsSubScreen.ABOUT
                            }
                        }
                    }
                }

                SettingsSubScreen.SEARCH_ENGINE -> {
                    Text(
                        text = "Choose your default search engine. You can also switch anytime from the left icon inside the search bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            SearchEngine.entries.forEachIndexed { idx, engine ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSearchEngineChange(engine) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    SearchEngineLogo(engine = engine, size = 28.dp)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = engine.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (prefs.searchEngine == engine) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (prefs.searchEngine == engine) {
                                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = accentCyan)
                                    }
                                }
                                if (idx < SearchEngine.entries.lastIndex) {
                                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                                }
                            }
                        }
                    }
                }

                SettingsSubScreen.APPEARANCE -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text("Theme Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accentCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = prefs.themeMode == mode,
                                        onClick = { onThemeModeChange(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Bottom Address Bar", "Ergonomic one-handed thumb bar (off moves to top)", prefs.addressBarAtBottom, onAddressBarPositionChange)
                            InlineToggleRow("Force Dark Web Pages", "Applies dark theme to bright white sites", prefs.forceDarkWebPages, onForceDarkChange)
                            InlineToggleRow("Pull-to-Refresh", "Swipe down to reload page (turn off for long forms)", prefs.pullToRefreshEnabled, onPullToRefreshChange)
                            InlineToggleRow("Grid Tab Switcher", "Show open tabs in 2-column grid (off uses list view)", prefs.defaultTabViewGrid, onDefaultTabViewGridChange)
                        }
                    }
                }

                SettingsSubScreen.DOWNLOADS -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                            Text("Download Location", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accentCyan)
                            Text("Internal Storage / Downloads / NavAI", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "All downloaded PDFs, admit cards, offline MHTML pages, and resized Sarkari photos are saved cleanly inside Downloads/NavAI. Private Vault files stay hidden from your phone Gallery (.nomedia).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                SettingsSubScreen.ACCESSIBILITY -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                            Text("Default Web Text Size: ${prefs.webTextZoomPercent}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = prefs.webTextZoomPercent.toFloat(),
                                onValueChange = { onWebTextZoomChange(((it / 5f).roundToInt() * 5).coerceIn(75, 200)) },
                                valueRange = 75f..200f
                            )
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Default Desktop Mode", "Open new tabs with Desktop Chrome layout", prefs.defaultDesktopMode, onDefaultDesktopChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow(
                                "Keep Screen Awake During Live AI",
                                "Prevents 15s screen timeout automatically while AI is working",
                                prefs.keepScreenAwakeDuringAi,
                                onKeepScreenAwakeDuringAiChange
                            )
                            InlineToggleRow(
                                "Keep Screen Awake Manually (Always On)",
                                "Keeps display awake even when AI automation is idle",
                                prefs.keepScreenAwakeManual,
                                onKeepScreenAwakeManualChange
                            )
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            Text("Active WebViews in RAM (Low-RAM Protection)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Hibernated tabs right now: $hibernatedTabsCount. Keeping 3–4 active tabs keeps 3GB/4GB RAM phones ultra-fast.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 4, 5, 6).forEach { limit ->
                                    FilterChip(
                                        selected = prefs.maxActiveWebViews == limit,
                                        onClick = { onMaxActiveWebViewsChange(limit) },
                                        label = { Text("$limit Tabs") }
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsSubScreen.PRIVACY_GUARD -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                            InlineToggleRow("Offline Ad & Tracker Shield", "Fast O(1) host blocking (auto-whitelists .gov.in / .nic.in)", prefs.adBlockEnabled, onAdBlockChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Always Use HTTPS", "Automatically upgrades insecure HTTP sites to HTTPS", prefs.alwaysUseHttps, onAlwaysUseHttpsChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Stop Apps from Opening", "Blocks third-party sites from jumping into external apps", prefs.stopAppRedirects, onStopAppRedirectsChange)
                        }
                    }
                }

                SettingsSubScreen.LOCK_ACCESS -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                            InlineToggleRow("Biometric / PIN Privacy Lock", "Locks Private Tabs, Vault Bookmarks & Private Files", prefs.privacyLockEnabled, onPrivacyLockChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Block Screenshots in Private Tabs", "Enables Android FLAG_SECURE inside Incognito & Vault", prefs.blockScreenshotsInPrivateTabs, onBlockScreenshotsChange)
                        }
                    }
                }

                SettingsSubScreen.MANAGE_DATA -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                            InlineToggleRow("Save Browsing History", "Incognito tabs never record history", prefs.saveHistoryEnabled, onSaveHistoryChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            InlineToggleRow("Auto-Clear on Exit", "Automatically clears cache & cookies on closing app", prefs.autoClearOnExitEnabled, onAutoClearOnExitChange)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            NavSettingsRow(Icons.Default.CleaningServices, "Delete Specific Data", "History, Cookies, Caches, Favorites", accentCyan) {
                                subScreen = SettingsSubScreen.DELETE_SPECIFIC_DATA
                            }
                            Text(
                                text = "Zero-PII Guarantee: ${BrandConfig.APP_NAME} never stores Aadhaar, PAN, name, phone, or form answers on disk or any server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onClearAllBrowsingData,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Clear All History, Cache & Cookies", color = Color.White)
                            }
                        }
                    }
                }

                SettingsSubScreen.DELETE_SPECIFIC_DATA -> {
                    // Quetta-style Delete Specific Data (strictly NO Playlist!)
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            DeleteSpecificRow(Icons.Default.History, "History", accentCyan, onDeleteSpecificHistory)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            DeleteSpecificRow(Icons.Default.Cookie, "Cookies", accentCyan, onDeleteSpecificCookies)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            DeleteSpecificRow(Icons.Default.Storage, "Caches", accentCyan, onDeleteSpecificCaches)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            DeleteSpecificRow(Icons.Default.Bookmark, "Favorites", accentCyan, onDeleteSpecificFavorites)
                        }
                    }
                }

                SettingsSubScreen.ADVANCED -> {
                    var bridgeUrlInput by remember(prefs.mcpRelayUrl) { mutableStateOf(prefs.mcpRelayUrl) }
                    var savedFeedback by remember { mutableStateOf(false) }

                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                            Text("Custom AI Bridge Server URL (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Leave blank to use the built-in free Cloudflare AI Bridge (${BrandConfig.DEFAULT_MCP_BRIDGE_URL}). Only enter a URL here if you deployed your own Cloudflare Workers or Node bridge.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = bridgeUrlInput,
                                onValueChange = { bridgeUrlInput = it; savedFeedback = false },
                                label = { Text("Bridge HTTPS URL") },
                                placeholder = { Text(BrandConfig.DEFAULT_MCP_BRIDGE_URL) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        onSaveCustomBridgeUrl(bridgeUrlInput.trim())
                                        savedFeedback = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Save Bridge URL")
                                }
                                OutlinedButton(
                                    onClick = {
                                        bridgeUrlInput = ""
                                        onSaveCustomBridgeUrl("")
                                        savedFeedback = true
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Reset Default")
                                }
                            }
                            if (savedFeedback) {
                                Text("Bridge server setting saved!", color = Color(0xFF10B981), fontSize = 12.sp)
                            }
                        }
                    }
                }

                SettingsSubScreen.UPDATES -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                            InlineToggleRow("Auto-Check Updates (24h)", "Checks GitHub Releases max once per day", prefs.otaAutoCheckEnabled, onOtaAutoCheckChange)
                            Button(
                                onClick = onCheckForUpdatesNow,
                                enabled = !isCheckingForUpdate,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isCheckingForUpdate) "Checking GitHub Releases…" else "Check for Updates Now")
                            }
                        }
                    }
                }

                SettingsSubScreen.ABOUT -> {
                    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(18.dp)) {
                            Text(BrandConfig.APP_NAME, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accentCyan)
                            Text("Version ${BrandConfig.VERSION_NAME} (Build ${BrandConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(BrandConfig.APP_SLOGAN, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                            Text(
                                text = BrandConfig.DEVELOPER_ATTRIBUTION,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentCyan
                            )
                            Text(
                                text = "Engine: Native Android Chromium WebView · Zero-PII Architecture · Zero-Firebase Cloudflare WebSocket Hibernation Bridge · Full OAuth 2.1 + MCP + Sarvam Custom REST API.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupLabel(label: String) {
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp)
    )
}

@Composable
private fun NavSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DeleteSpecificRow(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    onDelete: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete $label", tint = Color(0xFFEF4444))
        }
    }
}

@Composable
private fun InlineToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
