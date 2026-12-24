package com.kjflatts.stickies.note

/** One line of a note and the font size it is shown at, in sp. */
data class Line(val text: String, val size: Int = FontSize.DEFAULT_LINE)

/** The font sizes a title or line can have, in sp, and how A− and A+ move between them. */
object FontSize {

    val STEPS = listOf(11, 13, 15, 18, 22, 26, 32, 40)

    const val DEFAULT_LINE = 15
    const val DEFAULT_TITLE = 22

    /** The next size up, or [size] itself when it is already the largest. */
    fun larger(size: Int): Int = STEPS.firstOrNull { it > size } ?: size

    /** The next size down, or [size] itself when it is already the smallest. */
    fun smaller(size: Int): Int = STEPS.lastOrNull { it < size } ?: size

    /** Reads a stored size; anything missing or out of range becomes [default]. */
    fun decode(encoded: String?, default: Int): Int =
        encoded?.toIntOrNull()?.takeIf { it in STEPS.first()..STEPS.last() } ?: default
}
