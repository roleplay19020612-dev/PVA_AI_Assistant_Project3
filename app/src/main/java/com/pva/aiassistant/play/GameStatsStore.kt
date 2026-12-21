package com.pva.aiassistant.play

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class GameStatsStore(context: Context) : SQLiteOpenHelper(context.applicationContext, "pva_game_stats.db", null, 1) {
    data class Stat(val game: String, val score: Int, val playedAt: Long)
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE game_results(id INTEGER PRIMARY KEY AUTOINCREMENT, game TEXT NOT NULL, score INTEGER NOT NULL, played_at INTEGER NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }
    fun record(game: String, score: Int) {
        val values = android.content.ContentValues().apply { put("game", game); put("score", score); put("played_at", System.currentTimeMillis()) }
        writableDatabase.insert("game_results", null, values)
    }
    fun recent(limit: Int = 30): List<Stat> = readableDatabase.rawQuery(
        "SELECT game, score, played_at FROM game_results ORDER BY played_at DESC LIMIT ?", arrayOf(limit.coerceIn(1, 200).toString())
    ).use { cursor -> buildList { while (cursor.moveToNext()) add(Stat(cursor.getString(0), cursor.getInt(1), cursor.getLong(2))) } }
}
