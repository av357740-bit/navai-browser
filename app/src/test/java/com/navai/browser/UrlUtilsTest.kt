package com.navai.browser

import com.navai.browser.core.BrandConfig
import com.navai.browser.core.SearchEngine
import com.navai.browser.core.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun normalizeInput_keepsExplicitHttpAndHttps() {
        assertEquals(
            "https://serviceonline.bihar.gov.in",
            UrlUtils.normalizeInputToUrl("https://serviceonline.bihar.gov.in")
        )
        assertEquals(
            "http://example.org/test",
            UrlUtils.normalizeInputToUrl("http://example.org/test")
        )
    }

    @Test
    fun normalizeInput_upgradesBareDomainsToHttps() {
        assertEquals(
            "https://ssc.gov.in",
            UrlUtils.normalizeInputToUrl("ssc.gov.in")
        )
        assertEquals(
            "https://serviceonline.bihar.gov.in/login",
            UrlUtils.normalizeInputToUrl("serviceonline.bihar.gov.in/login")
        )
    }

    @Test
    fun normalizeInput_handlesLocalhostAndIpv4WithHttp() {
        assertEquals("http://localhost:3000", UrlUtils.normalizeInputToUrl("localhost:3000"))
        assertEquals("http://192.168.1.1", UrlUtils.normalizeInputToUrl("192.168.1.1"))
        assertEquals("http://127.0.0.1:8080/api", UrlUtils.normalizeInputToUrl("127.0.0.1:8080/api"))
    }

    @Test
    fun normalizeInput_routesSearchQueriesToSelectedEngine() {
        assertEquals(
            "https://www.google.com/search?q=bihar+rtps+status",
            UrlUtils.normalizeInputToUrl("bihar rtps status", SearchEngine.GOOGLE)
        )
        assertEquals(
            "https://duckduckgo.com/?q=ssc+admit+card",
            UrlUtils.normalizeInputToUrl("ssc admit card", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://www.bing.com/search?q=indian+railways",
            UrlUtils.normalizeInputToUrl("indian railways", SearchEngine.BING)
        )
    }

    @Test
    fun normalizeInput_blankReturnsHomeUri() {
        assertEquals(BrandConfig.HOME_URI, UrlUtils.normalizeInputToUrl("   "))
    }

    @Test
    fun extractDisplayHost_stripsWwwAndHandlesSpecialUris() {
        assertEquals("irctc.co.in", UrlUtils.extractDisplayHost("https://www.irctc.co.in/nget/train-search"))
        assertEquals("Speed Dial", UrlUtils.extractDisplayHost(BrandConfig.HOME_URI))
        assertEquals("Offline Page", UrlUtils.extractDisplayHost("file:///data/user/0/com.navai.browser/files/offline_pages/test.mht"))
    }

    @Test
    fun sanitizeMobileUserAgent_stripsWebViewToken() {
        val rawWebViewUa =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UQ1A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/130.0.6723.58 Mobile Safari/537.36"
        val sanitized = UrlUtils.sanitizeMobileUserAgent(rawWebViewUa)

        assertFalse("Must strip '; wv' token", sanitized.contains("; wv"))
        assertFalse("Must strip 'Version/4.0'", sanitized.contains("Version/4.0"))
        assertTrue("Must preserve Chrome token", sanitized.contains("Chrome/130.0.6723.58"))
    }

    @Test
    fun buildDesktopUserAgent_transformsToDesktopChrome() {
        val rawWebViewUa =
            "Mozilla/5.0 (Linux; Android 14; Mobile; wv) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.100 Mobile Safari/537.36"
        val desktopUa = UrlUtils.buildDesktopUserAgent(rawWebViewUa)

        assertTrue(desktopUa.contains("X11; Linux x86_64"))
        assertTrue(desktopUa.contains("Chrome/131.0.6778.100"))
        assertFalse(desktopUa.contains("Mobile"))
        assertFalse(desktopUa.contains("; wv"))
    }
}
