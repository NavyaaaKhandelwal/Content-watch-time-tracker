package com.example.contentwatchtimetracker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar

class SwipeStore private constructor(context: Context) :
    SQLiteOpenHelper(context, "swipes.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE swipes (id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, ts INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_swipes_ts ON swipes(ts)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insert(pkg: String, ts: Long) {
        val values = ContentValues().apply {
            put("pkg", pkg)
            put("ts", ts)
        }
        writableDatabase.insert("swipes", null, values)
    }

    fun clear() {
        writableDatabase.delete("swipes", null, null)
    }

    fun between(start: Long, end: Long): List<Pair<String, Long>> {
        val result = ArrayList<Pair<String, Long>>()
        readableDatabase.query(
            "swipes", arrayOf("pkg", "ts"), "ts >= ? AND ts < ?",
            arrayOf(start.toString(), end.toString()), null, null, "ts ASC"
        ).use { c ->
            while (c.moveToNext()) {
                result.add(c.getString(0) to c.getLong(1))
            }
        }
        return result
    }

    companion object {
        @Volatile
        private var instance: SwipeStore? = null

        fun get(context: Context): SwipeStore =
            instance ?: synchronized(this) {
                instance ?: SwipeStore(context.applicationContext).also { instance = it }
            }
    }
}

data class SwipeStats(
    val count: Int,
    val avgWatchMs: Long,
    val perApp: List<Pair<String, Int>>
)

fun dayStart(daysAgo: Int): Long {
    return Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

fun computeSwipeStats(context: Context, start: Long, end: Long): SwipeStats {
    val rows = SwipeStore.get(context).between(start, end)
    val gaps = ArrayList<Long>()

    rows.groupBy({ it.first }, { it.second }).values.forEach { times ->
        for (i in 1 until times.size) {
            val gap = times[i] - times[i - 1]
            if (gap in 1000..180000) gaps.add(gap)
        }
    }

    val perApp = rows.groupBy { it.first }
        .map { entry ->
            val name = if (entry.key == "com.instagram.android") "Instagram Reels" else "YouTube Shorts"
            name to entry.value.size
        }
        .sortedByDescending { it.second }

    return SwipeStats(
        count = rows.size,
        avgWatchMs = if (gaps.isEmpty()) 0L else gaps.sum() / gaps.size,
        perApp = perApp
    )
}

fun formatSeconds(ms: Long): String {
    val s = ms / 1000
    return if (s >= 60) "${s / 60}m ${s % 60}s" else "${s}s"
}