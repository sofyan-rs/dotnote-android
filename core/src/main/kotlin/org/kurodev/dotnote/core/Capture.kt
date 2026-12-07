package org.kurodev.dotnote.core

import java.net.URI

/**
 * Something to turn into a new note: text and images shared from another app, or nothing at all
 * (a quick "new note" from the launcher, a tile or a widget).
 */
data class Capture(
    /** A title the sender suggests (Android's `EXTRA_SUBJECT`), e.g. a web page's title. */
    val subject: String? = null,
    val text: String? = null,
    val images: List<Image> = emptyList(),
) {
    /** A shared image: its file name (with an extension) and its bytes. */
    class Image(
        val name: String,
        val bytes: ByteArray,
    )
}

/** Makes a [Capture] into a note: its file name, its text, and the file itself. */
object Captures {
    /** Longest title (in characters) taken from shared text, so file names stay readable. */
    const val MAX_TITLE = 60

    /** The title when nothing usable was shared, the same as a new note from the Files tab. */
    const val FALLBACK_TITLE = "Untitled"

    private val URL = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)

    /** A Markdown block marker at the start of a line: `# `, `> `, `- `, `* `, `1. `, `- [ ] `. */
    private val LINE_MARKER = Regex("""^\s*(#{1,6}\s+|>\s*|[-*+]\s+(\[[ xX]]\s+)?|\d+[.)]\s+)""")

    /**
     * Creates the note in [dir] with the capture's title, copies its images into `.img/` next to
     * it, and writes the text with the image links. Returns the new note's path.
     *
     * A file that isn't an image (by its extension) is left out instead of failing the capture.
     */
    fun save(
        fs: VaultFs,
        dir: VaultPath,
        capture: Capture,
    ): VaultPath {
        val path = FsOps.createFile(fs, dir, title(capture))
        val links =
            capture.images.mapNotNull { image ->
                try {
                    FsOps.importImage(fs, path, image.name, image.bytes)
                } catch (_: CoreError.NotAnImage) {
                    null
                }
            }
        // The heading follows the file name, which may have become "Title 2".
        fs.writeAtomic(path, text(Paths.noteTitle(path), capture, links).toByteArray())
        return path
    }

    /**
     * The note's title: the subject, else the first line of the text (a link becomes its host),
     * made safe as a file name. [FALLBACK_TITLE] when there is nothing usable.
     */
    fun title(capture: Capture): String {
        val raw = capture.subject?.takeIf { it.isNotBlank() } ?: firstLine(capture.text) ?: return FALLBACK_TITLE
        val line = Names.trim(raw)
        val source = if (URL.matches(line)) hostOf(line) ?: line else line
        return fileSafe(source.replace(LINE_MARKER, "")) ?: FALLBACK_TITLE
    }

    /**
     * The note's Markdown: a heading with [title], the shared text, then the [imageLinks].
     *
     * When the title came from the text's first line (no subject, not a link), that line becomes
     * the heading and isn't repeated below it.
     */
    fun text(
        title: String,
        capture: Capture,
        imageLinks: List<String>,
    ): String {
        var body =
            capture.text
                ?.replace("\r\n", "\n")
                ?.replace('\r', '\n')
                .orEmpty()
        val first = firstLine(body)
        if (capture.subject.isNullOrBlank() && first != null && !URL.matches(Names.trim(first))) {
            body = body.trimStart('\n').substringAfter('\n', "")
        }
        body = body.trim('\n').trimEnd()
        return buildString {
            append("# ").append(title).append('\n')
            if (body.isNotEmpty()) append('\n').append(body).append('\n')
            for (link in imageLinks) append('\n').append("![](").append(link).append(")\n")
        }
    }

    private fun firstLine(text: String?): String? = text?.lineSequence()?.firstOrNull { it.isNotBlank() }

    /** `https://www.example.com/a` → `example.com`. */
    private fun hostOf(url: String): String? =
        try {
            URI(url).host?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }

    /**
     * [raw] as a valid file name: characters a file name can't hold become spaces, runs of
     * whitespace become one space, leading dots go, and it's cut at [MAX_TITLE] characters.
     * Null if nothing valid is left (e.g. only symbols, or a reserved name like `CON`).
     */
    private fun fileSafe(raw: String): String? {
        val cleaned = StringBuilder()
        var index = 0
        var count = 0
        var pendingSpace = false
        while (index < raw.length && count < MAX_TITLE) {
            val codePoint = raw.codePointAt(index)
            index += Character.charCount(codePoint)
            val blank =
                Names.isWhitespace(codePoint) ||
                    Character.isISOControl(codePoint) ||
                    Names.INVALID_CHARS.any { it.code == codePoint }
            if (blank) {
                pendingSpace = cleaned.isNotEmpty()
                continue
            }
            if (codePoint == '.'.code && cleaned.isEmpty()) continue
            if (pendingSpace) {
                cleaned.append(' ')
                count++
                pendingSpace = false
            }
            cleaned.appendCodePoint(codePoint)
            count++
        }
        val name = cleaned.toString().trimEnd(' ', '.')
        return name.takeIf { Names.validateName(it) == null }
    }
}
