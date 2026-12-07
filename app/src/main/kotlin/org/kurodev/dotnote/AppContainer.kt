/**
 * Creates and holds the objects shared by every screen ("stores"), once per app process.
 *
 * This is "manual dependency injection": instead of a DI framework, the container builds
 * everything in one readable place. Screens get what they need through their ViewModel
 * factory (see `ui/ViewModels.kt`).
 */
package org.kurodev.dotnote

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.kurodev.dotnote.lock.BiometricKey
import org.kurodev.dotnote.lock.NoteLocker
import org.kurodev.dotnote.lock.VaultLock
import org.kurodev.dotnote.reminders.ReminderScheduler
import org.kurodev.dotnote.settings.SettingsStore
import org.kurodev.dotnote.sync.SyncController
import org.kurodev.dotnote.sync.TokenStore
import org.kurodev.dotnote.sync.createSyncController
import org.kurodev.dotnote.vault.NoteFiles
import org.kurodev.dotnote.vault.VaultRegistry
import org.kurodev.dotnote.vault.VaultStore
import org.kurodev.dotnote.widget.NoteWidgetData

class AppContainer(
    context: Context,
) {
    /**
     * Lives as long as the app. Work started here (saves, scans) is not cancelled when a screen
     * closes. `SupervisorJob` keeps one failed job from cancelling the others.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** The application context (never an Activity), safe to keep for the app's lifetime. */
    private val appContext: Context = context.applicationContext

    /** The app's private storage; cloned vaults live in `vaults/` inside it (ARCHITECTURE §9.1). */
    val appFilesDir: java.io.File = context.filesDir

    val settingsStore = SettingsStore(context)
    val vaultRegistry = VaultRegistry(context, settingsStore)
    val vaultStore = VaultStore(vaultRegistry, settingsStore, appScope)
    val noteFiles = NoteFiles(vaultStore)

    /** Locked notes: the unlocked vault key, fingerprint unlock, lock/unlock a note. */
    val vaultLock = VaultLock(appScope)
    val biometricKey = BiometricKey(context, settingsStore)
    val noteLocker = NoteLocker(vaultStore, vaultLock)

    /** Version history of plain notes, in the app's own storage, never in the vault. */
    val noteHistory =
        org.kurodev.dotnote.core
            .NoteHistory(java.io.File(context.filesDir, "history"))

    init {
        noteFiles.history = noteHistory
        // A locked note keeps no plain text around: its history goes.
        noteLocker.onLocked = { vaultId, path -> appScope.launch(Dispatchers.IO) { noteHistory.delete(vaultId, path) } }
        // Renamed or moved notes keep their history.
        appScope.launch {
            vaultStore.events.collect { event ->
                if (event is org.kurodev.dotnote.vault.VaultEvent.Moved) {
                    val vaultId =
                        vaultStore.state.value.vault
                            ?.id ?: return@collect
                    launch(Dispatchers.IO) { noteHistory.moved(vaultId, event.old, event.new) }
                }
            }
        }
        // Reading or saving a locked note uses the open vault's key (and restarts its 5-minute timer).
        noteFiles.keyProvider = {
            vaultLock.keyFor(
                vaultStore.state.value.vault
                    ?.id,
            )
        }
        // Switching vaults locks the others: a key never outlives its vault being open.
        appScope.launch {
            vaultStore.state
                .map { it.vault?.id }
                .distinctUntilChanged()
                .collect { vaultLock.lockAllExcept(it) }
        }
    }

    val tokenStore = TokenStore(context)
    val syncController: SyncController =
        createSyncController(context, appScope, settingsStore, vaultRegistry, vaultStore, tokenStore).also { sync ->
            noteFiles.onSaved = { path ->
                sync.noteSaved()
                // Its reminders follow the edit (added, moved, ticked).
                vaultStore.state.value.vault
                    ?.let { ReminderScheduler.scanNote(appContext, it.id, path) }
                // Home-screen widgets showing a note redraw with the new text.
                appScope.launch { NoteWidgetData.refreshAll(appContext) }
            }
        }
}
