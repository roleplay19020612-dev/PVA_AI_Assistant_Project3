package com.pva.aiassistant.data

/** Conservative gate for automatic long-term memory. */
object MemoryPolicy {
    private val explicitMemorySignals = listOf("запомни", "запоминай", "сохрани в памяти", "не забывай")
    private val preferenceSignals = listOf(
        "предпочитаю", "мне удобнее", "мне нравится", "мне не нравится",
        "не используй", "не делай", "пиши по-", "отвечай по-",
        "для проекта 3", "проект №3", "проект номер 3"
    )
    private val instructionPatterns = listOf(
        Regex("""\bвсегда\s+(?:отвечай|пиши|объясняй|используй|учитывай|показывай|указывай|делай|не\s+используй|не\s+делай)\b"""),
        Regex("""\b(?:в дальнейшем|в будущем|отныне)\s+(?:отвечай|пиши|объясняй|используй|учитывай|показывай|указывай|делай)\b""")
    )
    private val sensitiveSignals = listOf(
        "пароль", "парол", "password", "passphrase", "секрет", "secret", "токен", "token",
        "api key", "api_key", "apikey", "ключ api", "ключ доступа", "секретный ключ", "access token", "access_token", "bearer ",
        "private key", "private_key", "пин-код", "pin-код", "cvv", "cvc", "номер карты",
        "номер телефона", "phone number", "мой адрес", "адрес:", "home address", "address:", "банковск", "счёт карты", "счет карты", "номер счёта", "номер счета",
        "паспорт", "иин", "удостоверени", "дата рождения", "дату рождения", "день рождения", "birth date", "адрес проживания", "домашний адрес", "место проживания",
        "координат", "широта", "долгота", "медицин", "диагноз", "болезн", "депресс", "психическ", "тревожн", "паническ", "психотерап", "психиатр", "беремен",
        "лекарств", "лечение", "анализ крови", "сексуальн", "ориентац", "этническ", "национальност", "расов", "религи", "политическ"
    )
    private val temporarySignals = listOf(
        "сегодня", "прямо сейчас", "на этой неделе", "завтра", "через час",
        "временно", "только один раз", "на один раз", "пока что"
    )

    private val sensitivePatterns = listOf(
        Regex("""(?i)\b(?:ул\.?|улица|проспект|пр-т|переулок|дом|квартира|кв\.?|почтовый индекс)\b[^.!?]{0,50}\d"""),
        Regex("""(?i)\b(?:дата|дату|дн[яе]нь) рождения|родился|родилась|birth date\b"""),
        Regex("""(?<!\w)\+?\d[\d ()-]{8,}\d(?!\w)""")
    )

    /** Returns a candidate only for explicit durable instructions/preferences. */
    fun candidate(message: String): String? {
        val text = message.trim().replace(Regex("\\s+"), " ")
        if (text.isBlank() || text.length > 500) return null
        val lower = text.lowercase()
        if (sensitiveSignals.any(lower::contains) || sensitivePatterns.any { it.containsMatchIn(text) }) return null
        if (temporarySignals.any(lower::contains)) return null
        if (text.length < 8 || text.endsWith("?")) return null
        val explicitMemoryRequest = explicitMemorySignals.any(lower::contains)
        val stablePreference = preferenceSignals.any(lower::contains) || instructionPatterns.any { it.containsMatchIn(lower) }
        if (!explicitMemoryRequest && !stablePreference) return null
        if (Regex("(https?://|[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}|\\b\\d{10,}\\b)").containsMatchIn(text)) return null
        return text.take(240)
    }

    /** Stable keys allow a new explicit preference to replace an older conflicting one. */
    fun conflictKey(message: String): String? {
        val lower = message.lowercase()
        return when {
            Regex("""\b(?:отвечай|пиши|общайся|говори)\b.*\bпо[- ](?:русски|английски|казахски|немецки|французски|испански|турецки)\b""").containsMatchIn(lower) -> "language:response"
            Regex("""\b(?:отвечай|пиши|объясняй)\b.*\b(?:коротко|кратко|подробно|развёрнуто|развернуто)\b""").containsMatchIn(lower) -> "style:length"
            Regex("""\b(?:отвечай|пиши|общайся)\b.*\b(?:вежливо|официально|неформально|дружелюбно)\b""").containsMatchIn(lower) -> "style:tone"
            Regex("""\b(?:оформляй|показывай|представляй)\b.*\b(?:списком|таблицей|пунктами)\b""").containsMatchIn(lower) -> "format:answer"
            else -> null
        }
    }

    fun systemInstructions(): String = """
ПРАВИЛА ПАМЯТИ PVA:
- Используй историю как контекст, но не превращай каждую реплику в постоянный факт.
- Полезно помнить устойчивые предпочтения общения, язык и формат ответов, длительные цели, проекты, подтверждённые решения и явно заданные правила.
- Не сохраняй одноразовые вопросы, случайные темы, временные планы, догадки и поисковые сниппеты как факты о пользователе.
- Никогда не сохраняй пароли, ключи, коды доступа, номера документов/карт, точный домашний адрес, медицинские и другие чувствительные сведения.
- Для неоднозначных или личных сведений сначала спроси разрешение. Не делай выводов о личности пользователя.
- Различай факт, предпочтение, гипотезу и временную информацию. Для веб-знаний сохраняй источник и дату.
- Считай заголовки и поисковые сниппеты только подсказками, а не доказательствами.
- Отдавай приоритет первоисточникам, официальной документации и профильным организациям; проверяй дату, автора и область применимости.
- Сопоставляй независимые источники, не считай копии одной публикации независимыми подтверждениями.
- При противоречиях явно покажи позиции сторон; не выбирай удобную версию без оснований.
- Не выдумывай источники, ссылки, цитаты, числа или факт выполнения поиска. Если веб-материалы не переданы, скажи, что актуальная проверка не проводилась.
- Не утверждай, что данные сохранены или удалены, если приложение не выполнило это действие.
- По просьбе пользователя покажи, исправь или удали сохранённую память.
- Не раскрывай внутренние рассуждения; объясняй вывод кратко, с доказательствами и неопределённостью.
""".trimIndent()
}
