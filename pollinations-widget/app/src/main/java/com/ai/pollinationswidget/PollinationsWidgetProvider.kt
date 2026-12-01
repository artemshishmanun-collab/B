package com.ai.pollinationswidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class PollinationsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun updateAll(context: Context, latestAnswer: String? = null) {
            val preferences = context.getSharedPreferences(
                MainActivity.PREFERENCES_NAME,
                Context.MODE_PRIVATE
            )
            if (latestAnswer != null) {
                preferences.edit().putString(MainActivity.KEY_LATEST_ANSWER, latestAnswer).apply()
            }

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PollinationsWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                PollinationsWidgetProvider().onUpdate(context, manager, ids)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_pollinations)
            val preferences = context.getSharedPreferences(
                MainActivity.PREFERENCES_NAME,
                Context.MODE_PRIVATE
            )
            val latest = preferences.getString(
                MainActivity.KEY_LATEST_ANSWER,
                "Нажми «Чат», чтобы начать разговор"
            ).orEmpty()

            views.setTextViewText(R.id.widget_preview, latest.take(180))

            val chatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val chatPendingIntent = PendingIntent.getActivity(
                context,
                widgetId * 2,
                chatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open, chatPendingIntent)

            val voiceIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_START_VOICE, true)
            }
            val voicePendingIntent = PendingIntent.getActivity(
                context,
                widgetId * 2 + 1,
                voiceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_mic, voicePendingIntent)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
