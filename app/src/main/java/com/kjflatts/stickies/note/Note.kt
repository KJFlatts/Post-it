package com.kjflatts.stickies.note

/**
 * The contents of one sticky note (one widget instance).
 *
 * @property lines the note's lines, newest first.
 * @property history removals and edits that undo can reverse, most recent first.
 * @property color the note's paper color.
 * @property title the heading above the lines; empty when the note has none.
 * @property titleSize font size of the title, in sp.
 */
data class Note(
    val lines: List<Line> = emptyList(),
    val history: List<UndoStep> = emptyList(),
    val color: NoteColor = NoteColor.Default,
    val title: String = "",
    val titleSize: Int = FontSize.DEFAULT_TITLE,
) {
    /** True when there are no lines, whether or not the note has a title. */
    val isBlank: Boolean get() = lines.isEmpty()
    val hasTitle: Boolean get() = title.isNotEmpty()
    val canUndo: Boolean get() = history.isNotEmpty()

    companion object {
        val BLANK = Note()
    }
}

/** Something undo can reverse. */
sealed interface UndoStep

/**
 * A change to one line. [positionFromBottom] is where the line sat, counted from the
 * bottom of the note, which stays stable when newer lines are added on top afterwards.
 */
sealed interface LineStep : UndoStep {
    val positionFromBottom: Int
}

/** A line that was removed with ×. */
data class RemovedLine(
    val text: String,
    override val positionFromBottom: Int,
    val size: Int = FontSize.DEFAULT_LINE,
) : LineStep

/** A line whose wording was changed from [before] to [after], or whose size was [sizeBefore]. */
data class EditedLine(
    val before: String,
    val after: String,
    override val positionFromBottom: Int,
    val sizeBefore: Int = FontSize.DEFAULT_LINE,
) : LineStep

/** A title that was added, changed, resized or cleared; holds what was there before. */
data class EditedTitle(val before: String, val sizeBefore: Int) : UndoStep
