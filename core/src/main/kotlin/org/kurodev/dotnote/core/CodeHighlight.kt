/**
 * Syntax highlighting for fenced code blocks: comments, strings, numbers, keywords, types,
 * functions, properties, tags and diff lines. A small scanner, not a parser: good enough to make
 * code in a note readable and colourful, the same way in Live mode and Preview.
 */
package org.kurodev.dotnote.core

import java.util.regex.Pattern

enum class CodeTokenKind {
    Keyword,
    Str,
    Comment,
    Number,

    /** `true`, `null`, constants (`MAX_SIZE`), symbols. */
    Literal,

    /** Type and class names, annotations, Rust attributes, TOML tables. */
    Type,

    /** Function and method names, macros. */
    Function,

    /** Object properties, JSON/YAML/TOML keys, CSS properties, HTML attributes, variables. */
    Property,

    /** HTML/XML tag names, CSS selectors. */
    Tag,

    /** A diff line that was added. */
    Added,

    /** A diff line that was removed. */
    Removed,
}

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

internal enum class Mode { Code, Markup, Css, Yaml, Toml, Diff, Markdown }

internal class Language(
    val names: Set<String>,
    val keywords: Set<String> = emptySet(),
    val literals: Set<String> = emptySet(),
    /** Built-in type names (`i32`, `string`); PascalCase names are types anyway when [semantic]. */
    val types: Set<String> = emptySet(),
    /** Built-in functions or commands. */
    val functions: Set<String> = emptySet(),
    val lineComments: List<String> = emptyList(),
    val blockComment: Pair<String, String>? = null,
    val quotes: String = "\"'",
    /** Python's triple-quoted strings. */
    val tripleQuotes: Boolean = false,
    /** SQL keywords are written in any case. */
    val ignoreCase: Boolean = false,
    val mode: Mode = Mode.Code,
    /** A programming language: types, constants, calls and properties are told apart. */
    val semantic: Boolean = false,
    /** `@Name` is an annotation or decorator. */
    val annotations: Boolean = false,
    /** A string followed by `:` is a key. */
    val keyStrings: Boolean = false,
    /** `$name` is a variable. */
    val dollarVars: Boolean = false,
    /** `@name` is an instance variable (Ruby). */
    val atVars: Boolean = false,
    /** `:name` is a symbol (Ruby). */
    val symbols: Boolean = false,
    /** `--flag` and `-f` are options (shell). */
    val flags: Boolean = false,
    /** `name!(...)` is a macro call (Rust). */
    val macros: Boolean = false,
    /** `#[derive(...)]` attributes (Rust). */
    val rustAttrs: Boolean = false,
    /** `#include <x>` (C family). */
    val preprocessor: Boolean = false,
    /** The word after one of these is a function name (`fun`, `def`). */
    val declFunctions: Set<String> = emptySet(),
    /** The word after one of these is a type name (`class`, `struct`). */
    val declTypes: Set<String> = emptySet(),
)

private val C_LIKE_COMMENTS = listOf("//")
private val C_BLOCK = "/*" to "*/"

private fun words(text: String) = text.split(' ').filter { it.isNotEmpty() }.toSet()

internal val PLAIN = Language(names = emptySet())

private val SQL_KEYWORDS =
    words(
        "select from where and or not insert into values update set delete create table drop alter index " +
            "join left right inner outer on as group by order having limit offset distinct null is in like " +
            "primary key foreign references default union all case when then else end exists",
    )

private val JS_KEYWORDS =
    words(
        "import export from default function return const let var if else for while do switch case break " +
            "continue new class extends try catch finally throw async await yield typeof instanceof in of " +
            "this super interface type enum implements public private protected readonly as static get set " +
            "declare namespace module abstract keyof satisfies is infer void delete with debugger package",
    )

