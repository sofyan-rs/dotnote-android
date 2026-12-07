/**
 * The Files tab, and the empty vault when there are no notes yet.
 *
 * Shows the open-notes row and the vault tree. The ⋮ of a row (or a long press) opens the
 * note or folder actions sheet. The floating "+" offers New note, New folder and Today's note
 * (the daily note); the header has Search.
 * Deleting shows a snackbar with UNDO (2.6).
 */
package org.kurodev.dotnote.ui.files

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.CreateFabChoice
import org.kurodev.dotnote.ui.dotline.CreateFabScrim
import org.kurodev.dotnote.ui.dotline.CreateMenu
import org.kurodev.dotnote.ui.dotline.DotArt
import org.kurodev.dotnote.ui.dotline.DotArtPatterns
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineSnackbarHost
import org.kurodev.dotnote.ui.dotline.FolderTile
import org.kurodev.dotnote.ui.dotline.GridBreadcrumb
import org.kurodev.dotnote.ui.dotline.LayoutToggle
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.LocalNavRail
import org.kurodev.dotnote.ui.dotline.MainTab
import org.kurodev.dotnote.ui.dotline.NoteTile
import org.kurodev.dotnote.ui.dotline.OpenNoteCard
import org.kurodev.dotnote.ui.dotline.OpenNotesRow
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.ScreenTitle
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.dotline.SecondaryButton
import org.kurodev.dotnote.ui.dotline.SectionLabel
import org.kurodev.dotnote.ui.dotline.TreeRow
import org.kurodev.dotnote.ui.dotline.showDotlineSnackbar
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.navigation.DimChromeWhile
import org.kurodev.dotnote.ui.navigation.LocalBottomNavSpace
import org.kurodev.dotnote.ui.navigation.LocalCreateMenu
import org.kurodev.dotnote.ui.navigation.MainTabs
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.vaults.VaultSwitcherSheet
import org.kurodev.dotnote.ui.welcome.OpenFolderFlow
import org.kurodev.dotnote.vault.VaultEvent

/** Which sheet is open on the Files screen, if any. */
sealed interface FilesSheet {
    data class NewItem(
        val dir: VaultPath,
        val folder: Boolean,
    ) : FilesSheet

    data class FolderActions(
        val path: VaultPath,
    ) : FilesSheet

    data class NoteActions(
        val path: VaultPath,
    ) : FilesSheet

    data class Rename(
        val path: VaultPath,
    ) : FilesSheet

    /** Long press on an open-note card: pin, close, close others. */
    data class OpenNoteActions(
        val path: VaultPath,
    ) : FilesSheet
}

