package name.dallastella.kaladroid.api

import java.io.IOException

/** A request that reached a server but didn't give a usable answer. Connection problems are other [IOException]s. */
sealed class ApiException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    /** The token is missing, wrong or revoked. */
    class Unauthorized(message: String) : ApiException(message)

    /** kala refused the request; [message] is meant for display. */
    class Rejected(val code: String, override val message: String) : ApiException(message)

    /** The server redirects elsewhere. Redirects aren't followed, so the token never reaches another host. */
    class Redirected(val location: String?) : ApiException("redirected to $location")

    /** The connection failed, and Android keeps the app off the local network the server is on. */
    class LocalNetworkBlocked(cause: Throwable) : ApiException("local network access denied", cause)

    /** The answer isn't kala's: probably a wrong URL or a proxy error page. */
    class NotKala(val status: Int, cause: Throwable? = null) : ApiException("unexpected answer, HTTP $status", cause)
}
