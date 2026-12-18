package org.openstudy.focus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Local-only database. No data ever leaves the device: the app declares no
 * INTERNET permission and performs no networking.
 */
@Database(
    entities = [FocusSession::class, Exam::class],
    version = 1,
    exportSchema = false,
)
abstract class FocusDatabase : RoomDatabase() {

    abstract fun focusSessionDao(): FocusSessionDao

    abstract fun examDao(): ExamDao

    companion object {
        @Volatile
        private var instance: FocusDatabase? = null

        fun get(context: Context): FocusDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    "open-study-focus.db",
                ).build().also { instance = it }
            }
    }
}
