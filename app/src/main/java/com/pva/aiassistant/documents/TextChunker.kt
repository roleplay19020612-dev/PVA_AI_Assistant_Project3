package com.pva.aiassistant.documents

/** Deterministic chunking for document retrieval; preserves source/page metadata. */
object TextChunker {
    data class Chunk(val index: Int, val text: String, val startOffset: Int, val endOffset: Int)

    fun split(text: String, maxChars: Int = 1_200, overlap: Int = 160): List<Chunk> {
        require(maxChars in 128..8_000)
        require(overlap in 0 until maxChars)
        if (text.isBlank()) return emptyList()
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        val result = mutableListOf<Chunk>()
        var start = 0
        while (start < normalized.length) {
            var end = minOf(start + maxChars, normalized.length)
            if (end < normalized.length) {
                val boundary = normalized.lastIndexOfAny(charArrayOf('\n', '.', '!', '?', ' '), end)
                if (boundary > start + maxChars / 2) end = boundary + 1
            }
            val part = normalized.substring(start, end).trim()
            if (part.isNotEmpty()) result += Chunk(result.size, part, start, end)
            if (end >= normalized.length) break
            start = (end - overlap).coerceAtLeast(start + 1)
        }
        return result
    }

    fun terms(text: String): Set<String> = Regex("[\\p{L}\\p{N}]{2,}")
        .findAll(text.lowercase())
        .map { it.value }
        .filterNot { it in STOP_WORDS }
        .toSet()

    private val STOP_WORDS = setOf("это", "как", "что", "для", "или", "при", "the", "and", "with", "from")
}
