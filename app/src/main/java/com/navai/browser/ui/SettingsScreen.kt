package com.navai.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.navai.browser.core.AppThemeMode
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.BrowserPreferences
import com.navai.browser.core.SearchEngine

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
    onAdBlockChange: (Boolean) -> Unit = {},
    onBackgroundAudioChange: (Boolean) -> Unit = {},
    onPrivacyLockChange: (Boolean) -> Unit = {},
    onBlockScreenshotsChange: (Boolean) -> Unit = {},
    onAutoClearOnExitChange: (Boolean) -> Unit = {},
    onOtaAutoCheckChange: (Boolean) -> Unit = {},
    onMaxActiveWebViewsChange: (Int) -> Unit = {},
    isCheckingForUpdate: Boolean = false,
    hibernatedTabsCount: Int = 0,
    onCheckForUpdatesNow: () -> Unit = {},
    onClearAllBrowsingData: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            SectionHeading("Appearance")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("App Theme", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            ListItem(
                headlineContent = { Text("Force Dark Web Pages") },
                supportingContent = { Text("Darkens bright white websites using Chromium darkening + CSS fallback") },
                trailingContent = {
                    Switch(
                        checked = prefs.forceDarkWebPages,
                        onCheckedChange = onForceDarkChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Bottom Address Bar") },
                supportingContent = { Text("Recommended for one-handed thumb use (disable to move bar to top)") },
                trailingContent = {
                    Switch(
                        checked = prefs.addressBarAtBottom,
                        onCheckedChange = onAddressBarPositionChange
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("Search & Navigation")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Default Search Engine", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchEngine.entries.forEach { engine ->
                        FilterChip(
                            selected = prefs.searchEngine == engine,
                            onClick = { onSearchEngineChange(engine) },
                            label = { Text(engine.label) }
                        )
                    }
                }
            }

            ListItem(
                headlineContent = { Text("Pull-to-Refresh") },
                supportingContent = { Text("Only triggers at top of page. Turn off while filling long forms.") },
                trailingContent = {
                    Switch(
                        checked = prefs.pullToRefreshEnabled,
                        onCheckedChange = onPullToRefreshChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Default Desktop Mode") },
                supportingContent = { Text("Open new tabs with Desktop Chrome User-Agent") },
                trailingContent = {
                    Switch(
                        checked = prefs.defaultDesktopMode,
                        onCheckedChange = onDefaultDesktopChange
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("AdBlock, Media & Quetta Powers")

            ListItem(
                headlineContent = { Text("Offline Ad & Tracker Shield") },
                supportingContent = { Text("O(1) host blocking + cosmetic hiding (auto-whitelists .gov.in / .nic.in)") },
                trailingContent = {
                    Switch(
                        checked = prefs.adBlockEnabled,
                        onCheckedChange = onAdBlockChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Background Video Audio") },
                supportingContent = { Text("Keep playing HTML5 video audio smoothly when screen turns off") },
                trailingContent = {
                    Switch(
                        checked = prefs.backgroundVideoAudioEnabled,
                        onCheckedChange = onBackgroundAudioChange
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("Strict Zero-PII Privacy")

            ListItem(
                headlineContent = { Text("Save Browsing History") },
                supportingContent = { Text("Incognito tabs never save history regardless of this switch") },
                trailingContent = {
                    Switch(
                        checked = prefs.saveHistoryEnabled,
                        onCheckedChange = onSaveHistoryChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Biometric / PIN Privacy Lock") },
                supportingContent = { Text("Locks Privacy Vault (Private Tabs, Bookmarks & .nomedia Downloads)") },
                trailingContent = {
                    Switch(
                        checked = prefs.privacyLockEnabled,
                        onCheckedChange = onPrivacyLockChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Block Screenshots in Private Tabs") },
                supportingContent = { Text("Enables Android FLAG_SECURE on Private Tabs & Privacy Vault") },
                trailingContent = {
                    Switch(
                        checked = prefs.blockScreenshotsInPrivateTabs,
                        onCheckedChange = onBlockScreenshotsChange
                    )
                }
            )

            ListItem(
                headlineContent = { Text("Auto-Clear on Exit") },
                supportingContent = { Text("Clears cache, cookies & session storage when closing NavAI") },
                trailingContent = {
                    Switch(
                        checked = prefs.autoClearOnExitEnabled,
                        onCheckedChange = onAutoClearOnExitChange
                    )
                }
            )

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = "Hard Privacy Guarantee: ${BrandConfig.APP_NAME} never stores your name, Aadhaar, PAN, phone number, address, or form answers on disk or any server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onClearAllBrowsingData,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear All History, Cache & Cookies", color = Color.White)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("Low-RAM Performance & Tab Hibernation")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text(
                    text = "Max Active WebViews in RAM (Hibernated now: $hibernatedTabsCount)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5, 6).forEach { limit ->
                        FilterChip(
                            selected = prefs.maxActiveWebViews == limit,
                            onClick = { onMaxActiveWebViewsChange(limit) },
                            label = { Text("$limit Tabs") }
                        )
                    }
                }
                Text(
                    text = "Older idle tabs hibernate cleanly (saving URL & scroll position). Active tab, AI MCP tab & Background Audio tabs are NEVER hibernated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("Free Direct-APK Updates (GitHub Releases)")

            ListItem(
                headlineContent = { Text("Auto-Check Updates (24h)") },
                supportingContent = { Text("Checks GitHub Releases silently max once per day — zero Play Store needed") },
                trailingContent = {
                    Switch(
                        checked = prefs.otaAutoCheckEnabled,
                        onCheckedChange = onOtaAutoCheckChange
                    )
                }
            )

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                Button(
                    onClick = onCheckForUpdatesNow,
                    enabled = !isCheckingForUpdate,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isCheckingForUpdate) "Checking GitHub Releases…" else "Check for Updates Now")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeading("About")

            ListItem(
                headlineContent = { Text("${BrandConfig.APP_NAME} v${BrandConfig.VERSION_NAME}") },
                supportingContent = { Text("Native Android System WebView (Chromium) · ${BrandConfig.MCP_ENGINE_STATUS}") }
            )
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
