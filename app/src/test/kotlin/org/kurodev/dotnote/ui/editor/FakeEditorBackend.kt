/**
 * An [EditorBackend] for JVM tests: the note lives in a `:core` [MemoryVaultFs], read and saved
 * with the same line-ending rules as `NoteFiles`, and every write is recorded.
 */
package org.kurodev.dotnote.ui.editor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import org.kurodev.dotnote.core.FsOps
import org.kurodev.dotnote.core.LineEnding
import org.kurodev.dotnote.core.MemoryVaultFs
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.VaultFs
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.settings.ViewMode
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.NoteLockedException
import org.kurodev.dotnote.vault.NoteText
import org.kurodev.dotnote.vault.VaultEvent

class FakeEditorBackend(
    val memoryFs: MemoryVaultFs = MemoryVaultFs(),
) : EditorBackend {
    val vaultEvents = MutableSharedFlow<VaultEvent>(extraBufferCapacity = 8)

    /** Paths written, in order. */
    val writes = mutableListOf<VaultPath>()
    val trashed = mutableListOf<VaultPath>()
    var viewMode = ViewMode.Live

    /** Set to make the next writes fail. */
    var failWrites: Exception? = null

    override val events: Flow<VaultEvent> = vaultEvents
    override val fs: VaultFs = memoryFs
    override val vaultName = "Personal"

    override suspend fun read(path: VaultPath): NoteText {
        if (NoteNames.isLockedNote(path)) throw NoteLockedException(path)
        val raw = memoryFs.read(path).decodeToString()
        return NoteText(LineEnding.normalize(raw), LineEnding.detect(raw))
    }

    override suspend fun write(
        path: VaultPath,
        text: String,
        lineEnding: LineEnding,
    ) {
        failWrites?.let { throw it }
        writes += path
        memoryFs.writeAtomic(path, lineEnding.apply(text).toByteArray())
    }

    override suspend fun loadViewMode(): ViewMode = viewMode

    override suspend fun saveViewMode(mode: ViewMode) {
        viewMode = mode
    }

    override fun isPinned(path: VaultPath): Flow<Boolean> = flowOf(false)

    override fun togglePin(path: VaultPath) = Unit

    override fun namesIn(folder: VaultPath): List<String> = memoryFs.list(folder).map { it.name }

    override suspend fun rename(
        path: VaultPath,
        newName: String,
    ): VaultPath {
        val renamed = FsOps.rename(memoryFs, path, newName)
        vaultEvents.emit(VaultEvent.Moved(path, renamed))
        return renamed
    }

    override suspend fun trash(path: VaultPath) {
        trashed += path
    }

    override suspend fun importImage(
        note: VaultPath,
        name: String,
        bytes: ByteArray,
    ): String = FsOps.importImage(memoryFs, note, name, bytes)

    override suspend fun reportError(message: UiText) = Unit

    override suspend fun versions(path: VaultPath): List<org.kurodev.dotnote.core.NoteHistory.Version> = emptyList()

    override suspend fun readVersion(
        path: VaultPath,
        id: String,
    ): String? = null

    override suspend fun keepCurrentVersion(path: VaultPath) = Unit
}
