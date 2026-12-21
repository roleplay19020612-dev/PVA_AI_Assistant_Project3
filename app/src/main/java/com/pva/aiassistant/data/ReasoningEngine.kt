package com.pva.aiassistant.data

/** Explainable dialogue orchestration. This is a scaffold, not neural chain-of-thought or an LLM. */
object ReasoningEngine {
    data class Plan(val intent: String, val subquestions: List<String>, val needsWeb: Boolean, val needsKnowledge: Boolean)
    data class Assessment(val answer: String, val confidence: String, val method: String)

    fun plan(question: String): Plan {
        val q = question.trim()
        val lower = q.lowercase()
        val webSignals = listOf("сейчас", "сегодня", "последн", "нов", "цена", "стоим", "курс", "погода", "когда", "где купить", "найди", "поищи", "в интернете", "актуальн", "2026", "2025", "ссылк", "источник", "проверь", "правда ли")
        val needsWeb = webSignals.any(lower::contains) || lower.startsWith("кто такой") || lower.startsWith("что произошло") || lower.startsWith("что нового")
        val parts = q.split(Regex("\\s+(?:и|а также|плюс)\\s+|[?!.;]+\\s*")).map { it.trim() }.filter { it.length > 7 }.take(5)
        return Plan(
            intent = when {
                needsWeb -> "Поиск и проверка актуальной информации"
                lower.contains("почему") -> "Объяснение причин"
                lower.contains("сравни") -> "Сравнение вариантов"
                lower.contains("как") -> "Пошаговое объяснение"
                lower.startsWith("а ") || lower.startsWith("и ") || lower.contains("это") -> "Продолжение диалога"
                else -> "Ответ на вопрос"
            },
            subquestions = if (parts.size > 1) parts else listOf(q),
            needsWeb = needsWeb,
            needsKnowledge = true
        )
    }

    /** Uses recent turns to resolve short follow-ups; never treats history as verified factual evidence. */
    fun contextualize(question: String, history: List<ChatStore.Message>): String {
        val q = question.trim()
        val shortFollowUp = q.length < 90 && (q.startsWith("а ", true) || q.startsWith("и ", true) ||
            q.startsWith("почему", true) || q.startsWith("как", true) || q.startsWith("что насчёт", true) ||
            q.startsWith("а если", true) || q.startsWith("это", true) || q.startsWith("расскажи подробнее", true))
        if (!shortFollowUp) return q
        val prior = history.takeLast(8).joinToString("\n") { "${it.role}: ${it.body.take(900)}" }
        return "Контекст предыдущего разговора:\n$prior\n\nНовый вопрос пользователя: $q"
    }

    fun assess(question: String, local: List<KnowledgeStore.Entry>, web: WebResearcher.Result? = null): Assessment {
        val terms = tokens(question)
        val matches = local.map { e ->
            val text = e.title + " " + e.content
            val searchable = tokens(text)
            val score = terms.fold(0) { total, term -> total + if (searchable.contains(term)) 1 else 0 }
            e to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(4)
        val localText = matches.joinToString("\n\n") { "${it.first.title}: ${it.first.content.take(900)} (источник: ${it.first.source})" }
        val pages = web?.items.orEmpty().filter { it.pageText.length >= 180 }
        val answer = buildString {
            if (pages.isNotEmpty()) {
                append("Я нашёл и прочитал страницы. Извлечённые сведения:\n")
                pages.forEachIndexed { i, item ->
                    append("\n${i + 1}. ${item.title}\n${item.snippet}\nИсточник: ${item.url}\n")
                }
                append("\nПроверка: ${web?.verification}\n")
                append("Совет: для важных решений откройте первоисточник, проверьте дату публикации, автора и подтверждающие документы.")
            } else if (web != null && web.items.isNotEmpty()) {
                append("Поиск нашёл заголовки, но прочитать содержимое страниц не удалось. Нельзя считать это проверенным ответом.\n")
                web.items.forEach { append("• ${it.title}\n${it.url}\n") }
            } else if (matches.isNotEmpty()) {
                append("Нашёл связанные сведения в локальной базе знаний:\n\n$localText")
                append("\n\nЭто найденное совпадение, а не независимая проверка фактов.")
            } else {
                append("Пока недостаточно данных для надёжного ответа. В локальной базе подходящих сведений нет")
                if (web != null) append(", а прочитанных веб-страниц недостаточно.") else append(".")
                append(" Не буду выдавать догадку за факт. Попробуйте уточнить вопрос или включить поиск для актуальных сведений.")
            }
            if (matches.isNotEmpty() && pages.isNotEmpty()) {
                append("\n\nСопоставление с локальной базой:\n$localText")
            }
        }
        val confidence = when {
            pages.size >= 3 && web!!.independentDomains >= 3 -> "Ограниченная/средняя: прочитаны 3+ домена; согласованность утверждений требует отдельной проверки"
            pages.size >= 2 -> "Ограниченная: прочитаны две страницы; независимость источников не установлена"
            pages.size == 1 -> "Низкая: прочитана одна страница"
            matches.isNotEmpty() -> "Ограниченная: найдено совпадение в локальной базе"
            else -> "Недостаточно данных"
        }
        return Assessment(answer, confidence, "Контекст диалога → разбор намерения → поиск по базе знаний → чтение доступных страниц → оценка ограничений источников")
    }

    private fun tokens(text: String): Set<String> = text.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 3 && it !in STOP_WORDS }
        .toSet()

    private val STOP_WORDS = setOf("это", "как", "что", "где", "когда", "или", "для", "при", "про", "the", "and", "for", "with", "from")
}
