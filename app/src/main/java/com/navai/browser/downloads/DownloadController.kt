package com.navai.browser.downloads

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.navai.browser.core.BrandConfig
import com.navai.browser.data.DownloadDao
import com.navai.browser.data.DownloadEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hooks Chromium WebView downloads cleanly to Android's DownloadManager
 * and records download entries locally for the in-app Downloads Manager.
 */
class DownloadController(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val scope: CoroutineScope
) {

    fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isIncognito: Boolean
    ): Result<String> {
        return runCatching {
            val safeMime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            val rawName = URLUtil.guessFileName(url, contentDisposition, safeMime)
            val fileName = rawName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace("..", "_")
                .ifBlank { "download_${System.currentTimeMillis()}" }
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Downloading with ${BrandConfig.APP_NAME}")
                setMimeType(safeMime)
                addRequestHeader("User-Agent", userAgent)
                if (!isIncognito) {
                    val cookies = CookieManager.getInstance().getCookie(url)
                    if (!cookies.isNullOrBlank()) {
                        addRequestHeader("Cookie", cookies)
                    }
                }
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "${BrandConfig.DOWNLOAD_SUBFOLDER}/$fileName"
                )
            }

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = dm.enqueue(request)

            val expectedFile = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "${BrandConfig.DOWNLOAD_SUBFOLDER}/$fileName"
            )

            scope.launch(Dispatchers.IO) {
                downloadDao.insert(
                    DownloadEntity(
                        systemDownloadId = downloadId,
                        fileName = fileName,
                        sourceUrl = url,
                        mimeType = safeMime,
                        localPath = expectedFile.absolutePath,
                        status = "Completed"
                    )
                )
            }
            fileName
        }
    }

    fun openDownloadedFile(item: DownloadEntity): Boolean {
        val file = File(item.localPath)
        if (!file.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareDownloadedFile(item: DownloadEntity): Boolean {
        val file = File(item.localPath)
        if (!file.exists()) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun deleteDownloadedFile(item: DownloadEntity) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val file = File(item.localPath)
                if (file.exists()) file.delete()
            }
            downloadDao.delete(item)
        }
    }
}
