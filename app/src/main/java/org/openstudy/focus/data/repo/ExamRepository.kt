package org.openstudy.focus.data.repo

import kotlinx.coroutines.flow.Flow
import org.openstudy.focus.data.db.Exam
import org.openstudy.focus.data.db.ExamDao

/** Local repository for the single exam countdown entry. */
class ExamRepository(private val exams: ExamDao) {

    fun observe(): Flow<Exam?> = exams.observe()

    suspend fun get(): Exam? = exams.get()

    suspend fun save(name: String, dateEpochDay: Long) {
        exams.upsert(Exam(name = name.trim(), dateEpochDay = dateEpochDay))
    }

    suspend fun clear() {
        exams.delete()
    }
}
