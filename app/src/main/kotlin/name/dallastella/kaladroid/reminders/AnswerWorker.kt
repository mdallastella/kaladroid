package name.dallastella.kaladroid.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException
import java.time.Instant
import name.dallastella.kaladroid.KaladroidApp
import name.dallastella.kaladroid.ui.errorText

/**
 * Sends the answer to a reminder. It tries once, right away: without a connection the notification says so and stays,
 * rather than the answer being sent at some later moment.
 */
class AnswerWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as KaladroidApp
        val taskId = inputData.getLong(TASK, 0)
        val snoozeUntil = inputData.getLong(SNOOZE_UNTIL, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        return try {
            app.repository.answerReminder(taskId, snoozeUntil)
            Result.success()
        } catch (e: IOException) {
            app.reminders.showFailure(taskId, errorText(applicationContext.resources, e))
            Result.failure()
        }
    }

    companion object {
        private const val TASK = "task"
        private const val SNOOZE_UNTIL = "snooze_until"

        fun start(context: Context, taskId: Long, snoozeUntil: Instant?) {
            val request = OneTimeWorkRequestBuilder<AnswerWorker>()
                .setInputData(workDataOf(TASK to taskId, SNOOZE_UNTIL to (snoozeUntil?.toEpochMilli() ?: 0L)))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("answer-$taskId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}
