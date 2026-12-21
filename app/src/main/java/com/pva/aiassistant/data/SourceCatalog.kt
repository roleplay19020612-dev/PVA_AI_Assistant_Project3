package com.pva.aiassistant.data

/** Curated discovery directory. A trusted publisher is not a guarantee that every claim is correct. */
object SourceCatalog {
    data class Source(
        val id: String,
        val name: String,
        val domain: String,
        val url: String,
        val category: String,
        val trust: String,
        val useFor: String,
        val note: String
    )

    val all: List<Source> = listOf(
        Source("gov_kz", "Открытые данные Казахстана", "data.egov.kz", "https://data.egov.kz/", "Государственные данные", "Официальный источник", "Статистика и открытые наборы данных Казахстана", "Проверять владельца набора, дату обновления и методику."),
        Source("adilet", "Әділет — правовая информация РК", "adilet.zan.kz", "https://adilet.zan.kz/rus", "Законодательство", "Официальный источник", "Нормативные правовые акты Казахстана", "Проверять редакцию и дату вступления документа в силу."),
        Source("egov_kz", "Портал электронного правительства РК", "egov.kz", "https://egov.kz/", "Государственные услуги", "Официальный источник", "Государственные услуги и официальные инструкции", "Сверять дату и применимость инструкции."),
        Source("who", "Всемирная организация здравоохранения", "who.int", "https://www.who.int/", "Здоровье", "Международная организация", "Общие сведения о здоровье и общественном здравоохранении", "Информационный источник, не замена консультации специалиста."),
        Source("pubmed", "PubMed", "pubmed.ncbi.nlm.nih.gov", "https://pubmed.ncbi.nlm.nih.gov/", "Научные публикации", "Научная база / индекс", "Биомедицинские статьи и обзоры", "Оценивать дизайн исследования, ограничения и дату; наличие статьи не означает доказанность вывода."),
        Source("crossref", "Crossref", "crossref.org", "https://www.crossref.org/", "Научные метаданные", "Реестр метаданных", "DOI, авторы, журналы, даты и библиографические сведения", "Crossref описывает публикации, но сам по себе не подтверждает их научные выводы."),
        Source("openalex", "OpenAlex", "openalex.org", "https://openalex.org/", "Научные публикации", "Открытый научный каталог", "Поиск научных работ, авторов, учреждений и тем", "Агрегатор научных метаданных; проверять оригинальную публикацию."),
        Source("nasa", "NASA", "nasa.gov", "https://www.nasa.gov/", "Космос и наука", "Официальное научное агентство", "Космические миссии, астрономия и исследования", "Отделять научные данные от новостных и популяризационных материалов."),
        Source("nist", "NIST", "nist.gov", "https://www.nist.gov/", "Технологии и стандарты", "Официальный институт стандартов", "Измерения, кибербезопасность, стандарты и технологии", "Проверять номер и актуальную редакцию стандарта."),
        Source("worldbank", "World Bank Data", "data.worldbank.org", "https://data.worldbank.org/", "Экономика и статистика", "Международная организация", "Международные социально-экономические показатели", "Проверять год, единицы измерения и методологию."),
        Source("wikidata", "Wikidata", "wikidata.org", "https://www.wikidata.org/", "Общие знания", "Открытая база знаний", "Структурированные факты и связи между сущностями", "Редактируемая база; важные факты подтверждать первоисточниками."),
        Source("britannica", "Encyclopaedia Britannica", "britannica.com", "https://www.britannica.com/", "Справочные знания", "Редакционная энциклопедия", "Общие справочные сведения и исторический контекст", "Важные и современные сведения сверять с первичными источниками."),
        Source("android_dev", "Android Developers", "developer.android.com", "https://developer.android.com/", "Android-разработка", "Официальная документация Google", "Android SDK, архитектура приложений, Jetpack Compose, разрешения и API", "Проверять версию API и совместимость с minSdk/targetSdk."),
        Source("kotlin_docs", "Kotlin Documentation", "kotlinlang.org", "https://kotlinlang.org/docs/home.html", "Язык Kotlin", "Официальная документация JetBrains", "Синтаксис Kotlin, корутины, стандартная библиотека и примеры", "Сверять версию Kotlin и используемых библиотек."),
        Source("python_docs", "Python Documentation", "docs.python.org", "https://docs.python.org/3/", "Язык Python", "Официальная документация Python", "Синтаксис, стандартная библиотека, модули и обработка ошибок", "Учитывать версию Python; tutorial предполагает базовое знакомство с программированием."),
        Source("mdn", "MDN Web Docs", "developer.mozilla.org", "https://developer.mozilla.org/", "Веб-разработка", "Документация Mozilla", "HTML, CSS, JavaScript, Web API и веб-безопасность", "Проверять поддержку API браузерами и дату обновления."),
        Source("java_docs", "Java Documentation", "docs.oracle.com", "https://docs.oracle.com/en/java/", "Язык Java", "Официальная документация Oracle", "Java language, стандартные API и инструменты разработки", "Проверять версию JDK и лицензионные условия компонентов."),
        Source("git_docs", "Git Documentation", "git-scm.com", "https://git-scm.com/doc", "Контроль версий", "Официальная документация Git", "Команды Git, ветки, слияния и управление историей проекта", "Перед изменением истории или удалением веток проверять рабочую копию и резервную копию."),
        Source("gradle_docs", "Gradle User Manual", "docs.gradle.org", "https://docs.gradle.org/current/userguide/userguide.html", "Сборка проектов", "Официальная документация Gradle", "Gradle Wrapper, плагины, зависимости, задачи и сборка APK", "Версии Gradle и Android Gradle Plugin должны быть совместимы."),
        Source("termux_docs", "Termux Wiki", "github.com/termux/termux-wiki", "https://github.com/termux/termux-wiki/wiki", "Android и командная строка", "Документация проекта Termux", "Настройка Termux, пакеты и особенности Android-окружения", "Использовать только понятные команды; не выполнять неизвестные скрипты с правами доступа."),
        Source("bash_manual", "GNU Bash Manual", "gnu.org", "https://www.gnu.org/software/bash/manual/", "Командная строка", "Официальное руководство GNU", "Команды оболочки Bash, переменные, пайпы и сценарии", "Команды сначала объяснять и проверять; опасные операции требуют подтверждения."),
        Source("sqlite_docs", "SQLite Documentation", "sqlite.org", "https://www.sqlite.org/docs.html", "Базы данных", "Официальная документация SQLite", "SQL, схемы, транзакции, индексы и резервное копирование", "Перед миграциями и изменением данных создавать резервную копию."),
        Source("owasp", "OWASP Developer Guide", "owasp.org", "https://owasp.org/www-project-developer-guide/", "Безопасность ПО", "Открытое руководство OWASP", "Безопасная разработка, проверка входных данных и защита приложений", "Руководство дополняет, но не заменяет анализ угроз и тестирование."),
        Source("cppreference", "cppreference", "en.cppreference.com", "https://en.cppreference.com/w/", "C и C++", "Справочник сообщества", "Справка по языкам C/C++ и стандартной библиотеке", "Сверять описание с используемым стандартом и компилятором.")
    )

