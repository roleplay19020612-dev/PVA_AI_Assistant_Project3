package com.pva.aiassistant.play

/** Recognizes short spoken commands without requiring a separate game interface. */
object PlayCommandParser {
    data class Command(val action: Action, val mode: VoiceGameEngine.Mode? = null)
    enum class Action { START, STOP, NONE }

    fun parse(text: String): Command {
        val value = text.trim().lowercase().replace('ё', 'е')
        if (value in setOf("стоп игра", "закончить игру", "выйти из игры")) return Command(Action.STOP)
        if (value.startsWith("игра города") || value == "города") return Command(Action.START, VoiceGameEngine.Mode.CITIES)
        if (value.startsWith("игра слова") || value == "слова") return Command(Action.START, VoiceGameEngine.Mode.WORDS)
        if (value.startsWith("игра загадки") || value == "загадки") return Command(Action.START, VoiceGameEngine.Mode.RIDDLES)
        if (value.startsWith("игра ассоциации") || value == "ассоциации") return Command(Action.START, VoiceGameEngine.Mode.ASSOCIATIONS)
        if (value.startsWith("викторина")) return Command(Action.START, VoiceGameEngine.Mode.QUIZ)
        if (value.startsWith("правда или ложь")) return Command(Action.START, VoiceGameEngine.Mode.TRUE_FALSE)
        if (value.startsWith("угадай предмет")) return Command(Action.START, VoiceGameEngine.Mode.YES_NO)
        return Command(Action.NONE)
    }
}
