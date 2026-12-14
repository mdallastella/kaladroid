package name.dallastella.kaladroid.api

import java.io.IOException
import java.net.HttpURLConnection
import java.net.HttpURLConnection.HTTP_MOVED_PERM
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** kala's REST API, for one server and token. */
class KalaApi(private val serverUrl: String, private val token: String, private val localNetwork: LocalNetwork) {
    suspend fun me(): UserDto = get("/me")

    /** The user's filter for open tasks. */
    suspend fun openFilter(): String = get<FilterDto>("/filters/open").query

    /** The tasks matching [filter], in the server's order. */
    suspend fun tasks(filter: String): List<TaskDto> = get("/tasks?q=" + URLEncoder.encode(filter, "UTF-8"))

    /** Dismisses the reminder of a task, or moves it to [snoozeUntil]. */
    suspend fun answerReminder(taskId: Long, snoozeUntil: Instant?): TaskDto {
        val body = snoozeUntil?.let { json.encodeToString(SnoozeDto(it.toString())) }.orEmpty()
        return call("POST", "/reminders/$taskId/ack", body)
    }

    private suspend inline fun <reified T> get(path: String): T = call("GET", path, null)

    private suspend inline fun <reified T> call(method: String, path: String, sent: String?): T {
        val (status, body) = request(method, path, sent)
        return when (status) {
            in SUCCESS -> decode(status, body)
            HTTP_UNAUTHORIZED -> throw ApiException.Unauthorized(error(status, body).message)
            else -> throw error(status, body).let { ApiException.Rejected(it.code, it.message) }
        }
    }

    private suspend fun request(method: String, path: String, sent: String?): Pair<Int, String> = try {
        withContext(Dispatchers.IO) { fetch(method, path, sent) }
    } catch (e: ApiException) {
        throw e
    } catch (e: IOException) {
        throw if (localNetwork.blocks(URL(serverUrl).host)) ApiException.LocalNetworkBlocked(e) else e
    }

    private fun fetch(method: String, path: String, sent: String?): Pair<Int, String> {
        val connection = URL("$serverUrl/api/v1$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            if (sent != null) {
                val bytes = sent.toByteArray()
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            if (status in REDIRECT) throw ApiException.Redirected(connection.getHeaderField("Location"))
            val stream = if (status in SUCCESS) connection.inputStream else connection.errorStream
            return status to stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            connection.disconnect()
        }
    }

    private fun error(status: Int, body: String): ErrorDto = decode<ErrorBody>(status, body).error

    private inline fun <reified T> decode(status: Int, body: String): T = try {
        json.decodeFromString(body)
    } catch (e: SerializationException) {
        throw ApiException.NotKala(status, e)
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        val SUCCESS = 200..299
        val REDIRECT = HTTP_MOVED_PERM..399

        val json = Json {
            ignoreUnknownKeys = true
        }
    }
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
)

@Serializable
private data class ErrorBody(val error: ErrorDto)

@Serializable
private data class ErrorDto(val code: String, val message: String)
