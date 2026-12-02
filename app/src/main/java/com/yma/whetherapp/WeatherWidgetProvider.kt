package com.yma.whetherapp

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.widget.RemoteViews

class WeatherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WeatherWidgetProvider::class.java))
            updateAll(context, manager, ids)
        }

        private fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val preferences = context.getSharedPreferences("whether_preferences", Context.MODE_PRIVATE)
            val city = preferences.getString("widget_city", "פתח את האפליקציה לעדכון") ?: "פתח את האפליקציה לעדכון"
            val temperature = preferences.getInt("widget_temperature", 0)
            val code = preferences.getInt("widget_code", 0)
            val description = preferences.getString("widget_description", "תחזית מזג האוויר") ?: "תחזית מזג האוויר"
            val updated = preferences.getString("widget_updated_at", "") ?: ""

            ids.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.weather_widget)
                views.setTextViewText(R.id.weatherWidgetCity, city)
                views.setTextViewText(
                    R.id.weatherWidgetTemperature,
                    if (updated.isBlank()) "--°" else "$temperature°"
                )
                views.setTextViewText(R.id.weatherWidgetIcon, if (updated.isBlank()) "🌤️" else weatherEmoji(code))
                views.setTextViewText(R.id.weatherWidgetDescription, description)
                views.setTextViewText(R.id.weatherWidgetUpdated, if (updated.isBlank()) "פתח לעדכון ראשון" else "עודכן ב־$updated")

                val launch = Intent(context, MainActivity::class.java)
                val pending = PendingIntent.getActivity(
                    context,
                    widgetId,
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.weatherWidgetRoot, pending)
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
