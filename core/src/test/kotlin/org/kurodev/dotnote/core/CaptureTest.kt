package org.kurodev.dotnote.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CaptureTest {
    private val root = VaultPath.ROOT

    // ---- Title ----

    @Test
    fun `the subject wins over the text`() {
        assertEquals("Recipe ideas", Captures.title(Capture(subject = "Recipe ideas", text = "Pasta\nRice")))
    }

    @Test
    fun `without a subject the first non-blank line is the title, minus markdown markers`() {
        assertEquals("Shopping", Captures.title(Capture(text = "\n\n## Shopping\n- milk")))
        assertEquals("milk", Captures.title(Capture(text = "- [ ] milk")))
    }

    @Test
    fun `a shared link is titled by its host`() {
        assertEquals("example.com", Captures.title(Capture(text = "https://www.example.com/some/page?x=1")))
    }

    @Test
    fun `characters a file name can't hold become spaces`() {
        assertEquals("a b c d", Captures.title(Capture(subject = "a/b: c?  d.")))
        assertEquals("hidden", Captures.title(Capture(subject = "...hidden")))
    }

    @Test
    fun `long titles are cut`() {
        val title = Captures.title(Capture(subject = "x".repeat(200)))
        assertEquals(Captures.MAX_TITLE, title.length)
    }

    @Test
    fun `nothing usable gives the fallback title`() {
        assertEquals(Captures.FALLBACK_TITLE, Captures.title(Capture()))
        assertEquals(Captures.FALLBACK_TITLE, Captures.title(Capture(text = "  \n ")))
        assertEquals(Captures.FALLBACK_TITLE, Captures.title(Capture(subject = "???")))
        assertEquals(Captures.FALLBACK_TITLE, Captures.title(Capture(subject = "CON")))
    }

    // ---- Text ----

    @Test
    fun `the first line becomes the heading and is not repeated`() {
        assertEquals("# Shopping\n\n- milk\n- eggs\n", Captures.text("Shopping", Capture(text = "Shopping\n- milk\n- eggs"), emptyList()))
    }

    @Test
    fun `with a subject the whole text is kept`() {
        assertEquals(
            "# Article\n\nRead this later\nhttps://example.com\n",
            Captures.text("Article", Capture(subject = "Article", text = "Read this later\r\nhttps://example.com"), emptyList()),
        )
    }

    @Test
    fun `a shared link stays in the body`() {
        assertEquals(
            "# example.com\n\nhttps://example.com\n",
            Captures.text("example.com", Capture(text = "https://example.com"), emptyList()),
        )
    }

    @Test
    fun `an empty capture is just the heading, images go last`() {
        assertEquals("# Untitled\n", Captures.text("Untitled", Capture(), emptyList()))
        assertEquals("# Untitled\n\n![](.img/a.png)\n", Captures.text("Untitled", Capture(), listOf(".img/a.png")))
    }

    // ---- Save ----

    @Test
    fun `save creates the note with its images, next to the others`() {
        val fs = MemoryVaultFs()
        fs.writeAtomic(VaultPath("Shopping.md"), "old".toByteArray())
        val png = byteArrayOf(1, 2, 3)
        val capture =
            Capture(
                text = "Shopping\nbread",
                images = listOf(Capture.Image("photo 1.PNG", png), Capture.Image("notes.pdf", byteArrayOf(9))),
            )

        val path = Captures.save(fs, root, capture)

        assertEquals(VaultPath("Shopping 2.md"), path)
        assertEquals("# Shopping 2\n\nbread\n\n![](.img/photo-1.png)\n", fs.read(path).decodeToString())
        assertEquals(png.toList(), fs.read(VaultPath(".img/photo-1.png")).toList())
        // The old note is untouched; the PDF was skipped.
        assertEquals("old", fs.read(VaultPath("Shopping.md")).decodeToString())
        assertEquals(listOf("photo-1.png"), fs.list(VaultPath(".img")).map { it.name })
    }

    @Test
    fun `an empty capture saves an Untitled note`() {
        val fs = MemoryVaultFs()
        val path = Captures.save(fs, root, Capture())
        assertEquals(VaultPath("Untitled.md"), path)
        assertEquals("# Untitled\n", fs.read(path).decodeToString())
    }
}
