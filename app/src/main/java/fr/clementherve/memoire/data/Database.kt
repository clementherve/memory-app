package fr.clementherve.memoire.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.serialization.Serializable

/** Scheduling state of a card that has been seen at least once. Days are local epoch days. */
@Serializable
data class CardState(
    val cardId: String,
    val packId: String,
    val stability: Double,
    val difficulty: Double,
    val dueDay: Long,
    val lastReviewDay: Long,
    val reps: Int,
    val lapses: Int,
)

@Serializable
data class ReviewLog(
    val cardId: String,
    val packId: String,
    val day: Long,
    val timestamp: Long,
    /** FSRS rating, 1 (Again) to 4 (Easy). */
    val rating: Int,
    val correct: Boolean,
    /** True for the first ever review of the card. */
    val isNew: Boolean,
    /** True when the answer was typed, false for multiple choice. */
    val typed: Boolean,
    val responseMs: Long,
)

/** Result of a working-memory or episodic-memory exercise. */
@Serializable
data class ExerciseResult(
    val exercise: String,
    val day: Long,
    val timestamp: Long,
    /** Main score: span reached, or proportion of words recalled. */
    val score: Double,
    val details: String = "",
)

@Serializable
data class SessionLog(
    val day: Long,
    val startedAt: Long,
    val durationMs: Long,
    val plannedMinutes: Int,
    val reviews: Int,
)

