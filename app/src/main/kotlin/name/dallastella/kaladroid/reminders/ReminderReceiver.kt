package name.dallastella.kaladroid.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.launch
import name.dallastella.kaladroid.KaladroidApp

/** Runs when the alarm goes off, when Android dropped the alarm, and when a notification's button is pressed. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ALARM, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                updateReminders(context, cleared = false)

            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED ->
                updateReminders(context, cleared = true)

            ACTION_ANSWER -> {
                val taskId = intent.getLongExtra(EXTRA_TASK, 0)
                val snooze = intent.getLongExtra(EXTRA_SNOOZE_MS, 0)
                AnswerWorker.start(context, taskId, if (snooze > 0) Instant.now().plusMillis(snooze) else null)
            }
        }
    }

    private fun updateReminders(context: Context, cleared: Boolean) {
        val app = context.applicationContext as KaladroidApp
        val pending = goAsync()
        app.scope.launch {
            try {
                app.reminders.update(cleared)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_ALARM = "name.dallastella.kaladroid.ALARM"
        private const val ACTION_ANSWER = "name.dallastella.kaladroid.ANSWER"
        private const val EXTRA_TASK = "task"
        private const val EXTRA_SNOOZE_MS = "snooze_ms"

        /** There is only one alarm: every call returns the same intent. */
        fun alarm(context: Context): PendingIntent = broadcast(context, intent(context, ACTION_ALARM))

        /** Snoozes the reminder of [taskId] for [snooze], or dismisses it if null. */
        fun answer(context: Context, taskId: Long, snooze: Duration?): PendingIntent {
            val millis = snooze?.toMillis() ?: 0
            val intent = intent(context, ACTION_ANSWER)
                // Extras don't tell pending intents apart, but the data does.
                .setData(Uri.fromParts("reminder", "$taskId/$millis", null))
                .putExtra(EXTRA_TASK, taskId)
                .putExtra(EXTRA_SNOOZE_MS, millis)
            return broadcast(context, intent)
        }

        private fun intent(context: Context, action: String) =
            Intent(context, ReminderReceiver::class.java).setAction(action)

        private fun broadcast(context: Context, intent: Intent) = PendingIntent.getBroadcast(
            context,
            0,
            intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
