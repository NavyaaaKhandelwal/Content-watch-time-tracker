package com.example.contentwatchtimetracker

import android.app.AppOpsManager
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

    fun getUsage(context: Context, start: Long, end: Long): List<AppUsage> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = context.packageManager

        return usm.queryAndAggregateUsageStats(start, end).values
            .filter { it.totalTimeInForeground > 0 && pm.getLaunchIntentForPackage(it.packageName) != null }
            .mapNotNull { s ->
                try {
                    val info = pm.getApplicationInfo(s.packageName, 0)
                    AppUsage(
                        s.packageName,
                        pm.getApplicationLabel(info).toString(),
                        s.totalTimeInForeground,
                        pm.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap(),
                        categoryOf(s.packageName)
                    )
                } catch (e: Exception) {
                    null
                }
            }
            .sortedByDescending { it.timeMs }
    }

    fun getTodayUsage(context: Context): List<AppUsage> {
        return getUsage(context, startOfDay(0), System.currentTimeMillis())
    }

    private fun totalBetween(context: Context, start: Long, end: Long): Long {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = context.packageManager
        return usm.queryAndAggregateUsageStats(start, end).values
            .filter { it.totalTimeInForeground > 0 && pm.getLaunchIntentForPackage(it.packageName) != null }
            .sumOf { it.totalTimeInForeground }
    }

    fun getReport(context: Context, days: Int): Report {
        val now = System.currentTimeMillis()
        val labelFormat = SimpleDateFormat(if (days <= 7) "EEE" else "d", Locale.getDefault())

        val dayTotals = (days - 1 downTo 0).map { ago ->
            val start = startOfDay(ago)
            val end = if (ago == 0) now else startOfDay(ago - 1)
            DayTotal(labelFormat.format(Date(start)), totalBetween(context, start, end))
        }

        val apps = getUsage(context, startOfDay(days - 1), now)
        val categories = apps.groupBy { it.category }
            .map { it.key to it.value.sumOf { app -> app.timeMs } }
            .sortedByDescending { it.second }

        val total = dayTotals.sumOf { it.timeMs }
        return Report(
            totalMs = total,
            avgPerDayMs = total / days,
            days = dayTotals,
            topApps = apps.take(5),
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