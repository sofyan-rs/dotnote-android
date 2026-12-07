/**
 * State and actions of the Files tab: turns the [VaultStore]'s tree into the rows
 * and cards the screen draws, and forwards taps to the store.
 */
package org.kurodev.dotnote.ui.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.Search
import org.kurodev.dotnote.core.TrashedItem
import org.kurodev.dotnote.core.VaultNode
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.RelativeTime
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.VaultEvent
import org.kurodev.dotnote.vault.VaultState
import org.kurodev.dotnote.vault.VaultStore

/** Everything the Files screen draws. */
data class FilesUi(
    val vaultName: String = "",
    /** False until the first scan is done. */
    val loaded: Boolean = false,
    val noteCount: Int = 0,
    val openNotes: List<OpenNoteUi> = emptyList(),
    val rows: List<TreeRowUi> = emptyList(),
    /** List (tree) instead of the default Grid. */
    val listLayout: Boolean = false,
    /** Grid: the folder shown, and the names from the vault down to it (first is the vault). */
    val gridFolder: VaultPath = VaultPath.ROOT,
    val gridCrumbs: List<GridCrumbUi> = emptyList(),
    val gridFolders: List<GridFolderUi> = emptyList(),
    val gridNotes: List<GridNoteUi> = emptyList(),
) {
    val isEmpty: Boolean get() = loaded && rows.isEmpty()
}

data class GridCrumbUi(
    val path: VaultPath,
    val name: String,
)

data class GridFolderUi(
    val path: VaultPath,
    val name: String,
    /** "12 items". */
    val caption: UiText,
)

data class GridNoteUi(
    val path: VaultPath,
    val title: String,
    val snippet: String?,
    /** "2 min ago", "Editing", "Locked". */
    val meta: UiText,
    val isLocked: Boolean,
    val isCurrent: Boolean,
    val isPinned: Boolean,
)

data class OpenNoteUi(
    val path: VaultPath,
    val title: String,
    /** "Locked", or a time like "1 h ago" (the card shows it in capitals). */
    val caption: UiText,
    val isLocked: Boolean,
    val isCurrent: Boolean,
    val isPinned: Boolean,
)

data class TreeRowUi(
    val path: VaultPath,
    val name: String,
    val depth: Int,
    val isFolder: Boolean,
    val expanded: Boolean,
    /** Items directly inside a folder. */
    val count: Int?,
    /** "2 min ago · 645 chars", or "Locked · encrypted". */
    val subtitle: UiText?,
    val isLocked: Boolean,
    val selected: Boolean,
)

