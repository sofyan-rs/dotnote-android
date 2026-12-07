/**
 * DAILY NOTES on the More tab, for the open vault: the folder today's note goes in, and the note
 * it starts from (see core DailyNotes and Templates). Each row opens a sheet.
 */
package org.kurodev.dotnote.ui.vaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.DailyNotes
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.Search
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.settings.DailyNoteSettings
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineTextField
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotline.SectionLabel
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline

/** The open vault's daily note settings, or `null` while no vault is open. */
class DailyNotesViewModel(
    private val container: AppContainer,
) : ViewModel() {
    val settings: StateFlow<DailyNoteSettings?> =
        combine(container.settingsStore.settings, container.vaultStore.state) { settings, vaultState ->
            vaultState.vault?.let { settings.dailyNotes[it.id] ?: DailyNoteSettings() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setFolder(folder: VaultPath) = update { it.copy(folder = folder.value) }

    fun setTemplate(template: VaultPath?) = update { it.copy(template = template?.value) }

    /** The vault's notes that can be a template: every note that isn't locked, by path. */
    fun templateCandidates(): List<VaultPath> {
        val root = container.vaultStore.state.value.root ?: return emptyList()
        return Search
            .flattenFiles(root)
            .map { it.path }
            .filter { NoteNames.isNote(it) && !NoteNames.isLockedNote(it) }
            .sorted()
    }

    private fun update(change: (DailyNoteSettings) -> DailyNoteSettings) {
        val vaultId =
            container.vaultStore.state.value.vault
                ?.id ?: return
        viewModelScope.launch {
            container.settingsStore.update { settings ->
                val current = settings.dailyNotes[vaultId] ?: DailyNoteSettings()
                settings.copy(dailyNotes = settings.dailyNotes + (vaultId to change(current)))
            }
        }
    }
}

/** "DAILY NOTES" with its Folder and Template rows; nothing while no vault is open. */
@Composable
fun DailyNotesSection() {
    val viewModel = dotnoteViewModel { DailyNotesViewModel(it) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val daily = settings ?: return
    var sheet by remember { mutableStateOf<DailySheet?>(null) }
    val folder = DailyNotes.folder(daily.folder) ?: VaultPath(DailyNotes.DEFAULT_FOLDER)

    SectionLabel(stringResource(R.string.vaults_daily_notes), Modifier.padding(top = Dotline.space.s4))
    ListGroup {
        ListRow(
            stringResource(R.string.vaults_daily_folder),
            leadingIcon = DotlineIcons.Folder,
            onClick = { sheet = DailySheet.Folder },
            trailing = { ValueAndChevron(if (folder.isRoot) stringResource(R.string.vaults_daily_folder_top) else folder.value) },
        )
        ListDivider()
        ListRow(
            stringResource(R.string.vaults_daily_template),
            leadingIcon = DotlineIcons.Note,
            onClick = { sheet = DailySheet.Template },
            trailing = {
                ValueAndChevron(
                    daily.template?.let { Paths.noteTitle(VaultPath(it)) } ?: stringResource(R.string.vaults_daily_template_none),
                )
            },
        )
    }

    when (sheet) {
        DailySheet.Folder ->
            FolderSheet(
                current = folder,
                onSave = {
                    viewModel.setFolder(it)
                    sheet = null
                },
                onDismiss = { sheet = null },
            )
        DailySheet.Template ->
            TemplateSheet(
                notes = remember { viewModel.templateCandidates() },
                current = daily.template?.let(::VaultPath),
                onPick = {
                    viewModel.setTemplate(it)
                    sheet = null
                },
                onDismiss = { sheet = null },
            )
        null -> Unit
    }
}

private enum class DailySheet { Folder, Template }

@Composable
private fun ValueAndChevron(value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3), verticalAlignment = Alignment.CenterVertically) {
        // Long folder paths and note titles shouldn't push the chevron out.
        ListRowValue(value, modifier = Modifier.weight(1f, fill = false))
        ListRowChevron()
    }
}

/** Type the folder, like `Journal/Daily`; empty is the top folder. */
@Composable
private fun FolderSheet(
    current: VaultPath,
    onSave: (VaultPath) -> Unit,
    onDismiss: () -> Unit,
) {
    val text = rememberTextFieldState(initialText = current.value, initialSelection = TextRange(0, current.value.length))
    val focus = remember { FocusRequester() }
    val folder = DailyNotes.folder(text.text.toString())
    val save = { folder?.let(onSave) }
    LaunchedEffect(Unit) { focus.requestFocus() }

    DotlineBottomSheet(onDismissRequest = onDismiss, bottomPadding = Dotline.space.s4) {
        Text(
            stringResource(R.string.vaults_daily_folder_title),
            style = Dotline.type.title,
            color = Dotline.colors.ink,
            modifier = Modifier.padding(horizontal = Dotline.space.s1),
        )
        DotlineTextField(
            inSheet = true,
            state = text,
            label = stringResource(R.string.vaults_daily_folder),
            placeholder = DailyNotes.DEFAULT_FOLDER,
            helperText = stringResource(R.string.vaults_daily_folder_helper),
            errorText = if (folder == null) stringResource(R.string.vaults_daily_folder_invalid) else null,
            onKeyboardAction = { save() },
            textFieldModifier = Modifier.focusRequester(focus),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            SecondaryButton(stringResource(R.string.files_cancel), onClick = onDismiss, compact = true, modifier = Modifier.weight(1f))
            PrimaryButton(
                stringResource(R.string.vaults_daily_save),
                onClick = { save() },
                compact = true,
                enabled = folder != null,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Pick the template note (or none), with a filter for vaults with many notes. */
@Composable
private fun TemplateSheet(
    notes: List<VaultPath>,
    current: VaultPath?,
    onPick: (VaultPath?) -> Unit,
    onDismiss: () -> Unit,
) {
    val query = rememberTextFieldState()
    val typed = query.text.toString().trim()
    val shown = if (typed.isEmpty()) notes else notes.filter { it.value.contains(typed, ignoreCase = true) }

    DotlineBottomSheet(onDismissRequest = onDismiss, bottomPadding = Dotline.space.s4) {
        Column(Modifier.padding(horizontal = Dotline.space.s1), verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
            Text(stringResource(R.string.vaults_daily_template_title), style = Dotline.type.title, color = Dotline.colors.ink)
            Text(stringResource(R.string.vaults_daily_template_helper), style = Dotline.type.body, color = Dotline.colors.inkMuted)
        }
        DotlineTextField(
            inSheet = true,
            state = query,
            label = null,
            placeholder = stringResource(R.string.files_search_placeholder),
            leadingIcon = DotlineIcons.Search,
        )
        ListGroup(inSheet = true) {
            // A lazy list inside the sheet: a vault can have thousands of notes.
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                item {
                    TemplateOption(stringResource(R.string.vaults_daily_template_none), null, current == null) { onPick(null) }
                }
                itemsIndexed(shown) { _, path ->
                    ListDivider()
                    TemplateOption(Paths.noteTitle(path), path.parent?.takeIf { !it.isRoot }?.let { "/" + it.value }, path == current) {
                        onPick(path)
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateOption(
    title: String,
    folder: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ListRow(
        title,
        subtitle = folder,
        subtitleIsData = true,
        inSheet = true,
        role = Role.RadioButton,
        onClick = onClick,
        trailing = {
            if (selected) Icon(DotlineIcons.Check, contentDescription = stringResource(R.string.selected), tint = Dotline.colors.ink)
        },
    )
}
