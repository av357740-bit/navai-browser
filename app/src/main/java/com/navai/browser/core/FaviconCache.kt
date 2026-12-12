package com.navai.browser.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Two-tier (RAM LruCache + disk cacheDir/favicons/<hash>.png) Favicon Engine for NavAI Browser.
 * - Immediately stores live icons captured from Chromium's WebChromeClient.onReceivedIcon().
 * - Automatically fetches & caches favicons for both default Speed Dial sites AND user-added custom shortcuts.
 */
object FaviconCache {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val memoryCache = LruCache<String, Bitmap>(240)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()
    private val failedUntil = ConcurrentHashMap<String, Long>()

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    @Volatile
    private var faviconDir: File? = null

    fun init(context: Context) {
        if (faviconDir == null) {
            val dir = File(context.applicationContext.cacheDir, "favicons")
            if (!dir.exists()) dir.mkdirs()
            faviconDir = dir
        }
    }

    fun getCachedInMemory(url: String): Bitmap? {
        val domain = UrlUtils.extractRootDomain(url)
        if (domain.isBlank()) return null
        return synchronized(memoryCache) { memoryCache.get(domain) }
    }

    fun storeLiveFavicon(context: Context, pageUrl: String?, icon: Bitmap?) {
        if (pageUrl.isNullOrBlank() || icon == null || icon.isRecycled) return
        val domain = UrlUtils.extractRootDomain(pageUrl)
        if (domain.isBlank() || !domain.contains('.')) return
        if (icon.width < 4 || icon.height < 4) return

        init(context)
        val normalized = normalizeBitmapSize(icon)
        synchronized(memoryCache) {
            memoryCache.put(domain, normalized)
        }
        failedUntil.remove(domain)
        _revision.value = _revision.value + 1L

        ioScope.launch {
            writeToDisk(domain, normalized)
        }
    }

    suspend fun resolve(context: Context, url: String): Bitmap? {
        val domain = UrlUtils.extractRootDomain(url)
        if (domain.isBlank() || !domain.contains('.')) return null
        init(context)

        synchronized(memoryCache) {
            memoryCache.get(domain)?.let { cached ->
                if (!cached.isRecycled) return cached
            }
        }

        val retryAt = failedUntil[domain]
        if (retryAt != null && System.currentTimeMillis() < retryAt) {
            return readFromDisk(domain)?.also { bmp ->
                synchronized(memoryCache) { memoryCache.put(domain, bmp) }
            }
        }

        val existing = inFlight[domain]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlight.putIfAbsent(domain, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val loaded = withContext(Dispatchers.IO) {
                readFromDisk(domain)?.also { diskBmp ->
                    synchronized(memoryCache) { memoryCache.put(domain, diskBmp) }
                } ?: fetchFromCandidates(url, domain)
            }
            if (loaded == null) {
                failedUntil[domain] = System.currentTimeMillis() + 5 * 60 * 1000L
            } else {
                failedUntil.remove(domain)
                _revision.value = _revision.value + 1L
            }
            deferred.complete(loaded)
            loaded
        } catch (_: Exception) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(domain)
        }
    }

    private fun fetchFromCandidates(url: String, domain: String): Bitmap? {
        val candidates = UrlUtils.buildFaviconCandidates(url, sizePx = 128)
        for (candidate in candidates) {
            val bitmap = downloadBitmap(candidate)
            if (bitmap != null && bitmap.width >= 8 && bitmap.height >= 8) {
                val normalized = normalizeBitmapSize(bitmap)
                synchronized(memoryCache) {
                    memoryCache.put(domain, normalized)
                }
                writeToDisk(domain, normalized)
                return normalized
            }
        }
        return null
    }

    private fun downloadBitmap(targetUrl: String): Bitmap? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 4500
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
                )
            }
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > 512 * 1024) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            if (bytes.isEmpty()) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun normalizeBitmapSize(source: Bitmap): Bitmap {
        val maxDim = 128
        if (source.width <= maxDim && source.height <= maxDim) {
            return source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        }
        val scale = maxDim.toFloat() / maxOf(source.width, source.height).toFloat()
        val w = (source.width * scale).toInt().coerceAtLeast(16)
        val h = (source.height * scale).toInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    private fun readFromDisk(domain: String): Bitmap? {
        val dir = faviconDir ?: return null
        val file = File(dir, fileKey(domain))
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    private fun writeToDisk(domain: String, bitmap: Bitmap) {
        val dir = faviconDir ?: return
        val file = File(dir, fileKey(domain))
        runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
            }
        }
    }

    private fun fileKey(domain: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(domain.toByteArray())
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "$hex.png"
    }
}
