package com.navai.browser.recipes

import android.webkit.WebView
import com.navai.browser.data.FormRecipeDao
import com.navai.browser.mcp.DomBridgeController
import com.navai.browser.mcp.SensitiveDomainGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI

sealed class RecipeSaveOutcome {
    data class Saved(val entity: FormRecipeEntity, val fieldCount: Int) : RecipeSaveOutcome()
    data class Failed(val reason: String) : RecipeSaveOutcome()
}

/**
 * Extracts ONLY anonymized form structure (domain, pathPattern, CSS selector, fallbackLabel, canonical fieldKey)
 * from the active WebView via Phase 2's DomBridgeController.
 * STRICT ZERO-PII: Never reads or persists any filled user input values!
 */
class FormRecipeRecorder(
    private val domBridgeController: DomBridgeController,
    private val formRecipeDao: FormRecipeDao
) {
    suspend fun recordFromCurrentPage(
        webView: WebView,
        pageUrl: String,
        customName: String? = null
    ): RecipeSaveOutcome {
        if (SensitiveDomainGuard.isSensitiveDomain(pageUrl)) {
            return RecipeSaveOutcome.Failed(
                "Safety Shield: Banking, payment, UPI, and UIDAI auth forms cannot be saved as recipes."
            )
        }

        val uri = runCatching { URI(pageUrl.trim()) }.getOrNull()
            ?: return RecipeSaveOutcome.Failed("Unsupported page URL for form recipe.")
        val domain = uri.host?.lowercase()?.removePrefix("www.").orEmpty()
        val pathPattern = (uri.path ?: "/").ifBlank { "/" }
        if (domain.isBlank()) {
            return RecipeSaveOutcome.Failed("Cannot save recipe for local/home page.")
        }

        val snapshot = domBridgeController.getFormSnapshot(webView)
        if (!snapshot.optBoolean("ok", true) && snapshot.has("error")) {
            return RecipeSaveOutcome.Failed(snapshot.optString("error", "Could not inspect page fields."))
        }

        val fieldsArr = snapshot.optJSONArray("fields")
            ?: return RecipeSaveOutcome.Failed("No fillable form fields found on this page.")

        val mappings = mutableListOf<RecipeFieldMapping>()
        for (i in 0 until fieldsArr.length()) {
            val f = fieldsArr.optJSONObject(i) ?: continue
            val inputType = f.optString("type", "text").trim().lowercase()
            val name = f.optString("name", "").trim()
            val domId = f.optString("domId", "").trim()
            val navaiId = f.optString("navaiId", f.optString("id", "")).trim()
            val label = f.optString("label", "").trim()
            val manualOnly = f.optBoolean("manualOnly", false)

            // Hard skip buttons, manual-only, password, OTP, CAPTCHA, and file inputs
            if (inputType == "button" || inputType == "submit" || manualOnly ||
                SensitiveDomainGuard.detectManualOnlyField(inputType, name, domId.ifBlank { navaiId }, label) != null
            ) {
                continue
            }

            // Build structural selector ONLY (zero values! Never persist ephemeral n_1 IDs)
            val selector = when {
                domId.isNotBlank() && !domId.startsWith("navai_") -> "#$domId"
                name.isNotBlank() -> "[name=\"$name\"]"
                else -> f.optString("selector", "").trim()
            }
            val canonicalKey = RecipePrivacyValidator.canonicalizeFieldKey(
                label.ifBlank { name.ifBlank { domId } }
            )
            if (canonicalKey.isBlank()) continue
            if (RecipePrivacyValidator.containsAccidentalPii(label) ||
                RecipePrivacyValidator.containsAccidentalPii(selector)
            ) {
                continue
            }

            mappings.add(
                RecipeFieldMapping(
                    selector = selector,
                    fallbackLabel = label.ifBlank { name.ifBlank { canonicalKey } }.take(64),
                    fieldKey = canonicalKey,
                    inputType = inputType
                )
            )
        }

        if (mappings.isEmpty()) {
            return RecipeSaveOutcome.Failed("No safe non-sensitive form fields found to save.")
        }

        val candidate = FormRecipePayload(
            domain = domain,
            pathPattern = pathPattern,
            fields = mappings.distinctBy { it.fieldKey }
        )

        return when (val validated = RecipePrivacyValidator.validateRawRecipeJson(candidate.toJsonString(), pageUrl)) {
            is RecipeValidationResult.Rejected -> RecipeSaveOutcome.Failed(validated.reason)
            is RecipeValidationResult.Valid -> {
                val safeTitle = customName?.trim()?.takeIf { it.isNotBlank() }
                    ?: snapshot.optString("title").trim().take(48).ifBlank { "$domain Form Recipe" }
                val entity = FormRecipeEntity(
                    recipeName = safeTitle,
                    domain = validated.sanitizedPayload.domain,
                    pathPattern = validated.sanitizedPayload.pathPattern,
                    fieldMappingJson = validated.sanitizedPayload.toJsonString()
                )
                val insertedId = withContext(Dispatchers.IO) {
                    formRecipeDao.upsert(entity)
                }
                RecipeSaveOutcome.Saved(
                    entity = entity.copy(id = insertedId),
                    fieldCount = validated.sanitizedPayload.fields.size
                )
            }
        }
    }
}