@Composable
fun FilesScreen(
    onOpenNote: (VaultPath) -> Unit,
    onMoveItem: (VaultPath) -> Unit,
    onManageVaults: () -> Unit,
    onCloneFromGit: () -> Unit,
    onSearch: () -> Unit,
    onSync: () -> Unit,
    onDailyNote: () -> Unit,
    onLockNote: (VaultPath) -> Unit,
) {
    val viewModel = dotnoteViewModel { FilesViewModel(it.vaultStore) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<FilesSheet?>(null) }
    var vaultSwitcherOpen by remember { mutableStateOf(false) }
    var openFolderOpen by remember { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Rescan when the screen appears, and poll for outside changes while it's visible.
    LifecycleStartEffect(Unit) {
        viewModel.onStart()
        onStopOrDispose { viewModel.onStop() }
    }

    // One-time events from the store: errors and "moved to trash · UNDO".
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            // Resolved when shown, so the text is in the app's current language.
            val resources = context.resources
            when (event) {
                is VaultEvent.Error -> snackbars.showDotlineSnackbar(event.message.resolve(resources), actionLabel = null)
                is VaultEvent.Trashed -> {
                    val name =
                        org.kurodev.dotnote.core.Paths
                            .noteTitle(event.item.originalPath)
                    val result =
                        snackbars.showDotlineSnackbar(
                            resources.getString(R.string.files_moved_to_trash, name),
                            actionLabel = resources.getString(R.string.files_undo),
                        )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoTrash(event.item)
                }
                is VaultEvent.Moved -> Unit
            }
        }
    }

    val openNote = { path: VaultPath ->
        viewModel.openNote(path)
        onOpenNote(path)
    }
    // In the Grid, new notes and folders go into the folder on screen.
    val newItemDir = if (ui.listLayout) VaultPath.ROOT else ui.gridFolder
    // Grid and List are different lists, each with its own header and LayoutToggle: after a
    // switch, the new toggle slides its pill over from the other segment.
    var layoutSwitched by remember { mutableStateOf(false) }
    val changeLayout = { list: Boolean ->
        layoutSwitched = true
        viewModel.setListLayout(list)
    }

    // Grid: system back goes up one folder before it leaves the tab.
    BackHandler(enabled = !ui.listLayout && !ui.gridFolder.isRoot) {
        viewModel.openGridFolder(ui.gridFolder.parent ?: VaultPath.ROOT)
    }

    // The "+" button's menu (New note, New folder); Back closes it first.
    // The "+" itself is in the bottom nav, so the nav host owns whether the menu is open.
    val createMenu: MutableState<Boolean> = LocalCreateMenu.current ?: remember { mutableStateOf(false) }
    var createOpen by createMenu
    BackHandler(enabled = createOpen) { createOpen = false }
    // The scrim only covers this screen: the bottom nav and status bar dim with it.
    DimChromeWhile(createOpen)

    MainTabs(
        scrim = { CreateFabScrim(expanded = createOpen, onDismiss = { createOpen = false }) },
        overlay = {
            val rail = LocalNavRail.current
            val createMenu: @Composable (Modifier) -> Unit = { menuModifier ->
                CreateMenu(
                    expanded = createOpen,
                    onExpandedChange = { createOpen = it },
                    choices =
                        listOf(
                            CreateFabChoice(stringResource(R.string.files_new_note), DotlineIcons.NewNote) {
                                sheet = FilesSheet.NewItem(newItemDir, folder = false)
                            },
                            CreateFabChoice(stringResource(R.string.files_new_folder), DotlineIcons.NewFolder) {
                                sheet = FilesSheet.NewItem(newItemDir, folder = true)
                            },
                            // Last, so it sits right above the "+", under the thumb.
                            CreateFabChoice(stringResource(R.string.files_daily_note), DotlineIcons.Calendar, onDailyNote),
                        ),
                    modifier = menuModifier,
                )
            }
            // The nav's own 12 dp margin is the gap above the pill for the toast and the menu.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                DotlineSnackbarHost(snackbars, icon = DotlineIcons.Trash, bottomMargin = 0.dp)
                // Above the "+", which is in the middle of the bottom nav.
                if (ui.loaded && !rail) createMenu(Modifier)
            }
            // With a rail the "+" is in the middle of the rail: the menu opens to its right.
            if (ui.loaded && rail) createMenu(Modifier.align(Alignment.CenterStart).padding(start = Dotline.space.s3))
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(
                title = ui.vaultName.uppercase(),
                onTitleClick = { vaultSwitcherOpen = true },
                subline =
                    if (ui.loaded) {
                        pluralStringResource(R.plurals.files_note_count, ui.noteCount, ui.noteCount)
                    } else {
                        stringResource(R.string.files_reading)
                    },
                actions = {
                    ScreenTitleAction(DotlineIcons.Sync, stringResource(R.string.dotline_tab_sync), onSync)
                    ScreenTitleAction(DotlineIcons.Search, stringResource(R.string.files_search_notes), onSearch)
                },
            )
            if (ui.isEmpty) {
                EmptyVault(
                    onNewNote = { sheet = FilesSheet.NewItem(VaultPath.ROOT, folder = false) },
                    onNewFolder = { sheet = FilesSheet.NewItem(VaultPath.ROOT, folder = true) },
                )
            } else if (!ui.listLayout) {
                CompositionLocalProvider(LocalLayoutSwitched provides layoutSwitched) {
                    FileGrid(
                        ui = ui,
                        onOpenNote = openNote,
                        onCardActions = { card -> sheet = FilesSheet.OpenNoteActions(card.path) },
                        onOpenFolder = viewModel::openGridFolder,
                        onFolderActions = { path -> sheet = FilesSheet.FolderActions(path) },
                        onNoteActions = { path -> sheet = FilesSheet.NoteActions(path) },
                        onLayoutChange = changeLayout,
                    )
                }
            } else {
                CompositionLocalProvider(LocalLayoutSwitched provides layoutSwitched) {
                    FileList(
                        ui = ui,
                        onOpenNote = openNote,
                        onCardActions = { card -> sheet = FilesSheet.OpenNoteActions(card.path) },
                        onToggleFolder = viewModel::toggleFolder,
                        onRowActions = { row ->
                            sheet = if (row.isFolder) FilesSheet.FolderActions(row.path) else FilesSheet.NoteActions(row.path)
                        },
                        onLayoutChange = changeLayout,
                    )
                }
            }
        }
    }

    if (vaultSwitcherOpen) {
        VaultSwitcherSheet(
            onManage = onManageVaults,
            onOpenFolder = {
                vaultSwitcherOpen = false
                openFolderOpen = true
            },
            onCloneFromGit = {
                vaultSwitcherOpen = false
                onCloneFromGit()
            },
            onDismiss = { vaultSwitcherOpen = false },
        )
    }
    OpenFolderFlow(open = openFolderOpen, lostAccessTo = null, onDismiss = { openFolderOpen = false }, onVaultOpened = {})

    when (val current = sheet) {
        null -> Unit
        is FilesSheet.NewItem ->
            NewItemSheet(
                initialDir = current.dir,
                initialFolder = current.folder,
                folders = viewModel.allFolders(),
                existingNames = { dir ->
                    viewModel
                        .node(dir)
                        ?.children
                        ?.map { it.name }
                        .orEmpty()
                },
                onCreate = { dir, name, folder ->
                    if (folder) {
                        viewModel.createFolder(dir, name) { sheet = null }
                    } else {
                        viewModel.createNote(dir, name) { created ->
                            sheet = null
                            openNote(created)
                        }
                    }
                },
                onDismiss = { sheet = null },
            )
        is FilesSheet.FolderActions ->
            FolderActionsSheet(
                node = viewModel.node(current.path),
                onNewNote = { sheet = FilesSheet.NewItem(current.path, folder = false) },
                onNewFolder = { sheet = FilesSheet.NewItem(current.path, folder = true) },
                onRename = { sheet = FilesSheet.Rename(current.path) },
                onMove = {
                    sheet = null
                    onMoveItem(current.path)
                },
                onTrash = {
                    sheet = null
                    viewModel.trash(current.path)
                },
                onDismiss = { sheet = null },
            )
        is FilesSheet.NoteActions ->
            NoteActionsSheet(
                path = current.path,
                charCount = viewModel.charCount(current.path),
                pinned = ui.openNotes.isNotEmpty() && viewModel.isPinned(current.path),
                onPin = {
                    viewModel.togglePin(current.path)
                    sheet = null
                },
                onShare = {
                    sheet = null
                    viewModel.share(context, current.path)
                },
                onRename = { sheet = FilesSheet.Rename(current.path) },
                onMove = {
                    sheet = null
                    onMoveItem(current.path)
                },
                onLock = {
                    sheet = null
                    onLockNote(current.path)
                },
                onTrash = {
                    sheet = null
                    viewModel.trash(current.path)
                },
                onDismiss = { sheet = null },
            )
        is FilesSheet.OpenNoteActions -> {
            val card = ui.openNotes.firstOrNull { it.path == current.path }
            OpenNoteActionsSheet(
                title = card?.title ?: current.path.name,
                pinned = card?.isPinned == true,
                onPin = { viewModel.togglePin(current.path) },
                onClose = { viewModel.closeOpenNote(current.path) },
                onCloseOthers = { viewModel.closeOtherOpenNotes(current.path) },
                onCloseAll = { viewModel.closeUnpinnedOpenNotes() },
                onDismiss = { sheet = null },
            )
        }
        is FilesSheet.Rename ->
            RenameSheet(
                path = current.path,
                isFolder = viewModel.node(current.path)?.isDir == true,
                existingNames =
                    viewModel
                        .node(current.path.parent ?: VaultPath.ROOT)
                        ?.children
                        ?.map { it.name }
                        .orEmpty(),
                onRename = { newName -> viewModel.rename(current.path, newName) { sheet = null } },
                onDismiss = { sheet = null },
            )
    }
}

