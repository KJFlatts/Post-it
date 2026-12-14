package com.kjflatts.stickies.note

/** Pure add / remove / undo rules for a [Note]. Every function returns a new note. */
object NoteEditor {

    const val MAX_LINE_LENGTH = 500

    /** How many removals can be undone in a row. */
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
     * Removes the line at [index]. When [expectedText] is given and the line at [index]
     * no longer matches (the note changed under a stale tap), the first line with that
     * text is removed instead; if there is none, nothing happens.
     */
    fun remove(note: Note, index: Int, expectedText: String? = null): Note {
        val target = when {
            expectedText == null -> index
            note.lines.getOrNull(index) == expectedText -> index
            else -> note.lines.indexOf(expectedText)
        }
        if (target !in note.lines.indices) return note

        val removedLine = RemovedLine(
            text = note.lines[target],
            positionFromBottom = note.lines.lastIndex - target,
        )
        return note.copy(
            lines = note.lines.filterIndexed { i, _ -> i != target },
            removed = (listOf(removedLine) + note.removed).take(MAX_UNDO),
        )
    }

    /** Changes the note's paper color; the lines and undo history stay. */
    fun setColor(note: Note, color: NoteColor): Note = note.copy(color = color)

    /** Restores the most recently removed line to where it was. */
    fun undo(note: Note): Note {
        val last = note.removed.firstOrNull() ?: return note
        val insertAt = (note.lines.size - last.positionFromBottom).coerceIn(0, note.lines.size)
        val lines = note.lines.toMutableList().apply { add(insertAt, last.text) }
        return note.copy(lines = lines, removed = note.removed.drop(1))
    }
}
