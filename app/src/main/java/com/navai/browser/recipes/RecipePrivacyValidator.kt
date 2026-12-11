package com.navai.browser.recipes

import com.navai.browser.mcp.SensitiveDomainGuard
import org.json.JSONObject
import java.net.URI

sealed class RecipeValidationResult {
    data class Valid(val sanitizedPayload: FormRecipePayload) : RecipeValidationResult()
    data class Rejected(val reason: String) : RecipeValidationResult()
}

/**
 * Pure JVM hard privacy guardrail for Zero-Token Form Recipes.
 * Guarantees NO personal data, NO answer values, NO passwords/OTPs/CAPTCHAs/file uploads
 * can ever be persisted inside a FormRecipeEntity.
 */
object RecipePrivacyValidator {

    private val ALLOWED_FIELD_KEYS = setOf("selector", "fallbackLabel", "fieldKey", "inputType")

    private val FORBIDDEN_JSON_KEYS = setOf(
        "value", "values", "answer", "answers", "filledvalue", "userdata",
        "defaultvalue", "textvalue", "pii", "personaldata", "secret", "token", "cookie"
    )

    // Detects accidental PII embedded inside labels/keys (Aadhaar 12-digit, Indian mobile, email, PAN, DOB)
    private val AADHAAR_PATTERN = Regex("""\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b""")
    private val PHONE_PATTERN = Regex("""\b(?:\+91[\s-]?)?[6-9]\d{9}\b""")
    private val EMAIL_PATTERN = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val PAN_PATTERN = Regex("""\b[A-Z]{5}\d{4}[A-Z]\b""")
    private val DATE_VALUE_PATTERN = Regex("""\b\d{2}[/-]\d{2}[/-]\d{4}\b""")

    /**
     * Validates raw recipe JSON before saving to Room.
     * Rejects any unexpected answer/value keys, sensitive domains, manual-only fields, or PII patterns.
     */
    fun validateRawRecipeJson(rawJson: String, pageUrl: String? = null): RecipeValidationResult {
        if (!pageUrl.isNullOrBlank() && SensitiveDomainGuard.isSensitiveDomain(pageUrl)) {
            return RecipeValidationResult.Rejected(
                "Recipes are permanently blocked on banking, payment, UPI, and UIDAI auth domains."
            )
        }

        val root = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return RecipeValidationResult.Rejected("Invalid recipe JSON format.")

        val domain = root.optString("domain").trim().lowercase().removePrefix("www.")
        val pathPattern = root.optString("pathPattern").trim().ifBlank { "/" }
        if (domain.isBlank() || !domain.contains('.')) {
            return RecipeValidationResult.Rejected("Recipe must specify a valid domain.")
        }
        if (SensitiveDomainGuard.isSensitiveDomain("https://$domain$pathPattern")) {
            return RecipeValidationResult.Rejected(
                "Recipes cannot target sensitive financial/payment domain ($domain)."
            )
        }

        val fieldsArr = root.optJSONArray("fields")
            ?: return RecipeValidationResult.Rejected("Recipe must include a 'fields' array.")
        if (fieldsArr.length() == 0) {
            return RecipeValidationResult.Rejected("Recipe contains zero usable form fields.")
        }

        val sanitized = mutableListOf<RecipeFieldMapping>()
        for (i in 0 until fieldsArr.length()) {
            val obj = fieldsArr.optJSONObject(i)
                ?: return RecipeValidationResult.Rejected("Malformed field entry at index $i.")

            // Strictly block ANY extra/value key in field JSON
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val lower = key.lowercase()
                if (lower in FORBIDDEN_JSON_KEYS || key !in ALLOWED_FIELD_KEYS) {
                    return RecipeValidationResult.Rejected(
                        "Zero-PII Guard rejected forbidden recipe property '$key'. Only structural selectors & canonical keys are allowed."
                    )
                }
            }

            val selector = obj.optString("selector").trim()
            val fallbackLabel = obj.optString("fallbackLabel").trim()
            val rawFieldKey = obj.optString("fieldKey").trim()
            val inputType = obj.optString("inputType", "text").trim().lowercase()

            if (selector.isBlank() && fallbackLabel.isBlank()) {
                continue
            }

            // Reject password, OTP, CAPTCHA, CVV, card, and file upload fields
            val manualReason = SensitiveDomainGuard.detectManualOnlyField(
                type = inputType,
                name = rawFieldKey,
                id = selector,
                label = fallbackLabel
            )
            if (manualReason != null) {
                return RecipeValidationResult.Rejected(
                    "Zero-PII Guard blocked manual/sensitive field '$rawFieldKey' ($manualReason)."
                )
            }

            if (containsAccidentalPii(selector) ||
                containsAccidentalPii(fallbackLabel) ||
                containsAccidentalPii(rawFieldKey)
            ) {
                return RecipeValidationResult.Rejected(
                    "Zero-PII Guard detected personal identifier pattern inside recipe metadata."
                )
            }

            val canonicalKey = canonicalizeFieldKey(rawFieldKey.ifBlank { fallbackLabel.ifBlank { selector } })
            if (canonicalKey.isBlank()) continue

            sanitized.add(
                RecipeFieldMapping(
                    selector = selector,
                    fallbackLabel = fallbackLabel.take(64),
                    fieldKey = canonicalKey,
                    inputType = inputType.ifBlank { "text" }
                )
            )
        }

