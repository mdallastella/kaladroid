package name.dallastella.kaladroid.reminders

import java.time.Duration
import java.time.Instant
import name.dallastella.kaladroid.data.ShownReminder
import name.dallastella.kaladroid.data.Task

/** How long after showing it an unanswered reminder comes back, as on the server. */
private val REPEAT = Duration.ofDays(1)

/** What to do about reminders at some moment. */
data class ReminderPlan(
    /** Tasks whose reminder is to be shown now. */
    val show: List<Task>,
    /** Tasks whose notification is out of date. */
    val withdraw: List<Long>,
    /** The reminders that have been shown, once this plan is carried out. */
    val shown: List<ShownReminder>,
    /** When to plan again. */
    val next: Instant?,
)

/** Plans the reminders of [pending] tasks, which all have an unanswered one, given the ones already [shown]. */
fun planReminders(pending: List<Task>, shown: List<ShownReminder>, now: Instant): ReminderPlan {
    val times = pending.associate { it.id to checkNotNull(it.remindAt) }
    // A reminder that moved, for example because it was snoozed, counts as a new one.
    val current = shown.filter { times[it.taskId] == it.remindAt }.associateBy { it.taskId }
    val show = pending.filter { task ->
        val due = current[task.id]?.at?.plus(REPEAT) ?: times.getValue(task.id)
        due <= now
    }
    val after = current + show.associate { it.id to ShownReminder(it.id, times.getValue(it.id), now) }
    return ReminderPlan(
        show = show,
        withdraw = shown.map { it.taskId }.filter { it !in after },
        shown = after.values.toList(),
        next = times.minOfOrNull { (id, remindAt) -> after[id]?.at?.plus(REPEAT) ?: remindAt },
    )
}
