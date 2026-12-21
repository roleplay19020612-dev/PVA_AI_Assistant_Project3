package com.pva.aiassistant.data

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import java.io.File
import java.security.MessageDigest

/** Safely imports one user-selected GGUF file into app-private storage. Does not run the model. */
class GgufModelManager(private val context: Context) {
    data class ModelInfo(val name: String, val sizeBytes: Long, val version: Int, val sha256: String, val path: String)

    fun current(): ModelInfo? {
        val file = File(context.filesDir, "models/active-model.gguf")
        if (!file.isFile || file.length() < 8) return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val version = prefs.getInt("version", -1)
        if (version !in 2..3) return null
        return ModelInfo(prefs.getString("name", file.name) ?: file.name, file.length(), version,
            prefs.getString("sha256", "") ?: "", file.absolutePath)
    }

    /** Copies transactionally; old model remains untouched if validation/copy fails. */
    fun import(contextUri: Uri): ModelInfo {
        val resolver = context.contentResolver
        val displayName = resolver.query(contextUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "model.gguf"
        require(displayName.lowercase().endsWith(".gguf")) { "Выберите файл с расширением .gguf" }

        val expected = resolver.openAssetFileDescriptor(contextUri, "r")?.use { it.length } ?: -1L
        require(expected != 0L) { "Файл пустой или недоступен" }
        val available = StatFs(context.filesDir.absolutePath).availableBytes
        if (expected > 0) require(available > expected + RESERVE_BYTES) { "Недостаточно места. Нужно оставить ещё не менее 512 МБ свободными" }

        val directory = File(context.filesDir, "models")
        require(directory.exists() || directory.mkdirs()) { "Не удалось создать папку моделей" }
        val temp = File(directory, "model-import.tmp")
        val target = File(directory, "active-model.gguf")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            val input = resolver.openInputStream(contextUri) ?: throw IllegalStateException("Не удалось открыть выбранный файл")
            input.use { source ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_MODEL_BYTES) { "Размер модели превышает безопасный лимит 6 ГБ" }
                        require(StatFs(context.filesDir.absolutePath).availableBytes > count + RESERVE_BYTES) { "Недостаточно свободного места во время копирования" }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            require(copied >= 8) { "Файл слишком маленький для GGUF" }
            val header = ByteArray(8)
            temp.inputStream().use { input -> require(input.read(header) == 8) { "Не удалось прочитать заголовок GGUF" } }
            val version = GgufHeader.readVersion(header)
            val old = File(directory, "active-model.previous")
            if (old.exists()) old.delete()
            if (target.exists()) require(target.renameTo(old)) { "Не удалось сохранить предыдущую модель" }
            if (!temp.renameTo(target)) {
                if (old.exists()) old.renameTo(target)
                throw IllegalStateException("Не удалось завершить импорт модели")
            }
            if (old.exists()) old.delete()
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("name", displayName.take(120)).putInt("version", version).putString("sha256", hash).apply()
            return ModelInfo(displayName, copied, version, hash, target.absolutePath)
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    companion object {
        private const val PREFS = "pva_model_manager"
        private const val RESERVE_BYTES = 512L * 1024L * 1024L
        private const val MAX_MODEL_BYTES = 6L * 1024L * 1024L * 1024L
    }
}
