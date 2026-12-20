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

    /**
     * Undo history: one record per step, each record itself packed with [encode] as
     * `R, position, text` (removal) or `E, position, before, after` (edit).
     */
    fun encodeHistory(steps: List<UndoStep>): String = encode(
        steps.map { step ->
            encode(
                when (step) {
                    is RemovedLine -> listOf("R", step.positionFromBottom.toString(), step.text)
                    is EditedLine -> listOf("E", step.positionFromBottom.toString(), step.before, step.after)
                },
            )
        },
    )

    fun decodeHistory(encoded: String?): List<UndoStep> = decode(encoded).mapNotNull { record ->
        val f = decode(record)
        val position = f.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        when (f.getOrNull(0)) {
            "R" -> f.getOrNull(2)?.let { RemovedLine(it, position) }
            "E" -> if (f.size >= 4) EditedLine(f[2], f[3], position) else null
            else -> null
        }
    }

    /** Version 1.0/1.1 kept only removals, as flat `position, text` pairs. */
    fun decodeLegacyRemoved(encoded: String?): List<UndoStep> =
        decode(encoded).chunked(2).mapNotNull { pair ->
            val position = pair.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val text = pair.getOrNull(1) ?: return@mapNotNull null
            RemovedLine(text, position)
        }

    /** Writes the 1.0/1.1 format; only used by tests to check reading old notes. */
    internal fun encodeLegacyRemoved(items: List<RemovedLine>): String =
        encode(items.flatMap { listOf(it.positionFromBottom.toString(), it.text) })
}
