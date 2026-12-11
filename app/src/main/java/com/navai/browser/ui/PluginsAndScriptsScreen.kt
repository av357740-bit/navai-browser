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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navai.browser.plugins.BuiltInPluginState
import com.navai.browser.plugins.TtsReaderState
import com.navai.browser.plugins.UserscriptEntity

/**
 * Built-in Zero-Bloat Mini Plugins + .user.js Userscript Manager.
 * Features: Reader Mode, Hindi<->English Translator, Offline TTS Audio Reader, Smooth Auto-Scroll,
 * plus Tampermonkey-compatible userscripts (never injected on banking/payment/UPI/UIDAI-auth sites).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsAndScriptsScreen(
    isOnWebPage: Boolean,
    pluginState: BuiltInPluginState,
    ttsState: TtsReaderState,
    userscripts: List<UserscriptEntity>,
    onToggleReaderMode: () -> Unit,
    onReaderThemeChange: (String) -> Unit,
    onReaderFontSizeChange: (Int) -> Unit,
    onTranslatePage: (String) -> Unit,
    onRestoreOriginalText: () -> Unit,
    onStartTts: (String) -> Unit,
    onPauseTts: () -> Unit,
    onResumeTts: () -> Unit,
    onStopTts: () -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onToggleAutoScroll: () -> Unit,
    onAutoScrollSpeedChange: (Int) -> Unit,
    onToggleUserscript: (UserscriptEntity, Boolean) -> Unit,
    onSaveUserscript: (String) -> Unit,
    onDeleteUserscript: (UserscriptEntity) -> Unit,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plugins & Userscripts") },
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
            Text(
                text = "4 Built-in Zero-Bloat Mini Plugins",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // 1. Reader Mode Card
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("1. Reader Mode", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pluginState.readerModeActive,
                            enabled = isOnWebPage,
                            onCheckedChange = { onToggleReaderMode() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("light" to "Light", "sepia" to "Sepia", "dark" to "OLED Dark").forEach { (key, label) ->
                            FilterChip(
                                selected = pluginState.readerTheme == key,
                                onClick = { onReaderThemeChange(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("Font Size: ${pluginState.readerFontSizePx}px", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = pluginState.readerFontSizePx.toFloat(),
                        onValueChange = { onReaderFontSizeChange(it.toInt()) },
                        valueRange = 14f..28f
                    )
                }
            }

            // 2. Hindi <-> English Page Translator
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("2. Hindi ↔ English Translator", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "Translates readable page text safely without touching passwords or form inputs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onTranslatePage("hi") },
                            enabled = isOnWebPage,
                            modifier = Modifier.weight(1f)
                        ) { Text("हिंदी में पढ़ें") }
                        Button(
                            onClick = { onTranslatePage("en") },
                            enabled = isOnWebPage,
                            modifier = Modifier.weight(1f)
                        ) { Text("English") }
                    }
                    if (pluginState.translatorActive) {
                        OutlinedButton(onClick = onRestoreOriginalText, modifier = Modifier.fillMaxWidth()) {
                            Text("Restore Original Page Text")
                        }
                    }
                }
            }

            // 3. Offline TTS Audio Reader
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3. Audio Reader (Offline TTS)", fontWeight = FontWeight.Bold)
                            Text(
                                text = "${ttsState.statusNote} · Speed ${"%.2f".format(ttsState.speechRate)}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartTts("hi-IN") },
                            enabled = isOnWebPage,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Listen Hindi")
                        }
                        Button(
                            onClick = { onStartTts("en-IN") },
                            enabled = isOnWebPage,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Listen English")
                        }
                    }
                    if (ttsState.isSpeaking || ttsState.isPaused) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { if (ttsState.isSpeaking) onPauseTts() else onResumeTts() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (ttsState.isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (ttsState.isSpeaking) "Pause" else "Resume")
                            }
                            OutlinedButton(onClick = onStopTts, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stop")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                            FilterChip(
                                selected = kotlin.math.abs(ttsState.speechRate - rate) < 0.05f,
                                onClick = { onTtsRateChange(rate) },
                                label = { Text("${rate}x") }
                            )
                        }
                    }
                }
            }

            // 4. Smooth Auto-Scroll
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("4. Smooth Auto-Scroll", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(
                            checked = pluginState.autoScrollActive,
                            enabled = isOnWebPage,
                            onCheckedChange = { onToggleAutoScroll() }
                        )
                    }
                    Text("Scroll Speed: ${pluginState.autoScrollSpeedPx} px/sec", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = pluginState.autoScrollSpeedPx.toFloat(),
                        onValueChange = { onAutoScrollSpeedChange(it.toInt()) },
                        valueRange = 20f..200f
                    )
                }
            }

            HorizontalDivider()

            // Userscripts Manager
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Userscripts (.user.js)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Script")
                }
            }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "Security Guarantee: Userscripts NEVER run on banking, payment, UPI, or UIDAI authentication domains, or during sensitive MCP steps.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }

            userscripts.forEach { script ->
                ListItem(
                    headlineContent = { Text(script.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Text(
                            "${script.description} · @run-at ${script.runAt}",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = script.enabled,
                                onCheckedChange = { onToggleUserscript(script, it) }
                            )
                            if (!script.isBuiltIn) {
                                IconButton(onClick = { onDeleteUserscript(script) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete script")
                                }
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAddDialog) {
        AddUserscriptDialog(
            onDismiss = { showAddDialog = false },
            onSave = { source ->
                onSaveUserscript(source)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun AddUserscriptDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var code by remember {
        mutableStateOf(
            """
// ==UserScript==
// @name         My Custom Script
// @description  Custom page helper
// @match        https://example.com/*
// @run-at       document-end
// ==/UserScript==
(function() {
  console.log('NavAI Userscript loaded');
})();
            """.trimIndent()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add .user.js Userscript") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                minLines = 8,
                maxLines = 14,
                label = { Text("Tampermonkey-style source code") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (code.isNotBlank()) onSave(code) }) {
                Text("Save Script", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
