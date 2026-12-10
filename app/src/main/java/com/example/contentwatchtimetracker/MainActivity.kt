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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.contentwatchtimetracker.ui.theme.ContentWatchTimeTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var permissionGranted by mutableStateOf(false)
    private var refreshTick by mutableIntStateOf(0)
    private var selectedTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ContentWatchTimeTrackerTheme {
                val tabs = listOf("Today", "Week", "Month", "Settings")
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        if (permissionGranted) {
                            NavigationBar {
                                tabs.forEachIndexed { index, name ->
                                    NavigationBarItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {},
                                        label = { Text(name) }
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
fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Usage Access needed", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "To show how long you spend in each app, this app needs Usage Access. " +
                    "It only reads app usage time, and everything stays on your phone."
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text("Grant permission") }
    }
}

@Composable
fun SwipeCard(stats: SwipeStats, serviceOn: Boolean, onEnable: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Reels and Shorts")
            if (!serviceOn) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Swipe counting is off. It only watches scrolls in Instagram and YouTube, " +
                            "and reads no content.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onEnable) { Text("Turn on swipe counting") }
            } else {
                Text("${stats.count} items watched", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (stats.avgWatchMs > 0) "Average watch length: ${formatSeconds(stats.avgWatchMs)}"
                    else "Average watch length: not enough data yet"
                )
                stats.perApp.forEach { Text("${it.first}: ${it.second}") }
            }
        }
    }
}

@Composable
fun AppRow(app: AppUsage) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.appName)
            Text(app.category, style = MaterialTheme.typography.labelSmall)
        }
        Text(formatDuration(app.timeMs))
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

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Today", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Total screen time")
                Text(formatDuration(total), style = MaterialTheme.typography.displaySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        SwipeCard(swipes, serviceOn) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        Spacer(Modifier.height(16.dp))
        if (apps.isEmpty()) {
            Text("No usage data yet. Open a few apps, then come back.")
        } else {
            LazyColumn {
                items(apps, key = { it.packageName }) { app -> AppRow(app) }
            }
        }
    }
}

@Composable
fun BarChart(data: List<DayTotal>) {
    val max = (data.maxOfOrNull { it.timeMs } ?: 0L).coerceAtLeast(1L)
    val barColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        data.forEach { d ->
            val fraction = d.timeMs.toFloat() / max.toFloat()
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((110f * fraction).dp)
                        .background(barColor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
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
        LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
            item {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(Modifier.weight(1f)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Total")
                            Text(formatDuration(r.totalMs), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                    Card(Modifier.weight(1f)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Average per day")
                            Text(formatDuration(r.avgPerDayMs), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SwipeCard(swipes, serviceOn) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                Spacer(Modifier.height(16.dp))
                Text("Daily screen time", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                BarChart(r.days)
                Spacer(Modifier.height(16.dp))
                Text("By category", style = MaterialTheme.typography.titleMedium)
            }
            items(r.categories) { cat ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(cat.first, modifier = Modifier.weight(1f))
                    Text(formatDuration(cat.second))
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                Text("Top apps", style = MaterialTheme.typography.titleMedium)
            }
            items(r.topApps, key = { it.packageName }) { app -> AppRow(app) }
        }
    }
}