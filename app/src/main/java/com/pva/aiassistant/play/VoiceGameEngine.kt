package com.pva.aiassistant.play

import java.text.Normalizer
import java.util.Locale

/** Lightweight text-first games. No graphics, network calls or extra model are required. */
class VoiceGameEngine {
    enum class Mode { CITIES, WORDS, RIDDLES, YES_NO, ASSOCIATIONS, QUIZ, TRUE_FALSE }
    data class Reply(val text: String, val finished: Boolean = false, val score: Int? = null)

    private var mode: Mode? = null
    private val used = linkedSetOf<String>()
    private var expectedLetter: Char? = null
    private var score = 0
    private var questionIndex = 0
    private val riddles = listOf(
        "Что можно услышать, но нельзя увидеть или потрогать?" to setOf("эхо"),
        "Что становится больше, если его перевернуть вверх ногами: цифра 6 или 9?" to setOf("6", "шесть"),
        "Без окон, без дверей, полна горница людей. Что это?" to setOf("огурец")
    )

    fun start(newMode: Mode): Reply {
        mode = newMode
        used.clear(); expectedLetter = null; score = 0; questionIndex = 0
        return Reply(when (newMode) {
            Mode.CITIES -> "Играем в города! Назови любой город. Повторять города нельзя."
            Mode.WORDS -> "Играем в слова! Назови любое слово, затем продолжаем с последней буквы."
            Mode.RIDDLES -> "Начинаем загадки. ${riddles[0].first}"
            Mode.YES_NO -> "Я загадал предмет. Задавай вопросы, на которые можно ответить только да или нет."
            Mode.ASSOCIATIONS -> "Начинаем ассоциации. Моё слово: море. Твоя очередь!"
            Mode.QUIZ -> "Викторина начинается! Столица Казахстана?"
            Mode.TRUE_FALSE -> "Правда или ложь: Земля вращается вокруг Солнца."
        })
    }

    fun stop(): Reply { val old = score; mode = null; used.clear(); expectedLetter = null; return Reply("Игра остановлена. Твой результат: $old очков.", true, old) }

    fun accept(raw: String): Reply {
        val text = raw.trim()
        if (text.isEmpty()) return Reply("Не расслышал ответ. Повтори, пожалуйста.")
        if (text.equals("стоп игра", true) || text.equals("закончить игру", true)) return stop()
        val active = mode ?: return Reply("Сначала выбери игру: города, слова, загадки, ассоциации или викторина.")
        return when (active) {
            Mode.CITIES -> chain(text, "город")
            Mode.WORDS -> chain(text, "слово")
            Mode.RIDDLES -> {
                val answers = riddles[questionIndex % riddles.size].second
                if (normalize(text) in answers) {
                    score++; questionIndex++
                    if (questionIndex >= riddles.size) { mode = null; Reply("Все загадки решены! Отличный результат: $score очков.", true, score) }
                    else Reply("Верно! Следующая загадка: ${riddles[questionIndex].first}", score = score)
                } else Reply("Пока не угадал. Подумай ещё или попроси подсказку.")
            }
            Mode.YES_NO -> {
                if (normalize(text).contains("книга")) { score++; mode = null; Reply("Угадал! Это была книга. +1 очко.", true, score) }
                else {
                    val q = normalize(text)
                    val answer = when {
                        listOf("читают", "читать", "страниц", "бумажн", "текст").any { q.contains(it) } -> "Да."
                        listOf("жив", "животн", "растет", "растет", "едят", "пьют").any { q.contains(it) } -> "Нет."
                        else -> "Не могу уверенно ответить на такой вопрос. Попробуй спросить, читают ли это или сделано ли оно из бумаги."
                    }
                    Reply("$answer Можешь продолжать задавать вопросы или назвать предмет.")
                }
            }
            Mode.ASSOCIATIONS -> { score++; Reply("Интересная ассоциация «$text»! Моё следующее слово: космос.", score = score) }
            Mode.QUIZ -> if (normalize(text) in setOf("астана", "нур султан")) { score++; Reply("Правильно! +1 очко. Следующий вопрос: Сколько дней в високосном году?", score = score) } else Reply("Пока неверно. Подумай ещё: это город Казахстана.")
            Mode.TRUE_FALSE -> if (normalize(text) in setOf("правда", "верно", "да")) { score++; Reply("Верно! +1 очко. Следующее утверждение: у пауков шесть ног.", score = score) } else Reply("Неверно. Правильный ответ: правда. Следующее утверждение: у пауков шесть ног.")
        }
    }

    private fun chain(raw: String, kind: String): Reply {
        val value = raw.trim().replace(Regex("\\s+"), " ")
        val key = normalize(value)
        if (key.length < 2) return Reply("Назови $kind подлиннее.")
        if (key in used) return Reply("Это уже было. Назови другой $kind.")
        val first = key.first()
        if (expectedLetter != null && first != expectedLetter) return Reply("Нужно назвать $kind на букву «${expectedLetter!!.uppercaseChar()}». Попробуй ещё.")
        used += key
        val last = key.lastOrNull { it.isLetter() } ?: key.last()
        expectedLetter = if (last in setOf('ь', 'ъ', 'ы')) key.dropLast(1).lastOrNull { it.isLetter() } else last
        score++
        return Reply("Принято: $value. Теперь назови $kind на букву «${expectedLetter!!.uppercaseChar()}». Очков: $score.", score = score)
    }

    fun currentMode(): Mode? = mode
    fun score(): Int = score
    fun usedItems(): Set<String> = used.toSet()

    private fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('ё', 'е').trim()
}
