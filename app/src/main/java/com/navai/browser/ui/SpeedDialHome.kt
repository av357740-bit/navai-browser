package com.navai.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.SearchEngine
import com.navai.browser.data.SpeedDialEntity
import com.navai.browser.ui.theme.NavIncognitoAccent
import com.navai.browser.ui.theme.NavIncognitoBg

private data class PopularSiteSuggestion(
    val title: String,
    val url: String,
    val shortCode: String,
    val accentHex: Long
)

private val POPULAR_SITE_SUGGESTIONS = listOf(
    PopularSiteSuggestion("RTPS Bihar", "https://serviceonline.bihar.gov.in", "RT", 0xFF0F766E),
    PopularSiteSuggestion("SSC Portal", "https://ssc.gov.in", "SS", 0xFF1D4ED8),
    PopularSiteSuggestion("DigiLocker", "https://www.digilocker.gov.in", "DL", 0xFF4338CA),
    PopularSiteSuggestion("NSP Portal", "https://scholarships.gov.in", "NS", 0xFF047857),
    PopularSiteSuggestion("IRCTC", "https://www.irctc.co.in", "IR", 0xFFB45309),
    PopularSiteSuggestion("YouTube", "https://m.youtube.com", "YT", 0xFFDC2626),
    PopularSiteSuggestion("Wikipedia", "https://en.wikipedia.org", "WK", 0xFF334155),
    PopularSiteSuggestion("Sarvam AI", "https://www.sarvam.ai", "SA", 0xFF0284C7),
    PopularSiteSuggestion("ChatGPT", "https://chatgpt.com", "AI", 0xFF0F766E)
)

