package com.pva.aiassistant.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipArchiveInspectorTest {
    @Test fun inspectsOrdinaryZipCentralDirectory() {
        val file = File.createTempFile("pva-zip", ".zip")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("notes.txt")); zip.write("PVA".toByteArray()); zip.closeEntry()
            }
            val report = ZipArchiveInspector.inspect(file)
            assertEquals(ZipArchiveInspector.Status.SAFE_CANDIDATE, report.status)
            assertTrue(report.entries.any { it.name == "notes.txt" })
        } finally { file.delete() }
    }
}
