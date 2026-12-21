package com.pva.aiassistant.play

import org.junit.Assert.*
import org.junit.Test

class VoiceGameEngineTest {
    @Test fun citiesUsesLastLetterAndRejectsDuplicate() {
        val game = VoiceGameEngine()
        game.start(VoiceGameEngine.Mode.CITIES)
        assertTrue(game.accept("Астана").text.contains("А"))
        assertTrue(game.accept("Алматы").text.contains("Т"))
        assertTrue(game.accept("Астана").text.contains("уже было"))
    }

    @Test fun stopCommandEndsGame() {
        val game = VoiceGameEngine(); game.start(VoiceGameEngine.Mode.WORDS)
        assertTrue(game.accept("стоп игра").finished)
        assertNull(game.currentMode())
    }

    @Test fun parserRecognizesSpokenGameCommands() {
        assertEquals(VoiceGameEngine.Mode.CITIES, PlayCommandParser.parse("Игра города").mode)
        assertEquals(PlayCommandParser.Action.STOP, PlayCommandParser.parse("Стоп игра").action)
    }

    @Test fun riddleAwardsPointForCorrectAnswer() {
        val game = VoiceGameEngine(); game.start(VoiceGameEngine.Mode.RIDDLES)
        assertEquals(1, game.accept("эхо").score)
    }
}
