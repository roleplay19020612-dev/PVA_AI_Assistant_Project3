package com.pva.aiassistant.files

import java.io.File
import java.io.RandomAccessFile

/** Reads ZIP central-directory metadata only. It does not extract files or bypass encryption. */
object ZipArchiveInspector {
    enum class Status { SAFE_CANDIDATE, PASSWORD_REQUIRED, REJECTED, INVALID }
    data class Entry(val name: String, val compressedBytes: Long, val expandedBytes: Long, val encrypted: Boolean, val suspiciousPath: Boolean, val symbolicLink: Boolean)
    data class Report(val status: Status, val entries: List<Entry>, val expandedBytes: Long, val warnings: List<String>)

    private const val EOCD = 0x06054b50L
    private const val CENTRAL = 0x02014b50L
    private const val MAX_ENTRIES = 2_000
    private const val MAX_CENTRAL_BYTES = 8L * 1024L * 1024L
    private const val MAX_EXPANDED_BYTES = 256L * 1024L * 1024L
    private const val MAX_RATIO = 200L

    fun inspect(file: File): Report {
        if (!file.isFile || !file.canRead() || file.length() < 22) return invalid("Файл не является доступным ZIP-архивом")
        return try {
            RandomAccessFile(file, "r").use { raf ->
                val tailSize = minOf(file.length(), 65_557L).toInt()
                val tail = ByteArray(tailSize)
                raf.seek(file.length() - tailSize)
                raf.readFully(tail)
                val eocdIndex = findEocd(tail)
                require(eocdIndex >= 0) { "Не найден конец центрального каталога ZIP" }
                val disk = u16(tail, eocdIndex + 4)
                val centralDisk = u16(tail, eocdIndex + 6)
                val diskEntries = u16(tail, eocdIndex + 8)
                val count = u16(tail, eocdIndex + 10)
                val centralSize = u32(tail, eocdIndex + 12)
                val centralOffset = u32(tail, eocdIndex + 16)
                require(disk == 0 && centralDisk == 0 && diskEntries == count) { "Многотомные ZIP не поддерживаются" }
                require(count != 0xffff && centralSize != 0xffffffffL && centralOffset != 0xffffffffL) { "ZIP64 пока не поддерживается" }
                require(count in 1..MAX_ENTRIES) { "Недопустимое число элементов архива" }
                require(centralSize <= MAX_CENTRAL_BYTES && centralOffset + centralSize <= file.length()) { "Повреждённый центральный каталог" }
                raf.seek(centralOffset)
                val entries = mutableListOf<Entry>()
                var expandedTotal = 0L
                repeat(count) {
                    val header = ByteArray(46)
                    raf.readFully(header)
                    require(u32(header, 0) == CENTRAL) { "Повреждённая запись центрального каталога" }
                    val flags = u16(header, 8)
                    val compressed = u32(header, 20)
                    val expanded = u32(header, 24)
                    val nameLength = u16(header, 28)
                    val extraLength = u16(header, 30)
                    val commentLength = u16(header, 32)
                    val externalAttrs = u32(header, 38)
                    require(nameLength in 1..4096 && extraLength <= 8192 && commentLength <= 8192) { "Недопустимая длина ZIP-записи" }
                    val nameBytes = ByteArray(nameLength)
                    raf.readFully(nameBytes)
                    val name = String(nameBytes, Charsets.UTF_8).replace('\\', '/')
                    raf.seek(raf.filePointer + extraLength + commentLength)
                    val unixMode = (externalAttrs ushr 16).toInt()
                    val symlink = (unixMode and 0xF000) == 0xA000
                    val traversal = name.startsWith('/') || name.split('/').any { it == ".." } || name.contains(':')
                    entries += Entry(name, compressed, expanded, (flags and 1) != 0, traversal, symlink)
                    expandedTotal += expanded
                    require(expandedTotal <= MAX_EXPANDED_BYTES) { "Архив превышает лимит распакованного объёма 256 МиБ" }
                    require(expanded == 0L || (compressed > 0 && expanded / compressed.coerceAtLeast(1) <= MAX_RATIO)) { "Подозрительный коэффициент сжатия" }
                }
                val warnings = buildList {
                    if (entries.any { it.encrypted }) add("В архиве есть зашифрованные записи; нужен известный вам пароль.")
                    if (entries.any { it.suspiciousPath }) add("Обнаружены небезопасные пути внутри архива.")
                    if (entries.any { it.symbolicLink }) add("Обнаружены символические ссылки внутри архива.")
                }
                val status = when {
                    entries.any { it.suspiciousPath || it.symbolicLink } -> Status.REJECTED
                    entries.any { it.encrypted } -> Status.PASSWORD_REQUIRED
                    else -> Status.SAFE_CANDIDATE
                }
                Report(status, entries, expandedTotal, warnings)
            }
        } catch (e: Exception) { invalid(e.message ?: "Не удалось проверить ZIP") }
    }

    private fun invalid(message: String) = Report(Status.INVALID, emptyList(), 0, listOf(message))
    private fun findEocd(bytes: ByteArray): Int {
        for (i in bytes.size - 22 downTo 0) if (u32(bytes, i) == EOCD) {
            val commentLength = u16(bytes, i + 20)
            if (i + 22 + commentLength == bytes.size) return i
        }
        return -1
    }
    private fun u16(b: ByteArray, i: Int): Int = (b[i].toInt() and 0xff) or ((b[i + 1].toInt() and 0xff) shl 8)
    private fun u32(b: ByteArray, i: Int): Long = (u16(b, i).toLong() or (u16(b, i + 2).toLong() shl 16))
}
