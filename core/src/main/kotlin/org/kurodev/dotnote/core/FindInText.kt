package org.kurodev.dotnote.core

/** Find in a note: where [query] occurs in the text. */
object FindInText {
    /** Start offsets of every non-overlapping, case-insensitive occurrence of [query]; none for an empty query. */
    fun matches(
        text: CharSequence,
        query: String,
    ): List<Int> {
        if (query.isEmpty()) return emptyList()
        val found = mutableListOf<Int>()
        var from = 0
        while (true) {
            val at = text.indexOf(query, from, ignoreCase = true)
            if (at < 0) break
            found += at
            from = at + query.length
        }
        return found
    }
}
