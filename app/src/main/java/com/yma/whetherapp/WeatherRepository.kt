package com.yma.whetherapp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class DailyWeather(
    val date: String,
    val code: Int,
    val max: Double,
    val min: Double,
    val rainMm: Double,
    val rainChance: Int,
    val windKmh: Double
)
internal data class ModelForecast(val id: String, val title: String, val days: List<DailyWeather>)
internal data class LiorPost(val id: String, val text: String, val date: String, val url: String)
internal data class WeatherBundle(
    val city: String, val latitude: Double, val longitude: Double,
    val temperature: Double, val feelsLike: Double, val humidity: Int,
    val windKmh: Double, val code: Int, val days: List<DailyWeather>,
    val models: List<ModelForecast>, val liorPosts: List<LiorPost>
)

internal object WeatherRepository {
    private const val OPEN_METEO = "https://api.open-meteo.com/v1/forecast"
    private const val LIOR_CHANNEL = "https://t.me/s/liorsudry"

    suspend fun load(latitude: Double, longitude: Double, cachedCity: String?): WeatherBundle = withContext(Dispatchers.IO) {
        val best = fetchModel(latitude, longitude, null)
        val comparison = listOf(
            "ecmwf_ifs025" to "ECMWF IFS",
            "gfs_seamless" to "NOAA GFS",
            "icon_seamless" to "DWD ICON"
        ).mapNotNull { (id, title) ->
            runCatching { fetchModel(latitude, longitude, id, title).model }.getOrNull()
        }
        val posts = runCatching { fetchLiorPosts() }.getOrDefault(emptyList())
        val city = cachedCity?.takeIf { it.isNotBlank() }
            ?: runCatching { reverseCity(latitude, longitude) }.getOrNull().orEmpty().ifBlank { "המיקום שלי" }
        WeatherBundle(
            city, latitude, longitude, best.currentTemperature, best.currentFeelsLike,
            best.humidity, best.currentWind, best.currentCode, best.days, comparison, posts
        )
    }

    suspend fun fetchBestDays(latitude: Double, longitude: Double): List<DailyWeather> =
        withContext(Dispatchers.IO) { fetchModel(latitude, longitude, null).days }

    suspend fun fetchLiorPosts(): List<LiorPost> = withContext(Dispatchers.IO) {
        val document = Jsoup.connect(LIOR_CHANNEL)
            .userAgent("Mozilla/5.0 (Android) WhetherApp/1.0")
            .timeout(18_000).get()
        document.select(".tgme_widget_message_wrap").mapNotNull { wrapper ->
            val message = wrapper.selectFirst(".tgme_widget_message_text") ?: return@mapNotNull null
            val content = message.text().trim()
            if (content.isBlank()) return@mapNotNull null
            val messageRoot = wrapper.selectFirst(".tgme_widget_message")
            val postId = messageRoot?.attr("data-post").orEmpty().ifBlank {
                wrapper.selectFirst("[data-post]")?.attr("data-post").orEmpty()
            }
            if (postId.isBlank()) return@mapNotNull null
            val timestamp = wrapper.selectFirst("time[datetime]")?.attr("datetime").orEmpty()
            LiorPost(postId, content, timestamp, "https://t.me/$postId")
        }.distinctBy { it.id }.takeLast(12).reversed()
    }

