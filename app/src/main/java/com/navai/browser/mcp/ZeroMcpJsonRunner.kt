package com.navai.browser.mcp

import org.json.JSONArray
import org.json.JSONObject

/**
 * Parsed safe actions for Free Copy-Paste AI Mode (Zero-MCP Mode).
 * Works with ANY free AI chat (Claude, ChatGPT, Gemini, Sarvam, DeepSeek, Grok, Perplexity).
 */
sealed class ZeroMcpAction {
    data class Fill(val id: String, val value: String) : ZeroMcpAction()
    data class Select(val id: String, val option: String, val waitForCascadeMs: Long = 2000L) : ZeroMcpAction()
    data class Click(val id: String, val label: String = "") : ZeroMcpAction()
    data class Pause(val reason: SafetyPauseReason, val message: String, val fieldId: String? = null) : ZeroMcpAction()
}

data class ZeroMcpParseSummary(
    val actions: List<ZeroMcpAction>,
    val safetyConvertedCount: Int
)

/**
 * Pure JVM prompt builder & JSON plan sanitizer for Zero-MCP Copy-Paste Mode.
 * Strict Zero-PII: only runs transiently in memory, never writes values to disk.
 */
object ZeroMcpJsonRunner {

    fun buildCopyPrompt(
        pageTitle: String,
        pageUrl: String,
        snapshotJson: String
    ): String {
        return buildString {
            appendLine("You are helping me fill a web form inside NavAI Browser.")
            appendLine("Page: $pageTitle ($pageUrl)")
            appendLine()
            appendLine("STRICT SAFETY RULES:")
            appendLine("1. Return ONLY a valid JSON object with an \"actions\" array (no extra prose).")
            appendLine("2. Allowed action types: \"fill\", \"select\", \"click\", \"pause\".")
            appendLine("3. NEVER attempt to fill password, OTP, CAPTCHA, CVV, or file upload (<input type=\"file\">) fields — emit a \"pause\" action for those.")
            appendLine("4. NEVER click Final Submit or Payment buttons — emit a \"pause\" action with reason \"PAYMENT_OR_SUBMIT\".")
            appendLine("5. For cascading dropdowns (State -> District -> Block), emit \"select\" steps in top-down order.")
            appendLine()
            appendLine("REQUIRED JSON FORMAT:")
            appendLine("""{"actions":[{"type":"fill","id":"navai-1","value":"..."},{"type":"select","id":"navai-2","option":"Bihar"},{"type":"pause","reason":"MANUAL_FILE_UPLOAD","fieldId":"navai-5","message":"कृपया फोटो अपलोड करें"}]}""")
            appendLine()
            appendLine("FORM SNAPSHOT JSON:")
            appendLine(snapshotJson)
            appendLine()
            appendLine("Now ask me or use the details I share in this chat to produce ONLY the JSON actions object.")
        }
    }

