package org.openstudy.focus.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One recorded focus session. Written at most once per session (the primary
 * key is the session id, and inserts use `OnConflictStrategy.IGNORE`).
 */
@Entity(tableName = "focus_sessions")
data class FocusSession(
    /** Unique session id (epoch millis of session start). */
    @PrimaryKey val id: Long,
    /** Epoch millis when the session started. */
    val startedAt: Long,
    /** Epoch millis when the session ended. */
    val endedAt: Long,
    /** Focused time recorded for this session (paused time excluded). */
    val durationMillis: Long,
    /** [org.openstudy.focus.domain.SessionOutcome] name: COMPLETED or INTERRUPTED. */
    val status: String,
    /** Whether the session ran in Strict Mode. */
    val strict: Boolean,
)

/** Single-row table holding the user's exam (at most one exam at a time). */
@Entity(tableName = "exam")
data class Exam(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val name: String,
    /** Epoch day of the exam date (date only, no time). */
    val dateEpochDay: Long,
) {
    companion object {
        const val SINGLE_ROW_ID = 1
    }
}
