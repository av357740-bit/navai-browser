package com.navai.browser.mcp

import org.json.JSONObject

/**
 * Standardized Human-in-the-Loop safety pause reasons.
 * Strictly enforces manual user control on CAPTCHA, OTP, File Uploads, Payments, and Final Submit.
 */
enum class SafetyPauseReason(
    val defaultHindiEnglishPrompt: String
) {
    CAPTCHA("कृपया CAPTCHA ध्यान से भरें, फिर 'मैंने कर दिया — Resume AI' दबाएँ। (Please solve the CAPTCHA manually.)"),
    OTP_VERIFICATION("कृपया मोबाइल/ईमेल OTP खुद दर्ज करें, फिर Resume AI दबाएँ। (Please enter OTP manually.)"),
    MANUAL_FILE_UPLOAD("कृपया आवश्यक फ़ोटो/दस्तावेज़ (Document/File) खुद चुनकर अपलोड करें — AI फ़ाइल अपलोड नहीं करता। (Please upload the file manually.)"),
    PAYMENT_OR_SUBMIT("कृपया सभी विवरण जाँच लें। अंतिम सबमिट या भुगतान (Final Submit / Payment) केवल आप खुद क्लिक करें। (Please review & submit/pay manually.)"),
    AADHAAR_BIOMETRIC("कृपया आधार eKYC / बायोमेट्रिक सत्यापन खुद पूरा करें। (Please complete Aadhaar verification manually.)"),
    USER_REVIEW("कृपया फॉर्म के सभी विवरण एक बार ध्यान से जाँच लें, फिर आगे बढ़ें। (Please review all filled details.)"),
    TAB_SWITCHED("आपने टैब बदल दिया है। सुरक्षा के लिए AI को रोक दिया गया है — अनुमति देने के लिए Resume या STOP दबाएँ। (Tab changed — AI paused for safety.)");

    companion object {
        fun fromRaw(raw: String?): SafetyPauseReason {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == normalized } ?: USER_REVIEW
        }
    }
}

enum class McpConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    PAUSED_FOR_HUMAN,
    BLOCKED,
    ERROR
}

data class HumanPauseRequest(
    val reason: SafetyPauseReason,
    val message: String,
    val fieldId: String? = null
)

/**
 * Zero-PII UI state for MCP overlays and Connect Sheet.
 * Never holds user personal data or form values.
 */
data class McpSessionUiState(
    val connectionState: McpConnectionState = McpConnectionState.DISCONNECTED,
    val relayBaseUrl: String = "",
    val pairingCode: String = "",
    val sessionToken: String = "",
    val mcpEndpointUrl: String = "",
    val authorizedTabId: String? = null,
    val authorizedTabTitle: String = "",
    val authorizedTabHost: String = "",
    val liveActionMessage: String = "",
    val humanPause: HumanPauseRequest? = null,
    val errorMessage: String? = null,
    val zeroMcpStatus: String? = null,
    val isZeroMcpRunning: Boolean = false
) {
    val isSessionActive: Boolean
        get() = connectionState == McpConnectionState.CONNECTED ||
            connectionState == McpConnectionState.CONNECTING ||
            connectionState == McpConnectionState.PAUSED_FOR_HUMAN ||
            isZeroMcpRunning
}

/**
 * Exact 8 MCP JSON-RPC 2.0 tool names shared with Cloudflare Workers & Node Relays.
 */
object McpToolNames {
    const val GET_ACTIVE_TAB = "browser_get_active_tab"
    const val OPEN_URL = "browser_open_url"
    const val GET_FORM_SNAPSHOT = "browser_get_form_snapshot"
    const val FILL_FIELDS = "browser_fill_fields"
    const val SELECT_DROPDOWN = "browser_select_dropdown"
    const val CLICK_ELEMENT = "browser_click_element"
    const val SCROLL_AND_READ = "browser_scroll_and_read"
    const val WAIT_FOR_HUMAN_STEP = "browser_wait_for_human_step"

    val ALL_TOOLS: Set<String> = setOf(
        GET_ACTIVE_TAB,
        OPEN_URL,
        GET_FORM_SNAPSHOT,
        FILL_FIELDS,
        SELECT_DROPDOWN,
        CLICK_ELEMENT,
        SCROLL_AND_READ,
        WAIT_FOR_HUMAN_STEP
    )
}

/**
 * Pure JVM helper for validating MCP tool requests and constructing clean JSON responses.
 */
object McpProtocolHelper {

    fun isKnownTool(toolName: String): Boolean = McpToolNames.ALL_TOOLS.contains(toolName)

    private val LOCAL_DEBUG_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")

    private fun isLocalDebugHost(rawUrl: String): Boolean {
        val host = runCatching { java.net.URI(rawUrl).host?.lowercase()?.trim() }.getOrNull() ?: return false
        return host in LOCAL_DEBUG_HOSTS
    }

    private val DEVICE_KEY_REGEX = Regex("^[a-zA-Z0-9_-]{32,96}$")

    fun buildRelayWebSocketUrl(baseUrl: String, deviceKey: String? = null): Result<String> {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Relay URL is required"))
        }
        val baseWsUrl = when {
            trimmed.startsWith("https://", ignoreCase = true) ->
                "wss://" + trimmed.substring(8) + "/ws/device"
            trimmed.startsWith("http://", ignoreCase = true) -> {
                if (!isLocalDebugHost(trimmed)) {
                    return Result.failure(
                        SecurityException("Remote MCP Relay must use HTTPS / WSS for encrypted transport.")
                    )
                }
                "ws://" + trimmed.substring(7) + "/ws/device"
            }
            trimmed.startsWith("wss://", ignoreCase = true) ->
                if (trimmed.endsWith("/ws/device")) trimmed else "$trimmed/ws/device"
            trimmed.startsWith("ws://", ignoreCase = true) -> {
                if (!isLocalDebugHost(trimmed)) {
                    return Result.failure(
                        SecurityException("Remote MCP Relay must use WSS (encrypted). Cleartext ws:// is allowed only on localhost.")
                    )
                }
                if (trimmed.endsWith("/ws/device")) trimmed else "$trimmed/ws/device"
            }
            else -> "wss://$trimmed/ws/device"
        }
        val cleanKey = deviceKey?.trim().orEmpty()
        val finalUrl = if (cleanKey.isNotEmpty() && DEVICE_KEY_REGEX.matches(cleanKey)) {
            "$baseWsUrl?key=$cleanKey"
        } else {
            baseWsUrl
        }
        return Result.success(finalUrl)
    }

    fun buildPublicMcpUrl(baseUrl: String, mcpPath: String, token: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
            .replaceFirst(Regex("^wss://", RegexOption.IGNORE_CASE), "https://")
            .replaceFirst(Regex("^ws://", RegexOption.IGNORE_CASE), "http://")
            .removeSuffix("/ws/device")
        val normalizedBase = if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
            cleanBase
        } else {
            "https://$cleanBase"
        }
        val cleanPath = if (mcpPath.startsWith("/")) mcpPath else "/$mcpPath"
        return "$normalizedBase$cleanPath?session=$token"
    }

    fun buildToolResultEnvelope(callId: String, ok: Boolean, payload: JSONObject): String {
        return JSONObject().apply {
            put("type", "tool_result")
            put("callId", callId)
            put("ok", ok)
            if (ok) {
                put("result", payload)
            } else {
                put("error", payload.optString("error", "Tool execution blocked or failed"))
                put("result", payload)
            }
        }.toString()
    }
}