class FilesViewModel(
    private val vaultStore: VaultStore,
) : ViewModel() {
    /** `stateIn` turns the mapped flow into a StateFlow the screen can read at any time. */
    val ui: StateFlow<FilesUi> =
        vaultStore.state
            .map(::toUi)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUi(vaultStore.state.value))

    val events: SharedFlow<VaultEvent> = vaultStore.events

    fun onStart() {
        vaultStore.refresh()
        vaultStore.startPolling()
    }

    fun onStop() = vaultStore.stopPolling()

    fun refresh() = vaultStore.refresh()

    fun toggleFolder(path: VaultPath) = vaultStore.toggle(path)

    fun setListLayout(list: Boolean) = vaultStore.setListLayout(list)

    fun openGridFolder(path: VaultPath) = vaultStore.openGridFolder(path)

    fun openNote(path: VaultPath) = vaultStore.openNote(path)

    fun togglePin(path: VaultPath) = vaultStore.togglePin(path)

    fun closeOpenNote(path: VaultPath) = vaultStore.closeNote(path)

    fun closeOtherOpenNotes(keep: VaultPath) = vaultStore.closeOtherNotes(keep)

    fun closeUnpinnedOpenNotes() = vaultStore.closeUnpinnedNotes()

    fun createNote(
        dir: VaultPath,
        name: String?,
        onCreated: (VaultPath) -> Unit,
    ) {
        viewModelScope.launch { vaultStore.createNote(dir, name)?.let(onCreated) }
    }

    fun createFolder(
        dir: VaultPath,
        name: String?,
        onCreated: (VaultPath) -> Unit,
    ) {
        viewModelScope.launch { vaultStore.createFolder(dir, name)?.let(onCreated) }
    }

    fun rename(
        path: VaultPath,
        newName: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch { if (vaultStore.rename(path, newName) != null) onDone() }
    }

    fun trash(path: VaultPath) {
        viewModelScope.launch { vaultStore.trash(path) }
    }

    fun undoTrash(item: TrashedItem) {
        viewModelScope.launch { vaultStore.undoTrash(item) }
    }

    fun isPinned(path: VaultPath): Boolean =
        vaultStore.state.value.openNotes.entries
            .any { it.path == path && it.pinned }

    /** Opens Android's share sheet for the note (the file itself, or its text). */
    fun share(
        context: android.content.Context,
        path: VaultPath,
    ) {
        val fs = vaultStore.fs ?: return
        viewModelScope.launch {
            try {
                FileSharing.shareNote(context, fs, path)
            } catch (error: org.kurodev.dotnote.core.CoreError) {
                vaultStore.reportError(error.message?.let(UiText::raw) ?: UiText.res(R.string.files_share_failed))
            }
        }
    }

    /** The node at [path] in the current tree, for sheet headers. */
    fun node(path: VaultPath): VaultNode? =
        vaultStore.state.value.root
            ?.let { findNode(it, path) }

    fun charCount(path: VaultPath): Int? = vaultStore.state.value.charCounts[path]

    /** Every folder in the vault, for the location picker of the New item sheet. */
    fun allFolders(): List<VaultPath> = vaultStore.allFolders()

    private fun toUi(state: VaultState): FilesUi {
        val root = state.root ?: return FilesUi(vaultName = state.vault?.name.orEmpty())
        val nodes = mutableMapOf<VaultPath, VaultNode>()
        indexNodes(root, nodes)
        val rows =
            Search.visibleRows(root, state.expanded).map { row ->
                val node = nodes[row.path]
                TreeRowUi(
                    path = row.path,
                    name = if (row.isDir) row.name else Paths.noteTitle(row.path),
                    depth = row.depth,
                    isFolder = row.isDir,
                    expanded = row.isExpanded,
                    count = if (row.isDir) node?.children?.size else null,
                    subtitle = if (row.isDir) null else noteSubtitle(row.path, node, state),
                    isLocked = NoteNames.isLockedNote(row.path),
                    selected = row.path == state.selected,
                )
            }
        // The note opened last. Pinned notes sit in front, so the first card isn't always it.
        val current =
            state.selected?.takeIf { selected -> state.openNotes.entries.any { it.path == selected } }
                ?: state.openNotes.entries
                    .firstOrNull()
                    ?.path
        val cards =
            state.openNotes.entries.map { entry ->
                val locked = NoteNames.isLockedNote(entry.path)
                OpenNoteUi(
                    path = entry.path,
                    title = Paths.noteTitle(entry.path),
                    caption =
                        when {
                            locked -> UiText.res(R.string.files_locked)
                            // The red dot marks the note opened last; the caption says when it changed.
                            else -> RelativeTime.format(nodes[entry.path]?.lastModified ?: 0) ?: UiText.raw("")
                        },
                    isLocked = locked,
                    isCurrent = entry.path == current,
                    isPinned = entry.pinned,
                )
            }
        val vaultName = state.vault?.name.orEmpty()
        val folder = nodes[state.gridFolder]?.takeIf { it.isDir } ?: root
        val crumbs =
            generateSequence(folder.path) { it.parent }
                .toList()
                .reversed()
                .map { path -> GridCrumbUi(path, if (path.isRoot) vaultName else path.name) }
        val pinned =
            state.openNotes.entries
                .filter { it.pinned }
                .map { it.path }
                .toSet()
        val gridFolders =
            folder.children.filter { it.isDir }.map { child ->
                GridFolderUi(child.path, child.name, UiText.plural(R.plurals.files_items, child.children.size))
            }
        val gridNotes =
            folder.children
                .filter { !it.isDir }
                // Newest first: the grid is for picking up recent notes; the tree keeps name order.
                .sortedByDescending { it.lastModified }
                .map { note ->
                    val locked = NoteNames.isLockedNote(note.path)
                    val isCurrent = note.path == state.selected
                    GridNoteUi(
                        path = note.path,
                        title = Paths.noteTitle(note.path),
                        snippet = if (locked) null else state.snippets[note.path],
                        meta =
                            when {
                                locked -> UiText.res(R.string.files_locked)
                                else -> RelativeTime.format(note.lastModified) ?: UiText.raw("")
                            },
                        isLocked = locked,
                        isCurrent = isCurrent,
                        isPinned = note.path in pinned,
                    )
                }
        return FilesUi(
            vaultName = vaultName,
            loaded = true,
            noteCount = state.noteCount,
            openNotes = cards,
            rows = rows,
            listLayout = state.listLayout,
            gridFolder = folder.path,
            gridCrumbs = crumbs,
            gridFolders = gridFolders,
            gridNotes = gridNotes,
        )
    }

    /** "2 min ago · 645 chars", or "Locked · encrypted". */
    private fun noteSubtitle(
        path: VaultPath,
        node: VaultNode?,
        state: VaultState,
    ): UiText? {
        if (NoteNames.isLockedNote(path)) return UiText.res(R.string.files_locked_encrypted)
        val time = node?.let { RelativeTime.format(it.lastModified) }
        val chars = state.charCounts[path]?.let { UiText.plural(R.plurals.files_chars, it) }
        return listOfNotNull(time, chars).takeIf { it.isNotEmpty() }?.let { UiText.Joined(it) }
    }

    private fun indexNodes(
        node: VaultNode,
        into: MutableMap<VaultPath, VaultNode>,
    ) {
        into[node.path] = node
        node.children.forEach { indexNodes(it, into) }
    }

    private fun findNode(
        node: VaultNode,
        path: VaultPath,
    ): VaultNode? {
        if (node.path == path) return node
        return node.children.firstNotNullOfOrNull { child -> if (path.isInside(child.path)) findNode(child, path) else null }
    }
}
