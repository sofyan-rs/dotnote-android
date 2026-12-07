package org.kurodev.dotnote.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.DotnoteApp
import org.kurodev.dotnote.core.Reminders
import org.kurodev.dotnote.core.TaskLines
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.widget.NoteWidgetData
import java.time.LocalDateTime

/**
 * A reminder notification's "Done" button: ticks the task in its note (found again by its text
 * and time, since lines move) and dismisses the notification.
 */
class ReminderDoneReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val vaultId = intent.getStringExtra(EXTRA_VAULT) ?: return
        val path = intent.getStringExtra(EXTRA_PATH)?.let(::VaultPath) ?: return
        val text = intent.getStringExtra(EXTRA_TEXT) ?: return
        val at = intent.getStringExtra(EXTRA_AT)?.let(LocalDateTime::parse) ?: return
        NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NOTIFICATION, 0))
        val container = (context.applicationContext as DotnoteApp).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                tick(container, vaultId, path, text, at)
                NoteWidgetData.refreshAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    /** Ticks the task. The open vault saves through NoteFiles (git sync, editor reload), another vault directly. */
    private suspend fun tick(
        container: AppContainer,
        vaultId: String,
        path: VaultPath,
        text: String,
        at: LocalDateTime,
    ) = withContext(Dispatchers.IO) {
        val vault =
            container.settingsStore
                .current()
                .vaults
                .firstOrNull { it.id == vaultId } ?: return@withContext
        if (!container.vaultRegistry.hasAccess(vault)) return@withContext
        try {
            if (container.vaultStore.state.value.vault
                    ?.id == vaultId
            ) {
                val note = container.noteFiles.read(path)
                val line = Reminders.findLine(note.text, text, at) ?: return@withContext
                val updated = TaskLines.toggle(note.text, line, checked = false) ?: return@withContext
                container.noteFiles.write(path, updated, note.lineEnding)
            } else {
                val fs = container.vaultRegistry.openFs(vault)
                val markdown = fs.read(path).decodeToString()
                val line = Reminders.findLine(markdown, text, at) ?: return@withContext
                val updated = TaskLines.toggle(markdown, line, checked = false) ?: return@withContext
                fs.writeAtomic(path, updated.toByteArray())
            }
        } catch (e: Exception) {
            android.util.Log.w("Reminders", "Couldn't tick the task in $path", e)
        }
    }

    companion object {
        const val EXTRA_VAULT = "org.kurodev.dotnote.extra.VAULT_ID"
        const val EXTRA_PATH = "org.kurodev.dotnote.extra.NOTE_PATH"
        const val EXTRA_TEXT = "org.kurodev.dotnote.extra.REMINDER_TEXT"
        const val EXTRA_AT = "org.kurodev.dotnote.extra.REMINDER_AT"
        const val EXTRA_NOTIFICATION = "org.kurodev.dotnote.extra.NOTIFICATION_ID"
    }
}