    /**
     * Extracts and sanitizes a JSON action plan from raw AI output (supports ```json code fences).
     * Automatically converts unsafe click/fill attempts on sensitive fields into explicit Pause steps.
     */
    fun parseAiActionPlan(rawAiOutput: String): Result<ZeroMcpParseSummary> {
        val jsonText = extractJsonPayload(rawAiOutput)
            ?: return Result.failure(IllegalArgumentException("No valid JSON action plan found in pasted text."))

        return runCatching {
            val actionsArray: JSONArray = when {
                jsonText.startsWith("[") -> JSONArray(jsonText)
                else -> {
                    val root = JSONObject(jsonText)
                    when {
                        root.has("actions") -> root.getJSONArray("actions")
                        root.has("steps") -> root.getJSONArray("steps")
                        root.has("fields") -> {
                            // Support shorthand {"fields":[{"id":"...","value":"..."}]}
                            val fields = root.getJSONArray("fields")
                            JSONArray().apply {
                                for (i in 0 until fields.length()) {
                                    val f = fields.getJSONObject(i)
                                    put(JSONObject().apply {
                                        put("type", "fill")
                                        put("id", f.optString("id"))
                                        put("value", f.optString("value"))
                                        put("label", f.optString("label"))
                                    })
                                }
                            }
                        }
                        else -> throw IllegalArgumentException("JSON must contain an \"actions\" array.")
                    }
                }
            }

            val parsed = mutableListOf<ZeroMcpAction>()
            var safetyConverted = 0

            for (i in 0 until actionsArray.length()) {
                val item = actionsArray.optJSONObject(i) ?: continue
                val type = item.optString("type", "").trim().lowercase()
                val id = item.optString("id", item.optString("fieldId", "")).trim()
                val labelHint = item.optString("label", "")
                val fieldTypeHint = item.optString("fieldType", "")

                when (type) {
                    "fill", "type", "input" -> {
                        val value = item.optString("value", "")
                        val sensitiveReason = SensitiveDomainGuard.detectManualOnlyField(
                            type = fieldTypeHint,
                            name = id,
                            id = id,
                            label = labelHint
                        )
                        if (sensitiveReason != null) {
                            safetyConverted++
                            parsed.add(
                                ZeroMcpAction.Pause(
                                    reason = sensitiveReason,
                                    message = sensitiveReason.defaultHindiEnglishPrompt,
                                    fieldId = id.ifBlank { null }
                                )
                            )
                        } else if (id.isNotBlank()) {
                            parsed.add(ZeroMcpAction.Fill(id = id, value = value))
                        }
                    }

                    "select", "dropdown" -> {
                        val option = item.optString("option", item.optString("value", "")).trim()
                        val waitMs = item.optLong("waitForCascadeMs", 2000L).coerceIn(300L, 4000L)
                        if (id.isNotBlank() && option.isNotBlank()) {
                            parsed.add(ZeroMcpAction.Select(id = id, option = option, waitForCascadeMs = waitMs))
                        }
                    }

                    "click", "tap" -> {
                        if (SensitiveDomainGuard.isFinalSubmitOrPaymentText(labelHint)) {
                            safetyConverted++
                            parsed.add(
                                ZeroMcpAction.Pause(
                                    reason = SafetyPauseReason.PAYMENT_OR_SUBMIT,
                                    message = SafetyPauseReason.PAYMENT_OR_SUBMIT.defaultHindiEnglishPrompt,
                                    fieldId = id.ifBlank { null }
                                )
                            )
                        } else if (id.isNotBlank()) {
                            parsed.add(ZeroMcpAction.Click(id = id, label = labelHint))
                        }
                    }

                    "pause", "wait", "human_step", "wait_for_human" -> {
                        val reason = SafetyPauseReason.fromRaw(item.optString("reason", "USER_REVIEW"))
                        val msg = item.optString("message", "").ifBlank { reason.defaultHindiEnglishPrompt }
                        parsed.add(
                            ZeroMcpAction.Pause(
                                reason = reason,
                                message = msg,
                                fieldId = id.ifBlank { null }
                            )
                        )
                    }
                }
            }

            if (parsed.isEmpty()) {
                throw IllegalArgumentException("Action plan contained 0 valid executable steps.")
            }
            ZeroMcpParseSummary(actions = parsed, safetyConvertedCount = safetyConverted)
        }
    }

    internal fun extractJsonPayload(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        // Check ```json ... ``` fenced block first
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val fenced = fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        val candidate = fenced ?: trimmed

        val firstObj = candidate.indexOf('{')
        val firstArr = candidate.indexOf('[')
        val start = when {
            firstObj == -1 && firstArr == -1 -> return null
            firstObj == -1 -> firstArr
            firstArr == -1 -> firstObj
            else -> minOf(firstObj, firstArr)
        }
        val expectedClose = if (candidate[start] == '{') '}' else ']'
        val end = candidate.lastIndexOf(expectedClose)
        if (end <= start) return null
        return candidate.substring(start, end + 1).trim()
    }
}
