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
        assertTrue("greet" to CodeTokenKind.Function in result)
        assertTrue("String" to CodeTokenKind.Type in result)
        assertTrue("format!" to CodeTokenKind.Function in result)
    }

    @Test
    fun `kotlin types functions literals and annotations`() {
        val result = parts("@Composable\nfun Greet(name: String) { println(null) }", "kt")
        assertTrue("@Composable" to CodeTokenKind.Type in result)
        assertTrue("fun" to CodeTokenKind.Keyword in result)
        assertTrue("Greet" to CodeTokenKind.Function in result)
        assertTrue("String" to CodeTokenKind.Type in result)
        assertTrue("println" to CodeTokenKind.Function in result)
        assertTrue("null" to CodeTokenKind.Literal in result)
    }

    @Test
    fun `typescript properties and builtin types`() {
        val result = parts("const n: number = user.age; user.save()", "ts")
        assertTrue("number" to CodeTokenKind.Type in result)
        assertTrue("age" to CodeTokenKind.Property in result)
        assertTrue("save" to CodeTokenKind.Function in result)
    }

    @Test
    fun `rust attributes and lifetimes`() {
        val result = parts("#[derive(Debug)]\nstruct P { x: i32, y: Option<u8> }", "rust")
        assertTrue("#[derive(Debug)]" to CodeTokenKind.Type in result)
        assertTrue("P" to CodeTokenKind.Type in result)
        assertTrue("i32" to CodeTokenKind.Type in result)
    }

    @Test
    fun `json keys are properties`() {
        val result = parts("{\"a\": \"b\", \"n\": 1, \"ok\": true}", "json")
        assertTrue("\"a\"" to CodeTokenKind.Property in result)
        assertTrue("\"b\"" to CodeTokenKind.Str in result)
        assertTrue("true" to CodeTokenKind.Literal in result)
    }

    @Test
    fun `yaml keys and comments`() {
        val result = parts("name: app\nitems:\n  - id: 1 # one\n", "yaml")
        assertTrue("name" to CodeTokenKind.Property in result)
        assertTrue("items" to CodeTokenKind.Property in result)
        assertTrue("id" to CodeTokenKind.Property in result)
        assertTrue("# one" to CodeTokenKind.Comment in result)
    }

    @Test
    fun `toml tables and keys`() {
        val result = parts("[package]\nname = \"x\"", "toml")
        assertTrue("[package]" to CodeTokenKind.Type in result)
        assertTrue("name" to CodeTokenKind.Property in result)
        assertTrue("\"x\"" to CodeTokenKind.Str in result)
    }

    @Test
    fun `html tags attributes and comments`() {
        val result = parts("<!-- hi --><a href=\"/x\" class='b'>t</a>", "html")
        assertTrue("<!-- hi -->" to CodeTokenKind.Comment in result)
        assertTrue("a" to CodeTokenKind.Tag in result)
        assertTrue("href" to CodeTokenKind.Property in result)
        assertTrue("\"/x\"" to CodeTokenKind.Str in result)
    }

    @Test
    fun `css selectors properties and colours`() {
        val result = parts(".card { color: #fff; margin: 4px !important; }", "css")
        assertTrue("card" to CodeTokenKind.Type in result)
        assertTrue("color" to CodeTokenKind.Property in result)
        assertTrue("#fff" to CodeTokenKind.Number in result)
        assertTrue("4px" to CodeTokenKind.Number in result)
        assertTrue("!important" to CodeTokenKind.Keyword in result)
    }

    @Test
    fun `c include and calls`() {
        val result = parts("#include <stdio.h>\nint main() { printf(\"x\"); }", "c")
        assertTrue("#include" to CodeTokenKind.Keyword in result)
        assertTrue("<stdio.h>" to CodeTokenKind.Str in result)
        assertTrue("int" to CodeTokenKind.Type in result)
        assertTrue("printf" to CodeTokenKind.Function in result)
    }

    @Test
    fun `diff lines`() {
        val code = "@@ -1 +1 @@\n-old\n+new\n same"
        val result = parts(code, "diff")
        assertTrue("-old" to CodeTokenKind.Removed in result)
        assertTrue("+new" to CodeTokenKind.Added in result)
        assertEquals(3, result.size)
    }

    @Test
    fun `ruby symbols and php variables`() {
        assertTrue(":ok" to CodeTokenKind.Literal in parts("x = :ok", "rb"))
        assertTrue("\$user" to CodeTokenKind.Property in parts("echo \$user;", "php"))
    }

    @Test
    fun `bash flags and commands`() {
        val result = parts("git commit -m \"x\" --amend", "sh")
        assertTrue("git" to CodeTokenKind.Function in result)
        assertTrue("-m" to CodeTokenKind.Property in result)
        assertTrue("--amend" to CodeTokenKind.Property in result)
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
