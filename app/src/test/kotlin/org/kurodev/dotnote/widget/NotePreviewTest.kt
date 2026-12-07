package org.kurodev.dotnote.widget

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** What the widget shows for an image without alt text (a string resource in the app). */
private const val IMAGE = "image"

/** The styled lines the home-screen widget shows for a note. */
class NotePreviewTest {
    private fun texts(
        markdown: String,
        title: String = "Note",
    ) = NotePreview.lines(markdown, title, IMAGE).map { it.text }

    @Test
    fun `drops a first heading that repeats the title`() {
        assertEquals(listOf("Today."), texts("# Journal\n\nToday.", title = "Journal"))
    }

    @Test
    fun `keeps a first heading that differs from the title`() {
        val lines = NotePreview.lines("# Plans\nShip it", "Roadmap", IMAGE)
        assertEquals(PreviewLine("Plans", PreviewLineKind.Heading1, sourceLine = 0), lines.first())
    }

    @Test
    fun `tasks lose their box (the widget draws one), bullets and numbers get markers`() {
        val markdown = "- [ ] Write\n- [x] Buy\n- Plain\n2. Second"
        val lines = NotePreview.lines(markdown, "Note", IMAGE)
        assertEquals(listOf("Write", "Buy", "• Plain", "2. Second"), lines.map { it.text })
        assertEquals(
            listOf(PreviewLineKind.Task, PreviewLineKind.DoneTask, PreviewLineKind.Bullet, PreviewLineKind.Bullet),
            lines.map { it.kind },
        )
    }

    @Test
    fun `strips inline markers, links and images`() {
        assertEquals(
            listOf("A bold and italic word with code, a link and cat."),
            texts("A **bold** and *italic* word with `code`, a [link](https://x.y) and ![cat](.img/cat.png)."),
        )
    }

    @Test
    fun `inline styles become spans over the text without markers`() {
        val line = NotePreview.lines("A **bold** and *italic* `code` ~~gone~~ [link](https://x.y)", "Note", IMAGE).single()
        assertEquals("A bold and italic code gone link", line.text)
        assertEquals(
            listOf(
                InlineSpan(2, 6, InlineStyle.Bold),
                InlineSpan(11, 17, InlineStyle.Italic),
                InlineSpan(18, 22, InlineStyle.Code),
                InlineSpan(23, 27, InlineStyle.Strikethrough),
                InlineSpan(28, 32, InlineStyle.Link),
            ),
            line.spans,
        )
    }

    @Test
    fun `styles nest and a bullet's prefix shifts the spans`() {
        val line = NotePreview.lines("- **bold _both_**", "Note", IMAGE).single()
        assertEquals("• bold both", line.text)
        assertEquals(listOf(InlineSpan(7, 11, InlineStyle.Italic), InlineSpan(2, 11, InlineStyle.Bold)), line.spans)
    }

    @Test
    fun `heading levels, quotes and code get their own kinds`() {
        val lines = NotePreview.lines("## Two\n#### Four\n> Quoted\n```\n  indented()\n```", "Note", IMAGE)
        assertEquals(listOf("Two", "Four", "Quoted", "  indented()"), lines.map { it.text })
        assertEquals(
            listOf(PreviewLineKind.Heading2, PreviewLineKind.Heading3, PreviewLineKind.Quote, PreviewLineKind.Code),
            lines.map { it.kind },
        )
    }

    @Test
    fun `each line knows the note line it came from, for ticking tasks`() {
        val lines = NotePreview.lines("# Note\n\n- [ ] One\n\n\n- [x] Two", "Note", IMAGE)
        assertEquals(listOf(2, -1, 5), lines.map { if (it.text.isEmpty()) -1 else it.sourceLine })
    }

    @Test
    fun `a block formula is a Math line, inline math becomes Unicode text, lines keep their number`() {
        val lines = NotePreview.lines("Energy \$E=mc^2\$ here\n$$\n\\frac{1}{2}\n$$\n- [ ] after", "Note", IMAGE)
        assertEquals(PreviewLine("Energy E=mc² here", PreviewLineKind.Text, sourceLine = 0), lines[0])
        assertEquals(PreviewLine("\\frac{1}{2}", PreviewLineKind.Math, sourceLine = 1), lines[1])
        assertEquals(PreviewLineKind.Task to 4, lines.last().kind to lines.last().sourceLine)
    }

    @Test
    fun `inline math text can't show is drawn when alone on its line, code inside a sentence`() {
        val matrix = "\\begin{matrix} a & b \\end{matrix}"
        val lines = NotePreview.lines("\$E=mc^2\$\n\n\$$matrix\$\n\nSee \$$matrix\$ here", "Note", IMAGE)
        assertEquals(PreviewLine("E=mc²", PreviewLineKind.Text, sourceLine = 0), lines[0])
        assertEquals(PreviewLine(matrix, PreviewLineKind.Math, sourceLine = 2), lines[2])
        assertEquals(PreviewLineKind.Text, lines[4].kind)
        assertEquals("See $matrix here", lines[4].text)
        assertEquals(listOf(InlineStyle.Code), lines[4].spans.map { it.style })
    }

    @Test
    fun `an unmatched marker stays as typed`() {
        assertEquals(listOf("**not closed and a * star"), texts("**not closed and a * star"))
    }

    @Test
    fun `an image without alt text shows the placeholder`() {
        assertEquals(listOf("See image"), texts("See ![](.img/cat.png)"))
    }

    @Test
    fun `keeps underscores and stars inside words`() {
        assertEquals(listOf("snake_case and 2*3*4"), texts("snake_case and 2*3*4"))
    }

    @Test
    fun `collapses blank lines and drops trailing ones`() {
        assertEquals(listOf("One", "", "Two"), texts("One\n\n\n\nTwo\n\n"))
    }

    @Test
    fun `code fences are hidden but their lines stay`() {
        assertEquals(listOf("fn main() {}"), texts("```rust\nfn main() {}\n```"))
    }

    @Test
    fun `stops at the line cap`() {
        val markdown = (1..100).joinToString("\n") { "Line $it" }
        assertEquals(NotePreview.MAX_LINES, NotePreview.lines(markdown, "Note", IMAGE).size)
    }

    @Test
    fun `table rows keep every cell, the row over the separator is the header`() {
        val lines = NotePreview.lines("| Name | **Size** |\n|---|---|\n| Cat | |", "Note", IMAGE)
        assertEquals(listOf(PreviewLineKind.TableHeader, PreviewLineKind.TableRow), lines.map { it.kind })
        assertEquals(listOf("Name", "Size"), lines[0].cells.map { it.text })
        assertEquals(listOf(InlineSpan(0, 4, InlineStyle.Bold)), lines[0].cells[1].spans)
        assertEquals(listOf("Cat", ""), lines[1].cells.map { it.text })
    }

    @Test
    fun `tables become cell rows without the separator or empty rows`() {
        assertEquals(listOf("Name · Size", "Cat · 4 kg"), texts("| Name | Size |\n|---|:--:|\n| Cat | 4 kg |\n| | |"))
    }
}
