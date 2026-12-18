package com.sleeptrack.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.Locale

@Entity(tableName = "sleep")
data class SleepEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long, // LocalDate.toEpochDay()
    val hours: Float,
    val quality: Int // 1..5
)

@Dao
interface SleepDao {
    @Query("SELECT * FROM sleep ORDER BY date DESC, id DESC")
    fun all(): Flow<List<SleepEntry>>

    @Query("SELECT * FROM sleep ORDER BY date DESC, id DESC")
    suspend fun allOnce(): List<SleepEntry>

    @Insert
    suspend fun insert(entry: SleepEntry)

    @Delete
    suspend fun delete(entry: SleepEntry)
}

@Database(entities = [SleepEntry::class], version = 1, exportSchema = false)
abstract class SleepDb : RoomDatabase() {
    abstract fun dao(): SleepDao

    companion object {
        @Volatile private var instance: SleepDb? = null

        fun get(context: Context): SleepDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, SleepDb::class.java, "sleep.db"
            ).build().also { instance = it }
        }
    }
}

data class WeekStats(val avgHours: Float?, val avgQuality: Float?, val nights: Int)

/** Media delle registrazioni degli ultimi 7 giorni (oggi incluso). */
fun weekStats(list: List<SleepEntry>, today: Long = LocalDate.now().toEpochDay()): WeekStats {
    val week = list.filter { it.date in (today - 6)..today }
    if (week.isEmpty()) return WeekStats(null, null, 0)
    return WeekStats(
        week.map { it.hours }.average().toFloat(),
        week.map { it.quality }.average().toFloat(),
        week.size
    )
}

fun Float.fmt1(): String = String.format(Locale.getDefault(), "%.1f", this)
