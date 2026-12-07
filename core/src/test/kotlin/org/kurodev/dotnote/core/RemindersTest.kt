package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class RemindersTest {
    private fun at(
        day: Int,
        hour: Int = 9,
        minute: Int = 0,
    ) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test
    fun `an open task with a date and time has a reminder, the stamp left out of its text`() {
        val note = "# Bills\n\n- [ ] Pay electricity @2026-12-01 18:30\n- [ ] Call mum\n"
        assertEquals(listOf(Reminders.Reminder("Pay electricity", at(1, 18, 30), 2)), Reminders.find(note))
    }

    @Test
    fun `a date alone reminds at nine, the stamp can sit anywhere in the task`() {
        val reminders = Reminders.find("- [ ] @2026-12-03 renew passport\n1. [ ] Dentist @2026-12-04T7:05")
        assertEquals(
            listOf(Reminders.Reminder("renew passport", at(3), 0), Reminders.Reminder("Dentist", at(4, 7, 5), 1)),
            reminders,
        )
    }

    @Test
    fun `done tasks, plain text, code blocks, emails and impossible dates have none`() {
        val note =
            "- [x] Paid @2026-12-01\n" +
                "Meeting @2026-12-01\n" +
                "```\n- [ ] in code @2026-12-01\n```\n" +
                "- [ ] mail me@2026-12-01\n" +
                "- [ ] Nope @2026-13-40\n"
        assertEquals(emptyList<Reminders.Reminder>(), Reminders.find(note))
    }

    @Test
    fun `the last stamp counts`() {
        assertEquals(at(5), Reminders.find("- [ ] Ship it, moved from @2026-12-01 to @2026-12-05").single().at)
    }

    @Test
    fun `findLine follows the task when lines move, and misses it once it's done or changed`() {
        val before = "- [ ] Pay @2026-12-01"
        val moved = "# Added a heading\n\n- [ ] Pay @2026-12-01\r\n"
        assertEquals(2, Reminders.findLine(moved, "Pay", at(1)))
        assertNull(Reminders.findLine(moved.replace("[ ]", "[x]"), "Pay", at(1)))
        assertNull(Reminders.findLine(before, "Pay", at(2)))
    }
}
