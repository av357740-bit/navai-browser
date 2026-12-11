package com.navai.browser.mcp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.navai.browser.MainActivity
import com.navai.browser.R

/**
 * Android Foreground Keep-Alive Service (dataSync) that keeps the NavAI MCP WebSocket alive
 * when the user switches to Claude, ChatGPT, Gemini, or Sarvam apps.
 *
 * Displays a persistent status notification with a direct 1-tap "STOP MCP" action.
 */
class McpKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_EMERGENCY_STOP -> {
                onEmergencyStopRequested?.invoke()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                val tabLabel = intent?.getStringExtra(EXTRA_TAB_LABEL).orEmpty()
                    .ifBlank { "Authorized Tab" }
                ensureNotificationChannel()
                val notification = buildNotification(tabLabel)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NavAI AI MCP Keep-Alive",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps live AI form automation active while switching to your AI app."
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(tabLabel: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, McpKeepAliveService::class.java).apply {
            action = ACTION_EMERGENCY_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("NavAI MCP Active — Connected to Tab")
            .setContentText("Authorized: $tabLabel • Tap STOP MCP anytime")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "STOP MCP", stopPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "navai_mcp_keepalive"
        private const val NOTIFICATION_ID = 2042
        private const val ACTION_START = "com.navai.browser.mcp.ACTION_START"
        private const val ACTION_STOP = "com.navai.browser.mcp.ACTION_STOP"
        private const val ACTION_EMERGENCY_STOP = "com.navai.browser.mcp.ACTION_EMERGENCY_STOP"
        private const val EXTRA_TAB_LABEL = "extra_tab_label"

        @Volatile
        var onEmergencyStopRequested: (() -> Unit)? = null

        fun start(context: Context, tabLabel: String) {
            val intent = Intent(context, McpKeepAliveService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TAB_LABEL, tabLabel.take(60))
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, McpKeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
