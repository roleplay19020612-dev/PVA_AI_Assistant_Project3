package com.pva.aiassistant.files

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Bounded, read-only OOXML text extractor for DOCX, XLSX and PPTX. It never executes macros. */
object OfficeDocumentReader {
    data class Result(val text: String, val format: FileTypeDetector.Kind, val warnings: List<String> = emptyList())

    private const val MAX_ARCHIVE_BYTES = 32L * 1024L * 1024L
    private const val MAX_ENTRY_BYTES = 8 * 1024 * 1024
    private const val MAX_ENTRIES = 2_000
    private const val MAX_OUTPUT_CHARS = 1_000_000

    fun read(file: File): Result {
        require(file.isFile && file.canRead()) { "Файл недоступен" }
        require(file.length() in 1..MAX_ARCHIVE_BYTES) { "Office-файл пустой или превышает лимит 32 МиБ" }
        val kind = FileTypeDetector.detect(file.name, file.inputStream().use { input -> readPrefix(input, 16) }).kind
        require(kind in setOf(FileTypeDetector.Kind.DOCX, FileTypeDetector.Kind.XLSX, FileTypeDetector.Kind.PPTX)) {
            "Поддерживаются только DOCX, XLSX и PPTX"
        }
        val entries = readZipEntries(file)
        val text = when (kind) {
            FileTypeDetector.Kind.DOCX -> extractDocx(entries)
            FileTypeDetector.Kind.XLSX -> extractXlsx(entries)
            FileTypeDetector.Kind.PPTX -> extractPptx(entries)
            else -> error("Неподдерживаемый формат")
        }.take(MAX_OUTPUT_CHARS)
        require(text.isNotBlank()) { "В документе не найден извлекаемый текст" }
        return Result(text, kind, listOf("Извлечён текстовый слой; изображения, диаграммы и макросы не обрабатываются."))
    }

    /** Reads at most [limit] bytes without relying on API-33-only InputStream.readNBytes. */
    private fun readPrefix(input: java.io.InputStream, limit: Int): ByteArray {
        val prefix = ByteArray(limit)
        var offset = 0
        while (offset < limit) {
            val count = input.read(prefix, offset, limit - offset)
            if (count < 0) break
            if (count == 0) continue
            offset += count
        }
        return if (offset == limit) prefix else prefix.copyOf(offset)
    }

    private fun readZipEntries(file: File): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            var count = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "Слишком много элементов в Office-архиве" }
                val name = entry.name.replace('\\', '/')
                require(!name.startsWith('/') && name.split('/').none { it == ".." }) { "В архиве обнаружен небезопасный путь" }
                val keep = !entry.isDirectory && isRelevant(name)
                val out = if (keep) java.io.ByteArrayOutputStream() else null
                val buffer = ByteArray(8192)
                var entryBytes = 0
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    entryBytes += n
                    total += n
                    require(entryBytes <= MAX_ENTRY_BYTES && total <= MAX_ARCHIVE_BYTES) { "Распакованный Office-документ превышает безопасный лимит" }
                    out?.write(buffer, 0, n)
                }
                if (keep) result[name] = out!!.toByteArray()
                zip.closeEntry()
            }
        }
        require(result.isNotEmpty()) { "В архиве не найдены поддерживаемые XML-части Office" }
        return result
    }

    private fun isRelevant(name: String): Boolean = when {
        name == "word/document.xml" -> true
        name == "xl/sharedStrings.xml" -> true
        name.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml")) -> true
        name.matches(Regex("ppt/slides/slide[0-9]+\\.xml")) -> true
        else -> false
    }

    private fun parse(bytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            setXIncludeAware(false)
            isExpandEntityReferences = false
            setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "")
            setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "")
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun elements(node: Node, localName: String): List<Element> {
        val found = mutableListOf<Element>()
        val nodes = node.childNodes
        for (i in 0 until nodes.length) {
            val child = nodes.item(i)
            if (child is Element) {
                if (child.localName == localName || child.nodeName.substringAfter(':') == localName) found += child
                found += elements(child, localName)
            }
        }
        return found
    }

    private fun textNodes(node: Node): List<String> = elements(node, "t").map { it.textContent.orEmpty() }

    private fun extractDocx(entries: Map<String, ByteArray>): String {
        val xml = entries["word/document.xml"] ?: error("В DOCX отсутствует основной документ")
        val doc = parse(xml)
        return elements(doc, "p").joinToString("\n") { p -> textNodes(p).joinToString("") }.trim()
    }

    private fun extractXlsx(entries: Map<String, ByteArray>): String {
        val shared = entries["xl/sharedStrings.xml"]?.let { bytes ->
            elements(parse(bytes), "si").map { si -> textNodes(si).joinToString("") }
        }.orEmpty()
        return entries.filterKeys { it.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml")) }
            .toSortedMap().map { (name, bytes) ->
                val rows = elements(parse(bytes), "row").map { row ->
                    elements(row, "c").map { cell ->
                        val value = elements(cell, "v").firstOrNull()?.textContent.orEmpty()
                        if (cell.getAttribute("t") == "s") shared.getOrNull(value.toIntOrNull() ?: -1).orEmpty() else value
                    }.joinToString("\t")
                }
                "[$name]\n" + rows.joinToString("\n")
            }.joinToString("\n\n").trim()
    }

    private fun extractPptx(entries: Map<String, ByteArray>): String = entries
        .filterKeys { it.matches(Regex("ppt/slides/slide[0-9]+\\.xml")) }
        .toSortedMap(compareBy { it.substringAfter("slide").substringBefore('.').toIntOrNull() ?: Int.MAX_VALUE })
        .map { (name, bytes) -> "[$name]\n" + textNodes(parse(bytes)).joinToString(" ") }
        .joinToString("\n\n").trim()
}
