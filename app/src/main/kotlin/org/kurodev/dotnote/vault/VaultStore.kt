/**
 * The open vault: its file tree, which folders are expanded, the open notes, and every file
 * operation (create, rename, move, trash, undo). The single source of truth for the vault
 * (ARCHITECTURE §4.1); screens read [state] and call the functions here.
 *
 * It lives as long as the app (in [org.kurodev.dotnote.AppContainer]), not as long as one screen,
 * so leaving a screen never cancels a file operation halfway.
 *
 * Threading: every disk access runs on `Dispatchers.IO`. File operations go one at a time
 * (a [Mutex]), so two of them never touch the same files at once.
 */
package org.kurodev.dotnote.vault

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.Capture
import org.kurodev.dotnote.core.Captures
import org.kurodev.dotnote.core.CoreError
import org.kurodev.dotnote.core.DailyNotes
import org.kurodev.dotnote.core.FsOps
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.NoteSnippet
import org.kurodev.dotnote.core.OpenNote
import org.kurodev.dotnote.core.OpenNotes
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.Search
import org.kurodev.dotnote.core.Trash
import org.kurodev.dotnote.core.TrashEntry
import org.kurodev.dotnote.core.TrashedItem
import org.kurodev.dotnote.core.VaultFs
import org.kurodev.dotnote.core.VaultNode
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.core.exists
import org.kurodev.dotnote.settings.DailyNoteSettings
import org.kurodev.dotnote.settings.SavedOpenNote
import org.kurodev.dotnote.settings.SavedVault
import org.kurodev.dotnote.settings.SettingsStore
import org.kurodev.dotnote.ui.UiText
import java.time.LocalDateTime

/** What the screens show about the open vault. */
data class VaultState(
    val vault: SavedVault? = null,
    /** The file tree; `null` until the first scan is done. */
    val root: VaultNode? = null,
    val expanded: Set<VaultPath> = emptySet(),
    val selected: VaultPath? = null,
    val openNotes: OpenNotes = OpenNotes(),
    /** Character counts of notes, filled in after each scan (locked notes have none). */
    val charCounts: Map<VaultPath, Int> = emptyMap(),
    /** Plain-text previews of notes for the grid cards (locked notes have none). */
    val snippets: Map<VaultPath, String> = emptyMap(),
    /** The Files tab shows the tree (List) instead of the Grid. Remembered per vault. */
    val listLayout: Boolean = false,
    /** Grid layout: the folder being shown (the vault root at first). */
    val gridFolder: VaultPath = VaultPath.ROOT,
) {
    val noteCount: Int get() = root?.let { Search.flattenFiles(it).size } ?: 0
}

/** One-time things that happened, for snackbars and for screens that show a moved note. */
sealed class VaultEvent {
    /** [message] is resolved by the screen that shows it, in the app's language at that moment. */
    data class Error(
        val message: UiText,
    ) : VaultEvent()

    data class Trashed(
        val item: TrashedItem,
    ) : VaultEvent()

    /** A file or folder now lives at [new] (renamed, moved, or restored). */
    data class Moved(
        val old: VaultPath,
        val new: VaultPath,
    ) : VaultEvent()
}

