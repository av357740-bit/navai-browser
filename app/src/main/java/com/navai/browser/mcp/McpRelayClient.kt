package com.navai.browser.mcp

import com.navai.browser.core.BrandConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * OkHttp WebSocket client connecting NavAI Browser to the free Cloudflare Workers
 * or Node.js Stateless MCP Relay.
 *
 * Strict Zero-PII: Never persists tokens, never logs field values, and immediately
 * revokes its ephemeral session token on 1-tap STOP.
 */
class McpRelayClient(
    private val scope: CoroutineScope,
    private val onSessionReady: (pairingCode: String, token: String, mcpPath: String) -> Unit,
    private val onToolCall: (requestId: String, toolName: String, args: JSONObject) -> Unit,
    private val onConnectionStateChanged: (connected: Boolean, statusNote: String?) -> Unit
) {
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

    fun sendToolResult(envelopeJson: String): Boolean {
        return webSocket?.send(envelopeJson) ?: false
    }

    /**
     * Emergency STOP: revokes relay token and tears down socket immediately (<100ms).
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
        onConnectionStateChanged(false, "Connecting to MCP Relay...")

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
                val hello = JSONObject().apply {
                    put("type", "hello")
                    if (activeToken.isNotBlank()) {
                        put("token", activeToken)
                    }
                }
                socket.send(hello.toString())
                startHeartbeat(socket)
            }

            override fun onMessage(socket: WebSocket, text: String) {
                if (userStopped.get()) return
                val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (msg.optString("type")) {
                    "session_ready" -> {
                        val pairingCode = msg.optString("pairingCode", "")
                        val token = msg.optString("token", "")
                        val mcpPath = msg.optString("mcpPath", "/mcp")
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
                    scheduleReconnect("Relay disconnected. Reconnecting...")
                }
            }

            override fun onFailure(socket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                if (!userStopped.get()) {
                    scheduleReconnect("Connection interrupted (${t.message ?: "network"}). Retrying...")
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
                val sent = runCatching { socket.send("""{"type":"ping"}""") }.getOrDefault(false)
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
