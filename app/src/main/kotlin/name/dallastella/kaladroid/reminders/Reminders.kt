package name.dallastella.kaladroid.reminders

import android.app.AlarmManager
import android.content.Context
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import name.dallastella.kaladroid.data.ReminderDao
import name.dallastella.kaladroid.data.TaskDao

/** Shows the reminders of the cached tasks on time, without needing a connection. */
class Reminders(private val context: Context, private val tasks: TaskDao, private val dao: ReminderDao) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = ReminderNotifications(context)
    private val updates = Mutex()

    /**
     * Shows what is due, withdraws what isn't any more and sets the alarm for the next reminder. If Android
     * [cleared] the notifications, on a restart or an update of the app, unanswered reminders are shown again.
     */
    suspend fun update(cleared: Boolean = false) = updates.withLock {
        // Reminders aren't marked as shown while notifications are off, so they appear once those are allowed.
        if (!notifications.allowed) return@withLock setAlarm(null)
        val plan = planReminders(dao.pending(), if (cleared) emptyList() else dao.shown(), Instant.now())
        val sync = tasks.sync().first()
        plan.withdraw.forEach(notifications::withdraw)
        plan.show.forEach { notifications.show(it, sync) }
        dao.replaceShown(plan.shown)
        setAlarm(plan.next)
    }

    /** Says on the notification of [taskId] that answering it failed. */
    suspend fun showFailure(taskId: Long, reason: String) = updates.withLock {
        val task = dao.pending().find { it.id == taskId } ?: return@withLock
        notifications.show(task, tasks.sync().first(), failure = reason)
    }

    private fun setAlarm(at: Instant?) {
        val intent = ReminderReceiver.alarm(context)
        when {
            at == null -> alarms.cancel(intent)

            alarms.canScheduleExactAlarms() ->
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)

            // May be some minutes late.
            else -> alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), intent)
        }
    }
}
