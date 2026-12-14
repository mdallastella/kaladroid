package name.dallastella.kaladroid

import android.app.Application
import android.content.Context
import androidx.room3.Room
import name.dallastella.kaladroid.api.AndroidLocalNetwork
import name.dallastella.kaladroid.api.LocalNetwork
import name.dallastella.kaladroid.data.ConnectionStore
import name.dallastella.kaladroid.data.PreferencesConnectionStore
import name.dallastella.kaladroid.data.TaskDatabase
import name.dallastella.kaladroid.data.TaskRepository

/** Holds the objects shared by the whole process. */
class KaladroidApp : Application() {
    val connections: ConnectionStore by lazy {
        PreferencesConnectionStore(getSharedPreferences("connection", Context.MODE_PRIVATE))
    }

    val localNetwork: LocalNetwork by lazy { AndroidLocalNetwork(this) }

    val repository: TaskRepository by lazy { TaskRepository(connections, database.taskDao(), localNetwork) }

    private val database by lazy {
        Room.databaseBuilder(this, TaskDatabase::class.java, "tasks.db")
            .fallbackToDestructiveMigration()
            .build()
    }
}
