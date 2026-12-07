/**
 * Turns a note's markdown into the styled lines the home-screen widget shows.
 *
 * A widget can't run the editor, so this is a small, forgiving reader: each line gets a kind
 * (heading level, task, bullet, quote, code...) and its inline styles (bold, italic,
 * strikethrough, code, links) as ranges over the text, with the markdown markers removed.
 * Table rows keep their cells, so the widget can draw them as columns. It's for reading at a
 * glance, not a full renderer.
 */
package org.kurodev.dotnote.widget

import org.kurodev.dotnote.core.MathText
import org.kurodev.dotnote.core.MathUnicode

/** What kind of line it is, so the widget can style it. */
enum class PreviewLineKind { Heading1, Heading2, Heading3, Task, DoneTask, Bullet, Quote, Code, TableHeader, TableRow, Math, Text }

// A Math line's text is the LaTeX of a block formula; the widget draws it as a picture.

/** An inline style inside a line. */
enum class InlineStyle { Bold, Italic, Strikethrough, Code, Link }

/** [style] over `text[start until end]` of a [PreviewLine]. */
data class InlineSpan(
    val start: Int,
    val end: Int,
    val style: InlineStyle,
)

data class PreviewLine(
    /** The text without markdown markers. Bullets and numbers keep a "• " / "2. " prefix. */
    val text: String,
    val kind: PreviewLineKind,
    val spans: List<InlineSpan> = emptyList(),
    /**
     * A table row's cells, empty ones included so columns line up ([text] is then the filled
     * cells joined with " · "). Empty for other kinds.
     */
    val cells: List<PreviewLine> = emptyList(),
    /** The line of the note it came from (0-based), so a task can be ticked from the widget. */
    val sourceLine: Int = -1,
)

object NotePreview {
    /** Most lines a widget ever shows; the 4×4 size scrolls, so this only caps the work. */
    const val MAX_LINES = 60

    private val heading = Regex("""^(#{1,6})\s+(.*)$""")
    private val task = Regex("""^[-*+]\s+\[([ xX])]\s+(.*)$""")
    private val bullet = Regex("""^[-*+]\s+(.*)$""")
    private val numbered = Regex("""^(\d+)[.)]\s+(.*)$""")
    private val tableSeparator = Regex("""^\|?[\s:|-]*-[\s:|-]*\|?$""")

    /**
     * The inline constructs, tried at each position; the earliest match wins (ties: this order).
     * Stars and underscores inside words (`snake_case`, `2*3*4`) aren't emphasis.
     */
    private val inlineCode = Regex("""`([^`]+)`""")
    private val image = Regex("""!\[([^\]]*)]\([^)]*\)""")
    private val link = Regex("""\[([^\]]+)]\([^)]*\)""")
    private val bold = Regex("""\*\*(?=\S)(.+?)(?<=\S)\*\*|__(?=\S)(.+?)(?<=\S)__""")
    private val strikethrough = Regex("""~~(?=\S)(.+?)(?<=\S)~~""")
    private val italic = Regex("""(?<![\w*])\*(?=[^\s*])(.+?)(?<=[^\s*])\*(?![\w*])|(?<!\w)_(?=\S)(.+?)(?<=\S)_(?!\w)""")

    /**
     * The preview lines of [markdown]. A first heading that only repeats the note's [title]
     * (new notes start with `# Title`) is dropped, since the widget already shows the title.
     * [imageText] stands in for an image without alt text ("image", in the app's language).
     */
    fun lines(
        markdown: String,
        title: String,
        imageText: String,
    ): List<PreviewLine> {
        val result = mutableListOf<PreviewLine>()
        var inCodeBlock = false
        var lastWasBlank = true // no blank line at the very top
        // LaTeX first (see core MathText): a block becomes a Math line drawn as a picture. Inline
        // math becomes Unicode text (E=mc²) where it can (core MathUnicode); otherwise a formula
        // alone on its line is drawn like a block, and one inside a sentence reads as code.
        // The line count stays, so sourceLine still points into the note.
        val math = MathText.extract(markdown)
        for ((index, raw) in math.text.lineSequence().withIndex()) {
            val trimmed = raw.trim()
            val alone =
                if (inCodeBlock) null else MathText.MARKER.matchEntire(trimmed)?.let { math.formulas.getOrNull(it.groupValues[1].toInt()) }
            val line =
                if (inCodeBlock || MathText.MARKER_START !in trimmed) {
                    trimmed
                } else {
                    MathText.MARKER.replace(trimmed) { match ->
                        val formula = math.formulas.getOrNull(match.groupValues[1].toInt())
                        when {
                            formula == null || formula.display -> match.value
                            else -> MathUnicode.convert(formula.latex) ?: if (formula === alone) match.value else "`${formula.latex}`"
                        }
                    }
                }
            // A block formula, or an inline one alone on its line that text can't show.
            val block = alone?.takeIf { MathText.MARKER.matches(line) }
            if (block != null) {
                result += PreviewLine(block.latex, PreviewLineKind.Math, sourceLine = index)
                lastWasBlank = false
                if (result.size >= MAX_LINES) break
                continue
            }
            if (line.startsWith("```")) {
                inCodeBlock = !inCodeBlock
                continue
            }
            if (!inCodeBlock && (line.isEmpty() || line == "---" || line == "***")) {
                // Keep at most one blank line in a row, as a gap between paragraphs.
                if (!lastWasBlank && result.isNotEmpty()) result += PreviewLine("", PreviewLineKind.Text)
                lastWasBlank = true
                continue
            }
            if (!inCodeBlock && tableSeparator.matches(line)) {
                // The |---|---| under a header row: the row above becomes the table's header.
                val last = result.lastOrNull()
                if (last?.kind == PreviewLineKind.TableRow) result[result.lastIndex] = last.copy(kind = PreviewLineKind.TableHeader)
                continue
            }
            val previewLine =
                if (inCodeBlock) {
                    // Code keeps its indentation and isn't parsed for inline markers.
                    PreviewLine(raw.trimEnd().ifEmpty { " " }, PreviewLineKind.Code)
                } else {
                    parse(line, imageText)
                }.copy(sourceLine = index)
            if (previewLine.text.isBlank() && previewLine.kind != PreviewLineKind.Code) continue // e.g. an empty table row
            val isTitleRepeat =
                result.isEmpty() && previewLine.kind == PreviewLineKind.Heading1 && previewLine.text == title
            if (!isTitleRepeat) {
                result += previewLine
                lastWasBlank = false
            }
            if (result.size >= MAX_LINES) break
        }
        return result.dropLastWhile { it.text.isEmpty() }
    }

