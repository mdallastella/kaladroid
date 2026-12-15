package name.dallastella.kaladroid

import android.os.Bundle
import android.security.NetworkSecurityPolicy
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import name.dallastella.kaladroid.ui.KaladroidTheme
import name.dallastella.kaladroid.ui.QuickAddViewModel
import name.dallastella.kaladroid.ui.SignInScreen
import name.dallastella.kaladroid.ui.SignInViewModel
import name.dallastella.kaladroid.ui.TasksScreen
import name.dallastella.kaladroid.ui.TasksViewModel

class MainActivity : ComponentActivity() {
    private val app get() = application as KaladroidApp

    private val signInModel: SignInViewModel by viewModels {
        viewModelFactory {
            initializer {
                val allowHttp = NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
                SignInViewModel(app.repository, app.localNetwork, app.connections.lastServerUrl, allowHttp)
            }
        }
    }

    private val tasksModel: TasksViewModel by viewModels {
        viewModelFactory { initializer { TasksViewModel(app.repository) } }
    }

    private val quickAddModel: QuickAddViewModel by viewModels {
        viewModelFactory { initializer { QuickAddViewModel(app.repository) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val connection by app.connections.connection.collectAsStateWithLifecycle()
            KaladroidTheme {
                if (connection == null) SignInScreen(signInModel) else TasksScreen(tasksModel, quickAddModel)
            }
        }
    }
}
