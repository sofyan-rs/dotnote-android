package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NoteSnippetTest {
    @Test
    fun `skips frontmatter and a heading that repeats the title`() {
        val text =
            """
            ---
            tags: [journal]
            ---
            # Weekly review

            Shipped **1.2.0** with _drag tabs_.
            """.trimIndent()
        assertEquals("Shipped 1.2.0 with drag tabs.", NoteSnippet.of(text, "Weekly review"))
    }

    @Test
    fun `keeps a heading that is not the title`() {
        assertEquals("Plan Write tests", NoteSnippet.of("## Plan\nWrite tests", "Ideas"))
    }

    @Test
    fun `strips lists tasks quotes links and code`() {
        val text =
            """
            - [ ] Buy [oat milk](https://shop.example)
            * eggs
            1. rice
            > Note to self: `chili`
            ![photo](.img/a.png) and [[Recipes|recipes]]
            ```
            val x = 1
            ```
            ---
            """.trimIndent()
        assertEquals("Buy oat milk eggs rice Note to self: chili photo and recipes val x = 1", NoteSnippet.of(text, "Groceries"))
    }

    @Test
    fun `tables lose pipes and divider`() {
        assertEquals("Name Qty Rice 5 kg", NoteSnippet.of("| Name | Qty |\n|---|---|\n| Rice | 5 kg |", "T"))
    }

    @Test
    fun `snake case survives`() {
        assertEquals("use my_var here", NoteSnippet.of("use my_var here", "T"))
    }

    @Test
    fun `empty or title only gives null`() {
        assertNull(NoteSnippet.of("", "A"))
        assertNull(NoteSnippet.of("# A\n\n---\n", "A"))
    }

    @Test
    fun `long text is cut with an ellipsis`() {
        val snippet = NoteSnippet.of("word ".repeat(200), "T", maxChars = 20)!!
        assertTrue(snippet.length <= 21)
        assertTrue(snippet.endsWith("…"))
    }
}
