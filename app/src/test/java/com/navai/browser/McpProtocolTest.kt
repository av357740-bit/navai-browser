package com.navai.browser

import com.navai.browser.mcp.McpProtocolHelper
import com.navai.browser.mcp.McpToolNames
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpProtocolTest {

    @Test
    fun verifiesExactEightMcpTools() {
        assertEquals(8, McpToolNames.ALL_TOOLS.size)
        assertTrue(McpProtocolHelper.isKnownTool("browser_get_active_tab"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_open_url"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_get_form_snapshot"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_fill_fields"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_select_dropdown"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_click_element"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_scroll_and_read"))
        assertTrue(McpProtocolHelper.isKnownTool("browser_wait_for_human_step"))
        assertFalse(McpProtocolHelper.isKnownTool("browser_upload_file_secretly"))
    }

    @Test
    fun buildsRelayWebSocketAndPublicMcpUrlsCorrectly() {
        val ws = McpProtocolHelper.buildRelayWebSocketUrl("https://navai-mcp.workers.dev/").getOrThrow()
        assertEquals("wss://navai-mcp.workers.dev/ws/device", ws)

        val stableKey = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718"
        val universalWs = McpProtocolHelper.buildRelayWebSocketUrl(
            "https://navai-mcp.workers.dev/",
            deviceKey = stableKey
        ).getOrThrow()
        assertEquals("wss://navai-mcp.workers.dev/ws/device?key=$stableKey", universalWs)

        val localWs = McpProtocolHelper.buildRelayWebSocketUrl("http://127.0.0.1:8787").getOrThrow()
        assertEquals("ws://127.0.0.1:8787/ws/device", localWs)

        assertTrue(McpProtocolHelper.buildRelayWebSocketUrl("http://insecure-relay.example.com").isFailure)
        assertTrue(McpProtocolHelper.buildRelayWebSocketUrl("ws://insecure-relay.example.com/ws/device").isFailure)

        val publicUrl = McpProtocolHelper.buildPublicMcpUrl(
            baseUrl = "https://navai-mcp.workers.dev/",
            mcpPath = "/mcp",
            token = stableKey
        )
        assertEquals("https://navai-mcp.workers.dev/mcp?session=$stableKey", publicUrl)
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
