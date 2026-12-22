package com.pva.aiassistant.data

import org.junit.Assert.*
import org.junit.Test

class MemoryPolicyTest {
    @Test fun remembersStableNonSensitivePreferences() {
        assertEquals("Всегда отвечай по-русски.", MemoryPolicy.candidate("Всегда отвечай по-русски."))
        assertNotNull(MemoryPolicy.candidate("Запомни: для проекта 3 сохраняй названия кнопок на русском."))
    }
    @Test fun rejectsSecretsAndSensitiveInformation() {
        assertNull(MemoryPolicy.candidate("Запомни мой пароль от почты: abc123"))
        assertNull(MemoryPolicy.candidate("Запомни мой API key: abc123"))
        assertNull(MemoryPolicy.candidate("Запомни мой секретный токен доступа"))
        assertNull(MemoryPolicy.candidate("Запомни мой ИИН 123456789012"))
        assertNull(MemoryPolicy.candidate("Запомни мой адрес: улица Абая, дом 12"))
        assertNull(MemoryPolicy.candidate("Запомни мой номер телефона"))
        assertNull(MemoryPolicy.candidate("Запомни мой адрес: Абая 12"))
        assertNull(MemoryPolicy.candidate("Запомни мой номер: +7 777 123-45-67"))
        assertNull(MemoryPolicy.candidate("Запомни дату рождения 01.02.1990"))
        assertNull(MemoryPolicy.candidate("Запомни мой диагноз и лекарства"))
        assertNull(MemoryPolicy.candidate("Запомни, что у меня депрессия"))
        assertNull(MemoryPolicy.candidate("Запомни мою сексуальную ориентацию"))
    }
    @Test fun rejectsOneOffAndTemporaryRequests() {
        assertNull(MemoryPolicy.candidate("Сегодня отвечай коротко."))
        assertNull(MemoryPolicy.candidate("Найди мне погоду на завтра."))
        assertNull(MemoryPolicy.candidate("Сколько стоит этот телефон?"))
        assertNull(MemoryPolicy.candidate("Всегда забываю, где оставил ключи."))
        assertNull(MemoryPolicy.candidate("В будущем у меня будет другая работа."))
    }
    @Test fun detectsPreferenceDimensionsForConflictReplacement() {
        assertEquals("language:response", MemoryPolicy.conflictKey("Всегда отвечай по-русски."))
        assertEquals("language:response", MemoryPolicy.conflictKey("Всегда отвечай по-английски."))
        assertEquals("style:length", MemoryPolicy.conflictKey("Всегда объясняй подробно."))
        assertNull(MemoryPolicy.conflictKey("Запомни название моего проекта."))
    }

    @Test fun systemInstructionsUseRealLineBreaks() {
        val instructions = MemoryPolicy.systemInstructions()
        assertTrue(instructions.contains("\n- Считай заголовки"))
        assertFalse(instructions.contains("\\n- Считай заголовки"))
    }

    @Test fun rejectsContactLikeMessages() {
        assertNull(MemoryPolicy.candidate("Запомни мой email test@example.com"))
    }
}
