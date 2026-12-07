/**
 * The clone flow (reached from Welcome, the Vaults tab and the
 * SYNC tab): copies a git repository into Dotnote's storage (`files/vaults/<name>`) and opens it
 * as a new synced vault (ARCHITECTURE §9.1).
 */
package org.kurodev.dotnote.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.CoreError
import org.kurodev.dotnote.core.GitCredentials
import org.kurodev.dotnote.core.GitSync
import org.kurodev.dotnote.core.Names
import org.kurodev.dotnote.settings.SettingsStore
import org.kurodev.dotnote.sync.TokenStore
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.VaultRegistry
import org.kurodev.dotnote.vault.VaultStore
import java.io.File

/** What the clone screen shows besides the fields. */
data class CloneUi(
    val cloning: Boolean = false,
    /** Why git couldn't clone (shown above the Clone button), or `null`. */
    val error: UiText? = null,
    /** What's wrong with each field (shown under it), or `null`. */
    val urlError: UiText? = null,
    val usernameError: UiText? = null,
    val folderError: UiText? = null,
)

/** The fields of the clone form that can show an error. */
enum class CloneField { Url, Username, FolderName }

/** What the user typed. */
data class CloneForm(
    val url: String,
    val username: String,
    val token: String,
    val folderName: String,
)

class CloneViewModel(
    /** `files/vaults`: the parent of every cloned vault. */
    private val vaultsDir: File,
    private val registry: VaultRegistry,
    private val vaultStore: VaultStore,
    private val settingsStore: SettingsStore,
    private val tokenStore: TokenStore,
) : ViewModel() {
    private val _ui = MutableStateFlow(CloneUi())
    val ui: StateFlow<CloneUi> = _ui.asStateFlow()

    /** Clones, saves the vault and its sign-in, turns auto-sync on, opens it, then calls [onDone]. */
    fun clone(
        form: CloneForm,
        onDone: () -> Unit,
    ) {
        if (_ui.value.cloning) return
        val problems = validate(form)
        if (problems.urlError != null || problems.usernameError != null || problems.folderError != null) {
            _ui.value = problems
            return
        }
        val name = Names.trim(form.folderName)
        val folder = File(vaultsDir, name)
        val credentials =
            if (form.username.isBlank() && form.token.isBlank()) null else GitCredentials(form.username.trim(), form.token.trim())
        _ui.value = CloneUi(cloning = true)
        viewModelScope.launch {
            try {
                // NonCancellable: if the user leaves while git works, the clone still finishes and
                // the vault is saved, instead of leaving an unknown folder behind.
                withContext(NonCancellable) {
                    withContext(Dispatchers.IO) { cloneInto(folder, form.url, credentials) }
                    val vault = registry.addAppFolder(folder, name)
                    if (credentials != null) tokenStore.save(vault.id, credentials)
                    settingsStore.update { it.copy(syncedVaults = it.syncedVaults + vault.id) }
                    vaultStore.open(vault)
                }
                ensureActive() // the screen is gone: don't navigate
                _ui.value = CloneUi()
                onDone()
            } catch (error: CoreError) {
                _ui.value = CloneUi(error = error.message?.let { UiText.raw(it) } ?: UiText.res(R.string.sync_clone_failed))
            }
        }
    }

    /** [field] was edited: its error goes away until the next try. */
    fun edited(field: CloneField) {
        _ui.value =
            when (field) {
                CloneField.Url -> _ui.value.copy(urlError = null)
                CloneField.Username -> _ui.value.copy(usernameError = null)
                CloneField.FolderName -> _ui.value.copy(folderError = null)
            }
    }

    /** Runs the clone; a failed clone's partial folder is removed (it was never a vault). */
    private fun cloneInto(
        folder: File,
        url: String,
        credentials: GitCredentials?,
    ) {
        vaultsDir.mkdirs()
        try {
            GitSync.clone(folder, url, credentials)
        } catch (error: CoreError) {
            folder.deleteRecursively()
            throw error
        }
    }

    /** What's wrong with each field of [form]; no field error means it can be cloned. */
    private fun validate(form: CloneForm): CloneUi {
        val url = form.url.trim()
        val name = Names.trim(form.folderName)
        val nameProblem = Names.validateName(name)
        return CloneUi(
            urlError =
                when {
                    url.isEmpty() -> UiText.res(R.string.sync_error_url_empty)
                    !url.startsWith("https://") -> UiText.res(R.string.sync_error_url_https)
                    else -> null
                },
            usernameError =
                if (form.token.isNotBlank() && form.username.isBlank()) UiText.res(R.string.sync_error_username_missing) else null,
            folderError =
                when {
                    // The name rule's text comes from `:core` (English).
                    nameProblem != null -> UiText.res(R.string.sync_error_folder_name, nameProblem.message.orEmpty())
                    File(vaultsDir, name).exists() -> UiText.res(R.string.sync_error_folder_exists, name)
                    else -> null
                },
        )
    }
}

/**
 * The folder name suggested for a repository address: `https://github.com/me/notes.git` → `notes`.
 * Characters that can't be in a file name are dropped; "Notes" if nothing is left.
 */
internal fun defaultFolderName(url: String): String {
    val last =
        url
            .trim()
            .trimEnd('/')
            .substringAfterLast('/')
            .substringAfterLast(':') // `git@host:notes.git` style
            .removeSuffix(".git")
    val cleaned = last.filter { it.isLetterOrDigit() || it in "-_ ." }.trim('.', ' ')
    return cleaned.ifEmpty { "Notes" }
}
