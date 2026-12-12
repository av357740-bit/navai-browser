package com.navai.browser.media

import java.net.URI

data class DetectedMedia(
    val url: String,
    val title: String,
    val mimeType: String,
    val qualityLabel: String,
    val isHls: Boolean,
    val fileSizeHint: String,
    val tabId: String,
    val refererUrl: String = ""
)

sealed class MediaClassification {
    data class Downloadable(
        val mimeType: String,
        val qualityLabel: String,
        val isHls: Boolean
    ) : MediaClassification()

    data class DrmSkipped(val reason: String) : MediaClassification()
    data object Ignored : MediaClassification()
}

/**
 * Pure JVM classifier for sniffed network & DOM media URLs.
 * Detects direct MP4/WebM/MP3/M4A & unencrypted HLS (.m3u8) streams,
 * rejects tracking pixels & ad videos, and gracefully skips DRM (.mpd / Widevine).
 */
object MediaUrlClassifier {

    private val AD_OR_TRACKING_KEYWORDS = listOf(
        "doubleclick", "googlesyndication", "imasdk", "vast", "vpaid",
        "adserver", "analytics", "pixel", "beacon", "pre-roll", "preroll", "ad_break"
    )

    private val DRM_KEYWORDS = listOf(
        ".mpd", "widevine", "playready", "fairplay", "/drm/", "license", "eme_key", "clearkey"
    )

    private val QUALITY_REGEX = Regex("(2160|1440|1080|720|480|360|240)p", RegexOption.IGNORE_CASE)

    fun classify(
        rawUrl: String,
        contentTypeHeader: String? = null
    ): MediaClassification {
        val url = rawUrl.trim()
        if (url.isBlank() || (!url.startsWith("http://", true) && !url.startsWith("https://", true))) {
            return MediaClassification.Ignored
        }

        val lowerUrl = url.lowercase()
        val path = runCatching { URI(url).path?.lowercase().orEmpty() }.getOrDefault(lowerUrl)
        val mime = contentTypeHeader?.lowercase()?.substringBefore(';')?.trim().orEmpty()

        // Reject ads, VAST tags, and tracking pixels
        if (AD_OR_TRACKING_KEYWORDS.any { lowerUrl.contains(it) }) {
            return MediaClassification.Ignored
        }

        // Gracefully skip DRM-protected DASH/Widevine streams (never attempt DRM bypass)
        if (DRM_KEYWORDS.any { lowerUrl.contains(it) } || mime == "application/dash+xml") {
            return MediaClassification.DrmSkipped("DRM-protected stream skipped gracefully")
        }

        // Ignore individual HLS chunks (.ts / .m4s / init.mp4) so only the master/media playlist is listed
        if (path.endsWith(".ts") || path.endsWith(".m4s") || path.contains("init.mp4") || path.contains("seg-")) {
            return MediaClassification.Ignored
        }

        val qualityMatch = QUALITY_REGEX.find(lowerUrl)?.value
        val qualityHint = when {
            qualityMatch != null -> "${qualityMatch.lowercase()} HD"
            lowerUrl.contains("hd") -> "HD"
            lowerUrl.contains("sd") -> "SD"
            else -> ""
        }

        return when {
            path.endsWith(".m3u8") || mime == "application/vnd.apple.mpegurl" || mime == "application/x-mpegurl" -> {
                MediaClassification.Downloadable(
                    mimeType = "application/vnd.apple.mpegurl",
                    qualityLabel = qualityHint.ifBlank { "HLS Stream" },
                    isHls = true
                )
            }

            path.endsWith(".mp4") || mime == "video/mp4" -> {
                MediaClassification.Downloadable(
                    mimeType = "video/mp4",
                    qualityLabel = qualityHint.ifBlank { "MP4 Video" },
                    isHls = false
                )
            }

            path.endsWith(".webm") || mime == "video/webm" -> {
                MediaClassification.Downloadable(
                    mimeType = "video/webm",
                    qualityLabel = qualityHint.ifBlank { "WebM Video" },
                    isHls = false
                )
            }

            path.endsWith(".mp3") || mime == "audio/mpeg" -> {
                MediaClassification.Downloadable(
                    mimeType = "audio/mpeg",
                    qualityLabel = "Audio",
                    isHls = false
                )
            }

            path.endsWith(".m4a") || path.endsWith(".aac") || mime == "audio/mp4" || mime == "audio/aac" -> {
                MediaClassification.Downloadable(
                    mimeType = "audio/mp4",
                    qualityLabel = "M4A Audio",
                    isHls = false
                )
            }

            mime.startsWith("video/") -> {
                MediaClassification.Downloadable(
                    mimeType = mime,
                    qualityLabel = qualityHint.ifBlank { "Video" },
                    isHls = false
                )
            }

            mime.startsWith("audio/") -> {
                MediaClassification.Downloadable(
                    mimeType = mime,
                    qualityLabel = "Audio",
                    isHls = false
                )
            }

            else -> MediaClassification.Ignored
        }
    }
}
