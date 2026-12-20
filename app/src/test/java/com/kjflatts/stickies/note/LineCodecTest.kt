package com.kjflatts.stickies.note

import org.junit.Assert.assertEquals
import org.junit.Test

class LineCodecTest {

    @Test fun `round trips awkward text`() {
        val lines = listOf("plain", "", "with:colon", "12:34", "multi\nline", "emoji 😀", "a".repeat(500))
        assertEquals(lines, LineCodec.decode(LineCodec.encode(lines)))
    }

    @Test fun `empty and missing decode to nothing`() {
        assertEquals(emptyList<String>(), LineCodec.decode(null))
        assertEquals(emptyList<String>(), LineCodec.decode(""))
        assertEquals("", LineCodec.encode(emptyList()))
    }

    @Test fun `corrupt data keeps what came before it`() {
        assertEquals(listOf("ok"), LineCodec.decode("2:ok9:short"))
        assertEquals(listOf("ok"), LineCodec.decode("2:okxx:bad"))
    }

    @Test fun `undo history round trips`() {
        val history = listOf(
            RemovedLine("b", 1),
            EditedLine(before = "R:2:x", after = "7:tricky\n", positionFromBottom = 0),
            RemovedLine("", 3),
            EditedLine("E", "R", 12),
        )
        assertEquals(history, LineCodec.decodeHistory(LineCodec.encodeHistory(history)))
        assertEquals(emptyList<UndoStep>(), LineCodec.decodeHistory(null))
    }

    @Test fun `reads the removed-lines format from version 1_1`() {
        val old = listOf(RemovedLine("b", 1), RemovedLine("7:tricky\n", 0))
        assertEquals(old, LineCodec.decodeLegacyRemoved(LineCodec.encodeLegacyRemoved(old)))
    }
}
