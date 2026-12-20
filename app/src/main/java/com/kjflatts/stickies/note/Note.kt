package com.kjflatts.stickies.note

/**
 * The contents of one sticky note (one widget instance).
 *
 * @property lines the note's lines, newest first.
 * @property history removals and edits that undo can reverse, most recent first.
 * @property color the note's paper color.
 */
data class Note(
    val lines: List<String> = emptyList(),
    val history: List<UndoStep> = emptyList(),
    val color: NoteColor = NoteColor.Default,
) {
    val isBlank: Boolean get() = lines.isEmpty()
    val canUndo: Boolean get() = history.isNotEmpty()

    companion object {
        val BLANK = Note()
    }
}

/**
 * Something undo can reverse. [positionFromBottom] is where the line sat, counted from the
 * bottom of the note, which stays stable when newer lines are added on top afterwards.
 */
sealed interface UndoStep {
    val positionFromBottom: Int
}

/** A line that was removed with ×. */
data class RemovedLine(val text: String, override val positionFromBottom: Int) : UndoStep

/** A line whose wording was changed from [before] to [after]. */
data class EditedLine(
    val before: String,
    val after: String,
    override val positionFromBottom: Int,
) : UndoStep
