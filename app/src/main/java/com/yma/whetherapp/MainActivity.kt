package com.yma.whetherapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private data class WeatherPalette(
    val background: Color,
    val panel: Color,
    val panelSoft: Color,
    val accent: Color,
    val secondary: Color,
    val muted: Color,
    val text: Color,
    val heroStart: Color,
    val heroMiddle: Color,
    val heroEnd: Color,
    val isLight: Boolean = false
)

private val NightPalette = WeatherPalette(
    Color(0xFF090B18), Color(0xFF171A31), Color(0xFF222747),
    Color(0xFF9B83FF), Color(0xFF8BC8FF), Color(0xFFAEB5D0), Color.White,
    Color(0xFF383078), Color(0xFF29264F), Color(0xFF17213B)
)
private val BlackPalette = WeatherPalette(
    Color(0xFF000000), Color(0xFF090909), Color(0xFF171717),
    Color(0xFFB69BFF), Color(0xFF8FD7FF), Color(0xFF989898), Color.White,
    Color(0xFF111111), Color(0xFF070707), Color(0xFF000000)
)
private val OceanPalette = WeatherPalette(
    Color(0xFF071520), Color(0xFF10283A), Color(0xFF17384C),
    Color(0xFF3BAFD0), Color(0xFF80DBFF), Color(0xFFA6C2CE), Color.White,
    Color(0xFF15516A), Color(0xFF173A55), Color(0xFF102338)
)
private val SunsetPalette = WeatherPalette(
    Color(0xFF1B101D), Color(0xFF302033), Color(0xFF46304B),
    Color(0xFFFF9A91), Color(0xFFFFC49B), Color(0xFFD8B9C9), Color.White,
    Color(0xFF683A68), Color(0xFF47304F), Color(0xFF251B32)
)
private val ForestPalette = WeatherPalette(
    Color(0xFF081711), Color(0xFF12271D), Color(0xFF1C382A),
    Color(0xFF76C995), Color(0xFFA6E8C3), Color(0xFFA8C5B2), Color.White,
    Color(0xFF1E563A), Color(0xFF16402C), Color(0xFF0A2418)
)
private val LavenderPalette = WeatherPalette(
    Color(0xFF171329), Color(0xFF26203E), Color(0xFF342B50),
    Color(0xFFC4A5FF), Color(0xFFA5B8FF), Color(0xFFC3BADA), Color.White,
    Color(0xFF55427F), Color(0xFF382D5B), Color(0xFF201B3B)
)
private val GraphitePalette = WeatherPalette(
    Color(0xFF151719), Color(0xFF222629), Color(0xFF30363A),
    Color(0xFFFFC46B), Color(0xFF91D6CF), Color(0xFFADB7BC), Color.White,
    Color(0xFF4A514E), Color(0xFF303A3B), Color(0xFF1B2529)
)
private val LightPalette = WeatherPalette(
    Color(0xFFF2F4FB), Color.White, Color(0xFFE5EAF7),
    Color(0xFF6656D9), Color(0xFF347FBA), Color(0xFF586176), Color(0xFF1C2333),
    Color(0xFF7776CF), Color(0xFF8A9DCB), Color(0xFF8CB6CE), true
)
private val LocalWeatherPalette = staticCompositionLocalOf { NightPalette }

private data class SavedLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double
) {
    val key: String get() = "${latitude},${longitude}"
}

private fun paletteFor(id: String): WeatherPalette = when (id) {
    "black" -> BlackPalette
    "ocean" -> OceanPalette
    "sunset" -> SunsetPalette
    "forest" -> ForestPalette
    "lavender" -> LavenderPalette
    "graphite" -> GraphitePalette
    "light" -> LightPalette
    else -> NightPalette
}

private fun readSavedLocations(preferences: android.content.SharedPreferences): List<SavedLocation> =
    runCatching {
        val json = JSONArray(preferences.getString("saved_locations", "[]") ?: "[]")
        (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val lat = item.optDouble("lat", Double.NaN)
            val lon = item.optDouble("lon", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) null
            else SavedLocation(item.optString("name", "מיקום שמור"), lat, lon)
        }
    }.getOrDefault(emptyList())

private fun persistLocations(
    preferences: android.content.SharedPreferences,
    locations: List<SavedLocation>
) {
    val json = JSONArray()
    locations.distinctBy { it.key }.forEach { location ->
        json.put(JSONObject().put("name", location.name).put("lat", location.latitude).put("lon", location.longitude))
    }
    preferences.edit().putString("saved_locations", json.toString()).apply()
}

private fun readActiveLocation(preferences: android.content.SharedPreferences): SavedLocation? {
    val lat = preferences.getString("latitude", null)?.toDoubleOrNull() ?: return null
    val lon = preferences.getString("longitude", null)?.toDoubleOrNull() ?: return null
    return SavedLocation(preferences.getString("city", "המיקום שלי") ?: "המיקום שלי", lat, lon)
}

private fun formatTemperature(value: Double, unit: String): String {
    return if (unit == "F") "${(value * 9.0 / 5.0 + 32.0).roundToInt()}°F"
    else "${value.roundToInt()}°"
}

