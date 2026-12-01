package com.ai.pollinationswidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class PollinationsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    companion object {
        fun updateAll(context: Context, latestAnswer: String? = null) {
            val prefs = context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
            if (latestAnswer != null) {
                prefs.edit().putString(MainActivity.KEY_LATEST_ANSWER, latestAnswer).apply()
            }
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PollinationsWidgetProvider::class.java))
            if (ids.isNotEmpty()) PollinationsWidgetProvider().onUpdate(context, manager, ids)
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_pollinations)
            val prefs = context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
            val latest = prefs.getString(MainActivity.KEY_LATEST_ANSWER, "").orEmpty()
            val roleIndex = prefs.getInt(MainActivity.KEY_ROLE, 0).coerceIn(0, MainActivity.ROLE_NAMES.lastIndex)

            views.setTextViewText(
                R.id.widget_preview,
                latest.takeIf { it.isNotBlank() }?.take(180) ?: "Твой AI-помощник всегда под рукой. Нажми «Открыть чат»."
            )
            views.setTextViewText(R.id.widget_role, MainActivity.ROLE_NAMES[roleIndex])

            val chatIntent = Intent(context, WidgetChatActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val chatPending = PendingIntent.getActivity(
                context, widgetId * 3, chatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open, chatPending)
            views.setOnClickPendingIntent(R.id.widget_role_button, chatPending)

            val voiceIntent = Intent(context, WidgetChatActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_VOICE, true)
            }
            val voicePending = PendingIntent.getActivity(
                context, widgetId * 3 + 1, voiceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mic, voicePending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