@Composable
private fun FileList(
    ui: FilesUi,
    onOpenNote: (VaultPath) -> Unit,
    onCardActions: (OpenNoteUi) -> Unit,
    onToggleFolder: (VaultPath) -> Unit,
    onRowActions: (TreeRowUi) -> Unit,
    onLayoutChange: (Boolean) -> Unit,
) {
    // Bottom padding keeps the last row clear of the floating nav.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomNavSpace.current + Dotline.space.s4)) {
        if (ui.openNotes.isNotEmpty()) {
            item(key = "open-notes") {
                OpenNotesSection(ui.openNotes, onOpenNote, onCardActions)
            }
        }
        item(key = "vault-label") {
            VaultHeader(listLayout = true, onLayoutChange = onLayoutChange, Modifier.padding(bottom = Dotline.space.s3)) {
                // Same label as the grid at the root: the folders at the top of the vault.
                val folders = ui.rows.count { it.depth == 0 && it.isFolder }
                SectionLabel(
                    if (folders == 0) stringResource(R.string.files_vault) else stringResource(R.string.files_folders_label, folders),
                )
            }
        }
        item(key = "tree") {
            // One rounded group around all rows. Fine for typical vaults; a very large vault
            // would be better as separate lazy items.
            ListGroup(Modifier.padding(horizontal = Dotline.space.s4)) {
                ui.rows.forEachIndexed { index, row ->
                    if (index > 0) ListDivider()
                    TreeRow(
                        name = row.name,
                        depth = row.depth,
                        isFolder = row.isFolder,
                        onClick = { if (row.isFolder) onToggleFolder(row.path) else onOpenNote(row.path) },
                        expanded = row.expanded,
                        count = row.count,
                        subtitle = row.subtitle?.asString(),
                        isLocked = row.isLocked,
                        selected = row.selected,
                        onLongClick = { onRowActions(row) },
                        onMoreClick = { onRowActions(row) },
                    )
                }
            }
        }
    }
}

