package com.navai.browser.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SarkariImageResizerTest {

    @Test
    fun `calculates power-of-two sample size to prevent OOM on large 12MP camera photos`() {
        val sample = SarkariResizerMath.calculatePowerOfTwoSampleSize(
            srcWidth = 4000,
            srcHeight = 3000,
            reqWidth = 400,
            reqHeight = 460
        )
        assertEquals(4, sample)
    }

    @Test
    fun `computes exact and aspect-fit target dimensions accurately`() {
        val (exactW, exactH) = SarkariResizerMath.computeTargetDimensions(
            srcWidth = 1200,
            srcHeight = 1600,
            targetWidth = 200,
            targetHeight = 230,
            exactDimensions = true
        )
        assertEquals(200, exactW)
        assertEquals(230, exactH)

        val (fitW, fitH) = SarkariResizerMath.computeTargetDimensions(
            srcWidth = 2000,
            srcHeight = 1000,
            targetWidth = 1000,
            targetHeight = 1400,
            exactDimensions = false
        )
        assertEquals(1000, fitW)
        assertEquals(500, fitH)
    }

    @Test
    fun `binary search converges strictly inside 20KB to 50KB target without OOM`() {
        val minBytes = 20 * 1024
        val maxBytes = 50 * 1024

        // Synthetic realistic encoder: 1.2KB per quality point (quality 95 -> 114KB, quality 10 -> 12KB)
        val (quality, bytes) = SarkariResizerMath.binarySearchQualityForTargetBytes(
            minBytes = minBytes,
            maxBytes = maxBytes
        ) { q ->
            ByteArray(q * 1200) { 0x42 }
        }

        assertTrue("Expected <= 50KB, got ${bytes.size}", bytes.size <= maxBytes)
        assertTrue("Expected >= 20KB, got ${bytes.size}", bytes.size >= minBytes)
        assertTrue("Expected sharp quality >= 40, got $quality", quality >= 40)
    }

    @Test
    fun `binary search handles strict 10KB to 20KB signature preset`() {
        val minBytes = 10 * 1024
        val maxBytes = 20 * 1024

        val (_, bytes) = SarkariResizerMath.binarySearchQualityForTargetBytes(
            minBytes = minBytes,
            maxBytes = maxBytes
        ) { q ->
            ByteArray(4096 + q * 350)
        }

        assertTrue("Signature must be <= 20KB, got ${bytes.size}", bytes.size <= maxBytes)
        assertTrue("Signature should stay sharp (>= 10KB), got ${bytes.size}", bytes.size >= minBytes)
    }
}
