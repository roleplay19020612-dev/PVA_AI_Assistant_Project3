package com.pva.aiassistant.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FileContentReaderTest {
    @Test fun readsUtf8TextAndQuotedCsv() {
        val dir = Files.createTempDirectory("pva-reader").toFile()
        val txt = File(dir, "hello.txt").apply { writeText("Привет") }
        assertEquals("Привет", FileContentReader.readPlainText(txt).text)
        val csv = File(dir, "table.csv").apply { writeText("name,note\nA,\"hello, world\"\n") }
        val rows = FileContentReader.readCsv(csv)
        assertEquals("hello, world", rows[1][1])
    }

    @Test fun rejectsBinaryTextAndUnclosedCsvQuote() {
        val dir = Files.createTempDirectory("pva-reader-invalid").toFile()
        val binary = File(dir, "binary.txt").apply { writeBytes(byteArrayOf(0, 1, 2)) }
        try { FileContentReader.readPlainText(binary); fail("binary data must be rejected") }
        catch (_: IllegalArgumentException) { }
        val csv = File(dir, "bad.csv").apply { writeText("a,\"broken") }
        try { FileContentReader.readCsv(csv); fail("unclosed quote must be rejected") }
        catch (_: IllegalArgumentException) { }
    }
}
