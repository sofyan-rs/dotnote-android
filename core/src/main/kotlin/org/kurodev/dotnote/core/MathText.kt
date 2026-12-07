package org.kurodev.dotnote.core

/**
 * LaTeX math in notes, written like Obsidian and KaTeX: `$x^2$` inside a line, and
 * `$$ ... $$` as a block (on one line or over several).
 *
 * A Markdown parser would eat the backslashes (`\{`, `\,`) and underscores of a formula, so the
 * formulas are taken out first and replaced with markers ([marker]) that the renderer swaps for
 * the drawn math. Code (fenced blocks and `inline code`) is left alone, and a dollar amount like
 * "$5 and $10" isn't math: an opening `$` can't be followed by a space, a closing one can't
 * follow a space or be followed by a digit, and `\$` is a literal dollar.
 */
object MathText {
    /** A formula: its LaTeX source, and whether it's a block (`$$`) or inline (`$`). */
    data class Formula(
        val latex: String,
        val display: Boolean,
    )

    /** [text] with each formula replaced by its [marker], and the formulas in order. */
    data class Extracted(
        val text: String,
        val formulas: List<Formula>,
    )

    /** Private-use characters a Markdown parser passes through untouched. */
    const val MARKER_START = ''
    const val MARKER_END = ''

    /** The marker for formula number [index]. */
    fun marker(index: Int): String = "$MARKER_START$index$MARKER_END"

    /** Matches a marker; group 1 is the formula's index. */
    val MARKER = Regex("""(\d+)""")

    /** Takes the formulas out of [markdown] (see the class comment for what counts). */
    fun extract(markdown: String): Extracted {
        if ('$' !in markdown) return Extracted(markdown, emptyList())
        val formulas = mutableListOf<Formula>()
        val out = StringBuilder(markdown.length)
        val lines = markdown.split('\n')
        var inFence = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) inFence = !inFence
            if (inFence || trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                out.append(line)
            } else if (trimmed.startsWith("$$")) {
                // A block: "$$ x $$" on one line, or "$$" ... "$$" over several.
                val rest = trimmed.removePrefix("$$")
                val closeOnSameLine = rest.indexOf("$$")
                if (closeOnSameLine >= 0) {
                    formulas += Formula(rest.substring(0, closeOnSameLine).trim(), display = true)
                    out.append(marker(formulas.lastIndex)).append(rest.substring(closeOnSameLine + 2))
                } else {
                    val body = StringBuilder(rest)
                    var end = index + 1
                    while (end < lines.size && !lines[end].trimEnd().endsWith("$$")) {
                        body.append('\n').append(lines[end])
                        end++
                    }
                    if (end >= lines.size) {
                        // Never closed: not math, keep the line as typed.
                        out.append(inlineMath(line, formulas))
                    } else {
                        body.append('\n').append(lines[end].trimEnd().removeSuffix("$$"))
                        formulas += Formula(body.toString().trim(), display = true)
                        // The marker, then empty lines in place of the block's other lines: the text keeps
                        // its line numbers (see originalOffset), and the block becomes its own paragraph.
                        out.append(marker(formulas.lastIndex))
                        repeat(end - index) { out.append('\n') }
                        index = end
                    }
                }
            } else {
                out.append(inlineMath(line, formulas))
            }
            if (index < lines.lastIndex) out.append('\n')
            index++
        }
        return Extracted(out.toString(), formulas)
    }

    /**
     * The place in [original] of [offset] in [extracted] (its [extract]ed text): the same line, at
     * the same column (clamped to the line). Exact up to the first formula on that line, which is
     * where a list item's marker is (Preview ticks tasks by it).
     */
    fun originalOffset(
        extracted: String,
        original: String,
        offset: Int,
    ): Int {
        val position = offset.coerceIn(0, extracted.length)
        val line = extracted.substring(0, position).count { it == '\n' }
        val column = position - (extracted.lastIndexOf('\n', position - 1) + 1)
        var start = 0
        repeat(line) {
            val next = original.indexOf('\n', start)
            if (next < 0) return original.length
            start = next + 1
        }
        val end = original.indexOf('\n', start).let { if (it < 0) original.length else it }
        return (start + column).coerceAtMost(end)
    }

    /** [line] with its inline `$...$` formulas replaced by markers (code spans skipped). */
    private fun inlineMath(
        line: String,
        formulas: MutableList<Formula>,
    ): String {
        if ('$' !in line) return line
        val out = StringBuilder(line.length)
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '\\' && i + 1 < line.length -> {
                    out.append(c).append(line[i + 1])
                    i += 2
                }
                c == '`' -> {
                    // A code span: copy it as it is, up to the same run of backticks.
                    val run = line.substring(i).takeWhile { it == '`' }
                    val close = line.indexOf(run, i + run.length)
                    val end = if (close < 0) line.length else close + run.length
                    out.append(line, i, end)
                    i = end
                }
                c == '$' && opens(line, i) -> {
                    val close = closing(line, i + 1)
                    if (close < 0) {
                        out.append(c)
                        i++
                    } else {
                        formulas += Formula(line.substring(i + 1, close), display = false)
                        out.append(marker(formulas.lastIndex))
                        i = close + 1
                    }
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }

    /** An opening `$`: not `$$`, and followed by something other than a space. */
    private fun opens(
        line: String,
        at: Int,
    ): Boolean {
        val next = line.getOrNull(at + 1) ?: return false
        return next != '$' && !next.isWhitespace()
    }

    /** The closing `$` after [from]: not after a space, not before a digit, not escaped; -1 if none. */
    private fun closing(
        line: String,
        from: Int,
    ): Int {
        var i = from
        while (i < line.length) {
            when {
                line[i] == '\\' -> i += 2
                line[i] == '$' -> {
                    val before = line[i - 1]
                    val after = line.getOrNull(i + 1)
                    if (!before.isWhitespace() && (after == null || !after.isDigit())) return i
                    i++
                }
                else -> i++
            }
        }
        return -1
    }
}