class Database(context: Context) : SQLiteOpenHelper(context, "memoire.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE card_state (
                card_id TEXT PRIMARY KEY, pack_id TEXT NOT NULL, stability REAL NOT NULL,
                difficulty REAL NOT NULL, due_day INTEGER NOT NULL, last_review_day INTEGER NOT NULL,
                reps INTEGER NOT NULL, lapses INTEGER NOT NULL)""",
        )
        db.execSQL("CREATE INDEX card_state_due ON card_state(due_day)")
        db.execSQL(
            """CREATE TABLE review_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT, card_id TEXT NOT NULL, pack_id TEXT NOT NULL,
                day INTEGER NOT NULL, timestamp INTEGER NOT NULL, rating INTEGER NOT NULL,
                correct INTEGER NOT NULL, is_new INTEGER NOT NULL, typed INTEGER NOT NULL,
                response_ms INTEGER NOT NULL)""",
        )
        db.execSQL("CREATE INDEX review_log_day ON review_log(day)")
        db.execSQL(
            """CREATE TABLE exercise_result (
                id INTEGER PRIMARY KEY AUTOINCREMENT, exercise TEXT NOT NULL, day INTEGER NOT NULL,
                timestamp INTEGER NOT NULL, score REAL NOT NULL, details TEXT NOT NULL)""",
        )
        db.execSQL(
            """CREATE TABLE session_log (
                id INTEGER PRIMARY KEY AUTOINCREMENT, day INTEGER NOT NULL, started_at INTEGER NOT NULL,
                duration_ms INTEGER NOT NULL, planned_minutes INTEGER NOT NULL, reviews INTEGER NOT NULL)""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future schema changes go here, one step per version, never dropping user data.
    }

    // ---- card states ----

    fun cardStates(): List<CardState> =
        readableDatabase.rawQuery("SELECT * FROM card_state", null).use { c -> c.map { it.toCardState() } }

    fun saveCardState(s: CardState) {
        writableDatabase.insertWithOnConflict("card_state", null, s.toValues(), SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun resetPack(packId: String) {
        writableDatabase.transaction {
            delete("card_state", "pack_id = ?", arrayOf(packId))
            delete("review_log", "pack_id = ?", arrayOf(packId))
        }
    }

    // ---- logs ----

    fun addReview(r: ReviewLog) {
        writableDatabase.insert("review_log", null, r.toValues())
    }

    fun reviews(sinceDay: Long = Long.MIN_VALUE): List<ReviewLog> =
        readableDatabase.rawQuery(
            "SELECT * FROM review_log WHERE day >= ? ORDER BY timestamp",
            arrayOf(sinceDay.toString()),
        ).use { c -> c.map { it.toReview() } }

    fun addExercise(e: ExerciseResult) {
        writableDatabase.insert("exercise_result", null, e.toValues())
    }

    fun exercises(): List<ExerciseResult> =
        readableDatabase.rawQuery("SELECT * FROM exercise_result ORDER BY timestamp", null)
            .use { c -> c.map { it.toExercise() } }

    fun addSession(s: SessionLog) {
        writableDatabase.insert("session_log", null, s.toValues())
    }

    fun sessions(): List<SessionLog> =
        readableDatabase.rawQuery("SELECT * FROM session_log ORDER BY started_at", null)
            .use { c -> c.map { it.toSession() } }

    /** Replaces every table's content, used when restoring a backup. */
    fun replaceAll(
        states: List<CardState>,
        reviews: List<ReviewLog>,
        exercises: List<ExerciseResult>,
        sessions: List<SessionLog>,
    ) {
        writableDatabase.transaction {
            listOf("card_state", "review_log", "exercise_result", "session_log").forEach { delete(it, null, null) }
            states.forEach { insert("card_state", null, it.toValues()) }
            reviews.forEach { insert("review_log", null, it.toValues()) }
            exercises.forEach { insert("exercise_result", null, it.toValues()) }
            sessions.forEach { insert("session_log", null, it.toValues()) }
        }
    }

    // ---- mapping ----

    private inline fun SQLiteDatabase.transaction(block: SQLiteDatabase.() -> Unit) {
        beginTransaction()
        try {
            block()
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    private inline fun <T> Cursor.map(transform: (Cursor) -> T): List<T> {
        val out = ArrayList<T>(count)
        while (moveToNext()) out += transform(this)
        return out
    }

    private fun Cursor.str(name: String) = getString(getColumnIndexOrThrow(name))
    private fun Cursor.long(name: String) = getLong(getColumnIndexOrThrow(name))
    private fun Cursor.int(name: String) = getInt(getColumnIndexOrThrow(name))
    private fun Cursor.double(name: String) = getDouble(getColumnIndexOrThrow(name))

    private fun Cursor.toCardState() = CardState(
        str("card_id"), str("pack_id"), double("stability"), double("difficulty"),
        long("due_day"), long("last_review_day"), int("reps"), int("lapses"),
    )

    private fun CardState.toValues() = ContentValues().apply {
        put("card_id", cardId); put("pack_id", packId); put("stability", stability)
        put("difficulty", difficulty); put("due_day", dueDay); put("last_review_day", lastReviewDay)
        put("reps", reps); put("lapses", lapses)
    }

    private fun Cursor.toReview() = ReviewLog(
        str("card_id"), str("pack_id"), long("day"), long("timestamp"), int("rating"),
        int("correct") == 1, int("is_new") == 1, int("typed") == 1, long("response_ms"),
    )

    private fun ReviewLog.toValues() = ContentValues().apply {
        put("card_id", cardId); put("pack_id", packId); put("day", day); put("timestamp", timestamp)
        put("rating", rating); put("correct", if (correct) 1 else 0); put("is_new", if (isNew) 1 else 0)
        put("typed", if (typed) 1 else 0); put("response_ms", responseMs)
    }

    private fun Cursor.toExercise() =
        ExerciseResult(str("exercise"), long("day"), long("timestamp"), double("score"), str("details"))

    private fun ExerciseResult.toValues() = ContentValues().apply {
        put("exercise", exercise); put("day", day); put("timestamp", timestamp)
        put("score", score); put("details", details)
    }

    private fun Cursor.toSession() =
        SessionLog(long("day"), long("started_at"), long("duration_ms"), int("planned_minutes"), int("reviews"))

    private fun SessionLog.toValues() = ContentValues().apply {
        put("day", day); put("started_at", startedAt); put("duration_ms", durationMs)
        put("planned_minutes", plannedMinutes); put("reviews", reviews)
    }
}
