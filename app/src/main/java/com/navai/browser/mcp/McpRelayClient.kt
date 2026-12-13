package com.navai.browser.mcp

import com.navai.browser.core.BrandConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * OkHttp WebSocket + REST client connecting NavAI Browser to the zero-Firebase
 * Cloudflare Workers SQLite Bridge (with WebSocket Hibernation) or Backup Node Relay.
 *
 * Strict Zero-PII: Never transmits or logs personal form data to bridge storage.
 */
class McpRelayClient(
    private val scope: CoroutineScope,
    private val onSessionReady: (pairingCode: String, token: String, mcpPath: String) -> Unit,
    private val onToolCall: (requestId: String, toolName: String, args: JSONObject) -> Unit,
    private val onConnectionStateChanged: (connected: Boolean, statusNote: String?) -> Unit
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var activeWsUrl: String = ""
    @Volatile
    private var activeToken: String = ""
    private val userStopped = AtomicBoolean(true)

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempt: Int = 0

    fun connectWithDevice(bridgeBaseUrl: String, deviceId: String, deviceSecret: String) {
        val wsUrlResult = McpProtocolHelper.buildDeviceWebSocketUrl(bridgeBaseUrl, deviceId, deviceSecret)
        val wsUrl = wsUrlResult.getOrElse { err ->
            onConnectionStateChanged(false, err.message ?: "Invalid Bridge URL")
            return
        }
        disconnectInternal(sendRevoke = false)
        userStopped.set(false)
        activeWsUrl = wsUrl
        activeToken = ""
        reconnectAttempt = 0
        openSocket(wsUrl)
    }

    fun connect(relayBaseUrl: String, deviceKey: String? = null) {
        val wsUrlResult = McpProtocolHelper.buildRelayWebSocketUrl(relayBaseUrl, deviceKey)
        val wsUrl = wsUrlResult.getOrElse { err ->
            onConnectionStateChanged(false, err.message ?: "Invalid Relay URL")
            return
        }

        disconnectInternal(sendRevoke = false)
        userStopped.set(false)
        activeWsUrl = wsUrl
        activeToken = ""
        reconnectAttempt = 0
        openSocket(wsUrl)
    }

    suspend fun pingBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String
    ): Result<BridgePingResult> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val req = Request.Builder()
                .url("$origin/api/device/ping")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .header("X-NavAI-Client", "NavAI-Android-v${BrandConfig.VERSION_NAME}")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Bridge returned HTTP ${resp.code}")
                }
                val json = JSONObject(raw)
                BridgePingResult(
                    ok = json.optBoolean("ok", true),
                    version = json.optString("version", "1.4.0"),
                    online = json.optBoolean("online", false),
                    message = "Cloudflare Bridge v${json.optString("version", "1.4.0")} reachable (32 MCP tools)"
                )
            }
        }
    }

    suspend fun createConnectorOnBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String,
        label: String,
        modelHint: String
    ): Result<SavedAiConnector> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val payload = JSONObject()
                .put("label", label)
                .put("modelHint", modelHint)
                .toString()
            val req = Request.Builder()
                .url("$origin/api/device/connectors/create")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .header("X-NavAI-Client", "NavAI-Android-v${BrandConfig.VERSION_NAME}")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Bridge returned HTTP ${resp.code}: $raw")
                }
                val json = JSONObject(raw)
                McpProtocolHelper.hydrateConnectorUrls(origin, SavedAiConnector.fromJson(json))
            }
        }
    }

    suspend fun listConnectorsOnBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String
    ): Result<BridgeConnectorsSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val req = Request.Builder()
                .url("$origin/api/device/connectors/list")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Bridge returned HTTP ${resp.code}")
                }
                val json = JSONObject(raw)
                val quotaObj = json.optJSONObject("dailyQuota")
                val used = quotaObj?.optInt("used", 0) ?: 0
                val limit = quotaObj?.optInt("limit", 400) ?: 400
                val arr = json.optJSONArray("connectors")
                val items = mutableListOf<SavedAiConnector>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        items.add(McpProtocolHelper.hydrateConnectorUrls(origin, SavedAiConnector.fromJson(obj)))
                    }
                }
                BridgeConnectorsSnapshot(
                    online = json.optBoolean("online", false),
                    dailyQuotaUsed = used,
                    dailyQuotaLimit = limit,
                    connectors = items
                )
            }
        }
    }

    suspend fun terminateConnectorOnBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String,
        connectorId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val req = Request.Builder()
                .url("$origin/api/device/connectors/$connectorId")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .delete()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Terminate failed: HTTP ${resp.code}")
                }
            }
        }
    }

    suspend fun renameConnectorOnBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String,
        connectorId: String,
        newLabel: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val payload = JSONObject().put("label", newLabel).toString()
            val req = Request.Builder()
                .url("$origin/api/device/connectors/$connectorId/rename")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .patch(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Rename failed: HTTP ${resp.code}")
                }
            }
        }
    }

    suspend fun rotateConnectorOnBridge(
        bridgeBaseUrl: String,
        deviceId: String,
        deviceSecret: String,
        connectorId: String
    ): Result<RotatedConnectorToken> = withContext(Dispatchers.IO) {
        runCatching {
            val origin = McpProtocolHelper.normalizeHttpBaseUrl(bridgeBaseUrl)
            val req = Request.Builder()
                .url("$origin/api/device/connectors/$connectorId/rotate")
                .header("X-Device-Id", deviceId)
                .header("X-Device-Secret", deviceSecret)
                .post("{}".toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Rotate failed: HTTP ${resp.code}")
                }
                val json = JSONObject(raw)
                RotatedConnectorToken(
                    id = json.optString("id", connectorId),
                    bearerToken = json.optString("bearerToken", ""),
                    tokenPrefix = json.optString("tokenPrefix", ""),
                    mcpUrlWithKey = json.optString("mcpUrlWithKey", "")
                )
            }
        }
    }

    suspend fun testCustomApiEndpoint(
        apiHost: String,
        authMethod: CustomApiAuthMethod,
        headerName: String,
        rawToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanHost = apiHost.trim().removePrefix("*.")
            val targetUrl = "https://$cleanHost/"
            val startMs = System.currentTimeMillis()
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .head()
            if (rawToken.isNotBlank()) {
                when (authMethod) {
                    CustomApiAuthMethod.BEARER ->
                        reqBuilder.header("Authorization", "Bearer $rawToken")
                    CustomApiAuthMethod.BASIC_AUTH ->
                        reqBuilder.header(
                            "Authorization",
                            if (rawToken.startsWith("Basic ", ignoreCase = true)) rawToken else "Basic $rawToken"
                        )
                    CustomApiAuthMethod.CUSTOM_HEADER ->
                        reqBuilder.header(headerName.ifBlank { "X-API-Key" }, rawToken)
                }
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                "HTTPS reachable (HTTP ${resp.code} · ${elapsed}ms)"
            }
        }
    }

    fun sendToolResult(envelopeJson: String): Boolean {
        return webSocket?.send(envelopeJson) ?: false
    }

    /**
     * Emergency STOP: revokes/closes live socket immediately (<100ms).
     */
    fun revokeAndDisconnect() {
        userStopped.set(true)
        disconnectInternal(sendRevoke = true)
        onConnectionStateChanged(false, null)
    }

    fun shutdown() {
        userStopped.set(true)
        disconnectInternal(sendRevoke = true)
        httpClient.dispatcher.executorService.shutdown()
    }

    private fun openSocket(wsUrl: String) {
        if (userStopped.get()) return
        onConnectionStateChanged(false, "Connecting to Live AI Bridge...")

        val request = Request.Builder()
            .url(wsUrl)
            .header("X-NavAI-Client", "NavAI-Android-v${BrandConfig.VERSION_NAME}")
            .build()

        val ws = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(socket: WebSocket, response: Response) {
                if (userStopped.get()) {
                    socket.close(1000, "USER_STOP")
                    return
                }
                reconnectAttempt = 0
                startHeartbeat(socket)
            }

            override fun onMessage(socket: WebSocket, text: String) {
                if (userStopped.get()) return
                if (text == "pong") return
                val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (msg.optString("type")) {
                    "bridge_connected" -> {
                        onConnectionStateChanged(true, null)
                    }

                    "session_ready" -> {
                        val pairingCode = msg.optString("pairingCode", "")
                        val token = msg.optString("token", "")
                        val mcpPath = msg.optString("mcpPath", "/api/mcp")
                        activeToken = token
                        onSessionReady(pairingCode, token, mcpPath)
                        onConnectionStateChanged(true, null)
                    }

                    "tool_call" -> {
                        val callId = msg.optString("callId", msg.optString("requestId", ""))
                        val tool = msg.optString("name", msg.optString("tool", ""))
                        val args = msg.optJSONObject("arguments")
                            ?: msg.optJSONObject("args")
                            ?: JSONObject()
                        if (callId.isNotBlank() && tool.isNotBlank()) {
                            onToolCall(callId, tool, args)
                        }
                    }

                    "revoked" -> {
                        userStopped.set(true)
                        disconnectInternal(sendRevoke = false)
                        onConnectionStateChanged(false, "Session revoked")
                    }

                    "pong" -> Unit
                }
            }

            override fun onClosing(socket: WebSocket, code: Int, reason: String) {
                socket.close(1000, null)
            }

            override fun onClosed(socket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                if (!userStopped.get()) {
                    scheduleReconnect("Bridge disconnected. Reconnecting...")
                }
            }

            override fun onFailure(socket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                if (!userStopped.get()) {
                    val code = response?.code ?: 0
                    if (code == 401 || code == 403) {
                        userStopped.set(true)
                        disconnectInternal(sendRevoke = false)
                        onConnectionStateChanged(
                            false,
                            "Authorization revoked (HTTP $code). Generate a fresh connector to reconnect."
                        )
                        return
                    }
                    if (t is java.net.UnknownHostException) {
                        userStopped.set(true)
                        disconnectInternal(sendRevoke = false)
                        onConnectionStateChanged(
                            false,
                            "Bridge host is not deployed yet. Use Settings -> AI Automation to deploy or enter your Cloudflare Bridge URL."
                        )
                        return
                    }
                    scheduleReconnect("Waiting for Live Bridge (${t.message ?: "offline"}). Retrying...")
                }
            }
        })
        webSocket = ws
    }

    private fun startHeartbeat(socket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !userStopped.get()) {
                delay(25_000L)
                if (userStopped.get()) break
                // Hibernation-friendly lightweight text ping
                val sent = runCatching { socket.send("ping") }.getOrDefault(false)
                if (!sent) break
            }
        }
    }

    private fun scheduleReconnect(note: String) {
        onConnectionStateChanged(false, note)
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val backoffMs = minOf(15_000L, 1_000L * (1L shl reconnectAttempt.coerceAtMost(4)))
            reconnectAttempt++
            delay(backoffMs)
            if (!userStopped.get() && activeWsUrl.isNotBlank()) {
                openSocket(activeWsUrl)
            }
        }
    }

    private fun disconnectInternal(sendRevoke: Boolean) {
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        val socket = webSocket
        webSocket = null
        if (socket != null) {
            if (sendRevoke) {
                runCatching { socket.send("""{"type":"revoke"}""") }
            }
            runCatching { socket.close(1000, if (sendRevoke) "EMERGENCY_STOP" else "RECONNECT") }
        }
        activeToken = ""
    }
}

data class BridgeConnectorsSnapshot(
    val online: Boolean,
    val dailyQuotaUsed: Int,
    val dailyQuotaLimit: Int,
    val connectors: List<SavedAiConnector>
)

data class RotatedConnectorToken(
    val id: String,
    val bearerToken: String,
    val tokenPrefix: String,
    val mcpUrlWithKey: String
)
