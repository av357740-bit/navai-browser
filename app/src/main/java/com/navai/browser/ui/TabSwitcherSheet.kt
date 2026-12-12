package com.navai.browser.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab
import com.navai.browser.engine.ClosedTabRecord
import com.navai.browser.engine.TabsState
import com.navai.browser.ui.theme.NavIncognitoAccent
import com.navai.browser.ui.theme.NavIncognitoBg

/**
 * Full Quetta-style Tab Switcher styled in NavAI Cyan-Sky-Blue.
 * Supports:
 * - Inline Search Tabs
 * - 3-Pill Switch: Normal [N] | Incognito | Tab Groups
 * - 3-Dot Overflow Menu: Recent Tabs, Select tabs, New tab, New Incognito tab, New tab group, Close all tabs, Delete browsing data
 * - Grid / List View toggle
 * - Broom Quick Delete Browsing Data dialog (15 min / 1 hr / 24 hrs / All time)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    tabsState: TabsState,
    recentClosedTabs: List<ClosedTabRecord> = emptyList(),
    defaultGridView: Boolean = true,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (incognito: Boolean) -> Unit,
    onCloseAll: (incognitoOnly: Boolean) -> Unit,
    onAssignTabsToGroup: (Set<String>, String?) -> Unit = { _, _ -> },
    onReopenRecentTab: (ClosedTabRecord) -> Unit = {},
    onQuickDeleteBrowsingData: (rangeMinutes: Long?) -> Unit = {},
    onToggleGridView: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accentCyan = MaterialTheme.colorScheme.primary

    var selectedSection by remember {
        mutableIntStateOf(if (tabsState.activeTab?.isIncognito == true) 1 else 0)
    }
    var isGridView by remember(defaultGridView) { mutableStateOf(defaultGridView) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedTabIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showCloseAllConfirm by remember { mutableStateOf(false) }
    var showRecentTabsDialog by remember { mutableStateOf(false) }
    var showGroupNameDialog by remember { mutableStateOf(false) }
    var showQuickDeleteDialog by remember { mutableStateOf(false) }

    val rawTabs = when (selectedSection) {
        0 -> tabsState.normalTabs
        1 -> tabsState.incognitoTabs
        else -> tabsState.normalTabs.filter { !it.groupName.isNullOrBlank() }
    }

    val displayedTabs = remember(rawTabs, searchQuery) {
        if (searchQuery.isBlank()) rawTabs
        else {
            val q = searchQuery.trim().lowercase()
            rawTabs.filter {
                it.title.lowercase().contains(q) || it.url.lowercase().contains(q) ||
                    (it.groupName?.lowercase()?.contains(q) == true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
        ) {
            // Top Bar: Search Icon | 3-Pill Switch | Grid/List + 3-Dot Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = ""
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Search tabs", tint = accentCyan)
                }

                // 3-Pill Switcher (Normal | Incognito | Groups)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TabModePill(
                            label = "Normal (${tabsState.normalTabs.size})",
                            selected = selectedSection == 0,
                            accent = accentCyan,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedSection = 0; isSelectionMode = false }
                        )
                        TabModePill(
                            label = "Private (${tabsState.incognitoTabs.size})",
                            selected = selectedSection == 1,
                            accent = NavIncognitoAccent,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedSection = 1; isSelectionMode = false }
                        )
                        TabModePill(
                            label = "Groups",
                            selected = selectedSection == 2,
                            accent = accentCyan,
                            modifier = Modifier.weight(0.78f),
                            onClick = { selectedSection = 2; isSelectionMode = false }
                        )
                    }
                }

                IconButton(
                    onClick = {
                        isGridView = !isGridView
                        onToggleGridView(isGridView)
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle view",
                        tint = accentCyan
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Tab options")
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Recent Tabs (${recentClosedTabs.size})") },
                            onClick = { showOverflowMenu = false; showRecentTabsDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isSelectionMode) "Cancel selection" else "Select tabs") },
                            onClick = {
                                showOverflowMenu = false
                                isSelectionMode = !isSelectionMode
                                selectedTabIds = emptySet()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("New tab") },
                            onClick = { showOverflowMenu = false; onNewTab(false); onDismiss() }
                        )
                        DropdownMenuItem(
                            text = { Text("New Incognito tab") },
                            onClick = { showOverflowMenu = false; onNewTab(true); onDismiss() }
                        )
                        DropdownMenuItem(
                            text = { Text("New tab group") },
                            onClick = {
                                showOverflowMenu = false
                                if (selectedTabIds.isEmpty()) {
                                    tabsState.activeTab?.takeIf { !it.isIncognito }?.id?.let {
                                        selectedTabIds = setOf(it)
                                    }
                                }
                                showGroupNameDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Close all tabs", color = Color(0xFFEF4444)) },
                            onClick = { showOverflowMenu = false; showCloseAllConfirm = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete browsing data") },
                            onClick = { showOverflowMenu = false; showQuickDeleteDialog = true }
                        )
                    }
                }
            }

            if (showSearchBar) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search open tabs…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isSelectionMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${selectedTabIds.size} selected",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accentCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = selectedTabIds.isNotEmpty() && selectedSection != 1,
                        onClick = { showGroupNameDialog = true }
                    ) {
                        Text("Group")
                    }
                    TextButton(
                        enabled = selectedTabIds.isNotEmpty(),
                        onClick = {
                            val toClose = selectedTabIds.toList()
                            selectedTabIds = emptySet()
                            isSelectionMode = false
                            toClose.forEach { onCloseTab(it) }
                        }
                    ) {
                        Text("Close", color = Color(0xFFEF4444))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (displayedTabs.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp)
                ) {
                    Icon(
                        imageVector = when (selectedSection) {
                            1 -> Icons.Default.VisibilityOff
                            2 -> Icons.Default.Folder
                            else -> Icons.Default.Public
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (selectedSection) {
                            1 -> "No incognito tabs open"
                            2 -> "No tab groups yet — use 3-dot menu -> New tab group"
                            else -> "No matching tabs"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else if (isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                ) {
                    items(displayedTabs, key = { it.id }) { tab ->
                        TabCardItem(
                            tab = tab,
                            isActive = tab.id == tabsState.activeTabId,
                            isSelectionMode = isSelectionMode,
                            isSelected = tab.id in selectedTabIds,
                            onSelect = {
                                if (isSelectionMode) {
                                    selectedTabIds = if (tab.id in selectedTabIds) selectedTabIds - tab.id else selectedTabIds + tab.id
                                } else {
                                    onSelectTab(tab.id)
                                    onDismiss()
                                }
                            },
                            onClose = { onCloseTab(tab.id) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                ) {
                    items(displayedTabs, key = { it.id }) { tab ->
                        TabCardItem(
                            tab = tab,
                            isActive = tab.id == tabsState.activeTabId,
                            isSelectionMode = isSelectionMode,
                            isSelected = tab.id in selectedTabIds,
                            onSelect = {
                                if (isSelectionMode) {
                                    selectedTabIds = if (tab.id in selectedTabIds) selectedTabIds - tab.id else selectedTabIds + tab.id
                                } else {
                                    onSelectTab(tab.id)
                                    onDismiss()
                                }
                            },
                            onClose = { onCloseTab(tab.id) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quetta Bottom Action Bar: Broom (Quick Delete) | Cyan + New Tab | Done
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = { showQuickDeleteDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = "Delete browsing data",
                        tint = accentCyan
                    )
                }

                Button(
                    onClick = {
                        onNewTab(selectedSection == 1)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (selectedSection == 1) "New Private Tab" else "New Tab")
                }

                TextButton(onClick = onDismiss) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showCloseAllConfirm) {
        AlertDialog(
            onDismissRequest = { showCloseAllConfirm = false },
            title = {
                Text(if (selectedSection == 1) "Close all Incognito tabs?" else "Close all tabs?")
            },
            text = {
                Text(
                    if (selectedSection == 1) {
                        "This closes every incognito tab and wipes incognito session data."
                    } else {
                        "This closes all open tabs and returns to Speed Dial."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCloseAllConfirm = false
                        onCloseAll(selectedSection == 1)
                        onDismiss()
                    }
                ) {
                    Text("Close All", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseAllConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showRecentTabsDialog) {
        AlertDialog(
            onDismissRequest = { showRecentTabsDialog = false },
            title = { Text("Recent Closed Tabs") },
            text = {
                if (recentClosedTabs.isEmpty()) {
                    Text("No recently closed tabs in this session.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentClosedTabs.take(6).forEach { rec ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        showRecentTabsDialog = false
                                        onReopenRecentTab(rec)
                                        onDismiss()
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                            ) {
                                SiteFavicon(
                                    url = rec.url,
                                    label = rec.title,
                                    size = 24.dp,
                                    cornerRadius = 7.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text(UrlUtils.extractDisplayHost(rec.url), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecentTabsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showGroupNameDialog) {
        var groupLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showGroupNameDialog = false },
            title = { Text("Create Tab Group") },
            text = {
                OutlinedTextField(
                    value = groupLabel,
                    onValueChange = { groupLabel = it },
                    label = { Text("Group name") },
                    placeholder = { Text("e.g. Govt Forms, Study") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = groupLabel.trim()
                        if (name.isNotEmpty() && selectedTabIds.isNotEmpty()) {
                            onAssignTabsToGroup(selectedTabIds, name)
                            selectedSection = 2
                            isSelectionMode = false
                            selectedTabIds = emptySet()
                        }
                        showGroupNameDialog = false
                    }
                ) { Text("Save Group") }
            },
            dismissButton = {
                TextButton(onClick = { showGroupNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showQuickDeleteDialog) {
        var selectedOption by remember { mutableIntStateOf(0) }
        val options = listOf(
            "Last 15 minutes" to 15L,
            "Last hour" to 60L,
            "Last 24 hours" to 1440L,
            "All time" to null
        )
        AlertDialog(
            onDismissRequest = { showQuickDeleteDialog = false },
            title = { Text("Delete Browsing Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Deletes history, cache, and cookies for the selected time range.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    options.forEachIndexed { idx, (label, _) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedOption = idx }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(selected = selectedOption == idx, onClick = { selectedOption = idx })
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minutes = options[selectedOption].second
                        showQuickDeleteDialog = false
                        onQuickDeleteBrowsingData(minutes)
                    }
                ) {
                    Text("Delete", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TabModePill(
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
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TabCardItem(
    tab: BrowserTab,
    isActive: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isActive && tab.isIncognito -> NavIncognitoAccent
        isActive -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.38f)
    }
    val cardColor = if (tab.isIncognito) NavIncognitoBg else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (tab.isIncognito) Color(0xFFF3EEFF) else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = cardColor,
        border = BorderStroke(if (isActive || isSelected) 2.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                } else if (tab.isIncognito || UrlUtils.isHomeUrl(tab.url)) {
                    Icon(
                        imageVector = if (tab.isIncognito) Icons.Default.VisibilityOff else Icons.Default.Public,
                        contentDescription = null,
                        tint = if (tab.isIncognito) NavIncognitoAccent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    SiteFavicon(
                        url = tab.url,
                        label = tab.title,
                        size = 20.dp,
                        cornerRadius = 6.dp
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tab.title.ifBlank { "New Tab" },
                    color = textColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!isSelectionMode) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close tab",
                            tint = textColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (!tab.groupName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = tab.groupName,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = UrlUtils.extractDisplayHost(tab.url),
                color = textColor.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
