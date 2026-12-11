package com.navai.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    forceDarkEnabled: Boolean,
    onDismiss: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onToggleBookmark: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onToggleForceDark: (Boolean) -> Unit,
    onFindInPage: () -> Unit,
    onSaveOfflineMhtml: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenShieldAndMedia: () -> Unit = {},
    onOpenPluginsAndScripts: () -> Unit = {},
    onOpenPrivacyVault: () -> Unit = {},
    onOpenFormRecipes: () -> Unit = {},
    onOpenPhotoResizer: () -> Unit = {},
    onSavePrivateBookmark: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val isWebPage = !UrlUtils.isHomeUrl(tab.url)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            // Quick Action Row: Back, Forward, Bookmark
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                IconButton(onClick = { onGoBack(); onDismiss() }, enabled = tab.canGoBack || isWebPage) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                IconButton(onClick = { onGoForward(); onDismiss() }, enabled = tab.canGoForward) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                }
                IconButton(
                    onClick = { onToggleBookmark(); onDismiss() },
                    enabled = isWebPage
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = if (isBookmarked) "Remove Bookmark" else "Add Bookmark",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { onFindInPage(); onDismiss() },
                    enabled = isWebPage
                ) {
                    Icon(Icons.Default.FindInPage, contentDescription = "Find in Page")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            MenuActionRow(
                icon = Icons.Default.Add,
                label = "New Tab",
                onClick = { onNewTab(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.VisibilityOff,
                label = "New Incognito Tab",
                onClick = { onNewIncognitoTab(); onDismiss() }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Toggles
            ListItem(
                leadingContent = { Icon(Icons.Default.DesktopWindows, contentDescription = null) },
                headlineContent = { Text("Desktop Site") },
                trailingContent = {
                    Switch(
                        checked = tab.isDesktopMode,
                        onCheckedChange = {
                            onToggleDesktopSite()
                            onDismiss()
                        }
                    )
                }
            )
            ListItem(
                leadingContent = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                headlineContent = { Text("Force Dark Web Pages") },
                trailingContent = {
                    Switch(
                        checked = forceDarkEnabled,
                        onCheckedChange = { enabled ->
                            onToggleForceDark(enabled)
                        }
                    )
                }
            )

            if (isWebPage) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                MenuActionRow(
                    icon = Icons.Default.Lock,
                    label = "Save to Private Vault (Bookmark)",
                    onClick = { onSavePrivateBookmark(); onDismiss() }
                )
                MenuActionRow(
                    icon = Icons.Default.SaveAlt,
                    label = "Save Page Offline (MHTML)",
                    onClick = { onSaveOfflineMhtml(); onDismiss() }
                )
                MenuActionRow(
                    icon = Icons.Default.PictureAsPdf,
                    label = "Print / Export PDF",
                    onClick = { onExportPdf(); onDismiss() }
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            MenuActionRow(
                icon = Icons.Default.Shield,
                label = "Shield & Media Sniffer",
                onClick = { onOpenShieldAndMedia(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.Bolt,
                label = "Form Recipes (0 AI Tokens)",
                onClick = { onOpenFormRecipes(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.PhotoSizeSelectLarge,
                label = "Photo/Sign Resizer (Offline)",
                onClick = { onOpenPhotoResizer(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.Extension,
                label = "Plugins & Userscripts",
                onClick = { onOpenPluginsAndScripts(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.Lock,
                label = "Privacy Vault & Panic Clear",
                onClick = { onOpenPrivacyVault(); onDismiss() }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            MenuActionRow(
                icon = Icons.Default.Bookmarks,
                label = "Bookmarks",
                onClick = { onOpenBookmarks(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.History,
                label = "History",
                onClick = { onOpenHistory(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.Download,
                label = "Downloads & Saved Pages",
                onClick = { onOpenDownloads(); onDismiss() }
            )
            MenuActionRow(
                icon = Icons.Default.Settings,
                label = "Settings",
                onClick = { onOpenSettings(); onDismiss() }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 13.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
