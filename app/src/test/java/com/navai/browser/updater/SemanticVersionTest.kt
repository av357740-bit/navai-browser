package com.navai.browser.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun `compares semantic versions accurately with and without v prefix`() {
        assertTrue(SemanticVersion.isNewer("v1.0.1", "1.0.0"))
        assertTrue(SemanticVersion.isNewer("1.0.0", "0.4.0"))
        assertTrue(SemanticVersion.isNewer("v0.4.0", "0.3.0"))
        assertFalse(SemanticVersion.isNewer("v0.4.0", "0.4.0"))
        assertFalse(SemanticVersion.isNewer("0.3.9", "0.4.0"))
    }

    @Test
    fun `treats stable release as newer than pre-release and rejects malformed tags`() {
        assertTrue(SemanticVersion.isNewer("v0.4.0", "0.4.0-rc1"))
        assertFalse(SemanticVersion.isNewer("v0.4.0-beta.1", "0.4.0"))
        assertNull(SemanticVersion.parseOrNull("not-a-version"))
        assertFalse(SemanticVersion.isNewer("invalid-tag", "0.4.0"))
    }

    @Test
    fun `parses GitHub Releases latest JSON and selects release APK over debug APK`() {
        val sampleJson = """
            {
              "tag_name": "v0.5.0",
              "name": "NavAI Browser v0.5.0",
              "body": "Performance & stability improvements",
              "html_url": "https://github.com/example/navai-browser/releases/tag/v0.5.0",
              "assets": [
                {
                  "name": "NavAI-Browser-v0.5.0-debug.apk",
                  "size": 8000000,
                  "browser_download_url": "https://github.com/example/navai-browser/releases/download/v0.5.0/debug.apk"
                },
                {
                  "name": "NavAI-Browser-v0.5.0-android.apk",
                  "size": 7200000,
                  "browser_download_url": "https://github.com/example/navai-browser/releases/download/v0.5.0/release.apk"
                }
              ]
            }
        """.trimIndent()

        val outcome = OtaUpdateChecker.parseReleaseResponse(sampleJson, "0.4.0")
        assertTrue(outcome is OtaCheckOutcome.UpdateAvailable)
        val release = (outcome as OtaCheckOutcome.UpdateAvailable).release
        assertEquals("NavAI-Browser-v0.5.0-android.apk", release.apkFileName)
        assertEquals("0.5.0", release.versionName)
    }
}
