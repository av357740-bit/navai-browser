package com.navai.browser.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navai.browser.core.BrowserPreferences
import com.navai.browser.data.BookmarkEntity
import com.navai.browser.data.DownloadEntity
import com.navai.browser.privacy.ClearDataSelection

/**
 * Quetta-Style Biometric Privacy Vault & Panic Cleaner.
 * STRICT PRIVACY BOUNDARY: Protects ONLY Private Bookmarks, Private Downloaded Media (.nomedia),
 * and Private Tab locks. NEVER stores personal identity, Aadhaar, PAN, or form profile data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyVaultScreen(
    prefs: BrowserPreferences,
    isVaultUnlocked: Boolean,
    privateBookmarks: List<BookmarkEntity>,
    privateMediaDownloads: List<DownloadEntity>,
    onRequestBiometricUnlock: () -> Unit,
    onTogglePrivacyLock: (Boolean) -> Unit,
    onToggleBlockScreenshots: (Boolean) -> Unit,
    onToggleAutoClearOnExit: (Boolean) -> Unit,
    onOpenBookmark: (String) -> Unit,
    onDeletePrivateBookmark: (BookmarkEntity) -> Unit,
    onOpenPrivateMedia: (DownloadEntity) -> Unit,
    onDeletePrivateMedia: (DownloadEntity) -> Unit,
    onRunPanicClear: (ClearDataSelection) -> Unit,
    onBack: () -> Unit
) {
    var clearHistory by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(true) }
    var clearCache by remember { mutableStateOf(true) }
    var clearWebStorage by remember { mutableStateOf(true) }
    var clearFormCache by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Vault & Cleaner") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Privacy Boundary Notice
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Zero-PII Vault: Locks only Private Tabs, Private Bookmarks, and Private Downloaded Media (hidden from Android Gallery via .nomedia). Never stores Aadhaar, PAN, or personal identity profiles.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // Protection Toggles
            ListItem(
                headlineContent = { Text("Biometric / PIN Privacy Lock") },
                supportingContent = { Text("Require Fingerprint, Face, or Device PIN for Privacy Vault & Private Tabs") },
                trailingContent = {
                    Switch(checked = prefs.privacyLockEnabled, onCheckedChange = onTogglePrivacyLock)
                }
            )
            ListItem(
                headlineContent = { Text("Block Screenshots in Private Tabs") },
                supportingContent = { Text("Applies Android FLAG_SECURE so Recents & screen capture stay black") },
                trailingContent = {
                    Switch(checked = prefs.blockScreenshotsInPrivateTabs, onCheckedChange = onToggleBlockScreenshots)
                }
            )
            ListItem(
                headlineContent = { Text("Auto-Clear on Exit") },
                supportingContent = { Text("Automatically clears cache, cookies & session traces when closing NavAI") },
                trailingContent = {
                    Switch(checked = prefs.autoClearOnExitEnabled, onCheckedChange = onToggleAutoClearOnExit)
                }
            )

            HorizontalDivider()

            // Vault Content Gate
            if (prefs.privacyLockEnabled && !isVaultUnlocked) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Private Bookmarks & Media Locked",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Authenticate with your device Biometric or PIN to view hidden bookmarks and .nomedia downloads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onRequestBiometricUnlock) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unlock Privacy Vault")
                        }
                    }
                }
            } else {
                Text(
                    text = "Private Bookmarks (${privateBookmarks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (privateBookmarks.isEmpty()) {
                    Text(
                        text = "No private bookmarks yet. Open Browser Menu → 'Save to Private Vault' on any page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    privateBookmarks.forEach { bm ->
                        ListItem(
                            headlineContent = { Text(bm.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(bm.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                Row {
                                    Button(onClick = { onOpenBookmark(bm.url) }) { Text("Open") }
                                    IconButton(onClick = { onDeletePrivateBookmark(bm) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Private Downloaded Media (.nomedia) (${privateMediaDownloads.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (privateMediaDownloads.isEmpty()) {
                    Text(
                        text = "No private videos saved yet. Use Shield & Media → 'Private Vault' on any detected video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    privateMediaDownloads.forEach { item ->
                        ListItem(
                            headlineContent = { Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("Hidden from Gallery · ${item.mimeType}") },
                            trailingContent = {
                                Row {
                                    Button(onClick = { onOpenPrivateMedia(item) }) { Text("Play") }
                                    IconButton(onClick = { onDeletePrivateMedia(item) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            // 1-Tap Selectable Panic Clear
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null, tint = Color(0xFFDC2626))
                Text(
                    text = "1-Tap Panic Cleaner",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            ClearCheckboxRow("Browsing History", clearHistory) { clearHistory = it }
            ClearCheckboxRow("Cookies & Site Logins", clearCookies) { clearCookies = it }
            ClearCheckboxRow("Cached Images & Files", clearCache) { clearCache = it }
            ClearCheckboxRow("Web LocalStorage & IndexedDB", clearWebStorage) { clearWebStorage = it }
            ClearCheckboxRow("Temporary WebView Form Cache", clearFormCache) { clearFormCache = it }

            Button(
                onClick = {
                    onRunPanicClear(
                        ClearDataSelection(
                            clearHistory = clearHistory,
                            clearCookies = clearCookies,
                            clearCache = clearCache,
                            clearWebStorage = clearWebStorage,
                            clearFormCache = clearFormCache
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear Selected Browsing Data Now", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ClearCheckboxRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
