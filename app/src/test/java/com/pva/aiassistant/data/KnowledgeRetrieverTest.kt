package com.pva.aiassistant.data

import org.junit.Assert.*
import org.junit.Test

class KnowledgeRetrieverTest {
    @Test fun ranksRelevantDocumentAndIgnoresUnrelatedRecords() {
        val items = listOf(
            KnowledgeRetriever.Candidate("Руководство по автомобилю", "Замена масла и обслуживание двигателя", "document:car.txt"),
            KnowledgeRetriever.Candidate("Рецепты", "Как приготовить суп", "document:food.txt"),
            KnowledgeRetriever.Candidate("Автоматическая память", "Автомобиль пользователя", "memory:auto"),
            KnowledgeRetriever.Candidate("Встроенный словарь", "автомобиль двигатель масло", "builtin:language-pack-v1")
        )
        val hits = KnowledgeRetriever.search("Как заменить масло в двигателе автомобиля", items)
        assertEquals(1, hits.size)
        assertEquals("Руководство по автомобилю", hits.first().item.title)
    }

    @Test fun returnsEmptyForBlankOrStopWordOnlyQuery() {
        val item = KnowledgeRetriever.Candidate("Заметка", "Полезная информация", "user")
        assertTrue(KnowledgeRetriever.search("   ", listOf(item)).isEmpty())
        assertTrue(KnowledgeRetriever.search("и что для", listOf(item)).isEmpty())
    }

    @Test fun limitsNumberOfResults() {
        val items = (1..8).map {
            KnowledgeRetriever.Candidate("Документ $it", "Сведения о ремонте автомобиля номер $it", "document:$it")
        }
        assertEquals(3, KnowledgeRetriever.search("ремонт автомобиля", items, limit = 3).size)
    }
}
