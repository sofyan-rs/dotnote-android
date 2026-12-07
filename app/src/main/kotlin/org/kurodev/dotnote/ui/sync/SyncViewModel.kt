/**
 * State and actions of the SYNC tab: turns the [SyncController]'s status into what
 * the screen draws, and saves the auto-sync switch and the git sign-in.
 */
package org.kurodev.dotnote.ui.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.GitCredentials
import org.kurodev.dotnote.settings.SettingsStore
import org.kurodev.dotnote.sync.SyncController
import org.kurodev.dotnote.sync.SyncPhase
import org.kurodev.dotnote.sync.SyncStatus
import org.kurodev.dotnote.sync.TokenStore
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.vault.VaultStore

/**
 * The big "2 MIN AGO" of the LAST SYNC widget: [number], then [unit] (shown uppercase), and
 * [spoken], one sentence for TalkBack ("Last sync 2 min ago"). [never] when there was no sync yet.
 */
data class SyncHero(
    val number: String,
    val unit: UiText,
    val spoken: UiText,
    val never: Boolean = false,
) {
    companion object {
        val Never =
            SyncHero(
                number = "--",
                unit = UiText.res(R.string.sync_hero_never),
                spoken = UiText.res(R.string.sync_never_synced),
                never = true,
            )
    }
}

/** Everything the SYNC tab draws. */
data class SyncUi(
    /** False until we know whether the vault can sync (avoids a flash of the wrong layout). */
    val loaded: Boolean = false,
    /** Name of the open vault, `null` if none is open. */
    val vaultName: String? = null,
    /** True when the open vault is a git clone that can sync. */
    val connected: Boolean = false,
    val phase: SyncPhase = SyncPhase.Idle,
    /** The hero number ("2"), its unit ("MIN AGO") and the sentence TalkBack reads. */
    val hero: SyncHero = SyncHero.Never,
    /** "main · 3 files pushed · 0 pulled", or `null` before the first sync. */
    val summary: UiText? = null,
    /** The last sync's error ([isError]) or the conflict copies it made. */
    val message: UiText? = null,
    val isError: Boolean = false,
    /** The remote without `https://`, for the REPOSITORY group. */
    val remote: String = "",
    val autoSync: Boolean = false,
    /** True once a user name and token are saved. */
    val hasSignIn: Boolean = false,
)

class SyncViewModel(
    private val controller: SyncController,
    private val vaultStore: VaultStore,
    private val settingsStore: SettingsStore,
    private val tokenStore: TokenStore,
) : ViewModel() {
    /** Ticks every 30 s so "2 MIN AGO" counts up while the screen is open. */
    private val clock =
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(TICK_MILLIS)
            }
        }

    private val signIn = MutableStateFlow<GitCredentials?>(null)

    val ui: StateFlow<SyncUi> =
        combine(controller.status, vaultStore.state, signIn, clock) { status, vault, credentials, now ->
            toUi(status, vault.vault?.name, credentials != null, now)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncUi())

    /** The saved user name, to fill in the sign-in sheet (the token itself is never shown). */
    val savedUsername: String get() = signIn.value?.username.orEmpty()

    init {
        // Load the sign-in of the open vault, again whenever another vault is opened.
        viewModelScope.launch {
            controller.status
                .map { it.vaultId }
                .distinctUntilChanged()
                .collect { vaultId -> signIn.value = vaultId?.let { tokenStore.load(it) } }
        }
    }

    fun syncNow() = controller.syncNow()

    fun setAutoSync(on: Boolean) {
        val vaultId = controller.status.value.vaultId ?: return
        viewModelScope.launch {
            settingsStore.update { settings ->
                val synced = if (on) settings.syncedVaults + vaultId else settings.syncedVaults - vaultId
                settings.copy(syncedVaults = synced)
            }
        }
    }

    /**
     * Saves the sign-in and syncs with it. An empty [token] keeps the saved one, so the user can
     * fix a user name without pasting the token again.
     */
    fun saveSignIn(
        username: String,
        token: String,
    ) {
        val vaultId = controller.status.value.vaultId ?: return
        val newToken = token.trim().ifEmpty { signIn.value?.token.orEmpty() }
        val credentials = GitCredentials(username.trim(), newToken)
        viewModelScope.launch {
            tokenStore.save(vaultId, credentials)
            signIn.value = credentials
            controller.syncNow()
        }
    }

    private companion object {
        const val TICK_MILLIS = 30_000L
    }
}

/** Builds the screen state; `internal` so it can be unit tested. */
internal fun toUi(
    status: SyncStatus,
    vaultName: String?,
    hasSignIn: Boolean,
    now: Long,
): SyncUi {
    val summary =
        status.lastSyncMillis?.let {
            UiText.Joined(
                listOf(
                    UiText.raw(status.branch ?: "main"),
                    UiText.plural(R.plurals.sync_files_pushed, status.pushed),
                    UiText.plural(R.plurals.sync_files_pulled, status.pulled),
                ),
            )
        }
    return SyncUi(
        loaded = status.loaded || vaultName == null,
        vaultName = vaultName,
        connected = status.connected,
        phase = status.phase,
        hero = lastSyncHero(status.lastSyncMillis, now),
        summary = summary,
        message = status.message,
        isError = status.phase == SyncPhase.Error,
        remote =
            status.remoteUrl
                .orEmpty()
                .removePrefix("https://")
                .removePrefix("http://"),
        autoSync = status.autoSync,
        hasSignIn = hasSignIn,
    )
}

/** The hero of the LAST SYNC widget: "2" + "MIN AGO", "3" + "H AGO", "1" + "D AGO", or "--" + "NEVER". */
internal fun lastSyncHero(
    lastSyncMillis: Long?,
    now: Long,
): SyncHero {
    if (lastSyncMillis == null) return SyncHero.Never
    val minutes = ((now - lastSyncMillis) / 60_000).coerceAtLeast(0).toInt()
    val (number, unit, ago) =
        when {
            minutes < 60 -> Triple(minutes, R.string.sync_hero_min_ago, R.plurals.time_minutes_ago)
            minutes < 24 * 60 -> Triple(minutes / 60, R.string.sync_hero_h_ago, R.plurals.time_hours_ago)
            else -> Triple(minutes / (24 * 60), R.string.sync_hero_d_ago, R.plurals.time_days_ago)
        }
    return SyncHero(
        number = "$number",
        unit = UiText.res(unit),
        spoken = UiText.res(R.string.sync_last_sync_spoken, UiText.plural(ago, number)),
    )
}
