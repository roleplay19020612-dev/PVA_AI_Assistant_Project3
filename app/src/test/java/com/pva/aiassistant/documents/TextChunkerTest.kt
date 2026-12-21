package com.pva.aiassistant.documents

import org.junit.Assert.*
import org.junit.Test

class TextChunkerTest {
    @Test fun splitsLongTextWithOverlapAndOffsets() {
        val text = (1..400).joinToString(" ") { "слово$it" }
        val chunks = TextChunker.split(text, maxChars = 180, overlap = 30)
        assertTrue(chunks.size > 1)
        assertEquals(0, chunks.first().startOffset)
        assertTrue(chunks.zipWithNext().all { (a, b) -> b.startOffset < a.endOffset })
        assertTrue(chunks.all { it.text.isNotBlank() })
    }

    @Test fun extractsNormalizedTerms() {
        assertEquals(setOf("астана", "казахстан"), TextChunker.terms("Астана, Казахстан и это."))
    }
}
