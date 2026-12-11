package com.navai.browser.recipes

import android.webkit.WebView
import com.navai.browser.data.FormRecipeDao
import com.navai.browser.mcp.DomBridgeController
import com.navai.browser.mcp.DomainGuardResult
import com.navai.browser.mcp.SafetyPauseReason
import com.navai.browser.mcp.SensitiveDomainGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class RecipeRunResult(
    val ok: Boolean,
    val filledCount: Int,
    val pausedForHuman: SafetyPauseReason? = null,
    val message: String
)

/**
 * Executes a saved Zero-Token Form Recipe using transient RAM-only key/value answers.
 * - Uses Phase 2's DomBridgeController (React/Angular setters + AJAX cascading dropdown waits + visual highlight).
 * - Always respects SensitiveDomainGuard & Incognito restrictions.
 * - Guarantees immediate RAM wipe of transient values in a finally block!
 */
class FormRecipeRunner(
    private val domBridgeController: DomBridgeController,
    private val formRecipeDao: FormRecipeDao
) {
    suspend fun runRecipe(
        recipe: FormRecipeEntity,
        transientValues: MutableMap<String, String>,
        webView: WebView,
        currentUrl: String,
        isIncognito: Boolean,
        customBlockedDomains: Set<String> = emptySet()
    ): RecipeRunResult {
        try {
            val guard = SensitiveDomainGuard.evaluateTabAccess(currentUrl, isIncognito, customBlockedDomains)
            if (guard is DomainGuardResult.Blocked) {
                return RecipeRunResult(ok = false, filledCount = 0, message = guard.reason)
            }

            val payload = FormRecipePayload.fromJsonString(recipe.fieldMappingJson)
                ?: return RecipeRunResult(ok = false, filledCount = 0, message = "Recipe structure is invalid.")

            val snapshot = domBridgeController.getFormSnapshot(webView)
            val liveFields = snapshot.optJSONArray("fields") ?: JSONArray()

            // Index live DOM fields by selector, name, id, and canonical label
            val liveList = mutableListOf<JSONObject>()
            for (i in 0 until liveFields.length()) {
                liveFields.optJSONObject(i)?.let { liveList.add(it) }
            }

            val textEntries = JSONArray()
            val selectSteps = mutableListOf<Pair<String, String>>()
            var pauseReason: SafetyPauseReason? = null

            for (mapping in payload.fields) {
                val transientVal = transientValues[mapping.fieldKey]?.trim()
                    ?: transientValues[RecipePrivacyValidator.canonicalizeFieldKey(mapping.fallbackLabel)]?.trim()
                if (transientVal.isNullOrBlank()) continue

                val matchedLive = findMatchingLiveField(liveList, mapping) ?: continue
                val liveNavaiIdRaw = matchedLive.optString("navaiId", matchedLive.optString("id"))
                if (liveNavaiIdRaw.isBlank()) continue
                val liveNavaiId = liveNavaiIdRaw
                val liveDomId = matchedLive.optString("domId", "")
                val liveType = matchedLive.optString("type", "text").lowercase()
                val liveLabel = matchedLive.optString("label", mapping.fallbackLabel)

                val manualCheck = SensitiveDomainGuard.detectManualOnlyField(
                    type = liveType,
                    name = matchedLive.optString("name"),
                    id = liveDomId.ifBlank { liveNavaiId },
                    label = liveLabel
                )
                if (manualCheck != null) {
                    pauseReason = manualCheck
                    continue
                }

                if (liveType == "select" || mapping.inputType == "select") {
                    selectSteps.add(liveNavaiId to transientVal)
                } else {
                    textEntries.put(JSONObject().put("navaiId", liveNavaiId).put("value", transientVal))
                }
            }

            var filledCount = 0
            if (textEntries.length() > 0) {
                val fillRes = domBridgeController.fillFields(webView, textEntries)
                filledCount += fillRes.optInt("filledCount", textEntries.length())
            }

            // Execute dropdowns sequentially so cascading AJAX State -> District -> Block waits cleanly
            for ((dropdownId, optionValue) in selectSteps) {
                val res = domBridgeController.selectDropdown(
                    webView = webView,
                    id = dropdownId,
                    optionTextOrValue = optionValue,
                    waitForCascadeMs = 2000L
                )
                if (res.optBoolean("ok", false)) {
                    filledCount++
                }
            }

            // Detect if page has manual-only CAPTCHA / File Upload / Final Submit to remind user
            if (pauseReason == null) {
                for (lf in liveList) {
                    val lfNavaiId = lf.optString("navaiId", lf.optString("id"))
                    val lfDomId = lf.optString("domId", "")
                    val detected = SensitiveDomainGuard.detectManualOnlyField(
                        type = lf.optString("type"),
                        name = lf.optString("name"),
                        id = lfDomId.ifBlank { lfNavaiId },
                        label = lf.optString("label")
                    )
                    if (detected != null) {
                        pauseReason = detected
                        domBridgeController.highlightForHuman(webView, lfNavaiId, detected.name)
                        break
                    }
                }
            }

            withContext(Dispatchers.IO) {
                formRecipeDao.markUsed(recipe.id, System.currentTimeMillis())
            }

            val summary = if (pauseReason != null) {
                "Filled $filledCount fields (0 AI tokens) & wiped RAM. Paused for manual ${pauseReason.name}."
            } else {
                "Filled $filledCount fields in 0 AI tokens — transient RAM wiped immediately."
            }
            return RecipeRunResult(
                ok = filledCount > 0,
                filledCount = filledCount,
                pausedForHuman = pauseReason,
                message = summary
            )
        } finally {
            // MANDATORY ZERO-PII GUARANTEE: Wipe transient user values from RAM immediately!
            RecipePrivacyValidator.wipeTransientRamMap(transientValues)
        }
    }

    private fun findMatchingLiveField(
        liveFields: List<JSONObject>,
        mapping: RecipeFieldMapping
    ): JSONObject? {
        val cleanSelectorId = mapping.selector.removePrefix("#")
        val targetCanonical = mapping.fieldKey.lowercase()
        val targetLabel = mapping.fallbackLabel.lowercase()

        return liveFields.firstOrNull { lf ->
            val domId = lf.optString("domId").trim()
            val name = lf.optString("name").trim()
            val label = lf.optString("label").trim().lowercase()
            val canonicalLabel = RecipePrivacyValidator.canonicalizeFieldKey(label)
            (cleanSelectorId.isNotBlank() && domId.equals(cleanSelectorId, ignoreCase = true)) ||
                (name.isNotBlank() && mapping.selector == "[name=\"$name\"]") ||
                canonicalLabel == targetCanonical ||
                (targetLabel.isNotBlank() && label.contains(targetLabel))
        }
    }
}
