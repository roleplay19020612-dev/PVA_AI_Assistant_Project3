package com.pva.aiassistant.files

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

/** Private, quota-limited store for user-imported files. Original files are never auto-deleted. */
class FileVault(
    private val root: File,
    private val quotaBytes: Long = DEFAULT_QUOTA_BYTES,
    private val minimumFreeBytes: Long = 64L * 1024L * 1024L
) {
    data class StoredFile(val id: String, val name: String, val path: String, val bytes: Long, val sha256: String, val duplicate: Boolean)
    data class Usage(val usedBytes: Long, val quotaBytes: Long, val availableDeviceBytes: Long) {
        val remainingBytes: Long get() = (quotaBytes - usedBytes).coerceAtLeast(0)
        val isOverQuota: Boolean get() = usedBytes > quotaBytes
    }

    init {
        require(quotaBytes > 0)
        require(minimumFreeBytes >= 0)
        require(root.exists() || root.mkdirs()) { "Не удалось создать хранилище файлов" }
        require(root.isDirectory && !java.nio.file.Files.isSymbolicLink(root.toPath()))
    }

    @Synchronized fun importFile(source: File, displayName: String = source.name): StoredFile {
        require(source.isFile && source.canRead()) { "Исходный файл недоступен для чтения" }
        val safeName = sanitizeName(displayName)
        val digest = sha256(source)
        val bytes = source.length()
        val existing = findByHash(digest)
        if (existing != null) return existing.copy(duplicate = true)
        val current = usage()
        require(bytes <= current.remainingBytes) { "Недостаточно места в лимите хранилища 30 ГБ" }
        require(root.usableSpace - bytes >= minimumFreeBytes) { "Недостаточно свободного места на устройстве" }
        val id = UUID.randomUUID().toString()
        val destination = safeChild("$id--$safeName")
        val temp = safeChild(".$id.tmp")
        try {
            FileInputStream(source).use { input -> FileOutputStream(temp).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) { val count = input.read(buffer); if (count < 0) break; output.write(buffer, 0, count) }
                output.fd.sync()
            } }
            require(temp.length() == bytes && sha256(temp) == digest) { "Проверка копии файла не пройдена" }
            require(temp.renameTo(destination)) { "Не удалось сохранить файл в хранилище" }
        } finally { if (temp.exists()) temp.delete() }
        return StoredFile(id, safeName, destination.absolutePath, bytes, digest, false)
    }

    @Synchronized fun usage(): Usage {
        val used = root.walkTopDown().filter { it.isFile && !java.nio.file.Files.isSymbolicLink(it.toPath()) }
            .sumOf { it.length() }
        return Usage(used, quotaBytes, root.usableSpace)
    }

    /** Only temporary/incomplete files are eligible for automatic cleanup. User originals are retained. */
    @Synchronized fun cleanupTemporaryFiles(): Int {
        var removed = 0
        root.walkTopDown().filter { it.isFile && it.name.endsWith(".tmp") && !java.nio.file.Files.isSymbolicLink(it.toPath()) }
            .forEach { if (it.delete()) removed++ }
        return removed
    }

    @Synchronized fun listFiles(): List<StoredFile> = root.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") && !java.nio.file.Files.isSymbolicLink(it.toPath()) }
        ?.mapNotNull { file ->
            val split = file.name.split("--", limit = 2)
            if (split.size != 2) null else StoredFile(split[0], split[1], file.absolutePath, file.length(), sha256(file), false)
        }?.sortedBy { it.name } ?: emptyList()

    private fun findByHash(hash: String): StoredFile? = listFiles().firstOrNull { it.sha256 == hash }

    private fun safeChild(name: String): File {
        require(name.isNotBlank() && !name.contains('/') && !name.contains('\\'))
        val child = File(root, name)
        require(child.canonicalFile.parentFile == root.canonicalFile) { "Недопустимый путь" }
        require(!java.nio.file.Files.isSymbolicLink(child.toPath()))
        return child
    }

    private fun sanitizeName(value: String): String {
        val cleaned = value.substringAfterLast('/').substringAfterLast('\\')
            .map { if (it.isLetterOrDigit() || it in "._- ()") it else '_' }.joinToString("")
            .trim().take(120).trim('.')
        return cleaned.ifBlank { "uploaded-file" }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object { const val DEFAULT_QUOTA_BYTES: Long = 30L * 1024L * 1024L * 1024L }
}