private val LANGUAGES =
    listOf(
        Language(
            names = setOf("kotlin", "kt", "kts"),
            keywords =
                words(
                    "package import class interface object fun val var if else when for while do return break continue " +
                        "try catch finally throw in is as this super private public protected internal override open " +
                        "abstract data sealed enum companion suspend inline const lateinit by where typealias init " +
                        "constructor vararg crossinline noinline reified out tailrec external expect actual annotation " +
                        "operator infix get set field value",
                ),
            literals = words("null true false"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            tripleQuotes = true,
            semantic = true,
            annotations = true,
            declFunctions = words("fun"),
            declTypes = words("class interface object typealias"),
        ),
        Language(
            names = setOf("java"),
            keywords =
                words(
                    "package import class interface enum extends implements new return if else for while do switch case " +
                        "default break continue try catch finally throw throws this super public private protected static " +
                        "final abstract synchronized volatile transient native instanceof var record sealed permits yield " +
                        "assert void",
                ),
            literals = words("null true false"),
            types = words("int long double float boolean char byte short"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            tripleQuotes = true,
            semantic = true,
            annotations = true,
            declTypes = words("class interface enum record"),
        ),
        Language(
            names = setOf("javascript", "js", "jsx", "mjs", "cjs"),
            keywords = JS_KEYWORDS,
            literals = words("null undefined true false NaN Infinity"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"'`",
            semantic = true,
            annotations = true,
            declFunctions = words("function"),
            declTypes = words("class interface enum"),
        ),
        Language(
            names = setOf("typescript", "ts", "tsx"),
            keywords = JS_KEYWORDS,
            literals = words("null undefined true false NaN Infinity"),
            types = words("string number boolean any never unknown object symbol bigint"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"'`",
            semantic = true,
            annotations = true,
            declFunctions = words("function"),
            declTypes = words("class interface enum type namespace"),
        ),
        Language(
            names = setOf("python", "py"),
            keywords =
                words(
                    "def class return if elif else for while in not and or is import from as with try except finally " +
                        "raise pass break continue lambda yield global nonlocal async await del assert self cls",
                ),
            literals = words("None True False"),
            types = words("int str float bool list dict set tuple bytes object type"),
            lineComments = listOf("#"),
            tripleQuotes = true,
            semantic = true,
            annotations = true,
            declFunctions = words("def"),
            declTypes = words("class"),
        ),
        Language(
            names = setOf("rust", "rs"),
            keywords =
                words(
                    "fn let mut const static struct enum impl trait pub use mod crate self Self super match if else for " +
                        "while loop return break continue as in ref move async await where type unsafe dyn union extern",
                ),
            literals = words("true false Some None Ok Err"),
            types = words("i8 i16 i32 i64 i128 isize u8 u16 u32 u64 u128 usize f32 f64 bool char str"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            // A ' starts a lifetime ('a) more often than a char, so only "..." are strings.
            quotes = "\"",
            semantic = true,
            macros = true,
            rustAttrs = true,
            declFunctions = words("fn"),
            declTypes = words("struct enum trait type union"),
        ),
        Language(
            names = setOf("go", "golang"),
            keywords =
                words(
                    "package import func return var const type struct interface map chan go defer if else for range " +
                        "switch case default break continue select fallthrough goto",
                ),
            literals = words("nil true false iota"),
            types =
                words(
                    "int int8 int16 int32 int64 uint uint8 uint16 uint32 uint64 uintptr float32 float64 string bool " +
                        "byte rune error any",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"'`",
            semantic = true,
            declFunctions = words("func"),
            declTypes = words("type"),
        ),
        Language(
            names = setOf("c", "h"),
            keywords =
                words(
                    "if else for while do switch case default break continue return goto typedef struct union enum " +
                        "sizeof static extern const volatile register inline auto restrict",
                ),
            literals = words("NULL true false"),
            types =
                words(
                    "int char short long float double void unsigned signed size_t bool uint8_t uint16_t uint32_t " +
                        "uint64_t int8_t int16_t int32_t int64_t FILE",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            semantic = true,
            preprocessor = true,
            declTypes = words("struct union enum"),
        ),
        Language(
            names = setOf("cpp", "cc", "cxx", "hpp", "hh", "c++"),
            keywords =
                words(
                    "if else for while do switch case default break continue return goto typedef struct union enum " +
                        "sizeof static extern const volatile inline auto class namespace template typename using new " +
                        "delete public private protected virtual override final constexpr this try catch throw operator " +
                        "explicit friend mutable noexcept static_cast dynamic_cast reinterpret_cast const_cast decltype",
                ),
            literals = words("NULL nullptr true false"),
            types =
                words(
                    "int char short long float double void unsigned signed size_t bool uint8_t uint16_t uint32_t " +
                        "uint64_t int8_t int16_t int32_t int64_t string vector map",
                ),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            semantic = true,
            preprocessor = true,
            declTypes = words("struct union enum class namespace"),
        ),
        Language(
            names = setOf("csharp", "cs", "c#"),
            keywords =
                words(
                    "using namespace class struct interface enum public private protected internal static readonly " +
                        "const virtual override abstract sealed async await new return if else for foreach while do " +
                        "switch case default break continue try catch finally throw var in is as this base get set " +
                        "partial record void out ref params yield lock typeof delegate event",
                ),
            literals = words("null true false"),
            types = words("int long string bool double float decimal char byte object dynamic"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            tripleQuotes = true,
            semantic = true,
            declTypes = words("class struct interface enum record"),
        ),
        Language(
            names = setOf("php"),
            keywords =
                words(
                    "function class interface trait extends implements public private protected static final abstract " +
                        "namespace use new return if else elseif for foreach while do switch case default break " +
                        "continue try catch finally throw echo print isset empty unset array fn match as instanceof " +
                        "const global yield require require_once include include_once",
                ),
            literals = words("true false null TRUE FALSE NULL"),
            types = words("int string bool float array object mixed void self parent"),
            lineComments = listOf("//", "#"),
            blockComment = C_BLOCK,
            semantic = true,
            dollarVars = true,
            declFunctions = words("function"),
            declTypes = words("class interface trait"),
        ),
        Language(
            names = setOf("ruby", "rb"),
            keywords =
                words(
                    "def class module end if elsif else unless case when while until for in do begin rescue ensure " +
                        "raise return yield break next redo retry self super then and or not alias undef lambda proc " +
                        "require require_relative include extend attr_accessor attr_reader attr_writer private " +
                        "public protected puts",
                ),
            literals = words("true false nil"),
            lineComments = listOf("#"),
            quotes = "\"'`",
            semantic = true,
            atVars = true,
            symbols = true,
            declFunctions = words("def"),
            declTypes = words("class module"),
        ),
        Language(
            names = setOf("swift"),
            keywords =
                words(
                    "import class struct enum protocol extension func var let if else guard switch case default for " +
                        "while repeat in return break continue throw throws try catch defer do init deinit self super " +
                        "static public private internal fileprivate open final override lazy weak unowned mutating " +
                        "inout is as where async await typealias subscript associatedtype some any",
                ),
            literals = words("true false nil"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            tripleQuotes = true,
            semantic = true,
            annotations = true,
            declFunctions = words("func"),
            declTypes = words("class struct enum protocol extension typealias"),
        ),
        Language(
            names = setOf("dart"),
            keywords =
                words(
                    "import export library part class abstract extends implements with mixin enum typedef extension " +
                        "on static final const var late required factory get set if else for while do switch case " +
                        "default break continue return try catch finally throw rethrow new async await yield sync is " +
                        "as in this super void dynamic covariant external operator",
                ),
            literals = words("true false null"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            tripleQuotes = true,
            semantic = true,
            annotations = true,
            declTypes = words("class mixin enum typedef extension"),
        ),
        Language(
            names = setOf("bash", "sh", "shell", "zsh", "console"),
            keywords =
                words(
                    "if then else elif fi for while until do done case esac function return in local export echo exit " +
                        "source cd sudo",
                ),
            functions =
                words(
                    "git npm npx yarn pnpm docker kubectl pip python python3 node cargo make cat ls grep sed awk curl " +
                        "wget chmod chown mkdir rm cp mv touch kill ssh scp tar find xargs brew apt gradle adb",
                ),
            lineComments = listOf("#"),
            dollarVars = true,
            flags = true,
        ),
        Language(
            names = setOf("json", "jsonc"),
            literals = words("true false null"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            quotes = "\"",
            keyStrings = true,
        ),
        Language(
            names = setOf("yaml", "yml"),
            literals = words("true false null yes no on off True False Null"),
            lineComments = listOf("#"),
            mode = Mode.Yaml,
            keyStrings = true,
        ),
        Language(
            names = setOf("toml"),
            literals = words("true false"),
            lineComments = listOf("#"),
            tripleQuotes = true,
            mode = Mode.Toml,
        ),
        Language(
            names = setOf("html", "htm", "xhtml", "xml", "svg", "xaml", "plist"),
            mode = Mode.Markup,
        ),
        Language(
            names = setOf("css"),
            blockComment = C_BLOCK,
            mode = Mode.Css,
        ),
        Language(
            names = setOf("scss", "less", "sass"),
            lineComments = C_LIKE_COMMENTS,
            blockComment = C_BLOCK,
            mode = Mode.Css,
        ),
        Language(
            names = setOf("sql", "sqlite", "postgres", "mysql"),
            keywords = SQL_KEYWORDS,
            lineComments = listOf("--"),
            blockComment = C_BLOCK,
            ignoreCase = true,
        ),
        Language(names = setOf("diff", "patch"), mode = Mode.Diff),
        Language(names = setOf("markdown", "md"), mode = Mode.Markdown),
    )

private val YAML_KEY =
    Pattern.compile("[ \\t]*(?:-[ \\t]+)*([^\\s#:'\"\\[\\]{},&*!|>%@`-][^:#\\n]*?)[ \\t]*:(?=[ \\t]|\\r?\\n|\\z)")
private val TOML_KEY =
    Pattern.compile("[ \\t]*(\\[\\[?[^\\]\\n]+\\]\\]?|[A-Za-z0-9_.\\-]+(?=[ \\t]*=))")

private class Scanner(
    private val code: String,
    private val language: Language,
) {
    private val tokens = mutableListOf<CodeToken>()
    private var i = 0
    private var braces = 0
    private var declKind: CodeTokenKind? = null
    private var declEnd = 0

    fun scan(): List<CodeToken> {
        when (language.mode) {
            Mode.Markup -> markup()
            Mode.Diff -> diff()
            Mode.Markdown -> markdown()
            else -> source()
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

    // ---- Source code ------------------------------------------------------------------------

    private fun source() {
        while (i < code.length) {
            if (isLineStart() && lineKey()) continue
            if (comment() || string() || annotation() || color() || flag() || number() || word()) continue
            if (language.mode == Mode.Css) {
                if (code[i] == '{') {
                    braces++
                } else if (code[i] == '}' && braces > 0) {
                    braces--
                }
            }
            i++
        }
    }

    private fun isLineStart() = i == 0 || code[i - 1] == '\n'

    private fun nextNonSpace(from: Int): Char {
        var j = from
        while (j < code.length && (code[j] == ' ' || code[j] == '\t')) j++
        return if (j < code.length) code[j] else '\u0000'
    }

    /** YAML `key:` and TOML `key =` / `[table]` at the start of a line. */
    private fun lineKey(): Boolean {
        val pattern =
            when (language.mode) {
                Mode.Yaml -> YAML_KEY
                Mode.Toml -> TOML_KEY
                else -> return false
            }
        val m = pattern.matcher(code).region(i, code.length)
        if (!m.lookingAt()) return false
        val kind = if (code[m.start(1)] == '[') CodeTokenKind.Type else CodeTokenKind.Property
        add(m.start(1), m.end(1), kind)
        i = m.end(1)
        return true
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
        val isKey = language.keyStrings && nextNonSpace(end) == ':'
        add(start, end, if (isKey) CodeTokenKind.Property else CodeTokenKind.Str)
        i = end
        return true
    }

    /** `@Annotation`, `#[attr]`, `#include`, `:symbol`, `@ivar`, CSS `@media` and `!important`. */
    private fun annotation(): Boolean {
        val c = code[i]
        val next = if (i + 1 < code.length) code[i + 1] else '\u0000'
        val css = language.mode == Mode.Css
        when {
            c == '@' && next.isLetter() && (language.annotations || css) -> {
                var j = i + 1
                while (j < code.length && (isWordChar(code[j]) || code[j] == '.' || (css && code[j] == '-'))) j++
                add(i, j, if (css) CodeTokenKind.Keyword else CodeTokenKind.Type)
                i = j
            }
            c == '@' && language.atVars && (next.isLetter() || next == '_' || next == '@') -> {
                var j = i + 1
                while (j < code.length && (code[j] == '@' || isWordChar(code[j]))) j++
                add(i, j, CodeTokenKind.Property)
                i = j
            }
            c == '!' && css && code.startsWith("important", i + 1) -> {
                add(i, i + "!important".length, CodeTokenKind.Keyword)
                i += "!important".length
            }
            c == '#' && language.rustAttrs && (next == '[' || next == '!') -> {
                val lineEnd = code.indexOf('\n', i).let { if (it < 0) code.length else it }
                val close = code.indexOf(']', i).let { if (it < 0 || it > lineEnd) lineEnd - 1 else it }
                add(i, close + 1, CodeTokenKind.Type)
                i = close + 1
            }
            c == '#' && language.preprocessor && next.isLetter() && onlyBlankBefore(i) -> directive()
            c == ':' && language.symbols && next.isLetter() &&
                (i == 0 || (!isWordChar(code[i - 1]) && code[i - 1] != ':')) -> {
                var j = i + 1
                while (j < code.length && isWordChar(code[j])) j++
                add(i, j, CodeTokenKind.Literal)
                i = j
            }
            else -> return false
        }
        return true
    }

    private fun onlyBlankBefore(index: Int): Boolean {
        var j = index - 1
        while (j >= 0 && code[j] != '\n') {
            if (!code[j].isWhitespace()) return false
            j--
        }
        return true
    }

    /** `#include <stdio.h>`: the directive is a keyword, the `<...>` a string. */
    private fun directive() {
        var j = i + 1
        while (j < code.length && code[j].isLetter()) j++
        add(i, j, CodeTokenKind.Keyword)
        val name = code.substring(i + 1, j)
        i = j
        if (name == "include" || name == "import") {
            var k = j
            while (k < code.length && (code[k] == ' ' || code[k] == '\t')) k++
            if (k < code.length && code[k] == '<') {
                val close = code.indexOf('>', k)
                val lineEnd = code.indexOf('\n', k).let { if (it < 0) code.length else it }
                if (close in 0 until lineEnd) {
                    add(k, close + 1, CodeTokenKind.Str)
                    i = close + 1
                }
            }
        }
    }

    /** CSS colours: `#fff`, `#1a2b3c` (inside a rule). */
    private fun color(): Boolean {
        if (code[i] != '#' || language.mode != Mode.Css || braces == 0) return false
        if (i > 0 && isWordChar(code[i - 1])) return false
        var j = i + 1
        while (j < code.length && (code[j].isDigit() || code[j].lowercaseChar() in 'a'..'f')) j++
        if (j - i - 1 !in 3..8 || (j < code.length && isWordChar(code[j]))) return false
        add(i, j, CodeTokenKind.Number)
        i = j
        return true
    }

    /** Shell options: `--force`, `-rf`. */
    private fun flag(): Boolean {
        if (!language.flags || code[i] != '-') return false
        if (i > 0 && !code[i - 1].isWhitespace()) return false
        val next = if (i + 1 < code.length) code[i + 1] else '\u0000'
        if (!next.isLetter() && next != '-') return false
        var j = i + 1
        while (j < code.length && (code[j].isLetterOrDigit() || code[j] == '-' || code[j] == '_')) j++
        add(i, j, CodeTokenKind.Property)
        i = j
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
        if (!isWordStart(i)) return false
        var j = i + 1
        while (j < code.length && isWordChar(code[j])) j++
        val word = code.substring(i, j)
        val lookup = if (language.ignoreCase) word.lowercase() else word
        val afterDot = i > 0 && code[i - 1] == '.' && !(i > 1 && code[i - 2] == '.')
        val declared = declKind != null && declEnd <= i && code.substring(declEnd, i).isBlank()
        val called = j < code.length && code[j] == '('
        var end = j
        val kind: CodeTokenKind? =
            when {
                language.mode == Mode.Css -> cssKind(word, j)
                afterDot && language.semantic -> if (called) CodeTokenKind.Function else CodeTokenKind.Property
                lookup in language.keywords -> CodeTokenKind.Keyword
                lookup in language.literals -> CodeTokenKind.Literal
                declared -> declKind
                lookup in language.types -> CodeTokenKind.Type
                lookup in language.functions -> CodeTokenKind.Function
                language.dollarVars && word.length > 1 && word[0] == '$' -> CodeTokenKind.Property
                !language.semantic -> null
                language.macros && j < code.length && code[j] == '!' && nextNonSpace(j + 1) in "([{" -> {
                    end = j + 1
                    CodeTokenKind.Function
                }
                word.length == 1 && word[0].isUpperCase() -> CodeTokenKind.Type
                isPascalCase(word) -> CodeTokenKind.Type
                isAllCaps(word) -> CodeTokenKind.Literal
                called -> CodeTokenKind.Function
                else -> null
            }
        declKind =
            if (kind == CodeTokenKind.Keyword) {
                when (lookup) {
                    in language.declFunctions -> CodeTokenKind.Function
                    in language.declTypes -> CodeTokenKind.Type
                    else -> null
                }
            } else {
                null
            }
        declEnd = j
        if (kind != null) add(i, end, kind)
        i = end
        return true
    }

    private fun cssKind(
        word: String,
        end: Int,
    ): CodeTokenKind? {
        val prev = if (i > 0) code[i - 1] else ' '
        val next = nextNonSpace(end)
        return when {
            word.startsWith("--") -> CodeTokenKind.Property
            braces == 0 ->
                when (prev) {
                    '.', '#' -> CodeTokenKind.Type
                    ':' -> CodeTokenKind.Keyword
                    else -> CodeTokenKind.Tag
                }
            next == ':' && prev != ':' -> CodeTokenKind.Property
            end < code.length && code[end] == '(' -> CodeTokenKind.Function
            else -> null
        }
    }

    private fun isPascalCase(word: String) = word[0].isUpperCase() && word.length > 1 && word.any { it.isLowerCase() }

    private fun isAllCaps(word: String) =
        word.length >= 2 && word[0].isUpperCase() && word.all { it.isUpperCase() || it.isDigit() || it == '_' }

    private fun isWordStart(index: Int): Boolean {
        val c = code[index]
        if (c.isLetter() || c == '_' || c == '$') return true
        // CSS: `-webkit-box`, `--var`.
        return language.mode == Mode.Css && c == '-' && index + 1 < code.length && (code[index + 1].isLetter() || code[index + 1] == '-')
    }

    private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '_' || c == '$' || (c == '-' && language.mode == Mode.Css)

    // ---- HTML / XML -------------------------------------------------------------------------

    private fun markup() {
        while (i < code.length) {
            val c = code[i]
            val next = if (i + 1 < code.length) code[i + 1] else '\u0000'
            when {
                code.startsWith("<!--", i) -> {
                    val end = code.indexOf("-->", i + 4).let { if (it < 0) code.length else it + 3 }
                    add(i, end, CodeTokenKind.Comment)
                    i = end
                }
                c == '<' && (next.isLetter() || next == '/' || next == '!' || next == '?') -> tag()
                c == '&' && entityEnd() > 0 -> {
                    val end = entityEnd()
                    add(i, end, CodeTokenKind.Literal)
                    i = end
                }
                else -> i++
            }
        }
    }

    private fun entityEnd(): Int {
        var j = i + 1
        while (j < code.length && j - i < 10 && (code[j].isLetterOrDigit() || code[j] == '#')) j++
        return if (j > i + 1 && j < code.length && code[j] == ';') j + 1 else -1
    }

    private fun tag() {
        var j = i + 1
        while (j < code.length && (code[j] == '/' || code[j] == '!' || code[j] == '?')) j++
        val nameStart = j
        while (j < code.length && (code[j].isLetterOrDigit() || code[j] in "-_:.")) j++
        add(nameStart, j, CodeTokenKind.Tag)
        while (j < code.length && code[j] != '>') {
            val c = code[j]
            when {
                c == '"' || c == '\'' -> {
                    val close = code.indexOf(c, j + 1).let { if (it < 0) code.length else it + 1 }
                    add(j, close, CodeTokenKind.Str)
                    j = close
                }
                c.isLetter() || c == '@' || c == ':' || c == '_' -> {
                    val start = j
                    while (j < code.length && (code[j].isLetterOrDigit() || code[j] in "-_:.@")) j++
                    add(start, j, CodeTokenKind.Property)
                }
                else -> j++
            }
        }
        i = (j + 1).coerceAtMost(code.length)
    }

    // ---- Diff and Markdown (line by line) ---------------------------------------------------

    private inline fun eachLine(action: (start: Int, end: Int) -> Unit) {
        var start = 0
        while (start <= code.length) {
            val end = code.indexOf('\n', start).let { if (it < 0) code.length else it }
            action(start, end)
            start = end + 1
        }
    }

    private fun diff() =
        eachLine { start, end ->
            val line = code.substring(start, end)
            val kind =
                when {
                    line.startsWith("+++") || line.startsWith("---") ||
                        line.startsWith("diff ") || line.startsWith("index ") -> CodeTokenKind.Keyword
                    line.startsWith("@@") -> CodeTokenKind.Function
                    line.startsWith("+") -> CodeTokenKind.Added
                    line.startsWith("-") -> CodeTokenKind.Removed
                    else -> null
                }
            if (kind != null) add(start, end, kind)
        }

    private fun markdown() {
        var fenced = false
        eachLine { start, end ->
            val line = code.substring(start, end)
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("```") || trimmed.startsWith("~~~") -> {
                    fenced = !fenced
                    add(start, end, CodeTokenKind.Comment)
                }
                fenced -> Unit
                trimmed.startsWith("#") && trimmed.trimStart('#').startsWith(' ') -> add(start, end, CodeTokenKind.Keyword)
                trimmed.startsWith(">") -> add(start, end, CodeTokenKind.Comment)
                else -> inlineCode(start, end)
            }
        }
    }

    private fun inlineCode(
        start: Int,
        end: Int,
    ) {
        var k = start
        while (k < end) {
            if (code[k] != '`') {
                k++
                continue
            }
            val close = code.indexOf('`', k + 1)
            if (close < 0 || close >= end) break
            add(k, close + 1, CodeTokenKind.Str)
            k = close + 1
        }
    }
}
