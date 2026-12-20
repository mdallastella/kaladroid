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
import name.dallastella.kaladroid.api.QuickParseDto
import name.dallastella.kaladroid.api.TaskDto

/** The open tasks: read from the cache, refreshed from the server. */
class TaskRepository(
    private val connections: ConnectionStore,
    private val dao: TaskDao,
    private val localNetwork: LocalNetwork,
    private val now: () -> Instant = Instant::now,
    /** Runs after every attempt to bring the cached tasks up to date. */
    private val onUpdate: suspend () -> Unit,
) {
    /** Guards the cache and the connection together, so one account's tasks never end up under another. */
    private val writes = Mutex()

    /** Counts the changes made from here; guarded by [writes]. */
    private var changes = 0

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
    suspend fun signOut() {
        writes.withLock {
            connections.signOut()
            dao.clear()
        }
        onUpdate()
    }

    /** Replaces the cache with the server's open tasks. Throws an [java.io.IOException] and keeps it on failure. */
    suspend fun refresh() {
        val connection = connections.connection.value ?: return
        try {
            do {
                val done = refresh(connection)
            } while (!done)
        } finally {
            onUpdate()
        }
    }

    /** Returns false if the answer was overtaken by a change made from here, and has to be fetched again. */
    private suspend fun refresh(connection: Connection): Boolean {
        val changesBefore = writes.withLock { changes }
        val api = connection.api()
        val timezone = api.me().timezone
        val tasks = api.tasks(api.openFilter())
        val converted = parsing { tasks.mapIndexed { position, task -> task.toTask(position) } }
        return writes.withLock {
            when {
                // The user signed out, or in elsewhere, in the meantime.
                connections.connection.value != connection -> true

                changes != changesBefore -> false

                else -> {
                    dao.replace(converted, Sync(now(), timezone))
                    true
                }
            }
        }
    }

    /** Dismisses the reminder of a task, or moves it to [snoozeUntil], on the server and then in the cache. */
    suspend fun answerReminder(taskId: Long, snoozeUntil: Instant?) {
        val connection = connections.connection.value ?: return
        val answer = connection.api().answerReminder(taskId, snoozeUntil)
        val task = parsing { answer.toTask(position = 0) }
        writes.withLock {
            if (connections.connection.value != connection) return
            changes++
            dao.setReminder(taskId, task.remindAt, task.remindedAt)
        }
        onUpdate()
    }

    /** Creates a task from a quick-add line and returns its title. */
    suspend fun addTask(quick: String): String {
        val connection = signedIn()
        val answer = connection.api().addTask(quick)
        // First in the list until the next refresh puts it in the server's order.
        val task = parsing { answer.toTask(position = -1) }
        writes.withLock {
            if (connections.connection.value == connection) {
                changes++
                if (answer.endedAt == null) dao.put(task)
            }
        }
        onUpdate()
        return task.title
    }

    /** How the server reads a quick-add line. Throws [ApiException.Rejected] if it can't be added. */
    suspend fun preview(quick: String): QuickPreview {
        val answer = signedIn().api().parse(quick)
        return parsing {
            QuickPreview(
                title = answer.title,
                tags = answer.tags.orEmpty(),
                dueDate = answer.dueDate?.let(LocalDate::parse),
                remindAt = answer.remindAt?.let(::parseInstant),
                spent = answer.spent?.let { parseInstant(it.startedAt)..parseInstant(it.stoppedAt) },
                parent = answer.parentId?.let { answer.ref(it) },
                blocks = answer.blocks.orEmpty().map { answer.ref(it) },
                blockedBy = answer.blockedBy.orEmpty().map { answer.ref(it) },
            )
        }
    }

    suspend fun vocabulary(): Vocabulary {
        val api = signedIn().api()
        return Vocabulary(
            tags = api.tags().map { it.name },
            namespaces = api.namespaces().associate { space -> space.name to space.values.orEmpty().map { it.value } },
        )
    }

    private fun signedIn(): Connection = connections.connection.value ?: throw ApiException.Unauthorized("signed out")

    private fun Connection.api() = KalaApi(serverUrl, token, localNetwork)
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
    parentTitle = parent?.title,
    // The cache stores lists of strings one per line.
    blockers = blockedBy.filter { !it.ended }.map { it.title.replace('\n', ' ') },
    openSubtasks = subtasks.open,
    subtasks = subtasks.total,
)

/** The server names every task it refers to; an id without a title would be a server bug, so show the id alone. */
private fun QuickParseDto.ref(id: Long) = TaskRef(id, refs?.get(id.toString()) ?: "#$id")

private fun parseInstant(text: String): Instant = OffsetDateTime.parse(text).toInstant()

private const val HTTP_OK = 200

/** Runs [convert], blaming the server for dates that can't be read. */
private inline fun <T> parsing(convert: () -> T): T = try {
    convert()
} catch (e: DateTimeException) {
    throw ApiException.NotKala(HTTP_OK, e)
}
