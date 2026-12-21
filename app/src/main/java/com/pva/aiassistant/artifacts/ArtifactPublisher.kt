package com.pva.aiassistant.artifacts

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Publishes a real APK only after structural checks and a byte-for-byte hash of the copied artifact. */
class ArtifactPublisher(private val outputDirectory: File) {
    data class PublishedArtifact(val file: File, val bytes: Long, val sha256: String, val verified: Boolean)

    init { require(outputDirectory.exists() || outputDirectory.mkdirs()) }

    @Synchronized fun publishApk(builtApk: File, outputName: String): PublishedArtifact {
        require(builtApk.isFile && builtApk.canRead() && builtApk.length() > 0) { "APK не найден или пуст" }
        require(outputName.endsWith(".apk", ignoreCase = true) && outputName.none { it == '/' || it == '\\' })
        ZipFile(builtApk).use { zip ->
            require(zip.getEntry("AndroidManifest.xml") != null) { "В архиве отсутствует AndroidManifest.xml" }
            require(zip.entries().asSequence().any { it.name.matches(Regex("classes(\\d*)?\\.dex")) }) { "В APK отсутствует DEX-код" }
        }
        val destination = File(outputDirectory, outputName).canonicalFile
        require(destination.parentFile == outputDirectory.canonicalFile)
        val temp = File(outputDirectory, ".${outputName}.tmp")
        try {
            FileInputStream(builtApk).use { input -> FileOutputStream(temp).use { output ->
                input.copyTo(output); output.fd.sync()
            } }
            val sourceHash = sha256(builtApk)
            require(temp.length() == builtApk.length() && sha256(temp) == sourceHash) { "Проверка копии APK не пройдена" }
            require(!destination.exists()) { "Артефакт с таким именем уже существует; выберите новое имя версии" }
            require(temp.renameTo(destination)) { "Не удалось опубликовать APK" }
            return PublishedArtifact(destination, destination.length(), sourceHash, true)
        } finally { if (temp.exists()) temp.delete() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input -> val buffer = ByteArray(8192); while (true) { val n = input.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
