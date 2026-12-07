/**
 * The search screen's logic: note names that contain the query (letter case ignored), in
 * natural order, with where the match is so the screen can highlight it; and notes whose text
 * contains every word of it (see [ContentSearch]), with a snippet.
 */
package org.kurodev.dotnote.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.core.ContentSearch
import org.kurodev.dotnote.core.NaturalOrder
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.Search
import org.kurodev.dotnote.core.VaultNode
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.vault.VaultStore
import java.util.concurrent.ConcurrentHashMap

/** One search result. */
data class SearchMatch(
    val path: VaultPath,
    val title: String,
    /** The matched part of [title] (start until end), for highlighting. Empty for no query. */
    val matchStart: Int,
    val matchEnd: Int,
    /** The folder, like "/Projects/Archive" ("/" for the vault root). */
    val folder: String,
    val isLocked: Boolean,
)

/** A note whose text contains the query: its title and folder, and the snippet around the first hit. */
data class ContentMatch(
    val path: VaultPath,
    val title: String,
    val folder: String,
    val snippet: String,
    /** The query's words in [snippet], as start/end pairs. */
    val highlights: List<Pair<Int, Int>>,
    /** The first hit in the note's text (with `\n` line endings, as the editor has it). */
    val offset: Int,
    val length: Int,
)

class SearchViewModel(
    private val vaultStore: VaultStore,
) : ViewModel() {
    val state = vaultStore.state

    /** Notes whose name contains [query]. */
    fun matches(query: String): List<SearchMatch> {
        val root = vaultStore.state.value.root ?: return emptyList()
        val needle = query.trim()
        return Search
            .filterFiles(Search.flattenFiles(root), needle)
            .map { node ->
                val title = Paths.noteTitle(node.path)
                val start = if (needle.isEmpty()) -1 else title.indexOf(needle, ignoreCase = true)
                SearchMatch(
                    path = node.path,
                    title = title,
                    matchStart = maxOf(start, 0),
                    matchEnd = if (start < 0) 0 else start + needle.length,
                    folder = "/" + (node.path.parent?.value ?: ""),
                    isLocked = NoteNames.isLockedNote(node.path),
                )
            }.sortedWith(compareBy(NaturalOrder) { it.title })
    }

    /**
     * Note texts already read, by path, with the file's change time they were read at. Concurrent:
     * a new search can start (on IO) before the cancelled one has stopped.
     */
    private val texts = ConcurrentHashMap<VaultPath, Pair<Long, String>>()

    /**
     * Notes whose text contains every word of [query], most hits first, then the newest; at most
     * [MAX_CONTENT_MATCHES]. Notes in [except] (already shown as name matches) and locked notes
     * are left out. Reads each note once and again only after it changed; runs on IO.
     */
    suspend fun contentMatches(
        query: String,
        except: Set<VaultPath>,
    ): List<ContentMatch> =
        withContext(Dispatchers.IO) {
            val terms = ContentSearch.terms(query)
            val root = vaultStore.state.value.root
            val fs = vaultStore.fs
            if (terms.isEmpty() || root == null || fs == null) return@withContext emptyList()
            Search
                .flattenFiles(root)
                .filter { NoteNames.isNote(it.path) && !NoteNames.isLockedNote(it.path) && it.path !in except }
                .mapNotNull { node ->
                    ensureActive() // a newer query cancelled this one
                    // `\n` endings, like the editor's buffer, so a hit's offset points at the same text there.
                    val text =
                        textOf(node.path, node.lastModified) { fs.read(node.path).decodeToString().replace("\r\n", "\n") }
                            ?: return@mapNotNull null
                    ContentSearch.find(text, terms)?.let { hit -> node to hit }
                }.sortedWith(
                    compareByDescending<Pair<VaultNode, ContentSearch.Hit>> { it.second.count }.thenByDescending { it.first.lastModified },
                ).take(MAX_CONTENT_MATCHES)
                .map { (node, hit) ->
                    ContentMatch(
                        path = node.path,
                        title = Paths.noteTitle(node.path),
                        folder = "/" + (node.path.parent?.value ?: ""),
                        snippet = hit.snippet,
                        highlights = hit.highlights,
                        offset = hit.offset,
                        length = hit.length,
                    )
                }
        }

    /** [path]'s text: from the cache if the file hasn't changed since, else [read] (null if that fails). */
    private fun textOf(
        path: VaultPath,
        modified: Long,
        read: () -> String,
    ): String? {
        texts[path]?.let { (at, text) -> if (at == modified && modified != 0L) return text }
        return try {
            read().also { texts[path] = modified to it }
        } catch (e: Exception) {
            null
        }
    }

    /** Recently opened notes, for the chips shown before typing. */
    fun recent(): List<VaultPath> = vaultStore.state.value.openNotes.paths

    fun openNote(path: VaultPath) = vaultStore.openNote(path)

    fun createNote(
        name: String,
        onCreated: (VaultPath) -> Unit,
    ) {
        viewModelScope.launch {
            vaultStore.createNote(VaultPath.ROOT, name)?.let {
                vaultStore.openNote(it)
                onCreated(it)
            }
        }
    }
}

/** Content results shown at most; a broad word in a big vault would otherwise list everything. */
private const val MAX_CONTENT_MATCHES = 100
