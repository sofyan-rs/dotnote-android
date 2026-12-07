/**
 * Reminders on tasks (`- [ ] Pay @2026-12-01 09:00`, see core Reminders), scheduled with
 * WorkManager: a [ReminderScanWorker] reads notes and queues one [ReminderNotifyWorker] per
 * upcoming reminder, which posts the notification when it's due. No exact alarms: WorkManager
 * may run a few minutes late, which suits notes and needs no special permission.
 *
 * Scans run when the app starts (every vault), after a note is saved (that note), and every
 * 12 hours (every vault, for notes changed by sync or on another device).
 */
package org.kurodev.dotnote.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.kurodev.dotnote.AppContainer
import org.kurodev.dotnote.DotnoteApp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.NoteNames
import org.kurodev.dotnote.core.Paths
import org.kurodev.dotnote.core.Reminders
import org.kurodev.dotnote.core.Search
import org.kurodev.dotnote.core.VaultFs
import org.kurodev.dotnote.core.VaultNode
import org.kurodev.dotnote.core.VaultPath
import org.kurodev.dotnote.core.exists
import org.kurodev.dotnote.settings.SavedVault
import org.kurodev.dotnote.widget.OpenNoteIntent
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val CHANNEL_ID = "reminders"
    private const val SCAN_ALL = "reminder-scan"
    private const val SCAN_PERIODIC = "reminder-scan-periodic"

    /** Scans every vault now, and every 12 hours from now on. Call at app start. */
    fun scanAllVaults(context: Context) {
        val work = WorkManager.getInstance(context)
        work.enqueueUniqueWork(SCAN_ALL, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<ReminderScanWorker>().build())
        work.enqueueUniquePeriodicWork(
            SCAN_PERIODIC,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderScanWorker>(12, TimeUnit.HOURS).build(),
        )
    }

    /** Re-reads [path] of [vaultId] and replaces its reminders (after a save). */
    fun scanNote(
        context: Context,
        vaultId: String,
        path: VaultPath,
    ) {
        val request =
            OneTimeWorkRequestBuilder<ReminderScanWorker>()
                .setInputData(workDataOf(ReminderScanWorker.KEY_VAULT to vaultId, ReminderScanWorker.KEY_PATH to path.value))
                .build()
        WorkManager.getInstance(context).enqueueUniqueWork("reminder-scan:$vaultId:${path.value}", ExistingWorkPolicy.REPLACE, request)
    }

    /** Replaces the reminders of one note with the upcoming ones in [markdown]. */
    internal fun schedule(
        context: Context,
        vaultId: String,
        path: VaultPath,
        markdown: String,
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        val work = WorkManager.getInstance(context)
        val noteTag = noteTag(vaultId, path)
        work.cancelAllWorkByTag(noteTag)
        for (reminder in Reminders.find(markdown)) {
            if (!reminder.at.isAfter(now)) continue
            val request =
                OneTimeWorkRequestBuilder<ReminderNotifyWorker>()
                    .setInitialDelay(Duration.between(now, reminder.at).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            ReminderNotifyWorker.KEY_VAULT to vaultId,
                            ReminderNotifyWorker.KEY_PATH to path.value,
                            ReminderNotifyWorker.KEY_TEXT to reminder.text,
                            ReminderNotifyWorker.KEY_AT to reminder.at.toString(),
                        ),
                    ).addTag(noteTag)
                    .addTag(vaultTag(vaultId))
                    .build()
            work.enqueueUniqueWork("reminder:$vaultId:${path.value}:${reminder.at}:${reminder.text}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    /** Forgets every reminder of [vaultId] (before a full scan re-adds the ones still there). */
    internal fun cancelVault(
        context: Context,
        vaultId: String,
    ) {
        WorkManager.getInstance(context).cancelAllWorkByTag(vaultTag(vaultId))
    }

    private fun noteTag(
        vaultId: String,
        path: VaultPath,
    ) = "reminders-note:$vaultId:${path.value}"

    private fun vaultTag(vaultId: String) = "reminders-vault:$vaultId"

    /** Whether the app may post notifications (Android 13+ asks; older versions always may, unless turned off). */
    fun canNotify(context: Context): Boolean {
        val granted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** The "Reminders" notification channel (created once; Android keeps the user's settings for it). */
    internal fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel =
            NotificationChannel(CHANNEL_ID, context.getString(R.string.reminders_channel), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.reminders_channel_description)
            }
        manager.createNotificationChannel(channel)
    }

    /** Posts the notification for a due reminder: the task as title, the note as text, a "Done" button. */
    internal fun notify(
        context: Context,
        vaultId: String,
        path: VaultPath,
        text: String,
        at: LocalDateTime,
    ) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val id = "$vaultId:${path.value}:$at:$text".hashCode()
        val open = PendingIntent.getActivity(context, id, OpenNoteIntent.create(context, vaultId, path.value), PendingIntent.FLAG_IMMUTABLE)
        val doneIntent =
            Intent(context, ReminderDoneReceiver::class.java)
                .setAction("org.kurodev.dotnote.action.REMINDER_DONE/$id")
                .putExtra(ReminderDoneReceiver.EXTRA_VAULT, vaultId)
                .putExtra(ReminderDoneReceiver.EXTRA_PATH, path.value)
                .putExtra(ReminderDoneReceiver.EXTRA_TEXT, text)
                .putExtra(ReminderDoneReceiver.EXTRA_AT, at.toString())
                .putExtra(ReminderDoneReceiver.EXTRA_NOTIFICATION, id)
        val done = PendingIntent.getBroadcast(context, id, doneIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle(text)
                .setContentText(Paths.noteTitle(path))
                .setWhen(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                .setShowWhen(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(open)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.reminders_done), done)
                .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // The permission was taken away between the check and now.
        }
    }
}

