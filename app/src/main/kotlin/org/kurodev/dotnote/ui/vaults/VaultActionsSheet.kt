/**
 * Actions for one vault: open, rename in the list, sync settings, notes password,
 * remove (with the confirm dialog of 6.4).
 *
 * Removing only forgets the vault: the folder and notes stay on the phone. ("Also delete the
 * folder" from the mockup is left out on purpose: Android has no trash for a picked folder, so it
 * would delete notes for good.)
 */
package org.kurodev.dotnote.ui.vaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import org.kurodev.dotnote.R
import org.kurodev.dotnote.settings.SavedVault
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DestructiveButton
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineDialog
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineTextField
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.theme.Dotline

private enum class Step { Actions, Rename, ConfirmRemove }

@Composable
fun VaultActionsSheet(
    vault: SavedVault,
    item: VaultUi?,
    viewModel: VaultsViewModel,
    navigation: VaultNavigation,
    onDismiss: () -> Unit,
) {
    var step by remember { mutableStateOf(Step.Actions) }
    // produceState runs the suspend check once and gives its result as state (null = checking).
    val hasPassword by produceState<Boolean?>(null, vault.id) { value = viewModel.hasPassword(vault) }

    /** Opens the vault first, then runs [then] (sync and password settings act on the open vault). */
    fun openThen(then: () -> Unit) {
        onDismiss()
        if (viewModel.open(vault)) then()
    }

    when (step) {
        Step.Actions ->
            DotlineBottomSheet(onDismissRequest = onDismiss) {
                SheetHeader(icon = DotlineIcons.Vault, title = vault.name, subtitle = item?.meta?.asString())
                ListGroup(inSheet = true) {
                    ListRow(
                        stringResource(R.string.vaults_open_vault),
                        leadingIcon = DotlineIcons.Folder,
                        inSheet = true,
                        onClick = { openThen(navigation.onOpenFiles) },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_rename_in_list),
                        leadingIcon = DotlineIcons.Edit,
                        inSheet = true,
                        onClick = { step = Step.Rename },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_sync_settings),
                        leadingIcon = DotlineIcons.Sync,
                        inSheet = true,
                        onClick = { openThen(navigation.onSyncSettings) },
                        trailing = { ListRowValue(stringResource(if (item?.syncOn == true) R.string.vaults_on else R.string.vaults_off)) },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_notes_password),
                        leadingIcon = DotlineIcons.Lock,
                        inSheet = true,
                        onClick = { openThen { navigation.onNotesPassword(hasPassword == true) } },
                        trailing = {
                            ListRowValue(stringResource(if (hasPassword == true) R.string.vaults_set else R.string.vaults_not_set))
                        },
                    )
                    ListDivider()
                    ListRow(
                        stringResource(R.string.vaults_remove_vault),
                        leadingIcon = DotlineIcons.RemoveVault,
                        destructive = true,
                        inSheet = true,
                        onClick = { step = Step.ConfirmRemove },
                    )
                }
            }
        Step.Rename -> RenameVaultSheet(vault, onRename = { viewModel.renameInList(vault, it) }, onDismiss = onDismiss)
        Step.ConfirmRemove ->
            DotlineDialog(
                onDismissRequest = onDismiss,
                title = stringResource(R.string.vaults_remove_title, vault.name),
                body = stringResource(R.string.vaults_remove_body),
                dismissButton = {
                    SecondaryButton(
                        stringResource(R.string.vaults_cancel),
                        onClick = onDismiss,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                },
                confirmButton = {
                    DestructiveButton(
                        stringResource(R.string.vaults_remove),
                        onClick = {
                            onDismiss()
                            viewModel.remove(vault, onNoVaultLeft = navigation.onNoVaultLeft)
                        },
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                },
            )
    }
}

/** Renames the vault in the list only; the folder on disk keeps its name. */
@Composable
private fun RenameVaultSheet(
    vault: SavedVault,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val name = rememberTextFieldState(vault.name, initialSelection = TextRange(0, vault.name.length))
    val focus = remember { FocusRequester() }
    val blank = name.text.isBlank()
    LaunchedEffect(Unit) { focus.requestFocus() }
    DotlineBottomSheet(onDismissRequest = onDismiss, bottomPadding = Dotline.space.s4) {
        SheetHeader(
            icon = DotlineIcons.Vault,
            title = stringResource(R.string.vaults_rename_in_list),
            subtitle = stringResource(R.string.vaults_rename_subtitle),
        )
        DotlineTextField(
            inSheet = true,
            state = name,
            label = stringResource(R.string.vaults_name),
            errorText = if (blank) stringResource(R.string.vaults_name_empty) else null,
            textFieldModifier = Modifier.focusRequester(focus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            SecondaryButton(stringResource(R.string.vaults_cancel), onClick = onDismiss, compact = true, modifier = Modifier.weight(1f))
            PrimaryButton(
                stringResource(R.string.vaults_rename),
                onClick = {
                    onRename(name.text.toString())
                    onDismiss()
                },
                enabled = !blank,
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
