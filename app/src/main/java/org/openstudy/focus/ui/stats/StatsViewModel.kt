package org.openstudy.focus.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.data.db.FocusSession
import org.openstudy.focus.domain.StreakStats
import java.time.LocalDate
import java.time.ZoneId

data class DayBar(
    val date: LocalDate,
    val millis: Long,
    val qualified: Boolean,
)

data class StatsUiState(
    val loading: Boolean = true,
    val weekTotalMillis: Long = 0L,
    val completedSessions: Int = 0,
    val streakDays: Int = 0,
    val dayBars: List<DayBar> = emptyList(),
    val qualifyingMinutes: Int = StreakStats.MIN_QUALIFYING_MINUTES,
)

/**
 * Statistics screen state. All numbers are computed from Room data by the
 * pure [StreakStats] domain object (timezone-aware, tested by unit tests).
 */
class StatsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OpenStudyApp).container
    private val dao = container.database.focusSessionDao()

    /** Look-back window: enough for the week chart plus the streak scan. */
    private val cutoffMillis: Long =
        System.currentTimeMillis() - StreakStats.MAX_STREAK_DAYS * 24L * 60L * 60L * 1000L

    val state: StateFlow<StatsUiState> = combine(
        dao.observeSince(cutoffMillis),
        dao.observeCompletedCount(),
    ) { sessions, completed ->
        buildState(sessions, completed)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(),
    )

    private fun buildState(sessions: List<FocusSession>, completed: Int): StatsUiState {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dayTotals = StreakStats.dayTotalsForWeek(sessions, zone, today)
        return StatsUiState(
            loading = false,
            weekTotalMillis = StreakStats.weekTotalMillis(sessions, zone, today),
            completedSessions = completed,
            streakDays = StreakStats.streakDays(sessions, zone, today),
            dayBars = dayTotals.map { (date, millis) ->
                DayBar(date = date, millis = millis, qualified = StreakStats.qualifies(millis))
            },
        )
    }
}
