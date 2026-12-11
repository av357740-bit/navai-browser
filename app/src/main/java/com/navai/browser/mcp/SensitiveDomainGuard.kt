package com.navai.browser.mcp

import java.net.URI

/**
 * Pure JVM Safety Shield & Sensitive Domain Guard.
 * Enforces hard, non-bypassable restrictions against Incognito automation,
 * banking/payment/UPI/UIDAI-auth domains, passwords/OTPs/CVVs, file uploads, and Final Submit.
 */
sealed class DomainGuardResult {
    data object Allowed : DomainGuardResult()
    data class Blocked(val reason: String) : DomainGuardResult()
}

object SensitiveDomainGuard {

    /**
     * Hardcoded core blocklist that CANNOT be disabled by AI or user scripts.
     */
    val CORE_BLOCKED_DOMAINS: Set<String> = setOf(
        "sbi.co.in",
        "onlinesbi.sbi",
        "onlinesbi.com",
        "hdfcbank.com",
        "icicibank.com",
        "axisbank.com",
        "kotak.com",
        "pnbindia.in",
        "bankofbaroda.in",
        "canarabank.com",
        "unionbankofindia.co.in",
        "razorpay.com",
        "paytm.com",
        "paytm.in",
        "phonepe.com",
        "sbicard.com",
        "billdesk.com",
        "ccavenue.com",
        "payu.in",
        "payubiz.in",
        "npci.org.in",
        "cashfree.com",
        "juspay.in",
        "instamojo.com",
        "bharatpe.com",
        "mobikwik.com",
        "freecharge.in",
        "pay.google.com"
    )

    private val UIDAI_AUTH_KEYWORDS = listOf(
        "auth", "otp", "login", "ekyc", "biometric", "verify", "resident-login", "myaadhaar"
    )

    private val FINAL_SUBMIT_REGEX = Regex(
        "\\b(final\\s*submit|submit\\s*application|confirm\\s*(&|and)?\\s*pay|pay\\s*now|make\\s*payment|proceed\\s*to\\s*pay|complete\\s*payment|lock\\s*application|authorize\\s*payment|place\\s*order)\\b|अंतिम\\s*सबमिट|भुगतान",
        RegexOption.IGNORE_CASE
    )

    private val PASSWORD_OR_CARD_REGEX = Regex(
        "(?:^|[^a-z])(password|passcode|passwd|cvv|cvc|card[\\s_-]*number|credit[\\s_-]*card|debit[\\s_-]*card|atm[\\s_-]*pin|upi[\\s_-]*pin|mpin|tpin)(?:$|[^a-z])",
        RegexOption.IGNORE_CASE
    )

    private val OTP_REGEX = Regex(
        "(?:^|[^a-z])(otp|one[\\s_-]*time[\\s_-]*password|verification[\\s_-]*code|sms[\\s_-]*code)(?:$|[^a-z])",
        RegexOption.IGNORE_CASE
    )

    private val CAPTCHA_REGEX = Regex(
        "(?:^|[^a-z])(captcha|security[\\s_-]*code|word[\\s_-]*verification|enter[\\s_-]*code)(?:$|[^a-z])",
        RegexOption.IGNORE_CASE
    )

    fun evaluateTabAccess(
        url: String,
        isIncognito: Boolean,
        customBlockedDomains: Set<String> = emptySet()
    ): DomainGuardResult {
        if (isIncognito) {
            return DomainGuardResult.Blocked(
                "Incognito tabs are strictly protected — AI MCP cannot read or control Incognito tabs."
            )
        }

        val trimmed = url.trim()
        if (trimmed.isBlank() || trimmed.startsWith("navai://", ignoreCase = true)) {
            return DomainGuardResult.Allowed
        }

        val uri = runCatching { URI(trimmed) }.getOrNull()
        val host = uri?.host?.lowercase()?.removePrefix("www.") ?: ""
        val pathAndQuery = ((uri?.path ?: "") + "?" + (uri?.query ?: "")).lowercase()

        if (host.isBlank()) {
            return DomainGuardResult.Allowed
        }

        val allBlocked = CORE_BLOCKED_DOMAINS + customBlockedDomains.map {
            it.trim().lowercase().removePrefix("www.")
        }.filter { it.isNotBlank() }

        val matchedBlocked = allBlocked.firstOrNull { domain ->
            host == domain || host.endsWith(".$domain")
        }
        if (matchedBlocked != null) {
            return DomainGuardResult.Blocked(
                "Safety Shield: AI automation is blocked on sensitive banking/payment domain ($matchedBlocked)."
            )
        }

        // Block UIDAI authentication / OTP / eKYC portals while still allowing static info pages
        if (host == "uidai.gov.in" || host.endsWith(".uidai.gov.in")) {
            val isAuthFlow = host.startsWith("myaadhaar.") ||
                UIDAI_AUTH_KEYWORDS.any { kw -> pathAndQuery.contains(kw) }
            if (isAuthFlow) {
                return DomainGuardResult.Blocked(
                    "Safety Shield: UIDAI Aadhaar authentication/OTP portals must be completed manually."
                )
            }
        }

        return DomainGuardResult.Allowed
    }

    /**
     * Convenience check for non-Incognito sensitive domains (banking, payment, UPI, UIDAI auth).
     * Used by UserscriptEngine and Phase 4 FormRecipeRecorder.
     */
    fun isSensitiveDomain(
        url: String,
        customBlockedDomains: Set<String> = emptySet()
    ): Boolean {
        return evaluateTabAccess(
            url = url,
            isIncognito = false,
            customBlockedDomains = customBlockedDomains
        ) is DomainGuardResult.Blocked
    }

    /**
     * Evaluates whether a field metadata descriptor is forbidden for AI autofill.
     * Returns a SafetyPauseReason if manual user intervention is required, or null if safe.
     */
    fun detectManualOnlyField(
        type: String,
        name: String = "",
        id: String = "",
        label: String = ""
    ): SafetyPauseReason? {
        val t = type.trim().lowercase()
        val combined = "$t $name $id $label"

        if (t == "file") return SafetyPauseReason.MANUAL_FILE_UPLOAD
        if (t == "password" || PASSWORD_OR_CARD_REGEX.containsMatchIn(combined)) {
            return SafetyPauseReason.USER_REVIEW
        }
        if (OTP_REGEX.containsMatchIn(combined)) {
            return SafetyPauseReason.OTP_VERIFICATION
        }
        if (CAPTCHA_REGEX.containsMatchIn(combined)) {
            return SafetyPauseReason.CAPTCHA
        }
        return null
    }

    fun isFinalSubmitOrPaymentText(labelOrText: String): Boolean {
        return FINAL_SUBMIT_REGEX.containsMatchIn(labelOrText)
    }

    fun isSensitiveValueKey(fieldHint: String): Boolean {
        return PASSWORD_OR_CARD_REGEX.containsMatchIn(fieldHint) ||
            OTP_REGEX.containsMatchIn(fieldHint)
    }
}
