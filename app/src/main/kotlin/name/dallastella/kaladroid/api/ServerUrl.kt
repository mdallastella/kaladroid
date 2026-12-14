package name.dallastella.kaladroid.api

import java.net.URI
import java.net.URISyntaxException

sealed interface ServerUrl {
    /** [url] has a scheme and no trailing slash. */
    data class Valid(val url: String) : ServerUrl

    data object Invalid : ServerUrl

    /** Plain HTTP, which would send the token unencrypted. */
    data object Insecure : ServerUrl
}

/** Cleans up a typed server address; https is assumed when the scheme is missing. */
fun parseServerUrl(input: String, allowHttp: Boolean): ServerUrl {
    val text = input.trim()
    val uri = try {
        URI(if ("://" in text) text else "https://$text")
    } catch (_: URISyntaxException) {
        return ServerUrl.Invalid
    }
    val scheme = uri.scheme.lowercase()
    val plainAddress = uri.host != null && uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null
    return when {
        !plainAddress || scheme !in setOf("http", "https") -> ServerUrl.Invalid
        scheme == "http" && !allowHttp -> ServerUrl.Insecure
        else -> ServerUrl.Valid("$scheme://${uri.rawAuthority}${uri.rawPath.trimEnd('/')}")
    }
}
