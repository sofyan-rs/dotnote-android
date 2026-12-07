/**
 * Ticking a task box on the note widget: flips `[ ]` ↔ `[x]` on that line of the note, saves it,
 * and redraws the widgets. The rest of the widget still opens the note.
 */
package org.kurodev.dotnote.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.DotnoteApp
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.TaskLines
import org.kurodev.dotnote.core.VaultPath

class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val vaultId = parameters[VAULT_ID] ?: return
        val path = parameters[NOTE_PATH] ?: return
        val line = parameters[LINE] ?: return
        val checked = parameters[CHECKED] ?: return
        val container = (context.applicationContext as DotnoteApp).container
        toggle(container, vaultId, VaultPath(path), line, checked)
        // Redraw even when nothing changed: a stale widget then shows the note as it is now.
        NoteWidgetData.refreshAll(context)
    }

    companion object {
        private val VAULT_ID = ActionParameters.Key<String>("vault_id")
        private val NOTE_PATH = ActionParameters.Key<String>("note_path")
        private val LINE = ActionParameters.Key<Int>("line")
        private val CHECKED = ActionParameters.Key<Boolean>("checked")

        /** The action for the box of [line], a task the widget shows as [checked]. */
        fun action(
            vaultId: String,
            path: String,
            line: PreviewLine,
        ) = actionRunCallback<ToggleTaskAction>(
            actionParametersOf(
                VAULT_ID to vaultId,
                NOTE_PATH to path,
                LINE to line.sourceLine,
                CHECKED to (line.kind == PreviewLineKind.DoneTask),
            ),
        )

        /**
         * Flips the task on [line] of [path] if it's still [checked] (see [TaskLines.toggle]).
         * The open vault saves through NoteFiles, so git sync and the editor see it like any
         * save; another vault's note is written directly. Returns whether the note changed.
         */
        suspend fun toggle(
            container: AppContainer,
            vaultId: String,
            path: VaultPath,
            line: Int,
            checked: Boolean,
        ): Boolean =
            withContext(Dispatchers.IO) {
                if (NoteNames.isLockedNote(path)) return@withContext false
                val vault =
                    container.settingsStore
                        .current()
                        .vaults
                        .firstOrNull { it.id == vaultId } ?: return@withContext false
                if (!container.vaultRegistry.hasAccess(vault)) return@withContext false
                try {
                    if (container.vaultStore.state.value.vault
                            ?.id == vaultId
                    ) {
                        val note = container.noteFiles.read(path)
                        val updated = TaskLines.toggle(note.text, line, checked) ?: return@withContext false
                        container.noteFiles.write(path, updated, note.lineEnding)
                    } else {
                        val fs = container.vaultRegistry.openFs(vault)
                        val updated = TaskLines.toggle(fs.read(path).decodeToString(), line, checked) ?: return@withContext false
                        fs.writeAtomic(path, updated.toByteArray())
                    }
                    true
                } catch (e: Exception) {
                    android.util.Log.w("NoteWidget", "Couldn't tick a task in $path", e)
                    false
                }
            }
    }
}