    val defaultSearchDomains = listOf(
        "gov.kz", "data.egov.kz", "adilet.zan.kz", "who.int", "pubmed.ncbi.nlm.nih.gov",
        "nasa.gov", "nist.gov", "data.worldbank.org", "openalex.org", "britannica.com", "wikidata.org"
    )

    fun trustLabel(host: String): String? {
        val normalized = host.lowercase().removePrefix("www.")
        return all.firstOrNull { normalized == it.domain || normalized.endsWith(".${it.domain}") }?.trust
    }

    fun trustedDomainsFor(query: String): List<String> {
        val q = query.lowercase()
        val selected = when {
            listOf("android", "андроид", "приложен", "apk", "jetpack", "compose").any(q::contains) -> listOf("developer.android.com", "kotlinlang.org", "docs.gradle.org")
            listOf("kotlin", "котлин", "корутин").any(q::contains) -> listOf("kotlinlang.org", "developer.android.com")
            listOf("python", "питон").any(q::contains) -> listOf("docs.python.org")
            listOf("javascript", "typescript", "html", "css", "веб-разработ", "веб разработ").any(q::contains) -> listOf("developer.mozilla.org")
            listOf("java", "jdk", "jvm").any(q::contains) -> listOf("docs.oracle.com", "kotlinlang.org")
            listOf("git", "github", "ветк", "коммит").any(q::contains) -> listOf("git-scm.com", "docs.gradle.org")
            listOf("gradle", "сборк", "компиляц", "зависимост").any(q::contains) -> listOf("docs.gradle.org", "developer.android.com")
            listOf("termux", "bash", "linux", "командн", "терминал", "shell").any(q::contains) -> listOf("github.com/termux/termux-wiki", "gnu.org")
            listOf("sql", "sqlite", "баз данных", "база данных").any(q::contains) -> listOf("sqlite.org")
            listOf("безопасност", "уязвимост", "owasp").any(q::contains) -> listOf("owasp.org", "developer.android.com")
            listOf("c++", "cpp", "си плюс", "c language").any(q::contains) -> listOf("en.cppreference.com")
            listOf("казахстан", "казахстана", "закон", "право", "налог", "госуслуг", "статистик").any(q::contains) -> listOf("gov.kz", "data.egov.kz", "adilet.zan.kz")
            listOf("здоров", "медицин", "болез", "организм", "вакцин").any(q::contains) -> listOf("who.int", "pubmed.ncbi.nlm.nih.gov")
            listOf("космос", "планет", "астероид", "nasa", "звезд").any(q::contains) -> listOf("nasa.gov")
            listOf("стандарт", "кибербезопас", "шифрован", "технолог", "измерен").any(q::contains) -> listOf("nist.gov")
            listOf("эконом", "ввп", "инфляц", "населени", "статистик").any(q::contains) -> listOf("data.worldbank.org", "data.egov.kz")
            listOf("исследован", "научн", "статья", "учен", "публикац").any(q::contains) -> listOf("pubmed.ncbi.nlm.nih.gov", "openalex.org", "crossref.org")
            else -> listOf("britannica.com", "wikidata.org", "openalex.org", "nasa.gov", "nist.gov")
        }
        return selected.distinct().take(5)
    }
}
