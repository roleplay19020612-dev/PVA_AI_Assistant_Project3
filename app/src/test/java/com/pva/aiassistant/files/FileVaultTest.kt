package com.pva.aiassistant.files

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class FileVaultTest {
    @Test fun importsAndDeduplicatesWithoutDeletingOriginal() {
        val dir = Files.createTempDirectory("pva-vault-test").toFile()
        val source = File(dir, "source.txt").apply { writeText("hello") }
        val vault = FileVault(File(dir, "vault"), quotaBytes = 1024, minimumFreeBytes = 0)
        val first = vault.importFile(source, "../unsafe.txt")
        val second = vault.importFile(source, "again.txt")
        assertFalse(first.duplicate)
        assertTrue(second.duplicate)
        assertEquals(first.sha256, second.sha256)
        assertTrue(source.exists())
        assertEquals(5L, vault.usage().usedBytes)
    }

    @Test fun rejectsOverQuotaAndCleansOnlyTemporaryFiles() {
        val dir = Files.createTempDirectory("pva-vault-quota").toFile()
        val source = File(dir, "large.bin").apply { writeBytes(ByteArray(20)) }
        val vaultRoot = File(dir, "vault")
        val vault = FileVault(vaultRoot, quotaBytes = 10, minimumFreeBytes = 0)
        try { vault.importFile(source); fail("quota must be enforced") } catch (_: IllegalArgumentException) { }
        val temp = File(vaultRoot, "unfinished.tmp").apply { writeText("partial") }
        assertEquals(1, vault.cleanupTemporaryFiles())
        assertFalse(temp.exists())
        assertTrue(source.exists())
    }

    @Test fun ignoresSymlinkChildrenWhenListingFiles() {
        val dir = Files.createTempDirectory("pva-vault-child-link").toFile()
        val vaultRoot = File(dir, "vault").apply { mkdirs() }
        val outside = File(dir, "outside.txt").apply { writeText("outside") }
        val link = File(vaultRoot, "attacker--outside.txt")
        val vault = FileVault(vaultRoot, quotaBytes = 1024, minimumFreeBytes = 0)
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
            assertTrue(vault.listFiles().isEmpty())
            assertEquals("outside", outside.readText())
        } catch (_: UnsupportedOperationException) {
            // Symbolic links are unavailable on this test filesystem.
        }
    }

    @Test fun rejectsSymlinkAsVaultRoot() {
        val dir = Files.createTempDirectory("pva-vault-link").toFile()
        val target = File(dir, "target").apply { mkdirs() }
        val link = File(dir, "link")
        try {
            Files.createSymbolicLink(link.toPath(), target.toPath())
            try { FileVault(link); fail("symlink root must be rejected") } catch (_: IllegalArgumentException) { }
        } catch (_: UnsupportedOperationException) { }
    }
}
