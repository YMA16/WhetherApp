package com.yma.whetherapp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class DailyWeather(
    val date: String,
    val code: Int,
    val max: Double,
    val min: Double,
    val rainMm: Double,
    val rainChance: Int,
    val windKmh: Double,
    val rainHours: Double = 0.0
)

internal data class HourlyWeather(
    val time: String,
    val temperature: Double,
    val code: Int,
    val precipitationMm: Double,
    val rainChance: Int,
    val windKmh: Double
) {
    val date: String get() = time.substringBefore('T')
    val hour: String get() = time.substringAfter('T').take(5)
}

internal data class ModelForecast(
    val id: String,
    val title: String,
    val days: List<DailyWeather>
)

internal data class LiorPost(
    val id: String,
    val text: String,
    val date: String,
    val url: String
)

internal data class WeatherBundle(
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windKmh: Double,
    val code: Int,
    val days: List<DailyWeather>,
    val hours: List<HourlyWeather>,
    val models: List<ModelForecast>,
    val liorPosts: List<LiorPost>,
    val updatedAt: String
)

internal data class LocationSearchResult(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val displayName: String
        get() = listOf(name, region, country).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

internal data class WidgetWeather(
    val city: String,
    val temperature: Int,
    val code: Int,
    val description: String,
    val updatedAt: String
)

internal object WeatherRepository {
    private const val OPEN_METEO = "https://api.open-meteo.com/v1/forecast"
    private const val GEOCODING = "https://geocoding-api.open-meteo.com/v1/search"
    private const val LIOR_CHANNEL = "https://t.me/s/liorsudry"

    // Models with global coverage are preferred so the comparison remains useful in Israel.
    private val MODEL_SPECS = listOf(
        "ecmwf_ifs025" to "ECMWF IFS",
        "ecmwf_aifs025" to "ECMWF AIFS (AI)",
        "gfs_seamless" to "NOAA GFS",
        "icon_seamless" to "DWD ICON",
        "gem_seamless" to "Canadian GEM",
        "jma_seamless" to "JMA GSM",
        "cma_grapes_global" to "CMA GRAPES"
    )

    suspend fun load(latitude: Double, longitude: Double, cachedCity: String?): WeatherBundle =
        withContext(Dispatchers.IO) {
            val best = fetchModel(latitude, longitude, null, "Best Match")
            val modelResults = coroutineScope {
                MODEL_SPECS.map { (id, title) ->
                    async(Dispatchers.IO) {
                        runCatching { fetchModel(latitude, longitude, id, title).model }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
            val posts = runCatching { fetchLiorPosts() }.getOrDefault(emptyList())
            val city = cachedCity?.takeIf { it.isNotBlank() }
                ?: runCatching { reverseCity(latitude, longitude) }.getOrNull().orEmpty()
                    .ifBlank { "המיקום שלי" }

            WeatherBundle(
                city = city,
                latitude = latitude,
                longitude = longitude,
                temperature = best.currentTemperature,
                feelsLike = best.currentFeelsLike,
                humidity = best.humidity,
                windKmh = best.currentWind,
                code = best.currentCode,
                days = best.model.days,
                hours = best.hours,
                models = listOf(best.model) + modelResults,
                liorPosts = posts,
                updatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm · dd/MM"))
            )
        }

    suspend fun loadWidgetWeather(latitude: Double, longitude: Double, city: String?): WidgetWeather =
        withContext(Dispatchers.IO) {
            val best = fetchModel(latitude, longitude, null, "Best Match")
            val resolvedCity = city?.takeIf { it.isNotBlank() }
                ?: runCatching { reverseCity(latitude, longitude) }.getOrNull()
                ?: "המיקום שלי"
            WidgetWeather(
                city = resolvedCity,
                temperature = best.currentTemperature.toInt(),
                code = best.currentCode,
                description = weatherDescription(best.currentCode),
                updatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            )
        }

    suspend fun fetchBestDays(latitude: Double, longitude: Double): List<DailyWeather> =
        withContext(Dispatchers.IO) {
            fetchModel(latitude, longitude, null, "Best Match").model.days
        }

    suspend fun searchLocations(query: String): List<LocationSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val address = "$GEOCODING?name=$encoded&count=10&language=he&format=json"
        val results = getJson(address).optJSONArray("results") ?: return@withContext emptyList()
        (0 until results.length()).mapNotNull { index ->
            val item = results.optJSONObject(index) ?: return@mapNotNull null
            val lat = item.optDouble("latitude", Double.NaN)
            val lon = item.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) return@mapNotNull null
            LocationSearchResult(
                name = item.optString("name"),
                region = item.optString("admin1"),
                country = item.optString("country"),
                latitude = lat,
                longitude = lon
            )
        }
    }

    suspend fun fetchLiorPosts(): List<LiorPost> = withContext(Dispatchers.IO) {
        val document = Jsoup.connect(LIOR_CHANNEL)
            .userAgent("Mozilla/5.0 (Android) WhetherApp/1.1")
            .timeout(20_000)
            .get()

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
            LiorPost(
                id = postId,
                text = content,
                date = timestamp,
                url = "https://t.me/$postId"
            )
        }.distinctBy { it.id }.takeLast(20).reversed()
    }

    private data class ParsedModel(
        val model: ModelForecast,
        val currentTemperature: Double,
        val currentFeelsLike: Double,
        val humidity: Int,
        val currentWind: Double,
        val currentCode: Int,
        val hours: List<HourlyWeather>
    )

    private fun fetchModel(
        latitude: Double,
        longitude: Double,
        modelId: String?,
        title: String
    ): ParsedModel {
        val params = buildString {
            append("latitude=$latitude&longitude=$longitude")
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m")
            append("&hourly=temperature_2m,weather_code,precipitation_probability,precipitation,rain,showers,wind_speed_10m")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,precipitation_hours")
            append("&forecast_days=7&forecast_hours=168&timezone=auto")
            append("&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm")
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
        val rainHours = daily.optJSONArray("precipitation_hours")

        val days = (0 until dates.length()).map { index ->
            DailyWeather(
                date = dates.optString(index),
                code = codes?.optInt(index, 0) ?: 0,
                max = max?.optDouble(index, 0.0) ?: 0.0,
                min = min?.optDouble(index, 0.0) ?: 0.0,
                rainMm = rain?.optDouble(index, 0.0) ?: 0.0,
                rainChance = probability?.optInt(index, 0) ?: 0,
                windKmh = wind?.optDouble(index, 0.0) ?: 0.0,
                rainHours = rainHours?.optDouble(index, 0.0) ?: 0.0
            )
        }

        val hourly = json.optJSONObject("hourly")
        val times = hourly?.optJSONArray("time")
        val temps = hourly?.optJSONArray("temperature_2m")
        val hourCodes = hourly?.optJSONArray("weather_code")
        val precipitation = hourly?.optJSONArray("precipitation")
        val rainProbability = hourly?.optJSONArray("precipitation_probability")
        val hourWind = hourly?.optJSONArray("wind_speed_10m")
        val hours = if (times == null) emptyList() else (0 until times.length()).map { index ->
            HourlyWeather(
                time = times.optString(index),
                temperature = temps?.optDouble(index, 0.0) ?: 0.0,
                code = hourCodes?.optInt(index, 0) ?: 0,
                precipitationMm = precipitation?.optDouble(index, 0.0) ?: 0.0,
                rainChance = rainProbability?.optInt(index, 0) ?: 0,
                windKmh = hourWind?.optDouble(index, 0.0) ?: 0.0
            )
        }.filter { it.time.isNotBlank() }

        val currentTemp = current.optDouble("temperature_2m", days.firstOrNull()?.max ?: 0.0)
        val parsed = ParsedModel(
            model = ModelForecast(modelId ?: "best_match", title, days),
            currentTemperature = currentTemp,
            currentFeelsLike = current.optDouble("apparent_temperature", currentTemp),
            humidity = current.optInt("relative_humidity_2m", 0),
            currentWind = current.optDouble("wind_speed_10m", 0.0),
            currentCode = current.optInt("weather_code", days.firstOrNull()?.code ?: 0),
            hours = hours
        )
        return parsed
    }

    private fun getJson(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 25_000
        connection.setRequestProperty("User-Agent", "WhetherApp/1.1 (Android weather client)")
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) {
                throw IllegalStateException("Weather service returned HTTP $status: ${body.take(180)}")
            }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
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
            else -> date.format(DateTimeFormatter.ofPattern("EEEE, d/M", Locale("he", "IL")))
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
