package com.pva.aiassistant.developer

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Auditable task, experiment and verified-experience journal. Never executes commands. */
class TaskJournal(context: Context) : SQLiteOpenHelper(context, "pva_task_journal.db", null, 2) {
    data class Task(val id: Long, val title: String, val details: String, val state: String, val createdAt: Long)
    data class TrialRecord(val id: Long, val experimentId: String, val variantId: String, val outcome: String,
                           val score: Double?, val notes: String, val createdAt: Long)
    data class ExperienceRecord(val id: Long, val fingerprint: String, val environment: String, val solution: String,
                                val verification: String, val evidenceSha256: String, val createdAt: Long)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE tasks (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, details TEXT NOT NULL, state TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_tasks_created ON tasks(created_at)")
        createLearningTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createLearningTables(db)
    }

    private fun createLearningTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS experiment_trials (id INTEGER PRIMARY KEY AUTOINCREMENT, experiment_id TEXT NOT NULL, variant_id TEXT NOT NULL, outcome TEXT NOT NULL, score REAL, notes TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trials_experiment ON experiment_trials(experiment_id, id)")
        db.execSQL("CREATE TABLE IF NOT EXISTS verified_experiences (id INTEGER PRIMARY KEY AUTOINCREMENT, fingerprint TEXT NOT NULL, environment TEXT NOT NULL, solution TEXT NOT NULL, verification TEXT NOT NULL, evidence_sha256 TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_experience_fingerprint ON verified_experiences(fingerprint)")
    }

    @Synchronized fun record(title: String, details: String, state: String = "planned"): Long {
        require(title.isNotBlank())
        require(state in TASK_STATES)
        val values = ContentValues().apply {
            put("title", title.trim()); put("details", details); put("state", state); put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("tasks", null, values)
    }

    @Synchronized fun updateState(id: Long, state: String): Boolean {
        require(state in TASK_STATES)
        val values = ContentValues().apply { put("state", state) }
        return writableDatabase.update("tasks", values, "id = ?", arrayOf(id.toString())) == 1
    }

    @Synchronized fun all(): List<Task> {
        val result = mutableListOf<Task>()
        readableDatabase.query("tasks", arrayOf("id", "title", "details", "state", "created_at"), null, null, null, null, "id DESC").use { c ->
            while (c.moveToNext()) result += Task(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4))
        }
        return result
    }

    @Synchronized fun recordTrial(experimentId: String, trial: ExperimentEngine.Trial, notes: String = ""): Long {
        require(experimentId.isNotBlank() && trial.variantId.isNotBlank())
        require(trial.score == null || trial.score in 0.0..1.0)
        val values = ContentValues().apply {
            put("experiment_id", experimentId); put("variant_id", trial.variantId); put("outcome", trial.outcome.name)
            if (trial.score == null) putNull("score") else put("score", trial.score)
            put("notes", notes.take(8000)); put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("experiment_trials", null, values)
    }

    @Synchronized fun trials(experimentId: String): List<TrialRecord> {
        val rows = mutableListOf<TrialRecord>()
        readableDatabase.query("experiment_trials", arrayOf("id", "experiment_id", "variant_id", "outcome", "score", "notes", "created_at"),
            "experiment_id = ?", arrayOf(experimentId), null, null, "id ASC").use { c ->
            while (c.moveToNext()) rows += TrialRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                if (c.isNull(4)) null else c.getDouble(4), c.getString(5), c.getLong(6))
        }
        return rows
    }

    /** Rejects unverified or unverifiable lessons; callers must supply reproducible evidence hash. */
    @Synchronized fun saveVerifiedExperience(experience: VerifiedExperience): Long {
        require(experience.isReusable()) { "Опыт не прошёл проверку или не содержит SHA-256 доказательства" }
        val values = ContentValues().apply {
            put("fingerprint", experience.problemFingerprint.take(256)); put("environment", experience.environment.take(1000))
            put("solution", experience.solution.take(8000)); put("verification", experience.verification.take(4000))
            put("evidence_sha256", experience.evidenceSha256.lowercase()); put("created_at", experience.verifiedAt)
        }
        return writableDatabase.insertOrThrow("verified_experiences", null, values)
    }

    @Synchronized fun findExperiences(problemFingerprint: String): List<ExperienceRecord> {
        val rows = mutableListOf<ExperienceRecord>()
        readableDatabase.query("verified_experiences", arrayOf("id", "fingerprint", "environment", "solution", "verification", "evidence_sha256", "created_at"),
            "fingerprint = ?", arrayOf(problemFingerprint.take(256)), null, null, "created_at DESC").use { c ->
            while (c.moveToNext()) rows += ExperienceRecord(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getLong(6))
        }
        return rows
    }

    companion object {
        private val TASK_STATES = setOf("planned", "approved", "running", "partial", "succeeded", "failed", "cancelled")
    }
}
