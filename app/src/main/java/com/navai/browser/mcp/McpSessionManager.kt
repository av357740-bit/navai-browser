package com.navai.browser.mcp

import android.content.Context
import android.webkit.WebView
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Central orchestrator for Phase 2 AI + MCP Live Browser Automation and Free Copy-Paste AI Mode.
 *
 * Security & Privacy Guarantees:
 * - Explicit single-tab consent (pauses if user switches away from authorized tab).
 * - Blocks Incognito tabs and sensitive banking/payment/UIDAI-auth domains.
 * - Strict Zero-PII: field values are never persisted to Room, DataStore, or logs.
 * - 1-tap Red Emergency STOP cancels active tasks, revokes relay token, stops Keep-Alive Service,
 *   and removes all page highlights in <100ms.
 */
class McpSessionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val tabManager: TabManager,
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
                    liveActionMessage = "AI MCP Connected • Waiting for command",
                    errorMessage = null
                )
            }
            val label = _uiState.value.authorizedTabHost.ifBlank { _uiState.value.authorizedTabTitle }
            McpKeepAliveService.start(context, label)
        },
        onToolCall = { requestId, toolName, args ->
            handleIncomingToolCall(requestId, toolName, args)
        },
        onConnectionStateChanged = { connected, note ->
            _uiState.update { state ->
                when {
                    connected -> state.copy(
                        connectionState = if (state.humanPause != null) {
                            McpConnectionState.PAUSED_FOR_HUMAN
                        } else {
                            McpConnectionState.CONNECTED
                        },
                        errorMessage = null
                    )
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
    }

    fun connectLiveRelay(relayBaseUrl: String, deviceKey: String? = null) {
        val activeTab = tabManager.state.value.activeTab
        if (activeTab == null) {
            _uiState.update { it.copy(errorMessage = "No active tab available.") }
            return
        }

        val guard = SensitiveDomainGuard.evaluateTabAccess(
            url = activeTab.url,
            isIncognito = activeTab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (guard is DomainGuardResult.Blocked) {
            _uiState.update {
                it.copy(
                    connectionState = McpConnectionState.BLOCKED,
                    errorMessage = guard.reason
                )
            }
            return
        }

        val host = UrlUtils.extractDisplayHost(activeTab.url)
        _uiState.update {
            it.copy(
                connectionState = McpConnectionState.CONNECTING,
                relayBaseUrl = relayBaseUrl.trim(),
                authorizedTabId = activeTab.id,
                authorizedTabTitle = activeTab.title.ifBlank { host },
                authorizedTabHost = host,
                liveActionMessage = "Connecting Universal AI Bridge...",
                errorMessage = null,
                humanPause = null
            )
        }
        relayClient.connect(relayBaseUrl, deviceKey)
    }

    /**
     * Called when the user switches tabs or navigates on the active tab.
     * Enforces single-tab consent and live sensitive-domain protection.
     */
    fun onActiveTabObserved(tab: BrowserTab?) {
        val state = _uiState.value
        if (!state.isSessionActive || tab == null) return

        val guard = SensitiveDomainGuard.evaluateTabAccess(
            url = tab.url,
            isIncognito = tab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (guard is DomainGuardResult.Blocked && tab.id == state.authorizedTabId) {
            emergencyStop(blockedReason = guard.reason)
            return
        }

        val authId = state.authorizedTabId
        if (authId != null && tab.id != authId && state.humanPause == null &&
            state.connectionState == McpConnectionState.CONNECTED
        ) {
            _uiState.update {
                it.copy(
                    connectionState = McpConnectionState.PAUSED_FOR_HUMAN,
                    humanPause = HumanPauseRequest(
                        reason = SafetyPauseReason.TAB_SWITCHED,
                        message = SafetyPauseReason.TAB_SWITCHED.defaultHindiEnglishPrompt
                    ),
                    liveActionMessage = "Paused: Tab switched"
                )
            }
        }
    }

    /**
     * User clicked "मैंने कर दिया — Resume AI" on the Human-in-the-Loop banner.
     */
    fun resumeAfterHumanStep() {
        val activeTab = tabManager.state.value.activeTab
        val currentPause = _uiState.value.humanPause
        if (currentPause?.reason == SafetyPauseReason.TAB_SWITCHED && activeTab != null) {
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
                connectionState = if (it.sessionToken.isNotBlank()) {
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
     * 1-Tap Red Emergency STOP (<100ms cancellation, token revoke, highlight wipe, service stop).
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
                authorizedTabId = null,
                liveActionMessage = "",
                humanPause = null,
                errorMessage = blockedReason,
                isZeroMcpRunning = false,
                zeroMcpStatus = if (blockedReason != null) blockedReason else "Stopped safely."
            )
        }
    }

    /**
     * Dual Mode (Free Copy-Paste AI Mode — Step 1):
     * Extracts clean form snapshot JSON from the active tab and builds a ready-to-paste prompt.
     */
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

        val snapshot = domBridgeController.getFormSnapshot(webView)
        if (!snapshot.optBoolean("ok", false)) {
            return Result.failure(IllegalStateException(snapshot.optString("error", "Could not read form fields.")))
        }

        val prompt = ZeroMcpJsonRunner.buildCopyPrompt(
            pageTitle = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
            pageUrl = activeTab.url,
            snapshotJson = snapshot.toString(2)
        )
        _uiState.update {
            it.copy(zeroMcpStatus = "Prompt copied! Paste into Claude, ChatGPT, Gemini or Sarvam.")
        }
        return Result.success(prompt)
    }

    /**
     * Dual Mode (Free Copy-Paste AI Mode — Step 2):
     * Parses AI JSON actions and executes them live on the active tab with full Safety Shield.
     */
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
                        val res = domBridgeController.fillFields(webView, arr)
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
                        _uiState.update {
                            it.copy(liveActionMessage = "AI चुन रहा है: ${action.option}")
                        }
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
        }
    }

    private suspend fun executeMcpTool(toolName: String, args: JSONObject): JSONObject {
        if (!McpProtocolHelper.isKnownTool(toolName)) {
            return JSONObject().put("ok", false).put("error", "Unknown MCP tool: $toolName")
        }

        val activeTab = tabManager.state.value.activeTab
            ?: return JSONObject().put("ok", false).put("error", "No active tab")

        // Enforce single-tab consent
        val authorizedId = _uiState.value.authorizedTabId
        if (authorizedId != null && activeTab.id != authorizedId) {
            return JSONObject()
                .put("ok", false)
                .put("pausedForHuman", true)
                .put("error", "User switched away from the authorized tab. Automation paused for safety.")
        }

        // Enforce domain + incognito safety shield
        val currentGuard = SensitiveDomainGuard.evaluateTabAccess(
            url = activeTab.url,
            isIncognito = activeTab.isIncognito,
            customBlockedDomains = customBlockedDomainsProvider()
        )
        if (currentGuard is DomainGuardResult.Blocked) {
            emergencyStop(blockedReason = currentGuard.reason)
            return JSONObject().put("ok", false).put("error", currentGuard.reason)
        }

        return when (toolName) {
            McpToolNames.GET_ACTIVE_TAB -> {
                JSONObject()
                    .put("ok", true)
                    .put("tabId", activeTab.id)
                    .put("title", activeTab.title)
                    .put("url", activeTab.url)
                    .put("host", UrlUtils.extractDisplayHost(activeTab.url))
                    .put("isLoading", activeTab.isLoading)
                    .put("isDesktopMode", activeTab.isDesktopMode)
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

                _uiState.update { it.copy(liveActionMessage = "AI खोल रहा है: ${UrlUtils.extractDisplayHost(normalized)}") }
                withContext(Dispatchers.Main) {
                    tabManager.loadUrlInTab(activeTab.id, normalized)
                }
                delay(800L)
                JSONObject()
                    .put("ok", true)
                    .put("navigatedTo", normalized)
                    .put("host", UrlUtils.extractDisplayHost(normalized))
            }

            McpToolNames.GET_FORM_SNAPSHOT -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "Active tab is on Speed Dial Home; open a webpage first.")
                _uiState.update { it.copy(liveActionMessage = "AI फॉर्म स्कैन कर रहा है (Reading fields)...") }
                domBridgeController.getFormSnapshot(webView)
            }

            McpToolNames.FILL_FIELDS -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val fields = args.optJSONArray("fields") ?: args.optJSONArray("entries") ?: JSONArray()
                _uiState.update { it.copy(liveActionMessage = "AI फॉर्म भर रहा है (${fields.length()} fields)...") }
                val res = domBridgeController.fillFields(webView, fields)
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

            McpToolNames.SELECT_DROPDOWN -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val id = args.optString("navaiId", args.optString("id", ""))
                val opt = args.optString("valueOrLabel", args.optString("optionTextOrValue", ""))
                val waitMs = args.optLong("waitMs", args.optLong("waitForCascadeMs", 4000L))
                _uiState.update { it.copy(liveActionMessage = "AI चुन रहा है: $opt") }
                domBridgeController.selectDropdown(webView, id, opt, waitMs)
            }

            McpToolNames.CLICK_ELEMENT -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val id = args.optString("navaiId", args.optString("id", ""))
                _uiState.update { it.copy(liveActionMessage = "AI बटन दबा रहा है...") }
                val res = domBridgeController.clickElement(webView, id)
                if (res.optBoolean("requiresHumanPause", false) || res.optBoolean("pausedForHuman", false)) {
                    val pauseObj = res.optJSONObject("pause")
                    val reason = SafetyPauseReason.fromRaw(pauseObj?.optString("reason") ?: res.optString("pauseReason"))
                    val msg = pauseObj?.optString("message").orEmpty().ifBlank { reason.defaultHindiEnglishPrompt }
                    val resumed = awaitHumanStep(webView, reason, msg, id)
                    res.put("resumedByUser", resumed)
                }
                res
            }

            McpToolNames.SCROLL_AND_READ -> {
                val webView = withContext(Dispatchers.Main) { tabManager.getActiveWebView() }
                    ?: return JSONObject().put("ok", false).put("error", "No webpage loaded")
                val dir = args.optString("direction", "down")
                val amount = args.optInt("amountPx", 520)
                _uiState.update { it.copy(liveActionMessage = "AI पेज पढ़ रहा है (Scrolling)...") }
                domBridgeController.scrollAndRead(webView, dir, amount)
            }

            McpToolNames.WAIT_FOR_HUMAN_STEP -> {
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

            else -> JSONObject().put("ok", false).put("error", "Unsupported tool")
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

    fun destroy() {
        McpKeepAliveService.onEmergencyStopRequested = null
        emergencyStop()
        relayClient.shutdown()
    }
}
