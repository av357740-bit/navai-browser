package com.navai.browser.mcp

import org.json.JSONArray
import org.json.JSONObject

/**
 * Standardized Human-in-the-Loop safety pause reasons.
 * Strictly enforces manual user control on CAPTCHA, OTP, File Uploads, Payments, and Final Submit.
 */
enum class SafetyPauseReason(
    val defaultHindiEnglishPrompt: String
) {
    FINAL_SUBMIT_CONFIRMATION("कृपया पूरा फॉर्म ध्यान से जाँच लें। Final Submit केवल आप खुद दबाएँ (Please review all details and approve Final Submit)."),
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
 * Zero-PII Connector metadata stored locally & synced with Cloudflare SQLite DO.
 * Never holds user personal data, webpage URLs, or form answers.
 */
data class SavedAiConnector(
    val id: String,
    val label: String,
    val modelHint: String = "Universal AI",
    val bearerToken: String = "",
    val tokenPrefix: String = "",
    val oauthClientId: String = "",
    val oauthClientSecret: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis(),
    val connectedAt: Long? = null,
    val lastUsedAt: Long? = null,
    val totalCalls: Int = 0,
    val mcpUrl: String = "",
    val mcpUrlShort: String = "",
    val mcpUrlWithKey: String = "",
    val sarvamRestBaseUrl: String = "",
    val openApiSpecUrl: String = "",
    val oauthAuthorizeUrl: String = "",
    val oauthTokenUrl: String = ""
) {
    val isActive: Boolean get() = status.equals("ACTIVE", ignoreCase = true)
    val hasConnectedLive: Boolean get() = isActive && (totalCalls > 0 || connectedAt != null || lastUsedAt != null)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("modelHint", modelHint)
        put("bearerToken", bearerToken)
        put("tokenPrefix", tokenPrefix)
        put("oauthClientId", oauthClientId)
        put("oauthClientSecret", oauthClientSecret)
        put("status", status)
        put("createdAt", createdAt)
        if (connectedAt != null) put("connectedAt", connectedAt)
        if (lastUsedAt != null) put("lastUsedAt", lastUsedAt)
        put("totalCalls", totalCalls)
        put("mcpUrl", mcpUrl)
        put("mcpUrlShort", mcpUrlShort)
        put("mcpUrlWithKey", mcpUrlWithKey)
        put("sarvamRestBaseUrl", sarvamRestBaseUrl)
        put("openApiSpecUrl", openApiSpecUrl)
        put("oauthAuthorizeUrl", oauthAuthorizeUrl)
        put("oauthTokenUrl", oauthTokenUrl)
    }

    companion object {
        fun fromJson(obj: JSONObject): SavedAiConnector {
            val connected = if (obj.isNull("connectedAt")) null else obj.optLong("connectedAt", 0L).takeIf { it > 0L }
            val lastUsed = if (obj.isNull("lastUsedAt")) null else obj.optLong("lastUsedAt", 0L).takeIf { it > 0L }
            return SavedAiConnector(
                id = obj.optString("id"),
                label = obj.optString("label", "Universal AI"),
                modelHint = obj.optString("modelHint", "Universal AI"),
                bearerToken = obj.optString("bearerToken", ""),
                tokenPrefix = obj.optString("tokenPrefix", ""),
                oauthClientId = obj.optString("oauthClientId", ""),
                oauthClientSecret = obj.optString("oauthClientSecret", ""),
                status = obj.optString("status", "ACTIVE"),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                connectedAt = connected,
                lastUsedAt = lastUsed,
                totalCalls = obj.optInt("totalCalls", 0),
                mcpUrl = obj.optString("mcpUrl", ""),
                mcpUrlShort = obj.optString("mcpUrlShort", ""),
                mcpUrlWithKey = obj.optString("mcpUrlWithKey", ""),
                sarvamRestBaseUrl = obj.optString("sarvamRestBaseUrl", ""),
                openApiSpecUrl = obj.optString("openApiSpecUrl", ""),
                oauthAuthorizeUrl = obj.optString("oauthAuthorizeUrl", ""),
                oauthTokenUrl = obj.optString("oauthTokenUrl", "")
            )
        }

        fun encodeList(list: List<SavedAiConnector>): String {
            val arr = JSONArray()
            for (item in list) arr.put(item.toJson())
            return arr.toString()
        }

        fun decodeList(raw: String): List<SavedAiConnector> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = ArrayList<SavedAiConnector>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = fromJson(obj)
                    if (parsed.id.isNotBlank()) out.add(parsed)
                }
                out
            }.getOrDefault(emptyList())
        }
    }
}

