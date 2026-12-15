package name.dallastella.kaladroid.ui

import android.content.res.Resources
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.data.Sync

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
    fun instant(instant: Instant): String = day(instant.atZone(profile).toLocalDate()) + " " + time(instant)

    /** 1h 05m, 14:00–15:05 */
    fun period(period: ClosedRange<Instant>): String {
        val duration = Duration.between(period.start, period.endInclusive)
        val length = if (duration.toHours() > 0) {
            String.format(Locale.ROOT, "%dh %02dm", duration.toHours(), duration.toMinutesPart())
        } else {
            "${duration.toMinutes()}m"
        }
        return "$length, ${time(period.start)}–${time(period.endInclusive)}"
    }

    private fun time(instant: Instant) = instant.atZone(device).format(TIME)

    private fun LocalDate.format(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, locale))

    private companion object {
        const val DAYS_IN_WEEK = 7L
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/** Labels as of now, in the language of [resources] and the timezone found in [sync]. */
fun dateLabels(resources: Resources, sync: Sync?) = DateLabels(
    now = Instant.now(),
    profile = zoneOf(sync),
    names = DayNames(
        yesterday = resources.getString(R.string.yesterday),
        today = resources.getString(R.string.today),
        tomorrow = resources.getString(R.string.tomorrow),
    ),
    locale = resources.configuration.locales[0],
)

/** The profile's timezone, or the device's if it isn't known here. */
private fun zoneOf(sync: Sync?): ZoneId = try {
    sync?.let { ZoneId.of(it.timezone) }
} catch (_: DateTimeException) {
    null
} ?: ZoneId.systemDefault()
