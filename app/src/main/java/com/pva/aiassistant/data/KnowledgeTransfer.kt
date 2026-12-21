package com.pva.aiassistant.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Explicit user-triggered JSON export/import. Does not export chat history or secrets. */
class KnowledgeTransfer(private val context: Context, private val store: KnowledgeStore) {
    fun exportTo(uri: Uri): Int {
        val root = JSONObject().put("format", "pva-knowledge").put("version", 1)
        val entries = JSONArray()
        store.all().forEach { entry ->
            entries.put(JSONObject().put("title", entry.title).put("content", entry.content)
                .put("source", entry.source).put("createdAt", entry.createdAt))
        }
        root.put("entries", entries)
        context.contentResolver.openOutputStream(uri, "w")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(root.toString(2)) }
            ?: throw IllegalStateException("Не удалось создать файл экспорта")
        return entries.length()
    }

    fun importFrom(uri: Uri): Int {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = StringBuilder()
            val reader = input.bufferedReader(Charsets.UTF_8)
            val buffer = CharArray(8_192)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                require(output.length + count <= MAX_IMPORT_CHARS) { "Файл импорта слишком большой" }
                output.append(buffer, 0, count)
            }
            output.toString()
        } ?: throw IllegalArgumentException("Не удалось открыть файл импорта")
        val root = JSONObject(raw)
        require(root.optString("format") == "pva-knowledge" && root.optInt("version") == 1) { "Неподдерживаемый формат базы знаний" }
        val entries = root.optJSONArray("entries") ?: throw IllegalArgumentException("В файле нет списка знаний")
        require(entries.length() <= MAX_ENTRIES) { "Слишком много записей" }
        var imported = 0
        for (i in 0 until entries.length()) {
            val item = entries.getJSONObject(i)
            val title = item.optString("title").take(300)
            val content = item.optString("content").take(MAX_ENTRY_CHARS)
            val source = item.optString("source", "import").take(500)
            if (title.isNotBlank() && content.isNotBlank() && !store.contains(title, content)) {
                store.save(title, content, "import:$source")
                imported++
            }
        }
        return imported
    }

    companion object {
        private const val MAX_IMPORT_CHARS = 20_000_000
        private const val MAX_ENTRIES = 20_000
        private const val MAX_ENTRY_CHARS = 200_000
    }
}
