package com.pva.aiassistant.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Local-only chat persistence. Rows are never pruned automatically. */
class ChatStore(context: Context) : SQLiteOpenHelper(context, "pva_history.db", null, 1) {
    data class Message(val id: Long, val role: String, val body: String, val createdAt: Long)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, role TEXT NOT NULL, body TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_messages_created ON messages(created_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized fun add(role: String, body: String): Long {
        val values = ContentValues().apply {
            put("role", role); put("body", body); put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("messages", null, values)
    }

    @Synchronized fun clearAll() { writableDatabase.delete("messages", null, null) }

    @Synchronized fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM messages", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized fun all(): List<Message> {
        val result = mutableListOf<Message>()
        readableDatabase.query("messages", arrayOf("id", "role", "body", "created_at"), null, null, null, null, "id ASC").use { c ->
            while (c.moveToNext()) result += Message(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
        }
        return result
    }
}
