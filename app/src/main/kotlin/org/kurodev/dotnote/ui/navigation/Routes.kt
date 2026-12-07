/**
 * The app's screens as type-safe routes for Navigation Compose.
 *
 * Each `@Serializable` object or class is one destination; its fields are the arguments.
 * Navigate with `navController.navigate(Editor(path = "Projects/Plan.md"))`.
 * Sheets and dialogs are not routes: screens show them from their own state.
 */
package org.kurodev.dotnote.ui.navigation

import kotlinx.serialization.Serializable

/**
 * First launch (1.1), with the open-folder explainer sheet (1.2). [lostAccessTo] names a vault
 * whose folder can't be opened anymore (the sheet then asks to pick it again).
 */
@Serializable
data class Welcome(
    val lostAccessTo: String? = null,
)

/** The four bottom-nav tabs. */
@Serializable
data object Files

@Serializable
data object Search

@Serializable
data object Sync

@Serializable
data object Vaults

/**
 * A note in the editor (3.x); [path] is vault-relative. [compose]: a note just made by "New note"
 * or a share, opened ready to type. [selectStart] until [selectEnd]: text to select when it opens
 * (a search hit); -1 for none.
 */
@Serializable
data class Editor(
    val path: String,
    val compose: Boolean = false,
    val selectStart: Int = -1,
    val selectEnd: Int = -1,
    /** Opened from a tab of the open notes: appears in place, without sliding. */
    val instant: Boolean = false,
)

/** Full-screen folder picker for "Move to…" (2.5); [path] is the item being moved. */
@Serializable
data class MoveTo(
    val path: String,
)

/**
 * Locked note (5.2): asks for the vault password. [path] is the note. Afterwards it opens the
 * editor, or, with [toggleLock], locks/unlocks [path] (the "Lock note" action) and goes back.
 */
@Serializable
data class Unlock(
    val path: String,
    val toggleLock: Boolean = false,
)

/** Set notes password (5.1). [path] is the note to lock afterwards, if any. */
@Serializable
data class SetPassword(
    val path: String? = null,
)

/** Change notes password (5.3) of the open vault. */
@Serializable
data object ChangePassword

/** The vault's trash: restore or delete for good what was deleted in the last 30 days. */
@Serializable
data object Trash

/** Clone a git repository as a new vault (clone flow). */
@Serializable
data object Clone
