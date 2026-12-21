package com.pva.aiassistant.developer

import java.io.File
import java.security.MessageDigest

/** Copy-oriented workspace. All paths are constrained to the supplied workspace root. */
class ProjectWorkspace(private val root: File, private val backupRoot: File) {
    init {
        require(root.exists() && root.isDirectory) { "Рабочая папка не найдена" }
        val rootPath = root.canonicalFile.path + File.separator
        val backupPath = backupRoot.canonicalFile.path + File.separator
        require(backupRoot.canonicalFile != root.canonicalFile && !backupPath.startsWith(rootPath) && !rootPath.startsWith(backupPath)) {
            "Папка резервных копий должна находиться отдельно от проекта"
        }
    }

    data class WriteResult(val path: String, val backupPath: String?, val sha256: String, val bytes: Long)

    fun resolve(relativePath: String): File {
        require(relativePath.isNotBlank() && !relativePath.startsWith('/') && !relativePath.contains('\\'))
        val candidate = File(root, relativePath).canonicalFile
        val base = root.canonicalFile.path + File.separator
        require(candidate.path.startsWith(base)) { "Путь выходит за пределы рабочей папки" }
        require(!hasSymlinkComponent(relativePath)) { "Символические ссылки запрещены" }
        return candidate
    }

    @Synchronized fun write(relativePath: String, content: ByteArray): WriteResult {
        require(content.size <= MAX_FILE_BYTES) { "Файл превышает лимит 2 МБ" }
        val target = resolve(relativePath)
        require(target.isFile || !target.exists()) { "Целевой путь не является файлом" }
        require(backupRoot.exists() || backupRoot.mkdirs()) { "Не удалось создать папку резервных копий" }
        val backup = File(backupRoot, "${System.currentTimeMillis()}-${target.name}.bak")
        val backupPath = if (target.exists()) {
            target.copyTo(backup, overwrite = false)
            backup.absolutePath
        } else null
        target.parentFile?.let { require(it.exists() || it.mkdirs()) { "Не удалось создать каталог" } }
        val temp = File(target.parentFile, target.name + ".pva-tmp")
        try {
            temp.outputStream().buffered().use { it.write(content) }
            if (target.exists()) {
                java.nio.file.Files.move(temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            } else if (!temp.renameTo(target)) throw IllegalStateException("Не удалось атомарно сохранить файл")
        } catch (e: Exception) {
            temp.delete()
            if (backup.exists() && !target.exists()) backup.copyTo(target, overwrite = true)
            throw e
        }
        return WriteResult(target.relativeTo(root).invariantSeparatorsPath, backupPath, sha256(content), content.size.toLong())
    }

    fun read(relativePath: String, maxBytes: Int = MAX_FILE_BYTES): ByteArray {
        val file = resolve(relativePath)
        require(file.isFile && file.length() <= maxBytes) { "Файл отсутствует или превышает лимит" }
        return file.readBytes()
    }

    private fun hasSymlinkComponent(relativePath: String): Boolean {
        var current = root.canonicalFile
        for (part in relativePath.split('/')) {
            current = File(current, part)
            if (java.nio.file.Files.isSymbolicLink(current.toPath())) return true
        }
        return false
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    companion object { private const val MAX_FILE_BYTES = 2 * 1024 * 1024 }
}
