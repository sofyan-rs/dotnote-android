package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class MathUnicodeTest {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = [
            "E=mc^2|E=mc²",
            "x^{n+1}|xⁿ⁺¹",
            "a_i + a_{j}|aᵢ + aⱼ",
            "\\alpha \\le \\beta|α ≤ β",
            "\\frac{1}{2}|1/2",
            "\\frac{a+b}{c}|(a+b)/c",
            "\\sqrt{x}|√x",
            "\\sqrt{x+1}|√(x+1)",
            "\\sqrt[3]{8}|∛8",
            "90^\\circ|90°",
            "\\sum_{i=1}^{n} i|∑ᵢ₌₁ⁿ i",
            "\\int_0^1 f(x)\\,dx|∫₀¹ f(x) dx",
            "x \\in \\mathbb|",
            "\\text{speed} = \\frac{d}{t}|speed = d/t",
            "\\left( a \\right)|( a )",
            "\\sin^2\\theta + \\cos^2\\theta = 1|sin²θ + cos²θ = 1",
            "\\lim_{x \\to \\infty}|",
        ],
    )
    fun `converts or gives up`(
        latex: String,
        expected: String?,
    ) {
        assertEquals(expected, MathUnicode.convert(latex))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "\\begin{matrix} a & b \\end{matrix}",
            "\\frac{1}{2",
            "x^{q}",
            "\\unknowncommand",
            "a}",
        ],
    )
    fun `what text can't show gives null`(latex: String) {
        assertNull(MathUnicode.convert(latex))
    }
}
