/**
 * Adds the folder picked in Android's folder picker as a vault and opens it.
 */
package org.kurodev.dotnote.ui.welcome

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.VaultRegistry
import org.kurodev.dotnote.vault.VaultStore

class WelcomeViewModel(
    private val registry: VaultRegistry,
    private val vaultStore: VaultStore,
) : ViewModel() {
    private val _error = MutableStateFlow<UiText?>(null)

    /** Shown under the buttons when adding the folder failed. */
    val error: StateFlow<UiText?> = _error.asStateFlow()

    /** Saves [treeUri] as a vault, opens it, then calls [onOpened]. */
    fun addFolder(
        treeUri: Uri,
        onOpened: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val vault = registry.addPickedFolder(treeUri)
                vaultStore.open(vault)
                onOpened()
            } catch (error: SecurityException) {
                _error.value = UiText.res(R.string.welcome_error_no_access)
            }
        }
    }
}
