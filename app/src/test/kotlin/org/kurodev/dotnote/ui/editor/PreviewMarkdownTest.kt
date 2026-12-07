package org.kurodev.dotnote.ui.editor

import org.commonmark.node.Image
import org.commonmark.node.Paragraph
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PreviewMarkdownTest {
    private fun parts(markdown: String): List<ParagraphPart> {
        val paragraph = PreviewMarkdown.children(PreviewMarkdown.parse(markdown)).single() as Paragraph
        return PreviewMarkdown.paragraphParts(paragraph)
    }

    @Test
    fun `an image right under a line of text is drawn as an image`() {
        val result = parts("That's the end.\n![](.img/113609.jpg)")
        assertEquals(2, result.size)
        assertTrue(result[0] is ParagraphPart.Words)
        assertEquals(".img/113609.jpg", (result[1] as ParagraphPart.Picture).image.destination)
    }

    @Test
    fun `an image alone is one picture`() {
        val result = parts("![cat](cat.png)")
        assertTrue(result.single() is ParagraphPart.Picture)
    }

    @Test
    fun `an image inside a line of text stays text`() {
        val result = parts("Look ![cat](cat.png) here\nand more")
        assertTrue(result.single() is ParagraphPart.Words)
        assertTrue((result.single() as ParagraphPart.Words).nodes.any { it is Image })
    }

    @Test
    fun `text around an image keeps its lines together`() {
        val result = parts("one\ntwo\n![](a.png)\nthree")
        assertEquals(3, result.size)
        assertTrue(result[0] is ParagraphPart.Words)
        assertTrue(result[1] is ParagraphPart.Picture)
        assertTrue(result[2] is ParagraphPart.Words)
    }
}
