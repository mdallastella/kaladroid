package name.dallastella.kaladroid

import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** A one-connection-at-a-time HTTP server on localhost, so that tests need no server library. */
class FakeServer(private val respond: (path: String) -> Response) : Closeable {
    data class Response(val status: Int, val body: String, val headers: List<String> = emptyList())

    /** The head of each request received: request line and headers. */
    val requests = CopyOnWriteArrayList<List<String>>()

    /** The body of each request received. */
    val bodies = CopyOnWriteArrayList<String>()

    private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    val url = "http://127.0.0.1:${socket.localPort}"

    init {
        thread(isDaemon = true) {
            try {
                while (true) serve()
            } catch (_: SocketException) {
                // closed
            }
        }
    }

    private fun serve() = socket.accept().use { client ->
        val input = client.getInputStream().bufferedReader()
        val head = generateSequence { input.readLine().ifEmpty { null } }.toList()
        val length = head.firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }?.substringAfter(':')
        val body = CharArray(length?.trim()?.toInt() ?: 0).also { input.read(it) }
        requests += head
        bodies += String(body)
        val (status, answer, headers) = respond(head.first().split(" ")[1])
        val bytes = answer.toByteArray()
        val lines = listOf("HTTP/1.1 $status x", "Content-Length: ${bytes.size}", "Connection: close") + headers
        client.getOutputStream().write(lines.joinToString("\r\n", postfix = "\r\n\r\n").toByteArray() + bytes)
    }

    override fun close() = socket.close()
}
