package org.kurodev.dotnote.core

/**
 * Ticking a task from outside the editor (the home-screen widget), by line number. The widget
 * drew the note a while ago, so the toggle only happens if that line is still a task in the
 * state the widget showed; otherwise the tap is ignored instead of flipping the wrong way.
 */
object TaskLines {
    /**
     * [text] with the task box on line [line] (0-based, counted like [String.lineSequence]:
     * `\r\n`, `\n` and `\r` each end a line) flipped, or null if that line isn't a task that is
     * currently [checked]. Line endings and everything else stay as they are. (A file with old
     * Mac `\r`-only endings is left alone: [LiveLists.taskToggle] reads lines by `\n`, as the
     * editor does.)
     */
    fun toggle(
        text: String,
        line: Int,
        checked: Boolean,
    ): String? {
        val start = lineStart(text, line) ?: return null
        val toggle = LiveLists.taskToggle(text, start) ?: return null
        val nowChecked = text.substring(toggle.range.start, toggle.range.end) != "[ ]"
        if (nowChecked != checked) return null
        return text.replaceRange(toggle.range.start, toggle.range.end, toggle.replacement)
    }

    /** Where line [line] starts in [text], or null if there aren't that many lines. */
    private fun lineStart(
        text: String,
        line: Int,
    ): Int? {
        if (line < 0) return null
        var index = 0
        var current = 0
        while (current < line) {
            if (index >= text.length) return null
            when (text[index]) {
                '\n' -> current++
                '\r' -> {
                    current++
                    if (index + 1 < text.length && text[index + 1] == '\n') index++
                }
            }
            index++
        }
        return index.takeIf { it <= text.length }
    }
}
