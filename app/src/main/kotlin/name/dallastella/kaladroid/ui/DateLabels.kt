package name.dallastella.kaladroid.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The words used for the days around today. */
data class DayNames(val yesterday: String, val today: String, val tomorrow: String)

/**
 * Dates relative to [now], as kala's web app shows them: the [profile] timezone decides the calendar day, and the
 * [device] timezone the time of day.
 */
class DateLabels(
    now: Instant,
    private val profile: ZoneId,
    private val names: DayNames,
    private val locale: Locale,
    private val device: ZoneId = ZoneId.systemDefault(),
) {
    private val today = now.atZone(profile).toLocalDate()

    fun isPast(day: LocalDate) = day < today

    /** Tomorrow, Friday, Fri 18 Dec, or Fri 18 Dec 2026 in another year. */
    fun day(day: LocalDate): String = when (ChronoUnit.DAYS.between(today, day)) {
        -1L -> names.yesterday
        0L -> names.today
        1L -> names.tomorrow
        in 2L until DAYS_IN_WEEK -> day.format("EEEE")
        else -> day.format(if (day.year == today.year) "EEE d MMM" else "EEE d MMM yyyy")
    }

    /** Tomorrow 09:00 */
    fun instant(instant: Instant): String =
        day(instant.atZone(profile).toLocalDate()) + " " + instant.atZone(device).format(TIME)

    private fun LocalDate.format(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, locale))

    private companion object {
        const val DAYS_IN_WEEK = 7L
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
