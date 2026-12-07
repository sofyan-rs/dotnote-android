/**
 * The Live-mode look as a Compose `OutputTransformation`: it changes only what the
 * text field *draws*, never the stored markdown. Compose maps the cursor across hidden and
 * replaced characters by itself (ARCHITECTURE §6.3, decided in the Phase 0 spike).
 *
 * What to hide and style comes from [LiveRenderer]; this class only turns it into Compose
 * edits and styles.
 */
package org.kurodev.dotnote.ui.editor.live

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.kurodev.dotnote.core.CodeHighlight
import org.kurodev.dotnote.core.LineKind
import org.kurodev.dotnote.ui.editor.MarkdownStyles

/** Line height of an image line until its picture is loaded (then it fits the picture). */
internal val ImageLineHeight = 200.sp

/** Drawn in place of a '\n' at the edge of a heading or image paragraph (zero-width space). */
private const val PARAGRAPH_EDGE = "​"

/** Every line gets its whole line height, also a paragraph of one line (see [LiveOutputTransformation]). */
internal val FullLineHeight = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.None)

internal class LiveOutputTransformation(
    private val styles: MarkdownStyles,
    /** The line height an image line needs for its picture (by link), once the picture is loaded. */
    private val imageLineHeight: (link: String) -> TextUnit? = { null },
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val selection = originalSelection
        val render = LiveRenderer.render(originalText.toString(), selection.start, selection.end)

        // Replace from the end backwards, so the positions of earlier replacements stay valid.
        for (replacement in render.replacements.asReversed()) {
            replace(replacement.range.start, replacement.range.end, replacement.text)
        }

        // All positions below are in the drawn text (after the replacements).
        for (line in render.lines) {
            if (line.range.isEmpty) continue
            val link =
                if (line.kind ==
                    LineKind.Image
                ) {
                    render.blocks.firstOrNull { it.kind == LineKind.Image && it.display in line.range.start..line.range.end }?.link
                } else {
                    null
                }
            paragraphStyle(line.kind, link)?.let { style ->
                // A paragraph style starts and ends its own paragraph, which already breaks the
                // line. A '\n' at either edge would add an empty line (~21 sp, a gap under every
                // heading), so it is drawn as an invisible zero-width space instead: same length,
                // so the cursor maps one to one and the stored text keeps its '\n'.
                val after = line.range.end
                if (after < length && charAt(after) == '\n') replace(after, after + 1, PARAGRAPH_EDGE)
                val before = line.range.start - 1
                if (before >= 0 && charAt(before) == '\n') replace(before, before + 1, PARAGRAPH_EDGE)
                // The paragraph includes the space after it, so the cursor at the end of the line stays on it.
                addStyle(style, line.range.start, if (after < length) after + 1 else after)
            }
            lineSpanStyle(line.kind)?.let { addStyle(it, line.range.start, line.range.end) }
        }
        for (part in render.spans) {
            if (part.range.isEmpty) continue
            val style = if (part.revealed && isMarker(part.kind)) styles.liveMarker else styles.live(part.kind)
            style?.let { addStyle(it, part.range.start, part.range.end) }
        }
        highlightCode(render)
        for (task in render.tasks) {
            // The spacer must be wide enough for the box whatever the line's font.
            addStyle(SpanStyle(fontSize = 16.sp), task.display, task.display + LiveRenderer.TASK_SPACER.length)
        }
    }

    /**
     * Syntax colours for code blocks: each run of code lines is highlighted as one piece (so a
     * comment or string can span lines), in the language named on the fence line above it.
     */
    private fun TextFieldBuffer.highlightCode(render: LiveRender) {
        val text = asCharSequence()
        val lines = render.lines
        var i = 0
        while (i < lines.size) {
            if (lines[i].kind != LineKind.CodeBlock) {
                i++
                continue
            }
            val first = i
            while (i + 1 < lines.size && lines[i + 1].kind == LineKind.CodeBlock) i++
            val start = lines[first].range.start
            val end = lines[i].range.end
            val fence = lines.getOrNull(first - 1)?.takeIf { it.kind == LineKind.Fence }
            val language =
                fence
                    ?.let { text.substring(it.range.start, it.range.end) }
                    ?.trim()
                    ?.trimStart('`', '~')
            if (end in (start + 1)..text.length) {
                for (token in CodeHighlight.tokens(text.substring(start, end), language)) {
                    addStyle(styles.code(token.kind), start + token.start, start + token.end)
                }
            }
            i++
        }
    }

    private fun isMarker(kind: org.kurodev.dotnote.core.SpanKind) =
        kind == org.kurodev.dotnote.core.SpanKind.Marker ||
            kind == org.kurodev.dotnote.core.SpanKind.ListMarker ||
            kind == org.kurodev.dotnote.core.SpanKind.LinkUrl

    /** Line height per kind of line: headings get their own, image lines room for the picture. */
    private fun paragraphStyle(
        kind: LineKind,
        link: String?,
    ): ParagraphStyle? =
        when (kind) {
            // Trim.None: a one-line paragraph still gets its full line height (with the default
            // trim, Compose skips it and the heading shrinks to its font's own height).
            is LineKind.Heading ->
                ParagraphStyle(
                    lineHeight = styles.headingSize(kind.level).second,
                    lineHeightStyle = FullLineHeight,
                )
            LineKind.Image ->
                ParagraphStyle(
                    lineHeight = link?.let(imageLineHeight) ?: ImageLineHeight,
                    // The (invisible) placeholder sits at the bottom; the picture fills the line.
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
                )
            else -> null
        }

    /** Styles that cover a whole line: heading size, quotes muted, ticked tasks faint, code muted. */
    private fun lineSpanStyle(kind: LineKind): SpanStyle? =
        when (kind) {
            // The whole heading line is big, so a revealed `#` matches its text (mockup).
            is LineKind.Heading -> SpanStyle(fontSize = styles.headingSize(kind.level).first)
            LineKind.Quote -> SpanStyle(color = styles.colors.inkMuted)
            is LineKind.Task -> if (kind.checked) SpanStyle(color = styles.colors.inkFaint) else null
            LineKind.CodeBlock, LineKind.Fence -> SpanStyle(color = styles.colors.inkMuted)
            else -> null
        }
}
