package com.navai.browser.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.navai.browser.MainActivity
import com.navai.browser.R

/**
 * Quetta-style Android Home Screen Widget for NavAI Browser:
 * [Search Bar] + [Quick AI Trigger] + [Private/Incognito Tab Trigger].
 */
class NavAiSearchWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_NAVAI_SEARCH = "com.navai.browser.action.WIDGET_SEARCH"
        const val ACTION_NAVAI_AI = "com.navai.browser.action.WIDGET_AI"
        const val ACTION_NAVAI_INCOGNITO = "com.navai.browser.action.WIDGET_INCOGNITO"

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_navai_search)

            views.setOnClickPendingIntent(
                R.id.widget_search_area,
                buildLaunchPendingIntent(context, ACTION_NAVAI_SEARCH, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_ai_btn,
                buildLaunchPendingIntent(context, ACTION_NAVAI_AI, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_incognito_btn,
                buildLaunchPendingIntent(context, ACTION_NAVAI_INCOGNITO, 103)
            )

            manager.updateAppWidget(widgetId, views)
        }

        private fun buildLaunchPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }
}
