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
            prefs[linesKey(widgetId)] = LineCodec.encode(result.lines.map { it.text })
            prefs[sizesKey(widgetId)] = LineCodec.encodeSizes(result.lines)
            prefs[historyKey(widgetId)] = LineCodec.encodeHistory(result.history)
            prefs.remove(legacyRemovedKey(widgetId))
            prefs[colorKey(widgetId)] = NoteColor.encode(result.color)
            prefs[appearanceKey(widgetId)] = result.appearance.storedValue
            prefs[titleKey(widgetId)] = result.title
            prefs[titleSizeKey(widgetId)] = result.titleSize.toString()
        }
        return result
    }

    suspend fun add(widgetId: Int, raw: String, size: Int = FontSize.DEFAULT_LINE) =
        update(widgetId) { NoteEditor.add(it, raw, size) }

    suspend fun edit(widgetId: Int, index: Int, raw: String, expectedText: String? = null, size: Int? = null) =
        update(widgetId) { NoteEditor.edit(it, index, raw, expectedText, size) }

    suspend fun remove(widgetId: Int, index: Int, expectedText: String? = null) =
        update(widgetId) { NoteEditor.remove(it, index, expectedText) }

    suspend fun undo(widgetId: Int) = update(widgetId) { NoteEditor.undo(it) }

    suspend fun setTitle(widgetId: Int, raw: String, size: Int) =
        update(widgetId) { NoteEditor.setTitle(it, raw, size) }

    suspend fun setColor(widgetId: Int, color: NoteColor) =
        update(widgetId) { NoteEditor.setColor(it, color) }

    suspend fun setAppearance(widgetId: Int, color: NoteColor, appearance: NoteAppearance) =
        update(widgetId) { it.copy(color = color, appearance = appearance) }

    /** Forgets notes whose widgets were removed from the home screen. */
    suspend fun delete(widgetIds: IntArray) {
        dataStore.edit { prefs ->
            for (id in widgetIds) {
                prefs.remove(linesKey(id))
                prefs.remove(sizesKey(id))
                prefs.remove(titleKey(id))
                prefs.remove(titleSizeKey(id))
                prefs.remove(historyKey(id))
                prefs.remove(legacyRemovedKey(id))
                prefs.remove(colorKey(id))
                prefs.remove(appearanceKey(id))
            }
        }
    }

    private fun Preferences.readNote(widgetId: Int) = Note(
        lines = LineCodec.decodeLines(this[linesKey(widgetId)], this[sizesKey(widgetId)]),
        history = this[historyKey(widgetId)]?.let { LineCodec.decodeHistory(it) }
            ?: LineCodec.decodeLegacyRemoved(this[legacyRemovedKey(widgetId)]),
        color = NoteColor.decode(this[colorKey(widgetId)]),
        appearance = NoteAppearance.decode(this[appearanceKey(widgetId)]),
        title = this[titleKey(widgetId)].orEmpty(),
        titleSize = FontSize.decode(this[titleSizeKey(widgetId)], FontSize.DEFAULT_TITLE),
    )

    private fun linesKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_lines")
    private fun sizesKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_sizes")
    private fun titleKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_title")
    private fun titleSizeKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_title_size")
    private fun historyKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_history")

    /** Where 1.0 and 1.1 kept removed lines; read once, then replaced by the history key. */
    private fun legacyRemovedKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_removed")
    private fun colorKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_color")
    private fun appearanceKey(widgetId: Int) = stringPreferencesKey("w${widgetId}_appearance")

    companion object {
        fun get(context: Context) = NoteStore(context.applicationContext.notesDataStore)
    }
}
