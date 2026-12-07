package org.kurodev.dotnote.core

import java.io.File
import java.security.MessageDigest

/**
 * Version history of notes: copies of earlier texts, kept in the app's own storage (never in the
 * vault, so they aren't synced or seen by other apps), one folder per vault and note.
 *
 * The editor saves every few seconds, so not every save becomes a version. A save starts a new
 * version when the last one is [MERGE_WINDOW_MILLIS] old; otherwise it replaces the last one (a
 * burst of typing is one version). The text a note had before an editing session (or after a
 * change from outside, like a git pull) is always kept as its own version, so the first edit can
 * be undone. At most [MAX_VERSIONS] per note are kept, the oldest go first.
 *
 * Locked notes have no history (their text would sit here unencrypted); [delete] the history of
 * a note when it gets locked.
 *
 * Layout: `root/<vault id>/<sha1 of the note path>/` holds `path.txt` (the note's path) and one
 * `<millis>.md` per version, `<millis>-k.md` for one that a later save must not replace.
 */
class NoteHistory(
    private val root: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** One kept version. [time] is when it was last saved; [size] its length in characters. */
    data class Version(
        val id: String,
        val time: Long,
        val size: Int,
    )

    /**
     * Records a save of [path]: [previous] is the text that was on disk before it, [text] the
     * text saved now. Call it for plain notes only.
     */
    @Synchronized
    fun record(
        vaultId: String,
        path: VaultPath,
        previous: String?,
        text: String,
    ) {
        val dir = dirFor(vaultId, path)
        val now = clock()
        val versions = files(dir)
        val latest = versions.lastOrNull()
        val latestText = latest?.readText()
        if (latestText == text) return
        dir.mkdirs()
        File(dir, PATH_FILE).writeText(path.toString())
        var time = now
        if (previous != null && previous.isNotEmpty() && previous != latestText && previous != text) {
            // The text before this session (or a change made outside the app): keep it as is.
            write(dir, now - 1, previous, keep = true)
            time = now
        } else if (latest != null && !isKept(latest) && now - latest.lastModified() < MERGE_WINDOW_MILLIS) {
            // Still the same burst of edits: this save replaces the last version.
            latest.writeText(text)
            latest.setLastModified(now)
            return
        }
        write(dir, time, text, keep = false)
        prune(dir)
    }

    /** The versions of [path], newest first. */
    @Synchronized
    fun list(
        vaultId: String,
        path: VaultPath,
    ): List<Version> =
        files(dirFor(vaultId, path))
            .map { Version(it.name, it.lastModified(), it.readText().length) }
            .sortedByDescending { it.time }

    /** The text of version [id] of [path], or null if it's gone. */
    @Synchronized
    fun read(
        vaultId: String,
        path: VaultPath,
        id: String,
    ): String? {
        if (!VERSION_FILE.matches(id)) return null
        return File(dirFor(vaultId, path), id).takeIf { it.isFile }?.readText()
    }

    /** The note (or every note in the folder) at [old] now lives at [new]: its history follows. */
    @Synchronized
    fun moved(
        vaultId: String,
        old: VaultPath,
        new: VaultPath,
    ) {
        val vaultDir = File(root, safe(vaultId))
        val dirs = vaultDir.listFiles { file -> file.isDirectory } ?: return
        for (dir in dirs) {
            val pathFile = File(dir, PATH_FILE)
            val notePath = pathFile.takeIf { it.isFile }?.readText()?.let { runCatching { VaultPath(it) }.getOrNull() } ?: continue
            val moved = Paths.remapPath(notePath, old, new) ?: continue
            val target = dirFor(vaultId, moved)
            if (target.exists()) target.deleteRecursively()
            if (dir.renameTo(target)) File(target, PATH_FILE).writeText(moved.toString())
        }
    }

    /**
     * Keeps the newest version of [path] as it is: the next save starts a new version instead of
     * replacing it. Call it before restoring an earlier version, so the restore can be undone.
     */
    @Synchronized
    fun keepLatest(
        vaultId: String,
        path: VaultPath,
    ) {
        val latest = files(dirFor(vaultId, path)).lastOrNull() ?: return
        if (isKept(latest)) return
        val time = latest.lastModified()
        val kept = File(latest.parentFile, latest.name.removeSuffix(".md") + "-k.md")
        if (latest.renameTo(kept)) kept.setLastModified(time)
    }

    /** Forgets the history of [path] (it got locked, so its plain text mustn't stay here). */
    @Synchronized
    fun delete(
        vaultId: String,
        path: VaultPath,
    ) {
        dirFor(vaultId, path).deleteRecursively()
    }

    /** Forgets the history of a whole vault (it was removed from the app). */
    @Synchronized
    fun deleteVault(vaultId: String) {
        File(root, safe(vaultId)).deleteRecursively()
    }

    private fun write(
        dir: File,
        time: Long,
        text: String,
        keep: Boolean,
    ) {
        var stamp = time
        // Two versions in the same millisecond still get their own files.
        while (File(dir, "$stamp.md").exists() || File(dir, "$stamp-k.md").exists()) stamp++
        val file = File(dir, if (keep) "$stamp-k.md" else "$stamp.md")
        file.writeText(text)
        file.setLastModified(time)
    }

    private fun prune(dir: File) {
        val versions = files(dir)
        versions.take((versions.size - MAX_VERSIONS).coerceAtLeast(0)).forEach { it.delete() }
    }

    /** The version files in [dir], oldest first. */
    private fun files(dir: File): List<File> =
        (dir.listFiles { file -> file.isFile && VERSION_FILE.matches(file.name) } ?: emptyArray())
            .sortedWith(compareBy({ it.lastModified() }, { stampOf(it) }))

    private fun isKept(file: File) = file.name.endsWith("-k.md")

    private fun stampOf(file: File) =
        file.name
            .substringBefore('-')
            .substringBefore('.')
            .toLongOrNull() ?: 0

    private fun dirFor(
        vaultId: String,
        path: VaultPath,
    ) = File(File(root, safe(vaultId)), sha1(path.toString()))

    private fun safe(vaultId: String) = vaultId.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun sha1(text: String) =
        MessageDigest
            .getInstance("SHA-1")
            .digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    companion object {
        /** Saves closer together than this are one version (10 minutes). */
        const val MERGE_WINDOW_MILLIS = 10 * 60 * 1000L

        /** Most versions kept per note. */
        const val MAX_VERSIONS = 50

        private const val PATH_FILE = "path.txt"
        private val VERSION_FILE = Regex("""\d+(-k)?\.md""")
    }
}
