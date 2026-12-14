package name.dallastella.kaladroid.reminders

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.time.Duration
import name.dallastella.kaladroid.KaladroidApp

/** Refreshes the cached tasks in the background, so that reminders set elsewhere reach the device. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        (applicationContext as KaladroidApp).repository.refresh()
        Result.success()
    } catch (_: IOException) {
        // The next period tries again, and the app shows the error when it is opened.
        Result.failure()
    }

    companion object {
        private const val NAME = "sync"

        /** The shortest period Android allows. */
        private val PERIOD = Duration.ofMinutes(15)

        fun start(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(PERIOD)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
