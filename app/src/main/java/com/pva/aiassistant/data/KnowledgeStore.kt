package com.pva.aiassistant.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Local knowledge and memory store with explicit update and delete operations. */
class KnowledgeStore(context: Context) : SQLiteOpenHelper(context, "pva_knowledge.db", null, 1) {
    data class Entry(val id: Long, val title: String, val content: String, val source: String, val createdAt: Long)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE knowledge (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, content TEXT NOT NULL, source TEXT NOT NULL DEFAULT '', created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_knowledge_created ON knowledge(created_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized fun save(title: String, content: String, source: String = "user"): Long {
        require(title.isNotBlank()) { "Название не должно быть пустым" }
        require(content.isNotBlank()) { "Содержание не должно быть пустым" }
        val values = ContentValues().apply {
            put("title", title.trim()); put("content", content.trim())
            put("source", source.trim()); put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("knowledge", null, values)
    }

    @Synchronized fun all(): List<Entry> {
        val result = mutableListOf<Entry>()
        readableDatabase.query("knowledge", arrayOf("id", "title", "content", "source", "created_at"), null, null, null, null, "created_at DESC, id DESC").use { c ->
            while (c.moveToNext()) result += Entry(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))
        }
        return result
    }

    @Synchronized fun update(id: Long, title: String, content: String): Int {
        require(title.isNotBlank()) { "Название не должно быть пустым" }
        require(content.isNotBlank()) { "Содержание не должно быть пустым" }
        val values = ContentValues().apply {
            put("title", title.trim())
            put("content", content.trim())
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.update("knowledge", values, "id=?", arrayOf(id.toString()))
    }

    @Synchronized fun delete(id: Long): Int =
        writableDatabase.delete("knowledge", "id=?", arrayOf(id.toString()))

    @Synchronized fun findAutoMemoryDuplicate(content: String): Entry? {
        val normalized = content.trim().replace(Regex("\\s+"), " ").lowercase()
        return all().firstOrNull {
            it.source == "memory:auto" &&
                it.content.trim().replace(Regex("\\s+"), " ").lowercase() == normalized
        }
    }

    @Synchronized fun contains(title: String, content: String): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM knowledge WHERE title=? AND content=? LIMIT 1", arrayOf(title.trim(), content.trim())).use { return it.moveToFirst() }
    }

    @Synchronized fun hasSource(source: String): Boolean {
        readableDatabase.rawQuery("SELECT 1 FROM knowledge WHERE source=? LIMIT 1", arrayOf(source)).use { return it.moveToFirst() }
    }

    @Synchronized fun deleteAll() { writableDatabase.delete("knowledge", null, null) }
}
