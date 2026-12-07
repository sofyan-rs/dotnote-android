package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ContentSearchTest {
    private val note = "# Groceries\n\n- [ ] Buy milk\n- [x] Bread\n\nMilk again, and MILK.\n"

    @Test
    fun `terms split at whitespace, repeats dropped`() {
        assertEquals(listOf("buy", "Milk"), ContentSearch.terms("  buy   Milk BUY "))
        assertEquals(emptyList<String>(), ContentSearch.terms("   "))
    }

    @Test
    fun `finds a word in any case, counts it, and snips its line without the task marker`() {
        val hit = ContentSearch.find(note, listOf("milk"))!!
        assertEquals(3, hit.count)
        assertEquals(note.indexOf("milk"), hit.offset)
        assertEquals(4, hit.length)
        assertEquals("Buy milk", hit.snippet)
        assertEquals(listOf(4 to 8), hit.highlights)
    }

    @Test
    fun `every word must be in the note, in any order`() {
        val hit = ContentSearch.find(note, listOf("bread", "buy"))!!
        // The first hit is "Buy" (it comes before "Bread" in the note).
        assertEquals("Buy milk", hit.snippet)
        assertEquals(note.indexOf("Buy") to 3, hit.offset to hit.length)
        assertEquals(2, hit.count)
        assertNull(ContentSearch.find(note, listOf("milk", "eggs")))
        assertNull(ContentSearch.find(note, emptyList()))
    }

    @Test
    fun `all the words in the snippet are highlighted, touching ones merged`() {
        val hit = ContentSearch.find("Milk again, and MILK.", listOf("milk", "again"))!!
        assertEquals(listOf(0 to 4, 5 to 10, 16 to 20), hit.highlights)
        assertEquals(listOf(0 to 6), ContentSearch.find("abcdef", listOf("abcd", "cdef"))!!.highlights)
    }

    @Test
    fun `a long line is cut around the hit`() {
        val line = "x".repeat(200) + " needle " + "y".repeat(200)
        val hit = ContentSearch.find(line, listOf("needle"))!!
        assertEquals(true, hit.snippet.startsWith("…") && hit.snippet.endsWith("…"))
        assertEquals(true, hit.snippet.length <= ContentSearch.SNIPPET_LENGTH + 2)
        val (start, end) = hit.highlights.single()
        assertEquals("needle", hit.snippet.substring(start, end))
    }

    @Test
    fun `a hit in a heading keeps the text after its marker, CRLF lines too`() {
        val hit = ContentSearch.find("intro\r\n## Plans for May\r\nmore", listOf("may"))!!
        assertEquals("Plans for May", hit.snippet)
    }
}
