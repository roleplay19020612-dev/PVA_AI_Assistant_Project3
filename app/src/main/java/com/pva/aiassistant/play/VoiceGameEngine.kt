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
    private val quizQuestions = listOf(
        Triple("Столица Казахстана?", setOf("астана", "нур султан"), "Это город Астана."),
        Triple("Сколько дней в високосном году?", setOf("366", "триста шестьдесят шесть"), "В високосном году 366 дней."),
        Triple("Какая планета самая большая в Солнечной системе?", setOf("юпитер"), "Самая большая планета — Юпитер.")
    )
    private val trueFalseQuestions = listOf(
        Triple("Земля вращается вокруг Солнца.", true, "Это правда."),
        Triple("У пауков шесть ног.", false, "Это ложь: у пауков восемь ног."),
        Triple("Вода при нормальном атмосферном давлении кипит примерно при 100 °C.", true, "Это правда.")
    )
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
            Mode.QUIZ -> "Викторина начинается! ${quizQuestions[0].first}"
            Mode.TRUE_FALSE -> "Правда или ложь: ${trueFalseQuestions[0].first}"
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
            Mode.QUIZ -> {
                val question = quizQuestions[questionIndex]
                if (normalize(text) in question.second) {
                    score++
                    questionIndex++
                    if (questionIndex >= quizQuestions.size) {
                        mode = null
                        Reply("Викторина завершена! Результат: $score из ${quizQuestions.size} очков.", true, score)
                    } else Reply("Правильно! +1 очко. Следующий вопрос: ${quizQuestions[questionIndex].first}", score = score)
                } else Reply("Пока неверно. Подсказка: ${question.third}")
            }
            Mode.TRUE_FALSE -> {
                val answer = when (normalize(text)) {
                    "правда", "верно", "да", "истина" -> true
                    "ложь", "неправда", "нет" -> false
                    else -> null
                }
                if (answer == null) Reply("Ответь одним словом: «правда» или «ложь».")
                else {
                    val question = trueFalseQuestions[questionIndex]
                    val correct = answer == question.second
                    if (correct) score++
                    questionIndex++
                    if (questionIndex >= trueFalseQuestions.size) {
                        mode = null
                        Reply("Игра завершена! Правильных ответов: $score из ${trueFalseQuestions.size}.", true, score)
                    } else {
                        val feedback = if (correct) "Верно! +1 очко." else "Неверно. ${question.third}"
                        Reply("$feedback Следующее утверждение: ${trueFalseQuestions[questionIndex].first}", score = score)
                    }
                }
            }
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
