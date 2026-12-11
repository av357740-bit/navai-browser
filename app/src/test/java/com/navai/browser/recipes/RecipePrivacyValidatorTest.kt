package com.navai.browser.recipes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipePrivacyValidatorTest {

    @Test
    fun `accepts clean anonymized government form structure with zero PII`() {
        val cleanJson = """
            {
              "domain": "serviceonline.bihar.gov.in",
              "pathPattern": "/caste",
              "fields": [
                { "selector": "#applicantName", "fallbackLabel": "Applicant Full Name", "fieldKey": "applicant_name", "inputType": "text" },
                { "selector": "#state", "fallbackLabel": "State", "fieldKey": "state", "inputType": "select" },
                { "selector": "#district", "fallbackLabel": "District", "fieldKey": "district", "inputType": "select" }
              ]
            }
        """.trimIndent()

        val result = RecipePrivacyValidator.validateRawRecipeJson(cleanJson)
        assertTrue(result is RecipeValidationResult.Valid)
        val payload = (result as RecipeValidationResult.Valid).sanitizedPayload
        assertEquals(3, payload.fields.size)
        assertEquals("applicant_name", payload.fields[0].fieldKey)
    }

    @Test
    fun `rejects any recipe containing answer values or PII keys`() {
        val piiJson = """
            {
              "domain": "serviceonline.bihar.gov.in",
              "pathPattern": "/caste",
              "fields": [
                { "selector": "#applicantName", "fallbackLabel": "Applicant Name", "fieldKey": "applicant_name", "inputType": "text", "value": "Aarav Kumar" }
              ]
            }
        """.trimIndent()

        val result = RecipePrivacyValidator.validateRawRecipeJson(piiJson)
        assertTrue(result is RecipeValidationResult.Rejected)
    }

    @Test
    fun `rejects password, OTP, CAPTCHA, and file upload fields from recipes`() {
        val forbiddenFields = listOf(
            """{ "selector": "#pwd", "fallbackLabel": "Password", "fieldKey": "user_password", "inputType": "password" }""",
            """{ "selector": "#otp", "fallbackLabel": "Mobile OTP", "fieldKey": "mobile_otp", "inputType": "text" }""",
            """{ "selector": "#cap", "fallbackLabel": "Security CAPTCHA", "fieldKey": "captcha_code", "inputType": "text" }""",
            """{ "selector": "#photo", "fallbackLabel": "Passport Photo", "fieldKey": "passport_photo", "inputType": "file" }"""
        )

        for (fieldJson in forbiddenFields) {
            val raw = """{"domain":"serviceonline.bihar.gov.in","pathPattern":"/","fields":[$fieldJson]}"""
            val res = RecipePrivacyValidator.validateRawRecipeJson(raw)
            assertTrue("Expected rejection for $fieldJson", res is RecipeValidationResult.Rejected)
        }
    }

    @Test
    fun `rejects recipes targeting banking or payment domains and accidental Aadhaar or phone numbers`() {
        val bankJson = """
            {
              "domain": "onlinesbi.sbi",
              "pathPattern": "/retail",
              "fields": [{ "selector": "#u", "fallbackLabel": "User", "fieldKey": "user", "inputType": "text" }]
            }
        """.trimIndent()
        assertTrue(RecipePrivacyValidator.validateRawRecipeJson(bankJson) is RecipeValidationResult.Rejected)

        val aadhaarLeak = """
            {
              "domain": "serviceonline.bihar.gov.in",
              "pathPattern": "/",
              "fields": [{ "selector": "#f1", "fallbackLabel": "2345 6789 0123", "fieldKey": "id_num", "inputType": "text" }]
            }
        """.trimIndent()
        assertTrue(RecipePrivacyValidator.validateRawRecipeJson(aadhaarLeak) is RecipeValidationResult.Rejected)
    }

    @Test
    fun `transient RAM key-value parser extracts fields and wipes completely`() {
        val map = RecipePrivacyValidator.parseTransientKeyValues(
            """
            Applicant Name: Aarav Kumar
            State = Bihar
            District: Patna
            """.trimIndent()
        )
        assertEquals("Aarav Kumar", map["applicant_name"])
        assertEquals("Bihar", map["state"])
        assertEquals("Patna", map["district"])

        RecipePrivacyValidator.wipeTransientRamMap(map)
        assertTrue(map.isEmpty())
        assertFalse(map.containsKey("applicant_name"))
    }
}
