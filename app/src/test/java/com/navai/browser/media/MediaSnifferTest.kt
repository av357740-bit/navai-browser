package com.navai.browser.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSnifferTest {

    @Test
    fun detectsDirectMp4AndAudioUrlsWithQualityHint() {
        val mp4 = MediaUrlClassifier.classify("https://cdn.example.com/videos/lecture_1080p.mp4?token=abc")
        assertTrue(mp4 is MediaClassification.Downloadable)
        mp4 as MediaClassification.Downloadable
        assertEquals("video/mp4", mp4.mimeType)
        assertEquals("1080p HD", mp4.qualityLabel)
        assertFalse(mp4.isHls)

        val mp3 = MediaUrlClassifier.classify("https://cdn.example.com/audio/podcast.mp3")
        assertTrue(mp3 is MediaClassification.Downloadable)
        mp3 as MediaClassification.Downloadable
        assertEquals("audio/mpeg", mp3.mimeType)
        assertEquals("Audio", mp3.qualityLabel)
    }

    @Test
    fun detectsUnencryptedHlsPlaylists() {
        val hls = MediaUrlClassifier.classify("https://stream.example.com/live/720p/index.m3u8")
        assertTrue(hls is MediaClassification.Downloadable)
        hls as MediaClassification.Downloadable
        assertTrue(hls.isHls)
        assertEquals("720p HD", hls.qualityLabel)
    }

    @Test
    fun rejectsAdsTrackingPixelsAndShortChunks() {
        assertEquals(
            MediaClassification.Ignore,
            MediaUrlClassifier.classify("https://doubleclick.net/vast/preroll_ad.mp4")
        )
        assertEquals(
            MediaClassification.Ignore,
            MediaUrlClassifier.classify("https://cdn.example.com/hls/seg_0001.ts")
        )
        assertEquals(
            MediaClassification.Ignore,
            MediaUrlClassifier.classify("https://cdn.example.com/logo.png")
        )
    }

    @Test
    fun skipsDrmAndWidevineStreamsGracefully() {
        val mpd = MediaUrlClassifier.classify("https://ott.example.com/stream/manifest.mpd")
        assertTrue(mpd is MediaClassification.DrmProtected)

        val widevine = MediaUrlClassifier.classify("https://ott.example.com/widevine/license/video.m3u8")
        assertTrue(widevine is MediaClassification.DrmProtected)
    }
}
