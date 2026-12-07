package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.Locale

class DailyNotesTest {
    private val now = LocalDateTime.of(2026, 11, 26, 14, 5, 9)
    private val en = Locale.ENGLISH

    // ---- Templates ----

    @Test
    fun `fills title, date and time`() {
        assertEquals(
            "# 2026-11-26\nMade 2026-11-26 at 14:05",
            Templates.render("# {{title}}\nMade {{date}} at {{ TIME }}", "2026-11-26", now, en),
        )
    }

    @Test
    fun `date and time take a Moment format`() {
        assertEquals("Thursday, 26 November 2026", Templates.render("{{date:dddd, D MMMM YYYY}}", "t", now, en))
        assertEquals("02:05:09 PM", Templates.render("{{time:hh:mm:ss A}}", "t", now, en))
        assertEquals("Kamis", Templates.render("{{date:dddd}}", "t", now, Locale.forLanguageTag("id")))
    }

    @Test
    fun `bracketed text and other letters stay literal`() {
        assertEquals("Week of 26 Nov, it's 2026", Templates.formatMoment(now, "[Week of] D MMM, [it's] YYYY", en))
        assertEquals("26 x", Templates.formatMoment(now, "D x", en))
    }

    @Test
    fun `unknown placeholders are left as typed, an empty format is the default`() {
        assertEquals("{{author}} 2026-11-26", Templates.render("{{author}} {{date:}}", "t", now, en))
    }

    // ---- Daily notes ----

    @Test
    fun `the folder setting becomes a vault path`() {
        assertEquals(VaultPath("Journal/Daily"), DailyNotes.folder(" Journal / Daily/ "))
        assertEquals(VaultPath("Journal/Daily"), DailyNotes.folder("Journal\\Daily"))
        assertEquals(VaultPath.ROOT, DailyNotes.folder(""))
        assertNull(DailyNotes.folder("a:b"))
        assertNull(DailyNotes.folder(".hidden"))
    }

    @Test
    fun `creates today's note with its folders from the default template`() {
        val fs = MemoryVaultFs()
        val (path, created) = DailyNotes.openOrCreate(fs, VaultPath("Journal/Daily"), now, template = null, locale = en)
        assertEquals(VaultPath("Journal/Daily/2026-11-26.md"), path)
        assertTrue(created)
        assertEquals("# 2026-11-26\n\n", fs.read(path).decodeToString())
    }

    @Test
    fun `uses the template and never overwrites an existing note`() {
        val fs = MemoryVaultFs()
        val template = "# {{date:dddd}}\n\n## Tasks\n- [ ] \n"
        val (path, created) = DailyNotes.openOrCreate(fs, VaultPath.ROOT, now, template, en)
        assertEquals(VaultPath("2026-11-26.md"), path)
        assertTrue(created)
        assertEquals("# Thursday\n\n## Tasks\n- [ ] \n", fs.read(path).decodeToString())

        fs.writeAtomic(path, "edited".toByteArray())
        val (again, createdAgain) = DailyNotes.openOrCreate(fs, VaultPath.ROOT, now.plusHours(3), template, en)
        assertEquals(path, again)
        assertFalse(createdAgain)
        assertEquals("edited", fs.read(path).decodeToString())
    }

    @Test
    fun `a locked daily note is opened, not duplicated`() {
        val fs = MemoryVaultFs()
        fs.createDir(VaultPath("Daily"))
        fs.writeAtomic(VaultPath("Daily/2026-11-26.md.age"), byteArrayOf(1))
        val (path, created) = DailyNotes.openOrCreate(fs, VaultPath("Daily"), now, null, en)
        assertEquals(VaultPath("Daily/2026-11-26.md.age"), path)
        assertFalse(created)
    }
}
