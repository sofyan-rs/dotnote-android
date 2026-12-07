/**
 * The note editor screen: connects [EditorViewModel] to [EditorContent], and runs
 * what needs Android: the lifecycle (save on stop, reload on start), the Photo Picker for images,
 * the clipboard, the share sheet, and the rename sheet.
 */
package org.kurodev.dotnote.ui.editor

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Reminders
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.reminders.ReminderScheduler
import org.kurodev.dotnote.ui.dotline.DotlineSnackbarHost
import org.kurodev.dotnote.ui.dotline.FormatAction
import org.kurodev.dotnote.ui.dotline.showDotlineSnackbar
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.files.RenameSheet
import org.kurodev.dotnote.ui.lock.SecureWindowEffect
import org.kurodev.dotnote.ui.rememberAppContainer
import org.kurodev.dotnote.vault.VaultEvent
import java.io.IOException

/**
 * @param path the note's vault-relative path, from the route.
 * @param onBack leaves the editor (also after the note was moved to the trash).
 * @param onMove opens "Move to…" for the note (its pending edits are saved first).
 * @param onNeedsUnlock the note is locked and the vault key isn't available.
 * @param onLockNote "Lock note" in the menu (handled by the locked-notes feature).
 */
@Composable
fun EditorScreen(
    path: String,
    /** A note just captured: open it ready to type (see [EditorUi.focusOnOpen]). */
    compose: Boolean = false,
    /** Text to select when the note opens (start to end), e.g. a search hit; null for none. */
    selection: Pair<Int, Int>? = null,
    onBack: () -> Unit,
    onMove: (VaultPath) -> Unit,
    onNeedsUnlock: (VaultPath) -> Unit,
    onLockNote: (VaultPath) -> Unit,
    /** Open another note (a link in Preview). */
    onOpenNote: (VaultPath) -> Unit = {},
    /** Switch to another open note (a tab); replaces this editor instead of stacking on it. */
    onSwitchNote: (VaultPath) -> Unit = {},
) {
    val viewModel =
        dotnoteViewModel(key = "editor:$path") { container ->
            EditorViewModel(VaultPath(path), AppEditorBackend(container), container.appScope, compose, selection)
        }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val pinned by viewModel.pinned.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbars = remember { SnackbarHostState() }
    var renaming by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(false) }

    // Reminders: a note with one (`- [ ] Pay @2026-12-01`) asks for notifications on Android 13+,
    // once per app run, so the reminder can show when it's due.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(viewModel) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
        snapshotFlow { viewModel.text.text.toString() }
            .filter { '@' in it && Reminders.find(it).isNotEmpty() }
            .first()
        if (!askedForNotifications && !ReminderScheduler.canNotify(context)) {
            askedForNotifications = true
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ON_START: reload if the file changed outside. ON_STOP (leaving, or app in background): save now.
    LifecycleStartEffect(viewModel) {
        viewModel.onStart()
        onStopOrDispose { viewModel.onStop() }
    }
    LaunchedEffect(ui.isLocked) {
        if (ui.isLocked) onNeedsUnlock(ui.path)
    }
    val container = rememberAppContainer()
    val openNotes =
        container.vaultStore.state
            .collectAsStateWithLifecycle()
            .value.openNotes.entries
    if (NoteNames.isLockedNote(ui.path)) {
        // A decrypted note: no screenshots, blank in Recents (ARCHITECTURE §8.2).
        SecureWindowEffect()
        // When the vault locks itself (5 min unused), leave: the plain text must not stay on screen.
        val unlocked by container.vaultLock.unlocked.collectAsStateWithLifecycle()
        val vaultState by container.vaultStore.state.collectAsStateWithLifecycle()
        LaunchedEffect(unlocked) {
            if (ui.loaded && vaultState.vault?.id !in unlocked) onNeedsUnlock(ui.path)
        }
    }
    // After a git sync changed this note on disk, reload it (if there are no unsaved edits).
    LaunchedEffect(viewModel) {
        container.syncController.changedFiles.collect { changed ->
            if (ui.path in changed) viewModel.onStart()
        }
    }
    // Errors from file operations (rename, image import, share) and from saving.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is VaultEvent.Error) snackbars.showDotlineSnackbar(event.message.resolve(resources), actionLabel = null)
        }
    }
    LaunchedEffect(saveState) {
        (saveState as? SaveState.Failed)?.let {
            val message = resources.getString(R.string.editor_not_saved_message, it.message.resolve(resources))
            snackbars.showDotlineSnackbar(message, actionLabel = null)
        }
    }

    // The Android Photo Picker: no storage permission needed, returns a content Uri.
    val pickImage =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val picked = readPickedImage(context, uri)
                    if (picked == null) {
                        snackbars.showDotlineSnackbar(resources.getString(R.string.editor_picture_read_failed), actionLabel = null)
                    } else {
                        viewModel.insertImage(picked.first, picked.second)
                    }
                }
            }
        }

    val actions =
        EditorActions(
            onBack = onBack,
            onMode = viewModel::setMode,
            onFormat = { action ->
                if (action == FormatAction.Image) {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else {
                    viewModel.format(action)
                }
            },
            onToggleTask = viewModel::toggleTask,
            onMenuAction = { action ->
                when (action) {
                    // Handled by the layout.
                    EditorMenuAction.Find, EditorMenuAction.ModeSwitch, EditorMenuAction.Toolbar, EditorMenuAction.Focus -> Unit
                    EditorMenuAction.Rename -> renaming = true
                    EditorMenuAction.Move -> viewModel.saveThen(onMove)
                    EditorMenuAction.Pin -> viewModel.togglePin()
                    EditorMenuAction.Share -> viewModel.share(context)
                    EditorMenuAction.ExportPdf -> viewModel.exportPdf(context)
                    EditorMenuAction.History -> history = true
                    EditorMenuAction.Lock -> viewModel.saveThen(onLockNote)
                    EditorMenuAction.Trash -> {
                        viewModel.trash()
                        onBack()
                    }
                }
            },
            readImage = viewModel::readImage,
            onSwitchNote = { target -> viewModel.saveThen { onSwitchNote(target) } },
            onCloseTab = { closed ->
                if (container.vaultStore.state.value.openNotes.entries
                        .any { it.path == closed && it.pinned }
                ) {
                    return@EditorActions
                }
                val tabs = container.vaultStore.state.value.openNotes.paths
                container.vaultStore.closeNote(closed)
                if (closed.value == path) {
                    // The note you are on is closed: go to its neighbour, or leave when it was the last.
                    val index = tabs.indexOf(closed)
                    val next = tabs.filter { it != closed }.let { it.getOrNull(index) ?: it.lastOrNull() }
                    viewModel.saveThen { if (next != null) onSwitchNote(next) else onBack() }
                }
            },
            onOpenNoteLink = { link ->
                scope.launch {
                    val target = viewModel.resolveNoteLink(link)
                    if (target ==
                        null
                    ) {
                        snackbars.showDotlineSnackbar(resources.getString(R.string.editor_link_not_in_vault, link), actionLabel = null)
                    } else {
                        viewModel.saveThen { onOpenNote(target) }
                    }
                }
            },
        )

    EditorContent(
        ui = ui,
        saveState = saveState,
        pinned = pinned,
        text = viewModel.text,
        actions = actions,
        openNotes = openNotes,
        overlay = { DotlineSnackbarHost(snackbars) },
    )

    if (history) {
        VersionHistorySheet(
            loadVersions = viewModel::versions,
            readVersion = viewModel::readVersion,
            locked =
                org.kurodev.dotnote.core.NoteNames
                    .isLockedNote(ui.path),
            onRestore = { content ->
                viewModel.restore(content)
                history = false
            },
            onDismiss = { history = false },
        )
    }

    if (renaming) {
        RenameSheet(
            path = ui.path,
            isFolder = false,
            existingNames = viewModel.siblingNames(),
            onRename = { newName -> viewModel.rename(newName) { renaming = false } },
            onDismiss = { renaming = false },
        )
    }
}

/** Reads a picked picture: its file name and bytes, or `null` if it can't be read. */
private suspend fun readPickedImage(
    context: Context,
    uri: Uri,
): Pair<String, ByteArray>? =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val name =
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "image"
            // Some apps give names without an extension; take it from the file's type then.
            val extension =
                android.webkit.MimeTypeMap
                    .getSingleton()
                    .getExtensionFromMimeType(resolver.getType(uri))
            val fullName = if ('.' !in name && extension != null) "$name.$extension" else name
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            fullName to bytes
        } catch (error: IOException) {
            android.util.Log.w("EditorScreen", "Couldn't read the picked image", error)
            null
        } catch (error: SecurityException) {
            android.util.Log.w("EditorScreen", "No access to the picked image", error)
            null
        }
    }

/** The notification permission was asked once in this app run (see the reminders effect above). */
private var askedForNotifications = false
