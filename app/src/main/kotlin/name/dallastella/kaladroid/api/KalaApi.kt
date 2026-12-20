package name.dallastella.kaladroid.api

import java.net.URLEncoder
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** kala's REST API, for one server and token. */
class KalaApi(serverUrl: String, token: String, localNetwork: LocalNetwork) {
    private val http = JsonHttp("$serverUrl/api/v1", token, localNetwork)

    suspend fun me(): UserDto = http.get("/me")

    /** The user's filter for open tasks. */
    suspend fun openFilter(): String = http.get<FilterDto>("/filters/open").query

    /** The tasks matching [filter], in the server's order. */
    suspend fun tasks(filter: String): List<TaskDto> = http.get("/tasks?q=" + URLEncoder.encode(filter, "UTF-8"))

    /** Dismisses the reminder of a task, or moves it to [snoozeUntil]. */
    suspend fun answerReminder(taskId: Long, snoozeUntil: Instant?): TaskDto =
        http.post("/reminders/$taskId/ack", snoozeUntil?.let { SnoozeDto(it.toString()) })

    /** Creates a task from a line in the quick-add syntax. */
    suspend fun addTask(quick: String): TaskDto = http.post("/tasks", QuickDto(quick))

    /** Reads a quick-add line without saving it. Fails exactly when [addTask] would. */
    suspend fun parse(quick: String): QuickParseDto = http.post("/tasks/parse", QuickDto(quick))

    suspend fun tags(): List<TagDto> = http.get("/tags")

    suspend fun namespaces(): List<NamespaceDto> = http.get("/namespaces")
}

@Serializable
data class UserDto(val email: String, val timezone: String)

@Serializable
data class FilterDto(val query: String)

@Serializable
private data class SnoozeDto(@SerialName("snooze_until") val snoozeUntil: String)

@Serializable
data class TaskDto(
    val id: Long,
    val title: String,
    val tags: List<String>,
    val priority: String? = null,
    @SerialName("priority_derived") val priorityDerived: Boolean = false,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("remind_at") val remindAt: String? = null,
    @SerialName("reminded_at") val remindedAt: String? = null,
    @SerialName("ended_at") val endedAt: String? = null,
    // Relations: absent from kala servers that predate subtasks.
    val parent: TaskRefDto? = null,
    @SerialName("blocked_by") val blockedBy: List<TaskRefDto> = emptyList(),
    val subtasks: SubtaskCountDto = SubtaskCountDto(),
)

@Serializable
data class TaskRefDto(val id: Long, val title: String, val ended: Boolean = false)

@Serializable
data class SubtaskCountDto(val open: Int = 0, val total: Int = 0)

@Serializable
private data class QuickDto(val quick: String)

@Serializable
data class QuickParseDto(
    val title: String,
    val tags: List<String>? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("remind_at") val remindAt: String? = null,
    val spent: PeriodDto? = null,
    @SerialName("parent_id") val parentId: Long? = null,
    val blocks: List<Long>? = null,
    @SerialName("blocked_by") val blockedBy: List<Long>? = null,
    /** Titles of the tasks named by id above, keyed by the id as a string. */
    val refs: Map<String, String>? = null,
)

@Serializable
data class PeriodDto(@SerialName("started_at") val startedAt: String, @SerialName("stopped_at") val stoppedAt: String)

@Serializable
data class TagDto(val name: String)

@Serializable
data class NamespaceDto(val name: String, val values: List<ValueDto>? = null) {
    @Serializable
    data class ValueDto(val value: String)
}
