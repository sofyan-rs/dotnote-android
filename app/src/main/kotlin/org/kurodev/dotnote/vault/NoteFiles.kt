/**
 * Reads and saves the text of one note in the open vault. The editor goes through this, never
 * through `VaultFs` directly, so the data-safety rules live in one place:
 * - Saves use `VaultFs.writeAtomic` (a crash never leaves half a file).
 * - Line endings on disk are kept: the editor works with `\n`, and a `\r\n` file is saved
 *   with `\r\n` again.
 * - A locked note (`.md.age`) is decrypted on read and encrypted on save, and is never
 *   written as plain text. Without an unlocked vault key, reading it throws [NoteLockedException].
 * - A plain note's saves go into its version history ([history], see core NoteHistory); locked
 *   notes have none.
 */
package org.kurodev.dotnote.vault

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.core.CoreError
import org.kurodev.dotnote.core.LineEnding
import org.kurodev.dotnote.core.Lock
import org.kurodev.dotnote.core.NoteHistory
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.VaultKey
import org.kurodev.dotnote.core.VaultPath

/** A note's text as the editor sees it, plus how to write it back. */
data class NoteText(
    /** The text with `\n` line endings. */
    val text: String,
    /** The line ending the file uses on disk. */
    val lineEnding: LineEnding,
)

/** Thrown when a locked note is opened while its vault is locked. */
class NoteLockedException(
    val path: VaultPath,
) : Exception("“${path.name}” is locked")

class NoteFiles(
    private val vaultStore: VaultStore,
) {
    /**
     * Gives the unlocked key of the open vault, or `null` while it's locked. Set by the
     * locked-notes feature (`VaultLock`); until then locked notes can't be opened.
     */
    var keyProvider: () -> VaultKey? = { null }

    /** Where plain notes' earlier texts are kept (version history); `null` keeps none. */
    var history: NoteHistory? = null

    /** Called after every save (git auto-sync starts its 60 s wait here). */
    var onSaved: (VaultPath) -> Unit = {}

    suspend fun read(path: VaultPath): NoteText =
        withContext(Dispatchers.IO) {
            val fs = vaultStore.fs ?: throw CoreError.Io("No vault is open")
            val raw =
                if (NoteNames.isLockedNote(path)) {
                    val key = keyProvider() ?: throw NoteLockedException(path)
                    Lock.readNote(fs, key, path)
                } else {
                    fs.read(path).decodeToString()
                }
            NoteText(text = LineEnding.normalize(raw), lineEnding = LineEnding.detect(raw))
        }

    /** Saves [text] (with `\n` endings) as [lineEnding] on disk. */
    suspend fun write(
        path: VaultPath,
        text: String,
        lineEnding: LineEnding,
    ) = withContext(Dispatchers.IO) {
        val fs = vaultStore.fs ?: throw CoreError.Io("No vault is open")
        val onDisk = lineEnding.apply(text)
        if (NoteNames.isLockedNote(path)) {
            // Never write a locked note in plain text: no key, no save.
            val key = keyProvider() ?: throw NoteLockedException(path)
            Lock.writeNote(fs, key, path, onDisk)
        } else {
            // The text on disk before this save, for the version history.
            val previous =
                if (history == null) null else runCatching { LineEnding.normalize(fs.read(path).decodeToString()) }.getOrNull()
            fs.writeAtomic(path, onDisk.toByteArray())
            recordVersion(path, previous, text)
        }
        onSaved(path)
    }

    /** Adds the save to the version history. The history never gets in the way of saving. */
    private fun recordVersion(
        path: VaultPath,
        previous: String?,
        text: String,
    ) {
        val history = history ?: return
        val vaultId =
            vaultStore.state.value.vault
                ?.id ?: return
        try {
            history.record(vaultId, path, previous, text)
        } catch (e: Exception) {
            android.util.Log.w("NoteFiles", "Couldn't keep a version of the note", e)
        }
    }
}
