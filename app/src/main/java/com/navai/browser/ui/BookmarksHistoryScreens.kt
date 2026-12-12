package com.navai.browser.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.UrlUtils
import com.navai.browser.data.BookmarkEntity
import com.navai.browser.data.DownloadEntity
import com.navai.browser.data.HistoryEntity
import com.navai.browser.data.SavedPageEntity
import com.navai.browser.ui.theme.NavBarDark
import com.navai.browser.ui.theme.NavBarLight
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Quetta-style Unified Library Hub (Favorites | History | Downloads) in NavAI Cyan-Sky-Blue.
 * Excludes Booklist & Playlist per user preference.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryHubScreen(
    initialTab: Int,
    bookmarks: List<BookmarkEntity>,
    historyItems: List<HistoryEntity>,
    downloads: List<DownloadEntity>,
    savedPages: List<SavedPageEntity>,
    onOpenUrl: (String) -> Unit,
    onUpdateBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDeleteHistoryItem: (HistoryEntity) -> Unit,
    onClearAllBrowsingData: () -> Unit,
    onOpenDownload: (DownloadEntity) -> Unit,
    onShareDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onOpenSavedPage: (SavedPageEntity) -> Unit,
    onDeleteSavedPage: (SavedPageEntity) -> Unit,
    onImportBookmarks: (List<Pair<String, String>>) -> Unit = {},
    onBack: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headerBg = if (isDark) NavBarDark else NavBarLight
    val accentCyan = MaterialTheme.colorScheme.primary
    val clipboard = LocalClipboardManager.current

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonDraft by remember { mutableStateOf("") }
    var exportNotice by remember { mutableStateOf<String?>(null) }
    var collapsedHistoryGroups by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredBookmarks = remember(bookmarks, searchQuery) {
        if (searchQuery.isBlank()) bookmarks
        else {
            val q = searchQuery.trim().lowercase()
            bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        }
    }

    val filteredHistory = remember(historyItems, searchQuery) {
        if (searchQuery.isBlank()) historyItems
        else {
            val q = searchQuery.trim().lowercase()
            historyItems.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
        }
    }
    val groupedHistory = remember(filteredHistory) { groupHistoryByDay(filteredHistory) }

    val filteredDownloads = remember(downloads, searchQuery) {
        if (searchQuery.isBlank()) downloads
        else {
            val q = searchQuery.trim().lowercase()
            downloads.filter { it.fileName.lowercase().contains(q) || it.sourceUrl.lowercase().contains(q) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = headerBg,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        text = when (activeTab) {
                            0 -> "Favorites"
                            1 -> "History"
                            else -> "Downloads"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activeTab == 0) {
                        IconButton(
                            onClick = {
                                importJsonDraft = clipboard.getText()?.text.orEmpty()
                                showImportDialog = true
                            }
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Import favorites JSON", tint = accentCyan)
                        }
                        if (bookmarks.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val arr = JSONArray()
                                    bookmarks.forEach { bm ->
                                        arr.put(JSONObject().put("title", bm.title).put("url", bm.url))
                                    }
                                    clipboard.setText(AnnotatedString(arr.toString(2)))
                                    exportNotice = "Exported ${bookmarks.size} favorites as JSON to clipboard"
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Export favorites JSON", tint = accentCyan)
                            }
                        }
                    }
                    if (activeTab == 1 && historyItems.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear browsing history", tint = accentCyan)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Top 3-Pill Switcher (Favorites | History | Downloads)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LibraryPill("Favorites (${bookmarks.size})", activeTab == 0, accentCyan, Modifier.weight(1f)) {
                        activeTab = 0; searchQuery = ""
                    }
                    LibraryPill("History", activeTab == 1, accentCyan, Modifier.weight(1f)) {
                        activeTab = 1; searchQuery = ""
                    }
                    LibraryPill("Downloads", activeTab == 2, accentCyan, Modifier.weight(1f)) {
                        activeTab = 2; searchQuery = ""
                    }
                }
            }

            // Unified Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accentCyan) },
                placeholder = {
                    Text(
                        when (activeTab) {
                            0 -> "Search favorites…"
                            1 -> "Search history…"
                            else -> "Search downloads…"
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )

            if (!exportNotice.isNullOrBlank() && activeTab == 0) {
                Text(
                    text = exportNotice!!,
                    fontSize = 12.sp,
                    color = Color(0xFF10B981),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                )
            }

            when (activeTab) {
                0 -> {
                    if (filteredBookmarks.isEmpty()) {
                        EmptyHubPlaceholder("No favorites saved yet")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filteredBookmarks, key = { it.id }) { item ->
                                ListItem(
                                    leadingContent = {
                                        SiteFavicon(
                                            url = item.url,
                                            label = item.title,
                                            size = 36.dp,
                                            cornerRadius = 10.dp
                                        )
                                    },
                                    headlineContent = {
                                        Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    supportingContent = {
                                        Text(UrlUtils.extractDisplayHost(item.url), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    trailingContent = {
                                        Row {
                                            IconButton(onClick = { editingBookmark = item }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit")
                                            }
                                            IconButton(onClick = { onDeleteBookmark(item) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                                            }
                                        }
                                    },
                                    modifier = Modifier.clickable { onOpenUrl(item.url) }
                                )
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                    }
                }

                1 -> {
                    if (filteredHistory.isEmpty()) {
                        EmptyHubPlaceholder(if (searchQuery.isBlank()) "No browsing history" else "No matching history")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            groupedHistory.forEach { (sectionTitle, itemsInGroup) ->
                                val isCollapsed = sectionTitle in collapsedHistoryGroups
                                item(key = "header_$sectionTitle") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                collapsedHistoryGroups = if (isCollapsed) {
                                                    collapsedHistoryGroups - sectionTitle
                                                } else {
                                                    collapsedHistoryGroups + sectionTitle
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = "$sectionTitle (${itemsInGroup.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = accentCyan,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                            contentDescription = null,
                                            tint = accentCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (!isCollapsed) {
                                    items(itemsInGroup, key = { it.id }) { entry ->
                                        ListItem(
                                            leadingContent = {
                                                SiteFavicon(
                                                    url = entry.url,
                                                    label = entry.title,
                                                    size = 36.dp,
                                                    cornerRadius = 10.dp
                                                )
                                            },
                                            headlineContent = {
                                                Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            },
                                            supportingContent = {
                                                Text(UrlUtils.extractDisplayHost(entry.url), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            },
                                            trailingContent = {
                                                IconButton(onClick = { onDeleteHistoryItem(entry) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                                                }
                                            },
                                            modifier = Modifier.clickable { onOpenUrl(entry.url) }
                                        )
                                        HorizontalDivider(thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (filteredDownloads.isEmpty() && savedPages.isEmpty()) {
                        EmptyHubPlaceholder("No downloaded files or saved offline pages yet")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            if (filteredDownloads.isNotEmpty()) {
                                item(key = "dl_header") {
                                    Text(
                                        text = "Downloads (${filteredDownloads.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCyan,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                                items(filteredDownloads, key = { "dl_${it.id}" }) { item ->
                                    ListItem(
                                        leadingContent = {
                                            Icon(Icons.Default.Download, contentDescription = null, tint = accentCyan)
                                        },
                                        headlineContent = {
                                            Text(item.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        supportingContent = {
                                            Text("${item.status} · ${UrlUtils.extractDisplayHost(item.sourceUrl)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        trailingContent = {
                                            Row {
                                                IconButton(onClick = { onShareDownload(item) }) {
                                                    Icon(Icons.Default.Share, contentDescription = "Share")
                                                }
                                                IconButton(onClick = { onDeleteDownload(item) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                                                }
                                            }
                                        },
                                        modifier = Modifier.clickable { onOpenDownload(item) }
                                    )
                                    HorizontalDivider(thickness = 0.5.dp)
                                }
                            }
                            if (savedPages.isNotEmpty()) {
                                item(key = "saved_header") {
                                    Text(
                                        text = "Saved Offline Pages (${savedPages.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accentCyan,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                                items(savedPages, key = { "sp_${it.id}" }) { page ->
                                    ListItem(
                                        leadingContent = {
                                            Icon(Icons.Default.OfflinePin, contentDescription = null, tint = accentCyan)
                                        },
                                        headlineContent = {
                                            Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        supportingContent = {
                                            Text("Offline MHTML · ${UrlUtils.extractDisplayHost(page.sourceUrl)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        trailingContent = {
                                            IconButton(onClick = { onDeleteSavedPage(page) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                                            }
                                        },
                                        modifier = Modifier.clickable { onOpenSavedPage(page) }
                                    )
                                    HorizontalDivider(thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingBookmark?.let { bm ->
        var title by remember(bm.id) { mutableStateOf(bm.title) }
        var url by remember(bm.id) { mutableStateOf(bm.url) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            title = { Text("Edit Favorite") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank() && url.isNotBlank()) {
                            onUpdateBookmark(bm.copy(title = title.trim(), url = url.trim()))
                            editingBookmark = null
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) { Text("Cancel") }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Favorites (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste exported JSON array of {\"title\", \"url\"} objects:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importJsonDraft,
                        onValueChange = { importJsonDraft = it },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("[{\"title\":\"RTPS Bihar\",\"url\":\"https://serviceonline.bihar.gov.in\"}]") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = runCatching {
                            val arr = JSONArray(importJsonDraft.trim())
                            val list = mutableListOf<Pair<String, String>>()
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                val title = obj.optString("title", "").trim()
                                val url = obj.optString("url", "").trim()
                                if (url.startsWith("http://") || url.startsWith("https://")) {
                                    list.add((title.ifBlank { UrlUtils.extractDisplayHost(url) }) to url)
                                }
                            }
                            list
                        }.getOrDefault(emptyList())
                        if (parsed.isNotEmpty()) {
                            onImportBookmarks(parsed)
                            exportNotice = "Imported ${parsed.size} favorites successfully"
                        } else {
                            exportNotice = "Invalid JSON format — expected [{\"title\",\"url\"}]"
                        }
                        showImportDialog = false
                    }
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear browsing data?") },
            text = { Text("This deletes all browsing history, WebView cache, and cookies.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllBrowsingData()
                    }
                ) { Text("Clear All", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LibraryPill(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) accent else Color.Transparent,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyHubPlaceholder(message: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Text(text = message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onUpdateBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onBack: () -> Unit
) {
    LibraryHubScreen(
        initialTab = 0,
        bookmarks = bookmarks,
        historyItems = emptyList(),
        downloads = emptyList(),
        savedPages = emptyList(),
        onOpenUrl = onOpenUrl,
        onUpdateBookmark = onUpdateBookmark,
        onDeleteBookmark = onDeleteBookmark,
        onDeleteHistoryItem = {},
        onClearAllBrowsingData = {},
        onOpenDownload = {},
        onShareDownload = {},
        onDeleteDownload = {},
        onOpenSavedPage = {},
        onDeleteSavedPage = {},
        onBack = onBack
    )
}

@Composable
fun HistoryScreen(
    historyItems: List<HistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (HistoryEntity) -> Unit,
    onClearAllBrowsingData: () -> Unit,
    onBack: () -> Unit
) {
    LibraryHubScreen(
        initialTab = 1,
        bookmarks = emptyList(),
        historyItems = historyItems,
        downloads = emptyList(),
        savedPages = emptyList(),
        onOpenUrl = onOpenUrl,
        onUpdateBookmark = {},
        onDeleteBookmark = {},
        onDeleteHistoryItem = onDeleteItem,
        onClearAllBrowsingData = onClearAllBrowsingData,
        onOpenDownload = {},
        onShareDownload = {},
        onDeleteDownload = {},
        onOpenSavedPage = {},
        onDeleteSavedPage = {},
        onBack = onBack
    )
}

private fun groupHistoryByDay(items: List<HistoryEntity>): List<Pair<String, List<HistoryEntity>>> {
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 24L * 60L * 60L * 1000L

    val today = mutableListOf<HistoryEntity>()
    val yesterday = mutableListOf<HistoryEntity>()
    val older = mutableListOf<HistoryEntity>()

    items.forEach { item ->
        when {
            item.visitedAt >= startOfToday -> today.add(item)
            item.visitedAt >= startOfYesterday -> yesterday.add(item)
            else -> older.add(item)
        }
    }

    return buildList {
        if (today.isNotEmpty()) add("Today" to today)
        if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
        if (older.isNotEmpty()) add("Older" to older)
    }
}
