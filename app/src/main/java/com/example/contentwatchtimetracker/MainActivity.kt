package com.example.contentwatchtimetracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.contentwatchtimetracker.ui.theme.ContentWatchTimeTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFFDDE3FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    background = Color(0xFFEEF0F7),
    onBackground = Color(0xFF191B24),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF191B24),
    surfaceVariant = Color(0xFFE3E5F0),
    onSurfaceVariant = Color(0xFF5A5E70),
    surfaceContainer = Color(0xFFF2F3FA),
    surfaceContainerHighest = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondaryContainer = Color(0xFF312E81),
    onSecondaryContainer = Color(0xFFE0E7FF),
    background = Color(0xFF0F1117),
    onBackground = Color(0xFFE6E7EE),
    surface = Color(0xFF14161F),
    onSurface = Color(0xFFE6E7EE),
    surfaceVariant = Color(0xFF2A2D3A),
    onSurfaceVariant = Color(0xFFB4B7C6),
    surfaceContainer = Color(0xFF181A24),
    surfaceContainerHighest = Color(0xFF1F2230)
)

class MainActivity : ComponentActivity() {

    private var permissionGranted by mutableStateOf(false)
    private var refreshTick by mutableIntStateOf(0)
    private var selectedTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ContentWatchTimeTrackerTheme {
                MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors) {
                    val tabs = listOf(
                        "Today" to "📱",
                        "Week" to "📊",
                        "Month" to "🗓",
                        "Settings" to "⚙"
                    )
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            if (permissionGranted) {
                                NavigationBar {
                                    tabs.forEachIndexed { index, tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == index,
                                            onClick = { selectedTab = index },
                                            icon = { Text(tab.second) },
                                            label = { Text(tab.first) }
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(Modifier.padding(innerPadding)) {
                            if (!permissionGranted) {
                                PermissionScreen {
                                    startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                }
                            } else {
                                when (selectedTab) {
                                    0 -> TodayScreen(refreshTick)
                                    1 -> ReportScreen("This week", 7, refreshTick)
                                    2 -> ReportScreen("This month", 30, refreshTick)
                                    else -> SettingsScreen(refreshTick)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionGranted = UsageRepository.hasUsagePermission(this)
        refreshTick++
    }
}

fun isSwipeServiceEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.contains(context.packageName) && enabled.contains("SwipeAccessibilityService")
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
fun HeroCard(label: String, value: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("📊", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(16.dp))
        Text(
            "Usage Access needed",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "To show how long you spend in each app, this app needs Usage Access. " +
                    "It only reads app usage time, and everything stays on your phone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text("Grant permission") }
    }
}

@Composable
fun SwipeCard(stats: SwipeStats, serviceOn: Boolean, onEnable: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Reels and Shorts",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            if (!serviceOn) {
                Text(
                    "Swipe counting is off. It only watches scrolls in Instagram and YouTube, " +
                            "and reads no content.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = onEnable) { Text("Turn on swipe counting") }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${stats.count}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("items watched", modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(
                    if (stats.avgWatchMs > 0) "Average watch length: ${formatSeconds(stats.avgWatchMs)}"
                    else "Average watch length: not enough data yet",
                    style = MaterialTheme.typography.bodyMedium
                )
                stats.perApp.forEach {
                    Text(
                        "${it.first}: ${it.second}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AppRow(app: AppUsage, fraction: Float) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    app.appName,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    fontWeight = FontWeight.Medium
                )
                Text(formatDuration(app.timeMs), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                trackColor = MaterialTheme.colorScheme.primaryContainer
            )
            Text(
                app.category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TodayScreen(refreshTick: Int) {
    val context = LocalContext.current
    val apps by produceState(initialValue = emptyList<AppUsage>(), refreshTick) {
        value = withContext(Dispatchers.Default) { UsageRepository.getTodayUsage(context) }
    }
    val swipes by produceState(initialValue = SwipeStats(0, 0L, emptyList()), refreshTick) {
        value = withContext(Dispatchers.Default) {
            computeSwipeStats(context, dayStart(0), System.currentTimeMillis())
        }
    }
    val serviceOn = remember(refreshTick) { isSwipeServiceEnabled(context) }
    val total = apps.sumOf { it.timeMs }
    val maxMs = (apps.maxOfOrNull { it.timeMs } ?: 1L).coerceAtLeast(1L)
    val dateText = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Today", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { HeroCard("Total screen time", formatDuration(total)) }
        item {
            SwipeCard(swipes, serviceOn) {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        item { SectionTitle("Apps") }
        if (apps.isEmpty()) {
            item { Text("No usage data yet. Open a few apps, then come back.") }
        } else {
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        apps.forEach { app -> AppRow(app, app.timeMs.toFloat() / maxMs.toFloat()) }
                    }
                }
            }
        }
    }
}

@Composable
fun BarChart(data: List<DayTotal>) {
    val max = (data.maxOfOrNull { it.timeMs } ?: 0L).coerceAtLeast(1L)
    val active = MaterialTheme.colorScheme.primary
    val faded = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    Row(
        modifier = Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        data.forEachIndexed { index, d ->
            val fraction = d.timeMs.toFloat() / max.toFloat()
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(maxOf(3f, 110f * fraction).dp)
                        .background(
                            if (index == data.lastIndex) active else faded,
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                        )
                )
                Text(d.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
fun ReportScreen(title: String, days: Int, refreshTick: Int) {
    val context = LocalContext.current
    val report by produceState<Report?>(initialValue = null, refreshTick, days) {
        value = withContext(Dispatchers.Default) { UsageRepository.getReport(context, days) }
    }
    val swipes by produceState(initialValue = SwipeStats(0, 0L, emptyList()), refreshTick, days) {
        value = withContext(Dispatchers.Default) {
            computeSwipeStats(context, dayStart(days - 1), System.currentTimeMillis())
        }
    }
    val serviceOn = remember(refreshTick) { isSwipeServiceEnabled(context) }
    val r = report

    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading...")
        }
    } else {
        val maxApp = (r.topApps.maxOfOrNull { it.timeMs } ?: 1L).coerceAtLeast(1L)
        val catTotal = r.categories.sumOf { it.second }.coerceAtLeast(1L)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Total", formatDuration(r.totalMs), Modifier.weight(1f))
                    StatCard("Average per day", formatDuration(r.avgPerDayMs), Modifier.weight(1f))
                }
            }
            item {
                SwipeCard(swipes, serviceOn) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle("Daily screen time")
                        Spacer(Modifier.height(12.dp))
                        BarChart(r.days)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        SectionTitle("By category")
                        Spacer(Modifier.height(8.dp))
                        if (r.categories.isEmpty()) {
                            Text("No data yet.")
                        }
                        r.categories.forEach { cat ->
                            val share = cat.second.toFloat() / catTotal.toFloat()
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                Text(cat.first, modifier = Modifier.weight(1f))
                                Text(
                                    "${formatDuration(cat.second)}  ·  ${(share * 100).toInt()}%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { share.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        SectionTitle("Top apps")
                        r.topApps.forEach { app ->
                            AppRow(app, app.timeMs.toFloat() / maxApp.toFloat())
                        }
                    }
                }
            }
        }
    }
}