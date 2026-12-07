package org.kurodev.dotnote.ui.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.kurodev.dotnote.R
import org.kurodev.dotnote.sync.SyncPhase
import org.kurodev.dotnote.sync.SyncStatus
import org.kurodev.dotnote.ui.UiText

/** The SYNC tab's texts and the clone screen's folder-name suggestion. */
class SyncUiTest {
    private val minute = 60_000L

    @Test
    fun `the hero counts minutes, then hours, then days`() {
        fun hero(
            millis: Long?,
            now: Long,
        ) = lastSyncHero(millis, now).let { it.number to it.unit }
        assertEquals("--" to UiText.res(R.string.sync_hero_never), hero(null, 0))
        assertTrue(lastSyncHero(null, 0).never)
        assertEquals("0" to UiText.res(R.string.sync_hero_min_ago), hero(1_000, 30_000))
        assertEquals("2" to UiText.res(R.string.sync_hero_min_ago), hero(0, 2 * minute + 5_000))
        assertEquals("3" to UiText.res(R.string.sync_hero_h_ago), hero(0, 190 * minute))
        assertEquals("2" to UiText.res(R.string.sync_hero_d_ago), hero(0, 2 * 24 * 60 * minute))
        assertEquals(
            UiText.res(R.string.sync_last_sync_spoken, UiText.plural(R.plurals.time_hours_ago, 3)),
            lastSyncHero(0, 190 * minute).spoken,
        )
    }

    @Test
    fun `the summary and remote match the mockup`() {
        val status =
            SyncStatus(
                vaultId = "v",
                loaded = true,
                connected = true,
                remoteUrl = "https://github.com/sofyan-rs/notes.git",
                phase = SyncPhase.UpToDate,
                lastSyncMillis = 0,
                branch = "main",
                pushed = 3,
                pulled = 0,
            )
        val ui = toUi(status, "Notes", hasSignIn = true, now = 2 * minute)
        assertEquals(
            UiText.Joined(
                listOf(
                    UiText.raw("main"),
                    UiText.plural(R.plurals.sync_files_pushed, 3),
                    UiText.plural(R.plurals.sync_files_pulled, 0),
                ),
            ),
            ui.summary,
        )
        assertEquals("github.com/sofyan-rs/notes.git", ui.remote)
        assertFalse(ui.isError)

        val never = toUi(status.copy(lastSyncMillis = null, phase = SyncPhase.Error, message = UiText.raw("No")), "Notes", false, 0)
        assertNull(never.summary)
        assertTrue(never.isError)
    }

    @Test
    fun `the folder name comes from the address`() {
        assertEquals("notes", defaultFolderName("https://github.com/me/notes.git"))
        assertEquals("my-notes", defaultFolderName("https://gitlab.com/group/my-notes/ "))
        assertEquals("notes", defaultFolderName("git@github.com:notes.git"))
        assertEquals("Notes", defaultFolderName("https://"))
    }
}
