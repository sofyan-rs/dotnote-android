/**
 * The vault's trash: what was deleted in the last 30 days, with Restore (back to the top of the
 * vault, since the old folder isn't remembered) and Delete permanently, plus "Empty trash".
 */
package org.kurodev.dotnote.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.TrashEntry
import org.kurodev.dotnote.ui.dotline.BottomActionBar
import org.kurodev.dotnote.ui.dotline.DestructiveButton
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineDialog
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.dotline.TopBar
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.dotline.safeDrawingPaddingExceptBottom
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.vault.VaultStore
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class TrashViewModel(
    private val vaultStore: VaultStore,
) : ViewModel() {
    /** Null until the first read finishes. */
    private val _items = MutableStateFlow<List<TrashEntry>?>(null)
    val items: StateFlow<List<TrashEntry>?> = _items

    fun load() {
        viewModelScope.launch { _items.value = vaultStore.trashEntries() }
    }

    fun restore(entry: TrashEntry) {
        viewModelScope.launch { if (vaultStore.restoreFromTrash(entry) != null) _items.update { it?.minus(entry) } }
    }

    fun deleteForever(entry: TrashEntry) {
        viewModelScope.launch { if (vaultStore.deleteFromTrash(entry)) _items.update { it?.minus(entry) } }
    }

    fun empty() {
        viewModelScope.launch { if (vaultStore.emptyTrash()) _items.value = emptyList() }
    }
}

@Composable
fun TrashScreen(onBack: () -> Unit) {
    val viewModel = dotnoteViewModel { TrashViewModel(it.vaultStore) }
    val items by viewModel.items.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<TrashEntry?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Dotline.colors.bg)
            .safeDrawingPaddingExceptBottom()
            .readableWidth(),
    ) {
        TopBar {
            ScreenTitleAction(DotlineIcons.Back, stringResource(R.string.trash_back), onBack)
            Text(
                stringResource(R.string.trash_label).uppercase(),
                style = Dotline.type.label,
                color = Dotline.colors.inkMuted,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s3),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s4),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s1)) {
                Text(stringResource(R.string.trash_title), style = Dotline.type.title, color = Dotline.colors.ink)
                Text(stringResource(R.string.trash_subtitle), style = Dotline.type.bodyS, color = Dotline.colors.inkMuted)
            }
            val list = items
            if (list != null && list.isEmpty()) {
                Text(stringResource(R.string.trash_empty), style = Dotline.type.bodyS, color = Dotline.colors.inkFaint)
            } else if (list != null) {
                ListGroup {
                    list.forEachIndexed { index, entry ->
                        if (index > 0) ListDivider()
                        ListRow(
                            title = entry.name,
                            subtitle = stringResource(R.string.trash_deleted_on, entry.day.format(dateFormat)),
                            leadingIcon = if (entry.isDir) DotlineIcons.Folder else DotlineIcons.Note,
                            onClick = { selected = entry },
                            onMoreClick = { selected = entry },
                        )
                    }
                }
            }
            Spacer(Modifier.height(Dotline.space.s4))
        }
        if (!items.isNullOrEmpty()) {
            BottomActionBar {
                DestructiveButton(
                    text = stringResource(R.string.trash_empty_action),
                    onClick = { confirmEmpty = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    selected?.let { entry ->
        DotlineBottomSheet(onDismissRequest = { selected = null }) {
            SheetHeader(
                icon = if (entry.isDir) DotlineIcons.Folder else DotlineIcons.Note,
                title = entry.name,
                subtitle = stringResource(R.string.trash_deleted_on, entry.day.format(dateFormat)),
            )
            ListGroup(inSheet = true) {
                ListRow(
                    stringResource(R.string.trash_restore),
                    subtitle = stringResource(R.string.trash_restore_subtitle),
                    leadingIcon = DotlineIcons.Refresh,
                    inSheet = true,
                    onClick = {
                        viewModel.restore(entry)
                        selected = null
                    },
                )
                ListDivider()
                ListRow(
                    stringResource(R.string.trash_delete_forever),
                    subtitle = stringResource(R.string.trash_delete_forever_subtitle),
                    leadingIcon = DotlineIcons.Trash,
                    destructive = true,
                    inSheet = true,
                    onClick = {
                        viewModel.deleteForever(entry)
                        selected = null
                    },
                )
            }
        }
    }

    if (confirmEmpty) {
        DotlineDialog(
            onDismissRequest = { confirmEmpty = false },
            title = stringResource(R.string.trash_empty_title),
            body = stringResource(R.string.trash_empty_body),
            dismissButton = {
                SecondaryButton(
                    stringResource(R.string.trash_cancel),
                    onClick = { confirmEmpty = false },
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
            },
            confirmButton = {
                DestructiveButton(
                    stringResource(R.string.trash_empty_action),
                    onClick = {
                        confirmEmpty = false
                        viewModel.empty()
                    },
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
            },
        )
    }
}
