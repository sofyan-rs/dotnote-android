package org.kurodev.dotnote.core

/**
 * Searching inside notes: which notes contain every word of a query (letter case ignored, in any
 * order), how often, and a one-line snippet around the first hit with the words to highlight.
 */
object ContentSearch {
    /** Longest snippet (in characters) before it's cut around the hit with "…". */
    const val SNIPPET_LENGTH = 90

    /** How much text to keep before the hit when a long line is cut. */
    private const val CONTEXT_BEFORE = 24

    /** A Markdown block marker at the start of a line: `## `, `> `, `- `, `1. `, `- [x] `. */
    private val LINE_MARKER = Regex("""^(#{1,6}\s+|>\s*|[-*+]\s+(\[[ xX]]\s+)?|\d+[.)]\s+)""")

    /** What [find] found in one note. */
    data class Hit(
        /** How many times the words occur in the note, for ranking. */
        val count: Int,
        /** Where the first hit is in the note's text, and how long the word found there is. */
        val offset: Int,
        val length: Int,
        /** The line of the first hit, cleaned up and cut to [SNIPPET_LENGTH]. */
        val snippet: String,
        /** The words' places in [snippet], as start/end pairs, in order and not overlapping. */
        val highlights: List<Pair<Int, Int>>,
    )

    /** The words of [query]: split at whitespace, without repeats (case ignored). */
    fun terms(query: String): List<String> =
        query
            .trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    /** Where [text] contains every one of [terms], or null if one is missing (or there are none). */
    fun find(
        text: String,
        terms: List<String>,
    ): Hit? {
        if (terms.isEmpty()) return null
        var first = Int.MAX_VALUE
        var firstLength = 0
        var count = 0
        for (term in terms) {
            var index = text.indexOf(term, ignoreCase = true)
            if (index < 0) return null
            if (index < first || (index == first && term.length > firstLength)) {
                first = index
                firstLength = term.length
            }
            while (index >= 0) {
                count++
                index = text.indexOf(term, index + term.length, ignoreCase = true)
            }
        }
        val (snippet, highlights) = snippet(text, first, terms)
        return Hit(count, first, firstLength, snippet, highlights)
    }

    /** The line around [offset], without its block marker, cut to fit; and where [terms] are in it. */
    private fun snippet(
        text: String,
        offset: Int,
        terms: List<String>,
    ): Pair<String, List<Pair<Int, Int>>> {
        val start = text.lastIndexOf('\n', offset - 1) + 1
        val end = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        var line = text.substring(start, end).trimEnd('\r')
        var hit = offset - start
        // Indentation and a "- [ ] " in front only take room.
        val indent = line.length - line.trimStart().length
        line = line.substring(indent)
        hit -= indent
        LINE_MARKER.find(line)?.let { marker ->
            if (hit >= marker.range.last + 1) {
                line = line.substring(marker.range.last + 1)
                hit -= marker.range.last + 1
            }
        }
        if (line.length > SNIPPET_LENGTH) {
            val from = (hit - CONTEXT_BEFORE).coerceIn(0, line.length - SNIPPET_LENGTH)
            val to = from + SNIPPET_LENGTH
            line = (if (from > 0) "…" else "") + line.substring(from, to).trim() + (if (to < line.length) "…" else "")
        }
        return line to highlights(line, terms)
    }

    /** Every place a term occurs in [line], merged where they touch or overlap. */
    private fun highlights(
        line: String,
        terms: List<String>,
    ): List<Pair<Int, Int>> {
        val ranges = mutableListOf<Pair<Int, Int>>()
        for (term in terms) {
            var index = line.indexOf(term, ignoreCase = true)
            while (index >= 0) {
                ranges += index to index + term.length
                index = line.indexOf(term, index + term.length, ignoreCase = true)
            }
        }
        val merged = mutableListOf<Pair<Int, Int>>()
        for (range in ranges.sortedBy { it.first }) {
            val last = merged.lastOrNull()
            if (last != null && range.first <= last.second) {
                merged[merged.lastIndex] = last.first to maxOf(last.second, range.second)
            } else {
                merged += range
            }
        }
        return merged
    }
}
