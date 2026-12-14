package name.dallastella.kaladroid.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.launch
import name.dallastella.kaladroid.api.LocalNetwork
import name.dallastella.kaladroid.api.ServerUrl
import name.dallastella.kaladroid.api.parseServerUrl
import name.dallastella.kaladroid.data.Connection
import name.dallastella.kaladroid.data.TaskRepository

/** What is wrong with the sign-in form. */
sealed interface SignInError {
    data object InvalidUrl : SignInError

    data object InsecureUrl : SignInError

    data object InvalidToken : SignInError

    data class Failed(val cause: IOException) : SignInError
}

class SignInViewModel(
    private val repository: TaskRepository,
    private val localNetwork: LocalNetwork,
    initialServerUrl: String,
    private val allowHttp: Boolean,
) : ViewModel() {
    val serverUrl = TextFieldState(initialServerUrl)

    // Deliberately not saved with the instance state, which the system keeps outside the app.
    val token = TextFieldState()

    var error by mutableStateOf<SignInError?>(null)
        private set

    var busy by mutableStateOf(false)
        private set

    /** The server is on the local network, which the screen should ask permission for, then call [connect]. */
    var askLocalNetwork by mutableStateOf(false)
        private set

    fun signIn() {
        if (busy) return
        val connection = validate() ?: return
        busy = true
        viewModelScope.launch {
            if (localNetwork.blocks(URI(connection.serverUrl).host)) askLocalNetwork = true else connect()
        }
    }

    /** Signs in whatever the answer about the local network was: if it matters, the error says so. */
    fun connect() {
        askLocalNetwork = false
        val connection = validate()
        busy = connection != null
        if (connection == null) return
        viewModelScope.launch {
            try {
                repository.signIn(connection)
                serverUrl.setTextAndPlaceCursorAtEnd(connection.serverUrl)
                token.clearText()
            } catch (e: IOException) {
                error = SignInError.Failed(e)
            } finally {
                busy = false
            }
        }
    }

    /** The connection described by the form, or null after setting [error]. */
    private fun validate(): Connection? {
        val url = parseServerUrl(serverUrl.text.toString(), allowHttp)
        val token = token.text.trim().toString()
        error = when {
            url is ServerUrl.Invalid -> SignInError.InvalidUrl
            url is ServerUrl.Insecure -> SignInError.InsecureUrl
            !TOKEN.matches(token) -> SignInError.InvalidToken
            else -> null
        }
        return if (url is ServerUrl.Valid && error == null) Connection(url.url, token) else null
    }

    private companion object {
        val TOKEN = Regex("kala_pat_[A-Za-z0-9_-]+")
    }
}