private fun liorPostsForDay(posts: List<LiorPost>, dateString: String): List<LiorPost> {
    val selectedDate = runCatching { LocalDate.parse(dateString) }.getOrNull() ?: return emptyList()
    val dateTokens = listOf(
        selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
        selectedDate.format(DateTimeFormatter.ofPattern("d/M/yyyy")),
        selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
        selectedDate.format(DateTimeFormatter.ofPattern("d.M.yyyy")),
        selectedDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
        selectedDate.format(DateTimeFormatter.ofPattern("d/M")),
        selectedDate.format(DateTimeFormatter.ofPattern("dd/MM")),
        selectedDate.format(DateTimeFormatter.ofPattern("d.M")),
        selectedDate.format(DateTimeFormatter.ofPattern("dd.MM"))
    )
    return posts.filter { post ->
        val text = post.text
        val explicitDateMatch = dateTokens.any { token ->
            Regex("(?<![0-9])${Regex.escape(token)}(?![0-9])").containsMatchIn(text)
        }
        val publishedDate = runCatching { LocalDate.parse(post.date.take(10)) }.getOrNull()
        val relativeDateMatch = publishedDate != null && (
            (text.contains("היום") && publishedDate == selectedDate) ||
                (text.contains("מחר") && publishedDate.plusDays(1) == selectedDate) ||
                (text.contains("הלילה") && publishedDate == selectedDate)
            )
        explicitDateMatch || relativeDateMatch
    }.sortedByDescending { it.date }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        window.statusBarColor = android.graphics.Color.rgb(9, 11, 24)
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 24)
        setContent { WhetherApp() }
    }
}

