/**
 * Everything the app remembers between launches (ARCHITECTURE §4.4), stored as JSON by
 * [SettingsStore]. Secrets (git token, wrapped vault keys) are NOT kept here.
 *
 * `@Serializable` lets kotlinx.serialization turn these classes into JSON and back.
 * Every field has a default, so older settings files still load after we add fields.
 */
package org.kurodev.dotnote.settings

import kotlinx.serialization.Serializable
import org.kurodev.dotnote.core.DailyNotes

@Serializable
data class Settings(
    /** Vaults the user added, in the order they were added. */
    val vaults: List<SavedVault> = emptyList(),
    /** The vault to open at launch. */
    val lastVaultId: String? = null,
    /** Open notes per vault id: paths (vault-relative) and pinned flags, most recent first. */
    val openNotes: Map<String, List<SavedOpenNote>> = emptyMap(),
    /** The editor mode used for the next note you open (remembered per app). */
    val viewMode: ViewMode = ViewMode.Live,
    /** The mode a note opens in: the last one used, or always one mode (Appearance). */
    val startMode: StartMode = StartMode.Last,
    /** Vault ids with git auto-sync turned on. */
    val syncedVaults: Set<String> = emptySet(),
    /** Vault ids where fingerprint unlock is turned on. */
    val biometricVaults: Set<String> = emptySet(),
    /** Light, dark, or follow the phone. */
    val theme: ThemeMode = ThemeMode.System,
    /** Vault ids whose Files tab shows the List (tree) layout; every other vault uses Grid. */
    val listLayoutVaults: Set<String> = emptySet(),
    /** Daily note settings per vault id; a vault without an entry uses the defaults. */
    val dailyNotes: Map<String, DailyNoteSettings> = emptyMap(),
)

/** Where a vault's daily notes go and what they start with (see core DailyNotes). */
@Serializable
data class DailyNoteSettings(
    /** The folder, vault-relative, like `Journal/Daily`; empty for the vault's top folder. */
    val folder: String = DailyNotes.DEFAULT_FOLDER,
    /** The template note (vault-relative path), or `null` for a plain `# 2026-11-26` heading. */
    val template: String? = null,
)

/** A vault the user added. */
@Serializable
data class SavedVault(
    /** Stable id (random), used as the key everywhere else. */
    val id: String,
    /** Display name (the folder name at first; can be renamed in the list only). */
    val name: String,
    val kind: VaultKind,
    /** A SAF tree URI (`content://...`) for [VaultKind.Saf], an absolute path for [VaultKind.File]. */
    val location: String,
)

@Serializable
enum class VaultKind {
    /** A folder picked with Android's folder picker (Storage Access Framework). */
    Saf,

    /** A folder in the app's own storage (e.g. a vault cloned from git). */
    File,
}

@Serializable
data class SavedOpenNote(
    val path: String,
    val pinned: Boolean = false,
)

/** [Split] (Source beside Preview) is for wide screens; on a phone it shows as Live. */
@Serializable
enum class ViewMode {
    Live,
    Source,
    Preview,
    Split,
}

/** The mode a note opens in. */
@Serializable
enum class StartMode(
    val mode: ViewMode?,
) {
    /** Whatever mode you used last. */
    Last(null),
    Live(ViewMode.Live),
    Source(ViewMode.Source),
    Preview(ViewMode.Preview),

    /** Source beside Preview; on a narrow screen a note opens in Live. */
    Split(ViewMode.Split),
}

@Serializable
enum class ThemeMode { System, Light, Dark }