enum class CustomApiAuthMethod(val label: String) {
    BEARER("Bearer Token"),
    BASIC_AUTH("Basic Authentication Header"),
    CUSTOM_HEADER("Custom Header")
}

/**
 * Local Zero-PII Custom API profile (Sarvam AI, OpenAI-compatible, Anthropic-compatible, Grok, Custom HTTPS).
 * Token is XOR-obfuscated with per-device salt so raw keys are never persisted in plain text and never re-shown.
 */
data class CustomApiProfile(
    val id: String,
    val name: String,
    val description: String = "",
    val apiHost: String,
    val authMethod: CustomApiAuthMethod = CustomApiAuthMethod.BEARER,
    val headerName: String = "Authorization",
    val obfuscatedToken: String = "",
    val tokenPreview: String = "",
    val useInMyChats: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("apiHost", apiHost)
        put("authMethod", authMethod.name)
        put("headerName", headerName)
        put("obfuscatedToken", obfuscatedToken)
        put("tokenPreview", tokenPreview)
        put("useInMyChats", useInMyChats)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): CustomApiProfile = CustomApiProfile(
            id = obj.optString("id"),
            name = obj.optString("name", "Custom API"),
            description = obj.optString("description", ""),
            apiHost = obj.optString("apiHost", ""),
            authMethod = CustomApiAuthMethod.entries.firstOrNull {
                it.name == obj.optString("authMethod")
            } ?: CustomApiAuthMethod.BEARER,
            headerName = obj.optString("headerName", "Authorization"),
            obfuscatedToken = obj.optString("obfuscatedToken", ""),
            tokenPreview = obj.optString("tokenPreview", "••••••••"),
            useInMyChats = obj.optBoolean("useInMyChats", true),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )

        fun encodeList(list: List<CustomApiProfile>): String {
            val arr = JSONArray()
            for (item in list) arr.put(item.toJson())
            return arr.toString()
        }

        fun decodeList(raw: String): List<CustomApiProfile> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val out = ArrayList<CustomApiProfile>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = fromJson(obj)
                    if (parsed.id.isNotBlank() && parsed.apiHost.isNotBlank()) out.add(parsed)
                }
                out
            }.getOrDefault(emptyList())
        }

        fun maskTokenPreview(rawToken: String): String {
            val clean = rawToken.trim()
            if (clean.length <= 8) return "••••••••"
            return "${clean.take(4)}••••••••${clean.takeLast(4)}"
        }

        fun obfuscateToken(rawToken: String, salt: String): String {
            val bytes = rawToken.trim().toByteArray(Charsets.UTF_8)
            val key = salt.ifBlank { "navai_zero_pii_v130" }.toByteArray(Charsets.UTF_8)
            val xored = ByteArray(bytes.size) { i ->
                (bytes[i].toInt() xor key[i % key.size].toInt()).toByte()
            }
            return xored.joinToString("") { "%02x".format(it) }
        }

        fun deobfuscateToken(obfuscatedHex: String, salt: String): String {
            val clean = obfuscatedHex.trim()
            if (clean.length < 2 || clean.length % 2 != 0) return ""
            return runCatching {
                val key = salt.ifBlank { "navai_zero_pii_v130" }.toByteArray(Charsets.UTF_8)
                val out = ByteArray(clean.length / 2) { i ->
                    val byteVal = clean.substring(i * 2, i * 2 + 2).toInt(16)
                    (byteVal xor key[i % key.size].toInt()).toByte()
                }
                String(out, Charsets.UTF_8)
            }.getOrDefault("")
        }

        fun normalizeAndValidateHttpsHost(rawHost: String): Result<String> {
            val clean = rawHost.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
                .lowercase()
            if (clean.isBlank() || clean.contains(" ") || !clean.contains(".")) {
                return Result.failure(IllegalArgumentException("Enter a valid public HTTPS host (e.g. api.sarvam.ai or *.example.com)."))
            }
            val bare = clean.removePrefix("*.")
            if (bare == "localhost" || bare.startsWith("127.") || bare.startsWith("10.") || bare.startsWith("192.168.")) {
                return Result.failure(IllegalArgumentException("Public HTTPS host only (private/localhost hosts not allowed here)."))
            }
            return Result.success(clean)
        }
    }
}

data class BridgePingResult(
    val ok: Boolean,
    val version: String,
    val online: Boolean,
    val message: String
)

