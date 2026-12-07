package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FindInTextTest {
    @Test
    fun `finds every occurrence ignoring case`() {
        assertEquals(listOf(0, 4, 8), FindInText.matches("Foo foo FOO", "foo"))
    }

    @Test
    fun `occurrences do not overlap`() {
        assertEquals(listOf(0, 2), FindInText.matches("aaaa", "aa"))
    }

    @Test
    fun `empty query or no hit gives nothing`() {
        assertEquals(emptyList<Int>(), FindInText.matches("abc", ""))
        assertEquals(emptyList<Int>(), FindInText.matches("abc", "z"))
    }
}
