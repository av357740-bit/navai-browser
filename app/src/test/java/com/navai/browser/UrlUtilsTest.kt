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

    @Test
    fun unwrapSearchRedirectUrl_decodesGoogleDuckDuckGoYahooAndBing() {
        assertEquals(
            "https://serviceonline.bihar.gov.in/login",
            UrlUtils.unwrapSearchRedirectUrl(
                "https://www.google.com/url?q=https%3A%2F%2Fserviceonline.bihar.gov.in%2Flogin&sa=U&ved=2ah"
            )
        )
        assertEquals(
            "https://en.wikipedia.org/wiki/India",
            UrlUtils.unwrapSearchRedirectUrl(
                "https://duckduckgo.com/l/?uddg=https%3A%2F%2Fen.wikipedia.org%2Fwiki%2FIndia&rut=123"
            )
        )
        assertEquals(
            "https://ssc.gov.in/",
            UrlUtils.unwrapSearchRedirectUrl(
                "https://r.search.yahoo.com/_ylt=Awr/RV=2/RE=17/RO=10/RU=https%3a%2f%2fssc.gov.in%2f/RK=2/RS=x"
            )
        )
        assertEquals(
            "https://example.com",
            UrlUtils.unwrapSearchRedirectUrl(
                "https://www.bing.com/ck/a?!&&p=123&u=a1aHR0cHM6Ly9leGFtcGxlLmNvbQ&ntb=1"
            )
        )
        // Must ignore non-http dangerous schemes inside redirect params
        val unsafe = "https://www.google.com/url?q=javascript%3Aalert(1)"
        assertEquals(unsafe, UrlUtils.unwrapSearchRedirectUrl(unsafe))
    }

    @Test
    fun extractRootDomainAndFaviconCandidates_workForCustomAndDefaultSites() {
        assertEquals("ssc.gov.in", UrlUtils.extractRootDomain("https://www.ssc.gov.in/portal"))
        assertEquals("youtube.com", UrlUtils.extractRootDomain("youtube.com/watch?v=123"))
        assertEquals("", UrlUtils.extractRootDomain(BrandConfig.HOME_URI))
        assertEquals("", UrlUtils.extractRootDomain("about:blank"))

        val candidates = UrlUtils.buildFaviconCandidates("https://www.irctc.co.in/nget")
        assertEquals(3, candidates.size)
        assertEquals("https://www.google.com/s2/favicons?domain=irctc.co.in&sz=128", candidates[0])
        assertEquals("https://icons.duckduckgo.com/ip3/irctc.co.in.ico", candidates[1])
        assertEquals("https://irctc.co.in/favicon.ico", candidates[2])
    }

    @Test
    fun unwrapSearchRedirectUrl_decodesGoogleAmpWrapper() {
        assertEquals(
            "https://example.org/news/bihar-results",
            UrlUtils.unwrapSearchRedirectUrl("https://www.google.com/amp/s/example.org/news/bihar-results")
        )
    }

    @Test
    fun upgradeToHttpsIfEnabled_upgradesPublicSitesOnly() {
        assertEquals("https://ssc.gov.in/login", UrlUtils.upgradeToHttpsIfEnabled("http://ssc.gov.in/login", true))
        assertEquals("http://localhost:3000/api", UrlUtils.upgradeToHttpsIfEnabled("http://localhost:3000/api", true))
        assertEquals("http://192.168.1.5/admin", UrlUtils.upgradeToHttpsIfEnabled("http://192.168.1.5/admin", true))
        assertEquals("http://ssc.gov.in/login", UrlUtils.upgradeToHttpsIfEnabled("http://ssc.gov.in/login", false))
    }
}
