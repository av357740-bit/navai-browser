package com.navai.browser.core

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local-only crash logger.
 * STRICT PRIVACY LAW: Scrubs URLs, emails, and long digit sequences before saving locally.
 * Never transmits any data over the network.
 */
object CrashGuard {

    private val piiRegex = Regex(
        """(https?://\S+|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}|\b\d{6,}\b)"""
    )

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeLocalCrashReport(appContext, thread.name, throwable)
            } catch (_: Throwable) {
                // Never throw inside the crash guard
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun getLastCrashReport(context: Context): String? {
        val file = File(File(context.filesDir, BrandConfig.CRASH_LOGS_DIR), "last_crash.txt")
        return if (file.exists()) file.readText().take(8000) else null
    }

    fun clearCrashLogs(context: Context) {
        val dir = File(context.filesDir, BrandConfig.CRASH_LOGS_DIR)
        if (dir.exists()) {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun writeLocalCrashReport(context: Context, threadName: String, throwable: Throwable) {
        val dir = File(context.filesDir, BrandConfig.CRASH_LOGS_DIR)
        if (!dir.exists()) dir.mkdirs()

        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val scrubbedTrace = piiRegex.replace(sw.toString(), "[REDACTED]")

        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val report = buildString {
            appendLine("App: ${BrandConfig.APP_NAME} ${BrandConfig.VERSION_NAME} (${BrandConfig.VERSION_CODE})")
            appendLine("Time: $timestamp")
            appendLine("Android API: ${Build.VERSION.SDK_INT}")
            appendLine("Thread: $threadName")
            appendLine("---")
            appendLine(scrubbedTrace)
        }

        File(dir, "last_crash.txt").writeText(report)
    }
}
