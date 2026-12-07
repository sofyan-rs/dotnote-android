/**
 * The lock-related decisions the navigation needs:
 * - opening a `.md.age` note goes to Unlock (5.2) while the vault is locked, else to the editor;
 * - "Lock note" locks/unlocks right away, or first shows Set password (5.1) or Unlock (5.2).
 */
package org.kurodev.dotnote.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.lock.LockToggle

class LockActionsViewModel(
    private val container: AppContainer,
) : ViewModel() {
    /** True if [path] is a locked note and its vault is locked: show Unlock before the editor. */
    fun needsUnlock(path: VaultPath): Boolean =
        NoteNames.isLockedNote(path) &&
            !container.vaultLock.isUnlocked(
                container.vaultStore.state.value.vault
                    ?.id,
            )

    /**
     * Locks [path] (or unlocks a `.md.age` note). If the vault has no password yet, calls
     * [onNeedsPassword]; if it is locked, calls [onNeedsUnlock]. Errors show as a snackbar.
     */
    fun toggleLock(
        path: VaultPath,
        onNeedsPassword: () -> Unit,
        onNeedsUnlock: () -> Unit,
        onDone: (newPath: VaultPath) -> Unit = {},
    ) {
        viewModelScope.launch {
            when (val result = container.noteLocker.toggle(path)) {
                LockToggle.NeedsPassword -> onNeedsPassword()
                LockToggle.NeedsUnlock -> onNeedsUnlock()
                is LockToggle.Done -> onDone(result.path)
                LockToggle.Failed -> Unit
            }
        }
    }
}