/** The horizontal OPEN NOTES row with its label. */
@Composable
private fun OpenNotesSection(
    openNotes: List<OpenNoteUi>,
    onOpenNote: (VaultPath) -> Unit,
    onCardActions: (OpenNoteUi) -> Unit,
) {
    Column(Modifier.padding(top = Dotline.space.s2), verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
        SectionLabel(stringResource(R.string.files_open_notes), Modifier.padding(horizontal = Dotline.space.s4))
        OpenNotesRow(openNotes, key = { it.path.value }) { card ->
            OpenNoteCard(
                name = card.title,
                caption = card.caption.asString(),
                onClick = { onOpenNote(card.path) },
                icon = if (card.isLocked) DotlineIcons.Lock else DotlineIcons.Note,
                isCurrent = card.isCurrent,
                isPinned = card.isPinned,
                onLongClick = { onCardActions(card) },
                onLongClickLabel = stringResource(R.string.files_pin_or_close),
            )
        }
    }
}

/** The layout was just switched on this screen (see LayoutToggle's slideIn). */
private val LocalLayoutSwitched = compositionLocalOf { false }

/** The row above the vault's contents: [label] (VAULT, or the grid breadcrumb) and the layout toggle. */
@Composable
private fun VaultHeader(
    listLayout: Boolean,
    onLayoutChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    topPadding: Dp = Dotline.space.s3,
    label: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = Dotline.space.s4, end = Dotline.space.s4, top = topPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { label() }
        Spacer(Modifier.width(Dotline.space.s2))
        LayoutToggle(listLayout = listLayout, onChange = onLayoutChange, slideIn = LocalLayoutSwitched.current)
    }
}

/**
 * The Grid layout: one folder at a time. Folders as tiles on top, then the folder's notes as
 * cards with a snippet in a staggered 2-column grid, newest first. The open-notes row only
 * shows at the vault root, so a folder's contents get the room.
 */
