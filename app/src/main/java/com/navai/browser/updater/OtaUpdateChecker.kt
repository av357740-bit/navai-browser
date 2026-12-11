package com.navai.browser.updater

import com.navai.browser.core.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 100% Free GitHub Releases In-App OTA Update Checker (NO Google Play Store needed).
 * Queries public GET /repos/{owner}/{repo}/releases/latest with graceful offline & rate-limit handling.
 */
class OtaUpdateChecker(
    private val ownerProvider: () -> String = { BrandConfig.GITHUB_OWNER },
    private val repoProvider: () -> String = { BrandConfig.GITHUB_REPO },
    private val currentVersionProvider: () -> String = { BrandConfig.VERSION_NAME }
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun shouldRunSilentAutoCheck(lastCheckMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (lastCheckMillis <= 0L) return true
        return (nowMillis - lastCheckMillis) >= AUTO_CHECK_INTERVAL_MS
    }

    suspend fun checkForUpdate(): OtaCheckOutcome = withContext(Dispatchers.IO) {
        val owner = ownerProvider().trim()
        val repo = repoProvider().trim()
        val currentVersion = currentVersionProvider().trim()

        if (owner.isBlank() || repo.isBlank() ||
            owner.startsWith("YOUR_", ignoreCase = true) ||
            repo.startsWith("YOUR_", ignoreCase = true)
        ) {
            return@withContext OtaCheckOutcome.NotConfigured(
                "GitHub Repo अभी सेट नहीं है — BrandConfig.kt में GITHUB_OWNER और GITHUB_REPO भरें।"
            )
        }

        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        return@withContext runCatching {
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "${BrandConfig.APP_NAME}/${currentVersion}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@use OtaCheckOutcome.UpToDate(currentVersion)
                }
                if (resp.code == 403 || resp.code == 429) {
                    return@use OtaCheckOutcome.OfflineOrError(
                        "GitHub API rate limit reached — please try again later."
                    )
                }
                if (!resp.isSuccessful) {
                    return@use OtaCheckOutcome.OfflineOrError(
                        "Update server returned HTTP ${resp.code}."
                    )
                }
                val body = resp.body?.string().orEmpty()
                parseReleaseResponse(body, currentVersion)
            }
        }.getOrElse {
            OtaCheckOutcome.OfflineOrError("ऑफ़लाइन या नेटवर्क उपलब्ध नहीं है — बाद में जाँचें।")
        }
    }

    companion object {
        const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        /**
         * Pure JVM parser for GitHub /releases/latest JSON response.
         */
        fun parseReleaseResponse(jsonText: String, currentVersion: String): OtaCheckOutcome {
            val root = runCatching { JSONObject(jsonText) }.getOrNull()
                ?: return OtaCheckOutcome.OfflineOrError("Invalid GitHub Release response.")

            if (root.optBoolean("draft", false)) {
                return OtaCheckOutcome.UpToDate(currentVersion)
            }

            val tagName = root.optString("tag_name").trim()
            if (tagName.isBlank()) {
                return OtaCheckOutcome.UpToDate(currentVersion)
            }

            if (!SemanticVersion.isNewer(tagName, currentVersion)) {
                return OtaCheckOutcome.UpToDate(currentVersion)
            }

            val assets = root.optJSONArray("assets")
            var chosenUrl = ""
            var chosenName = ""
            var chosenSize = 0L

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").trim()
                    val dlUrl = asset.optString("browser_download_url").trim()
                    if (!name.endsWith(".apk", ignoreCase = true) || dlUrl.isBlank()) continue

                    val isDebugApk = name.contains("debug", ignoreCase = true)
                    if (chosenUrl.isBlank() || !isDebugApk) {
                        chosenUrl = dlUrl
                        chosenName = name
                        chosenSize = asset.optLong("size", 0L)
                        if (!isDebugApk) break
                    }
                }
            }

            if (chosenUrl.isBlank()) {
                return OtaCheckOutcome.OfflineOrError(
                    "Release $tagName found, but no .apk asset is attached yet."
                )
            }

            val release = GitHubReleaseInfo(
                tagName = tagName,
                versionName = tagName.removePrefix("v").removePrefix("V"),
                releaseName = root.optString("name").ifBlank { "${BrandConfig.APP_NAME} $tagName" },
                releaseNotes = root.optString("body").ifBlank { "Bug fixes and performance improvements." },
                apkDownloadUrl = chosenUrl,
                apkFileName = chosenName,
                apkSizeBytes = chosenSize,
                htmlUrl = root.optString("html_url")
            )
            return OtaCheckOutcome.UpdateAvailable(release)
        }
    }
}
