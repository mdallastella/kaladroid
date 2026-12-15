package name.dallastella.kaladroid.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import name.dallastella.kaladroid.api.ApiException
import name.dallastella.kaladroid.data.QuickPreview
import name.dallastella.kaladroid.data.TaskRepository
import name.dallastella.kaladroid.data.Vocabulary

class QuickAddViewModel(private val repository: TaskRepository) : ViewModel() {
    /** Kept when the sheet is closed, so that a half-written task isn't lost. */
    val text = TextFieldState()

    var open by mutableStateOf(false)
        private set

    var vocabulary by mutableStateOf(Vocabulary())
        private set

    var preview by mutableStateOf<QuickPreview?>(null)
        private set

    /** Why the text can't be added. */
    var error by mutableStateOf<IOException?>(null)
        private set

    var busy by mutableStateOf(false)
        private set

    /** The title of the task just added, until [clearAdded]. */
    var added by mutableStateOf<String?>(null)
        private set

    /** A line the server refused is refused again until it changes; after other errors trying again may help. */
    val canAdd get() = !busy && text.text.isNotBlank() && error !is ApiException.Rejected

    init {
        viewModelScope.launch {
            snapshotFlow { text.text.toString() }.collectLatest { line ->
                error = null
                if (line.isBlank()) {
                    preview = null
                } else {
                    delay(TYPING_PAUSE_MS)
                    showPreview(line)
                }
            }
        }
    }

    fun show() {
        open = true
        viewModelScope.launch {
            try {
                vocabulary = repository.vocabulary()
            } catch (_: IOException) {
                // Suggestions are optional: keep the ones from last time, if any.
            }
        }
    }

    fun hide() {
        open = false
    }

    fun clearAdded() {
        added = null
    }

    /** Forgets everything about the account. */
    fun reset() {
        text.clearText()
        vocabulary = Vocabulary()
    }

    /** Replaces the rest of [token], up to the next space, by [value]. */
    fun complete(token: Token, value: String) = text.edit {
        val end = (token.start until length).firstOrNull { charAt(it).isWhitespace() } ?: length
        val atEnd = end == length
        replace(token.start, end, if (atEnd) "$value " else value)
        placeCursorBeforeCharAt(token.start + value.length + 1)
    }

    fun add(onAdded: () -> Unit) {
        if (!canAdd) return
        busy = true
        viewModelScope.launch {
            try {
                added = repository.addTask(text.text.toString())
                text.clearText()
                open = false
                onAdded()
            } catch (e: IOException) {
                error = e
            } finally {
                busy = false
            }
        }
    }

    private suspend fun showPreview(line: String) {
        preview = try {
            repository.preview(line)
        } catch (e: ApiException.Rejected) {
            error = e
            null
        } catch (_: IOException) {
            // Adding the task will tell.
            null
        }
    }

    private companion object {
        const val TYPING_PAUSE_MS = 200L
    }
}
