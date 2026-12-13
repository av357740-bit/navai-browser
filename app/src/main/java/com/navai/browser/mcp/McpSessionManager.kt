package com.navai.browser.mcp

import android.content.Context
import android.webkit.WebView
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.BrowserSettings
import com.navai.browser.core.UrlUtils
import com.navai.browser.engine.BrowserTab
import com.navai.browser.engine.TabManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/**
 * Central orchestrator for NextGenEra-Style Permanent AI Connectors (MCP + OAuth 2.1 + Sarvam Custom REST)
 * and Free Copy-Paste AI Mode.
 *
 * Security & Privacy Guarantees:
 * - ZERO Firebase (0% Firebase quota forever).
 * - Blocks Incognito tabs and sensitive banking/payment/UIDAI-auth domains.
 * - Strict Zero-PII: field values are never persisted to Room, DataStore, SQLite, or logs.
 * - 1-tap Red Emergency STOP & instant Connector Terminate.
 */
class McpSessionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val tabManager: TabManager,
    private val settings: BrowserSettings,
    private val customBlockedDomainsProvider: () -> Set<String>
) {
    val domBridgeController = DomBridgeController(context)

    private val _uiState = MutableStateFlow(McpSessionUiState())
    val uiState: StateFlow<McpSessionUiState> = _uiState.asStateFlow()

    private var activeToolJob: Job? = null
    private var zeroMcpJob: Job? = null
    private var humanPauseDeferred: CompletableDeferred<Boolean>? = null

    private val relayClient: McpRelayClient = McpRelayClient(
        scope = scope,
        onSessionReady = { pairingCode, token, mcpPath ->
            val currentBase = _uiState.value.relayBaseUrl
            val endpointUrl = McpProtocolHelper.buildPublicMcpUrl(currentBase, mcpPath, token)
            _uiState.update {
                it.copy(
                    connectionState = McpConnectionState.CONNECTED,
                    pairingCode = pairingCode,
                    sessionToken = token,
                    mcpEndpointUrl = endpointUrl,
                    liveActionMessage = "AI Live Bridge Connected",
                    errorMessage = null
                )
            }
            val label = _uiState.value.authorizedTabHost.ifBlank { "Live AI Bridge" }
            McpKeepAliveService.start(context, label)
        },
        onToolCall = { requestId, toolName, args ->
            handleIncomingToolCall(requestId, toolName, args)
        },
        onConnectionStateChanged = { connected, note ->
            _uiState.update { state ->
                when {
                    connected -> {
                        McpKeepAliveService.start(
                            context,
                            state.authorizedTabHost.ifBlank { "NavAI Live Bridge" }
                        )
                        state.copy(
                            connectionState = if (state.humanPause != null) {
                                McpConnectionState.PAUSED_FOR_HUMAN
                            } else {
                                McpConnectionState.CONNECTED
                            },
                            liveActionMessage = if (state.humanPause != null) state.liveActionMessage else "CONNECTION LIVE • Ready for AI",
                            errorMessage = null
                        )
                    }
                    note == null -> state.copy(
                        connectionState = McpConnectionState.DISCONNECTED,
                        pairingCode = "",
                        sessionToken = "",
                        mcpEndpointUrl = "",
                        liveActionMessage = "",
                        humanPause = null
                    )
                    else -> state.copy(
                        connectionState = if (state.connectionState == McpConnectionState.DISCONNECTED) {
                            McpConnectionState.DISCONNECTED
                        } else {
                            McpConnectionState.CONNECTING
                        },
                        errorMessage = note
                    )
                }
            }
        }
    )

    init {
        tabManager.registerGlobalLifecycleObserver(domBridgeController)
        McpKeepAliveService.onEmergencyStopRequested = {
            emergencyStop()
        }
        bootstrapDeviceAndConnectors()
    }

    private fun bootstrapDeviceAndConnectors() {
        scope.launch {
            val (deviceId, _) = settings.ensureDeviceIdentity()
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val savedConnectors = SavedAiConnector.decodeList(prefs.mcpConnectorsJson)
                .filter { it.isActive }
                .map { McpProtocolHelper.hydrateConnectorUrls(bridgeUrl, it) }
            val savedApis = CustomApiProfile.decodeList(prefs.mcpCustomApisJson)

            // Startup stays strictly silent: NEVER auto-connect WebSocket or flash "Connecting..." banner on launch.
            if (prefs.mcpBridgeEnabled) {
                settings.setMcpBridgeEnabled(false)
            }

            _uiState.update {
                it.copy(
                    deviceId = deviceId,
                    relayBaseUrl = bridgeUrl,
                    bridgeEnabled = false,
                    connectors = savedConnectors,
                    defaultConnectorId = prefs.mcpDefaultConnectorId,
                    customApis = savedApis,
                    latestGeneratedConnector = savedConnectors.firstOrNull { c -> c.isActive }
                )
            }
        }
    }

    /**
     * Explicit user-triggered "Connect & Test Bridge": pings /api/device/ping first,
     * updates Emerald reachability status, or surfaces friendly 1-Click GitHub Deploy guidance.
     */
    fun testAndConnectBridge(customUrl: String? = null) {
        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val candidateUrl = customUrl?.trim()?.takeIf { it.isNotBlank() }
                ?.let { McpProtocolHelper.normalizeHttpBaseUrl(it) }
                ?: prefs.effectiveMcpBridgeUrl
            if (customUrl != null) {
                settings.setMcpRelayUrl(if (customUrl.isBlank()) "" else candidateUrl)
            }

            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            _uiState.update {
                it.copy(
                    relayBaseUrl = candidateUrl,
                    isTestingBridge = true,
                    bridgeTestMessage = null,
                    errorMessage = null
                )
            }

            val pingRes = relayClient.pingBridge(candidateUrl, deviceId, deviceSecret)
            pingRes.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        isTestingBridge = false,
                        bridgeReachable = true,
                        bridgeTestMessage = "Bridge v${info.version} Live & Connected",
                        errorMessage = null
                    )
                }
                connectPermanentBridge(candidateUrl)
                refreshConnectorsFromBridge()
            }.onFailure { err ->
                val isDns = err is java.net.UnknownHostException ||
                    err.cause is java.net.UnknownHostException ||
                    (err.message?.contains("Unable to resolve host", ignoreCase = true) == true)
                val friendly = if (isDns) {
                    "Bridge URL is not deployed yet ($candidateUrl). Tap '1-Click Cloudflare Deploy' guide below or paste your deployed workers.dev URL."
                } else {
                    "Could not reach Bridge (${err.message ?: "offline"}). Check internet or your Cloudflare Workers URL."
                }
                settings.setMcpBridgeEnabled(false)
                _uiState.update {
                    it.copy(
                        isTestingBridge = false,
                        bridgeReachable = false,
                        bridgeEnabled = false,
                        connectionState = McpConnectionState.DISCONNECTED,
                        bridgeTestMessage = null,
                        errorMessage = friendly
                    )
                }
            }
        }
    }

    fun selectDefaultConnector(connectorId: String) {
        scope.launch {
            settings.setMcpDefaultConnectorId(connectorId)
            _uiState.update { it.copy(defaultConnectorId = connectorId) }
        }
    }

    fun addOrUpdateCustomApi(
        name: String,
        description: String,
        apiHost: String,
        authMethod: CustomApiAuthMethod,
        headerName: String,
        rawToken: String,
        useInMyChats: Boolean
    ): Result<CustomApiProfile> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("API Name is required."))
        }
        val hostResult = CustomApiProfile.normalizeAndValidateHttpsHost(apiHost)
        val validHost = hostResult.getOrElse { return Result.failure(it) }
        val cleanToken = rawToken.trim()
        if (cleanToken.isBlank()) {
            return Result.failure(IllegalArgumentException("API Token / Key is required."))
        }

        val salt = _uiState.value.deviceId.ifBlank { "navai_zero_pii_v130" }
        val profile = CustomApiProfile(
            id = "capi_${randomHex(6)}",
            name = cleanName,
            description = description.trim(),
            apiHost = validHost,
            authMethod = authMethod,
            headerName = headerName.trim().ifBlank { "Authorization" },
            obfuscatedToken = CustomApiProfile.obfuscateToken(cleanToken, salt),
            tokenPreview = CustomApiProfile.maskTokenPreview(cleanToken),
            useInMyChats = useInMyChats
        )
        val updated = listOf(profile) + _uiState.value.customApis
        _uiState.update { it.copy(customApis = updated, errorMessage = null) }
        scope.launch {
            settings.saveMcpCustomApisJson(CustomApiProfile.encodeList(updated))
        }
        return Result.success(profile)
    }

    fun toggleCustomApiUseInChats(id: String, enabled: Boolean) {
        val updated = _uiState.value.customApis.map {
            if (it.id == id) it.copy(useInMyChats = enabled) else it
        }
        _uiState.update { it.copy(customApis = updated) }
        scope.launch { settings.saveMcpCustomApisJson(CustomApiProfile.encodeList(updated)) }
    }

    fun deleteCustomApi(id: String) {
        val updated = _uiState.value.customApis.filterNot { it.id == id }
        _uiState.update { it.copy(customApis = updated) }
        scope.launch { settings.saveMcpCustomApisJson(CustomApiProfile.encodeList(updated)) }
    }

    fun testCustomApi(id: String, onResult: (ok: Boolean, message: String) -> Unit) {
        val api = _uiState.value.customApis.firstOrNull { it.id == id }
        if (api == null) {
            onResult(false, "Custom API profile not found")
            return
        }
        scope.launch {
            val salt = _uiState.value.deviceId.ifBlank { "navai_zero_pii_v130" }
            val token = CustomApiProfile.deobfuscateToken(api.obfuscatedToken, salt)
            val outcome = relayClient.testCustomApiEndpoint(
                apiHost = api.apiHost,
                authMethod = api.authMethod,
                headerName = api.headerName,
                rawToken = token
            )
            outcome.onSuccess { msg ->
                onResult(true, "${api.name}: $msg")
            }.onFailure { err ->
                onResult(false, "${api.name}: ${err.message ?: "Host unreachable"}")
            }
        }
    }

    fun connectPermanentBridge(customBridgeUrl: String? = null) {
        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = (customBridgeUrl?.trim().takeUnless { it.isNullOrBlank() })
                ?: prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            val activeTab = tabManager.state.value.activeTab
            val host = activeTab?.let { UrlUtils.extractDisplayHost(it.url) }.orEmpty()

            settings.setMcpBridgeEnabled(true)
            _uiState.update {
                it.copy(
                    bridgeEnabled = true,
                    deviceId = deviceId,
                    relayBaseUrl = bridgeUrl,
                    connectionState = McpConnectionState.CONNECTING,
                    authorizedTabId = activeTab?.id,
                    authorizedTabTitle = activeTab?.title?.ifBlank { host }.orEmpty(),
                    authorizedTabHost = host,
                    liveActionMessage = "Connecting to Live AI Bridge...",
                    errorMessage = null
                )
            }
            relayClient.connectWithDevice(bridgeUrl, deviceId, deviceSecret)
        }
    }

    fun connectLiveRelay(relayBaseUrl: String, deviceKey: String? = null) {
        if (deviceKey.isNullOrBlank()) {
            connectPermanentBridge(relayBaseUrl)
            return
        }
        val activeTab = tabManager.state.value.activeTab
        val host = activeTab?.let { UrlUtils.extractDisplayHost(it.url) }.orEmpty()
        _uiState.update {
            it.copy(
                connectionState = McpConnectionState.CONNECTING,
                relayBaseUrl = relayBaseUrl.trim(),
                authorizedTabId = activeTab?.id,
                authorizedTabTitle = activeTab?.title?.ifBlank { host }.orEmpty(),
                authorizedTabHost = host,
                liveActionMessage = "Connecting Universal AI Bridge...",
                errorMessage = null,
                humanPause = null
            )
        }
        relayClient.connect(relayBaseUrl, deviceKey)
    }

    fun toggleBridgeEnabled(enabled: Boolean) {
        scope.launch {
            settings.setMcpBridgeEnabled(enabled)
        }
        _uiState.update { it.copy(bridgeEnabled = enabled) }
        if (enabled) {
            connectPermanentBridge()
        } else {
            emergencyStop()
        }
    }

    /**
     * Generates a real backend-synced Connector on the Zero-Firebase Cloudflare SQLite Bridge.
     * Never invents phantom local/offline credentials when the bridge URL is unreachable.
     */
    fun generatePermanentConnector(label: String, modelHint: String) {
        val cleanLabel = label.trim().ifBlank { "Universal AI Connector" }
        val cleanHint = modelHint.trim().ifBlank { "Universal AI" }

        scope.launch {
            _uiState.update { it.copy(isGeneratingConnector = true, errorMessage = null) }
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()

            val remoteResult = relayClient.createConnectorOnBridge(
                bridgeBaseUrl = bridgeUrl,
                deviceId = deviceId,
                deviceSecret = deviceSecret,
                label = cleanLabel,
                modelHint = cleanHint
            )

            val connector = remoteResult.getOrElse { err ->
                val isDns = err is java.net.UnknownHostException ||
                    err.cause is java.net.UnknownHostException ||
                    (err.message?.contains("Unable to resolve host", ignoreCase = true) == true)
                val friendlyMsg = if (isDns) {
                    "Your Cloudflare Bridge ($bridgeUrl) is not live yet. Run the 1-Click GitHub 'Deploy Cloudflare Bridge' workflow once, paste your workers.dev URL above, tap 'Connect & Test Bridge', then tap 'Generate Connector'."
                } else {
                    "Bridge unavailable (${err.message ?: "offline"}). Connect your live Cloudflare Bridge URL first, then tap 'Generate Connector'."
                }
                _uiState.update {
                    it.copy(
                        isGeneratingConnector = false,
                        bridgeReachable = false,
                        errorMessage = friendlyMsg
                    )
                }
                return@launch
            }

            val updatedList = listOf(connector) + _uiState.value.connectors.filterNot { it.id == connector.id }
            settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(updatedList))
            settings.setMcpBridgeEnabled(true)

            _uiState.update {
                it.copy(
                    isGeneratingConnector = false,
                    bridgeReachable = true,
                    bridgeEnabled = true,
                    relayBaseUrl = bridgeUrl,
                    connectors = updatedList,
                    latestGeneratedConnector = connector,
                    errorMessage = null
                )
            }

            connectPermanentBridge(bridgeUrl)
        }
    }

    fun refreshConnectorsFromBridge() {
        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            _uiState.update { it.copy(relayBaseUrl = bridgeUrl, deviceId = deviceId) }

            val res = relayClient.listConnectorsOnBridge(bridgeUrl, deviceId, deviceSecret)
            res.onSuccess { snapshot ->
                val localById = _uiState.value.connectors.associateBy { it.id }
                val merged = snapshot.connectors.map { remote ->
                    val existing = localById[remote.id]
                    val withLocalSecrets = if (existing != null) {
                        remote.copy(
                            bearerToken = remote.bearerToken.ifBlank { existing.bearerToken },
                            oauthClientId = remote.oauthClientId.ifBlank { existing.oauthClientId },
                            oauthClientSecret = remote.oauthClientSecret.ifBlank { existing.oauthClientSecret }
                        )
                    } else {
                        remote
                    }
                    McpProtocolHelper.hydrateConnectorUrls(bridgeUrl, withLocalSecrets)
                }
                settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(merged))
                _uiState.update {
                    it.copy(
                        connectors = merged,
                        dailyQuotaUsed = snapshot.dailyQuotaUsed,
                        dailyQuotaLimit = snapshot.dailyQuotaLimit
                    )
                }
            }
        }
    }

    /**
     * Rotates Bearer Token immediately on the bridge (old Bearer & OAuth tokens return 401 instantly).
     */
    fun rotateConnectorToken(connectorId: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            val res = relayClient.rotateConnectorOnBridge(bridgeUrl, deviceId, deviceSecret, connectorId)
            res.onSuccess { rotated ->
                val updated = _uiState.value.connectors.map { c ->
                    if (c.id == connectorId) {
                        McpProtocolHelper.hydrateConnectorUrls(
                            bridgeUrl,
                            c.copy(
                                bearerToken = rotated.bearerToken,
                                tokenPrefix = rotated.tokenPrefix,
                                mcpUrlWithKey = rotated.mcpUrlWithKey
                            )
                        )
                    } else {
                        c
                    }
                }
                settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(updated))
                _uiState.update { state ->
                    state.copy(
                        connectors = updated,
                        latestGeneratedConnector = if (state.latestGeneratedConnector?.id == connectorId) {
                            updated.firstOrNull { it.id == connectorId }
                        } else {
                            state.latestGeneratedConnector
                        },
                        errorMessage = null
                    )
                }
                onResult(true, "Bearer Token rotated! Old tokens revoked immediately.")
            }.onFailure { err ->
                val msg = err.message ?: "Unable to rotate token (bridge offline)"
                _uiState.update { it.copy(errorMessage = msg) }
                onResult(false, msg)
            }
        }
    }

    fun renameConnector(connectorId: String, newLabel: String) {
        val clean = newLabel.trim().take(60)
        if (clean.isBlank()) return

        val updated = _uiState.value.connectors.map { c ->
            if (c.id == connectorId) c.copy(label = clean) else c
        }
        _uiState.update {
            it.copy(
                connectors = updated,
                latestGeneratedConnector = if (it.latestGeneratedConnector?.id == connectorId) {
                    it.latestGeneratedConnector.copy(label = clean)
                } else {
                    it.latestGeneratedConnector
                }
            )
        }
        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(updated))
            relayClient.renameConnectorOnBridge(bridgeUrl, deviceId, deviceSecret, connectorId, clean)
        }
    }

    /**
     * Instant Permanent Terminate & Remove:
     * Immediately removes connector locally + hard-deletes connector, Bearer token, and OAuth tokens on bridge (HTTP 401 forever).
     */
    fun terminateConnector(connectorId: String) {
        val updated = _uiState.value.connectors.filterNot { it.id == connectorId }
        val clearedDefault = _uiState.value.defaultConnectorId == connectorId
        _uiState.update { state ->
            state.copy(
                connectors = updated,
                defaultConnectorId = if (clearedDefault) "" else state.defaultConnectorId,
                latestGeneratedConnector = if (state.latestGeneratedConnector?.id == connectorId) {
                    updated.firstOrNull { it.isActive }
                } else {
                    state.latestGeneratedConnector
                }
            )
        }

        scope.launch {
            val prefs = settings.preferencesFlow.first()
            val bridgeUrl = prefs.effectiveMcpBridgeUrl
            val (deviceId, deviceSecret) = settings.ensureDeviceIdentity()
            if (clearedDefault) {
                settings.setMcpDefaultConnectorId("")
            }
            settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(updated))
            relayClient.terminateConnectorOnBridge(bridgeUrl, deviceId, deviceSecret, connectorId)
        }

        if (updated.none { it.isActive }) {
            emergencyStop()
        }
    }

    fun deleteRevokedConnectorFromList(connectorId: String) {
        val updated = _uiState.value.connectors.filterNot { it.id == connectorId }
        _uiState.update { it.copy(connectors = updated) }
        scope.launch {
            settings.saveMcpConnectorsJson(SavedAiConnector.encodeList(updated))
        }
    }

    fun onActiveTabObserved(tab: BrowserTab?) {
        val state = _uiState.value
        if (!state.isSessionActive || tab == null) return

        val guard = SensitiveDomainGuard.evaluateTabAccess(
            url = tab.url,
            isIncognito = tab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (guard is DomainGuardResult.Blocked) {
            if (state.connectionState == McpConnectionState.CONNECTED || state.isZeroMcpRunning) {
                _uiState.update {
                    it.copy(
                        liveActionMessage = "Safety Shield Active: ${guard.reason}",
                        authorizedTabTitle = tab.title,
                        authorizedTabHost = UrlUtils.extractDisplayHost(tab.url)
                    )
                }
            }
            return
        }

        _uiState.update {
            it.copy(
                authorizedTabId = tab.id,
                authorizedTabTitle = tab.title.ifBlank { UrlUtils.extractDisplayHost(tab.url) },
                authorizedTabHost = UrlUtils.extractDisplayHost(tab.url)
            )
        }
    }

    fun resumeAfterHumanStep() {
        val activeTab = tabManager.state.value.activeTab
        if (activeTab != null) {
            val guard = SensitiveDomainGuard.evaluateTabAccess(
                url = activeTab.url,
                isIncognito = activeTab.isIncognito,
                customBlockedDomains = customBlockedDomainsProvider()
            )
            if (guard is DomainGuardResult.Blocked) {
                emergencyStop(blockedReason = guard.reason)
                return
            }
            _uiState.update {
                it.copy(
                    authorizedTabId = activeTab.id,
                    authorizedTabTitle = activeTab.title,
                    authorizedTabHost = UrlUtils.extractDisplayHost(activeTab.url)
                )
            }
        }

        _uiState.update {
            it.copy(
                connectionState = if (it.bridgeEnabled) {
                    McpConnectionState.CONNECTED
                } else {
                    it.connectionState
                },
                humanPause = null,
                liveActionMessage = "Resuming AI automation..."
            )
        }
        scope.launch {
            domBridgeController.clearAllHighlights(tabManager.getActiveWebView())
        }
        humanPauseDeferred?.complete(true)
        humanPauseDeferred = null
    }

    /**
     * 1-Tap Red Emergency STOP (<100ms cancellation, highlight wipe, service stop, socket close).
     */
    fun emergencyStop(blockedReason: String? = null) {
        humanPauseDeferred?.complete(false)
        humanPauseDeferred = null

        activeToolJob?.cancel()
        activeToolJob = null
        zeroMcpJob?.cancel()
        zeroMcpJob = null

        relayClient.revokeAndDisconnect()
        McpKeepAliveService.stop(context)

        val currentWebView = tabManager.getActiveWebView()
        scope.launch(Dispatchers.Main) {
            domBridgeController.clearAllHighlights(currentWebView)
        }

        _uiState.update {
            it.copy(
                connectionState = if (blockedReason != null) {
                    McpConnectionState.BLOCKED
                } else {
                    McpConnectionState.DISCONNECTED
                },
                pairingCode = "",
                sessionToken = "",
                mcpEndpointUrl = "",
                liveActionMessage = "",
                humanPause = null,
                errorMessage = blockedReason,
                isZeroMcpRunning = false,
                zeroMcpStatus = if (blockedReason != null) blockedReason else "Stopped safely."
            )
        }
    }

    suspend fun buildZeroMcpPromptForActiveTab(): Result<String> {
        val activeTab = tabManager.state.value.activeTab
            ?: return Result.failure(IllegalStateException("No active tab open."))

        val guard = SensitiveDomainGuard.evaluateTabAccess(
            url = activeTab.url,
            isIncognito = activeTab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (guard is DomainGuardResult.Blocked) {
            return Result.failure(SecurityException(guard.reason))
        }

        if (UrlUtils.isHomeUrl(activeTab.url)) {
            return Result.failure(IllegalStateException("कृपया पहले कोई सरकारी या फॉर्म वेबसाइट खोलें (Please open a form webpage first)."))
        }

        val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
            ?: return Result.failure(IllegalStateException("Web page is not ready yet."))

        val snapshot = domBridgeController.getScreenState(webView)
        if (!snapshot.optBoolean("ok", false)) {
            return Result.failure(IllegalStateException(snapshot.optString("error", "Could not read form fields.")))
        }

        val prompt = ZeroMcpJsonRunner.buildCopyPrompt(
            pageTitle = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
            pageUrl = activeTab.url,
            snapshotJson = snapshot.toString(2)
        )
        _uiState.update {
            it.copy(zeroMcpStatus = "Prompt copied! Paste into Sarvam, ChatGPT, Claude, or Gemini.")
        }
        return Result.success(prompt)
    }

    fun runZeroMcpActionPlan(rawAiText: String) {
        val activeTab = tabManager.state.value.activeTab
        if (activeTab == null || UrlUtils.isHomeUrl(activeTab.url)) {
            _uiState.update { it.copy(zeroMcpStatus = "Please open a webpage form before applying AI JSON.") }
            return
        }

        val guard = SensitiveDomainGuard.evaluateTabAccess(
            url = activeTab.url,
            isIncognito = activeTab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (guard is DomainGuardResult.Blocked) {
            _uiState.update {
                it.copy(connectionState = McpConnectionState.BLOCKED, errorMessage = guard.reason)
            }
            return
        }

        val parsedResult = ZeroMcpJsonRunner.parseAiActionPlan(rawAiText)
        val summary = parsedResult.getOrElse { err ->
            _uiState.update { it.copy(zeroMcpStatus = err.message ?: "Invalid AI JSON format.") }
            return
        }

        zeroMcpJob?.cancel()
        zeroMcpJob = scope.launch {
            _uiState.update {
                it.copy(
                    isZeroMcpRunning = true,
                    authorizedTabId = activeTab.id,
                    authorizedTabTitle = activeTab.title,
                    authorizedTabHost = UrlUtils.extractDisplayHost(activeTab.url),
                    liveActionMessage = "Zero-MCP Auto-Fill शुरू हो रहा है (${summary.actions.size} steps)...",
                    errorMessage = null,
                    zeroMcpStatus = null
                )
            }

            val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
            if (webView == null) {
                _uiState.update { it.copy(isZeroMcpRunning = false, zeroMcpStatus = "WebView unavailable.") }
                return@launch
            }

            var completed = 0
            for (action in summary.actions) {
                when (action) {
                    is ZeroMcpAction.Fill -> {
                        _uiState.update { it.copy(liveActionMessage = "AI भर रहा है: ${action.id}") }
                        val arr = JSONArray().put(
                            JSONObject().put("navaiId", action.id).put("value", action.value)
                        )
                        val res = domBridgeController.fillPageBatch(webView, arr)
                        if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                            val pauseObj = res.optJSONObject("pause")
                            val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                            val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                            val resumed = awaitHumanStep(webView, reason, msg, pauseObj?.optString("targetNavaiId") ?: action.id)
                            if (!resumed) return@launch
                        }
                        completed++
                    }

                    is ZeroMcpAction.Select -> {
                        _uiState.update { it.copy(liveActionMessage = "AI चुन रहा है: ${action.option}") }
                        domBridgeController.selectDropdown(
                            webView = webView,
                            id = action.id,
                            optionTextOrValue = action.option,
                            waitForCascadeMs = action.waitForCascadeMs
                        )
                        completed++
                    }

                    is ZeroMcpAction.Click -> {
                        _uiState.update {
                            it.copy(liveActionMessage = "AI क्लिक कर रहा है: ${action.label.ifBlank { action.id }}")
                        }
                        val res = domBridgeController.clickElement(webView, action.id)
                        if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                            val pauseObj = res.optJSONObject("pause")
                            val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                            val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                            val resumed = awaitHumanStep(
                                webView = webView,
                                reason = reason,
                                message = msg,
                                fieldId = pauseObj?.optString("targetNavaiId") ?: action.id
                            )
                            if (!resumed) return@launch
                        }
                        completed++
                    }

                    is ZeroMcpAction.Pause -> {
                        val resumed = awaitHumanStep(
                            webView = webView,
                            reason = action.reason,
                            message = action.message,
                            fieldId = action.fieldId
                        )
                        if (!resumed) return@launch
                        completed++
                    }
                }
                delay(120L)
            }

            domBridgeController.clearAllHighlights(webView)
            _uiState.update {
                it.copy(
                    isZeroMcpRunning = false,
                    liveActionMessage = "",
                    zeroMcpStatus = "Completed $completed AI steps safely. Please review before submitting."
                )
            }
        }
    }

    private fun handleIncomingToolCall(requestId: String, toolName: String, args: JSONObject) {
        activeToolJob = scope.launch {
            val responsePayload = executeMcpTool(toolName, args)
            val ok = responsePayload.optBoolean("ok", true)
            val envelope = McpProtocolHelper.buildToolResultEnvelope(requestId, ok, responsePayload)
            relayClient.sendToolResult(envelope)
            _uiState.update { it.copy(dailyQuotaUsed = it.dailyQuotaUsed + 1) }
        }
    }

    private suspend fun executeMcpTool(rawToolName: String, args: JSONObject): JSONObject {
        val toolName = McpToolNames.resolve(rawToolName)
            ?: return JSONObject().put("ok", false).put("error", "Unknown MCP tool: $rawToolName")

        val activeTab = tabManager.state.value.activeTab
            ?: return JSONObject().put("ok", false).put("error", "No active tab")

        val currentGuard = SensitiveDomainGuard.evaluateTabAccess(
            url = activeTab.url,
            isIncognito = activeTab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        val tabControlTools = setOf(
            McpToolNames.OPEN_URL,
            McpToolNames.NAVIGATE_BACK_FORWARD,
            McpToolNames.RELOAD_PAGE,
            McpToolNames.LIST_TABS,
            McpToolNames.OPEN_TAB,
            McpToolNames.SWITCH_TAB,
            McpToolNames.CLOSE_TAB,
            McpToolNames.CLOSE_DUPLICATE_TABS,
            McpToolNames.LEGACY_NAVIGATE_CONTROLS,
            McpToolNames.GET_BRIDGE_HEALTH
        )
        if (currentGuard is DomainGuardResult.Blocked && toolName !in tabControlTools) {
            return JSONObject().put("ok", false).put("error", currentGuard.reason)
        }

        return when (toolName) {
            McpToolNames.GET_BRIDGE_HEALTH -> {
                val st = _uiState.value
                JSONObject()
                    .put("ok", true)
                    .put("version", "1.4.0")
                    .put("toolsCount", 32)
                    .put("connectionState", st.connectionState.name)
                    .put("dailyQuotaUsed", st.dailyQuotaUsed)
                    .put("dailyQuotaLimit", st.dailyQuotaLimit)
                    .put("openTabsCount", tabManager.state.value.tabs.count { !it.isIncognito })
            }

            McpToolNames.GET_SCREEN_STATE -> {
                if (UrlUtils.isHomeUrl(activeTab.url)) {
                    JSONObject()
                        .put("ok", true)
                        .put("tabId", activeTab.id)
                        .put("title", activeTab.title)
                        .put("url", activeTab.url)
                        .put("isHomePage", true)
                        .put("message", "Active tab is on NavAI Start Page. Call navai_open_url to open a website.")
                } else {
                    val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                        ?: return JSONObject().put("ok", false).put("error", "WebView not ready")
                    _uiState.update { it.copy(liveActionMessage = "Reading active page layout") }
                    val includeButtons = args.optBoolean("includeButtons", true)
                    val maxTextChars = args.optInt("maxTextChars", 1600)
                    domBridgeController.getScreenState(webView, includeButtons, maxTextChars).apply {
                        put("tabId", activeTab.id)
                        put("isLoading", activeTab.isLoading)
                        put("isDesktopMode", activeTab.isDesktopMode)
                    }
                }
            }

            McpToolNames.OPEN_URL -> {
                val targetUrl = args.optString("url", "").trim()
                if (targetUrl.isBlank()) {
                    return JSONObject().put("ok", false).put("error", "url is required")
                }
                val normalized = if (targetUrl.startsWith("http://") || targetUrl.startsWith("https://")) {
                    targetUrl
                } else {
                    "https://$targetUrl"
                }
                val targetGuard = SensitiveDomainGuard.evaluateTabAccess(
                    url = normalized,
                    isIncognito = activeTab.isIncognito,
                    customBlockedDomains = customBlockedDomainsProvider()
                )
                if (targetGuard is DomainGuardResult.Blocked) {
                    return JSONObject().put("ok", false).put("error", targetGuard.reason)
                }

                val waitBudget = args.optLong("waitTimeoutMs", 8000L).coerceIn(1500L, 15_000L)
                _uiState.update { it.copy(liveActionMessage = "Opening ${UrlUtils.extractDisplayHost(normalized)}") }
                withContext(Dispatchers.Main) {
                    tabManager.loadUrlInTab(activeTab.id, normalized)
                }
                delay(700L)
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                val screenState = if (webView != null) {
                    domBridgeController.waitForPageLoad(webView, waitBudget)
                } else {
                    JSONObject().put("ok", true)
                }
                JSONObject()
                    .put("ok", true)
                    .put("navigatedTo", normalized)
                    .put("host", UrlUtils.extractDisplayHost(normalized))
                    .put("screenState", screenState)
            }

            McpToolNames.NAVIGATE_BACK_FORWARD -> {
                val dir = args.optString("direction", "back").trim().lowercase()
                if (dir == "forward") {
                    _uiState.update { it.copy(liveActionMessage = "Going forward") }
                    withContext(Dispatchers.Main) { tabManager.goForwardInActiveTab() }
                    JSONObject().put("ok", true).put("direction", "forward")
                } else {
                    _uiState.update { it.copy(liveActionMessage = "Going back") }
                    val moved = withContext(Dispatchers.Main) { tabManager.goBackInActiveTab() }
                    JSONObject().put("ok", true).put("direction", "back").put("navigated", moved)
                }
            }

            McpToolNames.RELOAD_PAGE -> {
                _uiState.update { it.copy(liveActionMessage = "Reloading active page") }
                withContext(Dispatchers.Main) { tabManager.reloadOrStopActiveTab() }
                delay(700L)
                val wv = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                val screen = wv?.let { domBridgeController.waitForPageLoad(it, 8000L) }
                JSONObject().put("ok", true).put("reloaded", true).apply {
                    if (screen != null) put("screenState", screen)
                }
            }

            McpToolNames.LIST_TABS -> {
                val nonIncognito = tabManager.state.value.tabs.filterNot { it.isIncognito }
                val arr = JSONArray()
                for (t in nonIncognito) {
                    arr.put(
                        JSONObject()
                            .put("tabId", t.id)
                            .put("title", t.title)
                            .put("url", t.url)
                            .put("active", t.id == activeTab.id)
                    )
                }
                JSONObject().put("ok", true).put("tabs", arr)
            }

            McpToolNames.OPEN_TAB -> {
                val rawUrl = args.optString("url", "").trim()
                val safeUrl = if (rawUrl.isNotBlank()) {
                    val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
                    val guard = SensitiveDomainGuard.evaluateTabAccess(normalized, false, customBlockedDomainsProvider())
                    if (guard is DomainGuardResult.Blocked) {
                        return JSONObject().put("ok", false).put("error", guard.reason)
                    }
                    normalized
                } else {
                    BrandConfig.HOME_URI
                }
                _uiState.update { it.copy(liveActionMessage = "Opening new browser tab") }
                val created = withContext(Dispatchers.Main) { tabManager.createNewTab(url = safeUrl, isIncognito = false) }
                JSONObject().put("ok", true).put("tabId", created.id).put("url", created.url)
            }

            McpToolNames.SWITCH_TAB -> {
                val targetId = args.optString("tabId", "").trim()
                val target = tabManager.state.value.tabs.firstOrNull { it.id == targetId && !it.isIncognito }
                    ?: return JSONObject().put("ok", false).put("error", "Non-incognito tab not found: $targetId")
                _uiState.update { it.copy(liveActionMessage = "Switching tab") }
                withContext(Dispatchers.Main) { tabManager.selectTab(target.id) }
                JSONObject().put("ok", true).put("switchedTo", target.id).put("title", target.title)
            }

            McpToolNames.CLOSE_TAB -> {
                val targetId = args.optString("tabId", "").trim().ifBlank { activeTab.id }
                val target = tabManager.state.value.tabs.firstOrNull { it.id == targetId && !it.isIncognito }
                    ?: return JSONObject().put("ok", false).put("error", "Tab not found: $targetId")
                _uiState.update { it.copy(liveActionMessage = "Closing tab") }
                withContext(Dispatchers.Main) { tabManager.closeTab(target.id) }
                JSONObject().put("ok", true).put("closedTabId", target.id)
            }

            McpToolNames.CLOSE_DUPLICATE_TABS -> {
                val nonIncognito = tabManager.state.value.tabs.filterNot { it.isIncognito }
                val seenUrls = mutableSetOf<String>()
                val toClose = mutableListOf<String>()
                for (t in nonIncognito) {
                    val key = t.url.trim().lowercase()
                    if (key.isNotBlank() && !seenUrls.add(key)) {
                        toClose.add(t.id)
                    }
                }
                _uiState.update { it.copy(liveActionMessage = "Cleaning duplicate tabs") }
                withContext(Dispatchers.Main) {
                    for (id in toClose) {
                        tabManager.closeTab(id)
                    }
                }
                JSONObject().put("ok", true).put("closedCount", toClose.size)
            }

            McpToolNames.FILL_FORM_STEPS -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val fields = args.optJSONArray("fields") ?: args.optJSONArray("steps") ?: args.optJSONArray("entries")
                val count = fields?.length() ?: 0
                _uiState.update { it.copy(liveActionMessage = if (count > 0) "Filling $count form fields" else "Filling form fields") }
                val res = domBridgeController.invokeBridgeTool(webView, toolName, args)
                if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                    val pauseObj = res.optJSONObject("pause")
                    val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                    val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                    val targetId = pauseObj?.optString("targetNavaiId")?.ifBlank { null }
                    val resumed = awaitHumanStep(webView, reason, msg, targetId)
                    res.put("resumedByUser", resumed)
                }
                res
            }

            McpToolNames.SELECT_OPTION -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val opt = args.optString("valueOrLabel", args.optString("optionTextOrValue", args.optString("option", "")))
                _uiState.update { it.copy(liveActionMessage = if (opt.isNotBlank()) "Selecting $opt" else "Selecting dropdown option") }
                domBridgeController.invokeBridgeTool(webView, toolName, args)
            }

            McpToolNames.CLICK_TARGET -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val id = args.optString("navaiId", args.optString("id", ""))
                val textHint = args.optString("textMatch", args.optString("label", "")).trim()
                val waitNavMs = args.optLong("waitForNavigationMs", 6000L).coerceIn(500L, 10_000L)
                val beforeUrl = activeTab.url

                _uiState.update {
                    it.copy(
                        liveActionMessage = if (textHint.isNotBlank()) "Clicking $textHint" else "Clicking target element"
                    )
                }
                val res = domBridgeController.invokeBridgeTool(webView, toolName, args)
                if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                    val pauseObj = res.optJSONObject("pause")
                    val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                    val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                    val resumed = awaitHumanStep(webView, reason, msg, id.ifBlank { null })
                    res.put("resumedByUser", resumed)
                    return res
                }

                if (res.optBoolean("clicked", false)) {
                    delay(650L)
                    val currentWebView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    if (currentWebView != null) {
                        val afterUrl = tabManager.state.value.activeTab?.url.orEmpty()
                        val screen = if (afterUrl != beforeUrl || tabManager.state.value.activeTab?.isLoading == true) {
                            domBridgeController.waitForPageLoad(currentWebView, waitNavMs)
                        } else {
                            domBridgeController.getScreenState(currentWebView)
                        }
                        res.put("screenState", screen)
                    }
                }
                res
            }

            McpToolNames.EXECUTE_STEP_PLAN -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val clickNextId = args.optString("clickNextId", "").ifBlank { null }

                _uiState.update { it.copy(liveActionMessage = "Running multi-step page plan") }
                val wfRes = domBridgeController.invokeBridgeTool(webView, toolName, args, 20_000L)
                if (wfRes.optBoolean("requiresHumanPause", false) || wfRes.optBoolean("pausedForHuman", false)) {
                    val pauseObj = wfRes.optJSONObject("pause")
                    val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: wfRes.optString("pauseReason"))
                    val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                    val targetId = pauseObj?.optString("targetNavaiId")?.ifBlank { null }
                    val resumed = awaitHumanStep(webView, reason, msg, targetId)
                    wfRes.put("resumedByUser", resumed)
                }

                if (clickNextId != null && !wfRes.optBoolean("requiresHumanPause", false)) {
                    delay(700L)
                    val freshWv = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    if (freshWv != null) {
                        wfRes.put("nextScreenState", domBridgeController.waitForPageLoad(freshWv, 8000L))
                    }
                }
                wfRes
            }

            McpToolNames.SCROLL_PAGE -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val dir = args.optString("direction", "down")
                _uiState.update { it.copy(liveActionMessage = "Scrolling page $dir") }
                domBridgeController.invokeBridgeTool(webView, toolName, args)
            }

            McpToolNames.LEGACY_NAVIGATE_CONTROLS -> {
                val action = args.optString("action", "").trim().lowercase()
                when (action) {
                    "back" -> executeMcpTool(McpToolNames.NAVIGATE_BACK_FORWARD, JSONObject().put("direction", "back"))
                    "forward" -> executeMcpTool(McpToolNames.NAVIGATE_BACK_FORWARD, JSONObject().put("direction", "forward"))
                    "reload" -> executeMcpTool(McpToolNames.RELOAD_PAGE, JSONObject())
                    "list_tabs" -> executeMcpTool(McpToolNames.LIST_TABS, JSONObject())
                    "switch_tab" -> executeMcpTool(McpToolNames.SWITCH_TAB, args)
                    "new_tab" -> executeMcpTool(McpToolNames.OPEN_TAB, args)
                    else -> JSONObject().put("ok", false).put("error", "Unsupported navigate action: $action")
                }
            }

            McpToolNames.WAIT_FOR_CONDITION -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val condition = args.optString("condition", "page_load").trim().lowercase()
                val timeoutMs = args.optLong("timeoutMs", 10_000L)
                _uiState.update { it.copy(liveActionMessage = "Waiting for page update") }
                if (condition == "page_load" || condition.isBlank()) {
                    domBridgeController.waitForPageLoad(webView, timeoutMs)
                } else {
                    domBridgeController.invokeBridgeTool(webView, toolName, args, timeoutMs + 2000L)
                }
            }

            McpToolNames.REQUEST_HUMAN_STEP -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                val reason = SafetyPauseReason.fromRaw(args.optString("reason", "USER_REVIEW"))
                val message = args.optString("message", "").ifBlank { reason.defaultHindiEnglishPrompt }
                val fieldId = args.optString("targetNavaiId", args.optString("fieldId", "")).ifBlank { null }
                val resumed = awaitHumanStep(webView, reason, message, fieldId)
                JSONObject()
                    .put("ok", resumed)
                    .put("resumed", resumed)
                    .put("reason", reason.name)
            }

            // All remaining 32-tool DOM primitives delegated directly to navai_dom_bridge.js v1.4.0 invoke()
            McpToolNames.READ_VIEWPORT,
            McpToolNames.READ_FULL_PAGE,
            McpToolNames.EXTRACT_TABLE,
            McpToolNames.EXTRACT_CARDS,
            McpToolNames.EXTRACT_LINKS_AND_MEDIA,
            McpToolNames.READ_PDF_OR_CANVAS,
            McpToolNames.GET_PAGE_DIFF,
            McpToolNames.SCROLL_TO_ELEMENT,
            McpToolNames.TYPE_TEXT,
            McpToolNames.SET_DATE_OR_SLIDER,
            McpToolNames.PRESS_KEY,
            McpToolNames.CONTROL_MEDIA,
            McpToolNames.FIND_IN_PAGE,
            McpToolNames.GET_CLOCK_AND_LOCALE,
            McpToolNames.CLEAR_HIGHLIGHTS -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val label = when (toolName) {
                    McpToolNames.READ_VIEWPORT -> "Reading visible screen text"
                    McpToolNames.READ_FULL_PAGE -> "Reading full page content"
                    McpToolNames.EXTRACT_TABLE -> "Extracting table rows"
                    McpToolNames.EXTRACT_CARDS -> "Scanning product and result cards"
                    McpToolNames.EXTRACT_LINKS_AND_MEDIA -> "Collecting links and media"
                    McpToolNames.READ_PDF_OR_CANVAS -> "Reading PDF and canvas labels"
                    McpToolNames.GET_PAGE_DIFF -> "Checking page updates"
                    McpToolNames.SCROLL_TO_ELEMENT -> "Scrolling target into view"
                    McpToolNames.TYPE_TEXT -> "Typing into input field"
                    McpToolNames.SET_DATE_OR_SLIDER -> "Setting date or slider"
                    McpToolNames.PRESS_KEY -> "Sending keyboard key"
                    McpToolNames.CONTROL_MEDIA -> "Controlling media playback"
                    McpToolNames.FIND_IN_PAGE -> "Finding text on page"
                    McpToolNames.GET_CLOCK_AND_LOCALE -> "Reading clock and locale"
                    McpToolNames.CLEAR_HIGHLIGHTS -> "Clearing visual highlights"
                    else -> "Executing browser action"
                }
                _uiState.update { it.copy(liveActionMessage = label) }
                val res = domBridgeController.invokeBridgeTool(webView, toolName, args)
                if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                    val pauseObj = res.optJSONObject("pause")
                    val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                    val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                    val targetId = pauseObj?.optString("targetNavaiId")?.ifBlank { null }
                    val resumed = awaitHumanStep(webView, reason, msg, targetId)
                    res.put("resumedByUser", resumed)
                }
                res
            }

            else -> JSONObject().put("ok", false).put("error", "Unsupported tool: $toolName")
        }
    }

    private suspend fun awaitHumanStep(
        webView: WebView?,
        reason: SafetyPauseReason,
        message: String,
        fieldId: String?
    ): Boolean {
        if (webView != null) {
            domBridgeController.highlightForHuman(webView, fieldId, message)
        }
        val deferred = CompletableDeferred<Boolean>()
        humanPauseDeferred = deferred
        _uiState.update {
            it.copy(
                connectionState = McpConnectionState.PAUSED_FOR_HUMAN,
                humanPause = HumanPauseRequest(reason = reason, message = message, fieldId = fieldId),
                liveActionMessage = "Paused for you: ${reason.name}"
            )
        }
        return deferred.await()
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun destroy() {
        McpKeepAliveService.onEmergencyStopRequested = null
        emergencyStop()
        relayClient.shutdown()
    }
}
