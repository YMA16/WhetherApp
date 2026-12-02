package com.yma.whetherapp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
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
    val date: String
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
    val updatedAt: String,
    val sourceName: String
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
    private const val TWC_BASE = "https://api.weather.com"
    private const val LIOR_CHANNEL = "https://t.me/s/liorsudry"

    suspend fun load(
        latitude: Double,
        longitude: Double,
        cachedCity: String?,
        twcApiKey: String? = null
    ): WeatherBundle = withContext(Dispatchers.IO) {
        val twc = twcApiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
            runCatching { fetchTheWeatherCompany(latitude, longitude, key) }.getOrNull()
        }
        val primary = twc ?: fetchOpenMeteo(latitude, longitude)
        val posts = runCatching { fetchLiorPosts() }.getOrDefault(emptyList())
        val city = cachedCity?.takeIf { it.isNotBlank() }
            ?: runCatching { reverseCity(latitude, longitude) }.getOrNull().orEmpty()
                .ifBlank { "המיקום שלי" }

        WeatherBundle(
            city = city,
            latitude = latitude,
            longitude = longitude,
            temperature = primary.currentTemperature,
            feelsLike = primary.currentFeelsLike,
            humidity = primary.humidity,
            windKmh = primary.currentWind,
            code = primary.currentCode,
            days = primary.model.days,
            hours = primary.hours,
            models = listOf(primary.model),
            liorPosts = posts,
            updatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm · dd/MM")),
            sourceName = primary.model.title
        )
    }

    suspend fun loadWidgetWeather(
        latitude: Double,
        longitude: Double,
        city: String?,
        twcApiKey: String? = null
    ): WidgetWeather = withContext(Dispatchers.IO) {
        val primary = twcApiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
            runCatching { fetchTheWeatherCompany(latitude, longitude, key) }.getOrNull()
        } ?: fetchOpenMeteo(latitude, longitude)
        val resolvedCity = city?.takeIf { it.isNotBlank() }
            ?: runCatching { reverseCity(latitude, longitude) }.getOrNull()
            ?: "המיקום שלי"
        WidgetWeather(
            city = resolvedCity,
            temperature = primary.currentTemperature.toInt(),
            code = primary.currentCode,
            description = weatherDescription(primary.currentCode),
            updatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        )
    }

    suspend fun fetchBestDays(
        latitude: Double,
        longitude: Double,
        twcApiKey: String? = null
    ): List<DailyWeather> = withContext(Dispatchers.IO) {
        val primary = twcApiKey?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
            runCatching { fetchTheWeatherCompany(latitude, longitude, key) }.getOrNull()
        } ?: fetchOpenMeteo(latitude, longitude)
        primary.model.days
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
            .userAgent("Mozilla/5.0 (Android) WhetherApp/1.2")
            .timeout(20_000)
            .get()

        document.select(".tgme_widget_message_wrap").mapNotNull { wrapper ->
            val message = wrapper.selectFirst(".tgme_widget_message_text") ?: return@mapNotNull null
            val messageText = message.text().trim()
            if (messageText.isBlank()) return@mapNotNull null

            val messageRoot = wrapper.selectFirst(".tgme_widget_message")
            val postId = messageRoot?.attr("data-post").orEmpty().ifBlank {
                wrapper.selectFirst("[data-post]")?.attr("data-post").orEmpty()
            }
            if (postId.isBlank()) return@mapNotNull null

            val timestamp = wrapper.selectFirst("time[datetime]")?.attr("datetime").orEmpty()
            LiorPost(id = postId, text = messageText, date = timestamp)
        }.distinctBy { it.id }
            .sortedWith(
                compareByDescending<LiorPost> { it.date }
                    .thenByDescending { it.id.substringAfterLast('/').toLongOrNull() ?: 0L }
            )
            .take(30)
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

    private fun fetchOpenMeteo(latitude: Double, longitude: Double): ParsedModel =
        fetchOpenMeteoModel(latitude, longitude)

    private fun fetchOpenMeteoModel(latitude: Double, longitude: Double): ParsedModel {
        val params = buildString {
            append("latitude=$latitude&longitude=$longitude")
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m")
            append("&hourly=temperature_2m,weather_code,precipitation_probability,precipitation,wind_speed_10m")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,wind_speed_10m_max,precipitation_hours")
            append("&forecast_days=7&forecast_hours=168&timezone=auto")
            append("&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm")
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
        return ParsedModel(
            model = ModelForecast("open_meteo_best_match", "Open-Meteo Best Match", days),
            currentTemperature = currentTemp,
            currentFeelsLike = current.optDouble("apparent_temperature", currentTemp),
            humidity = current.optInt("relative_humidity_2m", 0),
            currentWind = current.optDouble("wind_speed_10m", 0.0),
            currentCode = current.optInt("weather_code", days.firstOrNull()?.code ?: 0),
            hours = hours
        )
    }

    private fun fetchTheWeatherCompany(latitude: Double, longitude: Double, apiKey: String): ParsedModel {
        val geocode = URLEncoder.encode("$latitude,$longitude", "UTF-8")
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val common = "geocode=$geocode&units=m&language=he-IL&format=json&apiKey=$encodedKey"

        // These are the official TWC Developer Package products: current, 7-day daily, 24-hour hourly.
        val currentJson = getJson("$TWC_BASE/v3/wx/observations/current?$common")
        val dailyJson = getJson("$TWC_BASE/v3/wx/forecast/daily/7day?$common")
        val hourlyJson = getJson("$TWC_BASE/v3/wx/forecast/hourly/1day?$common")

        val current = firstObject(currentJson)
        val dayTimes = dailyJson.optJSONArray("validTimeLocal")
            ?: throw IllegalStateException("The Weather Company daily response has no dates")
        val maxValues = dailyJson.optJSONArray("calendarDayTemperatureMax")
            ?: dailyJson.optJSONArray("temperatureMax")
        val minValues = dailyJson.optJSONArray("calendarDayTemperatureMin")
            ?: dailyJson.optJSONArray("temperatureMin")
        val rainValues = dailyJson.optJSONArray("qpfRain") ?: dailyJson.optJSONArray("qpf")
        val daypart = dailyJson.optJSONArray("daypart")?.optJSONObject(0)
        val iconCodes = daypart?.optJSONArray("iconCode")
        val rainChances = daypart?.optJSONArray("precipChance")
        val windSpeeds = daypart?.optJSONArray("windSpeed")
        val summaries = daypart?.optJSONArray("wxPhraseLong")

        val days = (0 until dayTimes.length()).map { index ->
            // TWC daypart entries alternate night/day, and the first pair may contain null.
            val candidateIndices = listOf(2 * index + 2, 2 * index + 1, index)
            val daypartIndex = candidateIndices.firstOrNull { candidate ->
                iconCodes != null && candidate < iconCodes.length() && !iconCodes.isNull(candidate)
            } ?: -1
            val iconCode = if (daypartIndex >= 0) iconCodes?.optInt(daypartIndex, 32) ?: 32 else 32
            val rainChance = if (daypartIndex >= 0) rainChances?.optInt(daypartIndex, 0) ?: 0 else 0
            val wind = if (daypartIndex >= 0) windSpeeds?.optDouble(daypartIndex, 0.0) ?: 0.0 else 0.0
            val code = twcIconToWmo(iconCode)
            DailyWeather(
                date = dayTimes.optString(index).substringBefore('T'),
                code = code,
                max = maxValues?.optDouble(index, 0.0) ?: 0.0,
                min = minValues?.optDouble(index, 0.0) ?: 0.0,
                rainMm = rainValues?.optDouble(index, 0.0) ?: 0.0,
                rainChance = rainChance.coerceIn(0, 100),
                windKmh = wind,
                rainHours = 0.0
            )
        }

        val hourTimes = hourlyJson.optJSONArray("validTimeLocal")
            ?: throw IllegalStateException("The Weather Company hourly response has no times")
        val hourTemperatures = hourlyJson.optJSONArray("temperature")
        val hourCodes = hourlyJson.optJSONArray("iconCode")
        val hourRain = hourlyJson.optJSONArray("qpf")
        val hourProbability = hourlyJson.optJSONArray("precipChance")
        val hourWind = hourlyJson.optJSONArray("windSpeed")
        val hours = (0 until hourTimes.length()).map { index ->
            HourlyWeather(
                time = hourTimes.optString(index).replace(Regex("([+-]\\d{2}:?\\d{2})$"), ""),
                temperature = hourTemperatures?.optDouble(index, 0.0) ?: 0.0,
                code = twcIconToWmo(hourCodes?.optInt(index, 32) ?: 32),
                precipitationMm = hourRain?.optDouble(index, 0.0) ?: 0.0,
                rainChance = (hourProbability?.optInt(index, 0) ?: 0).coerceIn(0, 100),
                windKmh = hourWind?.optDouble(index, 0.0) ?: 0.0
            )
        }

        val currentTemperature = current.optDouble("temperature", days.firstOrNull()?.max ?: 0.0)
        val currentIcon = current.optInt("iconCode", days.firstOrNull()?.code?.let(::wmoToTwcIcon) ?: 32)
        return ParsedModel(
            model = ModelForecast("the_weather_company", "The Weather Company", days),
            currentTemperature = currentTemperature,
            currentFeelsLike = current.optDouble("temperatureFeelsLike", currentTemperature),
            humidity = current.optInt("relativeHumidity", 0),
            currentWind = current.optDouble("windSpeed", 0.0),
            currentCode = twcIconToWmo(currentIcon),
            hours = hours
        )
    }

    private fun firstObject(json: JSONObject): JSONObject {
        return json.optJSONArray("rootArray")?.optJSONObject(0)
            ?: json.optJSONArray("observations")?.optJSONObject(0)
            ?: json.optJSONArray("data")?.optJSONObject(0)
            ?: json
    }

    private fun twcIconToWmo(icon: Int): Int = when (icon) {
        0, 1, 2, 3, 4, 37, 38, 39, 45, 47 -> 95
        5, 6, 7, 8, 10, 18, 35 -> 65
        9, 11, 12, 40 -> 63
        13, 14, 15, 16, 41, 42, 43 -> 73
        17 -> 75
        19, 22, 23, 24, 25 -> 3
        20, 21 -> 45
        26, 27, 28, 29 -> 3
        30, 34 -> 2
        31, 33 -> 0
        32, 36 -> 0
        else -> 2
    }

    private fun wmoToTwcIcon(code: Int): Int = when (code) {
        0 -> 32
        1 -> 34
        2 -> 30
        3 -> 26
        45, 48 -> 20
        in 51..55 -> 11
        in 56..67 -> 12
        in 71..77 -> 16
        in 80..82 -> 39
        in 95..99 -> 4
        else -> 30
    }

    private fun numberAt(array: JSONArray?, index: Int, fallback: Double = 0.0): Double {
        if (array == null || index !in 0 until array.length() || array.isNull(index)) return fallback
        return array.optDouble(index, fallback)
    }

    private fun getJson(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 25_000
        connection.setRequestProperty("User-Agent", "WhetherApp/1.2 (Android weather client)")
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (status !in 200..299) {
                throw IllegalStateException("Weather service returned HTTP $status: ${body.take(180)}")
            }
            when (val parsed = JSONTokener(body).nextValue()) {
                is JSONObject -> parsed
                is JSONArray -> JSONObject().put("rootArray", parsed)
                else -> throw IllegalStateException("Unexpected weather API response")
            }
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
