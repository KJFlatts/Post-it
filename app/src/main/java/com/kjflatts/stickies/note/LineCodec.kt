package com.kjflatts.stickies.note

/**
 * Packs a list of strings into one string as `<length>:<text>` records, so any text
 * (newlines, separators, emoji) round-trips exactly. Decoding stops at the first
 * malformed record and keeps everything before it.
 */
object LineCodec {

    fun encode(items: List<String>): String = buildString {
        for (item in items) append(item.length).append(':').append(item)
    }

    fun decode(encoded: String?): List<String> {
        if (encoded.isNullOrEmpty()) return emptyList()
        val out = mutableListOf<String>()
        var pos = 0
        while (pos < encoded.length) {
            val colon = encoded.indexOf(':', pos)
            if (colon < 0) break
            val length = encoded.substring(pos, colon).toIntOrNull() ?: break
            val end = colon + 1 + length
            if (length < 0 || end > encoded.length) break
            out += encoded.substring(colon + 1, end)
            pos = end
        }
        return out
    }

    fun encodeRemoved(items: List<RemovedLine>): String =
        encode(items.flatMap { listOf(it.positionFromBottom.toString(), it.text) })

    fun decodeRemoved(encoded: String?): List<RemovedLine> =
        decode(encoded).chunked(2).mapNotNull { pair ->
            val position = pair.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val text = pair.getOrNull(1) ?: return@mapNotNull null
            RemovedLine(text, position)
        }
}
