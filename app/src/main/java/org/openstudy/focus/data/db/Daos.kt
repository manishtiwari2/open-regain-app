package org.openstudy.focus.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {

    /**
     * Inserts a session, ignoring duplicates. Combined with the session store's
     * `recorded` flag this guarantees a session is recorded at most once, even
     * when completion is observed by both the UI and the Accessibility Service.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: FocusSession)

    /** All sessions started at or after [fromEpochMillis], oldest first. */
    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :fromEpochMillis ORDER BY startedAt ASC")
    suspend fun since(fromEpochMillis: Long): List<FocusSession>

    /** Reactive variant of [since] for the statistics screen. */
    @Query("SELECT * FROM focus_sessions WHERE startedAt >= :fromEpochMillis ORDER BY startedAt ASC")
    fun observeSince(fromEpochMillis: Long): Flow<List<FocusSession>>

    /** All-time count of completed sessions. */
    @Query("SELECT COUNT(*) FROM focus_sessions WHERE status = 'COMPLETED'")
    fun observeCompletedCount(): Flow<Int>

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface ExamDao {

    @Query("SELECT * FROM exam WHERE id = 1")
    fun observe(): Flow<Exam?>

    @Query("SELECT * FROM exam WHERE id = 1")
    suspend fun get(): Exam?

    @Upsert
    suspend fun upsert(exam: Exam)

    @Query("DELETE FROM exam")
    suspend fun delete()
}
