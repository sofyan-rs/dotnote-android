/**
 * The short plain-text preview of a note shown on a grid card in the Files tab.
 */
package org.kurodev.dotnote.core

object NoteSnippet {
    /** How many characters a snippet keeps at most (a card shows about six lines). */
    const val MAX_CHARS = 240

    private val frontmatterEnd = Regex("^(---|\\.\\.\\.)\\s*$")
    private val rule = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
    private val fence = Regex("^\\s*(```|~~~)")
    private val heading = Regex("^\\s{0,3}#{1,6}\\s+")
    private val quote = Regex("^\\s*(>\\s?)+")
    private val task = Regex("^\\s*([-*+]|\\d+[.)])\\s+\\[[ xX]]\\s+")
    private val bullet = Regex("^\\s*([-*+]|\\d+[.)])\\s+")
    private val tableDivider = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)*\\|?\\s*$")
    private val image = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val wikiLink = Regex("\\[\\[(?:[^\\]|]*\\|)?([^\\]]*)]]")
    private val link = Regex("\\[([^\\]]*)]\\([^)]*\\)")
    private val strongOrStrike = Regex("(\\*\\*|__|~~|==)")
    private val emphasis = Regex("(?<![\\w*])[*_](?=\\S)|(?<=\\S)[*_](?![\\w*])")
    private val spaces = Regex("\\s+")

    /**
     * Turns markdown [text] into one line of plain text: frontmatter, heading marks, list
     * markers, quotes, links, emphasis and table pipes are removed. A first line that only
     * repeats the note's [title] (e.g. `# Weekly review`) is skipped, since the card already
     * shows the title. Returns `null` when nothing readable is left.
     */
    fun of(
        text: String,
        title: String,
        maxChars: Int = MAX_CHARS,
    ): String? {
        val lines = text.removePrefix("﻿").lines()
        var start = 0
        if (lines.firstOrNull()?.trim() == "---") {
            val end = (1 until lines.size).firstOrNull { frontmatterEnd.matches(lines[it]) }
            if (end != null) start = end + 1
        }
        val out = StringBuilder()
        var firstText = true
        for (i in start until lines.size) {
            val raw = lines[i]
            if (raw.isBlank() || fence.containsMatchIn(raw) || rule.matches(raw) || tableDivider.matches(raw)) continue
            val line = clean(raw)
            if (line.isEmpty()) continue
            if (firstText) {
                firstText = false
                if (line.equals(title.trim(), ignoreCase = true)) continue
            }
            if (out.isNotEmpty()) out.append(' ')
            out.append(line)
            if (out.length >= maxChars) break
        }
        if (out.isEmpty()) return null
        if (out.length <= maxChars) return out.toString()
        return out.substring(0, maxChars).trimEnd() + "…"
    }

    private fun clean(raw: String): String {
        var line = raw
        line = heading.replaceFirst(line, "")
        line = quote.replaceFirst(line, "")
        line = task.replaceFirst(line, "")
        line = bullet.replaceFirst(line, "")
        if (line.trimStart().startsWith("|")) line = line.replace('|', ' ')
        line = image.replace(line, "$1")
        line = wikiLink.replace(line, "$1")
        line = link.replace(line, "$1")
        line = line.replace("`", "")
        line = strongOrStrike.replace(line, "")
        line = emphasis.replace(line, "")
        return spaces.replace(line, " ").trim()
    }
}
