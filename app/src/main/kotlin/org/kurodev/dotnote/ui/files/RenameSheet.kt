/**
 * Rename sheet: the name without its extension, fully selected, with the fixed
 * `.md` suffix for notes. The file is renamed on disk; open notes follow it.
 */
package org.kurodev.dotnote.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.UiText
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineTextField
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun RenameSheet(
    path: VaultPath,
    isFolder: Boolean,
    existingNames: List<String>,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val suffix =
        when {
            isFolder -> null
            NoteNames.isLockedNote(path) -> ".md.age"
            else -> ".md"
        }
    val current = if (isFolder) path.name else Paths.noteTitle(path)
    // Start with the whole name selected, so typing replaces it.
    val name = rememberTextFieldState(initialText = current, initialSelection = TextRange(0, current.length))
    val focus = remember { FocusRequester() }
    val typed = name.text.toString()
    // The item's own name doesn't count as "taken" (renaming only the letter case is allowed).
    val others = existingNames.filter { it != path.name }
    val error = if (typed.isBlank()) UiText.res(R.string.files_name_empty) else nameError(typed, suffix, others)
    val rename = {
        if (error == null && typed != current) {
            onRename(typed)
        } else if (typed == current) {
            onDismiss()
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }

    DotlineBottomSheet(onDismissRequest = onDismiss, bottomPadding = Dotline.space.s4) {
        Column(Modifier.padding(horizontal = Dotline.space.s1), verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
            Text(
                stringResource(if (isFolder) R.string.files_rename_folder else R.string.files_rename_note),
                style = Dotline.type.title,
                color = Dotline.colors.ink,
            )
            Text(
                stringResource(R.string.files_in_folder, displayFolder(path.parent ?: VaultPath.ROOT)),
                style = Dotline.type.data,
                color = Dotline.colors.inkMuted,
            )
        }
        DotlineTextField(
            inSheet = true,
            state = name,
            label = stringResource(R.string.files_name),
            suffix = suffix,
            helperText = stringResource(if (isFolder) R.string.files_rename_folder_helper else R.string.files_rename_note_helper),
            errorText = error?.asString(),
            onKeyboardAction = { rename() },
            textFieldModifier = Modifier.focusRequester(focus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            SecondaryButton(stringResource(R.string.files_cancel), onClick = onDismiss, compact = true, modifier = Modifier.weight(1f))
            PrimaryButton(
                stringResource(R.string.files_rename),
                onClick = rename,
                compact = true,
                enabled = error == null,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
