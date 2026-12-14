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
    private val store = FakeStore()
    private val dao = FakeDao()
    private val repository = TaskRepository(store, dao, localNetwork = { localNetworkBlocked }, now = { now })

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

        override suspend fun deleteTasks() {
            tasks.value = emptyList()
        }

        override suspend fun deleteSync() {
            sync.value = null
        }
    }

    private companion object {
        const val TASKS = """[
            {"id":7,"title":"Call Bob","notes":"","tags":["client:acme","status:open"],"due_date":"2026-12-14",
             "remind_at":"2026-12-15T09:00:00+01:00","reminded_at":null,"ended_at":null,
             "priority":"high","priority_derived":true},
            {"id":3,"title":"Later","notes":"","tags":[],"due_date":null,"remind_at":null,"reminded_at":null}
        ]"""
    }
}
