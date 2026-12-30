package com.pva.aiassistant.play

import org.junit.Assert.*
import org.junit.Test

class StoryStudioTest {
    @Test fun storyKeepsCharacterAndTurnsInContext() {
        val character = StoryStudio.createCharacter("Мира", "Исследователь", "Смелая", "Из маленького города", "Найти тайну")
        val story = StoryStudio.createStory("Затерянный город", StoryStudio.Genre.ADVENTURE, listOf(character))
        val updated = StoryStudio.appendTurn(story, "Мира", "Я вошла в старую библиотеку.")
        val context = StoryStudio.context(updated)
        assertTrue(context.contains("Мира"))
        assertTrue(context.contains("старую библиотеку"))
        assertEquals(1, updated.turns.size)
    }

    @Test fun storySupportsSeveralCharactersAndSpeakerRotation() {
        val first = StoryStudio.createCharacter("Арина", "Путешественница", "Смелая", "Город", "Найти храм")
        val second = StoryStudio.createCharacter("Робот", "Спутник", "Спокойный", "Лаборатория", "Помочь Арине")
        val story = StoryStudio.createStory("Путь", StoryStudio.Genre.SCI_FI, listOf(first, second))
        assertEquals("Робот", StoryStudio.nextSpeaker(story, "Арина")?.name)
        assertTrue(StoryStudio.buildContinuationPrompt(story, "Открыть дверь").contains("Открыть дверь"))
    }

    @Test fun continuationPromptCarriesPriorTurnsAndKeepsUserInControl() {
        val hero = StoryStudio.createCharacter("Мира", "Исследователь", "Осторожная", "Археолог", "Найти архив")
        val story = StoryStudio.createStory("Архив", StoryStudio.Genre.MYSTERY, listOf(hero))
        val withHistory = StoryStudio.appendTurn(story, "Мира", "Я нашла запертую дверь.")
        val prompt = StoryStudio.buildContinuationPrompt(withHistory, "Попробовать открыть ключом")
        assertTrue(prompt.contains("Я нашла запертую дверь."))
        assertTrue(prompt.contains("Попробовать открыть ключом"))
        assertTrue(prompt.contains("не решай важный выбор за пользователя"))
        assertTrue(prompt.contains("Мира"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun characterRequiresName() { StoryStudio.createCharacter("", "Роль", "Характер", "Прошлое", "Цель") }
}
