package com.pva.aiassistant.files

import org.junit.Assert.*
import org.junit.Test

class ArchiveSafetyTest {
    @Test fun zipSignatureIsRecognizedAsCandidateNotGuaranteedReadable() {
        val result = ArchiveSafety.inspectZipHeader(byteArrayOf(0x50, 0x4b, 0x03, 0x04))
        assertEquals(ArchiveSafety.Status.ZIP_CONTAINER_CANDIDATE, result.status)
        assertTrue(result.note.contains("шифрование"))
    }

    @Test fun passwordAttemptRequiresUserOwnershipAndUserProvidedPassword() {
        assertTrue(ArchiveSafety.mayTryUserSuppliedPassword(true, true))
        assertFalse(ArchiveSafety.mayTryUserSuppliedPassword(false, true))
        assertFalse(ArchiveSafety.mayTryUserSuppliedPassword(true, false))
    }
}
