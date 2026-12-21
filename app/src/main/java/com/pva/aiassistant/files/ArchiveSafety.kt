package com.pva.aiassistant.files

/** Archive policy: inspect/extract only user-authorized archives; never brute-force passwords. */
object ArchiveSafety {
    enum class Status { ZIP_CONTAINER_CANDIDATE, PASSWORD_REQUIRED_OR_ENCRYPTED, UNSUPPORTED_FORMAT, CORRUPT_OR_UNKNOWN }
    data class Inspection(val status: Status, val note: String)

    fun inspectZipHeader(header: ByteArray): Inspection {
        if (header.size < 4) return Inspection(Status.CORRUPT_OR_UNKNOWN, "Недостаточно данных для определения архива")
        val signature = header.take(4).map { it.toInt() and 0xff }
        return when (signature) {
            listOf(0x50, 0x4b, 0x03, 0x04), listOf(0x50, 0x4b, 0x05, 0x06), listOf(0x50, 0x4b, 0x07, 0x08) ->
                Inspection(Status.ZIP_CONTAINER_CANDIDATE, "ZIP распознан; шифрование проверяется при чтении центрального каталога")
            else -> Inspection(Status.UNSUPPORTED_FORMAT, "Это не распознанный ZIP-архив")
        }
    }

    fun mayTryUserSuppliedPassword(userOwnsFile: Boolean, passwordProvidedByUser: Boolean): Boolean = userOwnsFile && passwordProvidedByUser

    fun passwordFailureMessage(): String = "Архив защищён паролем или повреждён. Введите известный вам пароль; автоматический перебор и обход шифрования не выполняются."
}