    private fun parse(
        line: String,
        imageText: String,
    ): PreviewLine {
        heading.matchEntire(line)?.let {
            val kind =
                when (it.groupValues[1].length) {
                    1 -> PreviewLineKind.Heading1
                    2 -> PreviewLineKind.Heading2
                    else -> PreviewLineKind.Heading3
                }
            return styled(it.groupValues[2], kind, imageText)
        }
        task.matchEntire(line)?.let {
            val kind = if (it.groupValues[1] != " ") PreviewLineKind.DoneTask else PreviewLineKind.Task
            return styled(it.groupValues[2], kind, imageText)
        }
        bullet.matchEntire(line)?.let { return styled(it.groupValues[1], PreviewLineKind.Bullet, imageText, prefix = "• ") }
        numbered.matchEntire(line)?.let {
            return styled(it.groupValues[2], PreviewLineKind.Bullet, imageText, prefix = "${it.groupValues[1]}. ")
        }
        if (line.startsWith("|")) return tableRow(line, imageText)
        if (line.startsWith(">")) return styled(line.trimStart('>', ' '), PreviewLineKind.Quote, imageText)
        return styled(line, PreviewLineKind.Text, imageText)
    }

    /** [markdown] (one line) as a [PreviewLine] of [kind]: markers removed, styles kept as spans. */
    private fun styled(
        markdown: String,
        kind: PreviewLineKind,
        imageText: String,
        prefix: String = "",
    ): PreviewLine {
        val text = StringBuilder(prefix)
        val spans = mutableListOf<InlineSpan>()
        inline(markdown.trim(), imageText, text, spans)
        // Trailing spaces would make the line look indented in nothing; spans stay within the text.
        val trimmed = text.trimEnd().toString()
        return PreviewLine(
            trimmed,
            kind,
            spans.mapNotNull { span ->
                span.copy(end = minOf(span.end, trimmed.length)).takeIf {
                    it.start <
                        it.end
                }
            },
        )
    }

    /** Appends [source] to [out] without its inline markers, adding a span for each styled part. */
    private fun inline(
        source: String,
        imageText: String,
        out: StringBuilder,
        spans: MutableList<InlineSpan>,
    ) {
        var index = 0
        while (index < source.length) {
            val match =
                listOf(inlineCode, image, link, bold, strikethrough, italic)
                    .mapNotNull { regex -> regex.find(source, index)?.let { regex to it } }
                    .minByOrNull { (_, found) -> found.range.first }
            if (match == null) {
                out.append(source, index, source.length)
                return
            }
            val (regex, found) = match
            out.append(source, index, found.range.first)
            val inner =
                found.groupValues
                    .drop(1)
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
            val start = out.length
            when (regex) {
                inlineCode -> {
                    out.append(inner)
                    spans += InlineSpan(start, out.length, InlineStyle.Code)
                }
                image -> out.append(found.groupValues[1].ifBlank { imageText })
                else -> {
                    inline(inner, imageText, out, spans)
                    val style =
                        when (regex) {
                            link -> InlineStyle.Link
                            bold -> InlineStyle.Bold
                            strikethrough -> InlineStyle.Strikethrough
                            else -> InlineStyle.Italic
                        }
                    if (out.length > start) spans += InlineSpan(start, out.length, style)
                }
            }
            index = found.range.last + 1
        }
    }

    /** A table row (`| a | *b* |`): each cell styled on its own; [PreviewLine.text] is "a · b". */
    private fun tableRow(
        line: String,
        imageText: String,
    ): PreviewLine {
        // `| a | b |` → [a, b]; a row without the closing pipe (`| a | b`) works too.
        val cells =
            line
                .removePrefix("|")
                .removeSuffix("|")
                .split('|')
                .map { styled(it, PreviewLineKind.Text, imageText) }
        val text = cells.map { it.text }.filter { it.isNotEmpty() }.joinToString(" · ")
        return PreviewLine(text, PreviewLineKind.TableRow, cells = cells)
    }
}