@Composable
private fun WhetherApp() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("whether_preferences", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    val fusedLocation = remember { LocationServices.getFusedLocationProviderClient(context) }

    var themeId by remember { mutableStateOf(preferences.getString("theme_id", "night") ?: "night") }
    var temperatureUnit by remember { mutableStateOf(preferences.getString("temperature_unit", "C") ?: "C") }
    var updateHours by remember { mutableStateOf(preferences.getInt("update_hours", 1).coerceIn(1, 6)) }
    var twcApiKey by remember { mutableStateOf(preferences.getString("twc_api_key", "") ?: "") }
    var weather by remember { mutableStateOf<WeatherBundle?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var locationMessage by remember { mutableStateOf("כדי להציג תחזית מקומית, אפשר גישה למיקום") }
    var selectedTab by remember { mutableStateOf(0) }
    var selectedDayDate by remember { mutableStateOf<String?>(null) }
    var notificationsEnabled by remember {
        mutableStateOf(preferences.getBoolean("notifications_enabled", true))
    }
    var locations by remember { mutableStateOf(readSavedLocations(preferences)) }
    var activeLocation by remember { mutableStateOf(readActiveLocation(preferences)) }
    var locationDialogOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<LocationSearchResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }

    fun scheduleUpdates(hours: Int = updateHours) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WeatherUpdateWorker>(hours.toLong(), TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "whether-weather-updates",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun loadWeather(location: SavedLocation) {
        activeLocation = location
        preferences.edit()
            .putString("latitude", location.latitude.toString())
            .putString("longitude", location.longitude.toString())
            .putString("city", location.name)
            .apply()
        loading = true
        errorMessage = null
        locationMessage = "מעדכן תחזית עבור ${location.name}…"
        scope.launch {
            runCatching {
                WeatherRepository.load(
                    location.latitude,
                    location.longitude,
                    location.name.takeUnless { it == "המיקום הנוכחי" || it == "מיקום נוכחי" },
                    twcApiKey
                )
            }.onSuccess { loaded ->
                weather = loaded
                loading = false
                locationMessage = "עודכן ב־${loaded.updatedAt}"
                errorMessage = null
                val resolved = location.copy(name = loaded.city)
                activeLocation = resolved
                val updatedLocations = (listOf(resolved) + locations).distinctBy { it.key }.take(20)
                locations = updatedLocations
                persistLocations(preferences, updatedLocations)
                preferences.edit()
                    .putString("city", loaded.city)
                    .putString("latitude", loaded.latitude.toString())
                    .putString("longitude", loaded.longitude.toString())
                    .putString("widget_city", loaded.city)
                    .putInt("widget_temperature", loaded.temperature.roundToInt())
                    .putInt("widget_code", loaded.code)
                    .putString("widget_description", weatherDescription(loaded.code))
                    .putString("widget_updated_at", loaded.updatedAt)
                    .apply()
                WeatherWidgetProvider.updateAll(context)
                scheduleUpdates()
            }.onFailure {
                loading = false
                errorMessage = "לא הצלחנו לטעון את כל הנתונים. בדוק את חיבור האינטרנט ונסה לרענן."
                locationMessage = it.localizedMessage?.take(120) ?: "שגיאה בעדכון התחזית"
            }
        }
    }

    fun fetchCityResults() {
        if (searchQuery.trim().length < 2) {
            searchError = "הקלד לפחות שתי אותיות"
            searchResults = emptyList()
            return
        }
        searching = true
        searchError = null
        scope.launch {
            runCatching { WeatherRepository.searchLocations(searchQuery) }
                .onSuccess {
                    searchResults = it
                    if (it.isEmpty()) searchError = "לא נמצאו מיקומים. נסה לכתוב באנגלית או בעברית."
                    searching = false
                }.onFailure {
                    searchError = "לא ניתן לחפש כרגע. בדוק את החיבור לאינטרנט."
                    searching = false
                }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
        preferences.edit()
            .putBoolean("notifications_enabled", granted)
            .putBoolean("notifications_permission_asked", true)
            .apply()
        if (granted) scheduleUpdates()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            try {
                fusedLocation.getCurrentLocation(
                    if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true)
                        Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    CancellationTokenSource().token
                ).addOnSuccessListener { location ->
                    if (location != null) {
                        loadWeather(SavedLocation("המיקום הנוכחי", location.latitude, location.longitude))
                    } else {
                        fusedLocation.lastLocation.addOnSuccessListener { last ->
                            if (last != null) loadWeather(SavedLocation("המיקום הנוכחי", last.latitude, last.longitude))
                            else locationMessage = "לא התקבל מיקום. ודא שהמיקום במכשיר מופעל."
                        }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
                    }
                }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
            } catch (_: SecurityException) {
                locationMessage = "אין הרשאת מיקום"
            }
        } else {
            locationMessage = "אפשר גישה למיקום בהגדרות כדי לקבל תחזית מדויקת לאזור שלך"
        }
    }

    fun requestCurrentLocation() {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        try {
            fusedLocation.getCurrentLocation(
                if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { location ->
                if (location != null) {
                    loadWeather(SavedLocation("המיקום הנוכחי", location.latitude, location.longitude))
                } else {
                    fusedLocation.lastLocation.addOnSuccessListener { last ->
                        if (last != null) loadWeather(SavedLocation("המיקום הנוכחי", last.latitude, last.longitude))
                        else locationMessage = "לא התקבל מיקום. ודא שהמיקום במכשיר מופעל ונסה שוב."
                    }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
                }
            }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
        } catch (_: SecurityException) {
            locationMessage = "אין הרשאת מיקום"
        }
    }

    LaunchedEffect(Unit) {
        val saved = activeLocation
        if (saved != null) loadWeather(saved) else requestCurrentLocation()
    }

    LaunchedEffect(weather?.city) {
        if (weather != null && Build.VERSION.SDK_INT >= 33 &&
            !preferences.getBoolean("notifications_permission_asked", false)
        ) {
            preferences.edit().putBoolean("notifications_permission_asked", true).apply()
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val palette = paletteFor(themeId)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalWeatherPalette provides palette
    ) {
        val scheme = if (palette.isLight) {
            lightColorScheme(
                primary = palette.accent,
                secondary = palette.secondary,
                background = palette.background,
                surface = palette.panel,
                onPrimary = Color.White,
                onBackground = palette.text,
                onSurface = palette.text
            )
        } else {
            darkColorScheme(
                primary = palette.accent,
                secondary = palette.secondary,
                background = palette.background,
                surface = palette.panel,
                onPrimary = Color.White,
                onBackground = palette.text,
                onSurface = palette.text
            )
        }

        MaterialTheme(colorScheme = scheme) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(palette.heroStart.copy(alpha = 0.24f), palette.background, palette.heroEnd.copy(alpha = 0.18f))
                    )
                )
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        if (selectedDayDate == null) {
                            NavigationBar(containerColor = palette.panel.copy(alpha = 0.98f), tonalElevation = 0.dp) {
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Text("☀️", fontSize = 18.sp) },
                                    label = { Text("היום") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Text("📅", fontSize = 18.sp) },
                                    label = { Text("תחזית") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    icon = { Text("📡", fontSize = 18.sp) },
                                    label = { Text("ליאור") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 3,
                                    onClick = { selectedTab = 3 },
                                    icon = { Text("⚙️", fontSize = 18.sp) },
                                    label = { Text("הגדרות") }
                                )
                            }
                        }
                    }
                ) { padding ->
                    val selectedDay = weather?.days?.firstOrNull { it.date == selectedDayDate }
                    if (selectedDayDate != null && selectedDay != null && weather != null) {
                        DayDetailScreen(
                            modifier = Modifier.padding(padding),
                            day = selectedDay,
                            models = weather!!.models,
                            hours = weather!!.hours.filter { it.date == selectedDay.date },
                            liorPosts = weather!!.liorPosts,
                            unit = temperatureUnit,
                            onBack = { selectedDayDate = null }
                        )
                    } else {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                modifier = Modifier.padding(padding),
                                weather = weather,
                                loading = loading,
                                locationMessage = locationMessage,
                                errorMessage = errorMessage,
                                notificationsEnabled = notificationsEnabled,
                                unit = temperatureUnit,
                                onRefresh = {
                                    val target = activeLocation
                                    if (target != null) loadWeather(target) else requestCurrentLocation()
                                },
                                onOpenLocations = { locationDialogOpen = true },
                                onDayClick = { selectedDayDate = it }
                            )
                            1 -> ForecastScreen(
                                modifier = Modifier.padding(padding),
                                days = weather?.days.orEmpty(),
                                loading = loading,
                                unit = temperatureUnit,
                                onRefresh = {
                                    val target = activeLocation
                                    if (target != null) loadWeather(target) else requestCurrentLocation()
                                },
                                onDayClick = { selectedDayDate = it }
                            )
                            2 -> LiorScreen(Modifier.padding(padding), weather?.liorPosts.orEmpty(), loading)
                            else -> SettingsScreen(
                                modifier = Modifier.padding(padding),
                                themeId = themeId,
                                onThemeChange = {
                                    themeId = it
                                    preferences.edit().putString("theme_id", it).apply()
                                },
                                temperatureUnit = temperatureUnit,
                                onUnitChange = {
                                    temperatureUnit = it
                                    preferences.edit().putString("temperature_unit", it).apply()
                                },
                                notificationsEnabled = notificationsEnabled,
                                onNotificationsChanged = { enabled ->
                                    if (!enabled) {
                                        notificationsEnabled = false
                                        preferences.edit().putBoolean("notifications_enabled", false).apply()
                                    } else if (Build.VERSION.SDK_INT >= 33 &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        notificationsEnabled = true
                                        preferences.edit().putBoolean("notifications_enabled", true).apply()
                                        scheduleUpdates()
                                    }
                                },
                                updateHours = updateHours,
                                onUpdateHoursChanged = {
                                    updateHours = it
                                    preferences.edit().putInt("update_hours", it).apply()
                                    scheduleUpdates(it)
                                },
                                activeLocation = activeLocation,
                                savedLocations = locations,
                                twcApiKey = twcApiKey,
                                onTwcApiKeySave = { newKey ->
                                    twcApiKey = newKey
                                    preferences.edit().putString("twc_api_key", newKey).apply()
                                    val target = activeLocation
                                    if (target != null) loadWeather(target)
                                },
                                onOpenLocations = { locationDialogOpen = true },
                                onRefresh = {
                                    val target = activeLocation
                                    if (target != null) loadWeather(target) else requestCurrentLocation()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (locationDialogOpen) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalWeatherPalette provides palette
        ) {
            MaterialTheme(
                colorScheme = if (palette.isLight) {
                    lightColorScheme(
                        primary = palette.accent, secondary = palette.secondary,
                        background = palette.background, surface = palette.panel,
                        onPrimary = Color.White, onBackground = palette.text, onSurface = palette.text
                    )
                } else {
                    darkColorScheme(
                        primary = palette.accent, secondary = palette.secondary,
                        background = palette.background, surface = palette.panel,
                        onPrimary = Color.White, onBackground = palette.text, onSurface = palette.text
                    )
                }
            ) {
        LocationPickerDialog(
            query = searchQuery,
            onQueryChange = {
                searchQuery = it
                searchError = null
            },
            results = searchResults,
            savedLocations = locations,
            activeLocation = activeLocation,
            searching = searching,
            error = searchError,
            onSearch = ::fetchCityResults,
            onCurrentLocation = {
                locationDialogOpen = false
                requestCurrentLocation()
            },
            onSelect = { result ->
                val location = SavedLocation(result.displayName, result.latitude, result.longitude)
                val updated = (listOf(location) + locations).distinctBy { it.key }.take(20)
                locations = updated
                persistLocations(preferences, updated)
                locationDialogOpen = false
                searchResults = emptyList()
                searchQuery = ""
                loadWeather(location)
            },
            onSelectSaved = { location ->
                locationDialogOpen = false
                loadWeather(location)
            },
            onDismiss = { locationDialogOpen = false }
        )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    weather: WeatherBundle?,
    loading: Boolean,
    locationMessage: String,
    errorMessage: String?,
    notificationsEnabled: Boolean,
    unit: String,
    onRefresh: () -> Unit,
    onOpenLocations: () -> Unit,
    onDayClick: (String) -> Unit
) {
    val c = LocalWeatherPalette.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Whether", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = c.text)
                    Text("מזג האוויר, קצת יותר ברור", fontSize = 13.sp, color = c.muted)
                }
                Surface(
                    shape = CircleShape,
                    color = c.panelSoft,
                    modifier = Modifier.size(44.dp).clickable(onClick = onRefresh)
                ) {
                    Box(contentAlignment = Alignment.Center) { Text("↻", fontSize = 26.sp, color = c.secondary) }
                }
            }
        }
        item {
            if (weather != null) {
                WeatherHero(
                    weather = weather,
                    unit = unit,
                    onOpenLocations = onOpenLocations
                )
            } else {
                Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (loading) CircularProgressIndicator(color = c.accent)
                        else Text("📍", fontSize = 36.sp)
                        Text(if (loading) "טוען את התחזית שלך…" else locationMessage, color = c.text, textAlign = TextAlign.Center)
                        if (!loading) Button(onClick = onRefresh) { Text("השתמש במיקום שלי") }
                        errorMessage?.let {
                            Text(it, color = Color(0xFFE57373), textAlign = TextAlign.Center, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (weather != null) {
            item {
                SectionHeading("תחזית שעתית", "מבט על השעות הקרובות")
            }
            item { HourlyStrip(weather.hours, unit) }
            item { SectionHeading("הימים הקרובים", "לחץ על יום כדי להעמיק בתחזית") }
            item { ForecastStrip(weather.days.take(7), unit, onDayClick) }
            item { ModelComparison(weather.models, weather.days.firstOrNull(), unit) }
            item { LiorPreview(weather.liorPosts.firstOrNull()) }
            item {
                Text(
                    "עודכן ב־${weather.updatedAt} · ${if (notificationsEnabled) "התראות פעילות" else "התראות כבויות"}",
                    color = c.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        } else if (errorMessage != null) {
            item { Text(errorMessage, color = Color(0xFFE57373), fontSize = 12.sp) }
        }
    }
}

@Composable
private fun WeatherHero(
    weather: WeatherBundle,
    unit: String,
    onOpenLocations: () -> Unit
) {
    val c = LocalWeatherPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Box(
            Modifier.background(
                Brush.linearGradient(listOf(c.heroStart, c.heroMiddle, c.heroEnd))
            ).padding(21.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📍", fontSize = 15.sp)
                    Spacer(Modifier.width(5.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            weather.city,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            modifier = Modifier.clickable(onClick = onOpenLocations),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(weather.sourceName, color = Color(0xFFCCDAF0), fontSize = 10.sp)
                    }
                    Surface(
                        color = Color(0x337FC6FF),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.clickable(onClick = onOpenLocations)
                    ) {
                        Text("שינוי מיקום", color = Color(0xFFB9E2FF), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(formatTemperature(weather.temperature, unit), color = Color.White, fontSize = 65.sp, fontWeight = FontWeight.Light, lineHeight = 70.sp)
                        Text(weatherDescription(weather.code), color = Color(0xFFE0E3F6), fontSize = 17.sp)
                        Text("מרגיש כמו ${formatTemperature(weather.feelsLike, unit)}", color = c.muted, fontSize = 13.sp)
                    }
                    WeatherScene(weather.code, Modifier.size(116.dp))
                }
                weather.days.firstOrNull()?.let { today ->
                    Text(
                        "מקסימום ${formatTemperature(today.max, unit)}   ·   מינימום ${formatTemperature(today.min, unit)}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Metric("💧", "לחות", "${weather.humidity}%")
                    Metric("🌬️", "רוח", "${weather.windKmh.roundToInt()} קמ״ש")
                    Metric("🌡️", "תחושה", formatTemperature(weather.feelsLike, unit))
                }
            }
        }
    }
}

@Composable
private fun WeatherScene(code: Int, modifier: Modifier = Modifier) {
    val c = LocalWeatherPalette.current
    val transition = rememberInfiniteTransition(label = "weatherMotion")
    val rainPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1050, easing = LinearEasing), RepeatMode.Restart),
        label = "rainPhase"
    )
    val flash by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 3200
                0f at 0
                0f at 1150
                1f at 1260
                0.18f at 1370
                0f at 1540
                0f at 3200
            },
            RepeatMode.Restart
        ),
        label = "lightningFlash"
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val storm = code in 95..99
        val wet = code in 51..67 || code in 80..82 || storm
        val snow = code in 71..77 || code in 85..86
        val sun = code in 0..2

        if (sun) {
            val center = androidx.compose.ui.geometry.Offset(w * 0.69f, h * 0.31f)
            val radius = w * 0.17f
            for (angle in 0 until 360 step 45) {
                val radians = Math.toRadians(angle.toDouble())
                val inner = radius * 1.2f
                val outer = radius * 1.55f
                drawLine(
                    Color(0xFFFFD978),
                    androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(radians).toFloat() * inner, center.y + kotlin.math.sin(radians).toFloat() * inner),
                    androidx.compose.ui.geometry.Offset(center.x + kotlin.math.cos(radians).toFloat() * outer, center.y + kotlin.math.sin(radians).toFloat() * outer),
                    strokeWidth = (w * 0.035f).coerceAtLeast(2f)
                )
            }
            drawCircle(Color(0xFFFFD76C), radius, center)
        }

        if (code != 0 || wet || snow) {
            val shadow = if (c.isLight) Color(0xFFB9C2D2) else Color(0xFF9EAAC1)
            val cloudTop = Color(0xFFF5F7FC)
            val cloudSide = Color(0xFFDCE3EF)
            val baseY = h * 0.46f
            drawCircle(shadow.copy(alpha = 0.42f), w * 0.23f, androidx.compose.ui.geometry.Offset(w * 0.42f, baseY + h * 0.07f))
            drawCircle(cloudSide, w * 0.24f, androidx.compose.ui.geometry.Offset(w * 0.41f, baseY + h * 0.02f))
            drawCircle(cloudTop, w * 0.21f, androidx.compose.ui.geometry.Offset(w * 0.57f, baseY - h * 0.08f))
            drawCircle(cloudTop, w * 0.16f, androidx.compose.ui.geometry.Offset(w * 0.75f, baseY + h * 0.02f))
            drawRoundRect(
                cloudSide,
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.23f, baseY + h * 0.015f),
                size = androidx.compose.ui.geometry.Size(w * 0.62f, h * 0.24f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f)
            )
            drawRoundRect(
                cloudTop,
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.25f, baseY - h * 0.025f),
                size = androidx.compose.ui.geometry.Size(w * 0.57f, h * 0.22f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.11f)
            )
        }

        if (wet) {
            for (i in 0 until 7) {
                val x = w * (0.28f + (i % 7) * 0.075f)
                val offset = (rainPhase * 0.28f + (i % 4) * 0.18f) % 0.52f
                val y = h * (0.71f + offset)
                val bottom = h * 0.96f
                val startY = if (y > bottom) h * 0.71f + (y - bottom) else y
                drawLine(
                    Color(0xFF62BDF2).copy(alpha = 0.88f),
                    androidx.compose.ui.geometry.Offset(x, startY),
                    androidx.compose.ui.geometry.Offset(x - w * 0.025f, startY + h * 0.10f),
                    strokeWidth = (w * 0.027f).coerceAtLeast(2f)
                )
            }
        }

        if (snow) {
            for (i in 0 until 9) {
                val x = w * (0.26f + (i % 5) * 0.12f)
                val offset = (rainPhase * 0.24f + (i % 3) * 0.14f) % 0.32f
                val y = h * (0.70f + offset)
                drawCircle(
                    Color.White,
                    (w * 0.023f).coerceAtLeast(1.8f),
                    androidx.compose.ui.geometry.Offset(x, y)
                )
            }
        }

        if (storm) {
            val bolt = Path().apply {
                moveTo(w * 0.60f, h * 0.57f)
                lineTo(w * 0.48f, h * 0.77f)
                lineTo(w * 0.57f, h * 0.77f)
                lineTo(w * 0.50f, h * 0.97f)
                lineTo(w * 0.70f, h * 0.69f)
                lineTo(w * 0.61f, h * 0.70f)
                close()
            }
            drawPath(bolt, Color(0xFFFFD24A).copy(alpha = 0.76f + flash * 0.24f))
            if (flash > 0.1f) {
                drawCircle(
                    Color.White.copy(alpha = flash * 0.18f),
                    w * 0.42f,
                    androidx.compose.ui.geometry.Offset(w * 0.56f, h * 0.60f)
                )
            }
        }
    }
}

