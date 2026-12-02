package com.yma.whetherapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.LocalTime

class WeatherUpdateWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val preferences = context.getSharedPreferences("whether_preferences", Context.MODE_PRIVATE)
        val latitude = preferences.getString("latitude", null)?.toDoubleOrNull() ?: return Result.success()
        val longitude = preferences.getString("longitude", null)?.toDoubleOrNull() ?: return Result.success()
        val city = preferences.getString("city", "המיקום שלי")
        val twcApiKey = preferences.getString("twc_api_key", null)

        return try {
            val snapshot = WeatherRepository.loadWidgetWeather(latitude, longitude, city, twcApiKey)
            preferences.edit()
                .putString("widget_city", snapshot.city)
                .putInt("widget_temperature", snapshot.temperature)
                .putInt("widget_code", snapshot.code)
                .putString("widget_description", snapshot.description)
                .putString("widget_updated_at", snapshot.updatedAt)
                .apply()
            WeatherWidgetProvider.updateAll(context)

            val notificationsEnabled = preferences.getBoolean("notifications_enabled", true)
            if (!notificationsEnabled) return Result.success()

            val posts = runCatching { WeatherRepository.fetchLiorPosts() }.getOrDefault(emptyList())
            checkForNewLiorPost(context, preferences, posts)
            val days = WeatherRepository.fetchBestDays(latitude, longitude, twcApiKey)

            val today = LocalDate.now().toString()
            val lastDaily = preferences.getString("last_daily_notification", null)
            if (LocalTime.now().hour >= 8 && lastDaily != today) {
                if (days.isNotEmpty()) {
                    val summary = days.take(3).joinToString(" · ") { day ->
                        "${WeatherRepository.formatDate(day.date)} ${day.max.toInt()}°/${day.min.toInt()}°" +
                            if (day.rainChance >= 30) " · סיכוי גשם ${day.rainChance}%" else ""
                    }
                    postNotification(context, "תחזית מזג האוויר לימים הקרובים", summary, 4102)
                    preferences.edit().putString("last_daily_notification", today).apply()
                }
            }

            // Notify only when a new forecast run introduces or materially changes a high-impact risk.
            val risks = days.take(5).filter {
                (it.rainChance >= 65 && it.rainMm >= 3.0) ||
                    it.code in 95..99 || it.windKmh >= 65.0
            }
            val signature = risks.joinToString("|") {
                "${it.date}:${it.code}:${it.rainChance}:${it.rainMm.toInt()}:${it.windKmh.toInt()}"
            }
            val oldRisk = preferences.getString("risk_signature", "").orEmpty()
            if (signature.isNotBlank() && signature != oldRisk) {
                val detail = risks.joinToString("; ") { day ->
                    "${WeatherRepository.formatDate(day.date)}: ${weatherDescription(day.code)}, " +
                        "סיכוי משקעים ${day.rainChance}%, ${day.rainMm.toInt()} מ״מ, רוח ${day.windKmh.toInt()} קמ״ש"
                }
                postNotification(context, "שינוי משמעותי בתחזית", detail, 4103)
            }
            preferences.edit().putString("risk_signature", signature).apply()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun checkForNewLiorPost(
        context: Context,
        preferences: android.content.SharedPreferences,
        posts: List<LiorPost>
    ) {
        val latest = posts.firstOrNull() ?: return
        val previousPostId = preferences.getString("last_lior_post_id", null)
        if (previousPostId == null) {
            preferences.edit().putString("last_lior_post_id", latest.id).apply()
        } else if (latest.id != previousPostId) {
            val relevant = latest.text.contains(
                Regex("תחזית|גשם|שלג|רוחות|מזג האוויר|הצפות|שיטפונות|עדכון")
            )
            if (relevant) postNotification(
                context,
                "ליאור סודרי פרסם עדכון חדש",
                latest.text.take(240),
                4101
            )
            preferences.edit().putString("last_lior_post_id", latest.id).apply()
        }
    }

    private fun postNotification(context: Context, title: String, message: String, id: Int) {
        val channelId = "weather_updates"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "עדכוני מזג אוויר",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "תחזיות, עדכונים והתרעות מזג אוויר" }
            )
        }
        val launchIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { manager.notify(id, notification) }
    }
}
