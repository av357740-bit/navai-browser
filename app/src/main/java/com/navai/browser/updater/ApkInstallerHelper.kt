package com.navai.browser.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.navai.browser.core.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed class ApkInstallOutcome {
    data class ReadyToInstall(val apkFile: File) : ApkInstallOutcome()
    data class NeedsInstallPermission(val settingsIntent: Intent, val apkFile: File) : ApkInstallOutcome()
    data class Failed(val message: String) : ApkInstallOutcome()
}

/**
 * Downloads the signed release .apk from GitHub Releases into app-scoped Download/NavAI/Updates/
 * with live percentage progress, verifies .apk integrity (non-empty + ZIP/APK magic bytes),
 * and launches Android's native Package Installer via FileProvider so user bookmarks & settings stay intact!
 */
class ApkInstallerHelper(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun downloadReleaseApk(
        release: GitHubReleaseInfo,
        onProgress: (percent: Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!release.apkDownloadUrl.startsWith("https://", ignoreCase = true)) {
                error("Security block: OTA APK download URL must use HTTPS.")
            }

            val safeName = release.apkFileName
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

            val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val updatesDir = File(base, "${BrandConfig.DOWNLOAD_SUBFOLDER}/Updates").apply { mkdirs() }
            // Clean older downloaded update APKs so storage stays tiny
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && old.name != safeName) old.delete()
            }

            val tempFile = File(updatesDir, "$safeName.part")
            val finalFile = File(updatesDir, safeName)

            val req = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("User-Agent", "${BrandConfig.APP_NAME}/${BrandConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty APK response")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes

                var downloaded = 0L
                var lastReported = -1
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReported) {
                                    lastReported = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }

            // Verify non-empty file and valid ZIP/APK header ("PK")
            if (!tempFile.exists() || tempFile.length() < 64 * 1024L) {
                tempFile.delete()
                error("Downloaded APK appears incomplete or corrupted.")
            }
            val header = ByteArray(2)
            tempFile.inputStream().use { it.read(header) }
            if (header[0] != 'P'.code.toByte() || header[1] != 'K'.code.toByte()) {
                tempFile.delete()
                error("Downloaded file is not a valid Android APK package.")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            finalFile
        }
    }

    fun launchSystemInstaller(apkFile: File): ApkInstallOutcome {
        if (!apkFile.exists() || !apkFile.name.endsWith(".apk", ignoreCase = true)) {
            return ApkInstallOutcome.Failed("APK file not found.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return ApkInstallOutcome.NeedsInstallPermission(permIntent, apkFile)
        }

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            ApkInstallOutcome.ReadyToInstall(apkFile)
        }.getOrElse { err ->
            ApkInstallOutcome.Failed("Could not launch Android installer: ${err.message ?: "unknown error"}")
        }
    }
}
