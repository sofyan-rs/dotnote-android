/**
 * What the editor needs from the rest of the app: reading and saving the note,
 * the remembered view mode, vault events, and the file actions of the editor menu.
 *
 * [EditorViewModel] talks to this interface instead of the stores directly, so its save logic can
 * be tested on the JVM with a fake (see `EditorViewModelTest`). [AppEditorBackend] is the real one.
 */
package org.kurodev.dotnote.ui.editor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.FsOps
import org.kurodev.dotnote.core.LineEnding
import org.kurodev.dotnote.core.VaultFs
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.settings.ViewMode
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.NoteText
import org.kurodev.dotnote.vault.VaultEvent

interface EditorBackend {
    /** One-time vault events (renames and moves, so the editor can follow its note). */
    val events: Flow<VaultEvent>

    /** The open vault's files (for images and sharing); `null` when no vault is open. */
    val fs: VaultFs?

    /** The open vault's display name, e.g. "Personal". */
    val vaultName: String

    /** Reads the note. Throws [org.kurodev.dotnote.vault.NoteLockedException] for a locked note without a key. */
    suspend fun read(path: VaultPath): NoteText

    /** Saves the note safely (see `NoteFiles.write`). */
    suspend fun write(
        path: VaultPath,
        text: String,
        lineEnding: LineEnding,
    )

    suspend fun loadViewMode(): ViewMode

    suspend fun saveViewMode(mode: ViewMode)

    /** Whether [path] is pinned in the open-notes row, as a flow that updates. */
    fun isPinned(path: VaultPath): Flow<Boolean>

    fun togglePin(path: VaultPath)

    /** Names of the items in [folder] (for the rename sheet's "already exists" check). */
    fun namesIn(folder: VaultPath): List<String>

    /** Renames the note; returns the new path, or `null` after the error was shown. */
    suspend fun rename(
        path: VaultPath,
        newName: String,
    ): VaultPath?

    /** Moves the note to the vault's trash (with UNDO in the Files screen's snackbar). */
    suspend fun trash(path: VaultPath)

    /** Copies a picked image into `.img/` next to [note]; returns the link to insert, or `null` on error. */
    suspend fun importImage(
        note: VaultPath,
        name: String,
        bytes: ByteArray,
    ): String?

    /** Shows an error in the app's snackbar. */
    suspend fun reportError(message: UiText)

    /** The kept versions of [path], newest first (see core NoteHistory). */
    suspend fun versions(path: VaultPath): List<org.kurodev.dotnote.core.NoteHistory.Version>

    /** The text of version [id] of [path], or `null` if it's gone. */
    suspend fun readVersion(
        path: VaultPath,
        id: String,
    ): String?

    /** Keeps the newest version of [path] from being replaced by the next save. */
    suspend fun keepCurrentVersion(path: VaultPath)
}

/** The real [EditorBackend], on top of the app's stores. */
class AppEditorBackend(
    private val container: AppContainer,
) : EditorBackend {
    private val vaultStore get() = container.vaultStore

    override val events: Flow<VaultEvent> get() = vaultStore.events
    override val fs: VaultFs? get() = vaultStore.fs
    override val vaultName: String get() =
        vaultStore.state.value.vault
            ?.name
            .orEmpty()

    override suspend fun read(path: VaultPath): NoteText = container.noteFiles.read(path)

    override suspend fun write(
        path: VaultPath,
        text: String,
        lineEnding: LineEnding,
    ) = container.noteFiles.write(path, text, lineEnding)

    override suspend fun loadViewMode(): ViewMode = container.settingsStore.current().let { it.startMode.mode ?: it.viewMode }

    override suspend fun saveViewMode(mode: ViewMode) = container.settingsStore.update { it.copy(viewMode = mode) }

    override fun isPinned(path: VaultPath): Flow<Boolean> =
        vaultStore.state.map { state -> state.openNotes.entries.any { it.path == path && it.pinned } }

    override fun togglePin(path: VaultPath) {
        // Pinning only makes sense for a note in the open-notes row; opening it again is harmless.
        if (vaultStore.state.value.openNotes.entries
                .none { it.path == path }
        ) {
            vaultStore.openNote(path)
        }
        vaultStore.togglePin(path)
    }

    override fun namesIn(folder: VaultPath): List<String> {
        val root = vaultStore.state.value.root ?: return emptyList()
        var node = root
        for (part in folder.segments) {
            node = node.children.firstOrNull { it.name == part } ?: return emptyList()
        }
        return node.children.map { it.name }
    }

    override suspend fun rename(
        path: VaultPath,
        newName: String,
    ): VaultPath? = vaultStore.rename(path, newName)

    override suspend fun trash(path: VaultPath) {
        vaultStore.trash(path)
    }

    override suspend fun importImage(
        note: VaultPath,
        name: String,
        bytes: ByteArray,
    ): String? {
        val fs = vaultStore.fs ?: return null
        return try {
            withContext(Dispatchers.IO) { FsOps.importImage(fs, note, name, bytes) }
        } catch (error: org.kurodev.dotnote.core.CoreError) {
            reportError(error.message?.let(UiText::raw) ?: UiText.res(R.string.editor_add_image_failed))
            null
        }
    }

    override suspend fun reportError(message: UiText) = vaultStore.reportError(message)

    override suspend fun versions(path: VaultPath): List<org.kurodev.dotnote.core.NoteHistory.Version> {
        val vaultId =
            vaultStore.state.value.vault
                ?.id ?: return emptyList()
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { container.noteHistory.list(vaultId, path) }
    }

    override suspend fun readVersion(
        path: VaultPath,
        id: String,
    ): String? {
        val vaultId =
            vaultStore.state.value.vault
                ?.id ?: return null
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { container.noteHistory.read(vaultId, path, id) }
    }

    override suspend fun keepCurrentVersion(path: VaultPath) {
        val vaultId =
            vaultStore.state.value.vault
                ?.id ?: return
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { container.noteHistory.keepLatest(vaultId, path) }
    }
}
