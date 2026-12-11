package com.navai.browser.plugins

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserscriptMatcherTest {

    @Test
    fun parsesTampermonkeyMetadataBlockCleanly() {
        val source = """
            // ==UserScript==
            // @name         Article Cleaner
            // @description  Removes sticky headers on blogs
            // @match        https://*.wikipedia.org/*
            // @match        *://*.example.com/news/*
            // @exclude      https://en.wikipedia.org/wiki/Special:*
            // @run-at       document-start
            // ==/UserScript==
            console.log('ready');
        """.trimIndent()

        val meta = UserscriptMatcher.parseMetadata(source)
        assertEquals("Article Cleaner", meta.name)
        assertEquals("Removes sticky headers on blogs", meta.description)
        assertEquals(2, meta.matches.size)
        assertEquals(1, meta.excludes.size)
        assertEquals("document-start", meta.runAt)
    }

    @Test
    fun matchesWildcardPatternsAndRespectsExcludes() {
        val matches = listOf("https://*.wikipedia.org/*")
        val excludes = listOf("https://en.wikipedia.org/wiki/Special:*")

        assertTrue(UserscriptMatcher.shouldInject("https://en.wikipedia.org/wiki/India", matches, excludes))
        assertTrue(UserscriptMatcher.shouldInject("https://wikipedia.org/wiki/India", matches, excludes))
        assertFalse(UserscriptMatcher.shouldInject("https://en.wikipedia.org/wiki/Special:Search", matches, excludes))
        assertFalse(UserscriptMatcher.shouldInject("https://example.org/page", matches, excludes))
    }

    @Test
    fun neverInjectsOnBankingPaymentUpiOrUidaiAuthDomains() {
        val catchAll = listOf("*://*/*")
        assertFalse(UserscriptMatcher.shouldInject("https://retail.onlinesbi.sbi/retail/login.htm", catchAll, emptyList()))
        assertFalse(UserscriptMatcher.shouldInject("https://netbanking.hdfcbank.com/netbanking/", catchAll, emptyList()))
        assertFalse(UserscriptMatcher.shouldInject("https://api.razorpay.com/v1/checkout", catchAll, emptyList()))
        assertFalse(UserscriptMatcher.shouldInject("https://paytm.in/checkout", catchAll, emptyList()))
        assertFalse(UserscriptMatcher.shouldInject("https://myaadhaar.uidai.gov.in/login", catchAll, emptyList()))
    }

    @Test
    fun neverInjectsDuringSensitiveMcpStep() {
        assertFalse(
            UserscriptMatcher.shouldInject(
                url = "https://en.wikipedia.org/wiki/India",
                matchPatterns = listOf("*://*/*"),
                excludePatterns = emptyList(),
                sensitiveMcpStepActive = true
            )
        )
    }
}
