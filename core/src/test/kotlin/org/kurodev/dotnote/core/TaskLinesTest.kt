package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TaskLinesTest {
    private val note = "# Tasks\n- [ ] Write\n  - [x] Nested\nPlain\n"

    @Test
    fun `ticks and unticks the task on a line`() {
        assertEquals("# Tasks\n- [x] Write\n  - [x] Nested\nPlain\n", TaskLines.toggle(note, line = 1, checked = false))
        assertEquals("# Tasks\n- [ ] Write\n  - [ ] Nested\nPlain\n", TaskLines.toggle(note, line = 2, checked = true))
    }

    @Test
    fun `a stale state is ignored instead of flipping the wrong way`() {
        assertNull(TaskLines.toggle(note, line = 1, checked = true))
        assertNull(TaskLines.toggle(note, line = 2, checked = false))
    }

    @Test
    fun `lines that aren't tasks, or don't exist, are left alone`() {
        assertNull(TaskLines.toggle(note, line = 0, checked = false))
        assertNull(TaskLines.toggle(note, line = 3, checked = false))
        assertNull(TaskLines.toggle(note, line = 40, checked = false))
        assertNull(TaskLines.toggle(note, line = -1, checked = false))
    }

    @Test
    fun `CRLF line endings count lines like lineSequence and are kept`() {
        val crlf = "# T\r\n- [ ] A\r\n- [ ] B\r\n"
        assertEquals("# T\r\n- [ ] A\r\n- [x] B\r\n", TaskLines.toggle(crlf, line = 2, checked = false))
        assertEquals("- [ ] B", crlf.lineSequence().toList()[2])
    }

    @Test
    fun `old Mac CR-only endings are left alone, like in the editor`() {
        assertNull(TaskLines.toggle("a\r- [ ] b", line = 1, checked = false))
    }
}
