package name.dallastella.kaladroid.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.Duration
import java.time.Instant
import name.dallastella.kaladroid.MainActivity
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.data.Sync
import name.dallastella.kaladroid.data.Task
import name.dallastella.kaladroid.ui.dateLabels
import name.dallastella.kaladroid.ui.tagLabels

class ReminderNotifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    val allowed get() = manager.areNotificationsEnabled()

    init {
        val name = context.getString(R.string.reminders)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_HIGH))
    }

    /** Shows the reminder of [task], or updates it silently to explain a [failure]. */
    @SuppressLint("MissingPermission") // Without the permission this does nothing; callers check [allowed].
    fun show(task: Task, sync: Sync?, failure: String? = null) {
        val text = failure ?: details(task, sync)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.ic_launcher_background))
            .setContentTitle(task.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setWhen((task.remindAt ?: Instant.now()).toEpochMilli())
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(failure != null)
            .setContentIntent(openApp())
            .addAction(0, context.getString(R.string.dismiss), ReminderReceiver.answer(context, task.id, null))
            .addAction(0, context.getString(R.string.snooze_10_minutes), snooze(task, SHORT_SNOOZE))
            .addAction(0, context.getString(R.string.snooze_1_hour), snooze(task, LONG_SNOOZE))
            .build()
        manager.notify(task.id.toString(), ID, notification)
    }

    fun withdraw(taskId: Long) = manager.cancel(taskId.toString(), ID)

    private fun details(task: Task, sync: Sync?): String {
        val due = task.dueDate?.let {
            context.getString(R.string.due, dateLabels(context.resources, sync).day(it))
        }
        return (listOfNotNull(due) + tagLabels(task.tags)).joinToString(" · ")
    }

    private fun snooze(task: Task, time: Duration) = ReminderReceiver.answer(context, task.id, time)

    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val CHANNEL = "reminders"
        const val ID = 1
        val SHORT_SNOOZE: Duration = Duration.ofMinutes(10)
        val LONG_SNOOZE: Duration = Duration.ofHours(1)
    }
}
