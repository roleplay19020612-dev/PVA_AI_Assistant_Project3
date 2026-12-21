package com.pva.aiassistant.documents

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Local searchable text index. Original files remain untouched in FileVault. */
class DocumentSearchIndex(context: Context) : SQLiteOpenHelper(context, "pva_document_search.db", null, 1) {
    data class Hit(val documentId: String, val title: String, val chunk: String, val score: Int, val startOffset: Int)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE chunks (id INTEGER PRIMARY KEY AUTOINCREMENT, document_id TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, terms TEXT NOT NULL, start_offset INTEGER NOT NULL, UNIQUE(document_id,start_offset))")
        db.execSQL("CREATE INDEX idx_chunks_document ON chunks(document_id)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized fun index(documentId: String, title: String, text: String) {
        require(documentId.isNotBlank() && title.isNotBlank())
        val chunks = TextChunker.split(text)
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("chunks", "document_id=?", arrayOf(documentId))
            chunks.forEach { chunk ->
                val values = ContentValues().apply {
                    put("document_id", documentId); put("title", title.take(240)); put("body", chunk.text)
                    put("terms", TextChunker.terms(chunk.text).joinToString(" ")); put("start_offset", chunk.startOffset)
                }
                db.insertOrThrow("chunks", null, values)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    @Synchronized fun search(query: String, limit: Int = 12): List<Hit> {
        require(limit in 1..50)
        val terms = TextChunker.terms(query)
        if (terms.isEmpty()) return emptyList()
        val candidates = mutableListOf<Hit>()
        readableDatabase.query("chunks", arrayOf("document_id", "title", "body", "terms", "start_offset"), null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val indexed = c.getString(3).split(' ').toSet()
                val score = terms.count { it in indexed }
                if (score > 0) candidates += Hit(c.getString(0), c.getString(1), c.getString(2), score, c.getInt(4))
            }
        }
        return candidates.sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.startOffset }).take(limit)
    }

    @Synchronized fun removeDocument(documentId: String): Int = writableDatabase.delete("chunks", "document_id=?", arrayOf(documentId))
}
