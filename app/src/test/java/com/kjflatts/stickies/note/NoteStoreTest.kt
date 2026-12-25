package com.kjflatts.stickies.note

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class NoteStoreTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.newStore(): NoteStore {
        val file = tmp.newFolder().resolve("notes.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { file },
        )
        return NoteStore(dataStore)
    }

    @Test fun `add remove undo persist per widget`() = runTest {
        val store = newStore()
        store.add(1, "first")
        store.add(1, "second")
        assertEquals(listOf("second", "first"), store.current(1).texts)

        store.remove(1, 0, "second")
        assertEquals(listOf("first"), store.current(1).texts)
        assertTrue(store.current(1).canUndo)

        store.undo(1)
        assertEquals(listOf("second", "first"), store.current(1).texts)
    }

    @Test fun `each widget starts with its own blank note`() = runTest {
        val store = newStore()
        store.add(1, "only on widget one")
        assertEquals(Note.BLANK, store.current(2))
        assertEquals(listOf("only on widget one"), store.current(1).texts)
    }

    @Test fun `appearance is stored per widget and survives note edits`() = runTest {
        val store = newStore()
        store.add(1, "First note")
        store.setTitle(1, "Groceries", FontSize.DEFAULT_TITLE)
        val blue = NoteColor.Preset(PresetColor.Blue)
        store.setAppearance(1, blue, NoteAppearance.Dark)
        store.setAppearance(2, NoteColor.Default, NoteAppearance.Light)
        store.add(1, "Milk")

        assertEquals(NoteAppearance.Dark, store.current(1).appearance)
        assertEquals(blue, store.current(1).color)
        assertEquals("Groceries", store.current(1).title)
        assertEquals(listOf("Milk", "First note"), store.current(1).texts)
        assertEquals(NoteAppearance.Light, store.current(2).appearance)
        assertEquals(NoteAppearance.System, store.current(3).appearance)

        store.setAppearance(1, blue, NoteAppearance.System)
        assertEquals(NoteAppearance.System, store.current(1).appearance)
        store.delete(intArrayOf(2))
        assertEquals(Note.BLANK, store.current(2))
    }

    @Test fun `deleting a widget forgets its note`() = runTest {
        val store = newStore()
        store.add(1, "gone")
        store.remove(1, 0)
        store.add(2, "kept")
        store.delete(intArrayOf(1))
        assertEquals(Note.BLANK, store.current(1))
        assertEquals(listOf("kept"), store.current(2).texts)
    }

    @Test fun `each note keeps its own color`() = runTest {
        val store = newStore()
        store.add(1, "line")
        store.setColor(1, NoteColor.Preset(PresetColor.Blue))
        store.setColor(2, NoteColor.Custom(0xFF7FD1C7.toInt()))
        store.remove(1, 0)
        assertEquals(NoteColor.Preset(PresetColor.Blue), store.current(1).color)
        assertEquals(NoteColor.Custom(0xFF7FD1C7.toInt()), store.current(2).color)
        assertEquals(NoteColor.Default, store.current(3).color)

        store.delete(intArrayOf(1))
        assertEquals(NoteColor.Default, store.current(1).color)
    }

    @Test fun `edit and undo persist`() = runTest {
        val store = newStore()
        store.add(1, "milk")
        store.edit(1, 0, "oat milk", expectedText = "milk")
        assertEquals(listOf("oat milk"), store.current(1).texts)
        store.undo(1)
        assertEquals(listOf("milk"), store.current(1).texts)
        assertTrue(!store.current(1).canUndo)
    }

    @Test fun `undo history saved by version 1_1 still works after updating`() = runTest {
        val file = tmp.newFolder().resolve("notes.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { file },
        )
        // What 1.1 wrote after "a", "b" and then removing "b".
        dataStore.edit {
            it[stringPreferencesKey("w5_lines")] = LineCodec.encode(listOf("a"))
            it[stringPreferencesKey("w5_removed")] = LineCodec.encodeLegacyRemoved(listOf(RemovedLine("b", 0)))
            it[stringPreferencesKey("w5_color")] = "blue"
        }
        val store = NoteStore(dataStore)
        assertTrue(store.current(5).canUndo)
        store.undo(5)
        assertEquals(listOf("a", "b"), store.current(5).texts)
        assertEquals(NoteColor.Preset(PresetColor.Blue), store.current(5).color)
        // The old key is gone once the note has been saved in the new format.
        assertEquals(null, dataStore.data.first()[stringPreferencesKey("w5_removed")])
    }

    @Test fun `title and sizes persist per widget and go with it`() = runTest {
        val store = newStore()
        store.add(1, "small", 11)
        store.add(1, "big", 32)
        store.setTitle(1, "Groceries: 5", 26)
        val note = store.current(1)
        assertEquals(listOf(Line("big", 32), Line("small", 11)), note.lines)
        assertEquals("Groceries: 5", note.title)
        assertEquals(26, note.titleSize)
        assertEquals(Note.BLANK, store.current(2))

        store.delete(intArrayOf(1))
        assertEquals(Note.BLANK, store.current(1))
    }

    @Test fun `notes saved by version 1_2 keep their lines and undo at the default size`() = runTest {
        val file = tmp.newFolder().resolve("notes.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope,
            produceFile = { file },
        )
        dataStore.edit {
            it[stringPreferencesKey("w5_lines")] = LineCodec.encode(listOf("a", "b2"))
            it[stringPreferencesKey("w5_history")] = LineCodec.encode(
                listOf(LineCodec.encode(listOf("E", "0", "b", "b2")), LineCodec.encode(listOf("R", "0", "c"))),
            )
        }
        val store = NoteStore(dataStore)
        assertEquals(listOf(Line("a", 15), Line("b2", 15)), store.current(5).lines)
        assertEquals("", store.current(5).title)
        store.undo(5)
        store.undo(5)
        assertEquals(listOf(Line("a"), Line("b"), Line("c")), store.current(5).lines)
    }
}
