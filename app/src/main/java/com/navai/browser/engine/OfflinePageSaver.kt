package com.navai.browser.engine

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import com.navai.browser.core.BrandConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 100% Offline page archiving (MHTML) and native Android Print/PDF export
 * for saving admit cards, application receipts, and reading offline.
 */
object OfflinePageSaver {

    fun saveAsMhtml(
        context: Context,
        webView: WebView,
        pageTitle: String,
        onSaved: (filePath: String?) -> Unit
    ) {
        val dir = File(context.filesDir, BrandConfig.OFFLINE_PAGES_DIR)
        if (!dir.exists()) dir.mkdirs()

        val safeName = pageTitle
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(40)
            .ifBlank { "page" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val targetFile = File(dir, "${safeName}_${stamp}.mht")

        try {
            webView.saveWebArchive(targetFile.absolutePath, false) { savedPath ->
                onSaved(savedPath)
            }
        } catch (_: Exception) {
            onSaved(null)
        }
    }

    fun exportToPdf(context: Context, webView: WebView, pageTitle: String): Boolean {
        return try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return false
            val jobName = "${BrandConfig.APP_NAME} - ${pageTitle.take(48).ifBlank { "Document" }}"
            val printAdapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(
                jobName,
                printAdapter,
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .build()
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}
