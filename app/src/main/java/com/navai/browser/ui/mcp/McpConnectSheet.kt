package com.navai.browser.ui.mcp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.navai.browser.core.BrandConfig
import com.navai.browser.mcp.McpConnectionState
import com.navai.browser.mcp.McpProtocolHelper
import com.navai.browser.mcp.McpSessionUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun McpConnectSheet(
    uiState: McpSessionUiState,
    savedRelayUrl: String,
    universalDeviceKey: String = "",
    customBlockedDomains: Set<String>,
    onSaveRelayUrl: (String) -> Unit,
    onConnectRelay: (String) -> Unit,
    onRegenerateUniversalKey: () -> Unit = {},
    onEmergencyStop: () -> Unit,
    onCopyFormPrompt: () -> Unit,
    onRunZeroMcpJson: (String) -> Unit,
    onUpdateCustomBlockedDomains: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var relayUrlInput by remember(savedRelayUrl) {
        mutableStateOf(savedRelayUrl.ifBlank { uiState.relayBaseUrl })
    }
    var aiJsonInput by remember { mutableStateOf("") }
    var newBlockedDomain by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val isLiveConnected = uiState.connectionState == McpConnectionState.CONNECTED ||
        uiState.connectionState == McpConnectionState.CONNECTING ||
        uiState.connectionState == McpConnectionState.PAUSED_FOR_HUMAN

    val universalPermanentUrl = remember(relayUrlInput, universalDeviceKey, uiState.mcpEndpointUrl) {
        when {
            uiState.mcpEndpointUrl.isNotBlank() -> uiState.mcpEndpointUrl
            relayUrlInput.isNotBlank() && universalDeviceKey.length >= 32 ->
                McpProtocolHelper.buildPublicMcpUrl(relayUrlInput, "/mcp", universalDeviceKey)
            else -> ""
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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Universal AI MCP Engine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "1 Permanent Link • Zero-PII • Manual File Upload & Submit Shield",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Universal Live MCP") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Free Copy-Paste AI") }
                )
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                // TAB 1: UNIVERSAL PERMANENT LIVE MCP LINK (SAVE ONCE IN CLAUDE / CHATGPT / CURSOR)
                Text(
                    text = "Save your 1 Permanent Universal MCP Link once in Claude, ChatGPT, or Cursor. Tap 'Turn Live Bridge ON' anytime for real-time form automation; when OFF, your browser is 100% locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = relayUrlInput,
                    onValueChange = { relayUrlInput = it },
                    label = { Text("Your Free Cloudflare / Node Relay URL") },
                    placeholder = { Text(BrandConfig.DEFAULT_MCP_RELAY_HINT) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLiveConnected) {
                        Button(
                            onClick = onEmergencyStop,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Turn Live Bridge OFF (STOP)")
                        }
                    } else {
                        Button(
                            onClick = {
                                onSaveRelayUrl(relayUrlInput)
                                onConnectRelay(relayUrlInput)
                            },
                            enabled = relayUrlInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Turn Live AI Bridge ON")
                        }
                    }
                }

                if (universalPermanentUrl.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (isLiveConnected) Color(0xFF10B981) else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isLiveConnected) "LIVE BRIDGE ON" else "UNIVERSAL LINK (READY)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLiveConnected) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                                )
                                if (uiState.pairingCode.isNotBlank()) {
                                    Text(
                                        text = "Code: ${uiState.pairingCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = universalPermanentUrl,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(universalPermanentUrl))
                                        copiedNotice = "Permanent Universal MCP Link copied! Save it once in Claude / ChatGPT / Cursor."
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Universal Link")
                                }

                                TextButton(
                                    onClick = {
                                        onRegenerateUniversalKey()
                                        copiedNotice = "Universal Key reset! Old link is permanently revoked."
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset Key")
                                }
                            }

                            if (!copiedNotice.isNullOrBlank()) {
                                Text(
                                    text = copiedNotice!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF10B981)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Editable Custom Blocked Domains (on top of permanent banking/UPI shield)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GppGood,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Safety Shield: Banking, UPI & Incognito Permanently Blocked",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newBlockedDomain,
                        onValueChange = { newBlockedDomain = it },
                        placeholder = { Text("Add extra blocked domain (e.g. bank.com)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newBlockedDomain.trim().lowercase()
                            if (clean.isNotBlank()) {
                                onUpdateCustomBlockedDomains(customBlockedDomains + clean)
                                newBlockedDomain = ""
                            }
                        }
                    ) {
                        Text("Block")
                    }
                }

                if (customBlockedDomains.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customBlockedDomains.sorted().forEach { domain ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    onUpdateCustomBlockedDomains(customBlockedDomains - domain)
                                },
                                label = { Text(domain) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove $domain",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            } else {
                // TAB 2: ZERO-MCP FREE COPY-PASTE AI MODE
                Text(
                    text = "Works 100% Free with ChatGPT Free, Gemini, Claude, Sarvam, DeepSeek, or Grok — no Relay setup needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onCopyFormPrompt,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("1. Copy Form Prompt for Any AI")
                }

                OutlinedTextField(
                    value = aiJsonInput,
                    onValueChange = { aiJsonInput = it },
                    label = { Text("Paste AI JSON Reply Here") },
                    placeholder = { Text("""{"actions":[{"type":"fill","id":"navai-1","value":"..."}]}""") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrBlank()) aiJsonInput = clip
                        }
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste")
                    }

                    Button(
                        onClick = {
                            onRunZeroMcpJson(aiJsonInput)
                            onDismiss()
                        },
                        enabled = aiJsonInput.isNotBlank() && !uiState.isZeroMcpRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("2. Paste AI JSON & Auto-Fill")
                    }
                }

                if (!uiState.zeroMcpStatus.isNullOrBlank()) {
                    Text(
                        text = uiState.zeroMcpStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
