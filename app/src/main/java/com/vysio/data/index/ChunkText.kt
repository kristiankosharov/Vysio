package com.vysio.data.index

/**
 * Splits a note into pieces of at most [maxChars], cut at a paragraph, a line, a sentence or a word
 * (the first of those found in the second half of the piece). Each piece starts [overlap] characters
 * before the last one ended, on a whole word, so an idea cut in two is still whole in one piece.
 * Short notes stay as one piece.
 */
fun chunkText(text: String, maxChars: Int = 600, overlap: Int = 100): List<String> {
    val clean = text.trim()
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < clean.length) {
        var end = minOf(start + maxChars, clean.length)
        if (end < clean.length) {
            val window = clean.substring(start, end)
            val cut = listOf("\n\n", "\n", ". ", " ")
                .map { window.lastIndexOf(it) }
                .firstOrNull { it > maxChars / 2 }
            if (cut != null) end = start + cut + 1
        }
        chunks += clean.substring(start, end).trim()
        if (end == clean.length) break
        val back = clean.indexOf(' ', end - overlap) // start the overlap on a whole word
        start = if (back in start until end - 1) back + 1 else end // always move forward
    }
    return chunks.filter { it.isNotEmpty() }
}
