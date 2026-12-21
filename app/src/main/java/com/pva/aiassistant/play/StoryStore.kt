package com.pva.aiassistant.play

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class StoryStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "pva_stories.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE stories(id TEXT PRIMARY KEY, title TEXT NOT NULL, genre TEXT NOT NULL, active INTEGER NOT NULL, updated_at INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE characters(id TEXT PRIMARY KEY, story_id TEXT NOT NULL, name TEXT NOT NULL, role TEXT NOT NULL, personality TEXT NOT NULL, background TEXT NOT NULL, goal TEXT NOT NULL)")
        db.execSQL("CREATE TABLE turns(id INTEGER PRIMARY KEY AUTOINCREMENT, story_id TEXT NOT NULL, speaker TEXT NOT NULL, body TEXT NOT NULL, turn_no INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX turns_story_idx ON turns(story_id, turn_no)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }

    fun save(session: StoryStudio.StorySession) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val story = ContentValues().apply {
                put("id", session.id); put("title", session.title); put("genre", session.genre.name)
                put("active", if (session.isActive) 1 else 0); put("updated_at", System.currentTimeMillis())
            }
            db.insertWithOnConflict("stories", null, story, SQLiteDatabase.CONFLICT_REPLACE)
            db.delete("characters", "story_id=?", arrayOf(session.id))
            session.characters.forEach { character ->
                val row = ContentValues().apply {
                    put("id", character.id); put("story_id", session.id); put("name", character.name)
                    put("role", character.role); put("personality", character.personality)
                    put("background", character.background); put("goal", character.goal)
                }
                db.insertWithOnConflict("characters", null, row, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.delete("turns", "story_id=?", arrayOf(session.id))
            session.turns.forEach { turn ->
                val row = ContentValues().apply { put("story_id", session.id); put("speaker", turn.speaker); put("body", turn.text); put("turn_no", turn.turn) }
                db.insert("turns", null, row)
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM stories", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun latest(): StoryStudio.StorySession? {
        val db = readableDatabase
        val story = db.rawQuery("SELECT id, title, genre, active FROM stories ORDER BY updated_at DESC LIMIT 1", null).use { c ->
            if (!c.moveToFirst()) null else arrayOf(c.getString(0), c.getString(1), c.getString(2), c.getInt(3).toString())
        } ?: return null
        val storyId = story[0]
        val characters = db.rawQuery("SELECT id, name, role, personality, background, goal FROM characters WHERE story_id=?", arrayOf(storyId)).use { c ->
            buildList {
                while (c.moveToNext()) add(StoryStudio.CharacterCard(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)))
            }
        }
        val turns = db.rawQuery("SELECT speaker, body, turn_no FROM turns WHERE story_id=? ORDER BY turn_no", arrayOf(storyId)).use { c ->
            buildList {
                while (c.moveToNext()) add(StoryStudio.StoryTurn(c.getString(0), c.getString(1), c.getLong(2)))
            }
        }
        val genre = runCatching { StoryStudio.Genre.valueOf(story[2]) }.getOrDefault(StoryStudio.Genre.ADVENTURE)
        return StoryStudio.StorySession(storyId, story[1], genre, characters, turns, story[3] == "1")
    }
}
