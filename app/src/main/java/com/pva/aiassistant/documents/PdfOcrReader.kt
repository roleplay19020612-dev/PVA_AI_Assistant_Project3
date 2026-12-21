package com.pva.aiassistant.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/**
 * OCR fallback for image-only PDFs. Uses the on-device Latin ML Kit recognizer.
 * Limits pages and raster dimensions to keep memory use bounded on phones.
 */
class PdfOcrReader(
    context: Context,
    private val maxPages: Int = 20,
    private val maxDimension: Int = 1600,
    private val maxChars: Int = 300_000
) {
    private val appContext = context.applicationContext

    suspend fun read(uri: Uri): Result {
        require(maxPages in 1..50 && maxDimension in 640..2400)
        val descriptor = appContext.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalArgumentException("Не удалось открыть PDF для OCR")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val output = StringBuilder()
        var processedPages = 0
        try {
            descriptor.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount in 1..maxPages) {
                        "Для OCR поддерживаются PDF от 1 до $maxPages страниц; в документе ${renderer.pageCount}"
                    }
                    for (index in 0 until renderer.pageCount) {
                        renderer.openPage(index).use { page ->
                            processedPages++
                            val scale = (maxDimension.toFloat() / max(page.width, page.height)).coerceAtMost(1f)
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            var bitmapTransferred = false
                            try {
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmapTransferred = true
                                val text = withContext(NonCancellable) { recognize(recognizer, bitmap) }
                                if (text.isNotBlank()) {
                                    if (output.isNotEmpty()) output.append("\n\n")
                                    output.append("[Страница ${index + 1}]\n").append(text)
                                    require(output.length <= maxChars) { "Результат OCR превышает лимит текста" }
                                }
                            } catch (error: Exception) {
                                if (!bitmapTransferred) bitmap.recycle()
                                throw error
                            }
                        }
                    }
                }
            }
            require(output.isNotBlank()) { "OCR не обнаружил читаемого текста на страницах PDF" }
            return Result(output.toString(), processedPages)
        } finally {
            recognizer.close()
        }
    }

    private suspend fun recognize(recognizer: TextRecognizer, bitmap: Bitmap): String =
        suspendCancellableCoroutine { continuation ->
            val task = try {
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
            } catch (error: Exception) {
                bitmap.recycle()
                if (continuation.isActive) continuation.resumeWithException(error)
                return@suspendCancellableCoroutine
            }
            task.addOnSuccessListener { result ->
                bitmap.recycle()
                if (continuation.isActive) continuation.resume(result.text)
            }.addOnFailureListener { error ->
                bitmap.recycle()
                if (continuation.isActive) continuation.resumeWithException(error)
            }.addOnCanceledListener {
                bitmap.recycle()
                if (continuation.isActive) continuation.cancel()
            }
        }

    data class Result(val text: String, val pagesProcessed: Int)
}
