package com.kjflatts.stickies.note

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notesDataStore: DataStore<Preferences> by preferencesDataStore(name = "notes")

/**
 * Keeps every widget's note on the device, in one DataStore file, keyed by app-widget id.
 * A widget id that has never been written reads as a blank note.
 */
class NoteStore(private val dataStore: DataStore<Preferences>) {

    fun note(widgetId: Int): Flow<Note> =
        dataStore.data.map { it.readNote(widgetId) }.distinctUntilChanged()

    suspend fun current(widgetId: Int): Note = note(widgetId).first()

    /** Atomically applies [transform] to a widget's note and returns the result. */
    suspend fun update(widgetId: Int, transform: (Note) -> Note): Note {
        lateinit var result: Note
        dataStore.edit { prefs ->
            result = transform(prefs.readNote(widgetId))
            prefs[linesKey(widgetId)] = LineCodec.encode(result.lines)
            prefs[historyKey(widgetId)] = LineCodec.encodeHistory(result.history)
            prefs.remove(legacyRemovedKey(widgetId))
            prefs[colorKey(widgetId)] = NoteColor.encode(result.color)
        }
        return result
    }

    suspend fun add(widgetId: Int, raw: String) = update(widgetId) { NoteEditor.add(it, raw) }

    suspend fun edit(widgetId: Int, index: Int, raw: String, expectedText: String? = null) =
        update(widgetId) { NoteEditor.edit(it, index, raw, expectedText) }

    suspend fun remove(widgetId: Int, index: Int, expectedText: String? = null) =
        update(widgetId) { NoteEditor.remove(it, index, expectedText) }

    suspend fun undo(widgetId: Int) = update(widgetId) { NoteEditor.undo(it) }

    suspend fun setColor(widgetId: Int, color: NoteColor) =
        update(widgetId) { NoteEditor.setColor(it, color) }

    /** Forgets notes whose widgets were removed from the home screen. */
    suspend fun delete(widgetIds: IntArray) {
        dataStore.edit { prefs ->
            for (id in widgetIds) {
                prefs.remove(linesKey(id))
                prefs.remove(historyKey(id))
                prefs.remove(legacyRemovedKey(id))
                prefs.remove(colorKey(id))
            }
        }
    }

    private fun Preferences.readNote(widgetId: Int) = Note(
        lines = LineCodec.decode(this[linesKey(widgetId)]),
        history = this[historyKey(widgetId)]?.let { LineCodec.decodeHistory(it) }
            ?: LineCodec.decodeLegacyRemoved(this[legacyRemovedKey(widgetId)]),
        color = NoteColor.decode(this[colorKey(widgetId)]),
    )

    private fun linesKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_lines")
    private fun historyKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_history")

    /** Where 1.0 and 1.1 kept removed lines; read once, then replaced by the history key. */
    private fun legacyRemovedKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_removed")
    private fun colorKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_color")

    companion object {
        fun get(context: Context) = NoteStore(context.applicationContext.notesDataStore)
    }
}
