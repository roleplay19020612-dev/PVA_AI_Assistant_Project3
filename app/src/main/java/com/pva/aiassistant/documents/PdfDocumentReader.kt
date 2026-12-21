package com.pva.aiassistant.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

/** Extracts the selectable text layer from a user-selected PDF. Scanned PDFs need OCR separately. */
class PdfDocumentReader(context: Context, private val maxPages: Int = 250, private val maxChars: Int = 2_000_000) {
    private val appContext = context.applicationContext
    @Volatile private var initialized = false

    @Synchronized private fun initPdfBox() {
        if (!initialized) {
            PDFBoxResourceLoader.init(appContext)
            initialized = true
        }
    }

    fun read(uri: Uri): Result {
        val size = appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        } ?: -1L
        require(size <= MAX_PDF_BYTES || size < 0) { "PDF превышает лимит 100 МБ" }
        initPdfBox()
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Не удалось открыть PDF")
        input.use { stream ->
            PDDocument.load(stream).use { document ->
                require(!document.isEncrypted) { "PDF защищён паролем. Откройте его разрешённым способом и выберите доступную копию." }
                require(document.numberOfPages in 1..maxPages) { "Количество страниц PDF превышает лимит $maxPages" }
                val stripper = PDFTextStripper().apply { sortByPosition = true }
                val text = stripper.getText(document).take(maxChars)
                return Result(document.numberOfPages, text, text.isBlank())
            }
        }
    }

    data class Result(val pages: Int, val text: String, val likelyScanned: Boolean)

    companion object { private const val MAX_PDF_BYTES = 100L * 1024L * 1024L }
}
