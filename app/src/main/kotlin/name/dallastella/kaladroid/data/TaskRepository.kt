package name.dallastella.kaladroid.data

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import name.dallastella.kaladroid.api.ApiException
import name.dallastella.kaladroid.api.KalaApi
import name.dallastella.kaladroid.api.LocalNetwork
import name.dallastella.kaladroid.api.TaskDto

/** The open tasks: read from the cache, refreshed from the server. */
class TaskRepository(
    private val connections: ConnectionStore,
    private val dao: TaskDao,
    private val localNetwork: LocalNetwork,
    private val now: () -> Instant = Instant::now,
) {
    /** Guards the cache and the connection together, so one account's tasks never end up under another. */
    private val writes = Mutex()

    val tasks: Flow<List<Task>> = dao.tasks()
    val sync: Flow<Sync?> = dao.sync()

    /** Checks [connection] with the server, then signs in. */
    suspend fun signIn(connection: Connection) {
        connection.api().me()
        writes.withLock {
            dao.clear()
            connections.save(connection)
        }
    }

    /** Forgets the token and the cached tasks. */
    suspend fun signOut() = writes.withLock {
        connections.signOut()
        dao.clear()
    }

    /** Replaces the cache with the server's open tasks. Throws an [java.io.IOException] and keeps it on failure. */
    suspend fun refresh() {
        val connection = connections.connection.value ?: return
        val api = connection.api()
        val timezone = api.me().timezone
        val tasks = toTasks(api.tasks(api.openFilter()))
        writes.withLock {
            // The user may have signed out, or in elsewhere, in the meantime.
            if (connections.connection.value == connection) dao.replace(tasks, Sync(now(), timezone))
        }
    }

    private fun Connection.api() = KalaApi(serverUrl, token, localNetwork)

    private fun toTasks(tasks: List<TaskDto>): List<Task> = try {
        tasks.mapIndexed { position, task -> task.toTask(position) }
    } catch (e: DateTimeException) {
        throw ApiException.NotKala(HTTP_OK, e)
    }

    private companion object {
        const val HTTP_OK = 200
    }
}

private fun TaskDto.toTask(position: Int) = Task(
    id = id,
    position = position,
    title = title,
    tags = tags,
    priority = priority,
    priorityDerived = priorityDerived,
    dueDate = dueDate?.let(LocalDate::parse),
    remindAt = remindAt?.let(::parseInstant),
    remindedAt = remindedAt?.let(::parseInstant),
)

private fun parseInstant(text: String): Instant = OffsetDateTime.parse(text).toInstant()
