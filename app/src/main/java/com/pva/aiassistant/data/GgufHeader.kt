package com.pva.aiassistant.data

/** Minimal GGUF header validation; does not parse tensors or prove model compatibility. */
object GgufHeader {
    fun readVersion(header: ByteArray): Int {
        require(header.size >= 8) { "Заголовок GGUF должен содержать не менее 8 байт" }
        require(header[0] == 'G'.code.toByte() && header[1] == 'G'.code.toByte() &&
            header[2] == 'U'.code.toByte() && header[3] == 'F'.code.toByte()) {
            "Неверная сигнатура: файл не является GGUF"
        }
        val version = (header[4].toInt() and 0xff) or ((header[5].toInt() and 0xff) shl 8) or
            ((header[6].toInt() and 0xff) shl 16) or ((header[7].toInt() and 0xff) shl 24)
        require(version in 2..3) { "Версия GGUF $version не поддерживается этим валидатором" }
        return version
    }
}
