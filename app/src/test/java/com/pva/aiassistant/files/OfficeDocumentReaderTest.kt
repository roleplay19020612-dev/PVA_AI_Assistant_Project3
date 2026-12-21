package com.pva.aiassistant.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OfficeDocumentReaderTest {
    @Test fun readsDocxTextWithoutExecutingContent() {
        val file = File.createTempFile("pva-docx-test", ".docx")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("word/document.xml"))
                zip.write("<w:document xmlns:w=\"urn:test\"><w:body><w:p><w:r><w:t>hello PVA</w:t></w:r></w:p></w:body></w:document>".toByteArray())
                zip.closeEntry()
            }
            val result = OfficeDocumentReader.read(file)
            assertEquals(FileTypeDetector.Kind.DOCX, result.format)
            assertTrue(result.text.contains("hello PVA"))
        } finally { file.delete() }
    }

    @Test fun rejectsTraversalEntries() {
        val file = File.createTempFile("pva-docx-bad", ".docx")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("../word/document.xml"))
                zip.write("<document/>".toByteArray())
                zip.closeEntry()
            }
            try { OfficeDocumentReader.read(file); throw AssertionError("Traversal archive accepted") }
            catch (_: IllegalArgumentException) { }
        } finally { file.delete() }
    }
}
