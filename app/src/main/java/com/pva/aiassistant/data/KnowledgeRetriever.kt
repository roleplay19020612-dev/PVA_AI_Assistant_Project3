package com.pva.aiassistant.data

/** Lightweight local retrieval for saved notes and imported-document text. */
object KnowledgeRetriever {
    data class Candidate(val title: String, val content: String, val source: String)
    data class Hit(val item: Candidate, val score: Int)

    private val stopWords = setOf(
        "и", "в", "во", "на", "не", "что", "это", "как", "а", "но", "или", "для", "по", "из",
        "к", "у", "с", "со", "от", "до", "за", "мне", "мой", "моя", "мои", "про", "the", "and",
        "for", "with", "from", "that", "this", "what", "how", "are", "you"
    )

    fun search(query: String, candidates: List<Candidate>, limit: Int = 5): List<Hit> {
        if (query.isBlank() || limit <= 0) return emptyList()
        val terms = tokens(query).filterNot { it in stopWords }.distinct()
        if (terms.isEmpty()) return emptyList()
        val normalizedQuery = normalize(query)
        return candidates.asSequence()
            .filterNot { it.source == "memory:auto" || it.source.startsWith("builtin:") }
            .mapNotNull { item ->
                val title = normalize(item.title)
                val body = normalize(item.content)
                val titleTerms = tokens(title).toSet()
                val bodyTerms = tokens(body).toSet()
                val matched = terms.count { it in titleTerms || it in bodyTerms }
                if (matched == 0) null else {
                    var score = terms.sumOf { term ->
                        (if (term in titleTerms) 4 else 0) + (if (term in bodyTerms) 1 else 0)
                    }
                    if (title.contains(normalizedQuery)) score += 8
                    if (body.contains(normalizedQuery)) score += 3
                    Hit(item, score)
                }
            }
            .filter { it.score >= 2 }
            .sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.item.title })
            .take(limit)
            .toList()
    }

    private fun normalize(value: String): String = value.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private val russianSuffixes = listOf(
        "иями", "ями", "ами", "ого", "ему", "ому", "ыми", "ими", "ее", "ие", "ые",
        "ая", "яя", "ое", "ов", "ев", "ам", "ям", "ах", "ях", "ом", "ем", "ой",
        "ый", "ий", "ую", "юю", "а", "я", "ы", "и", "е", "у", "ю", "ь"
    )

    private fun stem(token: String): String {
        if (token.any { it in 'а'..'я' || it == 'ё' }) {
            val suffix = russianSuffixes.firstOrNull { token.endsWith(it) && token.length > it.length + 3 }
            if (suffix != null) return token.dropLast(suffix.length)
        }
        return token
    }

    private fun tokens(value: String): List<String> =
        Regex("[\\p{L}\\p{N}]{2,}").findAll(value.lowercase()).map { stem(it.value) }.toList()
}
