package com.navai.browser

import com.navai.browser.mcp.SafetyPauseReason
import com.navai.browser.mcp.ZeroMcpAction
import com.navai.browser.mcp.ZeroMcpJsonRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroMcpJsonRunnerTest {

    @Test
    fun parsesMarkdownFencedJsonActionsSafely() {
        val aiReply = """
            Here is your form fill plan:
            ```json
            {
              "actions": [
                {"type": "fill", "id": "navai-1", "label": "Applicant Name", "value": "Aarav Kumar"},
                {"type": "select", "id": "navai-2", "option": "Bihar", "waitForCascadeMs": 1500},
                {"type": "click", "id": "navai-9", "label": "Preview Draft"}
              ]
            }
            ```
        """.trimIndent()

        val result = ZeroMcpJsonRunner.parseAiActionPlan(aiReply)
        assertTrue(result.isSuccess)
        val summary = result.getOrThrow()
        assertEquals(3, summary.actions.size)
        assertEquals(0, summary.safetyConvertedCount)
        assertTrue(summary.actions[0] is ZeroMcpAction.Fill)
        assertTrue(summary.actions[1] is ZeroMcpAction.Select)
        assertTrue(summary.actions[2] is ZeroMcpAction.Click)
    }

    @Test
    fun convertsUnsafeFileUploadPasswordAndFinalSubmitIntoHumanPauses() {
        val unsafeAiReply = """
            {
              "actions": [
                {"type": "fill", "id": "navai-file", "fieldType": "file", "value": "/sdcard/photo.jpg"},
                {"type": "fill", "id": "navai-pwd", "fieldType": "password", "value": "secret123"},
                {"type": "click", "id": "navai-submit", "label": "Final Submit Application"}
              ]
            }
        """.trimIndent()

        val summary = ZeroMcpJsonRunner.parseAiActionPlan(unsafeAiReply).getOrThrow()
        assertEquals(3, summary.safetyConvertedCount)

        val first = summary.actions[0] as ZeroMcpAction.Pause
        assertEquals(SafetyPauseReason.MANUAL_FILE_UPLOAD, first.reason)

        val second = summary.actions[1] as ZeroMcpAction.Pause
        assertEquals(SafetyPauseReason.USER_REVIEW, second.reason)

        val third = summary.actions[2] as ZeroMcpAction.Pause
        assertEquals(SafetyPauseReason.PAYMENT_OR_SUBMIT, third.reason)
    }

    @Test
    fun buildsPromptWithStrictZeroPiiSafetyInstructions() {
        val prompt = ZeroMcpJsonRunner.buildCopyPrompt(
            pageTitle = "Bihar RTPS Caste Form",
            pageUrl = "https://serviceonline.bihar.gov.in/",
            snapshotJson = """{"fields":[]}"""
        )
        assertTrue(prompt.contains("NEVER click Final Submit"))
        assertTrue(prompt.contains("MANUAL_FILE_UPLOAD"))
        assertTrue(prompt.contains("Bihar RTPS Caste Form"))
    }
}
