package name.dallastella.kaladroid.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Connection(val serverUrl: String, val token: String) {
    // Keeps the token out of logs.
    override fun toString() = "Connection($serverUrl)"
}

/** The server the app is signed in to. */
interface ConnectionStore {
    /** Null when signed out. */
    val connection: StateFlow<Connection?>

    /** The server last signed in to, kept after signing out. */
    val lastServerUrl: String

    fun save(connection: Connection)

    fun signOut()
}

/** Keeps the connection in app-private preferences, which backups exclude (see the manifest). */
class PreferencesConnectionStore(private val preferences: SharedPreferences) : ConnectionStore {
    override val connection = MutableStateFlow(load())

    override val lastServerUrl get() = preferences.getString(SERVER_URL, null).orEmpty()

    override fun save(connection: Connection) {
        preferences.edit {
            putString(SERVER_URL, connection.serverUrl)
            putString(TOKEN, connection.token)
        }
        this.connection.value = connection
    }

    override fun signOut() {
        preferences.edit { remove(TOKEN) }
        connection.value = null
    }

    private fun load(): Connection? {
        val token = preferences.getString(TOKEN, null) ?: return null
        return Connection(lastServerUrl, token)
    }

    private companion object {
        const val SERVER_URL = "server_url"
        const val TOKEN = "token"
    }
}
