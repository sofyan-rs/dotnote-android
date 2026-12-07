package org.kurodev.dotnote.core

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Fills in a note template, with the placeholders of Obsidian's core Templates plugin so the
 * same template files work in both:
 *
 * - `{{title}}`: the new note's title.
 * - `{{date}}` (`2026-11-26`) and `{{time}}` (`14:05`).
 * - `{{date:FORMAT}}` / `{{time:FORMAT}}` with a Moment.js format, e.g.
 *   `{{date:dddd, D MMMM YYYY}}` → `Thursday, 26 November 2026`.
 *
 * Names are case-insensitive and may have spaces inside the braces. Anything else in `{{...}}`
 * is left as typed.
 */
object Templates {
    const val DATE_FORMAT = "YYYY-MM-DD"
    const val TIME_FORMAT = "HH:mm"

    // Every brace escaped: Android's ICU regex engine rejects a bare `}` (the JVM's doesn't).
    private val placeholder = Regex("""\{\{\s*(title|date|time)\s*(?::([^\}]*))?\}\}""", RegexOption.IGNORE_CASE)

    /** [template] with its placeholders filled in for a note called [title], made at [now]. */
    fun render(
        template: String,
        title: String,
        now: LocalDateTime,
        locale: Locale = Locale.getDefault(),
    ): String =
        template.replace(placeholder) { match ->
            val name = match.groupValues[1].lowercase()
            val format =
                match.groups[2]
                    ?.value
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            when (name) {
                "title" -> title
                "date" -> formatMoment(now, format ?: DATE_FORMAT, locale)
                else -> formatMoment(now, format ?: TIME_FORMAT, locale)
            }
        }

    /** Moment.js tokens, longest first, and their java.time equivalents. */
    private val momentTokens =
        listOf(
            "YYYY" to "yyyy",
            "YY" to "yy",
            "MMMM" to "MMMM",
            "MMM" to "MMM",
            "MM" to "MM",
            "M" to "M",
            "dddd" to "EEEE",
            "ddd" to "EEE",
            "DD" to "dd",
            "D" to "d",
            "HH" to "HH",
            "H" to "H",
            "hh" to "hh",
            "h" to "h",
            "mm" to "mm",
            "m" to "m",
            "ss" to "ss",
            "s" to "s",
            "A" to "a",
            "a" to "a",
        )

    /**
     * [time] formatted with a Moment.js [format]. Known tokens become java.time patterns,
     * `[text]` is literal (as in Moment), and other letters are kept as typed.
     */
    fun formatMoment(
        time: LocalDateTime,
        format: String,
        locale: Locale = Locale.getDefault(),
    ): String {
        val pattern = StringBuilder()
        var index = 0
        while (index < format.length) {
            val char = format[index]
            if (char == '[') {
                val end = format.indexOf(']', index + 1)
                if (end != -1) {
                    pattern.append(quoted(format.substring(index + 1, end)))
                    index = end + 1
                    continue
                }
            }
            val token = momentTokens.firstOrNull { (moment, _) -> format.startsWith(moment, index) }
            when {
                token != null -> {
                    pattern.append(token.second)
                    index += token.first.length
                }
                char.isLetter() || char == '\'' -> {
                    pattern.append(quoted(char.toString()))
                    index++
                }
                else -> {
                    pattern.append(char)
                    index++
                }
            }
        }
        return DateTimeFormatter.ofPattern(pattern.toString(), locale).format(time)
    }

    /** [text] as a literal in a java.time pattern. */
    private fun quoted(text: String): String = if (text.isEmpty()) "" else "'" + text.replace("'", "''") + "'"
}
