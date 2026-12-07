/**
 * The ⋮ sheets of the file tree: folder actions and note actions.
 */
package org.kurodev.dotnote.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.VaultNode
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.QuickAction
import org.kurodev.dotnote.ui.dotline.QuickActionRow
import org.kurodev.dotnote.ui.dotline.SheetHeader

@Composable
fun FolderActionsSheet(
    node: VaultNode?,
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
    onCopyPath: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (node == null) {
        // The folder disappeared (deleted outside the app): close the sheet. A LaunchedEffect
        // runs after drawing, because a composable must not change state while it draws.
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val folders = node.children.count { it.isDir }
    val notes = node.children.size - folders
    val inside = countInside(node)

    DotlineBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            icon = DotlineIcons.Folder,
            title = node.name,
            subtitle =
                listOf(
                    displayFolder(node.path),
                    pluralStringResource(R.plurals.files_folder_count, folders, folders),
                    pluralStringResource(R.plurals.files_note_count, notes, notes),
                ).joinToString(" · "),
        )
        QuickActionRow(
            listOf(
                QuickAction(stringResource(R.string.files_new_note), DotlineIcons.NewNote, onNewNote),
                QuickAction(stringResource(R.string.files_new_folder), DotlineIcons.NewFolder, onNewFolder),
                QuickAction(stringResource(R.string.files_copy_path), DotlineIcons.Copy) {
                    onCopyPath()
                    onDismiss()
                },
            ),
        )
        ListGroup(inSheet = true) {
            ListRow(stringResource(R.string.files_rename_folder), leadingIcon = DotlineIcons.Edit, inSheet = true, onClick = onRename)
            ListDivider()
            ListRow(stringResource(R.string.files_move_to), leadingIcon = DotlineIcons.MoveTo, inSheet = true, onClick = onMove)
            ListDivider()
            ListRow(
                stringResource(R.string.files_move_to_trash),
                subtitle =
                    if (inside == 0) {
                        stringResource(R.string.files_folder_is_empty)
                    } else {
                        pluralStringResource(R.plurals.files_trash_with_items, inside, inside)
                    },
                leadingIcon = DotlineIcons.Trash,
                destructive = true,
                inSheet = true,
                onClick = onTrash,
            )
        }
    }
}

@Composable
fun NoteActionsSheet(
    path: VaultPath,
    charCount: Int?,
    pinned: Boolean,
    onPin: () -> Unit,
    onCopyPath: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onLock: () -> Unit,
    onTrash: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locked = NoteNames.isLockedNote(path)
    DotlineBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            icon = if (locked) DotlineIcons.Lock else DotlineIcons.Note,
            title = Paths.noteTitle(path),
            subtitle =
                listOfNotNull(
                    path.name,
                    charCount?.let { pluralStringResource(R.plurals.files_chars, it, it) },
                    if (locked) stringResource(R.string.files_locked) else null,
                ).joinToString(" · "),
        )
        QuickActionRow(
            listOf(
                QuickAction(stringResource(if (pinned) R.string.files_unpin else R.string.files_pin), DotlineIcons.Pin, onPin),
                QuickAction(stringResource(R.string.files_copy_path), DotlineIcons.Copy) {
                    onCopyPath()
                    onDismiss()
                },
                QuickAction(stringResource(R.string.files_share), DotlineIcons.Share, onShare),
            ),
        )
        ListGroup(inSheet = true) {
            ListRow(stringResource(R.string.files_rename), leadingIcon = DotlineIcons.Edit, inSheet = true, onClick = onRename)
            ListDivider()
            ListRow(stringResource(R.string.files_move_to), leadingIcon = DotlineIcons.MoveTo, inSheet = true, onClick = onMove)
            ListDivider()
            ListRow(
                stringResource(if (locked) R.string.files_unlock_note else R.string.files_lock_note),
                subtitle = stringResource(if (locked) R.string.files_unlock_note_subtitle else R.string.files_lock_note_subtitle),
                leadingIcon = DotlineIcons.Lock,
                inSheet = true,
                onClick = onLock,
            )
            ListDivider()
            ListRow(
                stringResource(R.string.files_move_to_trash),
                leadingIcon = DotlineIcons.Trash,
                destructive = true,
                inSheet = true,
                onClick = onTrash,
            )
        }
    }
}

/** Every item inside [node], at any depth (only what the tree shows). */
private fun countInside(node: VaultNode): Int = node.children.sumOf { 1 + countInside(it) }
