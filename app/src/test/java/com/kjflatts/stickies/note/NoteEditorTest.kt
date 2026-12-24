package com.kjflatts.stickies.note

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteEditorTest {

    private fun noteOf(vararg lines: String) = Note(lines = lines.map { Line(it) })

    // ---- add ----

    @Test fun `new note is blank with nothing to undo`() {
        assertTrue(Note.BLANK.isBlank)
        assertFalse(Note.BLANK.canUndo)
    }

    @Test fun `add puts the newest line on top`() {
        val note = NoteEditor.add(NoteEditor.add(Note.BLANK, "first"), "second")
        assertEquals(listOf("second", "first"), note.texts)
    }

    @Test fun `add trims surrounding whitespace`() {
        assertEquals(listOf("milk"), NoteEditor.add(Note.BLANK, "  milk \n").texts)
    }

    @Test fun `add ignores blank input`() {
        val note = noteOf("keep")
        assertSame(note, NoteEditor.add(note, ""))
        assertSame(note, NoteEditor.add(note, "   \n\t "))
    }

    @Test fun `add caps a line at 500 characters`() {
        val exact = "a".repeat(500)
        assertEquals(exact, NoteEditor.add(Note.BLANK, exact).texts.single())
        assertEquals(exact, NoteEditor.add(Note.BLANK, "a".repeat(800)).texts.single())
    }

    @Test fun `capping never splits an emoji in half`() {
        val text = "a".repeat(499) + "😀" // 499 letters then a 2-char emoji
        val line = NoteEditor.add(Note.BLANK, text).texts.single()
        assertEquals("a".repeat(499), line)
    }

    @Test fun `add keeps the undo history`() {
        val removed = NoteEditor.remove(noteOf("a", "b"), 0)
        assertTrue(NoteEditor.add(removed, "c").canUndo)
    }

    @Test fun `cleanLine returns null for whitespace`() {
        assertNull(NoteEditor.cleanLine(" \t\n"))
    }

    // ---- remove ----

    @Test fun `remove takes the line out and enables undo`() {
        val note = NoteEditor.remove(noteOf("a", "b", "c"), 1)
        assertEquals(listOf("a", "c"), note.texts)
        assertTrue(note.canUndo)
        assertEquals(RemovedLine("b", positionFromBottom = 1), note.history.first())
    }

    @Test fun `remove with an out of range index does nothing`() {
        val note = noteOf("a")
        assertSame(note, NoteEditor.remove(note, 5))
        assertSame(note, NoteEditor.remove(note, -1))
        assertSame(Note.BLANK, NoteEditor.remove(Note.BLANK, 0))
    }

    @Test fun `remove follows the text when the index went stale`() {
        // The widget showed "b" at index 1, but a new line was added on top since.
        val note = NoteEditor.remove(noteOf("new", "a", "b"), 1, expectedText = "b")
        assertEquals(listOf("new", "a"), note.texts)
    }

    @Test fun `remove does nothing when the expected text is gone`() {
        val note = noteOf("a", "b")
        assertSame(note, NoteEditor.remove(note, 0, expectedText = "zzz"))
    }

    @Test fun `remove the last line leaves a blank note`() {
        assertTrue(NoteEditor.remove(noteOf("only"), 0).isBlank)
    }

    @Test fun `undo history is capped`() {
        var note = Note(lines = (1..30).map { Line("line $it") })
        repeat(30) { note = NoteEditor.remove(note, 0) }
        assertEquals(NoteEditor.MAX_UNDO, note.history.size)
    }

    // ---- undo ----

    @Test fun `undo restores the line where it was`() {
        val original = noteOf("a", "b", "c")
        val restored = NoteEditor.undo(NoteEditor.remove(original, 1))
        assertEquals(original.lines, restored.lines)
        assertFalse(restored.canUndo)
    }

    @Test fun `undo with nothing removed does nothing`() {
        val note = noteOf("a")
        assertSame(note, NoteEditor.undo(note))
    }

    @Test fun `undo restores the most recent removal first`() {
        var note = noteOf("a", "b", "c", "d")
        note = NoteEditor.remove(note, 0) // a
        note = NoteEditor.remove(note, 1) // c
        assertEquals(listOf("b", "d"), note.texts)

        note = NoteEditor.undo(note)
        assertEquals(listOf("b", "c", "d"), note.texts)
        note = NoteEditor.undo(note)
        assertEquals(listOf("a", "b", "c", "d"), note.texts)
        assertFalse(note.canUndo)
    }

    @Test fun `undo keeps the spot when newer lines were added meanwhile`() {
        var note = NoteEditor.remove(noteOf("a", "b", "c"), 1) // remove b
        note = NoteEditor.add(note, "new")
        note = NoteEditor.undo(note)
        assertEquals(listOf("new", "a", "b", "c"), note.texts)
    }

    @Test fun `undo after the note was emptied still works`() {
        var note = NoteEditor.remove(noteOf("x", "y"), 0)
        note = NoteEditor.remove(note, 0)
        assertTrue(note.isBlank)
        note = NoteEditor.undo(note)
        assertEquals(listOf("y"), note.texts)
        note = NoteEditor.undo(note)
        assertEquals(listOf("x", "y"), note.texts)
    }

    @Test fun `undo restores a duplicate line in the right place`() {
        val note = NoteEditor.undo(NoteEditor.remove(noteOf("dup", "mid", "dup"), 2))
        assertEquals(listOf("dup", "mid", "dup"), note.texts)
    }

    // ---- color ----

    @Test fun `color survives add remove and undo`() {
        val pink = NoteColor.Preset(PresetColor.Pink)
        var note = NoteEditor.setColor(noteOf("a", "b"), pink)
        note = NoteEditor.add(note, "c")
        note = NoteEditor.remove(note, 0)
        note = NoteEditor.undo(note)
        assertEquals(pink, note.color)
        assertEquals(listOf("c", "a", "b"), note.texts)
    }

    @Test fun `changing color keeps lines and undo history`() {
        val note = NoteEditor.remove(noteOf("a", "b"), 0)
        val recolored = NoteEditor.setColor(note, NoteColor.Custom(0xFF7FD1C7.toInt()))
        assertEquals(note.lines, recolored.lines)
        assertEquals(note.history, recolored.history)
    }

    @Test fun `new notes are yellow`() {
        assertEquals(NoteColor.Preset(PresetColor.Yellow), Note.BLANK.color)
    }

    // ---- edit ----

    @Test fun `edit rewrites the line in place`() {
        val note = NoteEditor.edit(noteOf("a", "b", "c"), 1, "  bee  ")
        assertEquals(listOf("a", "bee", "c"), note.texts)
        assertEquals(EditedLine("b", "bee", positionFromBottom = 1), note.history.first())
    }

    @Test fun `undo brings back the old wording in the same place`() {
        val original = noteOf("a", "b", "c")
        val restored = NoteEditor.undo(NoteEditor.edit(original, 1, "bee"))
        assertEquals(original.lines, restored.lines)
        assertFalse(restored.canUndo)
    }

    @Test fun `edit ignores blank and unchanged text`() {
        val note = noteOf("a", "b")
        assertSame(note, NoteEditor.edit(note, 0, "   "))
        assertSame(note, NoteEditor.edit(note, 0, " a "))
        assertSame(note, NoteEditor.edit(note, 5, "x"))
    }

    @Test fun `edit caps the new text at 500 characters`() {
        val note = NoteEditor.edit(noteOf("a"), 0, "z".repeat(900))
        assertEquals("z".repeat(500), note.texts.single())
    }

    @Test fun `edit follows the text when the index went stale`() {
        // The widget showed "b" at index 1, but a new line was added on top since.
        val note = NoteEditor.edit(noteOf("new", "a", "b"), 1, "bee", expectedText = "b")
        assertEquals(listOf("new", "a", "bee"), note.texts)
    }

    @Test fun `edit does nothing when the expected text is gone`() {
        val note = noteOf("a", "b")
        assertSame(note, NoteEditor.edit(note, 0, "x", expectedText = "zzz"))
    }

    @Test fun `undoing an edit still works after newer lines were added`() {
        var note = NoteEditor.edit(noteOf("a", "b"), 1, "bee")
        note = NoteEditor.add(note, "new")
        note = NoteEditor.undo(note)
        assertEquals(listOf("new", "a", "b"), note.texts)
    }

    @Test fun `edits and removals undo in reverse order`() {
        var note = noteOf("a", "b", "c")
        note = NoteEditor.edit(note, 0, "A")   // A b c
        note = NoteEditor.remove(note, 1)      // A c
        note = NoteEditor.edit(note, 1, "C")   // A C
        note = NoteEditor.remove(note, 0)      // C
        assertEquals(listOf("C"), note.texts)

        note = NoteEditor.undo(note); assertEquals(listOf("A", "C"), note.texts)
        note = NoteEditor.undo(note); assertEquals(listOf("A", "c"), note.texts)
        note = NoteEditor.undo(note); assertEquals(listOf("A", "b", "c"), note.texts)
        note = NoteEditor.undo(note); assertEquals(listOf("a", "b", "c"), note.texts)
        assertFalse(note.canUndo)
    }

    @Test fun `editing the same line twice undoes one step at a time`() {
        var note = NoteEditor.edit(noteOf("milk"), 0, "oat milk")
        note = NoteEditor.edit(note, 0, "2 oat milk")
        note = NoteEditor.undo(note); assertEquals(listOf("oat milk"), note.texts)
        note = NoteEditor.undo(note); assertEquals(listOf("milk"), note.texts)
    }

    @Test fun `edit keeps the note color`() {
        val pink = NoteColor.Preset(PresetColor.Pink)
        val note = NoteEditor.edit(Note(lines = listOf(Line("a")), color = pink), 0, "b")
        assertEquals(pink, NoteEditor.undo(note).color)
    }

    // ---- font size ----

    @Test fun `size steps go up and down and stop at the ends`() {
        assertEquals(18, FontSize.larger(15))
        assertEquals(13, FontSize.smaller(15))
        assertEquals(40, FontSize.larger(40))
        assertEquals(11, FontSize.smaller(11))
        assertTrue(FontSize.DEFAULT_LINE in FontSize.STEPS)
        assertTrue(FontSize.DEFAULT_TITLE in FontSize.STEPS)
        assertTrue(FontSize.DEFAULT_TITLE > FontSize.DEFAULT_LINE)
    }

    @Test fun `each line has its own size`() {
        var note = NoteEditor.add(noteOf("a"), "big", size = 26)
        assertEquals(listOf(Line("big", 26), Line("a", 15)), note.lines)
        note = NoteEditor.edit(note, 1, "a", size = 11)
        assertEquals(listOf(Line("big", 26), Line("a", 11)), note.lines)
    }

    @Test fun `editing the words keeps the size`() {
        val note = NoteEditor.edit(NoteEditor.add(Note.BLANK, "a", size = 26), 0, "b")
        assertEquals(Line("b", 26), note.lines.single())
    }

    @Test fun `undo brings back the size of edited and removed lines`() {
        val original = NoteEditor.add(noteOf("a"), "big", size = 26)
        assertEquals(original.lines, NoteEditor.undo(NoteEditor.edit(original, 0, "big", size = 11)).lines)
        assertEquals(original.lines, NoteEditor.undo(NoteEditor.edit(original, 0, "new", size = 11)).lines)
        assertEquals(original.lines, NoteEditor.undo(NoteEditor.remove(original, 0)).lines)
    }

    // ---- title ----

    @Test fun `title is trimmed and capped and leaves the lines alone`() {
        val note = NoteEditor.setTitle(noteOf("a"), "  Groceries ", 26)
        assertEquals("Groceries", note.title)
        assertEquals(26, note.titleSize)
        assertEquals(listOf("a"), note.texts)
        assertEquals(60, NoteEditor.setTitle(note, "t".repeat(90)).title.length)
    }

    @Test fun `blank text clears the title and undo restores it`() {
        val titled = NoteEditor.setTitle(Note.BLANK, "Groceries", 32)
        val cleared = NoteEditor.setTitle(titled, "  ")
        assertFalse(cleared.hasTitle)
        assertEquals(titled, NoteEditor.undo(cleared))
    }

    @Test fun `unchanged title does nothing`() {
        val note = NoteEditor.setTitle(Note.BLANK, "Groceries")
        assertSame(note, NoteEditor.setTitle(note, " Groceries "))
    }

    @Test fun `title and line changes undo in reverse order`() {
        var note = NoteEditor.setTitle(noteOf("a", "b"), "One")
        note = NoteEditor.remove(note, 0)
        note = NoteEditor.setTitle(note, "Two", 40)
        note = NoteEditor.undo(note)
        assertEquals("One", note.title)
        assertEquals(FontSize.DEFAULT_TITLE, note.titleSize)
        assertEquals(listOf("b"), note.texts)
        note = NoteEditor.undo(note)
        assertEquals(listOf("a", "b"), note.texts)
        note = NoteEditor.undo(note)
        assertFalse(note.hasTitle)
        assertFalse(note.canUndo)
    }
}

/** Just the words of each line, for tests that don't care about size. */
internal val Note.texts: List<String> get() = lines.map { it.text }