@Composable
private fun FileGrid(
    ui: FilesUi,
    onOpenNote: (VaultPath) -> Unit,
    onCardActions: (OpenNoteUi) -> Unit,
    onOpenFolder: (VaultPath) -> Unit,
    onFolderActions: (VaultPath) -> Unit,
    onNoteActions: (VaultPath) -> Unit,
    onLayoutChange: (Boolean) -> Unit,
) {
    val atRoot = ui.gridFolder.isRoot
    val gridState = rememberLazyStaggeredGridState()
    // A new folder starts at the top.
    LaunchedEffect(ui.gridFolder) { gridState.scrollToItem(0) }
    LazyVerticalStaggeredGrid(
        columns = GridColumns,
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = Dotline.space.s4,
                end = Dotline.space.s4,
                bottom = LocalBottomNavSpace.current + Dotline.space.s4,
            ),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
        verticalItemSpacing = Dotline.space.s3,
    ) {
        if (atRoot && ui.openNotes.isNotEmpty()) {
            item(key = "open-notes", span = StaggeredGridItemSpan.FullLine) {
                Box(Modifier.fullBleed(Dotline.space.s4)) { OpenNotesSection(ui.openNotes, onOpenNote, onCardActions) }
            }
        }
        item(key = "vault-header", span = StaggeredGridItemSpan.FullLine) {
            VaultHeader(
                listLayout = false,
                onLayoutChange = onLayoutChange,
                modifier = Modifier.fullBleed(Dotline.space.s4),
                // Below the open-notes row the grid's own item spacing is the gap already.
                topPadding = if (atRoot && ui.openNotes.isNotEmpty()) 0.dp else Dotline.space.s3,
            ) {
                if (atRoot) {
                    // The folders come right below; with none, the label names the whole vault.
                    val label =
                        if (ui.gridFolders.isEmpty()) {
                            stringResource(R.string.files_vault)
                        } else {
                            stringResource(R.string.files_folders_label, ui.gridFolders.size)
                        }
                    SectionLabel(label)
                } else {
                    GridBreadcrumb(
                        crumbs = ui.gridCrumbs.map { it.name },
                        onCrumbClick = { index -> onOpenFolder(ui.gridCrumbs[index].path) },
                        onBack = { onOpenFolder(ui.gridFolder.parent ?: VaultPath.ROOT) },
                    )
                }
            }
        }
        items(ui.gridFolders, key = { "d:" + it.path.value }) { folder ->
            FolderTile(
                name = folder.name,
                caption = folder.caption.asString(),
                onClick = { onOpenFolder(folder.path) },
                onLongClick = { onFolderActions(folder.path) },
            )
        }
        if (ui.gridNotes.isNotEmpty()) {
            item(key = "notes-label", span = StaggeredGridItemSpan.FullLine) {
                Row(Modifier.fillMaxWidth().padding(top = if (ui.gridFolders.isEmpty()) 0.dp else Dotline.space.s3)) {
                    SectionLabel(stringResource(R.string.files_notes_label, ui.gridNotes.size), Modifier.weight(1f))
                    SectionLabel(stringResource(R.string.files_recent_first))
                }
            }
        }
        items(ui.gridNotes, key = { "n:" + it.path.value }) { note ->
            NoteTile(
                title = note.title,
                snippet = note.snippet,
                meta = note.meta.asString(),
                onClick = { onOpenNote(note.path) },
                isLocked = note.isLocked,
                isCurrent = note.isCurrent,
                isPinned = note.isPinned,
                onLongClick = { onNoteActions(note.path) },
            )
        }
        if (ui.gridFolders.isEmpty() && ui.gridNotes.isEmpty()) {
            item(key = "empty-folder", span = StaggeredGridItemSpan.FullLine) {
                Text(
                    stringResource(R.string.files_folder_empty_hint),
                    style = Dotline.type.body,
                    color = Dotline.colors.inkMuted,
                    modifier = Modifier.padding(vertical = Dotline.space.s5),
                )
            }
        }
    }
}

/**
 * Lets a full-width grid item reach [inset] past both sides of its slot, undoing the grid's side
 * padding: the open-notes row scrolls to the screen edges, and the shared header pads itself.
 */
private fun Modifier.fullBleed(inset: androidx.compose.ui.unit.Dp): Modifier =
    layout { measurable, constraints ->
        val extra = (inset * 2).roundToPx()
        val width = constraints.maxWidth + extra
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
    }

/**
 * The grid's columns: as many ~[GridTileWidth] tiles as fit (5 or so on a tablet), never fewer
 * than 2 (a phone), all the same width.
 */
private object GridColumns : StaggeredGridCells {
    override fun Density.calculateCrossAxisCellSizes(
        availableSize: Int,
        spacing: Int,
    ): IntArray {
        val count = maxOf(2, (availableSize + spacing) / (GridTileWidth.roundToPx() + spacing))
        val cell = (availableSize - spacing * (count - 1)) / count
        val rest = availableSize - spacing * (count - 1) - cell * count
        // The few pixels left over go to the first columns, so the row is exactly full.
        return IntArray(count) { cell + if (it < rest) 1 else 0 }
    }
}

/** The tile width the grid aims for when it picks how many columns fit. */
private val GridTileWidth = 220.dp

/** No notes yet. */
@Composable
private fun EmptyVault(
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(start = Dotline.space.s6, end = Dotline.space.s6, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(Dotline.space.s5, Alignment.CenterVertically),
    ) {
        DotArt(DotArtPatterns.EmptyFolder, contentDescription = null)
        Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
            Text(stringResource(R.string.files_empty_title), style = Dotline.type.title, color = Dotline.colors.ink)
            Text(
                stringResource(R.string.files_empty_body),
                style = Dotline.type.body,
                color = Dotline.colors.inkMuted,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3)) {
            PrimaryButton(stringResource(R.string.files_new_note), onClick = onNewNote, icon = DotlineIcons.Plus, compact = true)
            SecondaryButton(stringResource(R.string.files_new_folder), onClick = onNewFolder, compact = true)
        }
    }
}
