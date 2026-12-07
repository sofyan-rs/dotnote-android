/**
 * Short, human times for list subtitles: "just now", "2 min ago", "1 h ago", "Yesterday",
 * "3 days ago", then a date ("Oct 2", or "Oct 2, 2025" in another year). Translated: the
 * result is a [UiText], shown in the app's language.
 */
package org.kurodev.dotnote.ui

import org.kurodev.dotnote.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object RelativeTime {
    /** [millis] since 1970 relative to [now]. Returns `null` for an unknown time (0). */
    fun format(
        millis: Long,
        now: Long = System.currentTimeMillis(),
    ): UiText? {
        if (millis <= 0) return null
        val minutes = ((now - millis) / 60_000).toInt()
        val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when {
            minutes < 1 -> UiText.res(R.string.time_just_now)
            minutes < 60 -> UiText.plural(R.plurals.time_minutes_ago, minutes)
            day == today -> UiText.plural(R.plurals.time_hours_ago, minutes / 60)
            day == today.minusDays(1) -> UiText.res(R.string.time_yesterday)
            day.isAfter(today.minusDays(7)) -> UiText.plural(R.plurals.time_days_ago, (today.toEpochDay() - day.toEpochDay()).toInt())
            else -> UiText.Date(day, withYear = day.year != LocalDate.now(zone).year)
        }
    }
}
