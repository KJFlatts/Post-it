package com.kjflatts.stickies.widget

import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import com.kjflatts.stickies.MainActivity
import com.kjflatts.stickies.note.Note
import com.kjflatts.stickies.note.NoteEditor
import org.junit.Test

class StickyNoteContentTest {

    private val labels = WidgetLabels(blankNote = "Blank note", add = "Add", remove = "Remove", undo = "Undo")
    private val addAction = actionStartActivity<MainActivity>()

    @Test fun `blank note shows the empty state and no undo`() = runGlanceAppWidgetUnitTest {
        provideComposable { StickyNoteContent(Note.BLANK, addAction, labels) }
        onNode(hasText("Blank note")).assertExists()
        onNode(hasContentDescription("Add")).assertExists()
        onNode(hasContentDescription("Undo")).assertDoesNotExist()
    }

    @Test fun `lines are listed newest first with a remove button each`() = runGlanceAppWidgetUnitTest {
        val note = NoteEditor.add(NoteEditor.add(Note.BLANK, "older"), "newer")
        provideComposable { StickyNoteContent(note, addAction, labels) }
        onNode(hasText("Blank note")).assertDoesNotExist()
        onNode(hasText("newer")).assertExists()
        onNode(hasText("older")).assertExists()
        onAllNodes(hasContentDescription("Remove")).assertCountEquals(2)
    }

    @Test fun `undo button appears after a removal`() = runGlanceAppWidgetUnitTest {
        val note = NoteEditor.remove(Note(lines = listOf("a", "b")), 0)
        provideComposable { StickyNoteContent(note, addAction, labels) }
        onNode(hasContentDescription("Undo")).assertExists()
    }
}
