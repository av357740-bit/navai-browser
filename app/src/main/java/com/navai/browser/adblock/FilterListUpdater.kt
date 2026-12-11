package com.navai.browser.adblock

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Optional 1-tap free refresh of Peter Lowe's public ad/tracker hosts list.
 * Caches locally in app filesDir so AdBlock remains 100% offline-capable afterward.
 */
class FilterListUpdater(
    private val context: Context,
    private val engine: AdBlockEngine
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun refreshFreeFilterList(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(PETER_LOWE_HOSTS_URL)
                .header("User-Agent", "NavAI-Browser-AdBlock/0.3.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Filter server returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.length < 500) {
                    throw IllegalStateException("Empty filter list response")
                }

                val targetFile = File(context.filesDir, CACHED_LIST_FILE)
                targetFile.writeText(body)
                engine.loadHostsFromLines(body.lineSequence())
                engine.getLoadedRuleCount()
            }
        }
    }

    companion object {
        const val CACHED_LIST_FILE = "adblock_custom_hosts.txt"
        private const val PETER_LOWE_HOSTS_URL =
            "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext"
    }
}
