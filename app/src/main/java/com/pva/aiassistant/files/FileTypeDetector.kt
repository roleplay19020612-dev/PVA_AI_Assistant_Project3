package com.pva.aiassistant.files

/** Lightweight signature/extension classifier. It identifies formats; it does not parse them. */
object FileTypeDetector {
    enum class Kind { PDF, DOCX, XLSX, PPTX, ZIP, PNG, JPEG, GIF, RTF, TEXT, CSV, UNKNOWN }
    data class Detection(val kind: Kind, val confidence: String, val needsOcr: Boolean = false)

    fun detect(name: String, header: ByteArray): Detection {
        fun starts(vararg bytes: Int) = header.size >= bytes.size && bytes.indices.all { (header[it].toInt() and 0xff) == bytes[it] }
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            starts(0x25, 0x50, 0x44, 0x46, 0x2d) -> Detection(Kind.PDF, "signature")
            starts(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a) -> Detection(Kind.PNG, "signature")
            starts(0xff, 0xd8, 0xff) -> Detection(Kind.JPEG, "signature")
            starts(0x47, 0x49, 0x46, 0x38) -> Detection(Kind.GIF, "signature")
            starts(0x7b, 0x5c, 0x72, 0x74, 0x66) -> Detection(Kind.RTF, "signature")
            starts(0x50, 0x4b, 0x03, 0x04) || starts(0x50, 0x4b, 0x05, 0x06) || starts(0x50, 0x4b, 0x07, 0x08) -> Detection(when (ext) { "docx" -> Kind.DOCX; "xlsx" -> Kind.XLSX; "pptx" -> Kind.PPTX; else -> Kind.ZIP }, "signature+extension")
            ext == "pdf" -> Detection(Kind.PDF, "extension", true)
            ext == "docx" -> Detection(Kind.DOCX, "extension")
            ext == "xlsx" -> Detection(Kind.XLSX, "extension")
            ext == "pptx" -> Detection(Kind.PPTX, "extension")
            ext == "rtf" -> Detection(Kind.RTF, "extension")
            ext == "csv" -> Detection(Kind.CSV, "extension")
            ext in setOf("txt", "md", "log", "xml", "json", "kt", "java", "py", "html", "css") -> Detection(Kind.TEXT, "extension")
            else -> Detection(Kind.UNKNOWN, "unknown")
        }
    }
}