        if (sanitized.isEmpty()) {
            return RecipeValidationResult.Rejected("No safe non-sensitive fields remained after validation.")
        }

        return RecipeValidationResult.Valid(
            FormRecipePayload(
                domain = domain,
                pathPattern = pathPattern,
                fields = sanitized.distinctBy { "${it.selector}|${it.fieldKey}" }
            )
        )
    }

    fun containsAccidentalPii(text: String): Boolean {
        if (text.isBlank()) return false
        return AADHAAR_PATTERN.containsMatchIn(text) ||
            PHONE_PATTERN.containsMatchIn(text) ||
            EMAIL_PATTERN.containsMatchIn(text) ||
            PAN_PATTERN.containsMatchIn(text) ||
            DATE_VALUE_PATTERN.containsMatchIn(text)
    }

    fun canonicalizeFieldKey(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
    }

    fun matchesUrl(url: String, recipeDomain: String, pathPattern: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        val targetDomain = recipeDomain.trim().lowercase().removePrefix("www.")
        if (host != targetDomain && !host.endsWith(".$targetDomain")) return false

        val cleanPattern = pathPattern.trim().ifBlank { "/" }
        if (cleanPattern == "/" || cleanPattern == "*") return true
        val actualPath = (uri.path ?: "/").lowercase()
        val prefix = cleanPattern.lowercase().trimEnd('*')
        return actualPath.startsWith(prefix)
    }

    /**
     * Parses a user's transient RAM-only "key: value" or "key = value" text block.
     * Caller MUST wipe the returned MutableMap immediately after filling!
     */
    fun parseTransientKeyValues(rawInput: String): MutableMap<String, String> {
        val map = LinkedHashMap<String, String>()
        for (line in rawInput.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val sepIdx = trimmed.indexOf(':').takeIf { it > 0 } ?: trimmed.indexOf('=').takeIf { it > 0 } ?: continue
            val rawKey = trimmed.substring(0, sepIdx).trim()
            val value = trimmed.substring(sepIdx + 1).trim()
            val canonical = canonicalizeFieldKey(rawKey)
            if (canonical.isNotEmpty() && value.isNotEmpty()) {
                map[canonical] = value
            }
        }
        return map
    }

    /**
     * Explicitly overwrites and clears transient RAM map entries after form fill.
     */
    fun wipeTransientRamMap(map: MutableMap<String, String>) {
        val keys = map.keys.toList()
        for (k in keys) {
            map[k] = ""
        }
        map.clear()
    }
}
