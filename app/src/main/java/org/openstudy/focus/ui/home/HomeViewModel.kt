package org.openstudy.focus.ui.home

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.openstudy.focus.OpenStudyApp
import org.openstudy.focus.data.db.Exam
import org.openstudy.focus.domain.ExamCountdown
import org.openstudy.focus.domain.SessionOutcome
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.domain.TimerMath
import org.openstudy.focus.util.AccessibilityStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Exam info shown on the home screen. */
data class ExamInfo(
    val name: String,
    val dateEpochDay: Long,
    val countdown: ExamCountdown,
)

/** Everything the home screen renders. */
data class HomeUiState(
    val status: SessionStatus = SessionStatus.IDLE,
    val remainingMillis: Long = 0L,
    val totalMillis: Long = 0L,
    val strict: Boolean = false,
    val exitRemainingMillis: Long = 0L,
    val exitActive: Boolean = false,
    val blockedCount: Int = 0,
    val accessibilityEnabled: Boolean = false,
    val selectedMinutes: Int = 25,
    val strictModePending: Boolean = false,
    val sessionOutcome: SessionOutcome? = null,
    val exam: ExamInfo? = null,
)

/**
 * Home screen state holder (MVVM). The timer's single source of truth is
 * [org.openstudy.focus.data.prefs.SessionStateStore] with an absolute end
 * time, so state survives process death; this VM only projects it.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as OpenStudyApp).container
    private val repo = container.sessionRepository
    private val examRepo = container.examRepository
    private val sessionStore = container.sessionStore
    private val settings = container.settingsStore

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var examCache: Exam? = null

    init {
        viewModelScope.launch {
            examRepo.observe().collect { exam ->
                examCache = exam
                updateExam(exam)
            }
        }
        refreshStatus()
        tick()
    }

    /** Cheap timer projection; call every ~500 ms while the screen is visible. */
    fun tick() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // Records completion/expiry at most once (idempotent), even when the
            // Accessibility Service observes it first.
            val snapshot = repo.finishIfDue(now)
            _state.update {
                it.copy(
                    status = snapshot.status,
                    remainingMillis = TimerMath.remainingMillis(snapshot, now),
                    totalMillis = snapshot.totalDurationMillis,
                    strict = snapshot.strict,
                    exitActive = snapshot.isExitCountdownActive,
                    exitRemainingMillis = TimerMath.exitCountdownRemainingMillis(snapshot, now),
                    sessionOutcome = snapshot.outcome,
                )
            }
        }
    }

    /**
     * Heavier refresh: call on init and whenever the app returns to the
     * foreground (reads Android settings, so not on every tick).
     */
    fun refreshStatus() {
        viewModelScope.launch {
            val enabled = AccessibilityStatus.isEnabled(getApplication())
            val blocked = sessionStore.snapshot().blockedPackages.size
            _state.update { it.copy(accessibilityEnabled = enabled, blockedCount = blocked) }
            // Re-project the timer too so returning from the background is exact.
            tick()
        }
    }

    // ---- Timer controls -------------------------------------------------

    fun selectMinutes(minutes: Int) {
        _state.update { it.copy(selectedMinutes = TimerMath.clampCustomMinutes(minutes)) }
    }

    fun setStrictModePending(enabled: Boolean) {
        _state.update { it.copy(strictModePending = enabled) }
    }

    fun startSession() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.startSession(
                now = now,
                durationMillis = TimerMath.minutesToMillis(_state.value.selectedMinutes),
                strict = _state.value.strictModePending,
                blockedPackages = sessionStore.snapshot().blockedPackages,
            )
            tick()
            refreshStatus()
        }
    }

    fun pause() {
        viewModelScope.launch {
            repo.pause(System.currentTimeMillis())
            tick()
        }
    }

    fun resume() {
        viewModelScope.launch {
            repo.resume(System.currentTimeMillis())
            tick()
        }
    }

    /** Normal-mode stop: records the session as INTERRUPTED immediately. */
    fun stopEarly() {
        viewModelScope.launch {
            repo.stopEarly(System.currentTimeMillis())
            tick()
        }
    }

    /** Strict Mode: starts the voluntary, cancellable 30-second exit countdown. */
    fun beginStrictExit() {
        viewModelScope.launch {
            repo.beginExitCountdown(System.currentTimeMillis())
            tick()
        }
    }

    fun cancelStrictExit() {
        viewModelScope.launch {
            repo.cancelExitCountdown()
            tick()
        }
    }

    fun dismissFinished() {
        viewModelScope.launch {
            repo.dismissFinished()
            tick()
            refreshStatus()
        }
    }

    // ---- Exam countdown -------------------------------------------------

    fun saveExam(name: String, dateEpochDay: Long) {
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            examRepo.save(name, dateEpochDay)
        }
    }

    fun clearExam() {
        viewModelScope.launch { examRepo.clear() }
    }

    private fun updateExam(exam: Exam?) {
        val info = exam?.let {
            val today = LocalDate.now(ZoneId.systemDefault())
            ExamInfo(
                name = it.name,
                dateEpochDay = it.dateEpochDay,
                countdown = ExamCountdown.classify(today, LocalDate.ofEpochDay(it.dateEpochDay)),
            )
        }
        _state.update { it.copy(exam = info) }
    }

    companion object {
        /** Used by tests/tools to compute "now" consistently (overridable). */
        fun nowEpochMillis(): Long = System.currentTimeMillis()

        fun localDateOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
            Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
    }
}
