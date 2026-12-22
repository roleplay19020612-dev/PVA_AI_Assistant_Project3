package com.pva.aiassistant.data

import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.net.URLDecoder

/** Search results are leads. Pages are fetched and summarized locally; this is not proof of truth. */
object WebResearcher {
    data class Item(val title: String, val snippet: String, val url: String, val domain: String, val pageText: String = "", val trustLabel: String? = null)
    data class Result(val items: List<Item>, val independentDomains: Int, val verification: String, val trustedDomains: Int = 0)

    fun search(query: String, trustedDomains: List<String> = SourceCatalog.trustedDomainsFor(query)): Result {
        require(query.isNotBlank())
        val domainFilter = trustedDomains.distinct().take(5).joinToString(" OR ") { "site:$it" }
        val focusedQuery = if (domainFilter.isNotBlank()) "${query.take(180)} ($domainFilter)" else query.take(240)
        val endpoint = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(focusedQuery, "UTF-8")
        val html = get(endpoint, 1_500_000)
        val anchors = Regex("(?is)<a[^>]+class=[\\\"'][^\\\"']*result__a[^\\\"']*[\\\"'][^>]*>.*?</a>").findAll(html).toList()
        val candidates = mutableListOf<Item>()
        for (anchor in anchors) {
            val tag = anchor.value
            val href = Regex("(?is)href=[\\\"']([^\\\"']+)").find(tag)?.groupValues?.get(1) ?: continue
            val title = clean(tag.substringAfter('>').substringBeforeLast("</a>"))
            val resolved = decodeRedirect(href)
            val domain = safeDomain(resolved) ?: continue
            if (title.isNotBlank()) candidates += Item(title, "", resolved, domain, trustLabel = SourceCatalog.trustLabel(domain))
            if (candidates.size >= 8) break
        }
        // Read up to four pages so the answer can use page text rather than search titles alone.
        val fetched = candidates.distinctBy { it.domain }.take(4).map { item ->
            val page = runCatching { get(item.url, 900_000) }.getOrNull()
            if (page == null) item.copy(snippet = "Не удалось прочитать страницу; доступен только заголовок результата.")
            else {
                val title = extractTitle(page).ifBlank { item.title }
                val text = extractText(page).take(7_000)
                item.copy(title = title, snippet = text.take(650).ifBlank { "Текст страницы извлечь не удалось." }, pageText = text, trustLabel = SourceCatalog.trustLabel(item.domain))
            }
        }
        val useful = fetched.filter { it.pageText.length >= 180 }
        val domains = useful.map { it.domain }.distinct().size
        val verification = when {
            domains >= 3 -> "Прочитаны материалы с трёх и более доменов. Совпадения ещё не доказывают истинность; проверяйте первоисточники и даты."
            domains == 2 -> "Прочитаны материалы с двух доменов. Независимость и точность утверждений не гарантированы."
            domains == 1 -> "Прочитана одна страница. Независимой перекрёстной проверки нет."
            else -> "Не удалось прочитать достаточное число страниц; выводы по выдаче делать нельзя."
        }
        val trustedCount = useful.filter { it.trustLabel != null }.map { it.domain }.distinct().size
        val finalVerification = if (trustedCount > 0) "$verification Среди прочитанных страниц с каталогом совпали: $trustedCount." else "$verification В каталоге проверенных издателей совпадений нет."
        return Result(fetched, domains, finalVerification, trustedCount)
    }

    private fun get(address: String, limit: Int, redirectsLeft: Int = 3): String {
        require(safeDomain(address) != null) { "Разрешены только публичные HTTPS-страницы" }
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 12_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; PVAResearch/0.9)")
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
        try {
            val code = connection.responseCode
            if (code in 300..399) {
                require(redirectsLeft > 0) { "Слишком много перенаправлений" }
                val location = connection.getHeaderField("Location") ?: throw IllegalStateException("Пустой redirect")
                val next = URL(URL(address), location).toString()
                require(safeDomain(next) != null) { "Переход на небезопасный адрес заблокирован" }
                return get(next, limit, redirectsLeft - 1)
            }
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val type = connection.contentType.orEmpty().lowercase()
            if (!type.contains("text/html") && !type.contains("xhtml")) throw IllegalStateException("Страница не HTML")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val out = StringBuilder(); val buffer = CharArray(8192)
                while (true) { val n = reader.read(buffer); if (n < 0) break; if (out.length + n > limit) break; out.append(buffer, 0, n) }
                out.toString()
            }
        } finally { connection.disconnect() }
    }

    private fun safeDomain(address: String): String? = runCatching {
        val u = URL(address)
        if (u.protocol != "https" || u.userInfo != null || (u.port != -1 && u.port != 443)) return null
        val host = u.host.lowercase().removePrefix("www.").removePrefix("[").removeSuffix("]")
        // Search results and redirects must never target local names, IP literals or nonstandard ports.
        if (host.isBlank() || !host.contains('.') || host.contains(':') ||
            host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") ||
            host.endsWith(".internal") || host.endsWith(".home.arpa") ||
            host.endsWith(".test") || host.endsWith(".invalid") ||
            host.matches(Regex("(?:\\d{1,3}\\.){3}\\d{1,3}")) ||
            host.all { it.isDigit() || it == '.' }) return null
        val resolved = InetAddress.getAllByName(host)
        if (resolved.isEmpty() || resolved.any { !isPublicAddress(it) }) return null
        host
    }.getOrNull()

    private fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress ||
            address.isMulticastAddress) return false
        val bytes = address.address.map { it.toInt() and 0xff }
        if (bytes.size == 4) {
            val a = bytes[0]; val b = bytes[1]
            if (a == 0 || a == 10 || a == 127 || a >= 224) return false
            if (a == 169 && b == 254) return false
            if (a == 172 && b in 16..31) return false
            if (a == 192 && b == 168) return false
            if (a == 100 && b in 64..127) return false
            if (a == 198 && b in 18..19) return false
        } else if (bytes.size == 16) {
            if ((bytes[0] and 0xfe) == 0xfc) return false // IPv6 unique-local range
            if (bytes[0] == 0xfe && (bytes[1] and 0xc0) == 0x80) return false // IPv6 link-local
        }
        return true
    }

    private fun decodeRedirect(href: String): String {
        val raw = if (href.startsWith("//")) "https:$href" else href
        return runCatching {
            val u = URL(raw)
            if (u.host.endsWith("duckduckgo.com") && u.path == "/l/") {
                val param = u.query.orEmpty().split('&').firstOrNull { it.startsWith("uddg=") }?.substringAfter('=')
                if (param != null) URLDecoder.decode(param, "UTF-8") else raw
            } else raw
        }.getOrDefault(raw)
    }

    private fun extractTitle(html: String): String = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)?.let(::clean).orEmpty()

    private fun extractText(html: String): String = clean(html
        .replace(Regex("(?is)<(script|style|noscript|svg|nav|footer|header)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?is)<(br|/p|/div|/li|/h[1-6])[^>]*>"), "\n")
        .replace(Regex("(?s)<[^>]+>"), " "))

    private fun clean(value: String): String = value
        .replace("&nbsp;", " ").replace("&#160;", " ").replace("&amp;", "&")
        .replace("&quot;", "\"").replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.let { it.toChar().toString() } ?: " " }
        .replace(Regex("\\s+"), " ").trim()
}
