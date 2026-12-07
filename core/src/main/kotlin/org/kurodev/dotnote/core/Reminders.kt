package org.kurodev.dotnote.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * Reminders written on open tasks: `- [ ] Pay the bills @2026-12-01 09:00`. The time is optional
 * (`@2026-12-01` reminds at [DEFAULT_TIME]); a ticked task, or one inside a code block, has none.
 * Plain text, so the note reads the same anywhere, and a reminder is gone once the task is done.
 */
object Reminders {
    /** When a reminder with only a date goes off. */
    val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)

    /** An open task: `- [ ] text`, `* [ ] text`, `1. [ ] text`, indented or not. */
    private val openTask = Regex("""^\s*(?:[-*+]|\d+[.)])\s+\[ ]\s+(.*)$""")

    /** `@2026-12-01` or `@2026-12-01 09:00` (also `T09:00`), on its own (not inside an email). */
    private val stamp = Regex("""(?<!\S)@(\d{4}-\d{2}-\d{2})(?:[ T](\d{1,2}:\d{2}))?(?!\S)""")

    /** A reminder: the task's [text] (without the stamp), when it goes off, and its [line] (0-based). */
    data class Reminder(
        val text: String,
        val at: LocalDateTime,
        val line: Int,
    )

    /** Every reminder in [markdown], in the order they're written. A stamp that isn't a real date is ignored. */
    fun find(markdown: String): List<Reminder> {
        val result = mutableListOf<Reminder>()
        var inCode = false
        for ((index, line) in markdown.lineSequence().withIndex()) {
            if (line.trimStart().startsWith("```")) {
                inCode = !inCode
                continue
            }
            if (inCode) continue
            val task = openTask.matchEntire(line)?.groupValues?.get(1) ?: continue
            // The last stamp counts, so "moved from @2026-11-01 to @2026-11-05" reminds on the 5th.
            val match = stamp.findAll(task).lastOrNull() ?: continue
            val at = parse(match.groupValues[1], match.groupValues[2]) ?: continue
            val text = task.removeRange(match.range).replace(Regex("""\s{2,}"""), " ").trim()
            result += Reminder(text.ifEmpty { task.trim() }, at, index)
        }
        return result
    }

    /**
     * The line of the open task with this reminder ([text] going off [at]) in [markdown], or null
     * if it's gone (ticked, edited or deleted). Lines move as the note changes, so this looks it up
     * again instead of trusting an old line number.
     */
    fun findLine(
        markdown: String,
        text: String,
        at: LocalDateTime,
    ): Int? = find(markdown).firstOrNull { it.text == text && it.at == at }?.line

    private fun parse(
        date: String,
        time: String,
    ): LocalDateTime? =
        try {
            val day = LocalDate.parse(date)
            val clock = if (time.isEmpty()) DEFAULT_TIME else LocalTime.parse(time.padStart(5, '0'))
            day.atTime(clock)
        } catch (_: DateTimeParseException) {
            null
        }
}
