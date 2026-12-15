package name.dallastella.kaladroid.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateLabelsTest {
    // Late on Monday 14 December in Rome, already Tuesday in Tokyo.
    private val now = Instant.parse("2026-12-14T21:00:00Z")
    private val rome = ZoneId.of("Europe/Rome")
    private val tokyo = ZoneId.of("Asia/Tokyo")

    private fun labels(profile: ZoneId = rome, device: ZoneId = rome) =
        DateLabels(now, profile, DayNames("Yesterday", "Today", "Tomorrow"), Locale.UK, device)

    @Test
    fun `days near today have names`() {
        val expected = mapOf(
            "2026-12-13" to "Yesterday",
            "2026-12-14" to "Today",
            "2026-12-15" to "Tomorrow",
            "2026-12-20" to "Sunday",
            "2026-12-21" to "Mon 21 Dec",
            "2026-12-12" to "Sat 12 Dec",
            "2027-01-04" to "Mon 4 Jan 2027",
        )
        for ((day, label) in expected) assertEquals(label, labels().day(LocalDate.parse(day)))
    }

    @Test
    fun `the profile timezone decides the day`() {
        val monday = LocalDate.parse("2026-12-14")
        assertFalse(labels(profile = rome).isPast(monday))
        assertTrue(labels(profile = tokyo).isPast(monday))
    }

    @Test
    fun `periods show their length`() {
        assertEquals("45m, 22:00–22:45", labels().period(now..now.plusSeconds(45 * 60)))
        assertEquals("1h 05m, 22:00–23:05", labels().period(now..now.plusSeconds(65 * 60)))
    }

    @Test
    fun `the device timezone decides the time of day`() {
        assertEquals("Today 22:00", labels().instant(now))
        assertEquals("Today 06:00", labels(profile = rome, device = tokyo).instant(now))
    }
}
