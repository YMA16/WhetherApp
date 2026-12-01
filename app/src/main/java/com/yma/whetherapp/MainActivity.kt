package com.yma.whetherapp

import android.Manifest
import android.app.Activity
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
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
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val Night = Color(0xFF090B18)
private val Panel = Color(0xFF171A31)
private val PanelLight = Color(0xFF222747)
private val Violet = Color(0xFF9B83FF)
private val SoftBlue = Color(0xFF8BC8FF)
private val Muted = Color(0xFFAEB5D0)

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
    val preferences = remember { context.getSharedPreferences("whether_preferences", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val fusedLocation = remember { LocationServices.getFusedLocationProviderClient(context) }

    var weather by remember { mutableStateOf<WeatherBundle?>(null) }
    var loading by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf("מבקש גישה למיקום שלך…") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf(0) }
    var notificationsEnabled by remember { mutableStateOf(preferences.getBoolean("notifications_enabled", true)) }

    fun scheduleUpdates() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<WeatherUpdateWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "whether-weather-updates", ExistingPeriodicWorkPolicy.KEEP, request
        )
    }

    fun loadCoordinates(latitude: Double, longitude: Double) {
        preferences.edit().putString("latitude", latitude.toString())
            .putString("longitude", longitude.toString()).apply()
        locationMessage = "מיקום עודכן"
        loading = true
        errorMessage = null
        scope.launch {
            runCatching { WeatherRepository.load(latitude, longitude, null) }
                .onSuccess { loaded ->
                    weather = loaded
                    preferences.edit().putString("city", loaded.city).apply()
                    loading = false
                    scheduleUpdates()
                }.onFailure { error ->
                    loading = false
                    errorMessage = "לא הצלחנו לטעון את התחזית. בדוק את החיבור ונסה שוב."
                    locationMessage = error.localizedMessage?.take(100) ?: "שגיאה בטעינת נתוני מזג האוויר"
                }
        }
    }

    fun obtainLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            locationMessage = "נדרשת הרשאת מיקום כדי להציג תחזית מקומית"
            return
        }
        locationMessage = "מאתר את המיקום הנוכחי…"
        try {
            fusedLocation.getCurrentLocation(
                if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { location ->
                if (location != null) loadCoordinates(location.latitude, location.longitude)
                else fusedLocation.lastLocation.addOnSuccessListener { last ->
                    if (last != null) loadCoordinates(last.latitude, last.longitude)
                    else locationMessage = "לא התקבל מיקום. ודא שהמיקום במכשיר מופעל ונסה שוב."
                }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
            }.addOnFailureListener { locationMessage = "לא ניתן לקבל מיקום מהמכשיר" }
        } catch (_: SecurityException) { locationMessage = "אין הרשאת מיקום" }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsEnabled = granted
        preferences.edit().putBoolean("notifications_enabled", granted).apply()
        if (granted) scheduleUpdates()
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            obtainLocation()
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else locationMessage = "אפשר לאפשר מיקום בהגדרות כדי לקבל תחזית לאזור שלך"
    }

    LaunchedEffect(Unit) {
        val hasLocation =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasLocation) obtainLocation()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    fun refresh() {
        val hasLocation =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasLocation) obtainLocation()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Violet, secondary = SoftBlue, background = Night, surface = Panel,
        onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White
    )) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF13132A), Night, Color(0xFF11172A)))
            )) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        NavigationBar(containerColor = Color(0xF016192D), tonalElevation = 0.dp) {
                            NavigationBarItem(selectedTab == 0, { selectedTab = 0 }, icon = { Icon(Icons.Filled.Home, null) }, label = { Text("היום") })
                            NavigationBarItem(selectedTab == 1, { selectedTab = 1 }, icon = { Icon(Icons.Filled.Cloud, null) }, label = { Text("תחזית") })
                            NavigationBarItem(selectedTab == 2, { selectedTab = 2 }, icon = { Icon(Icons.Filled.Article, null) }, label = { Text("ליאור סודרי") })
                        }
                    }
                ) { padding ->
                    when (selectedTab) {
                        0 -> HomeScreen(
                            Modifier.padding(padding), weather, loading, locationMessage, errorMessage,
                            notificationsEnabled, ::refresh,
                            { enabled ->
                                if (!enabled) {
                                    notificationsEnabled = false
                                    preferences.edit().putBoolean("notifications_enabled", false).apply()
                                } else if (Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else {
                                    notificationsEnabled = true
                                    preferences.edit().putBoolean("notifications_enabled", true).apply()
                                    scheduleUpdates()
                                }
                            }, { selectedTab = 2 }
                        )
                        1 -> ForecastScreen(Modifier.padding(padding), weather?.days.orEmpty(), loading, ::refresh)
                        else -> LiorScreen(Modifier.padding(padding), weather?.liorPosts.orEmpty(), loading)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier, weather: WeatherBundle?, loading: Boolean, locationMessage: String,
    errorMessage: String?, notificationsEnabled: Boolean, onRefresh: () -> Unit,
    onNotificationsChanged: (Boolean) -> Unit, onOpenLior: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Whether", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("מזג האוויר, קצת יותר ברור", fontSize = 13.sp, color = Muted)
                }
                Surface(shape = CircleShape, color = Color(0xFF252947), modifier = Modifier.size(44.dp).clickable(onClick = onRefresh)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Refresh, "רענון", tint = SoftBlue) }
                }
            }
        }
        item {
            if (weather != null) WeatherHero(weather)
            else Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (loading) CircularProgressIndicator(color = Violet)
                    else Icon(Icons.Filled.MyLocation, null, tint = SoftBlue, modifier = Modifier.size(36.dp))
                    Text(if (loading) "טוען את התחזית שלך…" else locationMessage, color = Color.White, textAlign = TextAlign.Center)
                    if (!loading) Text("לחץ על רענון לאחר מתן הרשאת מיקום", color = Muted, fontSize = 12.sp)
                    errorMessage?.let { Text(it, color = Color(0xFFFFB4AB), textAlign = TextAlign.Center, fontSize = 12.sp) }
                }
            }
        }
        if (weather != null) {
            item { SectionHeading("הימים הקרובים", "תחזית מקומית לשבוע הקרוב") }
            item { ForecastStrip(weather.days.take(5)) }
            item { ModelComparison(weather.models, weather.days.firstOrNull()) }
            item { LiorPreview(weather.liorPosts.firstOrNull(), onOpenLior) }
        }
        item { NotificationPreference(notificationsEnabled, onNotificationsChanged) }
        item {
            Text(
                "נתוני התחזית המספרית מבוססים על Open-Meteo. עדכוני ליאור סודרי מוצגים בנפרד מערוץ הטלגרם הציבורי שלו.",
                color = Muted, fontSize = 11.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun WeatherHero(weather: WeatherBundle) {
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Box(Modifier.background(Brush.linearGradient(
            listOf(Color(0xFF383078), Color(0xFF29264F), Color(0xFF17213B))
        )).padding(23.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = SoftBlue, modifier = Modifier.size(17.dp))
                    Text(weather.city, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.weight(1f))
                    Surface(color = Color(0x337FC6FF), shape = RoundedCornerShape(50)) {
                        Text("זמן אמת", color = Color(0xFFB9E2FF), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("${weather.temperature.roundToInt()}°", color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Light, lineHeight = 78.sp)
                        Text(weatherDescription(weather.code), color = Color(0xFFE0E3F6), fontSize = 17.sp)
                        Text("מרגיש כמו ${weather.feelsLike.roundToInt()}°", color = Muted, fontSize = 13.sp)
                    }
                    Text(weatherEmoji(weather.code), fontSize = 76.sp)
                }
                val today = weather.days.firstOrNull()
                if (today != null) Text(
                    "מקסימום ${today.max.roundToInt()}°  ·  מינימום ${today.min.roundToInt()}°",
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium
                )
                HorizontalDivider(color = Color(0x447E8EBB))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    WeatherMetric(Icons.Filled.WaterDrop, "לחות", "${weather.humidity}%")
                    WeatherMetric(Icons.Filled.Air, "רוח", "${weather.windKmh.roundToInt()} קמ״ש")
                    WeatherMetric(Icons.Filled.Thermostat, "תחושה", "${weather.feelsLike.roundToInt()}°")
                }
            }
        }
    }
}