/**
 * Zero-PII UI state for AI Automation, Custom APIs, Permanent Connectors & Live MCP overlays.
 */
data class McpSessionUiState(
    val connectionState: McpConnectionState = McpConnectionState.DISCONNECTED,
    val bridgeEnabled: Boolean = false,
    val deviceId: String = "",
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
    val isZeroMcpRunning: Boolean = false,
    val connectors: List<SavedAiConnector> = emptyList(),
    val defaultConnectorId: String = "",
    val customApis: List<CustomApiProfile> = emptyList(),
    val bridgeReachable: Boolean? = null,
    val isTestingBridge: Boolean = false,
    val bridgeTestMessage: String? = null,
    val latestGeneratedConnector: SavedAiConnector? = null,
    val isGeneratingConnector: Boolean = false,
    val dailyQuotaUsed: Int = 0,
    val dailyQuotaLimit: Int = 400
) {
    val isSessionActive: Boolean
        get() = connectionState == McpConnectionState.CONNECTED ||
            connectionState == McpConnectionState.CONNECTING ||
            connectionState == McpConnectionState.PAUSED_FOR_HUMAN ||
            isZeroMcpRunning

    val activeConnectorsCount: Int
        get() = connectors.count { it.isActive }

    val liveConnectedCount: Int
        get() = connectors.count { it.hasConnectedLive }

    val activeDefaultConnector: SavedAiConnector?
        get() = connectors.firstOrNull { it.id == defaultConnectorId && it.hasConnectedLive }
            ?: connectors.firstOrNull { it.hasConnectedLive }
}

/**
 * Unified 32-Tool Non-Overlapping Browser Automation Toolkit (v1.4.0) shared across:
 * - Cloudflare Zero-Firebase SQLite Bridge (MCP JSON-RPC 2.0 + OpenAPI REST)
 * - Windows PC Electron Browser (desktop/src/main.ts)
 * - Android DOM Bridge (navai_dom_bridge.js v1.4.0)
 */
object McpToolNames {
    // 1. Navigation & Tabs (8)
    const val OPEN_URL = "navai_open_url"
    const val NAVIGATE_BACK_FORWARD = "navai_browser_back_forward"
    const val RELOAD_PAGE = "navai_reload_page"
    const val LIST_TABS = "navai_list_tabs"
    const val OPEN_TAB = "navai_open_tab"
    const val SWITCH_TAB = "navai_switch_tab"
    const val CLOSE_TAB = "navai_close_tab"
    const val CLOSE_DUPLICATE_TABS = "navai_close_duplicate_tabs"

    // 2. Deep Page Reading & Extraction (8)
    const val INSPECT_SCREEN = "navai_inspect_screen"
    const val READ_VIEWPORT = "navai_read_viewport"
    const val READ_FULL_PAGE = "navai_read_full_page"
    const val EXTRACT_TABLE = "navai_extract_table"
    const val EXTRACT_CARDS = "navai_extract_cards"
    const val EXTRACT_LINKS_AND_MEDIA = "navai_extract_links_and_media"
    const val READ_PDF_OR_CANVAS = "navai_read_pdf_or_canvas"
    const val GET_PAGE_DIFF = "navai_get_page_diff"

    // 3. Scroll, Pointer, Click, Forms & Keyboard (8)
    const val SCROLL_PAGE = "navai_scroll_page"
    const val SCROLL_TO_ELEMENT = "navai_scroll_to_element"
    const val CLICK_TARGET = "navai_click_target"
    const val TYPE_TEXT = "navai_type_text"
    const val FILL_FORM_STEPS = "navai_fill_form_steps"
    const val SELECT_OPTION = "navai_select_option"
    const val SET_DATE_OR_SLIDER = "navai_set_date_or_slider"
    const val PRESS_KEY = "navai_press_key"

    // 4. Waiting, Media, Utilities, Safety & Multi-Step Plans (8)
    const val WAIT_FOR_CONDITION = "navai_wait_for_condition"
    const val CONTROL_MEDIA = "navai_control_media"
    const val FIND_IN_PAGE = "navai_find_in_page"
    const val GET_CLOCK_AND_LOCALE = "navai_get_clock_and_locale"
    const val GET_BRIDGE_HEALTH = "navai_get_bridge_health"
    const val REQUEST_HUMAN_STEP = "navai_request_human_step"
    const val EXECUTE_STEP_PLAN = "navai_execute_step_plan"
    const val CLEAR_HIGHLIGHTS = "navai_clear_highlights"

