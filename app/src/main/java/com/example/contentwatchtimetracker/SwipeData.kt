package com.example.contentwatchtimetracker

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

@Entity(tableName = "room_swipes")
data class SwipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pkg: String,
    val ts: Long
)

@Dao
interface SwipeDao {
    @Insert
    fun insert(swipe: SwipeEntity)

    @Query("SELECT * FROM room_swipes WHERE ts >= :start AND ts < :end ORDER BY ts ASC")
    fun between(start: Long, end: Long): List<SwipeEntity>

    @Query("DELETE FROM room_swipes")
    fun clearAll()
}

@Database(entities = [SwipeEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun swipeDao(): SwipeDao
}

class SwipeStore private constructor(context: Context) {

    private val dao = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "watchtime.db"
    ).build().swipeDao()

    private val scope = CoroutineScope(Dispatchers.IO)

    fun insert(pkg: String, ts: Long) {
        scope.launch { dao.insert(SwipeEntity(pkg = pkg, ts = ts)) }
    }

    fun between(start: Long, end: Long): List<Pair<String, Long>> =
        dao.between(start, end).map { it.pkg to it.ts }

    fun clear() {
        scope.launch { dao.clearAll() }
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