package com.kjflatts.stickies.note

/** Pure add / edit / remove / undo rules for a [Note]. Every function returns a new note. */
object NoteEditor {

    const val MAX_LINE_LENGTH = 500

    /** How many removals and edits can be undone in a row. */
    const val MAX_UNDO = 20

    /**
     * Trims [raw] and caps it at [MAX_LINE_LENGTH] characters.
     * Returns null when nothing but whitespace is left.
     */
    fun cleanLine(raw: String): String? {
        var text = raw.trim()
        if (text.length > MAX_LINE_LENGTH) {
            var end = MAX_LINE_LENGTH
            // Don't cut an emoji / surrogate pair in half.
            if (Character.isHighSurrogate(text[end - 1])) end--
            text = text.substring(0, end).trimEnd()
        }
        return text.ifEmpty { null }
    }

    /** Puts [raw] on top of the note. Blank input leaves the note unchanged. */
    fun add(note: Note, raw: String): Note {
        val line = cleanLine(raw) ?: return note
        return note.copy(lines = listOf(line) + note.lines)
    }

    /**
     * Rewrites the line at [index] as [raw], keeping its place in the note. Undo can bring
     * the old wording back. Blank or unchanged text leaves the note as it is (to drop a
     * line, use ×). [expectedText] works as in [remove].
     */
    fun edit(note: Note, index: Int, raw: String, expectedText: String? = null): Note {
        val target = locate(note, index, expectedText)
        if (target !in note.lines.indices) return note
        val after = cleanLine(raw) ?: return note
        val before = note.lines[target]
        if (after == before) return note
        return note.copy(
            lines = note.lines.toMutableList().apply { set(target, after) },
            history = push(note, EditedLine(before, after, note.lines.lastIndex - target)),
        )
    }

    /**
     * Removes the line at [index]. When [expectedText] is given and the line at [index]
     * no longer matches (the note changed under a stale tap), the first line with that
     * text is removed instead; if there is none, nothing happens.
     */
    fun remove(note: Note, index: Int, expectedText: String? = null): Note {
        val target = locate(note, index, expectedText)
        if (target !in note.lines.indices) return note
        return note.copy(
            lines = note.lines.filterIndexed { i, _ -> i != target },
            history = push(note, RemovedLine(note.lines[target], note.lines.lastIndex - target)),
        )
    }

    /** Changes the note's paper color; the lines and undo history stay. */
    fun setColor(note: Note, color: NoteColor): Note = note.copy(color = color)

    /** Reverses the most recent removal or edit. */
    fun undo(note: Note): Note {
        val last = note.history.firstOrNull() ?: return note
        val rest = note.history.drop(1)
        return when (last) {
            is RemovedLine -> {
                val insertAt = (note.lines.size - last.positionFromBottom).coerceIn(0, note.lines.size)
                val lines = note.lines.toMutableList().apply { add(insertAt, last.text) }
                note.copy(lines = lines, history = rest)
            }
            is EditedLine -> {
                val target = locate(note, note.lines.lastIndex - last.positionFromBottom, last.after)
                if (target !in note.lines.indices) return note.copy(history = rest)
                note.copy(
                    lines = note.lines.toMutableList().apply { set(target, last.before) },
                    history = rest,
                )
            }
        }
    }

    private fun locate(note: Note, index: Int, expectedText: String?): Int = when {
        expectedText == null -> index
        note.lines.getOrNull(index) == expectedText -> index
        else -> note.lines.indexOf(expectedText)
    }

    private fun push(note: Note, step: UndoStep) = (listOf(step) + note.history).take(MAX_UNDO)
}
