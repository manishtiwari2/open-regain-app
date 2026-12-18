package org.openstudy.focus

import android.app.Application
import android.content.Context
import org.openstudy.focus.data.db.FocusDatabase
import org.openstudy.focus.data.prefs.SessionStateStore
import org.openstudy.focus.data.prefs.SettingsStore
import org.openstudy.focus.data.repo.ExamRepository
import org.openstudy.focus.data.repo.SessionRepository

/**
 * Manual dependency container. Deliberately simple (no Hilt/Dagger) so the
 * project stays beginner-friendly and build times stay short.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: FocusDatabase = FocusDatabase.get(appContext)
    val sessionStore = SessionStateStore(appContext)
    val settingsStore = SettingsStore(appContext)
    val sessionRepository = SessionRepository(sessionStore, database.focusSessionDao())
    val examRepository = ExamRepository(database.examDao())
}

class OpenStudyApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
