package com.navai.browser.downloads

import android.Manifest
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.navai.browser.core.BrandConfig
import com.navai.browser.data.DownloadDao
import com.navai.browser.data.DownloadEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Hooks Chromium WebView downloads cleanly to Android's DownloadManager,
 * emits live progress & tap-to-open completion notifications via navai_downloads channel,
 * and records download entries locally for the in-app Downloads Manager.
 */
class DownloadController(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val scope: CoroutineScope
) {
    companion object {
        const val DOWNLOAD_CHANNEL_ID = "navai_downloads"
        private const val NAVAI_CYAN_INT = 0xFF0284C7.toInt()
    }

    init {
        ensureNotificationChannel()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    DOWNLOAD_CHANNEL_ID,
                    "NavAI Downloads",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Shows file download progress and completion alerts"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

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
                        status = "Downloading"
                    )
                )
                monitorDownloadAndNotify(dm, downloadId, fileName, safeMime, expectedFile)
            }
            fileName
        }
    }

    private suspend fun monitorDownloadAndNotify(
        dm: DownloadManager,
        downloadId: Long,
        fileName: String,
        mimeType: String,
        expectedFile: File
    ) {
        val notifId = (downloadId and 0x7FFFFFFF).toInt().let { if (it == 0) 901 else it }
        var finished = false
        var polls = 0

        while (scope.isActive && !finished && polls < 180) {
            polls++
            val query = DownloadManager.Query().setFilterById(downloadId)
            val statusAndProgress = runCatching {
                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val bytesIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_RUNNING
                        val downloaded = if (bytesIdx >= 0) cursor.getLong(bytesIdx) else 0L
                        val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                        status to if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else -1
                    } else null
                }
            }.getOrNull()

            if (statusAndProgress == null) break
            val (status, pct) = statusAndProgress

            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    finished = true
                    runCatching { downloadDao.updateStatus(downloadId, "Completed") }
                    postCompletionNotification(notifId, fileName, mimeType, expectedFile, failed = false)
                }
                DownloadManager.STATUS_FAILED -> {
                    finished = true
                    runCatching { downloadDao.updateStatus(downloadId, "Failed") }
                    postCompletionNotification(notifId, fileName, mimeType, expectedFile, failed = true)
                }
                else -> {
                    postProgressNotification(notifId, fileName, pct)
                }
            }
            if (!finished) delay(1200L)
        }
    }

    private fun postProgressNotification(notifId: Int, fileName: String, percent: Int) {
        if (!hasNotificationPermission()) return
        runCatching {
            val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setColor(NAVAI_CYAN_INT)
                .setContentTitle(fileName)
                .setContentText(if (percent >= 0) "Downloading $percent%" else "Downloading via NavAI...")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    private fun postCompletionNotification(
        notifId: Int,
        fileName: String,
        mimeType: String,
        file: File,
        failed: Boolean
    ) {
        if (!hasNotificationPermission()) return
        runCatching {
            val openPendingIntent = if (!failed && file.exists()) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val openIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                PendingIntent.getActivity(
                    context,
                    notifId,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                null
            }

            val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(if (failed) android.R.drawable.stat_notify_error else android.R.drawable.stat_sys_download_done)
                .setColor(NAVAI_CYAN_INT)
                .setContentTitle(fileName)
                .setContentText(if (failed) "Download failed" else "Download complete · Tap to open")
                .setAutoCancel(true)
                .setOngoing(false)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            if (openPendingIntent != null) {
                builder.setContentIntent(openPendingIntent)
            }
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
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
