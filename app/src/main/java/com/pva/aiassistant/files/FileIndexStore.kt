package com.pva.aiassistant.files

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** SQLite index for FileVault metadata; original bytes remain in the private file store. */
class FileIndexStore(context: Context) : SQLiteOpenHelper(context, "pva_file_index.db", null, 1) {
    data class Entry(val id: String, val name: String, val path: String, val bytes: Long, val sha256: String, val importedAt: Long)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE files (id TEXT PRIMARY KEY, name TEXT NOT NULL, path TEXT NOT NULL, bytes INTEGER NOT NULL, sha256 TEXT NOT NULL UNIQUE, imported_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_files_name ON files(name)")
        db.execSQL("CREATE INDEX idx_files_imported ON files(imported_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    @Synchronized fun upsert(file: FileVault.StoredFile): Long {
        val values = ContentValues().apply {
            put("id", file.id); put("name", file.name); put("path", file.path)
            put("bytes", file.bytes); put("sha256", file.sha256); put("imported_at", System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict("files", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized fun all(): List<Entry> {
        val result = mutableListOf<Entry>()
        readableDatabase.query("files", arrayOf("id", "name", "path", "bytes", "sha256", "imported_at"), null, null, null, null, "imported_at DESC").use { c ->
            while (c.moveToNext()) result += Entry(c.getString(0), c.getString(1), c.getString(2), c.getLong(3), c.getString(4), c.getLong(5))
        }
        return result
    }

    @Synchronized fun search(query: String): List<Entry> {
        if (query.isBlank()) return all()
        val result = mutableListOf<Entry>()
        readableDatabase.query("files", arrayOf("id", "name", "path", "bytes", "sha256", "imported_at"), "name LIKE ?", arrayOf("%${query.replace("%", "\\%").replace("_", "\\_")}%"), null, null, "imported_at DESC", null).use { c ->
            while (c.moveToNext()) result += Entry(c.getString(0), c.getString(1), c.getString(2), c.getLong(3), c.getString(4), c.getLong(5))
        }
        return result
    }

    @Synchronized fun removeIndex(id: String): Int = writableDatabase.delete("files", "id=?", arrayOf(id))
}
