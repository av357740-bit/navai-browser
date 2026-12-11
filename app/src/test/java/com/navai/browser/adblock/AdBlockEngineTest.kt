package com.navai.browser.adblock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdBlockEngineTest {

    private lateinit var engine: AdBlockEngine

    @Before
    fun setUp() {
        engine = AdBlockEngine()
        engine.loadHostsFromLines(
            sequenceOf(
                "# Comment line",
                "0.0.0.0 doubleclick.net",
                "0.0.0.0 googlesyndication.com",
                "0.0.0.0 taboola.com",
                "0.0.0.0 outbrain.com",
                "ads.tracker.example",
                // Attempt to sneak a govt portal into hosts list — must be rejected by Safe Whitelist!
                "0.0.0.0 serviceonline.bihar.gov.in"
            )
        )
    }

    @Test
    fun blocksExactAndSubdomainAdHosts() {
        assertTrue(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/ads/banner.js",
                pageUrl = "https://news.example.com/article"
            )
        )
        assertTrue(
            engine.shouldBlockRequest(
                requestUrl = "https://securepubads.g.doubleclick.net/tag/js/gpt.js",
                pageUrl = "https://news.example.com/article"
            )
        )
        assertTrue(
            engine.shouldBlockRequest(
                requestUrl = "https://cdn.taboola.com/libtrc/loader.js",
                pageUrl = "https://news.example.com/article"
            )
        )
    }

    @Test
    fun neverBlocksNormalContentOrMainFrame() {
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://news.example.com/assets/app.js",
                pageUrl = "https://news.example.com/article"
            )
        )
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/",
                pageUrl = "https://doubleclick.net/",
                isMainFrame = true
            )
        )
    }

    @Test
    fun protectsIndianGovernmentPortalsAlways() {
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://serviceonline.bihar.gov.in/rtps/script.js",
                pageUrl = "https://serviceonline.bihar.gov.in/rtps"
            )
        )
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/pixel.js",
                pageUrl = "https://ssc.gov.in/apply"
            )
        )
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://taboola.com/widget.js",
                pageUrl = "https://parichay.nic.in/Accounts/Services"
            )
        )
    }

    @Test
    fun respectsPerSitePauseAndGlobalToggle() {
        engine.toggleSitePaused("https://news.example.com/article")
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/ads.js",
                pageUrl = "https://news.example.com/article"
            )
        )
        engine.toggleSitePaused("https://news.example.com/article")
        assertTrue(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/ads.js",
                pageUrl = "https://news.example.com/article"
            )
        )

        engine.setGlobalEnabled(false)
        assertFalse(
            engine.shouldBlockRequest(
                requestUrl = "https://doubleclick.net/ads.js",
                pageUrl = "https://news.example.com/article"
            )
        )
    }

    @Test
    fun performsThousandLookupsUnderFiftyMilliseconds() {
        val startNanos = System.nanoTime()
        repeat(1000) { i ->
            engine.shouldBlockRequest(
                requestUrl = if (i % 2 == 0) "https://sub$i.doubleclick.net/a.js" else "https://cdn.example.org/img$i.png",
                pageUrl = "https://blog.example.org/post"
            )
        }
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        assertTrue("Expected < 50ms for 1000 lookups, got ${elapsedMs}ms", elapsedMs < 50.0)
    }
}