/**
 * 100% Offline-ready Quetta-style Start Page in NavAI Cyan-Sky-Blue.
 * Features left-corner Search Engine Switcher, Quick Feature Tiles, customizable 4-column Speed Dial,
 * full "Add to Start Page" sheet, and subtle Pravej Ahmad footer attribution.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SpeedDialHome(
    isIncognito: Boolean,
    searchEngine: SearchEngine,
    shortcuts: List<SpeedDialEntity>,
    onSearchEngineChange: (SearchEngine) -> Unit = {},
    onNavigate: (String) -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenFormRecipes: () -> Unit = {},
    onOpenPhotoResizer: () -> Unit = {},
    onOpenAiConnectors: () -> Unit = {},
    onAddShortcut: (title: String, url: String) -> Unit,
    onUpdateShortcut: (SpeedDialEntity) -> Unit,
    onDeleteShortcut: (SpeedDialEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember { mutableStateOf("") }
    var showEngineDropdown by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<SpeedDialEntity?>(null) }

    val bg = if (isIncognito) NavIncognitoBg else MaterialTheme.colorScheme.background
    val titleColor = if (isIncognito) Color(0xFFF3EEFF) else MaterialTheme.colorScheme.onBackground
    val subtitleColor = if (isIncognito) Color(0xFFC4B5FD) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentCyan = if (isIncognito) NavIncognitoAccent else MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Clean Brand Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isIncognito) Icons.Default.VisibilityOff else Icons.Default.Shield,
                contentDescription = null,
                tint = accentCyan,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isIncognito) "Incognito Tab" else BrandConfig.APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = if (isIncognito) {
                "No history, form data, or third-party cookies saved"
            } else {
                BrandConfig.APP_SLOGAN
            },
            style = MaterialTheme.typography.labelMedium,
            color = subtitleColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Direct Inline Search Box with Left-Corner Search Engine Switcher
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = {
                Box(modifier = Modifier.padding(start = 6.dp)) {
                    SearchEngineSelectorBadge(
                        searchEngine = searchEngine,
                        expanded = showEngineDropdown,
                        onExpandedChange = { showEngineDropdown = it },
                        onSelectEngine = { engine ->
                            showEngineDropdown = false
                            onSearchEngineChange(engine)
                        }
                    )
                }
            },
            placeholder = {
                Text("Search ${searchEngine.label} or type URL")
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = {
                    if (searchText.isNotBlank()) {
                        onNavigate(searchText)
                        searchText = ""
                    }
                }
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Quick Hub Strip (Favorites, History, Downloads, Recipes, Resizer) — zero Extensions/Booklist/Playlist
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            HomeFeaturePill(
                icon = Icons.Default.Favorite,
                label = "Favorites",
                tint = accentCyan,
                textColor = titleColor,
                onClick = onOpenFavorites
            )
            HomeFeaturePill(
                icon = Icons.Default.History,
                label = "History",
                tint = accentCyan,
                textColor = titleColor,
                onClick = onOpenHistory
            )
            HomeFeaturePill(
                icon = Icons.Default.Download,
                label = "Downloads",
                tint = accentCyan,
                textColor = titleColor,
                onClick = onOpenDownloads
            )
            HomeFeaturePill(
                icon = Icons.Default.Bolt,
                label = "Recipes",
                tint = accentCyan,
                textColor = titleColor,
                onClick = onOpenFormRecipes
            )
            HomeFeaturePill(
                icon = Icons.Default.PhotoSizeSelectLarge,
                label = "Resizer",
                tint = accentCyan,
                textColor = titleColor,
                onClick = onOpenPhotoResizer
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 4-Column Customizable Speed Dial Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(shortcuts, key = { it.id }) { item ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = { onNavigate(item.url) },
                            onLongClick = { editingItem = item }
                        )
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(item.accentHex))
                    ) {
                        Text(
                            text = item.shortCode.take(2).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = titleColor,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // + Add Tile -> opens full Quetta-style "Add to Start Page" sheet
            item(key = "add_speed_dial_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = { showAddSheet = true },
                            onLongClick = { showAddSheet = true }
                        )
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add to Start Page",
                                tint = accentCyan
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add",
                        color = subtitleColor,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }

        // Subtle Footer Attribution
        Text(
            text = "Powered by ${BrandConfig.DEVELOPER_NAME} · Long-press any shortcut to edit",
            style = MaterialTheme.typography.labelSmall,
            color = subtitleColor.copy(alpha = 0.72f),
            textAlign = TextAlign.Center
        )
    }

    if (showAddSheet) {
        AddToStartPageSheet(
            existingUrls = shortcuts.map { it.url.lowercase() }.toSet(),
            onAddCustomSite = { title, url ->
                showAddSheet = false
                onAddShortcut(title, url)
            },
            onOpenFeature = { feature ->
                showAddSheet = false
                when (feature) {
                    "favorites" -> onOpenFavorites()
                    "history" -> onOpenHistory()
                    "downloads" -> onOpenDownloads()
                    "recipes" -> onOpenFormRecipes()
                    "resizer" -> onOpenPhotoResizer()
                    "ai" -> onOpenAiConnectors()
                }
            },
            onDismiss = { showAddSheet = false }
        )
    }

    editingItem?.let { item ->
        SpeedDialEditDialog(
            titleHeading = "Edit Shortcut",
            initialTitle = item.title,
            initialUrl = item.url,
            onDismiss = { editingItem = null },
            onSave = { title, url ->
                editingItem = null
                onUpdateShortcut(
                    item.copy(
                        title = title,
                        url = url,
                        shortCode = title.take(2).uppercase()
                    )
                )
            },
            onDelete = {
                editingItem = null
                onDeleteShortcut(item)
            }
        )
    }
}

@Composable
private fun HomeFeaturePill(
    icon: ImageVector,
    label: String,
    tint: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToStartPageSheet(
    existingUrls: Set<String>,
    onAddCustomSite: (title: String, url: String) -> Unit,
    onOpenFeature: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var customTitle by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    val accentCyan = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Add to Start Page",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                label = { Text("Website Name") },
                placeholder = { Text("e.g. RTPS Bihar") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = customUrl,
                onValueChange = { customUrl = it },
                label = { Text("Website URL") },
                placeholder = { Text("https://serviceonline.bihar.gov.in") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val t = customTitle.trim()
                    val u = customUrl.trim()
                    if (u.isNotEmpty()) {
                        onAddCustomSite(t.ifBlank { u.removePrefix("https://").removePrefix("http://").substringBefore("/") }, u)
                    }
                },
                enabled = customUrl.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Website Shortcut")
            }

            HorizontalDivider()

            Text(
                text = "POPULAR WEBSITES",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = accentCyan
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                POPULAR_SITE_SUGGESTIONS.chunked(3).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { site ->
                            val alreadyAdded = site.url.lowercase() in existingUrls
                            Surface(
                                onClick = {
                                    if (!alreadyAdded) onAddCustomSite(site.title, site.url)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(site.accentHex))
                                    ) {
                                        Text(
                                            text = site.shortCode,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = site.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (alreadyAdded) "Pinned" else "+ Pin",
                                        fontSize = 10.sp,
                                        color = if (alreadyAdded) Color(0xFF10B981) else accentCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "FEATURE SHORTCUTS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = accentCyan
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FeatureShortcutCard(
                    icon = Icons.Default.AutoAwesome,
                    label = "AI Connectors",
                    accent = accentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenFeature("ai") }
                )
                FeatureShortcutCard(
                    icon = Icons.Default.Bolt,
                    label = "Form Recipes",
                    accent = accentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenFeature("recipes") }
                )
                FeatureShortcutCard(
                    icon = Icons.Default.PhotoSizeSelectLarge,
                    label = "Photo Resizer",
                    accent = accentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenFeature("resizer") }
                )
            }
        }
    }
}

@Composable
private fun FeatureShortcutCard(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpeedDialEditDialog(
    titleHeading: String,
    initialTitle: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleHeading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Website URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanUrl = url.trim()
                    if (cleanTitle.isNotEmpty() && cleanUrl.isNotEmpty()) {
                        onSave(cleanTitle, cleanUrl)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = Color(0xFFEF4444))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
