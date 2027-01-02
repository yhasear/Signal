package com.yasir.signal.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val shortLabel: String,
    val progress: Float,
    val isCompleted: Boolean
)

@Entity(tableName = "agenda_tasks")
data class AgendaTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val isCompleted: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "time_blocks")
data class TimeBlockEntity(
    @PrimaryKey val id: String,
    val startTime: String,
    val title: String,
    val duration: String,
    val category: String
)

@Entity(tableName = "feed_sources")
data class FeedSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,       // "YOUTUBE", "X", "RSS"
    val identifier: String, // Channel ID / @handle, X handle, or RSS URL
    val category: String,   // SignalCategory.name
    val isEnabled: Boolean = true,
    val lastSyncStatus: String = "" // "", "OK", or "Failed to update (HTTP 403)"
)

@Entity(tableName = "feed_entries")
data class FeedEntryEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val sourceName: String,
    val category: String,
    val headline: String,
    val preview: String,
    val url: String,
    val thumbnailUrl: String?,
    val publishedAt: Long   // 0L = undated (sorts last)
)

@Dao
interface SignalDao {
    // Habits
    @Query("SELECT * FROM habits")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT COUNT(*) FROM habits")
    suspend fun habitCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(habits: List<HabitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity)

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Query("UPDATE habits SET isCompleted = 0, progress = 0.0")
    suspend fun resetAllHabits()

    // Agenda Tasks
    @Query("SELECT * FROM agenda_tasks ORDER BY createdAt ASC")
    fun observeTasks(): Flow<List<AgendaTaskEntity>>

    @Query("SELECT COUNT(*) FROM agenda_tasks")
    suspend fun taskCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<AgendaTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: AgendaTaskEntity)

    @Update
    suspend fun updateTask(task: AgendaTaskEntity)

    @Delete
    suspend fun deleteTask(task: AgendaTaskEntity)

    @Query("UPDATE agenda_tasks SET isCompleted = 0")
    suspend fun resetAllTasks()

    // Time Blocks
    @Query("SELECT * FROM time_blocks ORDER BY startTime ASC")
    fun observeTimeBlocks(): Flow<List<TimeBlockEntity>>

    @Query("SELECT COUNT(*) FROM time_blocks")
    suspend fun timeBlockCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBlocks(blocks: List<TimeBlockEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimeBlock(block: TimeBlockEntity)

    @Update
    suspend fun updateTimeBlock(block: TimeBlockEntity)

    @Delete
    suspend fun deleteTimeBlock(block: TimeBlockEntity)

    // Feed Sources
    @Query("SELECT * FROM feed_sources ORDER BY name ASC")
    fun observeSources(): Flow<List<FeedSourceEntity>>

    @Query("SELECT * FROM feed_sources WHERE isEnabled = 1")
    suspend fun getEnabledSources(): List<FeedSourceEntity>

    @Query("SELECT COUNT(*) FROM feed_sources")
    suspend fun sourceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(sources: List<FeedSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: FeedSourceEntity)

    @Update
    suspend fun updateSource(source: FeedSourceEntity)

    @Delete
    suspend fun deleteSource(source: FeedSourceEntity)

    @Query("UPDATE feed_sources SET lastSyncStatus = :status WHERE id = :sourceId")
    suspend fun updateSourceSyncStatus(sourceId: String, status: String)

    // Feed Entries
    @Query("SELECT * FROM feed_entries ORDER BY publishedAt DESC LIMIT 80")
    fun observeEntries(): Flow<List<FeedEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<FeedEntryEntity>)

    @Query("DELETE FROM feed_entries WHERE sourceId = :sourceId")
    suspend fun deleteEntriesForSource(sourceId: String)
}

@Database(
    entities = [
        HabitEntity::class,
        AgendaTaskEntity::class,
        TimeBlockEntity::class,
        FeedSourceEntity::class,
        FeedEntryEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class SignalDatabase : RoomDatabase() {
    abstract fun signalDao(): SignalDao

    companion object {
        @Volatile
        private var INSTANCE: SignalDatabase? = null

        fun getInstance(context: Context): SignalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SignalDatabase::class.java,
                    "signal_command_center.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