@Composable
private fun Metric(icon: String, title: String, value: String) {
    val c = LocalWeatherPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(icon, fontSize = 18.sp)
        Text(title, color = c.muted, fontSize = 10.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    val c = LocalWeatherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = c.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = c.muted, fontSize = 12.sp)
    }
}

@Composable
private fun HourlyStrip(hours: List<HourlyWeather>, unit: String) {
    val c = LocalWeatherPalette.current
    val now = LocalDateTime.now()
    val future = hours.filter { hour ->
        runCatching { LocalDateTime.parse(hour.time).isAfter(now.minusHours(1)) }.getOrDefault(true)
    }.take(24)
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
        if (future.isEmpty()) {
            Text("תחזית שעתית לא זמינה כרגע", color = c.muted, modifier = Modifier.padding(18.dp))
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                future.forEachIndexed { index, hour ->
                    Column(
                        Modifier.width(61.dp).padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(if (index == 0) "עכשיו" else hour.hour, color = c.muted, fontSize = 10.sp)
                        Text(weatherEmoji(hour.code), fontSize = 24.sp)
                        Text(formatTemperature(hour.temperature, unit), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        if (hour.rainChance > 0 || hour.precipitationMm > 0.1) {
                            Text("💧${hour.rainChance}%", color = c.secondary, fontSize = 10.sp)
                        } else {
                            Text("—", color = c.muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastStrip(days: List<DailyWeather>, unit: String, onDayClick: (String) -> Unit) {
    val c = LocalWeatherPalette.current
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 14.dp, horizontal = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            days.forEach { day ->
                Column(
                    Modifier.width(67.dp).clip(RoundedCornerShape(17.dp))
                        .clickable { onDayClick(day.date) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(WeatherRepository.formatDate(day.date).take(7), color = c.muted, fontSize = 10.sp, maxLines = 1)
                    Text(weatherEmoji(day.code), fontSize = 25.sp)
                    Text(formatTemperature(day.max, unit), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(formatTemperature(day.min, unit), color = c.muted, fontSize = 12.sp)
                    if (day.rainChance > 0) Text("💧${day.rainChance}%", color = c.secondary, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun ModelComparison(models: List<ModelForecast>, day: DailyWeather?, unit: String) {
    val c = LocalWeatherPalette.current
    val primary = models.firstOrNull()
    val forecast = primary?.let { model ->
        day?.let { selected -> model.days.firstOrNull { it.date == selected.date } }
            ?: model.days.firstOrNull()
    }
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("מקור התחזית הפעיל", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("מקור מרכזי אחד, בלי לערבב עשרות מודלים", color = c.muted, fontSize = 11.sp)
            if (primary == null || forecast == null) {
                Text("נתוני מקור התחזית לא זמינים כרגע.", color = c.muted, fontSize = 12.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(primary.title, color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "גשם ${forecast.rainMm.roundToInt()} מ״מ · סיכוי ${forecast.rainChance}%",
                            color = c.muted,
                            fontSize = 11.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatTemperature(forecast.max, unit), color = c.secondary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(formatTemperature(forecast.min, unit), color = c.muted, fontSize = 11.sp)
                    }
                }
                Text(
                    if (primary.id == "the_weather_company")
                        "הנתונים מגיעים מ־The Weather Company דרך ה־API הרשמי."
                    else
                        "כרגע פועל מקור הגיבוי Open-Meteo Best Match. כדי להפעיל את The Weather Company, יש להזין מפתח API בהגדרות.",
                    color = c.muted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
private fun LiorPreview(post: LiorPost?) {
    val c = LocalWeatherPalette.current
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.panelSoft)
    ) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("העדכון האחרון של ליאור סודרי", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("📡", fontSize = 22.sp)
            }
            Text("ההודעה החדשה ביותר מופיעה ראשונה", color = c.secondary, fontSize = 11.sp)
            if (post != null) {
                Text(post.text, color = c.text, fontSize = 12.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                Text(post.date.replace("T", " ").take(16), color = c.muted, fontSize = 10.sp)
            } else {
                Text("אין כרגע עדכון זמין.", color = c.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ForecastScreen(
    modifier: Modifier,
    days: List<DailyWeather>,
    loading: Boolean,
    unit: String,
    onRefresh: () -> Unit,
    onDayClick: (String) -> Unit
) {
    val c = LocalWeatherPalette.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("התחזית לשבוע", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("לחץ על יום כדי לראות מודלים, שעות ועדכוני ליאור", color = c.muted, fontSize = 11.sp)
                }
                Surface(color = c.panelSoft, shape = CircleShape, modifier = Modifier.size(42.dp).clickable(onClick = onRefresh)) {
                    Box(contentAlignment = Alignment.Center) { Text("↻", color = c.secondary, fontSize = 24.sp) }
                }
            }
        }
        if (loading && days.isEmpty()) item { CircularProgressIndicator(color = c.accent) }
        if (days.isEmpty() && !loading) item { Text("יש לאפשר מיקום ולחבר את המכשיר לאינטרנט כדי לטעון תחזית.", color = c.muted) }
        items(days, key = { it.date }) { day ->
            ForecastDayCard(day, unit, onClick = { onDayClick(day.date) })
        }
        item {
            Text("תחזית לטווח רחוק פחות ודאית. כשמתקרב אירוע גשם, כדאי להשוות בין המודלים ולעקוב אחרי העדכונים.", color = c.muted, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun ForecastDayCard(day: DailyWeather, unit: String, onClick: () -> Unit) {
    val c = LocalWeatherPalette.current
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = c.panel)
    ) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(WeatherRepository.formatDate(day.date), color = c.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(weatherDescription(day.code), color = c.muted, fontSize = 11.sp)
                Text(
                    "גשם ${day.rainMm.roundToInt()} מ״מ · ${day.rainChance}% · ${day.rainHours.roundToInt()} שעות משקעים",
                    color = c.secondary,
                    fontSize = 10.sp
                )
                Text("רוח עד ${day.windKmh.roundToInt()} קמ״ש", color = c.muted, fontSize = 10.sp)
            }
            Text(weatherEmoji(day.code), fontSize = 34.sp)
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(formatTemperature(day.max, unit), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(formatTemperature(day.min, unit), color = c.muted, fontSize = 13.sp)
                Text("פרטים ←", color = c.secondary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun DayDetailScreen(
    modifier: Modifier,
    day: DailyWeather,
    models: List<ModelForecast>,
    hours: List<HourlyWeather>,
    liorPosts: List<LiorPost>,
    unit: String,
    onBack: () -> Unit
) {
    val c = LocalWeatherPalette.current
    val matchingPosts = liorPostsForDay(liorPosts, day.date)
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = c.panelSoft, modifier = Modifier.size(40.dp).clickable(onClick = onBack)) {
                    Box(contentAlignment = Alignment.Center) { Text("→", color = c.text, fontSize = 22.sp) }
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(WeatherRepository.formatDate(day.date), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("תחזית מפורטת ליום שבחרת", color = c.muted, fontSize = 11.sp)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(25.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(weatherDescription(day.code), color = c.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("מקסימום ${formatTemperature(day.max, unit)} · מינימום ${formatTemperature(day.min, unit)}", color = c.muted, fontSize = 12.sp)
                        Text("משקעים ${day.rainMm.roundToInt()} מ״מ · סיכוי ${day.rainChance}%", color = c.secondary, fontSize = 12.sp)
                        Text("רוח ${day.windKmh.roundToInt()} קמ״ש · ${day.rainHours.roundToInt()} שעות משקעים", color = c.muted, fontSize = 11.sp)
                    }
                    Text(weatherEmoji(day.code), fontSize = 48.sp)
                }
            }
        }
        item { SectionHeading("תחזית שעתית", "לפי מקור התחזית הפעיל") }
        item { HourlyStrip(hours, unit) }
        item { SectionHeading("מקור התחזית", "התחזית ל־${day.date}") }
        item { ModelComparison(models, day, unit) }
        item { SectionHeading("ליאור סודרי", "פוסטים שמזכירים במפורש את היום הזה") }
        if (matchingPosts.isNotEmpty()) {
            items(matchingPosts, key = { it.id }) { post -> LiorPostCard(post) }
        } else {
            item {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("לא נמצא פוסט שמציין במפורש את היום הזה.", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            "כדי לא לייחס לליאור תחזית שלא נכתבה לתאריך הזה, מוצגים כאן רק פוסטים עם תאריך זהה במפורש.",
                            color = c.muted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        Text("לא נמצאה הודעה של ליאור שמזכירה את התאריך הזה.", color = c.muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiorScreen(modifier: Modifier, posts: List<LiorPost>, loading: Boolean) {
    val c = LocalWeatherPalette.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Text("העדכונים של ליאור סודרי", color = c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("ההודעות החדשות ביותר מופיעות למעלה", color = c.muted, fontSize = 12.sp)
        }
        if (loading && posts.isEmpty()) item { CircularProgressIndicator(color = c.accent) }
        if (posts.isEmpty() && !loading) item {
            Text("אין כרגע עדכונים זמינים.", color = c.muted)
        }
        items(posts, key = { it.id }) { post -> LiorPostCard(post) }
        item {
            Text("הטקסטים מתעדכנים מתוך הפוסטים הציבוריים. אין מעבר לטלגרם מתוך האפליקציה.", color = c.muted, fontSize = 10.sp, modifier = Modifier.padding(7.dp))
        }
    }
}

@Composable
private fun LiorPostCard(post: LiorPost) {
    val c = LocalWeatherPalette.current
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = c.panel)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("עדכון מהערוץ", color = c.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(post.date.replace("T", " ").take(16), color = c.muted, fontSize = 10.sp)
            }
            Text(post.text, color = c.text, fontSize = 12.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    themeId: String,
    onThemeChange: (String) -> Unit,
    temperatureUnit: String,
    onUnitChange: (String) -> Unit,
    notificationsEnabled: Boolean,
    onNotificationsChanged: (Boolean) -> Unit,
    updateHours: Int,
    onUpdateHoursChanged: (Int) -> Unit,
    activeLocation: SavedLocation?,
    savedLocations: List<SavedLocation>,
    twcApiKey: String,
    onTwcApiKeySave: (String) -> Unit,
    onOpenLocations: () -> Unit,
    onRefresh: () -> Unit
) {
    val c = LocalWeatherPalette.current
    var apiKeyDraft by remember(twcApiKey) { mutableStateOf(twcApiKey) }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        item {
            Text("הגדרות", color = c.text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("התאם את Whether לאיך שנוח לך", color = c.muted, fontSize = 12.sp)
        }
        item {
            SettingsCard(title = "מקור התחזית הראשי", subtitle = "The Weather Company · חיבור רשמי") {
                Text(
                    "כדי להשתמש בנתוני The Weather Company יש להזין כאן API key שקיבלת מהם. לאחר שמירה, האפליקציה תשתמש בנתוני המצב הנוכחי, בתחזית היומית ובתחזית השעתית שלהם. אם אין מפתח פעיל או שההרשאה לא כוללת את המוצר, האפליקציה תחזור אוטומטית ל־Open-Meteo Best Match.",
                    color = c.muted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("The Weather Company API key") },
                    placeholder = { Text("הדבק כאן את המפתח האישי") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Button(
                    onClick = { onTwcApiKeySave(apiKeyDraft.trim()) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("שמור מפתח ועדכן תחזית") }
                Text(
                    "המפתח נשמר באחסון הפרטי של האפליקציה במכשיר ולא נשלח למאגר GitHub. בלי מפתח תקף, המקור הפעיל יהיה Open-Meteo.",
                    color = c.muted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }
        item {
            SettingsCard(title = "ערכות נושא", subtitle = "בחר את המראה של האפליקציה") {
                val choices = listOf(
                    "black" to "שחור AMOLED",
                    "night" to "לילה סגול",
                    "ocean" to "כחול עמוק",
                    "sunset" to "שקיעה",
                    "forest" to "יער",
                    "lavender" to "לבנדר",
                    "graphite" to "גרפיט",
                    "light" to "בהיר"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { (id, label) ->
                                val selected = themeId == id
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) c.accent.copy(alpha = 0.2f) else c.panelSoft,
                                    modifier = Modifier.weight(1f).clickable { onThemeChange(id) }
                                ) {
                                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            when (id) {
                                                "black" -> "⚫"; "night" -> "🌌"; "ocean" -> "🌊";
                                                "sunset" -> "🌇"; "forest" -> "🌲"; "lavender" -> "💜";
                                                "graphite" -> "🪨"; else -> "☀️"
                                            },
                                            fontSize = 22.sp
                                        )
                                        Text(label, color = c.text, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                        Text(if (selected) "נבחר" else "בחר", color = c.muted, fontSize = 9.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SettingsCard(title = "יחידות טמפרטורה", subtitle = "בחירה בין צלזיוס לפרנהייט") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("C" to "צלזיוס °C", "F" to "פרנהייט °F").forEach { (id, label) ->
                        val selected = temperatureUnit == id
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = if (selected) c.accent.copy(alpha = 0.2f) else c.panelSoft,
                            modifier = Modifier.weight(1f).clickable { onUnitChange(id) }
                        ) {
                            Text(label, color = c.text, textAlign = TextAlign.Center, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(13.dp), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            SettingsCard(title = "התראות ועדכונים", subtitle = "רענון נתונים ברקע כשיש חיבור לרשת") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("התראות מזג אוויר", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("סיכום יומי, גשם/רוחות ועדכוני ליאור", color = c.muted, fontSize = 10.sp)
                    }
                    Switch(checked = notificationsEnabled, onCheckedChange = onNotificationsChanged)
                }
                Text("תדירות בדיקה", color = c.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1, 3, 6).forEach { hours ->
                        val selected = updateHours == hours
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.accent.copy(alpha = 0.22f) else c.panelSoft,
                            modifier = Modifier.weight(1f).clickable { onUpdateHoursChanged(hours) }
                        ) {
                            Text(
                                if (hours == 1) "כל שעה" else "כל $hours שעות",
                                color = c.text,
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(vertical = 11.dp)
                            )
                        }
                    }
                }
                Text("המערכת עשויה לדחות רענונים ברקע בהתאם לחיסכון בסוללה של Android.", color = c.muted, fontSize = 10.sp)
            }
        }
        item {
            SettingsCard(title = "מיקומים", subtitle = "שמור כמה ערים ועבור ביניהן") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(activeLocation?.name ?: "לא נבחר מיקום", color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("${savedLocations.size} מיקומים שמורים", color = c.muted, fontSize = 10.sp)
                    }
                    Button(onClick = onOpenLocations) { Text("ניהול") }
                }
            }
        }
        item {
            SettingsCard(title = "ווידג׳ט למסך הבית", subtitle = "הוסף תחזית קטנה שתמיד זמינה") {
                Text(
                    "לחיצה ארוכה על מסך הבית → ווידג׳טים → Whether. אפשר להוסיף כמה עותקים של הווידג׳ט. הנתונים מתעדכנים ברקע ובהתאם למגבלות Android.",
                    color = c.muted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
        item {
            SettingsCard(title = "רענון ידני", subtitle = "טעינת מודלים ועדכוני ערוץ עכשיו") {
                Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("עדכן תחזית עכשיו") }
            }
        }
        item {
            Text(
                "Whether · מקור התחזית: ${if (twcApiKey.isNotBlank()) "The Weather Company (אם המפתח וההרשאה תקפים)" else "Open-Meteo Best Match"} · עדכוני ליאור מוצגים כאן בלבד.",
                color = c.muted,
                textAlign = TextAlign.Center,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth().padding(10.dp)
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val c = LocalWeatherPalette.current
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = c.panel)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = c.muted, fontSize = 10.sp)
                }
                content()
            }
        )
    }
}

@Composable
private fun LocationPickerDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<LocationSearchResult>,
    savedLocations: List<SavedLocation>,
    activeLocation: SavedLocation?,
    searching: Boolean,
    error: String?,
    onSearch: () -> Unit,
    onCurrentLocation: () -> Unit,
    onSelect: (LocationSearchResult) -> Unit,
    onSelectSaved: (SavedLocation) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalWeatherPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("בחירת מיקום", color = c.text, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("חפש עיר או יישוב") },
                    placeholder = { Text("לדוגמה: ירושלים, חיפה, תל אביב") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                Button(onClick = onSearch, enabled = !searching && query.trim().length >= 2, modifier = Modifier.fillMaxWidth()) {
                    Text(if (searching) "מחפש…" else "חיפוש")
                }
                if (searching) CircularProgressIndicator(modifier = Modifier.size(25.dp).align(Alignment.CenterHorizontally), color = c.accent)
                error?.let { Text(it, color = c.muted, fontSize = 11.sp) }
                Text("מיקום המכשיר", color = c.muted, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = c.panelSoft,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onCurrentLocation)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("📍", fontSize = 18.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("השתמש במיקום הנוכחי", color = c.text, fontSize = 12.sp)
                    }
                }
                if (savedLocations.isNotEmpty()) {
                    Text("מיקומים שמורים", color = c.muted, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                    savedLocations.take(5).forEach { location ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(c.panelSoft)
                                .clickable { onSelectSaved(location) }
                                .padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📌", fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(location.name, color = c.text, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                            if (location.key == activeLocation?.key) Text("נבחר", color = c.secondary, fontSize = 10.sp)
                        }
                    }
                }
                if (results.isNotEmpty()) {
                    Text("תוצאות חיפוש", color = c.muted, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                    results.take(7).forEach { result ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(c.panelSoft)
                                .clickable { onSelect(result) }
                                .padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🌍", fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(result.displayName, color = c.text, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("סגירה") } },
        containerColor = c.panel
    )
}

