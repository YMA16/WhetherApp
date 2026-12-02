package com.yma.whetherapp

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WeatherWidgetProvider::class.java))
            updateAll(context, manager, ids)
        }

        fun updateWidget(context: Context, widgetId: Int) {
            updateWidget(context, AppWidgetManager.getInstance(context), widgetId)
        }

        private fun updateAll(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray
        ) {
            ids.forEach { widgetId -> updateWidget(context, manager, widgetId) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val options = manager.getAppWidgetOptions(widgetId)
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val layoutId = when {
                minWidth < 120 || minHeight < 82 -> R.layout.weather_widget_small
                minWidth >= 235 && minHeight >= 115 -> R.layout.weather_widget_large
                else -> R.layout.weather_widget
            }

            val preferences = context.getSharedPreferences("whether_preferences", Context.MODE_PRIVATE)
            val city = preferences.getString("widget_city", "פתח את האפליקציה לעדכון")
                ?: "פתח את האפליקציה לעדכון"
            val temperature = preferences.getInt("widget_temperature", 0)
            val code = preferences.getInt("widget_code", 0)
            val description = preferences.getString("widget_description", "תחזית מזג האוויר")
                ?: "תחזית מזג האוויר"
            val updated = preferences.getString("widget_updated_at", "") ?: ""

            val widgetTheme = preferences.getString("widget_${widgetId}_theme", "auto") ?: "auto"
            val unit = preferences.getString("widget_${widgetId}_unit", "app") ?: "app"
            val showCity = preferences.getBoolean("widget_${widgetId}_show_city", true)
            val showUpdated = preferences.getBoolean("widget_${widgetId}_show_updated", true)
            val appUnit = preferences.getString("temperature_unit", "C") ?: "C"
            val displayUnit = if (unit == "app") appUnit else unit
            val displayTemperature = if (displayUnit == "F") {
                (temperature * 9.0 / 5.0 + 32.0).toInt()
            } else temperature
            val temperatureText = if (displayUnit == "F") "$displayTemperature°F" else "$displayTemperature°"

            val views = RemoteViews(context.packageName, layoutId)
            views.setTextViewText(R.id.weatherWidgetCity, city)
            views.setViewVisibility(R.id.weatherWidgetCity, if (showCity) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.weatherWidgetTemperature, if (updated.isBlank()) "--°" else temperatureText)
            views.setTextViewText(R.id.weatherWidgetIcon, if (updated.isBlank()) "🌤️" else weatherEmoji(code))
            views.setTextViewText(R.id.weatherWidgetDescription, description)
            views.setTextViewText(
                R.id.weatherWidgetUpdated,
                if (updated.isBlank()) "פתח לעדכון ראשון" else "עודכן ב־$updated"
            )
            views.setViewVisibility(R.id.weatherWidgetUpdated, if (showUpdated) View.VISIBLE else View.GONE)

            val appTheme = preferences.getString("theme_id", "night") ?: "night"
            val effectiveTheme = if (widgetTheme == "auto") appTheme else widgetTheme
            val backgroundColor = when (effectiveTheme) {
                "black" -> 0xFF090909.toInt()
                "ocean" -> 0xFF10283A.toInt()
                "light" -> 0xFFE8EDF7.toInt()
                "forest" -> 0xFF12271D.toInt()
                "sunset" -> 0xFF302033.toInt()
                "lavender" -> 0xFF26203E.toInt()
                "graphite" -> 0xFF222629.toInt()
                else -> 0xFF222044.toInt()
            }
            val primaryText = if (effectiveTheme == "light") 0xFF20243A.toInt() else 0xFFFFFFFF.toInt()
            val secondaryText = if (effectiveTheme == "light") 0xFF4F5870.toInt() else 0xFFC6C8E4.toInt()

            views.setInt(R.id.weatherWidgetRoot, "setBackgroundColor", backgroundColor)
            views.setTextColor(R.id.weatherWidgetCity, primaryText)
            views.setTextColor(R.id.weatherWidgetTemperature, primaryText)
            views.setTextColor(R.id.weatherWidgetDescription, secondaryText)
            views.setTextColor(R.id.weatherWidgetUpdated, secondaryText)

            val launch = Intent(context, MainActivity::class.java)
            val launchPending = PendingIntent.getActivity(
                context,
                widgetId,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.weatherWidgetRoot, launchPending)

            val edit = Intent(context, WeatherWidgetConfigureActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val editPending = PendingIntent.getActivity(
                context,
                widgetId + 10000,
                edit,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.weatherWidgetEdit, editPending)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
