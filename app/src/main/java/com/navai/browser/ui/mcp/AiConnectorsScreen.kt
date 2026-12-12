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
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.BrandConfig
import com.navai.browser.mcp.McpConnectionState
import com.navai.browser.mcp.McpSessionUiState
import com.navai.browser.mcp.SavedAiConnector
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * NextGenEra-style Permanent AI Connectors + Sarvam Custom REST API + Free Copy-Paste AI Screen.
 * Styled strictly in NavAI Cyan-Sky-Blue (zero Firebase, zero PII).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConnectorsScreen(
    uiState: McpSessionUiState,
    activePageTitle: String,
    customBlockedDomains: Set<String>,
    onGenerateConnector: (label: String, modelHint: String) -> Unit,
    onRefreshConnectors: () -> Unit,
    onRenameConnector: (id: String, newLabel: String) -> Unit,
    onRotateConnector: (id: String) -> Unit,
    onTerminateConnector: (id: String) -> Unit,
    onDeleteRevokedConnector: (id: String) -> Unit,
    onToggleBridge: (Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onCopyFormPrompt: () -> Unit,
    onRunZeroMcpJson: (String) -> Unit,
    onUpdateCustomBlockedDomains: (Set<String>) -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onClose: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var newConnectorLabel by remember { mutableStateOf("Sarvam AI Agent") }
    var selectedModelHint by remember { mutableStateOf("Sarvam AI") }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }
    var revealToken by remember { mutableStateOf(false) }
    var expandedGuide by remember { mutableStateOf<String?>(null) }
    var expandedConnectorId by remember { mutableStateOf<String?>(null) }
    var renamingConnector by remember { mutableStateOf<SavedAiConnector?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var terminatingConnector by remember { mutableStateOf<SavedAiConnector?>(null) }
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

    val modelPresets = listOf("Sarvam AI", "ChatGPT", "Claude", "Gemini", "Cursor")

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar (Cyan-Blue)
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
                            text = "AI Connectors & Live Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Permanent MCP · Sarvam Custom API · Zero-PII",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefreshConnectors) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync Connectors")
                    }
                    IconButton(onClick = onOpenAdvancedSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Custom Bridge URL")
                    }
                }
            }

            // 2-Pill Mode Switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                listOf("Live AI Connectors", "Free Copy-Paste AI").forEachIndexed { idx, title ->
                    val selected = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(22.dp),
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
                    // 1. LIVE CONNECTION STATUS CARD (NextGenEra style)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                isLive -> Color(0xFF10B981)
                                isConnecting -> MaterialTheme.colorScheme.primary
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
                                                isConnecting -> MaterialTheme.colorScheme.primary
                                                else -> Color(0xFF94A3B8)
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        isLive -> "CONNECTION LIVE"
                                        isConnecting -> "CONNECTING BRIDGE..."
                                        else -> "BRIDGE PAUSED / OFFLINE"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        isLive -> Color(0xFF059669)
                                        isConnecting -> MaterialTheme.colorScheme.primary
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

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isLive || isConnecting) {
                                    Button(
                                        onClick = onEmergencyStop,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("PAUSE / STOP AI")
                                    }
                                } else {
                                    Button(
                                        onClick = { onToggleBridge(true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Start Live Bridge")
                                    }
                                }
                            }
                        }
                    }

                    // 2. 1-CLICK GENERATE PERMANENT CONNECTOR CARD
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
                                        text = "Generate Permanent Connector",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Save once in Sarvam, ChatGPT, Claude, Gemini or Cursor — works forever until you tap Terminate.",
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
                                    Text("Generating Permanent Link...")
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate Permanent Connector")
                                }
                            }
                        }
                    }

                    // 3. LATEST GENERATED CREDENTIALS (7 EXACT NEXTGENERA COPY FIELDS)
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

                    // 4. COLLAPSIBLE PLATFORM SETUP GUIDES (Sarvam / ChatGPT / Claude / Gemini / Cursor & Grok)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Quick Setup Guides (Copy-Paste Ready)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            val guides = listOf(
                                "Sarvam AI (Custom API / Samvaad)" to
                                    "1. Open Sarvam AI Agent -> Tools -> Add Custom API / OpenAPI.\n" +
                                    "2. Paste OpenAPI 3.1 Spec URL: ${activeCred?.openApiSpecUrl ?: "${uiState.relayBaseUrl}/openapi.json"}\n" +
                                    "3. Set Authentication = Bearer Token and paste your Permanent Bearer Token.\n" +
                                    "4. Ask Sarvam in Hindi/English: 'मेरे ब्राउज़र पर खुला RTPS फॉर्म पढ़ो और भरो।'",
                                "ChatGPT (MCP Connector / Custom GPT)" to
                                    "• MCP Connector: Paste Remote MCP URL (${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"}) + OAuth Client ID & Secret (or 1-tap OAuth 2.1 PKCE consent).\n" +
                                    "• Custom GPT Actions: Import OpenAPI 3.1 Spec URL and set Authentication = API Key (Bearer).",
                                "Claude (Web / Desktop / Mobile)" to
                                    "1. Open Claude Settings -> Connectors -> Add Custom Connector.\n" +
                                    "2. Paste Direct Full Link (?key=) OR Remote MCP URL + OAuth Client ID & Secret.\n" +
                                    "3. Save once — stays connected permanently until you tap Terminate.",
                                "Gemini (MCP / Extension Agent)" to
                                    "Add a Streamable HTTP MCP Server with URL:\n${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"}\nHeader: Authorization: Bearer <your navai_live_... token>",
                                "Cursor / Grok / Windsurf / Custom Agents" to
                                    "• Streamable HTTP MCP URL: ${activeCred?.mcpUrl ?: "${uiState.relayBaseUrl}/api/mcp"} (or short ${activeCred?.mcpUrlShort ?: "${uiState.relayBaseUrl}/mcp"})\n" +
                                    "• Auth: Bearer Token header or ?key=<token> query param.\n" +
                                    "• REST Fallback Base: ${activeCred?.sarvamRestBaseUrl ?: "${uiState.relayBaseUrl}/api/v1/browser"}"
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

                    // 5. CONNECTED AI MODELS (Two-Group NextGenEra Layout: Connected & Live vs Awaiting First Call)
                    val liveConnectors = uiState.connectors.filter { it.hasConnectedLive }
                    val awaitingConnectors = uiState.connectors.filter { it.isActive && !it.hasConnectedLive }
                    val revokedConnectors = uiState.connectors.filter { !it.isActive }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Connected AI Models (${uiState.activeConnectorsCount} Active)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (uiState.connectors.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No AI connectors yet. Tap 'Generate Permanent Connector' above to link Sarvam AI, ChatGPT, Claude, or Gemini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            if (liveConnectors.isNotEmpty()) {
                                Text(
                                    text = "Connected & Live (${liveConnectors.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669)
                                )
                                liveConnectors.forEach { conn ->
                                    ConnectorListCard(
                                        conn = conn,
                                        isLiveGroup = true,
                                        pulseAlpha = pulseAlpha,
                                        isExpanded = expandedConnectorId == conn.id,
                                        revealToken = revealToken,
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
                                        onRequestTerminate = { terminatingConnector = conn },
                                        onDeleteRevoked = { onDeleteRevokedConnector(conn.id) }
                                    )
                                }
                            }

                            if (awaitingConnectors.isNotEmpty()) {
                                Text(
                                    text = "Generated — Awaiting First Call (${awaitingConnectors.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD97706)
                                )
                                awaitingConnectors.forEach { conn ->
                                    ConnectorListCard(
                                        conn = conn,
                                        isLiveGroup = false,
                                        pulseAlpha = 1f,
                                        isExpanded = expandedConnectorId == conn.id,
                                        revealToken = revealToken,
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
                                        onRequestTerminate = { terminatingConnector = conn },
                                        onDeleteRevoked = { onDeleteRevokedConnector(conn.id) }
                                    )
                                }
                            }

                            if (revokedConnectors.isNotEmpty()) {
                                Text(
                                    text = "Terminated / Revoked (${revokedConnectors.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                revokedConnectors.forEach { conn ->
                                    ConnectorListCard(
                                        conn = conn,
                                        isLiveGroup = false,
                                        pulseAlpha = 1f,
                                        isExpanded = false,
                                        revealToken = false,
                                        onToggleExpand = {},
                                        onToggleReveal = {},
                                        onCopy = { _, _ -> },
                                        onRotate = {},
                                        onRename = {},
                                        onRequestTerminate = {},
                                        onDeleteRevoked = { onDeleteRevokedConnector(conn.id) }
                                    )
                                }
                            }
                        }
                    }

                    // 6. SAFETY SHIELD & CUSTOM BLOCKED DOMAINS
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
                                text = "Works 100% Free with Sarvam, ChatGPT Free, Gemini, Claude, or DeepSeek without any bridge URL.",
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
                    "Terminate \"${target.label}\" immediately? Both its Bearer Token and all OAuth tokens will be permanently revoked (HTTP 401)."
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
private fun ConnectorListCard(
    conn: SavedAiConnector,
    isLiveGroup: Boolean,
    pulseAlpha: Float,
    isExpanded: Boolean,
    revealToken: Boolean,
    onToggleExpand: () -> Unit,
    onToggleReveal: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onRotate: () -> Unit,
    onRename: () -> Unit,
    onRequestTerminate: () -> Unit,
    onDeleteRevoked: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isLiveGroup -> Color(0xFF10B981).copy(alpha = 0.55f)
                conn.isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (conn.isActive) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(if (isLiveGroup) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(if (isLiveGroup) Color(0xFF10B981) else Color(0xFFF59E0B))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isLiveGroup -> Color(0xFF10B981).copy(alpha = 0.16f)
                        conn.isActive -> Color(0xFFF59E0B).copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when {
                            isLiveGroup -> "LIVE"
                            conn.isActive -> "AWAITING"
                            else -> "REVOKED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isLiveGroup -> Color(0xFF059669)
                            conn.isActive -> Color(0xFFB45309)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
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
                if (conn.isActive) {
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
                } else {
                    OutlinedButton(
                        onClick = onDeleteRevoked,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove Revoked Entry")
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded && conn.isActive) {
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
                    text = "7 Copy-Ready Credentials",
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
