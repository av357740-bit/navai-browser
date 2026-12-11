package com.navai.browser.media

import android.content.Context
import android.os.Environment
import android.webkit.CookieManager
import com.navai.browser.core.BrandConfig
import com.navai.browser.data.DownloadDao
import com.navai.browser.data.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit

data class MediaDownloadOutcome(
    val ok: Boolean,
    val fileName: String = "",
    val localPath: String = "",
    val message: String
)

/**
 * Reliable Direct MP4/WebM/MP3 & Unencrypted HLS (.m3u8) Media Downloader.
 * - Forwards Referer, User-Agent, and session Cookie headers to avoid 403 rejections.
 * - Stitches unencrypted HLS segments with max 3 concurrent coroutines (memory-safe!).
 * - Refuses DRM/encrypted streams politely without crashing.
 * - Supports saving either to public Downloads/NavAI/Videos/ or hidden Private Vault (.nomedia).
 */
class HlsAndVideoDownloader(
    private val context: Context,
    private val downloadDao: DownloadDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun downloadMedia(
        media: DetectedMedia,
        userAgent: String,
        saveToPrivateVault: Boolean = false
    ): MediaDownloadOutcome = withContext(Dispatchers.IO) {
        val safeBase = media.title
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "navai_video_${System.currentTimeMillis()}" }

        val targetDir = resolveTargetDirectory(saveToPrivateVault)
        val cookies = runCatching { CookieManager.getInstance().getCookie(media.url) }.getOrNull().orEmpty()

        return@withContext if (media.isHls) {
            downloadHlsPlaylist(media, safeBase, targetDir, userAgent, cookies, saveToPrivateVault)
        } else {
            val ext = when {
                media.mimeType.contains("webm") -> "webm"
                media.mimeType.contains("mpeg") -> "mp3"
                media.mimeType.contains("audio") -> "m4a"
                else -> "mp4"
            }
            downloadDirectFile(media, "$safeBase.$ext", targetDir, userAgent, cookies, saveToPrivateVault)
        }
    }

    private fun resolveTargetDirectory(privateVault: Boolean): File {
        val dir = if (privateVault) {
            File(context.filesDir, "private_vault_media").apply {
                mkdirs()
                val noMedia = File(this, ".nomedia")
                if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
            }
        } else {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            File(base, "${BrandConfig.DOWNLOAD_SUBFOLDER}/Videos").apply { mkdirs() }
        }
        return dir
    }

    private suspend fun downloadDirectFile(
        media: DetectedMedia,
        fileName: String,
        targetDir: File,
        userAgent: String,
        cookies: String,
        isPrivate: Boolean
    ): MediaDownloadOutcome {
        return runCatching {
            val req = buildRequest(media.url, media.refererUrl, userAgent, cookies)
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return MediaDownloadOutcome(
                        ok = false,
                        message = "डाउनलोड विफल (HTTP ${resp.code}) — साइट ने एक्सेस रोक दिया।"
                    )
                }
                val body = resp.body ?: return MediaDownloadOutcome(ok = false, message = "Empty media response")
                val outFile = uniqueFile(targetDir, fileName)
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                recordDownloadInDb(outFile, media, isPrivate)
                MediaDownloadOutcome(
                    ok = true,
                    fileName = outFile.name,
                    localPath = outFile.absolutePath,
                    message = if (isPrivate) {
                        "Saved to Private Vault: ${outFile.name}"
                    } else {
                        "Video saved: ${outFile.name}"
                    }
                )
            }
        }.getOrElse { err ->
            MediaDownloadOutcome(ok = false, message = "Download failed: ${err.message ?: "network error"}")
        }
    }

    private suspend fun downloadHlsPlaylist(
        media: DetectedMedia,
        safeBase: String,
        targetDir: File,
        userAgent: String,
        cookies: String,
        isPrivate: Boolean
    ): MediaDownloadOutcome {
        return runCatching {
            val manifestText = fetchText(media.url, media.refererUrl, userAgent, cookies)
                ?: return MediaDownloadOutcome(ok = false, message = "Could not fetch HLS playlist.")

            // Gracefully refuse encrypted/DRM HLS streams
            if (manifestText.contains("#EXT-X-KEY", ignoreCase = true) &&
                !manifestText.contains("METHOD=NONE", ignoreCase = true)
            ) {
                return MediaDownloadOutcome(
                    ok = false,
                    message = "यह वीडियो DRM-संरक्षित है और डाउनलोड नहीं हो सकता (DRM-protected stream)."
                )
            }

            // If master playlist, pick the first variant playlist URL
            var playlistUrl = media.url
            var effectiveManifest = manifestText
            if (manifestText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val variantLine = manifestText.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                if (variantLine != null) {
                    playlistUrl = resolveRelativeUrl(media.url, variantLine)
                    effectiveManifest = fetchText(playlistUrl, media.refererUrl, userAgent, cookies)
                        ?: return MediaDownloadOutcome(ok = false, message = "Could not fetch HLS variant stream.")
                    if (effectiveManifest.contains("#EXT-X-KEY", ignoreCase = true) &&
                        !effectiveManifest.contains("METHOD=NONE", ignoreCase = true)
                    ) {
                        return MediaDownloadOutcome(
                            ok = false,
                            message = "यह वीडियो DRM-संरक्षित है और डाउनलोड नहीं हो सकता (DRM-protected stream)."
                        )
                    }
                }
            }

            val segmentUrls = effectiveManifest.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { resolveRelativeUrl(playlistUrl, it) }
                .take(MAX_HLS_SEGMENTS)
                .toList()

            if (segmentUrls.isEmpty()) {
                return MediaDownloadOutcome(ok = false, message = "No downloadable segments in HLS playlist.")
            }

            // Download segments with strict max-3 concurrency Semaphore to keep RAM tiny
            val tempDir = File(context.cacheDir, "hls_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val semaphore = Semaphore(3)
                val partFiles = coroutineScope {
                    segmentUrls.mapIndexed { idx, segUrl ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val segFile = File(tempDir, "seg_%05d.ts".format(idx))
                                val req = buildRequest(segUrl, media.refererUrl, userAgent, cookies)
                                client.newCall(req).execute().use { resp ->
                                    if (!resp.isSuccessful) throw IllegalStateException("Segment $idx HTTP ${resp.code}")
                                    resp.body?.byteStream()?.use { inp ->
                                        FileOutputStream(segFile).use { out -> inp.copyTo(out) }
                                    }
                                }
                                segFile
                            }
                        }
                    }.awaitAll()
                }

                val outFile = uniqueFile(targetDir, "$safeBase.ts")
                FileOutputStream(outFile).use { merged ->
                    partFiles.forEach { part ->
                        part.inputStream().use { inp -> inp.copyTo(merged, bufferSize = 16 * 1024) }
                    }
                }

                recordDownloadInDb(outFile, media.copy(mimeType = "video/mp2t"), isPrivate)
                MediaDownloadOutcome(
                    ok = true,
                    fileName = outFile.name,
                    localPath = outFile.absolutePath,
                    message = if (isPrivate) {
                        "HLS Video saved to Private Vault (${segmentUrls.size} segments)"
                    } else {
                        "HLS Video saved: ${outFile.name}"
                    }
                )
            } finally {
                tempDir.deleteRecursively()
            }
        }.getOrElse { err ->
            MediaDownloadOutcome(
                ok = false,
                message = "यह वीडियो डाउनलोड नहीं हो सका (${err.message ?: "protected or interrupted"})."
            )
        }
    }

    private suspend fun recordDownloadInDb(file: File, media: DetectedMedia, isPrivate: Boolean) {
        downloadDao.insert(
            DownloadEntity(
                systemDownloadId = System.currentTimeMillis(),
                fileName = file.name,
                sourceUrl = media.url,
                mimeType = media.mimeType,
                localPath = file.absolutePath,
                status = if (isPrivate) "Private Vault" else "Completed",
                isPrivate = isPrivate
            )
        )
    }

    private fun fetchText(url: String, referer: String, userAgent: String, cookies: String): String? {
        val req = buildRequest(url, referer, userAgent, cookies)
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    private fun buildRequest(url: String, referer: String, userAgent: String, cookies: String): Request {
        return Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .apply {
                if (referer.isNotBlank()) header("Referer", referer)
                if (cookies.isNotBlank()) header("Cookie", cookies)
            }
            .build()
    }

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        return runCatching { URI(baseUrl).resolve(relative).toString() }.getOrDefault(relative)
    }

    private fun uniqueFile(dir: File, desiredName: String): File {
        val base = desiredName.substringBeforeLast('.', desiredName)
        val ext = desiredName.substringAfterLast('.', "")
        var candidate = File(dir, desiredName)
        var counter = 1
        while (candidate.exists()) {
            val next = if (ext.isNotEmpty()) "${base}_$counter.$ext" else "${base}_$counter"
            candidate = File(dir, next)
            counter++
        }
        return candidate
    }

    companion object {
        private const val MAX_HLS_SEGMENTS = 600
    }
}
