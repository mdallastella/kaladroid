package name.dallastella.kaladroid

import android.app.Application
import android.content.Context
import androidx.room3.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import name.dallastella.kaladroid.api.AndroidLocalNetwork
import name.dallastella.kaladroid.api.LocalNetwork
import name.dallastella.kaladroid.data.ConnectionStore
import name.dallastella.kaladroid.data.PreferencesConnectionStore
import name.dallastella.kaladroid.data.TaskDatabase
import name.dallastella.kaladroid.data.TaskRepository
import name.dallastella.kaladroid.reminders.Reminders
import name.dallastella.kaladroid.reminders.SyncWorker

/** Holds the objects shared by the whole process. */
class KaladroidApp : Application() {
    /** For work that outlives a screen. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val connections: ConnectionStore by lazy {
        PreferencesConnectionStore(getSharedPreferences("connection", Context.MODE_PRIVATE))
    }

    val localNetwork: LocalNetwork by lazy { AndroidLocalNetwork(this) }

    val repository: TaskRepository by lazy {
        TaskRepository(connections, database.taskDao(), localNetwork, onUpdate = { reminders.update() })
    }

    val reminders: Reminders by lazy { Reminders(this, database.taskDao(), database.reminderDao()) }

    private val database by lazy {
        Room.databaseBuilder(this, TaskDatabase::class.java, "tasks.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            connections.connection.collect { connection ->
                if (connection != null) SyncWorker.start(this@KaladroidApp) else SyncWorker.stop(this@KaladroidApp)
            }
        }
    }
}
