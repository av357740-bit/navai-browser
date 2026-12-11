package com.navai.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

/**
 * 100% Offline-ready Speed Dial Homepage with customizable 4-column shortcuts.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialHome(
    isIncognito: Boolean,
    searchEngine: SearchEngine,
    shortcuts: List<SpeedDialEntity>,
    onNavigate: (String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onUpdateShortcut: (SpeedDialEntity) -> Unit,
    onDeleteShortcut: (SpeedDialEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<SpeedDialEntity?>(null) }

    val bg = if (isIncognito) NavIncognitoBg else MaterialTheme.colorScheme.background
    val titleColor = if (isIncognito) Color(0xFFF3EEFF) else MaterialTheme.colorScheme.onBackground
    val subtitleColor = if (isIncognito) Color(0xFFC4B5FD) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Clean Brand Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isIncognito) Icons.Default.VisibilityOff else Icons.Default.Shield,
                contentDescription = null,
                tint = if (isIncognito) NavIncognitoAccent else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isIncognito) "Incognito Tab" else BrandConfig.APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = titleColor
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isIncognito) {
                "No history, form data, or third-party cookies saved"
            } else {
                "Zero personal data stored · Search via ${searchEngine.label}"
            },
            style = MaterialTheme.typography.labelMedium,
            color = subtitleColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Ergonomic Search / URL Input
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search")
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

        Spacer(modifier = Modifier.height(24.dp))

        // 4-Column Customizable Speed Dial Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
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
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(item.accentHex))
                    ) {
                        Text(
                            text = item.shortCode.take(2).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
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

            // Add Shortcut Tile
            item(key = "add_speed_dial_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = { showAddDialog = true },
                            onLongClick = { showAddDialog = true }
                        )
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add shortcut",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add Site",
                        color = subtitleColor,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = "Long-press any shortcut to edit or remove",
            style = MaterialTheme.typography.labelSmall,
            color = subtitleColor.copy(alpha = 0.75f)
        )
    }

    if (showAddDialog) {
        SpeedDialEditDialog(
            titleHeading = "Add Speed Dial Shortcut",
            initialTitle = "",
            initialUrl = "https://",
            onDismiss = { showAddDialog = false },
            onSave = { title, url ->
                showAddDialog = false
                onAddShortcut(title, url)
            },
            onDelete = null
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
