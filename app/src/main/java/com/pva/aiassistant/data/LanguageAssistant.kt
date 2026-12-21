package com.pva.aiassistant.data

/** Small offline phrasebook and transparent conversation fallback. Not a neural translator/LLM. */
object LanguageAssistant {
    data class Language(val code: String, val name: String)
    val languages = listOf(
        Language("ru", "Русский"), Language("kk", "Қазақша"), Language("en", "English"),
        Language("de", "Deutsch"), Language("fr", "Français"), Language("es", "Español"),
        Language("tr", "Türkçe")
    )

    private val phrases = mapOf(
        "ru" to mapOf("привет" to "hello", "здравствуйте" to "hello", "как дела?" to "how are you?", "спасибо" to "thank you", "пожалуйста" to "please / you're welcome", "да" to "yes", "нет" to "no", "доброе утро" to "good morning", "до свидания" to "goodbye", "меня зовут" to "my name is", "я не понимаю" to "I don't understand", "помогите" to "help me"),
        "kk" to mapOf("сәлем" to "hello", "сәлеметсіз бе" to "hello", "қалың қалай?" to "how are you?", "рахмет" to "thank you", "өтінемін" to "please", "иә" to "yes", "жоқ" to "no", "қайырлы таң" to "good morning", "сау болыңыз" to "goodbye", "көмектесіңіз" to "help me"),
        "en" to mapOf("hello" to "привет", "hi" to "привет", "how are you?" to "как дела?", "thank you" to "спасибо", "please" to "пожалуйста", "yes" to "да", "no" to "нет", "good morning" to "доброе утро", "goodbye" to "до свидания", "help me" to "помогите", "i don't understand" to "я не понимаю"),
        "de" to mapOf("hallo" to "привет", "guten morgen" to "доброе утро", "danke" to "спасибо", "bitte" to "пожалуйста", "ja" to "да", "nein" to "нет", "auf wiedersehen" to "до свидания"),
        "fr" to mapOf("bonjour" to "здравствуйте", "salut" to "привет", "merci" to "спасибо", "s'il vous plaît" to "пожалуйста", "oui" to "да", "non" to "нет", "au revoir" to "до свидания"),
        "es" to mapOf("hola" to "привет", "buenos días" to "доброе утро", "gracias" to "спасибо", "por favor" to "пожалуйста", "sí" to "да", "no" to "нет", "adiós" to "до свидания"),
        "tr" to mapOf("merhaba" to "привет", "günaydın" to "доброе утро", "teşekkür ederim" to "спасибо", "lütfen" to "пожалуйста", "evet" to "да", "hayır" to "нет", "güle güle" to "до свидания")
    )

    fun seedKnowledge(store: KnowledgeStore) {
        if (store.hasSource("builtin:language-pack-v1")) return
        store.save("Языковой пакет: русский", "Базовые фразы: привет — hello; спасибо — thank you; пожалуйста — please / you're welcome; да — yes; нет — no.", "builtin:language-pack-v1")
        store.save("Языковой пакет: казахский", "Базовые фразы: сәлем — hello; рахмет — thank you; иә — yes; жоқ — no; қайырлы таң — good morning.", "builtin:language-pack-v1")
        store.save("Языковой пакет: английский", "Базовые фразы: hello — привет; thank you — спасибо; please — пожалуйста; yes — да; no — нет.", "builtin:language-pack-v1")
        store.save("Языковой пакет: немецкий", "Базовые фразы: hallo — привет; danke — спасибо; bitte — пожалуйста; ja — да; nein — нет.", "builtin:language-pack-v1")
        store.save("Языковой пакет: французский", "Базовые фразы: bonjour — здравствуйте; merci — спасибо; oui — да; non — нет; au revoir — до свидания.", "builtin:language-pack-v1")
        store.save("Языковой пакет: испанский", "Базовые фразы: hola — привет; gracias — спасибо; por favor — пожалуйста; sí — да; adiós — до свидания.", "builtin:language-pack-v1")
        store.save("Языковой пакет: турецкий", "Базовые фразы: merhaba — привет; teşekkür ederim — спасибо; lütfen — пожалуйста; evet — да; hayır — нет.", "builtin:language-pack-v1")
    }

    fun translate(text: String, source: String, target: String): String {
        if (text.isBlank()) return "Введите текст для перевода."
        if (source == target) return text
        val normalized = text.trim().lowercase()
        val sourceMap = phrases[source].orEmpty()
        val targetMap = phrases[target].orEmpty()
        val pivot = when (source) {
            "en" -> normalized
            "ru" -> phrases["en"].orEmpty().entries.firstOrNull { it.value == normalized }?.key
            else -> sourceMap[normalized]
        }
        if (pivot == null) return "В офлайн-словаре пока нет этой фразы. Добавьте проверенный перевод в базу знаний или подключите языковую модель/сетевой переводчик."
        val translated = targetMap.entries.firstOrNull { it.value == pivot }?.key
            ?: if (target == "en") pivot else null
        return translated?.replaceFirstChar { it.uppercase() }
            ?: "Для этой пары языков пока нет готовой фразы в офлайн-словаре."
    }

    fun reply(message: String, knowledge: List<KnowledgeStore.Entry>): String {
        val q = message.trim().lowercase()
        if (q.isBlank()) return "Напишите сообщение — я постараюсь помочь."
        val found = knowledge.asSequence().map { it to score(q, it.title + " " + it.content) }
            .filter { it.second > 0 }.sortedByDescending { it.second }.take(2).toList()
        if (found.isNotEmpty()) return "Нашёл в локальной базе знаний:\n\n" + found.joinToString("\n\n") { "${it.first.title}:\n${it.first.content.take(1200)}" } + "\n\nИсточник: сохранённая запись (${found.first().first.source})."
        return when {
            q.matches(Regex(".*\\b(привет|здравствуй|здравствуйте|добрый день|доброе утро|добрый вечер)\\b.*")) || q.contains("сәлем") || q.contains("hello") || q == "hi" -> "Привет! Я PVA. Могу поддержать простой диалог, помочь с переводом и найти сохранённые сведения в своей базе знаний. Что хочешь узнать?"
            q.contains("спасибо") || q.contains("рахмет") || q.contains("thank you") -> "Пожалуйста! Если понадобится, продолжим."
            q.contains("как дела") || q.contains("қалың қалай") || q.contains("how are you") -> "Спасибо, я работаю. Чем могу помочь?"
            q.contains("кто ты") || q.contains("what are you") -> "Я PVA AI Assistant — локальный помощник. Сейчас у меня работает базовый диалоговый модуль и поиск по сохранённой базе знаний; полноценная языковая модель ещё не подключена."
            q.contains("помоги") || q.contains("помощь") || q.contains("help") -> "Могу отвечать на простые приветствия и вопросы, искать совпадения в локальной базе знаний и переводить знакомые фразы из встроенного офлайн-словаря. Для сложных рассуждений нужна языковая модель."
            else -> "Я сохранил сообщение, но пока не подключена полноценная языковая модель. В базе знаний точного совпадения не нашёл. Попробуй сформулировать вопрос иначе или добавь проверенный материал в раздел «Память и знания»."
        }
    }

    private fun score(query: String, text: String): Int = query.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 }.distinct().count { text.lowercase().contains(it) }
}
