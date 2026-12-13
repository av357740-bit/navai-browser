package com.navai.browser

import com.navai.browser.mcp.McpProtocolHelper
import com.navai.browser.mcp.McpToolNames
import com.navai.browser.mcp.SavedAiConnector
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpProtocolTest {

    @Test
    fun verifiesUnifiedThirtyTwoMcpToolsAndLegacyAliases() {
        assertEquals(32, McpToolNames.ALL_TOOLS.size)
        // Canonical v1.4.0 navai_* tools
        assertTrue(McpProtocolHelper.isKnownTool("navai_open_url"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_inspect_screen"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_click_target"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_fill_form_steps"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_select_option"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_execute_step_plan"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_get_bridge_health"))
        assertTrue(McpProtocolHelper.isKnownTool("navai_clear_highlights"))

        // Legacy v1.0–v1.3 browser_* aliases still resolve cleanly
        assertTrue(McpProtocolHelper.isKnownTool("browser_get_screen_state"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_open_url"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_fill_page_batch"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_select_dropdown"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_click_element"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_execute_page_workflow"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_scroll_and_read"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_navigate_controls"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_wait_for_page_load"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_request_human_permission"))

        assertEquals(McpToolNames.INSPECT_SCREEN, McpToolNames.resolve("browser_get_active_tab"))
        assertEquals(McpToolNames.INSPECT_SCREEN, McpToolNames.resolve("browser_get_form_snapshot"))
        assertEquals(McpToolNames.FILL_FORM_STEPS, McpToolNames.resolve("browser_fill_fields"))
        assertEquals(McpToolNames.REQUEST_HUMAN_STEP, McpToolNames.resolve("browser_wait_for_human_step"))

        assertFalse(McpProtocolHelper.isKnownTool("browser_upload_file_secretly"))
    }

    @Test
    fun buildsDeviceAndRelayWebSocketAndConnectorUrlsCorrectly() {
        val ws = McpProtocolHelper.buildRelayWebSocketUrl("https://navai-bridge.workers.dev/").getOrThrow()
        assertEquals("wss://navai-bridge.workers.dev/ws/device", ws)

        val deviceWs = McpProtocolHelper.buildDeviceWebSocketUrl(
            baseUrl = "https://navai-bridge.workers.dev/",
            deviceId = "dev1234567890ab",
            deviceSecret = "secret_0123456789abcdef0123456789abcdef"
        ).getOrThrow()
        assertEquals(
            "wss://navai-bridge.workers.dev/ws/device?deviceId=dev1234567890ab&secret=secret_0123456789abcdef0123456789abcdef",
            deviceWs
        )

        val localWs = McpProtocolHelper.buildRelayWebSocketUrl("http://127.0.0.1:8787").getOrThrow()
        assertEquals("ws://127.0.0.1:8787/ws/device", localWs)

        assertTrue(McpProtocolHelper.buildRelayWebSocketUrl("http://insecure-relay.example.com").isFailure)
        assertTrue(McpProtocolHelper.buildRelayWebSocketUrl("ws://insecure-relay.example.com/ws/device").isFailure)

        val hydrated = McpProtocolHelper.hydrateConnectorUrls(
            baseUrl = "https://navai-bridge.workers.dev/",
            connector = SavedAiConnector(
                id = "conn_1",
                label = "Sarvam AI",
                bearerToken = "navai_live_dev123_abc",
                oauthClientId = "navai_cid_dev123_0123456789abcdef",
                oauthClientSecret = "navai_csec_0123456789abcdef0123456789abcdef",
                connectedAt = 1730000000000L,
                totalCalls = 4
            )
        )
        assertEquals("https://navai-bridge.workers.dev/api/mcp", hydrated.mcpUrl)
        assertEquals("https://navai-bridge.workers.dev/mcp", hydrated.mcpUrlShort)
        assertEquals("https://navai-bridge.workers.dev/api/mcp?key=navai_live_dev123_abc", hydrated.mcpUrlWithKey)
        assertEquals("https://navai-bridge.workers.dev/api/v1/browser", hydrated.sarvamRestBaseUrl)
        assertEquals("https://navai-bridge.workers.dev/openapi.json", hydrated.openApiSpecUrl)
        assertEquals("https://navai-bridge.workers.dev/oauth/authorize", hydrated.oauthAuthorizeUrl)
        assertEquals("https://navai-bridge.workers.dev/oauth/token", hydrated.oauthTokenUrl)
        assertTrue(hydrated.hasConnectedLive)

        val roundTrip = SavedAiConnector.decodeList(SavedAiConnector.encodeList(listOf(hydrated)))
        assertEquals(1, roundTrip.size)
        assertEquals(hydrated.oauthClientId, roundTrip.first().oauthClientId)
        assertEquals(hydrated.oauthClientSecret, roundTrip.first().oauthClientSecret)
        assertEquals(hydrated.mcpUrlShort, roundTrip.first().mcpUrlShort)
        assertEquals(1730000000000L, roundTrip.first().connectedAt)
    }

    @Test
    fun buildsValidToolResultEnvelope() {
        val payload = JSONObject().put("ok", true).put("filledCount", 3)
        val raw = McpProtocolHelper.buildToolResultEnvelope("call-42", ok = true, payload = payload)
        val parsed = JSONObject(raw)
        assertEquals("tool_result", parsed.getString("type"))
        assertEquals("call-42", parsed.getString("callId"))
        assertTrue(parsed.getBoolean("ok"))
        assertEquals(3, parsed.getJSONObject("result").getInt("filledCount"))
    }
}
