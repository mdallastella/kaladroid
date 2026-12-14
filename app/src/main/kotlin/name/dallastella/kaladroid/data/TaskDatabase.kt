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
)

/** The last successful sync. There is at most one row. */
@Entity
data class Sync(
    val at: Instant,
    /** The timezone of the kala profile, which decides what day it is. */
    val timezone: String,
    @PrimaryKey val id: Int = 0,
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

    @Query("DELETE FROM Task")
    suspend fun deleteTasks()

    @Query("DELETE FROM Sync")
    suspend fun deleteSync()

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

/** A cache of server data: bump [version] on schema changes, and the old content is dropped. */
@Database(entities = [Task::class, Sync::class], version = 1, exportSchema = false)
@ColumnTypeConverters(Converters::class)
abstract class TaskDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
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

    // Tags can't contain whitespace.
    @ColumnTypeConverter
    fun fromTags(value: List<String>): String = value.joinToString("\n")

    @ColumnTypeConverter
    fun toTags(value: String): List<String> = value.split("\n").filter { it.isNotEmpty() }
}
