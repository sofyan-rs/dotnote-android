package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class NoteHistoryTest {
    @TempDir
    lateinit var dir: File

    private var now = 1_000_000_000_000L
    private val history by lazy { NoteHistory(dir) { now } }
    private val note = VaultPath("Work/Plan.md")

    private fun texts(path: VaultPath = note) = history.list("v", path).map { history.read("v", path, it.id) }

    private fun minutes(count: Int) {
        now += count * 60_000L
    }

    @Test
    fun `the first save keeps the text before it, then the new one`() {
        history.record("v", note, previous = "old", text = "new")
        assertEquals(listOf("new", "old"), texts())
    }

    @Test
    fun `saves within the window are one version, later saves start a new one`() {
        history.record("v", note, previous = "a", text = "ab")
        minutes(1)
        history.record("v", note, previous = "ab", text = "abc")
        minutes(2)
        history.record("v", note, previous = "abc", text = "abcd")
        assertEquals(listOf("abcd", "a"), texts())
        minutes(11)
        history.record("v", note, previous = "abcd", text = "abcde")
        assertEquals(listOf("abcde", "abcd", "a"), texts())
    }

    @Test
    fun `the text before a session is never replaced by a later save`() {
        history.record("v", note, previous = null, text = "one")
        minutes(30)
        // Changed outside the app (e.g. a git pull) before this save.
        history.record("v", note, previous = "pulled", text = "pulled+edit")
        minutes(1)
        history.record("v", note, previous = "pulled+edit", text = "pulled+edit2")
        assertEquals(listOf("pulled+edit2", "pulled", "one"), texts())
    }

    @Test
    fun `after keepLatest the next save is a new version, so a restore can be undone`() {
        history.record("v", note, previous = "original", text = "edited")
        minutes(1)
        history.keepLatest("v", note)
        history.record("v", note, previous = "edited", text = "original")
        assertEquals(listOf("original", "edited", "original"), texts())
    }

    @Test
    fun `saving the same text adds nothing, an empty note before is not a version`() {
        history.record("v", note, previous = "", text = "hi")
        history.record("v", note, previous = "hi", text = "hi")
        assertEquals(listOf("hi"), texts())
    }

    @Test
    fun `keeps at most the newest versions`() {
        repeat(NoteHistory.MAX_VERSIONS + 5) { index ->
            minutes(11)
            history.record("v", note, previous = null, text = "v$index")
        }
        val kept = texts()
        assertEquals(NoteHistory.MAX_VERSIONS, kept.size)
        assertEquals("v${NoteHistory.MAX_VERSIONS + 4}", kept.first())
    }

    @Test
    fun `history follows a renamed note and the notes of a moved folder`() {
        history.record("v", note, previous = null, text = "plan")
        history.record("v", VaultPath("Work/Other.md"), previous = null, text = "other")
        history.moved("v", VaultPath("Work"), VaultPath("Archive/Work"))
        assertEquals(listOf("plan"), texts(VaultPath("Archive/Work/Plan.md")))
        assertEquals(listOf("other"), texts(VaultPath("Archive/Work/Other.md")))
        assertTrue(history.list("v", note).isEmpty())
        history.moved("v", VaultPath("Archive/Work/Plan.md"), VaultPath("Archive/Work/Done.md"))
        assertEquals(listOf("plan"), texts(VaultPath("Archive/Work/Done.md")))
    }

    @Test
    fun `delete forgets a note, vaults are separate, bad ids read nothing`() {
        history.record("v", note, previous = null, text = "plan")
        history.record("w", note, previous = null, text = "elsewhere")
        history.delete("v", note)
        assertTrue(history.list("v", note).isEmpty())
        assertEquals(listOf("elsewhere"), history.list("w", note).map { history.read("w", note, it.id) })
        assertNull(history.read("w", note, "../../secret"))
    }
}
