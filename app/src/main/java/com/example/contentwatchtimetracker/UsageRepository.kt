package com.example.contentwatchtimetracker

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AppUsage(
    val packageName: String,
    val appName: String,
    val timeMs: Long,
    val icon: ImageBitmap,
    val category: String
)

data class DayTotal(val label: String, val timeMs: Long)

data class Report(
    val totalMs: Long,
    val avgPerDayMs: Long,
    val days: List<DayTotal>,
    val topApps: List<AppUsage>,
    val categories: List<Pair<String, Long>>
)

private class DayUsage(
    val perDay: LongArray,
    val perApp: Map<String, Long>,
    val bounds: LongArray
)

object UsageRepository {

    private val categoryMap = mapOf(
        "com.instagram.android" to "Short-form video",
        "com.google.android.youtube" to "Long-form video",
        "com.netflix.mediaclient" to "Long-form video",
        "in.startv.hotstar" to "Long-form video",
        "com.amazon.avod.thirdpartyclient" to "Long-form video",
        "com.mxtech.videoplayer.ad" to "Long-form video",
        "com.whatsapp" to "Social",
        "com.facebook.katana" to "Social",
        "com.snapchat.android" to "Social",
        "com.twitter.android" to "Social",
        "org.telegram.messenger" to "Social",
        "com.linkedin.android" to "Social"
    )

    fun categoryOf(packageName: String): String = categoryMap[packageName] ?: "Other"

    fun hasUsagePermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startOfDay(daysAgo: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun toAppUsage(context: Context, packageName: String, timeMs: Long): AppUsage? {
        return try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            AppUsage(
                packageName,
                pm.getApplicationLabel(info).toString(),
                timeMs,
                pm.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap(),
                categoryOf(packageName)
            )
        } catch (e: Exception) {
            null
        }
    }

    // Event type numbers: 1 = app came to foreground, 2 = app went to background,
    // 16 = screen turned off, 26 = device shutdown
    private fun computeUsage(context: Context, days: Int): DayUsage {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = context.packageManager
        val now = System.currentTimeMillis()
        val bounds = LongArray(days + 1) { i -> startOfDay(days - 1 - i) }
        val perDay = LongArray(days)
        val perApp = HashMap<String, Long>()
        val launchable = HashMap<String, Boolean>()

        fun isLaunchable(pkg: String): Boolean =
            launchable.getOrPut(pkg) { pm.getLaunchIntentForPackage(pkg) != null }

        fun addInterval(pkg: String, s: Long, e: Long) {
            if (e <= s || !isLaunchable(pkg)) return
            perApp[pkg] = (perApp[pkg] ?: 0L) + (e - s)
            for (i in 0 until days) {
                val a = maxOf(s, bounds[i])
                val b = minOf(e, bounds[i + 1])
                if (b > a) perDay[i] += b - a
            }
        }

        val events = usm.queryEvents(bounds[0], now)
        val ev = UsageEvents.Event()
        val starts = HashMap<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue
            when (ev.eventType) {
                1 -> if (!starts.containsKey(pkg)) starts[pkg] = ev.timeStamp
                2 -> starts.remove(pkg)?.let { addInterval(pkg, it, ev.timeStamp) }
                16, 26 -> {
                    starts.forEach { (p, s) -> addInterval(p, s, ev.timeStamp) }
                    starts.clear()
                }
            }
        }
        starts.forEach { (p, s) -> addInterval(p, s, now) }

        return DayUsage(perDay, perApp, bounds)
    }

    fun getTodayUsage(context: Context): List<AppUsage> {
        val usage = computeUsage(context, 1)
        return usage.perApp.entries
            .sortedByDescending { it.value }
            .mapNotNull { toAppUsage(context, it.key, it.value) }
    }

    fun getReport(context: Context, days: Int): Report {
        val usage = computeUsage(context, days)
        val fmt = SimpleDateFormat(if (days <= 7) "EEE" else "d", Locale.getDefault())

        val dayTotals = (0 until days).map { i ->
            val show = days <= 7 || i % 5 == 0 || i == days - 1
            DayTotal(
                if (show) fmt.format(Date(usage.bounds[i])) else "",
                usage.perDay[i]
            )
        }

        val categories = usage.perApp.entries
            .groupBy { categoryOf(it.key) }
            .map { entry -> entry.key to entry.value.sumOf { it.value } }
            .sortedByDescending { it.second }

        val topApps = usage.perApp.entries
            .sortedByDescending { it.value }
            .take(5)
            .mapNotNull { toAppUsage(context, it.key, it.value) }

        val total = usage.perDay.sum()
        val daysWithData = usage.perDay.count { it > 0 }.coerceAtLeast(1)

        return Report(
            totalMs = total,
            avgPerDayMs = total / daysWithData,
            days = dayTotals,
            topApps = topApps,
            categories = categories
        )
    }
}

fun formatDuration(ms: Long): String {
    val totalMin = ms / 60000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        totalMin > 0 -> "${m}m"
        else -> "<1m"
    }
}