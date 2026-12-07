/**
 * The editor's top bar and its ⋮ menu: back, the note's
 * title over `PERSONAL / EXAMPLE.MD`, the save state (✓ SAVED / ● SAVING), and ⋮.
 *
 * Menu: Rename, Move to…, Pin note, Copy path, Share, Export PDF, Version history, divider, Lock note, Move to trash (red).
 */
package org.kurodev.dotnote.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineMenu
import org.kurodev.dotnote.ui.dotline.DotlineMenuDivider
import org.kurodev.dotnote.ui.dotline.DotlineMenuItem
import org.kurodev.dotnote.ui.dotline.MoreButton
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.dotline.TopBar
import org.kurodev.dotnote.ui.theme.Dotline

/** What the editor menu can do; the screen decides how. */
enum class EditorMenuAction { Find, Focus, ModeSwitch, Toolbar, Rename, Move, Pin, Share, ExportPdf, History, Lock, Trash }

/**
 * @param title the note's title ("Example"), [location] the label under it ("PERSONAL / EXAMPLE.MD").
 * @param saveState shown before ⋮; `null` hides it (Preview mode, mockup).
 * @param pinned whether the menu says "Unpin note" instead of "Pin note".
 */
@Composable
fun EditorTopBar(
    title: String,
    location: String,
    saveState: SaveState?,
    pinned: Boolean,
    modeSwitchHidden: Boolean,
    toolbarHidden: Boolean,
    onBack: () -> Unit,
    onMenuAction: (EditorMenuAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val select = { action: EditorMenuAction ->
        menuOpen = false
        onMenuAction(action)
    }
    TopBar(modifier) {
        ScreenTitleAction(DotlineIcons.Back, stringResource(R.string.editor_back_to_files), onBack)
        Column(Modifier.weight(1f)) {
            Text(title, style = Dotline.type.headline, color = Dotline.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(location, style = Dotline.type.label, color = Dotline.colors.inkFaint, maxLines = 1, overflow = TextOverflow.StartEllipsis)
        }
        if (saveState != null) SaveStateLabel(saveState)
        // The menu opens below the Box that holds its anchor.
        Box {
            MoreButton(
                onClick = { menuOpen = true },
                contentDescription = stringResource(R.string.editor_note_actions),
                open = menuOpen,
                tint = Dotline.colors.ink,
                filled = true,
            )
            DotlineMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DotlineMenuItem(stringResource(R.string.find_in_note), DotlineIcons.Search, onClick = { select(EditorMenuAction.Find) })
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(R.string.editor_focus_mode),
                    DotlineIcons.Maximize,
                    onClick = { select(EditorMenuAction.Focus) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(if (toolbarHidden) R.string.editor_show_toolbar else R.string.editor_hide_toolbar),
                    DotlineIcons.Sliders,
                    onClick = { select(EditorMenuAction.Toolbar) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(if (modeSwitchHidden) R.string.editor_show_mode_switch else R.string.editor_hide_mode_switch),
                    if (modeSwitchHidden) DotlineIcons.Eye else DotlineIcons.EyeOff,
                    onClick = { select(EditorMenuAction.ModeSwitch) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(stringResource(R.string.editor_rename), DotlineIcons.Edit, onClick = { select(EditorMenuAction.Rename) })
                DotlineMenuDivider()
                DotlineMenuItem(stringResource(R.string.editor_move_to), DotlineIcons.MoveTo, onClick = { select(EditorMenuAction.Move) })
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(if (pinned) R.string.editor_unpin_note else R.string.editor_pin_note),
                    DotlineIcons.Pin,
                    onClick = { select(EditorMenuAction.Pin) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(stringResource(R.string.editor_share), DotlineIcons.Share, onClick = { select(EditorMenuAction.Share) })
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(R.string.editor_export_pdf),
                    DotlineIcons.FileDown,
                    onClick = { select(EditorMenuAction.ExportPdf) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(R.string.history_title),
                    DotlineIcons.History,
                    onClick = { select(EditorMenuAction.History) },
                )
                DotlineMenuDivider()
                DotlineMenuItem(stringResource(R.string.editor_lock_note), DotlineIcons.Lock, onClick = { select(EditorMenuAction.Lock) })
                DotlineMenuDivider()
                DotlineMenuItem(
                    stringResource(R.string.editor_move_to_trash),
                    DotlineIcons.Trash,
                    destructive = true,
                    onClick = { select(EditorMenuAction.Trash) },
                )
            }
        }
    }
}

/** ✓ SAVED, ● SAVING, or NOT SAVED (red) after a failed save. */
@Composable
private fun SaveStateLabel(state: SaveState) {
    val colors = Dotline.colors
    Row(
        Modifier.padding(end = Dotline.space.s1),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (state) {
            SaveState.Saved -> {
                Icon(DotlineIcons.Check, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(14.dp))
                Text(
                    stringResource(R.string.editor_saved).uppercase(),
                    style = Dotline.type.label,
                    color = colors.inkMuted,
                )
            }
            SaveState.Saving ->
                Text("● " + stringResource(R.string.editor_saving).uppercase(), style = Dotline.type.label, color = colors.inkMuted)
            is SaveState.Failed ->
                Text(stringResource(R.string.editor_not_saved).uppercase(), style = Dotline.type.label, color = colors.accentText)
        }
    }
}
