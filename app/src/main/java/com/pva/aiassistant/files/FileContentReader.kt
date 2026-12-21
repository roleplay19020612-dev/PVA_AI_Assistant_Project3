package com.pva.aiassistant.files

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Bounded reader for formats that can be safely decoded without third-party parsers. */
object FileContentReader {
    data class ReadResult(val text: String, val format: FileTypeDetector.Kind, val truncated: Boolean, val warnings: List<String>)
    private const val MAX_TEXT_BYTES = 4 * 1024 * 1024

    fun readPlainText(file: File): ReadResult {
        require(file.isFile && file.canRead()) { "Файл недоступен" }
        require(file.length() <= MAX_TEXT_BYTES) { "Текстовый файл превышает лимит 4 МиБ" }
        val bytes = file.readBytes()
        require(bytes.none { it == 0.toByte() }) { "Файл похож на бинарный, а не на текстовый" }
        val text = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
        val detection = FileTypeDetector.detect(file.name, bytes.take(16).toByteArray())
        require(detection.kind == FileTypeDetector.Kind.TEXT || detection.kind == FileTypeDetector.Kind.CSV || detection.kind == FileTypeDetector.Kind.RTF) {
            "Для этого формата требуется специализированный парсер"
        }
        return ReadResult(text, detection.kind, false, if (detection.kind == FileTypeDetector.Kind.RTF) listOf("RTF возвращён как исходный текст разметки") else emptyList())
    }

    /** Minimal RFC-4180-style CSV reader with quoted commas, quotes and newlines. */
    fun readCsv(file: File, maxRows: Int = 100_000): List<List<String>> {
        require(file.isFile && file.length() <= MAX_TEXT_BYTES) { "CSV недоступен или слишком большой" }
        require(maxRows in 1..100_000)
        val text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(file.readBytes())).toString()
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' && quoted && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> { row += cell.toString(); cell.setLength(0) }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row += cell.toString(); cell.setLength(0); rows += row.toList(); row.clear()
                    require(rows.size <= maxRows) { "CSV содержит слишком много строк" }
                }
                else -> cell.append(ch)
            }
            i++
        }
        require(!quoted) { "CSV содержит незакрытую кавычку" }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row.toList() }
        require(rows.size <= maxRows) { "CSV содержит слишком много строк" }
        return rows
    }
}
