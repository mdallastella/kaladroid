package name.dallastella.kaladroid.data

import java.io.IOException
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import name.dallastella.kaladroid.FakeServer
import name.dallastella.kaladroid.FakeServer.Response
import name.dallastella.kaladroid.api.ApiException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRepositoryTest {
    private val now = Instant.parse("2026-12-14T12:00:00Z")
    private val responses = mutableMapOf(
        "/api/v1/me" to Response(200, """{"id":1,"email":"me@example.com","timezone":"Europe/Rome"}"""),
        "/api/v1/filters/open" to Response(200, """{"query":"-status:closed,cancelled"}"""),
        "/api/v1/tasks" to Response(200, TASKS),
    )
    private var beforeResponse: (path: String) -> Unit = {}
    private val server = FakeServer { path ->
        beforeResponse(path)
        responses[path.substringBefore('?')] ?: Response(404, """{"error":{"code":"not_found","message":"nope"}}""")
    }
    private val connection = Connection(server.url, "kala_pat_test")
    private var localNetworkBlocked = false
    private var updates = 0
    private val store = FakeStore()
    private val dao = FakeDao()
    private val repository =
        TaskRepository(store, dao, localNetwork = { localNetworkBlocked }, now = { now }, onUpdate = { updates++ })

    @After
    fun tearDown() = server.close()

    private fun refresh() = runBlocking { repository.refresh() }

    private inline fun <reified T : Throwable> refreshFailsWith(): T = assertThrows(T::class.java) { refresh() }

    @Test
    fun `signing in checks the token and saves the connection`() {
        runBlocking { repository.signIn(connection) }

        assertEquals(connection, store.connection.value)
        assertTrue("Authorization: Bearer kala_pat_test" in server.requests.single())
    }

    @Test
    fun `a refused token is not saved`() {
        responses["/api/v1/me"] = Response(401, """{"error":{"code":"unauthorized","message":"invalid token"}}""")

        assertThrows(ApiException.Unauthorized::class.java) { runBlocking { repository.signIn(connection) } }
        assertNull(store.connection.value)
    }

    @Test
    fun `refreshing caches the server's open tasks in its order`() {
        store.save(connection)
        refresh()

        val query = server.requests.last().first().split(" ")[1].substringAfter("?q=")
        assertEquals("-status:closed,cancelled", URLDecoder.decode(query, "UTF-8"))
        assertEquals(Sync(now, "Europe/Rome"), dao.sync.value)
        assertEquals(listOf(7L, 3L), dao.tasks.value.map { it.id })
        assertEquals(
            Task(
                id = 7,
                position = 0,
                title = "Call Bob",
                tags = listOf("client:acme", "status:open"),
                priority = "high",
                priorityDerived = true,
                dueDate = LocalDate.parse("2026-12-14"),
                remindAt = Instant.parse("2026-12-15T08:00:00Z"),
                remindedAt = null,
            ),
            dao.tasks.value.first(),
        )
    }

    @Test
    fun `refreshing caches subtasks and open blockers`() {
        store.save(connection)
        responses["/api/v1/tasks"] = Response(
            200,
            """[{"id":7,"title":"Call Bob","tags":[],"parent_id":3,"parent":{"id":3,"title":"Acme","ended":false},
                 "blocked_by":[{"id":4,"title":"Done","ended":true},{"id":5,"title":"Get\nnumbers","ended":false}],
                 "blocked":true,"subtasks":{"open":0,"total":0}},
                {"id":3,"title":"Acme","tags":[],"parent_id":null,"blocked_by":[],"subtasks":{"open":1,"total":3}}]""",
        )
        refresh()

        val (subtask, parent) = dao.tasks.value
        assertEquals("Acme", subtask.parentTitle)
        assertEquals(listOf("Get numbers"), subtask.blockers)
        assertEquals(1 to 3, parent.openSubtasks to parent.subtasks)
        assertNull(parent.parentTitle)
    }

    @Test
    fun `a failed refresh keeps the cache`() {
        store.save(connection)
        refresh()
        val cached = dao.tasks.value

        responses["/api/v1/tasks"] =
            Response(500, """{"error":{"code":"internal","message":"internal server error"}}""")
        assertEquals("internal server error", refreshFailsWith<ApiException.Rejected>().message)
        responses["/api/v1/tasks"] = Response(200, TASKS.replace("2026-12-14", "soon"))
        refreshFailsWith<ApiException.NotKala>()
        server.close()
        refreshFailsWith<IOException>()

        assertEquals(cached, dao.tasks.value)
    }

    @Test
    fun `a missing local network permission is only blamed for failed connections`() {
        store.save(connection)
        localNetworkBlocked = true
        refresh()
        server.close()
        refreshFailsWith<ApiException.LocalNetworkBlocked>()
    }

    @Test
    fun `other answers are not taken for kala's`() {
        store.save(connection)
        responses["/api/v1/me"] = Response(200, "<html>Welcome</html>")
        refreshFailsWith<ApiException.NotKala>()
        responses["/api/v1/me"] = Response(502, "<html>Bad gateway</html>")
        assertEquals(502, refreshFailsWith<ApiException.NotKala>().status)
    }

    @Test
    fun `redirects are reported, not followed`() {
        store.save(connection)
        responses["/api/v1/me"] = Response(302, "", listOf("Location: ${server.url}/elsewhere"))

        assertEquals("${server.url}/elsewhere", refreshFailsWith<ApiException.Redirected>().location)
        assertEquals(1, server.requests.size)
    }

    @Test
    fun `tasks that arrive after signing out are dropped`() {
        store.save(connection)
        beforeResponse = { path -> if (path.startsWith("/api/v1/tasks")) runBlocking { repository.signOut() } }
        refresh()

        assertTrue(dao.tasks.value.isEmpty())
        assertNull(dao.sync.value)
    }

    @Test
    fun `answering a reminder updates the server, then the cache`() {
        store.save(connection)
        refresh()

        responses["/api/v1/reminders/7/ack"] = answered("2026-12-15T10:00:00Z", "null")
        val until = Instant.parse("2026-12-15T10:00:00Z")
        runBlocking { repository.answerReminder(7, until) }
        assertEquals("""{"snooze_until":"2026-12-15T10:00:00Z"}""", server.bodies.last())
        assertEquals(until, dao.tasks.value.first().remindAt)

        responses["/api/v1/reminders/7/ack"] = answered("2026-12-15T10:00:00Z", "\"2026-12-14T12:00:00Z\"")
        runBlocking { repository.answerReminder(7, null) }
        assertEquals("", server.bodies.last())
        assertEquals(now, dao.tasks.value.first().remindedAt)
    }

    @Test
    fun `an answer that fails changes nothing`() {
        store.save(connection)
        refresh()
        val cached = dao.tasks.value

        assertThrows(ApiException.Rejected::class.java) { runBlocking { repository.answerReminder(7, null) } }
        assertEquals(cached, dao.tasks.value)
    }

    @Test
    fun `a refresh overtaken by an answer fetches again`() {
        store.save(connection)
        var fetches = 0
        // The server read the tasks for the first fetch just before the reminder was dismissed.
        beforeResponse = { path -> if (path.startsWith("/api/v1/tasks") && ++fetches == 1) dismissElsewhere() }
        refresh()

        assertEquals(2, fetches)
    }

    /** Answers a reminder through another server, as the fake one is busy. */
    private fun dismissElsewhere() = FakeServer { answered("2026-12-15T08:00:00Z", "\"2026-12-14T12:00:00Z\"") }.use {
        val elsewhere = Connection(it.url, "kala_pat_test")
        store.save(elsewhere)
        runBlocking { repository.answerReminder(7, null) }
        store.save(connection)
    }

    @Test
    fun `reminders are updated even when a refresh fails`() {
        store.save(connection)
        server.close()
        refreshFailsWith<IOException>()
        assertEquals(1, updates)
    }

    @Test
    fun `an added task is cached without waiting for a refresh`() {
        store.save(connection)
        responses["/api/v1/tasks"] = Response(201, """{"id":9,"title":"Buy milk","tags":["status:open"]}""")

        assertEquals("Buy milk", runBlocking { repository.addTask("Buy \"milk\" #x") })
        assertEquals("""{"quick":"Buy \"milk\" #x"}""", server.bodies.single())
        assertEquals(listOf(9L), dao.tasks.value.map { it.id })
        assertEquals(1, updates)
    }

    @Test
    fun `a task added as ended is not listed`() {
        store.save(connection)
        responses["/api/v1/tasks"] =
            Response(201, """{"id":9,"title":"Done","tags":["status:closed"],"ended_at":"2026-12-14T12:00:00Z"}""")

        runBlocking { repository.addTask("Done #status:closed") }
        assertTrue(dao.tasks.value.isEmpty())
    }

    @Test
    fun `a preview shows what the server read`() {
        store.save(connection)
        val spent = """{"started_at":"2026-12-14T10:00:00Z","stopped_at":"2026-12-14T10:45:00Z"}"""
        responses["/api/v1/tasks/parse"] =
            Response(200, """{"title":"Call Bob","tags":null,"due_date":"2026-12-18","spent":$spent}""")

        val start = Instant.parse("2026-12-14T10:00:00Z")
        val expected = QuickPreview(
            title = "Call Bob",
            tags = emptyList(),
            dueDate = LocalDate.parse("2026-12-18"),
            remindAt = null,
            spent = start..start.plusSeconds(2700),
        )
        assertEquals(expected, runBlocking { repository.preview("Call Bob due:fri spent:45m") })
    }

    @Test
    fun `a preview names the related tasks`() {
        store.save(connection)
        responses["/api/v1/tasks/parse"] = Response(
            200,
            """{"title":"Call Bob","parent_id":3,"blocks":[4,5],"blocked_by":[6],
                "refs":{"3":"Acme","4":"Invoice","5":"Report","6":"Numbers"}}""",
        )

        val preview = runBlocking { repository.preview("Call Bob parent:3 blocks:4,5 blockedby:6") }
        assertEquals(TaskRef(3, "Acme"), preview.parent)
        assertEquals(listOf(TaskRef(4, "Invoice"), TaskRef(5, "Report")), preview.blocks)
        assertEquals(listOf(TaskRef(6, "Numbers")), preview.blockedBy)
    }

    private class FakeStore : ConnectionStore {
        override val connection = MutableStateFlow<Connection?>(null)
        override val lastServerUrl = ""

        override fun save(connection: Connection) {
            this.connection.value = connection
        }

        override fun signOut() {
            connection.value = null
        }
    }

    private class FakeDao : TaskDao {
        val tasks = MutableStateFlow(emptyList<Task>())
        val sync = MutableStateFlow<Sync?>(null)

        override fun tasks() = tasks

        override fun sync() = sync

        override suspend fun insert(tasks: List<Task>) {
            this.tasks.value += tasks
        }

        override suspend fun insert(sync: Sync) {
            this.sync.value = sync
        }

        override suspend fun put(task: Task) {
            tasks.value = tasks.value.filter { it.id != task.id } + task
        }

        override suspend fun setReminder(id: Long, remindAt: Instant?, remindedAt: Instant?) {
            tasks.value = tasks.value.map {
                if (it.id == id) it.copy(remindAt = remindAt, remindedAt = remindedAt) else it
            }
        }

        override suspend fun deleteTasks() {
            tasks.value = emptyList()
        }

        override suspend fun deleteSync() {
            sync.value = null
        }
    }

    private companion object {
        /** The answer to snoozing or dismissing the reminder of the first task. */
        fun answered(remindAt: String, remindedAt: String) = Response(
            200,
            """{"id":7,"title":"Call Bob","tags":[],"remind_at":"$remindAt","reminded_at":$remindedAt}""",
        )

        const val TASKS = """[
            {"id":7,"title":"Call Bob","notes":"","tags":["client:acme","status:open"],"due_date":"2026-12-14",
             "remind_at":"2026-12-15T09:00:00+01:00","reminded_at":null,"ended_at":null,
             "priority":"high","priority_derived":true},
            {"id":3,"title":"Later","notes":"","tags":[],"due_date":null,"remind_at":null,"reminded_at":null}
        ]"""
    }
}
