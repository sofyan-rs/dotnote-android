/**
 * Whether the "create" menu (New note, New folder, Today's note) is open. The "+" lives in the
 * bottom nav / rail, which every tab shares, while the menu's actions belong to the Files tab:
 * [DotnoteNavHost] provides the state, the nav toggles it and the Files screen shows the menu.
 */
package org.kurodev.dotnote.ui.navigation

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf

/** `null` where there is no nav (previews). */
val LocalCreateMenu = compositionLocalOf<MutableState<Boolean>?> { null }
