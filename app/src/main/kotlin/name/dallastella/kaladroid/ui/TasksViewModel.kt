package name.dallastella.kaladroid.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import name.dallastella.kaladroid.data.Sync
import name.dallastella.kaladroid.data.Task
import name.dallastella.kaladroid.data.TaskRepository

data class TasksState(
    val tasks: List<Task> = emptyList(),
    /** Null until the first successful sync. */
    val sync: Sync? = null,
    val refreshing: Boolean = false,
    /** Why the last refresh failed. */
    val error: IOException? = null,
)

class TasksViewModel(private val repository: TaskRepository) : ViewModel() {
    private data class Refresh(val running: Boolean = false, val error: IOException? = null)

    private val refresh = MutableStateFlow(Refresh())
    private var job: Job? = null

    val state: StateFlow<TasksState> = combine(repository.tasks, repository.sync, refresh) { tasks, sync, refresh ->
        TasksState(tasks, sync, refresh.running, refresh.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), TasksState())

    fun refresh() {
        if (job?.isActive == true) return
        refresh.value = refresh.value.copy(running = true)
        job = viewModelScope.launch {
            val error = try {
                repository.refresh()
                null
            } catch (e: IOException) {
                e
            }
            refresh.value = Refresh(error = error)
        }
    }

    fun signOut() {
        job?.cancel()
        viewModelScope.launch {
            repository.signOut()
            refresh.value = Refresh()
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
