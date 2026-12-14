package com.kjflatts.stickies.note

/**
 * The contents of one sticky note (one widget instance).
 *
 * @property lines the note's lines, newest first.
 * @property removed lines that were removed and can be brought back, most recent first.
 * @property color the note's paper color.
 */
data class Note(
    val lines: List<String> = emptyList(),
    val removed: List<RemovedLine> = emptyList(),
    val color: NoteColor = NoteColor.Default,
) {
    val isBlank: Boolean get() = lines.isEmpty()
    val canUndo: Boolean get() = removed.isNotEmpty()

    companion object {
        val BLANK = Note()
    }
}

/**
 * A removed line plus where it sat, counted from the bottom of the note.
 * Counting from the bottom keeps the spot stable when newer lines are added on top
 * after the removal.
 */
data class RemovedLine(val text: String, val positionFromBottom: Int)
