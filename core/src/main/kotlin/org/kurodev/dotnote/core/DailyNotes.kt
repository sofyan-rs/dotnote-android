package org.kurodev.dotnote.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * One note per day, named `2026-11-26.md` in a folder of the vault (like Obsidian's Daily notes,
 * with its default name format, so the same vault works in both).
 */
object DailyNotes {
    const val DEFAULT_FOLDER = "Daily"

    /** The text of a new daily note when no template is set. */
    const val DEFAULT_TEMPLATE = "# {{title}}\n\n"

    /** The day's title and file name without `.md`: `2026-11-26`. */
    fun title(date: LocalDate): String = date.toString()

    /**
     * The vault folder for a folder setting like `Journal/Daily`: slashes (either way) separate
     * folders, spaces around names are dropped, and empty means the vault's top folder.
     * Null if a folder name isn't valid (e.g. `a:b`, `.hidden`).
     */
    fun folder(setting: String): VaultPath? {
        val names = setting.split('/', '\\').map { Names.trim(it) }.filter { it.isNotEmpty() }
        if (names.any { Names.validateName(it) != null }) return null
        return VaultPath.of(*names.toTypedArray())
    }

    /** Where the note for [date] is in [folder]: the plain note, or its locked `.md.age` twin if that exists. */
    fun path(
        fs: VaultFs,
        folder: VaultPath,
        date: LocalDate,
    ): VaultPath {
        val plain = folder.child("${title(date)}.${NoteNames.NOTE_EXTENSION}")
        val locked = NoteNames.lockedPath(plain)
        return if (!fs.exists(plain) && fs.exists(locked)) locked else plain
    }

    /**
     * Today's note: opens the one there is, or creates it (and its folders) from [template]
     * (the template note's text; [DEFAULT_TEMPLATE] if null). Returns its path and whether it
     * was just created.
     */
    fun openOrCreate(
        fs: VaultFs,
        folder: VaultPath,
        now: LocalDateTime,
        template: String?,
        locale: Locale = Locale.getDefault(),
    ): Pair<VaultPath, Boolean> {
        val date = now.toLocalDate()
        val path = path(fs, folder, date)
        if (fs.exists(path)) return path to false
        if (!folder.isRoot) fs.createDir(folder)
        val text = Templates.render(template ?: DEFAULT_TEMPLATE, title(date), now, locale)
        // createFile() fails instead of overwriting if the note appeared in the meantime (e.g. sync).
        fs.createFile(path, text.toByteArray())
        return path to true
    }
}
