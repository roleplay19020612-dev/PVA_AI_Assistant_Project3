package com.pva.aiassistant.files

import org.junit.Assert.assertEquals
import org.junit.Test

class FileTypeDetectorTest {
    @Test fun signatureWinsOverMisleadingExtension() {
        val result = FileTypeDetector.detect("notes.txt", byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2d))
        assertEquals(FileTypeDetector.Kind.PDF, result.kind)
        assertEquals("signature", result.confidence)
    }

    @Test fun unknownFormatIsNotGuessed() {
        assertEquals(FileTypeDetector.Kind.UNKNOWN, FileTypeDetector.detect("blob.bin", byteArrayOf(1, 2, 3, 4)).kind)
    }
}