    private fun fetchModel(
        latitude: Double, longitude: Double, modelId: String?, title: String = "Best Match"
    ): ModelForecastWithCurrent {
        val params = buildString {
            append("latitude=$latitude&longitude=$longitude")
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max")
            append("&forecast_days=7&timezone=auto&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm")
            if (modelId != null) append("&models=${URLEncoder.encode(modelId, "UTF-8")}")
        }
        val json = getJson("$OPEN_METEO?$params")
        val current = json.optJSONObject("current") ?: JSONObject()
        val daily = json.optJSONObject("daily") ?: throw IllegalStateException("Missing daily forecast")
        val dates = daily.optJSONArray("time") ?: throw IllegalStateException("Missing forecast dates")
        val max = daily.optJSONArray("temperature_2m_max")
        val min = daily.optJSONArray("temperature_2m_min")
        val codes = daily.optJSONArray("weather_code")
        val rain = daily.optJSONArray("precipitation_sum")
        val probability = daily.optJSONArray("precipitation_probability_max")
        val wind = daily.optJSONArray("wind_speed_10m_max")
        val days = (0 until dates.length()).map { index ->
            DailyWeather(
                dates.optString(index), codes?.optInt(index, 0) ?: 0,
                max?.optDouble(index, 0.0) ?: 0.0, min?.optDouble(index, 0.0) ?: 0.0,
                rain?.optDouble(index, 0.0) ?: 0.0, probability?.optInt(index, 0) ?: 0,
                wind?.optDouble(index, 0.0) ?: 0.0
            )
        }
        return ModelForecastWithCurrent(
            ModelForecast(modelId ?: "best_match", title, days),
            current.optDouble("temperature_2m", days.firstOrNull()?.max ?: 0.0),
            current.optDouble("apparent_temperature", current.optDouble("temperature_2m", 0.0)),
            current.optInt("relative_humidity_2m", 0),
            current.optDouble("wind_speed_10m", 0.0),
            current.optInt("weather_code", days.firstOrNull()?.code ?: 0)
        )
    }

    private data class ModelForecastWithCurrent(
        val model: ModelForecast, val currentTemperature: Double,
        val currentFeelsLike: Double, val humidity: Int, val currentWind: Double, val currentCode: Int
    ) { val days: List<DailyWeather> get() = model.days }

    private fun getJson(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "WhetherApp/1.0 (Android weather client)")
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) throw IllegalStateException("Weather service returned HTTP $status: ${body.take(180)}")
            JSONObject(body)
        } finally { connection.disconnect() }
    }

    private fun reverseCity(latitude: Double, longitude: Double): String {
        val address = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$latitude&lon=$longitude&zoom=10&accept-language=he"
        val json = getJson(address)
        val location = json.optJSONObject("address") ?: return "המיקום שלי"
        return listOf("city", "town", "village", "municipality", "suburb", "county")
            .firstNotNullOfOrNull { key ->
                location.optString(key).takeIf { it.isNotBlank() && it != "null" }
            } ?: "המיקום שלי"
    }

    fun formatDate(iso: String): String = runCatching {
        val date = LocalDate.parse(iso)
        val today = LocalDate.now()
        when (date) {
            today -> "היום"
            today.plusDays(1) -> "מחר"
            else -> date.format(DateTimeFormatter.ofPattern("EEE, d/M", Locale("he", "IL")))
        }
    }.getOrDefault(iso)
}

internal fun weatherDescription(code: Int): String = when (code) {
    0 -> "בהיר"
    1 -> "בהיר בדרך כלל"
    2 -> "מעונן חלקית"
    3 -> "מעונן"
    45, 48 -> "ערפל"
    51, 53, 55 -> "טפטוף"
    56, 57 -> "טפטוף קופא"
    61, 63, 65 -> "גשם"
    66, 67 -> "גשם קופא"
    71, 73, 75, 77 -> "שלג"
    80, 81, 82 -> "ממטרים"
    85, 86 -> "שלג מקומי"
    95, 96, 99 -> "סופות רעמים"
    else -> "תנאי מזג אוויר משתנים"
}
internal fun weatherEmoji(code: Int): String = when (code) {
    0 -> "☀️"
    1, 2 -> "🌤️"
    3 -> "☁️"
    45, 48 -> "🌫️"
    in 51..67 -> "🌧️"
    in 71..77 -> "❄️"
    in 80..82 -> "🌦️"
    85, 86 -> "🌨️"
    in 95..99 -> "⛈️"
    else -> "🌤️"
}
