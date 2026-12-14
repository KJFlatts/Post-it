package com.kjflatts.stickies.note

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
        assertEquals(listOf("second", "first"), store.current(1).lines)

        store.remove(1, 0, "second")
        assertEquals(listOf("first"), store.current(1).lines)
        assertTrue(store.current(1).canUndo)

        store.undo(1)
        assertEquals(listOf("second", "first"), store.current(1).lines)
    }

    @Test fun `each widget starts with its own blank note`() = runTest {
        val store = newStore()
        store.add(1, "only on widget one")
        assertEquals(Note.BLANK, store.current(2))
        assertEquals(listOf("only on widget one"), store.current(1).lines)
    }

    @Test fun `deleting a widget forgets its note`() = runTest {
        val store = newStore()
        store.add(1, "gone")
        store.remove(1, 0)
        store.add(2, "kept")
        store.delete(intArrayOf(1))
        assertEquals(Note.BLANK, store.current(1))
        assertEquals(listOf("kept"), store.current(2).lines)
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
}
