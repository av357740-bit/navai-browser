package com.navai.browser

import com.navai.browser.mcp.DomainGuardResult
import com.navai.browser.mcp.SafetyPauseReason
import com.navai.browser.mcp.SensitiveDomainGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveDomainGuardTest {

    @Test
    fun incognitoTabsAreAlwaysBlocked() {
        val result = SensitiveDomainGuard.evaluateTabAccess(
            url = "https://serviceonline.bihar.gov.in/form",
            isIncognito = true
        )
        assertTrue(result is DomainGuardResult.Blocked)
    }

    @Test
    fun coreBankingAndPaymentDomainsAreBlocked() {
        val blockedUrls = listOf(
            "https://retail.onlinesbi.sbi/retail/login.htm",
            "https://netbanking.hdfcbank.com/netbanking/",
            "https://infinity.icicibank.com/corp/Login",
            "https://api.razorpay.com/v1/checkout/embedded",
            "https://securegw.paytm.in/theia/processTransaction",
            "https://www.paytm.com/payments",
            "https://pgi.billdesk.com/pgidsk/PGIMerchantPayment",
            "https://secure.ccavenue.com/transaction/transaction.do",
            "https://www.npci.org.in/upi",
            "https://myaadhaar.uidai.gov.in/portal"
        )
        blockedUrls.forEach { url ->
            val res = SensitiveDomainGuard.evaluateTabAccess(url, isIncognito = false)
            assertTrue("Expected blocked for $url", res is DomainGuardResult.Blocked)
        }
    }

    @Test
    fun governmentFormPortalsAreAllowedOnNormalTabs() {
        val allowedUrls = listOf(
            "https://serviceonline.bihar.gov.in/",
            "https://ssc.gov.in/portal/apply",
            "https://scholarships.gov.in/fresh/newstdRegfrmInstruction",
            "https://parivahan.gov.in/parivahan/",
            "https://www.digilocker.gov.in/"
        )
        allowedUrls.forEach { url ->
            val res = SensitiveDomainGuard.evaluateTabAccess(url, isIncognito = false)
            assertTrue("Expected allowed for $url", res is DomainGuardResult.Allowed)
        }
    }

    @Test
    fun customUserBlockedDomainsAreRespected() {
        val res = SensitiveDomainGuard.evaluateTabAccess(
            url = "https://portal.myprivatebank.example.org/login",
            isIncognito = false,
            customBlockedDomains = setOf("myprivatebank.example.org")
        )
        assertTrue(res is DomainGuardResult.Blocked)
    }

    @Test
    fun sensitiveFieldsRequireManualHumanIntervention() {
        assertEquals(
            SafetyPauseReason.MANUAL_FILE_UPLOAD,
            SensitiveDomainGuard.detectManualOnlyField(type = "file", name = "photo")
        )
        assertEquals(
            SafetyPauseReason.USER_REVIEW,
            SensitiveDomainGuard.detectManualOnlyField(type = "password", name = "pwd")
        )
        assertEquals(
            SafetyPauseReason.OTP_VERIFICATION,
            SensitiveDomainGuard.detectManualOnlyField(type = "text", label = "Enter Mobile OTP")
        )
        assertEquals(
            SafetyPauseReason.CAPTCHA,
            SensitiveDomainGuard.detectManualOnlyField(type = "text", name = "captcha_input")
        )
        assertNull(
            SensitiveDomainGuard.detectManualOnlyField(type = "text", label = "Applicant Full Name")
        )
    }

    @Test
    fun finalSubmitAndPaymentButtonsAreDetected() {
        assertTrue(SensitiveDomainGuard.isFinalSubmitOrPaymentText("Final Submit"))
        assertTrue(SensitiveDomainGuard.isFinalSubmitOrPaymentText("Confirm & Pay ₹100"))
        assertTrue(SensitiveDomainGuard.isFinalSubmitOrPaymentText("अंतिम सबमिट करें"))
        assertTrue(!SensitiveDomainGuard.isFinalSubmitOrPaymentText("Preview Draft"))
    }
}