/** Reads notes and (re)schedules their reminders: one note (from its input) or every vault. */
class ReminderScanWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as DotnoteApp).container
        val vaults = container.settingsStore.current().vaults
        val vaultId = inputData.getString(KEY_VAULT)
        val path = inputData.getString(KEY_PATH)?.let(::VaultPath)
        if (vaultId != null && path != null) {
            val vault = vaults.firstOrNull { it.id == vaultId } ?: return Result.success()
            val fs = openFs(container, vault) ?: return Result.success()
            val text = if (fs.exists(path) && !NoteNames.isLockedNote(path)) read(fs, path) else ""
            ReminderScheduler.schedule(applicationContext, vaultId, path, text ?: "")
            return Result.success()
        }
        for (vault in vaults) {
            val fs = openFs(container, vault) ?: continue
            // Start from nothing, so reminders of deleted or renamed notes go away.
            ReminderScheduler.cancelVault(applicationContext, vault.id)
            val notes =
                Search
                    .flattenFiles(VaultNode.scan(fs))
                    .map { it.path }
                    .filter { NoteNames.isNote(it) && !NoteNames.isLockedNote(it) }
            for (note in notes) {
                val text = read(fs, note) ?: continue
                // Only notes with a stamp: queueing nothing for the others would still cost a cancel each.
                if ('@' in text) ReminderScheduler.schedule(applicationContext, vault.id, note, text)
            }
        }
        return Result.success()
    }

    private fun openFs(
        container: AppContainer,
        vault: SavedVault,
    ): VaultFs? = if (container.vaultRegistry.hasAccess(vault)) container.vaultRegistry.openFs(vault) else null

    private fun read(
        fs: VaultFs,
        path: VaultPath,
    ): String? =
        try {
            fs.read(path).decodeToString()
        } catch (_: Exception) {
            null
        }

    companion object {
        const val KEY_VAULT = "vaultId"
        const val KEY_PATH = "path"
    }
}

/** Posts one reminder when it's due, if the task is still open and still says the same. */
class ReminderNotifyWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val vaultId = inputData.getString(KEY_VAULT) ?: return Result.success()
        val path = inputData.getString(KEY_PATH)?.let(::VaultPath) ?: return Result.success()
        val text = inputData.getString(KEY_TEXT) ?: return Result.success()
        val at = inputData.getString(KEY_AT)?.let(LocalDateTime::parse) ?: return Result.success()
        val container = (applicationContext as DotnoteApp).container
        val vault =
            container.settingsStore
                .current()
                .vaults
                .firstOrNull { it.id == vaultId } ?: return Result.success()
        if (!container.vaultRegistry.hasAccess(vault)) return Result.success()
        // The note may have changed since the scan: ticked, edited, deleted. Then there's nothing to remind.
        val markdown =
            try {
                container.vaultRegistry
                    .openFs(vault)
                    .read(path)
                    .decodeToString()
            } catch (_: Exception) {
                return Result.success()
            }
        if (Reminders.findLine(markdown, text, at) == null) return Result.success()
        ReminderScheduler.notify(applicationContext, vaultId, path, text, at)
        return Result.success()
    }

    companion object {
        const val KEY_VAULT = "vaultId"
        const val KEY_PATH = "path"
        const val KEY_TEXT = "text"
        const val KEY_AT = "at"
    }
}
