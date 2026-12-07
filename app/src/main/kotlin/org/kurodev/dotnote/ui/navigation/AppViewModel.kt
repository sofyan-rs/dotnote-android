/**
 * Decides what the app shows at launch: the last vault's files, or the welcome screen
 * (also when access to the last vault's folder was lost). Also provides the theme setting.
 */
package org.kurodev.dotnote.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.Capture
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.settings.ThemeMode
import org.kurodev.dotnote.ui.UiText

/** Where the app starts. */
sealed class StartScreen {
    /** Settings are still loading: show an empty background for a moment. */
    data object Loading : StartScreen()

    /** No usable vault. [lostAccessTo] names a vault whose folder permission is gone. */
    data class Welcome(
        val lostAccessTo: String? = null,
    ) : StartScreen()

    data object Files : StartScreen()
}

/** A note the navigation should open: [path] is vault-relative; [compose] see [Editor.compose]. */
data class NoteRequest(
    val path: String,
    val compose: Boolean = false,
)

class AppViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val _start = MutableStateFlow<StartScreen>(StartScreen.Loading)
    val start: StateFlow<StartScreen> = _start.asStateFlow()

    private val _noteRequest = MutableStateFlow<NoteRequest?>(null)

    /** A note path to open (a widget tap, or a note just captured); `null` when there is none. */
    val noteRequest: StateFlow<NoteRequest?> = _noteRequest.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 1)

    /** Short messages for a toast, e.g. "Open a vault first" after a share with no vault open. */
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    val theme: StateFlow<ThemeMode> =
        container.settingsStore.settings
            .map { it.theme }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.System)

    init {
        viewModelScope.launch {
            val settings = container.settingsStore.current()
            val last = settings.vaults.firstOrNull { it.id == settings.lastVaultId }
            _start.value =
                when {
                    last == null -> StartScreen.Welcome()
                    !container.vaultRegistry.hasAccess(last) -> StartScreen.Welcome(lostAccessTo = last.name)
                    else -> {
                        // Already open (e.g. the activity was recreated): don't rescan.
                        if (container.vaultStore.state.value.vault
                                ?.id != last.id
                        ) {
                            container.vaultStore.open(last)
                        }
                        StartScreen.Files
                    }
                }
        }
    }

    /**
     * Opens [path] of vault [vaultId] (a widget tap): switches to that vault first if another
     * one is open, then asks the navigation to show the note. Ignored if the vault is gone or
     * its folder can't be read; the app then just opens as usual.
     */
    fun openNote(
        vaultId: String,
        path: String,
    ) {
        viewModelScope.launch {
            // Wait for the launch decision in init, so the two don't open vaults at the same time.
            start.first { it != StartScreen.Loading }
            val vault =
                container.settingsStore
                    .current()
                    .vaults
                    .firstOrNull { it.id == vaultId } ?: return@launch
            if (!container.vaultRegistry.hasAccess(vault)) return@launch
            if (container.vaultStore.state.value.vault
                    ?.id != vault.id
            ) {
                container.vaultStore.open(vault)
            }
            _noteRequest.value = NoteRequest(path)
        }
    }

    /**
     * Makes a new note in the open vault's top folder from a capture (shared text and images,
     * or nothing for "New note") and opens it. [read] loads the shared files; it runs on IO.
     * Without an open vault, tells the user to open one instead.
     */
    fun capture(read: suspend () -> Capture) {
        viewModelScope.launch {
            start.first { it != StartScreen.Loading }
            val store = container.vaultStore
            if (store.fs == null) {
                _messages.emit(UiText.res(R.string.capture_no_vault))
                return@launch
            }
            val capture = withContext(Dispatchers.IO) { read() }
            val path = store.captureNote(VaultPath.ROOT, capture) ?: return@launch
            store.openNote(path)
            _noteRequest.value = NoteRequest(path.value, compose = true)
        }
    }

    /**
     * Opens today's daily note (creating it from the template if needed), ready to type.
     * Without an open vault, tells the user to open one instead.
     */
    fun openDailyNote() {
        viewModelScope.launch {
            start.first { it != StartScreen.Loading }
            val store = container.vaultStore
            if (store.fs == null) {
                _messages.emit(UiText.res(R.string.capture_no_vault))
                return@launch
            }
            val path = store.openDailyNote() ?: return@launch
            store.openNote(path)
            _noteRequest.value = NoteRequest(path.value, compose = true)
        }
    }

    /** The navigation opened the requested note. */
    fun noteRequestHandled() {
        _noteRequest.value = null
    }
}
