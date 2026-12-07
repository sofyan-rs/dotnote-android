/**
 * "Change vault" sheet, opened from the vault name on the Files tab: a radio list of
 * the saved vaults, Manage (→ Vaults tab), Open folder, Clone repo, and "Open {name}".
 */
package org.kurodev.dotnote.ui.vaults

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.RadioDot
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun VaultSwitcherSheet(
    onManage: () -> Unit,
    onOpenFolder: () -> Unit,
    onCloneFromGit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel = dotnoteViewModel { VaultsViewModel(it) }
    val vaults by viewModel.vaults.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = vaults.firstOrNull { it.vault.id == selectedId } ?: vaults.firstOrNull { it.isOpen }

    DotlineBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dotline.space.s1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.vaults_change_vault), style = Dotline.type.title, color = Dotline.colors.ink)
            Text(
                stringResource(R.string.vaults_manage),
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
                modifier =
                    Modifier
                        .clickable(role = Role.Button) {
                            onDismiss()
                            onManage()
                        }.padding(Dotline.space.s3),
            )
        }
        ListGroup(inSheet = true) {
            vaults.forEachIndexed { index, item ->
                if (index > 0) ListDivider()
                ListRow(
                    title = item.vault.name,
                    subtitle = item.meta.asString(),
                    subtitleIsData = true,
                    inSheet = true,
                    minHeight = 72.dp,
                    role = Role.RadioButton,
                    selected = item == selected,
                    onClick = { selectedId = item.vault.id },
                    trailing = { RadioDot(selected = item == selected, onClick = null) },
                )
            }
        }
        message?.let { Text(it.asString(), style = Dotline.type.bodyS, color = Dotline.colors.accentText) }
        Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
                SecondaryButton(
                    stringResource(R.string.vaults_open_folder),
                    onClick = onOpenFolder,
                    icon = DotlineIcons.Folder,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    stringResource(R.string.vaults_clone_repo),
                    onClick = onCloneFromGit,
                    icon = DotlineIcons.GitBranch,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
            }
            PrimaryButton(
                text = selected?.let { stringResource(R.string.vaults_open_named, it.vault.name) } ?: stringResource(R.string.vaults_open),
                onClick = {
                    val target = selected ?: return@PrimaryButton
                    if (viewModel.open(target.vault)) onDismiss()
                },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
