package com.navai.browser.ui.mcp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.content.Intent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.navai.browser.core.BrandConfig
import com.navai.browser.mcp.CustomApiAuthMethod
import com.navai.browser.mcp.CustomApiProfile
import com.navai.browser.mcp.McpConnectionState
import com.navai.browser.mcp.McpSessionUiState
import com.navai.browser.mcp.SavedAiConnector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Settings -> AI Automation & Live Bridge Screen.
 * Supports:
 * - Explicit "Connect & Test Bridge" (Cloudflare Workers free bridge + 1-Click GitHub deploy guide)
 * - Connector Generator (Sarvam AI, ChatGPT, Claude, Grok AI, Gemini, Cursor)
 * - Add Custom API Builder (Bearer / Basic Auth / Custom Header)
 * - Strict Connected-Only AI roster with Default Active AI selector + Clean Terminate
 * - Free Copy-Paste AI Mode (100% offline/no server required)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConnectorsScreen(
    uiState: McpSessionUiState,
    activePageTitle: String,
    customBlockedDomains: Set<String>,
    onTestAndConnectBridge: (customUrl: String?) -> Unit,
    onGenerateConnector: (label: String, modelHint: String) -> Unit,
    onRefreshConnectors: () -> Unit,
    onSelectDefaultConnector: (id: String) -> Unit,
    onRenameConnector: (id: String, newLabel: String) -> Unit,
    onRotateConnector: (id: String) -> Unit,
    onTerminateConnector: (id: String) -> Unit,
    onAddCustomApi: (
        name: String,
        description: String,
        apiHost: String,
        authMethod: CustomApiAuthMethod,
        headerName: String,
        rawToken: String,
        useInMyChats: Boolean
    ) -> Result<CustomApiProfile>,
    onToggleCustomApiChats: (id: String, enabled: Boolean) -> Unit,
    onDeleteCustomApi: (id: String) -> Unit,
    onTestCustomApi: (id: String, onResult: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onEmergencyStop: () -> Unit,
    onCopyFormPrompt: () -> Unit,
    onRunZeroMcpJson: (String) -> Unit,
    onUpdateCustomBlockedDomains: (Set<String>) -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onClose: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var bridgeUrlDraft by remember(uiState.relayBaseUrl) { mutableStateOf(uiState.relayBaseUrl) }
    var showDeployGuide by remember { mutableStateOf(false) }

    var newConnectorLabel by remember { mutableStateOf("Sarvam AI Connector") }
    var selectedModelHint by remember { mutableStateOf("Sarvam AI") }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }
    var revealToken by remember { mutableStateOf(false) }
    var expandedGuide by remember { mutableStateOf<String?>(null) }
    var expandedConnectorId by remember { mutableStateOf<String?>(null) }
    var renamingConnector by remember { mutableStateOf<SavedAiConnector?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var terminatingConnector by remember { mutableStateOf<SavedAiConnector?>(null) }
    var showAddCustomApiModal by remember { mutableStateOf(false) }
    var aiJsonInput by remember { mutableStateOf("") }
    var newBlockedDomain by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onRefreshConnectors()
    }

    val isLive = uiState.connectionState == McpConnectionState.CONNECTED ||
        uiState.connectionState == McpConnectionState.PAUSED_FOR_HUMAN
    val isConnecting = uiState.connectionState == McpConnectionState.CONNECTING

    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    val modelPresets = listOf("Sarvam AI", "ChatGPT", "Claude", "Grok AI", "Gemini", "Cursor")

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Automation & Live Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "MCP · Custom API · Sarvam · ChatGPT · Claude · Grok",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onRefreshConnectors) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync Connectors")
                    }
                    IconButton(onClick = onOpenAdvancedSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Advanced Bridge Settings")
                    }
                }
            }

            // 2-Segment Mode Switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                listOf("AI Automation & APIs", "Free Copy-Paste AI").forEachIndexed { idx, title ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = idx }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (copiedFeedback != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = copiedFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF059669),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { copiedFeedback = null },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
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
                    // 1. CLOUDFLARE BRIDGE CONNECTION & TEST CARD
                    val verifiedEmerald = isLive || uiState.bridgeReachable == true
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                isLive || verifiedEmerald -> Color(0xFF10B981)
                                isConnecting || uiState.isTestingBridge -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .alpha(if (isLive) pulseAlpha else 1f)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isLive -> Color(0xFF10B981)
                                                uiState.isTestingBridge || isConnecting -> MaterialTheme.colorScheme.primary
                                                uiState.bridgeReachable == true -> Color(0xFF10B981)
                                                else -> Color(0xFF94A3B8)
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isLive -> "BRIDGE LIVE & CONNECTED"
                                        uiState.isTestingBridge -> "TESTING BRIDGE..."
                                        isConnecting -> "CONNECTING..."
                                        uiState.bridgeReachable == true -> "BRIDGE VERIFIED"
                                        else -> "BRIDGE STANDBY / OFF"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        isLive || uiState.bridgeReachable == true -> Color(0xFF059669)
                                        uiState.isTestingBridge || isConnecting -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = "${uiState.dailyQuotaUsed}/${uiState.dailyQuotaLimit} today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "Active Page: ${activePageTitle.ifBlank { "NavAI Start Page" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            OutlinedTextField(
                                value = bridgeUrlDraft,
                                onValueChange = { bridgeUrlDraft = it },
                                label = { Text("Cloudflare Bridge URL") },
                                placeholder = { Text(BrandConfig.DEFAULT_MCP_BRIDGE_URL) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!uiState.bridgeTestMessage.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = uiState.bridgeTestMessage,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF059669),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { onTestAndConnectBridge(bridgeUrlDraft) },
                                    enabled = !uiState.isTestingBridge,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (verifiedEmerald) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (uiState.isTestingBridge) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Testing...")
                                    } else {
                                        Icon(
                                            imageVector = if (verifiedEmerald) Icons.Default.CheckCircle else Icons.Default.CloudDone,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (verifiedEmerald) "Connected ✓" else "Connect & Test Bridge")
                                    }
                                }

                                if (isLive || isConnecting) {
                                    Button(
                                        onClick = onEmergencyStop,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                    ) {
                                        Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("STOP")
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showDeployGuide = !showDeployGuide }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "1-Click Free Cloudflare Deploy Guide (GitHub Actions)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (showDeployGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            AnimatedVisibility(visible = showDeployGuide) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "1. Add free Cloudflare API Token as GitHub secret CLOUDFLARE_API_TOKEN.\n" +
                                            "2. GitHub -> Actions -> 'Deploy NavAI Free Cloudflare Bridge' -> Run workflow.\n" +
                                            "3. Copy your live https://navai-mcp-bridge.<subdomain>.workers.dev URL above and tap 'Connect & Test Bridge'.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 1.5 ZERO-PII MASTER PROMPT & 371-TASK CHECKLIST (1-CLICK COPY / SHARE)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Zero-PII Master Prompt & 371-Task Checklist",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "1-click copy or share the complete 32-tool system prompt into ChatGPT, Claude, Gemini, Grok, or Sarvam AI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        val md = runCatching {
                                            context.assets.open("NavAI_Browser_Master_Prompt_and_Checklist.md")
                                                .bufferedReader().use { it.readText() }
                                        }.getOrNull()
                                        if (!md.isNullOrBlank()) {
                                            clipboard.setText(AnnotatedString(md))
                                            copiedFeedback = "Master Prompt & 371-Task Checklist copied to clipboard!"
                                        } else {
                                            copiedFeedback = "Master Prompt asset unavailable."
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Prompt", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val md = runCatching {
                                            context.assets.open("NavAI_Browser_Master_Prompt_and_Checklist.md")
                                                .bufferedReader().use { it.readText() }
                                        }.getOrNull()
                                        if (!md.isNullOrBlank()) {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/markdown"
                                                putExtra(Intent.EXTRA_SUBJECT, "NavAI Browser Master Prompt & 371-Task Checklist")
                                                putExtra(Intent.EXTRA_TEXT, md)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share Master Prompt"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Share .md", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // 2. GENERATE CONNECTOR CARD (Sarvam AI, ChatGPT, Claude, Grok AI, Gemini, Cursor)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Generate Connector",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Create MCP / OAuth / OpenAPI link for Sarvam AI, ChatGPT, Claude, Grok AI, Gemini or Cursor.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                modelPresets.forEach { preset ->
                                    FilterChip(
                                        selected = selectedModelHint == preset,
                                        onClick = {
                                            selectedModelHint = preset
                                            newConnectorLabel = "$preset Connector"
                                        },
                                        label = { Text(preset, fontSize = 12.sp) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = newConnectorLabel,
                                onValueChange = { newConnectorLabel = it },
                                label = { Text("Connector Label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { onGenerateConnector(newConnectorLabel, selectedModelHint) },
                                enabled = !uiState.isGeneratingConnector,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (uiState.isGeneratingConnector) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generating Connector...")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate Connector")
                                }
                            }
                        }
                    }

                    // 3. LATEST GENERATED CREDENTIALS
                    val activeCred = uiState.latestGeneratedConnector?.takeIf { it.isActive }
                    if (activeCred != null) {
                        ConnectorCredentialsCard(
                            connector = activeCred,
                            revealToken = revealToken,
                            onToggleReveal = { revealToken = !revealToken },
                            onRotateToken = {
                                onRotateConnector(activeCred.id)
                                copiedFeedback = "Rotating Bearer Token (old tokens revoked)…"
                            },
                            onCopy = { label, value ->
                                clipboard.setText(AnnotatedString(value))
                                copiedFeedback = "$label copied to clipboard!"
                            }
                        )
                    }

                    // 4. ADD CUSTOM API SECTION (Bearer Token / Basic Auth / Custom Header)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Api,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Custom API Keys (${uiState.customApis.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Save encrypted Sarvam, Grok, OpenAI, or custom HTTPS API host credentials locally.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { showAddCustomApiModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Custom API")
                            }

                            uiState.customApis.forEach { api ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = api.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${api.apiHost} · ${api.authMethod.label} · ${api.tokenPreview}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                copiedFeedback = "Testing ${api.apiHost}…"
                                                onTestCustomApi(api.id) { _, msg ->
                                                    copiedFeedback = msg
                                                }
                                            }
                                        ) {
                                            Text("Test", fontSize = 12.sp)
                                        }
                                        Switch(
                                            checked = api.useInMyChats,
                                            onCheckedChange = { onToggleCustomApiChats(api.id, it) }
                                        )
                                        IconButton(onClick = { onDeleteCustomApi(api.id) }) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Delete Custom API",
                                                tint = Color(0xFFEF4444)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. CONNECTED AI MODELS (ONLY LIVE CONNECTED) vs READY CREDENTIALS
                    val liveConnectors = uiState.connectors.filter { it.hasConnectedLive }
                    val awaitingConnectors = uiState.connectors.filter { it.isActive && !it.hasConnectedLive }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Connected AI Models (${liveConnectors.size} Live)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (liveConnectors.isNotEmpty()) Color(0xFF059669) else MaterialTheme.colorScheme.onSurface
                        )
                        if (liveConnectors.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No AI model has connected live yet. Generate a connector, paste its URL/token into Sarvam AI, ChatGPT, Claude, or Grok, and send one message.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            liveConnectors.forEach { conn ->
                                val isDefault = uiState.activeDefaultConnector?.id == conn.id
                                ConnectorListCard(
                                    conn = conn,
                                    isLiveGroup = true,
                                    isDefault = isDefault,
                                    pulseAlpha = pulseAlpha,
                                    isExpanded = expandedConnectorId == conn.id,
                                    revealToken = revealToken,
                                    onSelectDefault = { onSelectDefaultConnector(conn.id) },
                                    onToggleExpand = {
                                        expandedConnectorId = if (expandedConnectorId == conn.id) null else conn.id
                                    },
                                    onToggleReveal = { revealToken = !revealToken },
                                    onCopy = { label, value ->
                                        clipboard.setText(AnnotatedString(value))
                                        copiedFeedback = "$label copied!"
                                    },
                                    onRotate = {
                                        onRotateConnector(conn.id)
                                        copiedFeedback = "Rotating token for ${conn.label}…"
                                    },
                                    onRename = {
                                        renamingConnector = conn
                                        renameDraft = conn.label
                                    },
                                    onRequestTerminate = { terminatingConnector = conn }
                                )
                            }
                        }

                        if (awaitingConnectors.isNotEmpty()) {
                            Text(
                                text = "Generated Credentials — Awaiting First AI Call (${awaitingConnectors.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706)
                            )
                            awaitingConnectors.forEach { conn ->
                                ConnectorListCard(
                                    conn = conn,
                                    isLiveGroup = false,
                                    isDefault = false,
                                    pulseAlpha = 1f,
                                    isExpanded = expandedConnectorId == conn.id,
                                    revealToken = revealToken,
                                    onSelectDefault = {},
                                    onToggleExpand = {
                                        expandedConnectorId = if (expandedConnectorId == conn.id) null else conn.id
                                    },
                                    onToggleReveal = { revealToken = !revealToken },
                                    onCopy = { label, value ->
                                        clipboard.setText(AnnotatedString(value))
                                        copiedFeedback = "$label copied!"
                                    },
                                    onRotate = {
                                        onRotateConnector(conn.id)
                                        copiedFeedback = "Rotating token for ${conn.label}…"
                                    },
                                    onRename = {
                                        renamingConnector = conn
                                        renameDraft = conn.label
                                    },
                                    onRequestTerminate = { terminatingConnector = conn }
                                )
                            }
                        }
                    }

                    // 6. COLLAPSIBLE PLATFORM SETUP GUIDES (Including Grok AI)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Platform Setup Guides (Copy-Paste Ready)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            val guides = listOf(
                                "Sarvam AI (Custom API / Samvaad)" to
                                    "1. Open Sarvam AI -> Tools -> Add Custom API / OpenAPI.\n" +
                                    "2. Paste OpenAPI 3.1 Spec URL: ${activeCred?.openApiSpecUrl ?: "${uiState.relayBaseUrl}/openapi.json"}\n" +
                                    "3. Auth = Bearer Token and paste your navai_live_... token.",
                                "ChatGPT (MCP Connector / Custom GPT)" to
                                    "• MCP Connector: Paste Remote MCP URL (${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"}) + OAuth Client ID & Secret.\n" +
                                    "• Custom GPT Actions: Import OpenAPI 3.1 Spec URL with Bearer auth.",
                                "Claude (Web / Desktop / Mobile)" to
                                    "1. Claude Settings -> Connectors -> Add Custom Connector.\n" +
                                    "2. Paste Direct Full Link (?key=) OR Remote MCP URL + OAuth Client ID & Secret.",
                                "Grok AI (xAI MCP / Custom Tool)" to
                                    "1. In Grok / xAI Tool Settings -> Add Remote MCP Server.\n" +
                                    "2. Paste Remote MCP URL: ${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"}\n" +
                                    "3. Header: Authorization: Bearer <your navai_live_... token>",
                                "Gemini / Cursor / Windsurf" to
                                    "Streamable HTTP MCP URL: ${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"}\n" +
                                    "Header: Authorization: Bearer <your navai_live_... token>"
                            )

                            guides.forEachIndexed { idx, (title, body) ->
                                val isOpen = expandedGuide == title
                                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedGuide = if (isOpen) null else title }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null
                                    )
                                }
                                AnimatedVisibility(visible = isOpen) {
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 7. SAFETY SHIELD & CUSTOM BLOCKED DOMAINS
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GppGood,
                                    contentDescription = null,
                                    tint = Color(0xFF059669),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zero-PII & Manual Submit / File Upload Shield",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Banking, UPI, Incognito tabs, Passwords, OTP, CAPTCHA, File/Photo Uploads & Final Submit are permanently protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = newBlockedDomain,
                                    onValueChange = { newBlockedDomain = it },
                                    placeholder = { Text("Block extra domain (e.g. bank.com)") },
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
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    customBlockedDomains.sorted().forEach { domain ->
                                        InputChip(
                                            selected = false,
                                            onClick = { onUpdateCustomBlockedDomains(customBlockedDomains - domain) },
                                            label = { Text(domain) },
                                            trailingIcon = {
                                                Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // SECONDARY TAB: FREE COPY-PASTE AI MODE (100% offline/no server needed)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Free Copy-Paste AI Mode (Zero Server Setup)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Works 100% Free with Sarvam, ChatGPT Free, Grok, Gemini, Claude, or DeepSeek without any bridge URL.",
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
                                placeholder = { Text("""{"actions":[{"type":"fill","id":"n_1","value":"..."}]}""") },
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
                                        onClose()
                                    },
                                    enabled = aiJsonInput.isNotBlank() && !uiState.isZeroMcpRunning,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("2. Apply & Auto-Fill")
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
                    }
                }

                // Tasteful attribution footer
                Text(
                    text = BrandConfig.DEVELOPER_ATTRIBUTION,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 6.dp, bottom = 20.dp)
                )
            }
        }
    }

    if (showAddCustomApiModal) {
        AddCustomApiModal(
            onDismiss = { showAddCustomApiModal = false },
            onSave = { name, desc, host, auth, header, token, chats ->
                val res = onAddCustomApi(name, desc, host, auth, header, token, chats)
                if (res.isSuccess) {
                    showAddCustomApiModal = false
                    copiedFeedback = "Custom API '$name' saved securely!"
                }
                res.exceptionOrNull()?.message
            }
        )
    }

    if (renamingConnector != null) {
        AlertDialog(
            onDismissRequest = { renamingConnector = null },
            title = { Text("Rename AI Connector") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Connector Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = renamingConnector
                        if (target != null && renameDraft.isNotBlank()) {
                            onRenameConnector(target.id, renameDraft)
                        }
                        renamingConnector = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConnector = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (terminatingConnector != null) {
        val target = terminatingConnector!!
        AlertDialog(
            onDismissRequest = { terminatingConnector = null },
            title = { Text("Terminate AI Connector?") },
            text = {
                Text(
                    "Terminate & permanently remove \"${target.label}\"? Both its Bearer Token and all OAuth tokens will return HTTP 401 immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTerminateConnector(target.id)
                        terminatingConnector = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Terminate Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { terminatingConnector = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AddCustomApiModal(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String,
        apiHost: String,
        authMethod: CustomApiAuthMethod,
        headerName: String,
        rawToken: String,
        useInMyChats: Boolean
    ) -> String?
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var apiHost by remember { mutableStateOf("") }
    var authMethod by remember { mutableStateOf(CustomApiAuthMethod.BEARER) }
    var authMenuExpanded by remember { mutableStateOf(false) }
    var headerName by remember { mutableStateOf("X-API-Key") }
    var rawToken by remember { mutableStateOf("") }
    var revealToken by remember { mutableStateOf(false) }
    var useInMyChats by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Custom API",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Store an API key for Sarvam, Grok, OpenAI, or any HTTPS endpoint. Encrypted locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDC2626)
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Sarvam AI REST") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    placeholder = { Text("Explain what this does in a few words") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = apiHost,
                    onValueChange = { apiHost = it; errorMsg = null },
                    label = { Text("API host") },
                    placeholder = { Text("Add host (e.g. api.sarvam.ai)") },
                    supportingText = {
                        Text("Public HTTPS host only. Use *.example.com for subdomains. The key is sent only to this host.")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = authMethod.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("How the API authenticates") },
                        trailingIcon = {
                            Icon(Icons.Default.ExpandMore, contentDescription = "Select authentication")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { authMenuExpanded = true }
                    )
                    // Transparent click overlay for reliable dropdown trigger
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { authMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = authMenuExpanded,
                        onDismissRequest = { authMenuExpanded = false }
                    ) {
                        CustomApiAuthMethod.entries.forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method.label) },
                                onClick = {
                                    authMethod = method
                                    authMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                if (authMethod == CustomApiAuthMethod.CUSTOM_HEADER) {
                    OutlinedTextField(
                        value = headerName,
                        onValueChange = { headerName = it },
                        label = { Text("Custom Header Name") },
                        placeholder = { Text("X-API-Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = rawToken,
                    onValueChange = { rawToken = it; errorMsg = null },
                    label = { Text("Token") },
                    placeholder = { Text("sk-live...") },
                    supportingText = { Text("Saved once and never shown again. You can replace it later.") },
                    visualTransformation = if (revealToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealToken = !revealToken }) {
                            Icon(
                                imageVector = if (revealToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle token visibility"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { useInMyChats = !useInMyChats }
                ) {
                    Checkbox(
                        checked = useInMyChats,
                        onCheckedChange = { useInMyChats = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Use in my chats", style = MaterialTheme.typography.bodyMedium)
                }

                HorizontalDivider()

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) {
                        Text("Back")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val err = onSave(
                                name,
                                description,
                                apiHost,
                                authMethod,
                                if (authMethod == CustomApiAuthMethod.CUSTOM_HEADER) headerName else "Authorization",
                                rawToken,
                                useInMyChats
                            )
                            if (err != null) {
                                errorMsg = err
                            }
                        },
                        enabled = name.isNotBlank() && apiHost.isNotBlank() && rawToken.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectorListCard(
    conn: SavedAiConnector,
    isLiveGroup: Boolean,
    isDefault: Boolean,
    pulseAlpha: Float,
    isExpanded: Boolean,
    revealToken: Boolean,
    onSelectDefault: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleReveal: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onRotate: () -> Unit,
    onRename: () -> Unit,
    onRequestTerminate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.2.dp,
            when {
                isDefault && isLiveGroup -> Color(0xFF10B981)
                isLiveGroup -> Color(0xFF10B981).copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .alpha(if (isLiveGroup) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(if (isLiveGroup) Color(0xFF10B981) else Color(0xFFF59E0B))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conn.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${conn.modelHint} · ${conn.totalCalls} tool calls",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isLiveGroup) {
                    IconButton(onClick = onSelectDefault, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (isDefault) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                            contentDescription = "Set Default Active AI",
                            tint = if (isDefault) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isLiveGroup) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFFF59E0B).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = when {
                            isLiveGroup && isDefault -> "DEFAULT · LIVE"
                            isLiveGroup -> "LIVE"
                            else -> "AWAITING"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isLiveGroup) Color(0xFF059669) else Color(0xFFB45309),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            val timelineText = if (conn.connectedAt != null) {
                "Connected: ${formatIstTimestamp(conn.connectedAt)} · Last active: ${
                    conn.lastUsedAt?.let { formatIstTimestamp(it) } ?: formatIstTimestamp(conn.connectedAt)
                }"
            } else {
                "Created: ${formatIstTimestamp(conn.createdAt)} · Waiting for first AI call"
            }
            Text(
                text = timelineText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isExpanded) "Hide Keys" else "Keys & URLs", fontSize = 12.sp)
                }
                IconButton(onClick = onRotate) {
                    Icon(Icons.Default.Refresh, contentDescription = "Rotate Token")
                }
                IconButton(onClick = onRename) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename")
                }
                Button(
                    onClick = onRequestTerminate,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Terminate", fontSize = 12.sp)
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                ConnectorCredentialsCard(
                    connector = conn,
                    revealToken = revealToken,
                    onToggleReveal = onToggleReveal,
                    onRotateToken = onRotate,
                    onCopy = onCopy
                )
            }
        }
    }
}

@Composable
private fun ConnectorCredentialsCard(
    connector: SavedAiConnector,
    revealToken: Boolean,
    onToggleReveal: () -> Unit,
    onRotateToken: () -> Unit,
    onCopy: (label: String, value: String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Copy-Ready Credentials",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRotateToken) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rotate", fontSize = 12.sp)
                }
                IconButton(onClick = onToggleReveal, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (revealToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle Secret Visibility",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            val tokenDisplay = if (revealToken || connector.bearerToken.length < 16) {
                connector.bearerToken.ifBlank { connector.tokenPrefix }
            } else {
                "${connector.bearerToken.take(14)}••••••••••••${connector.bearerToken.takeLast(4)}"
            }
            val secretDisplay = if (revealToken || connector.oauthClientSecret.length < 14) {
                connector.oauthClientSecret
            } else {
                "${connector.oauthClientSecret.take(12)}••••••••••••${connector.oauthClientSecret.takeLast(4)}"
            }

            val rows = buildList {
                add(Triple("1. Custom Name", connector.label, connector.label))
                add(Triple("2. Remote MCP URL (Primary)", connector.mcpUrl, connector.mcpUrl))
                if (connector.mcpUrlShort.isNotBlank()) {
                    add(Triple("2b. Short MCP URL (Alternate)", connector.mcpUrlShort, connector.mcpUrlShort))
                }
                if (connector.oauthClientId.isNotBlank()) {
                    add(Triple("3. OAuth Client ID", connector.oauthClientId, connector.oauthClientId))
                }
                if (connector.oauthClientSecret.isNotBlank()) {
                    add(Triple("4. OAuth Client Secret", secretDisplay, connector.oauthClientSecret))
                }
                add(
                    Triple(
                        "5. Direct Full Link (?key=)",
                        if (revealToken) connector.mcpUrlWithKey else "${connector.mcpUrl}?key=••••",
                        connector.mcpUrlWithKey
                    )
                )
                add(
                    Triple(
                        "6. Permanent Bearer Token",
                        tokenDisplay,
                        connector.bearerToken.ifBlank { connector.tokenPrefix }
                    )
                )
                add(Triple("7a. Sarvam / Custom REST Base URL", connector.sarvamRestBaseUrl, connector.sarvamRestBaseUrl))
                add(Triple("7b. OpenAPI 3.1 Spec URL (Sarvam 1-Click)", connector.openApiSpecUrl, connector.openApiSpecUrl))
            }

            rows.forEach { (fieldLabel, shownValue, copyValue) ->
                if (copyValue.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fieldLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = shownValue,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onCopy(fieldLabel, copyValue) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy $fieldLabel",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatIstTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a 'IST'", Locale.ENGLISH)
    sdf.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    return sdf.format(Date(millis))
}
