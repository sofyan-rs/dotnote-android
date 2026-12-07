package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.kurodev.dotnote.core.MathText.Formula

class MathTextTest {
    private fun m(index: Int) = MathText.marker(index)

    @Test
    fun `inline formulas become markers, backslashes and underscores kept in the formula`() {
        val extracted = MathText.extract("Energy \$E = mc^2\$ and \$\\frac{a_1}{b}\$.")
        assertEquals("Energy ${m(0)} and ${m(1)}.", extracted.text)
        assertEquals(listOf(Formula("E = mc^2", false), Formula("\\frac{a_1}{b}", false)), extracted.formulas)
    }

    @Test
    fun `dollar amounts and escaped dollars are not math`() {
        val text = "It costs $5 and $10, or \\$3 today. A lone $ sign."
        assertEquals(MathText.Extracted(text, emptyList()), MathText.extract(text))
        assertEquals(emptyList<Formula>(), MathText.extract("from $ 5 to 6 $").formulas)
    }

    @Test
    fun `a block on one line or over several becomes one marker line`() {
        val one = MathText.extract("Before\n$$ x^2 $$\nAfter")
        assertEquals("Before\n${m(0)}\nAfter", one.text)
        assertEquals(listOf(Formula("x^2", true)), one.formulas)

        val many = MathText.extract("$$\n\\int_0^1 x\\,dx\n= \\frac{1}{2}\n$$\nend")
        // One marker line and empty lines for the rest: line numbers don't move.
        assertEquals("${m(0)}\n\n\n\nend", many.text)
        assertEquals(listOf(Formula("\\int_0^1 x\\,dx\n= \\frac{1}{2}", true)), many.formulas)
    }

    @Test
    fun `an unclosed block stays text`() {
        val text = "$$ not closed\nstill text"
        assertEquals(emptyList<Formula>(), MathText.extract(text).formulas)
        assertEquals(text, MathText.extract(text).text)
    }

    @Test
    fun `code is left alone`() {
        val text = "Use `\$x\$` here\n```\n\$y\$\n$$ z $$\n```\nbut \$w\$"
        val extracted = MathText.extract(text)
        assertEquals("Use `\$x\$` here\n```\n\$y\$\n$$ z $$\n```\nbut ${m(0)}", extracted.text)
        assertEquals(listOf(Formula("w", false)), extracted.formulas)
    }

    @Test
    fun `offsets map back to the same line of the original`() {
        val original = "$$\na\nb\n$$\n- [ ] task \$x\$ here"
        val extracted = MathText.extract(original).text
        val task = extracted.indexOf("- [ ]")
        assertEquals(original.indexOf("- [ ]"), MathText.originalOffset(extracted, original, task))
        assertEquals(original.length, MathText.originalOffset(extracted, original, extracted.length))
    }

    @Test
    fun `markers are found again`() {
        val match = MathText.MARKER.find("a ${m(12)} b")!!
        assertEquals("12", match.groupValues[1])
    }
}
