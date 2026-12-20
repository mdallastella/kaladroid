package name.dallastella.kaladroid.data

import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.Upsert
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** An open task as last seen on the server. */
@Entity
data class Task(
    @PrimaryKey val id: Long,
    /** Place in the server's order. */
    val position: Int,
    val title: String,
    val tags: List<String>,
    val priority: String?,
    /** [priority] follows from the due date instead of a tag. */
    val priorityDerived: Boolean,
    val dueDate: LocalDate?,
    val remindAt: Instant?,
    /** When the reminder was acknowledged. */
    val remindedAt: Instant?,
    /** The title of a subtask's parent, unless the parent is in the trash. */
    val parentTitle: String? = null,
    /** Titles of the tasks blocking this one that haven't ended. */
    val blockers: List<String> = emptyList(),
    val openSubtasks: Int = 0,
    val subtasks: Int = 0,
)

/** The last successful sync. There is at most one row. */
@Entity
data class Sync(
    val at: Instant,
    /** The timezone of the kala profile, which decides what day it is. */
    val timezone: String,
    @PrimaryKey val id: Int = 0,
)

/** A reminder that has been shown on this device. */
@Entity
data class ShownReminder(
    @PrimaryKey val taskId: Long,
    /** The time the reminder was set for, which tells it from a later one of the same task. */
    val remindAt: Instant,
    val at: Instant,
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM Task ORDER BY position")
    fun tasks(): Flow<List<Task>>

    @Query("SELECT * FROM Sync")
    fun sync(): Flow<Sync?>

    @Insert
    suspend fun insert(tasks: List<Task>)

    @Insert
    suspend fun insert(sync: Sync)

    @Upsert
    suspend fun put(task: Task)

    @Query("DELETE FROM Task")
    suspend fun deleteTasks()

    @Query("DELETE FROM Sync")
    suspend fun deleteSync()

    @Query("UPDATE Task SET remindAt = :remindAt, remindedAt = :remindedAt WHERE id = :id")
    suspend fun setReminder(id: Long, remindAt: Instant?, remindedAt: Instant?)

    @Transaction
    suspend fun clear() {
        deleteTasks()
        deleteSync()
    }

    @Transaction
    suspend fun replace(tasks: List<Task>, sync: Sync) {
        clear()
        insert(tasks)
        insert(sync)
    }
}

@Dao
interface ReminderDao {
    /** The tasks with an unanswered reminder, due or not. */
    @Query("SELECT * FROM Task WHERE remindAt IS NOT NULL AND remindedAt IS NULL ORDER BY remindAt")
    suspend fun pending(): List<Task>

    @Query("SELECT * FROM ShownReminder")
    suspend fun shown(): List<ShownReminder>

    @Insert
    suspend fun insert(shown: List<ShownReminder>)

    @Query("DELETE FROM ShownReminder")
    suspend fun deleteShown()

    @Transaction
    suspend fun replaceShown(shown: List<ShownReminder>) {
        deleteShown()
        insert(shown)
    }
}

/** A cache of server data: bump [version] on schema changes, and the old content is dropped. */
@Database(entities = [Task::class, Sync::class, ShownReminder::class], version = 3, exportSchema = false)
@ColumnTypeConverters(Converters::class)
abstract class TaskDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    abstract fun reminderDao(): ReminderDao
}

class Converters {
    @ColumnTypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @ColumnTypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @ColumnTypeConverter
    fun fromDate(value: LocalDate?): String? = value?.toString()

    @ColumnTypeConverter
    fun toDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    // Tags can't contain whitespace, and line breaks in blocker titles are replaced when caching.
    @ColumnTypeConverter
    fun fromTags(value: List<String>): String = value.joinToString("\n")

    @ColumnTypeConverter
    fun toTags(value: String): List<String> = value.split("\n").filter { it.isNotEmpty() }
}
