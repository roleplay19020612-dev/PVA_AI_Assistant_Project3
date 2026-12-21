package com.pva.aiassistant.artifacts

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

class ArtifactPublisherTest {
    @Test fun publishesOnlyStructurallyValidApkAndChecksCopy() {
        val dir = Files.createTempDirectory("pva-apk-test").toFile()
        val apk = File(dir, "built.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml")); zip.write(byteArrayOf(1)); zip.closeEntry()
            zip.putNextEntry(ZipEntry("classes.dex")); zip.write(byteArrayOf(2)); zip.closeEntry()
        }
        val published = ArtifactPublisher(File(dir, "out")).publishApk(apk, "PVA-test.apk")
        assertTrue(published.verified)
        assertTrue(published.file.isFile)
        assertEquals(apk.length(), published.bytes)
        assertEquals(64, published.sha256.length)
    }

    @Test fun rejectsArbitraryZipWithoutApkContents() {
        val dir = Files.createTempDirectory("pva-not-apk").toFile()
        val zip = File(dir, "not.apk")
        ZipOutputStream(zip.outputStream()).use { it.putNextEntry(ZipEntry("readme.txt")); it.write(1); it.closeEntry() }
        try { ArtifactPublisher(File(dir, "out")).publishApk(zip, "bad.apk"); fail("not an APK") }
        catch (_: IllegalArgumentException) { }
    }
}