class VaultStore(
    private val registry: VaultRegistry,
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(VaultState())
    val state: StateFlow<VaultState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<VaultEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<VaultEvent> = _events.asSharedFlow()

    /** The open vault's files; `null` when no vault is open. */
    var fs: VaultFs? = null
        private set

    private val fileLock = Mutex()
    private var pollJob: Job? = null
    private var refreshJob: Job? = null
    private var refreshAgain = false
    private var lastScanMillis = 0L

    /** Remembers read notes (count and snippet by modified time) so a rescan only reads files that changed. */
    private val infoCache = java.util.concurrent.ConcurrentHashMap<VaultPath, NoteInfo>()

    private data class NoteInfo(
        val lastModified: Long,
        val chars: Int,
        val snippet: String?,
    )

    // ---- Opening ----

    /** Opens [vault]: fixes leftovers of interrupted saves, empties old trash, and scans it. */
    fun open(vault: SavedVault) {
        val vaultFs = registry.openFs(vault)
        fs = vaultFs
        infoCache.clear()
        _state.value = VaultState(vault = vault)
        scope.launch {
            val settings = settingsStore.current()
            val saved = settings.openNotes[vault.id].orEmpty()
            val openNotes = OpenNotes(saved.map { OpenNote(VaultPath(it.path), it.pinned) })
            _state.update { it.copy(openNotes = openNotes, listLayout = vault.id in settings.listLayoutVaults) }
            settingsStore.update { it.copy(lastVaultId = vault.id) }
            fileOp {
                FsOps.recoverInterruptedWrites(vaultFs)
                Trash.purge(vaultFs)
            }
            refresh()
        }
    }

    /** Closes the vault (e.g. when it's removed from the list). */
    fun close() {
        stopPolling()
        fs = null
        _state.value = VaultState()
    }

    /**
     * Scans the vault again and updates the tree. Safe to call often: while a scan runs, more
     * calls only ask for one more scan after it (scans never overlap).
     */
    fun refresh() {
        if (refreshJob?.isActive == true) {
            refreshAgain = true
            return
        }
        val vaultFs = fs ?: return
        val vaultId = _state.value.vault?.id
        refreshJob =
            scope.launch {
                val started = System.currentTimeMillis()
                val root = withContext(Dispatchers.IO) { VaultNode.scan(vaultFs) }
                lastScanMillis = System.currentTimeMillis() - started
                android.util.Log.d("VaultStore", "Scanned ${Search.flattenFiles(root).size} notes in $lastScanMillis ms")
                if (_state.value.vault?.id != vaultId) return@launch // another vault was opened meanwhile
                _state.update { state ->
                    state.copy(
                        root = root,
                        openNotes = keepExisting(state.openNotes, root),
                        gridFolder = existingFolder(root, state.gridFolder),
                    )
                }
                readNoteInfo(vaultFs)
            }
        refreshJob?.invokeOnCompletion {
            if (refreshAgain) {
                refreshAgain = false
                scope.launch { refresh() }
            }
        }
    }

    /**
     * Rescans while a screen showing the tree is visible (ARCHITECTURE §7.4): every 10 s, or
     * less often on big vaults (at least 3× the last scan time), so polling never keeps the
     * phone busy.
     */
    fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob =
            scope.launch {
                while (isActive) {
                    delay(maxOf(POLL_MILLIS, lastScanMillis * 3))
                    refresh()
                }
            }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    // ---- Tree state ----

    fun toggle(folder: VaultPath) {
        _state.update { state ->
            val expanded = if (folder in state.expanded) state.expanded - folder else state.expanded + folder
            state.copy(expanded = expanded)
        }
        // Notes that just became visible need their character counts.
        readVisibleNotes()
    }

    /** Switches the Files tab between List (tree) and Grid, and remembers it for this vault. */
    fun setListLayout(list: Boolean) {
        _state.update { it.copy(listLayout = list) }
        readVisibleNotes()
        val vaultId = _state.value.vault?.id ?: return
        scope.launch {
            settingsStore.update {
                it.copy(listLayoutVaults = if (list) it.listLayoutVaults + vaultId else it.listLayoutVaults - vaultId)
            }
        }
    }

    /** Grid layout: shows the contents of [folder]. */
    fun openGridFolder(folder: VaultPath) {
        _state.update { state -> state.copy(gridFolder = state.root?.let { existingFolder(it, folder) } ?: folder) }
        readVisibleNotes()
    }

    fun select(path: VaultPath?) {
        _state.update { it.copy(selected = path) }
    }

    // ---- Open notes ----

    /**
     * Marks [note] as open (moves it to the front of the open-notes row). Only the
     * [MAX_UNPINNED_OPEN] most recent unpinned notes stay in the row; pinned ones always stay.
     */
    fun openNote(note: VaultPath) {
        updateOpenNotes { notes ->
            val opened = notes.open(note)
            val unpinned = opened.entries.filter { !it.pinned }
            if (unpinned.size <= MAX_UNPINNED_OPEN) opened else OpenNotes(opened.entries - unpinned.drop(MAX_UNPINNED_OPEN).toSet())
        }
        select(note)
    }

    /**
     * Pins [note] to the front of the open-notes row, or unpins it. A note that isn't in the row
     * yet is added (pinned), so "Pin" from the note's ⋮ sheet always does something.
     */
    fun togglePin(note: VaultPath) =
        updateOpenNotes { notes ->
            if (notes.entries.none { it.path == note }) notes.open(note).pin(note) else notes.togglePin(note)
        }

    /** Removes [note] from the open-notes row (the file is untouched). */
    fun closeNote(note: VaultPath) = updateOpenNotes { it.close(note) }

    /** Keeps only [keep] and the pinned notes in the row. */
    fun closeOtherNotes(keep: VaultPath) = updateOpenNotes { it.closeOthers(keep) }

    /** Keeps only the pinned notes in the row. */
    fun closeUnpinnedNotes() = updateOpenNotes { it.closeUnpinned() }

    // ---- File operations (each returns the new path, or null after showing an error) ----

    suspend fun createNote(
        dir: VaultPath,
        name: String?,
    ): VaultPath? =
        fileOp { fs ->
            if (name.isNullOrBlank()) FsOps.createFile(fs, dir) else FsOps.createFileNamed(fs, dir, name)
        }?.also { created ->
            expandToShow(created)
            refresh()
        }

    /**
     * Today's note in the open vault's daily folder: the one there is, or a new one from the
     * vault's template (see [DailyNotes]). A template that's missing or locked is skipped.
     */
    suspend fun openDailyNote(now: LocalDateTime = LocalDateTime.now()): VaultPath? {
        val vault = _state.value.vault ?: return null
        val daily = settingsStore.current().dailyNotes[vault.id] ?: DailyNoteSettings()
        val folder = DailyNotes.folder(daily.folder) ?: VaultPath(DailyNotes.DEFAULT_FOLDER)
        val (path, created) =
            fileOp { fs ->
                val template =
                    daily.template
                        ?.let(::VaultPath)
                        ?.takeIf { !NoteNames.isLockedNote(it) && fs.exists(it) }
                        ?.let { fs.read(it).decodeToString().replace("\r\n", "\n") }
                DailyNotes.openOrCreate(fs, folder, now, template)
            } ?: return null
        if (created) {
            expandToShow(path)
            refresh()
        }
        return path
    }

    /** A note made from shared text and images, or an empty one from "New note" (see [Captures]). */
    suspend fun captureNote(
        dir: VaultPath,
        capture: Capture,
    ): VaultPath? =
        fileOp { fs -> Captures.save(fs, dir, capture) }?.also { created ->
            expandToShow(created)
            refresh()
        }

    suspend fun createFolder(
        dir: VaultPath,
        name: String?,
    ): VaultPath? =
        fileOp { fs ->
            if (name.isNullOrBlank()) FsOps.createFolder(fs, dir) else FsOps.createFolderNamed(fs, dir, name)
        }?.also { created ->
            expandToShow(created)
            refresh()
        }

    suspend fun rename(
        path: VaultPath,
        newName: String,
    ): VaultPath? = fileOp { fs -> FsOps.rename(fs, path, newName) }?.also { moved(path, it) }

    suspend fun move(
        path: VaultPath,
        folder: VaultPath,
    ): VaultPath? = fileOp { fs -> FsOps.moveInto(fs, path, folder) }?.also { moved(path, it) }

    /** Moves [path] to the vault's trash and offers UNDO through [VaultEvent.Trashed]. */
    suspend fun trash(path: VaultPath): TrashedItem? =
        fileOp { fs -> Trash.trash(fs, path) }?.also { item ->
            updateOpenNotes { it.closeInside(path) }
            _state.update { if (it.selected?.isInside(path) == true) it.copy(selected = null) else it }
            _events.emit(VaultEvent.Trashed(item))
            refresh()
        }

    suspend fun undoTrash(item: TrashedItem): VaultPath? =
        fileOp { fs -> Trash.restore(fs, item) }?.also { restored ->
            _events.emit(VaultEvent.Moved(item.trashPath, restored))
            refresh()
        }

    /** What is in the vault's trash, newest first (the Trash screen). Empty if it can't be read. */
    suspend fun trashEntries(): List<TrashEntry> = fileOp { fs -> Trash.list(fs) } ?: emptyList()

    /** Puts a trashed item back in the vault root. Returns where it is now, or null on an error. */
    suspend fun restoreFromTrash(entry: TrashEntry): VaultPath? = fileOp { fs -> Trash.restoreToRoot(fs, entry) }?.also { refresh() }

    /** Deletes one trashed item for good. Returns false on an error. */
    suspend fun deleteFromTrash(entry: TrashEntry): Boolean = fileOp { fs -> Trash.deleteForever(fs, entry) } != null

    /** Deletes everything in the trash for good. Returns false on an error. */
    suspend fun emptyTrash(): Boolean = fileOp { fs -> Trash.empty(fs) } != null

    /** Every folder of the vault (for "Move to…" and location pickers), root first. */
    fun allFolders(): List<VaultPath> {
        val root = _state.value.root ?: return listOf(VaultPath.ROOT)
        val folders = mutableListOf(VaultPath.ROOT)

        fun walk(node: VaultNode) {
            node.children.filter { it.isDir }.forEach {
                folders += it.path
                walk(it)
            }
        }
        walk(root)
        return folders
    }

    /** Shows an error from elsewhere (editor, lock, sync) in the same snackbar. */
    suspend fun reportError(message: UiText) {
        _events.emit(VaultEvent.Error(message))
    }

    /** Same, for a message that needs no translation (from git, or a [CoreError]'s message). */
    suspend fun reportError(message: String) = reportError(UiText.raw(message))

    // ---- Helpers ----

    /**
     * Runs one file operation on the IO thread, one at a time. A [CoreError] becomes a
     * [VaultEvent.Error] (shown as a snackbar) and the result is `null`.
     */
    private suspend fun <T> fileOp(block: (VaultFs) -> T): T? {
        val vaultFs = fs ?: return null
        return try {
            // NonCancellable: once started, a file operation always finishes, even if the screen
            // that asked for it closes. A half-done rename or move is worse than a late one.
            fileLock.withLock { withContext(NonCancellable + Dispatchers.IO) { block(vaultFs) } }
        } catch (error: CoreError) {
            // Messages from the core library are English; they are shown as they are.
            _events.emit(VaultEvent.Error(error.message?.let(UiText::raw) ?: UiText.res(R.string.files_error_generic)))
            null
        }
    }

    /** After a rename or move: open notes, selection and expanded folders follow the item. */
    private suspend fun moved(
        old: VaultPath,
        new: VaultPath,
    ) {
        if (old == new) return
        _state.update { state ->
            state.copy(
                openNotes = state.openNotes.remap(old, new),
                selected = state.selected?.let { Paths.remapPath(it, old, new) ?: it },
                expanded = state.expanded.map { Paths.remapPath(it, old, new) ?: it }.toSet(),
                gridFolder = Paths.remapPath(state.gridFolder, old, new) ?: state.gridFolder,
            )
        }
        saveOpenNotes()
        expandToShow(new)
        _events.emit(VaultEvent.Moved(old, new))
        refresh()
    }

    /** Expands the folders above [path] so it's visible in the tree. */
    private fun expandToShow(path: VaultPath) {
        val parents = generateSequence(path.parent) { it.parent }.filter { !it.isRoot }.toSet()
        _state.update { it.copy(expanded = it.expanded + parents) }
    }

    private fun updateOpenNotes(change: (OpenNotes) -> OpenNotes) {
        _state.update { it.copy(openNotes = change(it.openNotes)) }
        scope.launch { saveOpenNotes() }
    }

    private suspend fun saveOpenNotes() {
        val vaultId = _state.value.vault?.id ?: return
        val saved =
            _state.value.openNotes.entries
                .map { SavedOpenNote(it.path.value, it.pinned) }
        settingsStore.update { it.copy(openNotes = it.openNotes + (vaultId to saved)) }
    }

    /** Drops open notes whose file is gone (deleted outside the app). */
    private fun keepExisting(
        openNotes: OpenNotes,
        root: VaultNode,
    ): OpenNotes {
        val existing = Search.flattenFiles(root).map { it.path }.toSet()
        return OpenNotes(openNotes.entries.filter { it.path in existing })
    }

    private fun readVisibleNotes() {
        fs?.let { vaultFs -> scope.launch { readNoteInfo(vaultFs) } }
    }

    /**
     * Reads the notes on screen for their character count ("645 chars") and grid snippet: the
     * notes visible in the tree (List) or the notes of the shown folder (Grid). Only those,
     * because reading every note of a big vault on each scan costs too much; results are
     * cached by modification time, so unchanged notes aren't read again.
     */
    private suspend fun readNoteInfo(vaultFs: VaultFs) {
        val state = _state.value
        val root = state.root ?: return
        val notes =
            if (state.listLayout) {
                val visible =
                    Search
                        .visibleRows(root, state.expanded)
                        .filter { !it.isDir }
                        .map { it.path }
                        .toSet()
                Search.flattenFiles(root).filter { it.path in visible }
            } else {
                findNode(root, state.gridFolder)?.children.orEmpty().filter { !it.isDir }
            }
        val infos =
            withContext(Dispatchers.IO) {
                val result = mutableMapOf<VaultPath, NoteInfo>()
                for (note in notes) {
                    if (NoteNames.isLockedNote(note.path) || note.size > MAX_COUNTED_BYTES) continue
                    val cached = infoCache[note.path]
                    if (cached != null && cached.lastModified == note.lastModified) {
                        result[note.path] = cached
                        continue
                    }
                    val text =
                        try {
                            vaultFs.read(note.path).decodeToString()
                        } catch (_: CoreError) {
                            continue // deleted or unreadable since the scan: no count
                        }
                    val info =
                        NoteInfo(
                            lastModified = note.lastModified,
                            chars =
                                org.kurodev.dotnote.core.Cursor
                                    .charCount(text),
                            snippet = NoteSnippet.of(text, Paths.noteTitle(note.path)),
                        )
                    infoCache[note.path] = info
                    result[note.path] = info
                }
                result
            }
        _state.update { current ->
            current.copy(
                charCounts = current.charCounts + infos.mapValues { it.value.chars },
                // Drop the old snippet first, so a note whose text became empty loses it.
                snippets =
                    current.snippets - infos.keys +
                        infos.mapNotNull { (path, info) -> info.snippet?.let { path to it } },
            )
        }
    }

    /** [folder] if it still exists as a folder in [root], else its nearest existing parent. */
    private fun existingFolder(
        root: VaultNode,
        folder: VaultPath,
    ): VaultPath = generateSequence(folder) { it.parent }.firstOrNull { path -> findNode(root, path)?.isDir == true } ?: VaultPath.ROOT

    private fun findNode(
        node: VaultNode,
        path: VaultPath,
    ): VaultNode? {
        if (node.path == path) return node
        return node.children.firstNotNullOfOrNull { child -> if (path.isInside(child.path)) findNode(child, path) else null }
    }

    private companion object {
        const val POLL_MILLIS = 10_000L

        /** How many unpinned notes the open-notes row keeps (most recent first). */
        const val MAX_UNPINNED_OPEN = 8

        /** Bigger notes skip the count (reading them on every scan would cost too much). */
        const val MAX_COUNTED_BYTES = 512 * 1024
    }
}
