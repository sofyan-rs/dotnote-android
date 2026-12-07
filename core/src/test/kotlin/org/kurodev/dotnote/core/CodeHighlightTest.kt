package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CodeHighlightTest {
    /** The highlighted text of each token, with its kind. */
    private fun parts(
        code: String,
        language: String?,
    ) = CodeHighlight.tokens(code, language).map { code.substring(it.start, it.end) to it.kind }

    @Test
    fun `rust keywords strings and comments`() {
        val code = "fn greet(name: &str) -> String {\n    // say hi\n    format!(\"Hello, {name}!\")\n}"
        val result = parts(code, "rust")
        assertTrue("fn" to CodeTokenKind.Keyword in result)
        assertTrue("// say hi" to CodeTokenKind.Comment in result)
        assertTrue("\"Hello, {name}!\"" to CodeTokenKind.Str in result)
        assertTrue(result.none { it.first == "greet" })
    }

    @Test
    fun `rust lifetimes are not strings`() {
        assertTrue(parts("fn a<'a>(x: &'a str) {}", "rs").none { it.second == CodeTokenKind.Str })
    }

    @Test
    fun `python triple quotes and hash comments`() {
        val result = parts("def f():\n    \"\"\"Doc\nmore\"\"\"\n    return 42  # answer", "py")
        assertTrue("def" to CodeTokenKind.Keyword in result)
        assertTrue("\"\"\"Doc\nmore\"\"\"" to CodeTokenKind.Str in result)
        assertTrue("42" to CodeTokenKind.Number in result)
        assertTrue("# answer" to CodeTokenKind.Comment in result)
    }

    @Test
    fun `bash hash only starts a comment after a space`() {
        val result = parts("echo \$# # count", "bash")
        assertEquals(listOf("echo" to CodeTokenKind.Keyword, "# count" to CodeTokenKind.Comment), result)
    }

    @Test
    fun `sql keywords in any case`() {
        val result = parts("SELECT name FROM users -- all", "sql")
        assertEquals(
            listOf("SELECT" to CodeTokenKind.Keyword, "FROM" to CodeTokenKind.Keyword, "-- all" to CodeTokenKind.Comment),
            result,
        )
    }

    @Test
    fun `block comments and escaped quotes`() {
        val result = parts("val s = \"a\\\"b\" /* note */", "kotlin")
        assertTrue("\"a\\\"b\"" to CodeTokenKind.Str in result)
        assertTrue("/* note */" to CodeTokenKind.Comment in result)
    }

    @Test
    fun `numbers inside words are not numbers`() {
        assertTrue(parts("x2 = 3.14", "python").map { it.first } == listOf("3.14"))
    }

    @Test
    fun `unknown language only gets strings and numbers`() {
        val result = parts("if x == \"y\" then 1 // no", "brainfuck")
        assertEquals(listOf("\"y\"" to CodeTokenKind.Str, "1" to CodeTokenKind.Number), result)
    }

    @Test
    fun `info string picks the language`() {
        assertEquals(CodeHighlight.languageOf("rust"), CodeHighlight.languageOf("  RS title=x "))
        assertEquals(PLAIN, CodeHighlight.languageOf(null))
    }

    @Test
    fun `unclosed string ends at the line`() {
        val result = parts("let s = \"open\nnext", "js")
        assertEquals("\"open" to CodeTokenKind.Str, result.first { it.second == CodeTokenKind.Str })
    }
}
