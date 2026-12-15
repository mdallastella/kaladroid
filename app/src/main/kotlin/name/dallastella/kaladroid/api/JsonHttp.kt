package name.dallastella.kaladroid.api

import java.io.IOException
import java.net.HttpURLConnection
import java.net.HttpURLConnection.HTTP_MOVED_PERM
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

internal val json = Json {
    ignoreUnknownKeys = true
}

/** Exchanges JSON with kala and turns everything that can go wrong into an [IOException], see [ApiException]. */
internal class JsonHttp(
    private val baseUrl: String,
    private val token: String,
    private val localNetwork: LocalNetwork,
) {
    suspend inline fun <reified T> get(path: String): T = call("GET", path, null, serializer())

    /** Sends [body] as JSON, or an empty body if null. */
    suspend inline fun <reified B, reified T> post(path: String, body: B?): T =
        call("POST", path, body?.let { json.encodeToString(it) }.orEmpty(), serializer())

    suspend fun <T> call(method: String, path: String, sent: String?, answer: DeserializationStrategy<T>): T {
        val (status, body) = request(method, path, sent)
        return when (status) {
            in SUCCESS -> decode(status, body, answer)
            HTTP_UNAUTHORIZED -> throw ApiException.Unauthorized(error(status, body).message)
            else -> throw error(status, body).let { ApiException.Rejected(it.code, it.message) }
        }
    }

    private suspend fun request(method: String, path: String, sent: String?): Pair<Int, String> = try {
        withContext(Dispatchers.IO) { fetch(method, path, sent) }
    } catch (e: ApiException) {
        throw e
    } catch (e: IOException) {
        throw if (localNetwork.blocks(URL(baseUrl).host)) ApiException.LocalNetworkBlocked(e) else e
    }

    private fun fetch(method: String, path: String, sent: String?): Pair<Int, String> {
        val connection = URL("$baseUrl$path").openConnection() as HttpURLConnection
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

    private fun error(status: Int, body: String): ErrorDto = decode(status, body, ErrorBody.serializer()).error

    private fun <T> decode(status: Int, body: String, type: DeserializationStrategy<T>): T = try {
        json.decodeFromString(type, body)
    } catch (e: SerializationException) {
        throw ApiException.NotKala(status, e)
    }

    private companion object {
        const val TIMEOUT_MS = 15_000
        val SUCCESS = 200..299
        val REDIRECT = HTTP_MOVED_PERM..399
    }
}

@Serializable
private data class ErrorBody(val error: ErrorDto)

@Serializable
private data class ErrorDto(val code: String, val message: String)