    // Legacy v1.0–v1.3 aliases preserved for seamless backward compatibility
    const val LEGACY_GET_SCREEN_STATE = "browser_get_screen_state"
    const val LEGACY_OPEN_URL = "browser_open_url"
    const val LEGACY_FILL_PAGE_BATCH = "browser_fill_page_batch"
    const val LEGACY_SELECT_DROPDOWN = "browser_select_dropdown"
    const val LEGACY_CLICK_ELEMENT = "browser_click_element"
    const val LEGACY_EXECUTE_PAGE_WORKFLOW = "browser_execute_page_workflow"
    const val LEGACY_SCROLL_AND_READ = "browser_scroll_and_read"
    const val LEGACY_NAVIGATE_CONTROLS = "browser_navigate_controls"
    const val LEGACY_WAIT_FOR_PAGE_LOAD = "browser_wait_for_page_load"
    const val LEGACY_REQUEST_HUMAN_PERMISSION = "browser_request_human_permission"
    const val GET_ACTIVE_TAB = "browser_get_active_tab"
    const val GET_FORM_SNAPSHOT = "browser_get_form_snapshot"
    const val FILL_FIELDS = "browser_fill_fields"
    const val WAIT_FOR_HUMAN_STEP = "browser_wait_for_human_step"

    // Backward-compatible constant aliases for any internal callers or tests
    const val GET_SCREEN_STATE = INSPECT_SCREEN
    const val FILL_PAGE_BATCH = FILL_FORM_STEPS
    const val SELECT_DROPDOWN = SELECT_OPTION
    const val CLICK_ELEMENT = CLICK_TARGET
    const val EXECUTE_PAGE_WORKFLOW = EXECUTE_STEP_PLAN
    const val SCROLL_VIEWPORT = SCROLL_PAGE
    const val SCROLL_AND_READ = SCROLL_PAGE
    const val NAVIGATE_CONTROLS = LEGACY_NAVIGATE_CONTROLS
    const val WAIT_FOR_PAGE_LOAD = WAIT_FOR_CONDITION
    const val REQUEST_HUMAN_PERMISSION = REQUEST_HUMAN_STEP

    val ALL_TOOLS: Set<String> = setOf(
        OPEN_URL, NAVIGATE_BACK_FORWARD, RELOAD_PAGE, LIST_TABS, OPEN_TAB, SWITCH_TAB, CLOSE_TAB, CLOSE_DUPLICATE_TABS,
        INSPECT_SCREEN, READ_VIEWPORT, READ_FULL_PAGE, EXTRACT_TABLE, EXTRACT_CARDS, EXTRACT_LINKS_AND_MEDIA, READ_PDF_OR_CANVAS, GET_PAGE_DIFF,
        SCROLL_PAGE, SCROLL_TO_ELEMENT, CLICK_TARGET, TYPE_TEXT, FILL_FORM_STEPS, SELECT_OPTION, SET_DATE_OR_SLIDER, PRESS_KEY,
        WAIT_FOR_CONDITION, CONTROL_MEDIA, FIND_IN_PAGE, GET_CLOCK_AND_LOCALE, GET_BRIDGE_HEALTH, REQUEST_HUMAN_STEP, EXECUTE_STEP_PLAN, CLEAR_HIGHLIGHTS
    )

    val LEGACY_ALIASES: Map<String, String> = mapOf(
        LEGACY_GET_SCREEN_STATE to INSPECT_SCREEN,
        LEGACY_OPEN_URL to OPEN_URL,
        LEGACY_FILL_PAGE_BATCH to FILL_FORM_STEPS,
        LEGACY_SELECT_DROPDOWN to SELECT_OPTION,
        LEGACY_CLICK_ELEMENT to CLICK_TARGET,
        LEGACY_EXECUTE_PAGE_WORKFLOW to EXECUTE_STEP_PLAN,
        LEGACY_SCROLL_AND_READ to SCROLL_PAGE,
        LEGACY_NAVIGATE_CONTROLS to LEGACY_NAVIGATE_CONTROLS,
        LEGACY_WAIT_FOR_PAGE_LOAD to WAIT_FOR_CONDITION,
        LEGACY_REQUEST_HUMAN_PERMISSION to REQUEST_HUMAN_STEP,
        GET_ACTIVE_TAB to INSPECT_SCREEN,
        GET_FORM_SNAPSHOT to INSPECT_SCREEN,
        FILL_FIELDS to FILL_FORM_STEPS,
        WAIT_FOR_HUMAN_STEP to REQUEST_HUMAN_STEP
    )

