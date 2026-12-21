package com.pva.aiassistant.play

/** Simple persistent-ready story data model; storage adapter can serialize these records. */
object StoryStudio {
    enum class Genre { FANTASY, SCI_FI, DETECTIVE, ADVENTURE, MYSTERY, COMEDY, DRAMA }
    data class CharacterCard(val id: String, val name: String, val role: String, val personality: String, val background: String, val goal: String)
    data class StoryTurn(val speaker: String, val text: String, val turn: Long)
    data class StorySession(val id: String, val title: String, val genre: Genre, val characters: List<CharacterCard>, val turns: List<StoryTurn>, val isActive: Boolean = true)

    fun createCharacter(name: String, role: String, personality: String, background: String, goal: String): CharacterCard {
        require(name.isNotBlank()) { "У персонажа должно быть имя" }
        return CharacterCard(java.util.UUID.randomUUID().toString(), name.trim(), role.trim(), personality.trim(), background.trim(), goal.trim())
    }

    fun createStory(title: String, genre: Genre, characters: List<CharacterCard>): StorySession {
        require(title.isNotBlank()) { "У истории должно быть название" }
        require(characters.isNotEmpty()) { "Добавь хотя бы одного персонажа" }
        return StorySession(java.util.UUID.randomUUID().toString(), title.trim(), genre, characters.toList(), emptyList())
    }

    fun appendTurn(session: StorySession, speaker: String, text: String): StorySession {
        require(session.isActive) { "История уже завершена" }
        require(speaker.isNotBlank() && text.isNotBlank())
        return session.copy(turns = session.turns + StoryTurn(speaker.trim(), text.trim(), (session.turns.lastOrNull()?.turn ?: 0L) + 1L))
    }

    fun finish(session: StorySession): StorySession = session.copy(isActive = false)

    fun characterByName(session: StorySession, name: String): CharacterCard? =
        session.characters.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    fun nextSpeaker(session: StorySession, after: String? = null): CharacterCard? {
        if (session.characters.isEmpty()) return null
        val index = session.characters.indexOfFirst { it.name.equals(after, ignoreCase = true) }
        return session.characters[(index + 1).mod(session.characters.size)]
    }

    /** Prompt scaffold for a future connected LLM; this function does not generate a story itself. */
    fun buildContinuationPrompt(session: StorySession, userChoice: String): String = buildString {
        append("Продолжи интерактивную историю на русском языке. Не меняй установленные факты и характеры. ")
        append("Сохраняй причинно-следственную связь, не решай важный выбор за пользователя. ")
        append("Жанр: ${session.genre}. Название: ${session.title}.\n")
        session.characters.forEach { c ->
            append("Персонаж ${c.name}: ${c.role}; характер: ${c.personality}; прошлое: ${c.background}; цель: ${c.goal}.\n")
        }
        append("Предыдущие события:\n${context(session, 20)}\n")
        append("Последний выбор/реплика пользователя: $userChoice\n")
        append("Ответь сценой и оставь пользователю понятный следующий выбор.")
    }

    fun context(session: StorySession, maxTurns: Int = 20): String = buildString {
        append("Жанр: ${session.genre}. История: ${session.title}.\n")
        session.characters.forEach { append("Персонаж ${it.name}: роль=${it.role}; характер=${it.personality}; прошлое=${it.background}; цель=${it.goal}.\n") }
        append("Последние события:\n")
        session.turns.takeLast(maxTurns.coerceAtLeast(1)).forEach { append("${it.speaker}: ${it.text}\n") }
    }
}
