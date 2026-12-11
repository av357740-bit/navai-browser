package com.navai.browser.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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

/**
 * Clean Quetta-inspired grouped rounded-card Settings screen styled in NavAI Cyan-Sky-Blue.
 * Excludes Sync Account and Extensions per user preference; preserves all privacy, media,
 * Sarkari form, RAM hibernation, and Free GitHub OTA settings in expandable clean cards.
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
    onShareApp: () -> Unit = {},
    onClearAllBrowsingData: () -> Unit,
    onBack: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDark) NavBarDark else NavBarLight
    val accentCyan = MaterialTheme.colorScheme.primary
    val cardBg = MaterialTheme.colorScheme.surface
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    var expandedSection by remember { mutableStateOf<String?>(null) }

    fun toggleSection(key: String) {
        expandedSection = if (expandedSection == key) null else key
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
                title = { Text("Settings", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            // Top Brand Identity Card (Replaces Quetta Sync Account)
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
                            text = "v${BrandConfig.VERSION_NAME} · Zero-PII · Universal AI MCP · Free Forever",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // SECTION 1: GENERAL
            SettingsGroupLabel("GENERAL")

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Search Engine
                    ExpandableSettingsRow(
                        icon = Icons.Default.Search,
                        title = "Search Engine",
                        subtitle = prefs.searchEngine.label,
                        accentColor = accentCyan,
                        expanded = expandedSection == "search",
                        onClick = { toggleSection("search") }
                    )
                    AnimatedVisibility(visible = expandedSection == "search") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 52.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            SearchEngine.entries.forEach { engine ->
                                FilterChip(
                                    selected = prefs.searchEngine == engine,
                                    onClick = { onSearchEngineChange(engine) },
                                    label = { Text(engine.label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Appearance
                    ExpandableSettingsRow(
                        icon = Icons.Default.Palette,
                        title = "Appearance",
                        subtitle = "${prefs.themeMode.label} · ${if (prefs.addressBarAtBottom) "Bottom Bar" else "Top Bar"}",
                        accentColor = accentCyan,
                        expanded = expandedSection == "appearance",
                        onClick = { toggleSection("appearance") }
                    )
                    AnimatedVisibility(visible = expandedSection == "appearance") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = prefs.themeMode == mode,
                                        onClick = { onThemeModeChange(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                            InlineToggleRow(
                                title = "Bottom Address Bar",
                                subtitle = "One-handed thumb bar (off moves bar to top)",
                                checked = prefs.addressBarAtBottom,
                                onCheckedChange = onAddressBarPositionChange
                            )
                            InlineToggleRow(
                                title = "Force Dark Web Pages",
                                subtitle = "Darkens bright white websites",
                                checked = prefs.forceDarkWebPages,
                                onCheckedChange = onForceDarkChange
                            )
                            InlineToggleRow(
                                title = "Pull-to-Refresh",
                                subtitle = "Turn off while filling long forms",
                                checked = prefs.pullToRefreshEnabled,
                                onCheckedChange = onPullToRefreshChange
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Video Options
                    ExpandableSettingsRow(
                        icon = Icons.Default.SmartDisplay,
                        title = "Video Options",
                        subtitle = if (prefs.backgroundVideoAudioEnabled) "Background Audio ON" else "Background Audio OFF",
                        accentColor = accentCyan,
                        expanded = expandedSection == "video",
                        onClick = { toggleSection("video") }
                    )
                    AnimatedVisibility(visible = expandedSection == "video") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Background Video Audio",
                                subtitle = "Keep HTML5 video audio playing when screen is off",
                                checked = prefs.backgroundVideoAudioEnabled,
                                onCheckedChange = onBackgroundAudioChange
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Download Settings
                    ExpandableSettingsRow(
                        icon = Icons.Default.Download,
                        title = "Download Settings",
                        subtitle = "Saved to Downloads/NavAI",
                        accentColor = accentCyan,
                        expanded = expandedSection == "downloads",
                        onClick = { toggleSection("downloads") }
                    )
                    AnimatedVisibility(visible = expandedSection == "downloads") {
                        Text(
                            text = "All downloads, PDFs, offline MHTML pages, and resized Sarkari photos are saved locally in Downloads/NavAI. Private downloads are hidden from Gallery (.nomedia).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 14.dp)
                        )
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Accessibility & RAM Hibernation
                    ExpandableSettingsRow(
                        icon = Icons.Default.AccessibilityNew,
                        title = "Accessibility & Performance",
                        subtitle = "Max ${prefs.maxActiveWebViews} active tabs · Hibernated: $hibernatedTabsCount",
                        accentColor = accentCyan,
                        expanded = expandedSection == "accessibility",
                        onClick = { toggleSection("accessibility") }
                    )
                    AnimatedVisibility(visible = expandedSection == "accessibility") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Default Desktop Mode",
                                subtitle = "Open new tabs with Desktop Chrome view",
                                checked = prefs.defaultDesktopMode,
                                onCheckedChange = onDefaultDesktopChange
                            )
                            Text(
                                text = "Active WebViews in RAM (Low-RAM Protection)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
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
            }

            // SECTION 2: PRIVACY & SECURITY
            SettingsGroupLabel("PRIVACY & SECURITY")

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Privacy Guard (AdBlock)
                    ExpandableSettingsRow(
                        icon = Icons.Default.Shield,
                        title = "Privacy Guard",
                        subtitle = if (prefs.adBlockEnabled) "Offline AdBlock ON (.gov.in safe)" else "AdBlock Paused",
                        accentColor = accentCyan,
                        expanded = expandedSection == "guard",
                        onClick = { toggleSection("guard") }
                    )
                    AnimatedVisibility(visible = expandedSection == "guard") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Offline Ad & Tracker Shield",
                                subtitle = "O(1) host blocking (auto-whitelists .gov.in / .nic.in)",
                                checked = prefs.adBlockEnabled,
                                onCheckedChange = onAdBlockChange
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Lock Access
                    ExpandableSettingsRow(
                        icon = Icons.Default.Lock,
                        title = "Lock Access",
                        subtitle = if (prefs.privacyLockEnabled) "Biometric / PIN Vault ON" else "Unlocked",
                        accentColor = accentCyan,
                        expanded = expandedSection == "lock",
                        onClick = { toggleSection("lock") }
                    )
                    AnimatedVisibility(visible = expandedSection == "lock") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Biometric / PIN Privacy Lock",
                                subtitle = "Locks Private Tabs, Vault Bookmarks & Downloads",
                                checked = prefs.privacyLockEnabled,
                                onCheckedChange = onPrivacyLockChange
                            )
                            InlineToggleRow(
                                title = "Block Screenshots in Private Tabs",
                                subtitle = "Enables Android FLAG_SECURE on Private Tabs",
                                checked = prefs.blockScreenshotsInPrivateTabs,
                                onCheckedChange = onBlockScreenshotsChange
                            )
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Manage Data
                    ExpandableSettingsRow(
                        icon = Icons.Default.CleaningServices,
                        title = "Manage Data",
                        subtitle = "History, Cache, Cookies & Zero-PII",
                        accentColor = accentCyan,
                        expanded = expandedSection == "data",
                        onClick = { toggleSection("data") }
                    )
                    AnimatedVisibility(visible = expandedSection == "data") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Save Browsing History",
                                subtitle = "Incognito tabs never save history",
                                checked = prefs.saveHistoryEnabled,
                                onCheckedChange = onSaveHistoryChange
                            )
                            InlineToggleRow(
                                title = "Auto-Clear on Exit",
                                subtitle = "Clears cache & cookies when closing NavAI",
                                checked = prefs.autoClearOnExitEnabled,
                                onCheckedChange = onAutoClearOnExitChange
                            )
                            Text(
                                text = "Zero-PII Guarantee: ${BrandConfig.APP_NAME} never stores your Aadhaar, PAN, name, phone, or form answers on disk or any server.",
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
            }

            // SECTION 3: ABOUT & FREE UPDATES
            SettingsGroupLabel("ABOUT")

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Free GitHub OTA Update
                    ExpandableSettingsRow(
                        icon = Icons.Default.SystemUpdate,
                        title = "App Updates (Free GitHub OTA)",
                        subtitle = if (isCheckingForUpdate) "Checking…" else "v${BrandConfig.VERSION_NAME}",
                        accentColor = accentCyan,
                        expanded = expandedSection == "updates",
                        onClick = { toggleSection("updates") }
                    )
                    AnimatedVisibility(visible = expandedSection == "updates") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                        ) {
                            InlineToggleRow(
                                title = "Auto-Check Updates (24h)",
                                subtitle = "Checks GitHub Releases max once per day",
                                checked = prefs.otaAutoCheckEnabled,
                                onCheckedChange = onOtaAutoCheckChange
                            )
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

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Share App
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onShareApp)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Share NavAI Browser",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // About NavAI Browser
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "About ${BrandConfig.APP_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "v${BrandConfig.VERSION_NAME} · Native Chromium WebView · ${BrandConfig.MCP_ENGINE_STATUS}",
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
private fun ExpandableSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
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
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
