/**
 * Light syntax highlighting for fenced code blocks: finds comments, strings, numbers and
 * keywords. A small scanner, not a parser: good enough to make code in a note readable,
 * the same way in Live mode and Preview.
 */
package org.kurodev.dotnote.core

enum class CodeTokenKind { Keyword, Str, Comment, Number }

/** [start] to [end] (exclusive) of the code is one [kind]. */
data class CodeToken(
    val start: Int,
    val end: Int,
    val kind: CodeTokenKind,
)

object CodeHighlight {
    /**
     * The highlighted parts of [code], in order, not overlapping. [language] is the fence's info
     * word (` ```kotlin `); an unknown or missing language only gets strings and numbers.
     */
    fun tokens(
        code: String,
        language: String?,
    ): List<CodeToken> = Scanner(code, languageOf(language)).scan()

    /** The language for a fence info string like "kotlin", "ts", "py", "Bash", "rust title=x". */
    internal fun languageOf(info: String?): Language {
        val name =
            info
                ?.trim()
                ?.substringBefore(' ')
                ?.lowercase()
                .orEmpty()
        return LANGUAGES.firstOrNull { name in it.names } ?: PLAIN
    }
}

internal class Language(
    val names: Set<String>,
    val keywords: Set<String>,
    val lineComments: List<String> = emptyList(),
    val blockComment: Pair<String, String>? = null,
    val quotes: String = "\"'",
    /** Python's `"""` and `'''` strings. */
    val tripleQuotes: Boolean = false,
    /** SQL keywords are written in any case. */
    val ignoreCase: Boolean = false,
)

private val C_LIKE_COMMENTS = listOf("//")
private val C_BLOCK = "/*" to "*/"

private fun words(text: String) = text.split(' ').filter { it.isNotEmpty() }.toSet()

internal val PLAIN = Language(names = emptySet(), keywords = emptySet())

private val LANGUAGES =
    listOf(
        Language(
            names = setOf("kotlin", "kt", "kts"),
            keywords =
                words(
                    "package import class interface object fun val var if else when for while do return break continue " +
                        "try catch finally throw in is as null true false this super private public protected internal " +
                        "override open abstract data sealed enum companion suspend inline const lateinit by where typealias",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
        ),
        Language(
            names = setOf("java"),
            keywords =
                words(
                    "package import class interface enum extends implements new return if else for while do switch case " +
                        "default break continue try catch finally throw throws null true false this super public private " +
                        "protected static final abstract void int long double float boolean char byte short var record",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
        ),
        Language(
            names = setOf("javascript", "js", "jsx", "typescript", "ts", "tsx", "mjs", "cjs"),
            keywords =
                words(
                    "import export from default function return const let var if else for while do switch case break " +
                        "continue new class extends try catch finally throw async await yield typeof instanceof in of " +
                        "null undefined true false this super interface type enum implements public private readonly as",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"'`",
        ),
        Language(
            names = setOf("python", "py"),
            keywords =
                words(
                    "def class return if elif else for while in not and or is import from as with try except finally " +
                        "raise pass break continue lambda yield None True False global nonlocal async await self",
                ),
            lineComments = listOf("#"),
            tripleQuotes = true,
        ),
        Language(
            names = setOf("rust", "rs"),
            keywords =
                words(
                    "fn let mut const static struct enum impl trait pub use mod crate self Self super match if else for " +
                        "while loop return break continue as in ref move async await where type unsafe dyn true false",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            // A ' starts a lifetime ('a) more often than a char, so only "..." are strings.
            quotes = "\"",
        ),
        Language(
            names = setOf("go", "golang"),
            keywords =
                words(
                    "package import func return var const type struct interface map chan go defer if else for range " +
                        "switch case default break continue select fallthrough goto nil true false",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"'`",
        ),
        Language(
            names = setOf("bash", "sh", "shell", "zsh", "console"),
            keywords =
                words(
                    "if then else elif fi for while until do done case esac function return in local export echo exit " +
                        "source cd sudo",
                ),
            lineComments = listOf("#"),
        ),
        Language(
            names = setOf("json", "jsonc"),
            keywords = words("true false null"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"",
        ),
        Language(
            names = setOf("sql", "sqlite", "postgres", "mysql"),
            keywords =
                words(
                    "select from where and or not insert into values update set delete create table drop alter index " +
                        "join left right inner outer on as group by order having limit offset distinct null is in like " +
                        "primary key foreign references default union all case when then else end exists",
                ),
            lineComments = listOf("--"),
            blockComment = C_BLOCK,
            ignoreCase = true,
        ),
    )

private class Scanner(
    private val code: String,
    private val language: Language,
) {
    private val tokens = mutableListOf<CodeToken>()
    private var i = 0

    fun scan(): List<CodeToken> {
        while (i < code.length) {
            if (comment() || string() || number() || word()) continue
            i++
        }
        return tokens
    }

    private fun add(
        start: Int,
        end: Int,
        kind: CodeTokenKind,
    ) {
        if (end > start) tokens += CodeToken(start, end, kind)
    }

    private fun comment(): Boolean {
        language.blockComment?.let { (open, close) ->
            if (code.startsWith(open, i)) {
                val end = code.indexOf(close, i + open.length).let { if (it < 0) code.length else it + close.length }
                add(i, end, CodeTokenKind.Comment)
                i = end
                return true
            }
        }
        for (marker in language.lineComments) {
            if (!code.startsWith(marker, i)) continue
            // `#` only starts a comment at the line start or after a space ($# and a#b are not comments).
            if (marker == "#" && i > 0 && !code[i - 1].isWhitespace()) continue
            val end = code.indexOf('\n', i).let { if (it < 0) code.length else it }
            add(i, end, CodeTokenKind.Comment)
            i = end
            return true
        }
        return false
    }

    private fun string(): Boolean {
        val quote = code[i]
        if (quote !in language.quotes) return false
        val start = i
        if (language.tripleQuotes) {
            val triple = "$quote$quote$quote"
            if (code.startsWith(triple, i)) {
                val end = code.indexOf(triple, i + 3).let { if (it < 0) code.length else it + 3 }
                add(start, end, CodeTokenKind.Str)
                i = end
                return true
            }
        }
        // Template strings (`...`) may span lines; other strings end at the line.
        val multiline = quote == '`'
        var j = i + 1
        while (j < code.length) {
            val c = code[j]
            if (c == '\\') {
                j += 2
                continue
            }
            if (c == quote) {
                j++
                break
            }
            if (c == '\n' && !multiline) break
            j++
        }
        val end = j.coerceAtMost(code.length)
        add(start, end, CodeTokenKind.Str)
        i = end
        return true
    }

    private fun number(): Boolean {
        if (!code[i].isDigit() || (i > 0 && isWordChar(code[i - 1]))) return false
        var j = i + 1
        while (j < code.length &&
            (code[j].isLetterOrDigit() || code[j] == '_' || (code[j] == '.' && j + 1 < code.length && code[j + 1].isDigit()))
        ) {
            j++
        }
        add(i, j, CodeTokenKind.Number)
        i = j
        return true
    }

    private fun word(): Boolean {
        if (!isWordStart(code[i])) return false
        var j = i + 1
        while (j < code.length && isWordChar(code[j])) j++
        val word = code.substring(i, j)
        val isKeyword = if (language.ignoreCase) word.lowercase() in language.keywords else word in language.keywords
        if (isKeyword) add(i, j, CodeTokenKind.Keyword)
        i = j
        return true
    }

    private fun isWordStart(c: Char) = c.isLetter() || c == '_' || c == '$'

    private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '_' || c == '$'
}
