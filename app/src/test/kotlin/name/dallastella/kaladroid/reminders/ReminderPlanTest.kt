package name.dallastella.kaladroid.reminders

import java.time.Duration
import java.time.Instant
import name.dallastella.kaladroid.data.ShownReminder
import name.dallastella.kaladroid.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderPlanTest {
    private val now = Instant.parse("2026-12-14T12:00:00Z")
    private val day = Duration.ofDays(1)

    private fun at(minutes: Long) = now.plus(Duration.ofMinutes(minutes))

    private fun task(id: Long, remindAt: Instant) = Task(
        id = id,
        position = 0,
        title = "Task $id",
        tags = emptyList(),
        priority = null,
        priorityDerived = false,
        dueDate = null,
        remindAt = remindAt,
        remindedAt = null,
    )

    @Test
    fun `nothing pending needs nothing`() {
        assertEquals(
            ReminderPlan(emptyList(), emptyList(), emptyList(), null),
            planReminders(emptyList(), emptyList(), now),
        )
    }

    @Test
    fun `future reminders wait for the earliest one`() {
        val plan = planReminders(listOf(task(1, at(30)), task(2, at(5))), emptyList(), now)
        assertEquals(emptyList<Task>(), plan.show)
        assertEquals(at(5), plan.next)
    }

    @Test
    fun `due reminders are shown once, then again a day later`() {
        val tasks = listOf(task(1, now), task(2, at(-60)))
        val first = planReminders(tasks, emptyList(), now)
        assertEquals(tasks, first.show)
        assertEquals(now + day, first.next)

        val soonAfter = planReminders(tasks, first.shown, at(15))
        assertEquals(emptyList<Task>(), soonAfter.show)
        assertEquals(emptyList<Long>(), soonAfter.withdraw)
        assertEquals(now + day, soonAfter.next)

        val nextDay = planReminders(tasks, soonAfter.shown, now + day)
        assertEquals(tasks, nextDay.show)
        assertEquals(now + day + day, nextDay.next)
    }

    @Test
    fun `a reminder answered elsewhere is withdrawn`() {
        val plan = planReminders(emptyList(), listOf(ShownReminder(1, at(-5), at(-5))), now)
        assertEquals(listOf(1L), plan.withdraw)
        assertEquals(emptyList<ShownReminder>(), plan.shown)
        assertNull(plan.next)
    }

    @Test
    fun `a snoozed reminder is withdrawn and shown at its new time`() {
        val snoozed = listOf(task(1, at(10)))
        val plan = planReminders(snoozed, listOf(ShownReminder(1, at(-5), at(-5))), now)
        assertEquals(listOf(1L), plan.withdraw)
        assertEquals(at(10), plan.next)
        assertEquals(snoozed, planReminders(snoozed, plan.shown, at(10)).show)
    }
}