@Composable
private fun WeatherMetric(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, tint = SoftBlue, modifier = Modifier.size(19.dp))
        Text(title, color = Muted, fontSize = 11.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}
@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}
@Composable
private fun ForecastStrip(days: List<DailyWeather>) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 17.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            days.forEach { day ->
                Column(
                    Modifier.width(66.dp).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(WeatherRepository.formatDate(day.date), color = Muted, fontSize = 11.sp, maxLines = 1)
                    Text(weatherEmoji(day.code), fontSize = 27.sp)
                    Text("${day.max.roundToInt()}°", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("${day.min.roundToInt()}°", color = Muted, fontSize = 13.sp)
                    if (day.rainChance > 0) Text("💧 ${day.rainChance}%", color = SoftBlue, fontSize = 10.sp)
                    else Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}
@Composable
private fun ModelComparison(models: List<ModelForecast>, bestToday: DailyWeather?) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("השוואת מודלים", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("אותו מיקום, תחזיות ממקורות שונים", color = Muted, fontSize = 11.sp)
                }
                Surface(color = Color(0x332E9BD5), shape = RoundedCornerShape(30.dp)) {
                    Text("DATA", color = SoftBlue, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
            if (models.isEmpty()) Text("השוואת המודלים אינה זמינה כרגע. תחזית Best Match עדיין מוצגת.", color = Muted, fontSize = 12.sp)
            else models.forEach { model ->
                val today = model.days.firstOrNull()
                if (today != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(model.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("מקסימום היום · מינימום ${today.min.roundToInt()}°", color = Muted, fontSize = 10.sp)
                    }
                    Text("${today.max.roundToInt()}°", color = SoftBlue, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (bestToday != null) {
                        val diff = today.max.roundToInt() - bestToday.max.roundToInt()
                        Text(if (diff == 0) "  ·  " else "  ${if (diff > 0) "+" else ""}${diff}°", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            Text("המודלים הם תחזיות עצמאיות; הבדלים ביניהם אינם בהכרח שגיאה.", color = Muted, fontSize = 10.sp)
        }
    }
}
@Composable
private fun LiorPreview(post: LiorPost?, onOpen: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF211B3D))
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("התחזית של ליאור סודרי", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("📡", fontSize = 22.sp)
            }
            Text("עדכונים מהערוץ הציבורי @liorsudry", color = Color(0xFFC3B7F4), fontSize = 11.sp)
            if (post != null) {
                Text(post.text, color = Color(0xFFE8E5F5), fontSize = 13.sp, maxLines = 5, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
                Text("לכל העדכונים ←", color = SoftBlue, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            } else Text("לא הצלחנו לטעון כרגע את הפוסט האחרון. אפשר לפתוח את הערוץ ולצפות בעדכונים.", color = Color(0xFFE8E5F5), fontSize = 12.sp)
        }
    }
}
@Composable
private fun NotificationPreference(enabled: Boolean, onChanged: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = PanelLight)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NotificationsActive, null, tint = Violet, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("עדכוני מזג אוויר", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("עדכוני ליאור סודרי וסיכום יומי, בערך כל 6 שעות", color = Muted, fontSize = 10.sp)
            }
            Switch(checked = enabled, onCheckedChange = onChanged)
        }
    }
}
@Composable
private fun ForecastScreen(modifier: Modifier, days: List<DailyWeather>, loading: Boolean, onRefresh: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("התחזית לשבוע", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("טמפרטורה, גשם ורוח בכל יום", color = Muted, fontSize = 12.sp)
                }
                Surface(color = PanelLight, shape = CircleShape, modifier = Modifier.size(42.dp).clickable(onClick = onRefresh)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Refresh, "רענון", tint = SoftBlue) }
                }
            }
        }
        if (loading && days.isEmpty()) item { CircularProgressIndicator(color = Violet) }
        if (days.isEmpty() && !loading) item { Text("יש לאפשר גישה למיקום במסך היום כדי לטעון תחזית.", color = Muted) }
        items(days) { day -> ForecastDayCard(day) }
        item { Text("תחזית לימים רחוקים פחות ודאית, והמודלים עשויים להתעדכן.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(8.dp)) }
    }
}
@Composable
private fun ForecastDayCard(day: DailyWeather) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(WeatherRepository.formatDate(day.date), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(weatherDescription(day.code), color = Muted, fontSize = 12.sp)
                Text("גשם ${day.rainMm.roundToInt()} מ״מ  ·  סיכוי ${day.rainChance}%", color = SoftBlue, fontSize = 11.sp)
                Text("רוח עד ${day.windKmh.roundToInt()} קמ״ש", color = Muted, fontSize = 11.sp)
            }
            Text(weatherEmoji(day.code), fontSize = 34.sp)
            Spacer(Modifier.width(18.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("${day.max.roundToInt()}°", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text("${day.min.roundToInt()}°", color = Muted, fontSize = 14.sp)
            }
        }
    }
}
@Composable
private fun LiorScreen(modifier: Modifier, posts: List<LiorPost>, loading: Boolean) {
    val context = LocalContext.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("ליאור סודרי", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("תחזיות ועדכונים מהערוץ הציבורי שלו בטלגרם", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(5.dp))
            Card(
                Modifier.fillMaxWidth().clickable { openExternal(context, "https://t.me/liorsudry") },
                shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF211B3D))
            ) { Text("פתיחת ערוץ הטלגרם  ↗", color = SoftBlue, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(16.dp)) }
        }
        if (loading && posts.isEmpty()) item { CircularProgressIndicator(color = Violet) }
        if (posts.isEmpty() && !loading) item { Text("אין כרגע עדכונים זמינים. בדוק את חיבור האינטרנט או פתח את הערוץ בטלגרם.", color = Muted) }
        items(posts) { post ->
            Card(
                Modifier.fillMaxWidth().clickable { openExternal(context, post.url) },
                shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("עדכון מהערוץ", color = SoftBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text(post.date.replace("T", " ").take(16), color = Muted, fontSize = 10.sp)
                    }
                    Text(post.text, color = Color.White, fontSize = 13.sp, lineHeight = 20.sp)
                    Text("לפתיחת הפוסט בטלגרם ←", color = SoftBlue, fontSize = 11.sp)
                }
            }
        }
        item { Text("הפוסטים נטענים מעמוד התצוגה הציבורי של Telegram. התוכן והתחזית שייכים למחבר הערוץ.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(7.dp)) }
    }
}
private fun openExternal(context: Context, address: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
}
