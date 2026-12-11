package com.navai.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab

/**
 * Clean Quetta-inspired 3-card rounded 3-dot Menu styled in NavAI Cyan-Sky-Blue.
 * Strictly excludes Email Mask and Extensions per user preference.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    forceDarkEnabled: Boolean,
    pageZoomPercent: Int = 100,
    detectedMediaCount: Int = 0,
    onDismiss: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit = {},
    onToggleBookmark: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onToggleForceDark: (Boolean) -> Unit,
    onTranslateHindi: () -> Unit = {},
    onToggleReaderMode: () -> Unit = {},
    onPageZoomChange: (Int) -> Unit = {},
    onShareCurrentUrl: () -> Unit = {},
    onFindInPage: () -> Unit,
    onSaveOfflineMhtml: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenShieldAndMedia: () -> Unit = {},
    onOpenPrivacyVault: () -> Unit = {},
    onOpenFormRecipes: () -> Unit = {},
    onOpenPhotoResizer: () -> Unit = {},
    onSavePrivateBookmark: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val isWebPage = !UrlUtils.isHomeUrl(tab.url)
    val accentCyan = MaterialTheme.colorScheme.primary
    val cardColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp)
        ) {
            // CARD 1: 4 Quick Tiles (Bookmarks, History, Downloads, Photo Resizer) + Settings Row
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                    ) {
                        MenuQuickTile(
                            icon = Icons.Default.Bookmarks,
                            label = "Bookmarks",
                            tint = accentCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenBookmarks(); onDismiss() }
                        )
                        MenuQuickTile(
                            icon = Icons.Default.History,
                            label = "History",
                            tint = accentCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenHistory(); onDismiss() }
                        )
                        MenuQuickTile(
                            icon = Icons.Default.Download,
                            label = "Downloads",
                            tint = accentCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenDownloads(); onDismiss() }
                        )
                        MenuQuickTile(
                            icon = Icons.Default.PhotoSizeSelectLarge,
                            label = "Resizer",
                            tint = accentCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenPhotoResizer(); onDismiss() }
                        )
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    MenuCardRow(
                        icon = Icons.Default.Settings,
                        label = "Settings",
                        iconTint = accentCyan,
                        onClick = { onOpenSettings(); onDismiss() }
                    )
                }
            }

            // CARD 2: Current Site Header + Quetta-style Action List (in NavAI Cyan-Blue)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Site Header with Domain + Shield + Share
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accentCyan.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = accentCyan,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isWebPage) UrlUtils.extractDisplayHost(tab.url) else "Speed Dial",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onOpenShieldAndMedia(); onDismiss() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Shield & AdBlock",
                                tint = accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (isWebPage) {
                            IconButton(
                                onClick = { onShareCurrentUrl(); onDismiss() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share Page",
                                    tint = accentCyan,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

                    // Translate to Hindi
                    MenuCardRow(
                        icon = Icons.Default.Translate,
                        label = "Translate to Hindi",
                        iconTint = accentCyan,
                        enabled = isWebPage,
                        onClick = { onTranslateHindi(); onDismiss() }
                    )

                    // Show Reader
                    MenuCardRow(
                        icon = Icons.Default.ChromeReaderMode,
                        label = "Show Reader",
                        iconTint = accentCyan,
                        enabled = isWebPage,
                        onClick = { onToggleReaderMode(); onDismiss() }
                    )

                    // Detected Videos
                    MenuCardRow(
                        icon = Icons.Default.SmartDisplay,
                        label = "Detected Videos",
                        iconTint = accentCyan,
                        trailing = {
                            if (detectedMediaCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accentCyan.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "$detectedMediaCount found",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        onClick = { onOpenShieldAndMedia(); onDismiss() }
                    )

                    // Page Zoom (inline Quetta-style - / 100% / + stepper)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FormatSize,
                            contentDescription = null,
                            tint = accentCyan,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Page Zoom",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { onPageZoomChange((pageZoomPercent - 10).coerceAtLeast(50)) },
                                    enabled = isWebPage && pageZoomPercent > 50,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = "$pageZoomPercent%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentCyan,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = isWebPage) { onPageZoomChange(100) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                                IconButton(
                                    onClick = { onPageZoomChange((pageZoomPercent + 10).coerceAtMost(200)) },
                                    enabled = isWebPage && pageZoomPercent < 200,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Find on Page
                    MenuCardRow(
                        icon = Icons.Default.FindInPage,
                        label = "Find on Page",
                        iconTint = accentCyan,
                        enabled = isWebPage,
                        onClick = { onFindInPage(); onDismiss() }
                    )

                    // Request Desktop Site
                    MenuCardRow(
                        icon = Icons.Default.DesktopWindows,
                        label = if (tab.isDesktopMode) "Desktop Site (Active)" else "Request Desktop Site",
                        iconTint = accentCyan,
                        trailing = {
                            if (tab.isDesktopMode) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Enabled",
                                    tint = accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = { onToggleDesktopSite(); onDismiss() }
                    )

                    // Form Recipes (0 AI Tokens)
                    MenuCardRow(
                        icon = Icons.Default.Bolt,
                        label = "Form Recipes (0 AI Tokens)",
                        iconTint = accentCyan,
                        onClick = { onOpenFormRecipes(); onDismiss() }
                    )

                    // Offline Save / PDF / Private Bookmark compact row when viewing a web page
                    if (isWebPage) {
                        HorizontalDivider(color = dividerColor, thickness = 0.6.dp)
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            CompactUtilityButton(
                                icon = Icons.Default.SaveAlt,
                                label = "Save Offline",
                                tint = accentCyan,
                                onClick = { onSaveOfflineMhtml(); onDismiss() }
                            )
                            CompactUtilityButton(
                                icon = Icons.Default.PictureAsPdf,
                                label = "Print PDF",
                                tint = accentCyan,
                                onClick = { onExportPdf(); onDismiss() }
                            )
                            CompactUtilityButton(
                                icon = Icons.Default.Lock,
                                label = "Vault Save",
                                tint = accentCyan,
                                onClick = { onSavePrivateBookmark(); onDismiss() }
                            )
                        }
                    }
                }
            }

            // CARD 3: Bottom Compact Action Bar (Forward, Bookmark, Incognito, Vault, Reload)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = { onGoForward(); onDismiss() },
                        enabled = tab.canGoForward
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (tab.canGoForward) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }

                    IconButton(
                        onClick = { onToggleBookmark(); onDismiss() },
                        enabled = isWebPage
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove Bookmark" else "Add Bookmark",
                            tint = if (isBookmarked) accentCyan else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = { onNewIncognitoTab(); onDismiss() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = "New Incognito Tab",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = { onOpenPrivacyVault(); onDismiss() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Privacy Vault",
                            tint = accentCyan
                        )
                    }

                    IconButton(
                        onClick = { onReload(); onDismiss() },
                        enabled = isWebPage
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reload",
                            tint = if (isWebPage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MenuCardRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.42f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint.copy(alpha = alpha),
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
private fun CompactUtilityButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