    fun resolve(rawName: String): String? {
        val clean = rawName.trim()
        if (clean in ALL_TOOLS) return clean
        return LEGACY_ALIASES[clean]
    }
}

/**
 * Pure JVM helper for validating MCP tool requests and constructing clean Bridge/WebSocket URLs.
 */
object McpProtocolHelper {

    fun isKnownTool(toolName: String): Boolean = McpToolNames.resolve(toolName) != null

    private val LOCAL_DEBUG_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")

    private fun isLocalDebugHost(rawUrl: String): Boolean {
        val host = runCatching { java.net.URI(rawUrl).host?.lowercase()?.trim() }.getOrNull() ?: return false
        return host in LOCAL_DEBUG_HOSTS
    }

    private val DEVICE_KEY_REGEX = Regex("^[a-zA-Z0-9_-]{24,128}$")

    fun normalizeHttpBaseUrl(baseUrl: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
            .replaceFirst(Regex("^wss://", RegexOption.IGNORE_CASE), "https://")
            .replaceFirst(Regex("^ws://", RegexOption.IGNORE_CASE), "http://")
            .removeSuffix("/ws/device")
        return if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
            cleanBase
        } else {
            "https://$cleanBase"
        }
    }

    fun buildDeviceWebSocketUrl(baseUrl: String, deviceId: String, deviceSecret: String): Result<String> {
        val baseResult = buildRelayWebSocketUrl(baseUrl, deviceKey = null)
        val wsBase = baseResult.getOrElse { return Result.failure(it) }
        val cleanId = deviceId.trim()
        val cleanSecret = deviceSecret.trim()
        if (cleanId.isBlank() || cleanSecret.length < 24) {
            return Result.failure(IllegalArgumentException("Valid deviceId and deviceSecret required"))
        }
        return Result.success("$wsBase?deviceId=$cleanId&secret=$cleanSecret")
    }

    fun buildRelayWebSocketUrl(baseUrl: String, deviceKey: String? = null): Result<String> {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Bridge URL is required"))
        }
        val baseWsUrl = when {
            trimmed.startsWith("https://", ignoreCase = true) ->
                "wss://" + trimmed.substring(8) + "/ws/device"
            trimmed.startsWith("http://", ignoreCase = true) -> {
                if (!isLocalDebugHost(trimmed)) {
                    return Result.failure(
                        SecurityException("Remote MCP Bridge must use HTTPS / WSS for encrypted transport.")
                    )
                }
                "ws://" + trimmed.substring(7) + "/ws/device"
            }
            trimmed.startsWith("wss://", ignoreCase = true) ->
                if (trimmed.endsWith("/ws/device")) trimmed else "$trimmed/ws/device"
            trimmed.startsWith("ws://", ignoreCase = true) -> {
                if (!isLocalDebugHost(trimmed)) {
                    return Result.failure(
                        SecurityException("Remote MCP Bridge must use WSS (encrypted). Cleartext ws:// is allowed only on localhost.")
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
        val normalizedBase = normalizeHttpBaseUrl(baseUrl)
        val cleanPath = if (mcpPath.startsWith("/")) mcpPath else "/$mcpPath"
        return if (cleanPath == "/api/mcp") {
            "$normalizedBase$cleanPath?key=$token"
        } else {
            "$normalizedBase$cleanPath?session=$token"
        }
    }

    fun hydrateConnectorUrls(baseUrl: String, connector: SavedAiConnector): SavedAiConnector {
        val origin = normalizeHttpBaseUrl(baseUrl)
        val token = connector.bearerToken
        return connector.copy(
            mcpUrl = connector.mcpUrl.ifBlank { "$origin/api/mcp" },
            mcpUrlShort = connector.mcpUrlShort.ifBlank { "$origin/mcp" },
            mcpUrlWithKey = connector.mcpUrlWithKey.ifBlank {
                if (token.isNotBlank()) "$origin/api/mcp?key=$token" else "$origin/api/mcp"
            },
            sarvamRestBaseUrl = connector.sarvamRestBaseUrl.ifBlank { "$origin/api/v1/browser" },
            openApiSpecUrl = connector.openApiSpecUrl.ifBlank { "$origin/openapi.json" },
            oauthAuthorizeUrl = connector.oauthAuthorizeUrl.ifBlank { "$origin/oauth/authorize" },
            oauthTokenUrl = connector.oauthTokenUrl.ifBlank { "$origin/oauth/token" }
        )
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
