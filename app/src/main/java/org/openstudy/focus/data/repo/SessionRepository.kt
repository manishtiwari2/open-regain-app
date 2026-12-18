package org.openstudy.focus.data.repo

import org.openstudy.focus.data.db.FocusSession
import org.openstudy.focus.data.db.FocusSessionDao
import org.openstudy.focus.data.prefs.SessionStateStore
import org.openstudy.focus.domain.SessionOutcome
import org.openstudy.focus.domain.SessionSnapshot
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.domain.TimerMath

/**
 * Single source of truth for starting, finishing and recording sessions.
 *
 * The Room insert uses `OnConflictStrategy.IGNORE` with the session id as the
 * primary key, and [SessionStateStore.markFinished] is idempotent — together
 * they guarantee a session is recorded **at most once**, even when completion
 * is observed concurrently by the UI ticker and the Accessibility Service,
 * or after process death and restart.
 */
class SessionRepository(
    private val store: SessionStateStore,
    private val sessions: FocusSessionDao,
) {

    val stateStore: SessionStateStore get() = store

    fun snapshot(): SessionSnapshot = store.snapshot()

    /** Starts a new session with an absolute end time (survives process death). */
    fun startSession(
        now: Long,
        durationMillis: Long,
        strict: Boolean,
        blockedPackages: Set<String>,
    ): SessionSnapshot =
        store.startSession(
            sessionId = now,
            now = now,
            totalDurationMillis = durationMillis,
            strict = strict,
            blockedPackages = blockedPackages,
        )

    fun pause(now: Long): SessionSnapshot = store.pause(now)

    fun resume(now: Long): SessionSnapshot = store.resume(now)

    fun beginExitCountdown(now: Long, delayMillis: Long = TimerMath.STRICT_EXIT_DELAY_MILLIS): SessionSnapshot =
        store.beginExitCountdown(now, delayMillis)

    fun cancelExitCountdown(): SessionSnapshot = store.cancelExitCountdown()

    /** User pressed stop (normal mode, or cancelling nothing): record now. */
    suspend fun stopEarly(now: Long): SessionSnapshot {
        val current = store.snapshot()
        if (current.status != SessionStatus.RUNNING && current.status != SessionStatus.PAUSED) {
            return current
        }
        return finish(current, now, SessionOutcome.INTERRUPTED)
    }

    /**
     * Called periodically from the UI ticker and from the Accessibility Service.
     * Finishes and records the session when its end time or a Strict Mode
     * exit countdown has passed; otherwise returns the current snapshot.
     */
    suspend fun finishIfDue(now: Long): SessionSnapshot {
        val current = store.snapshot()
        return when {
            current.status == SessionStatus.RUNNING && TimerMath.isExitCountdownDue(current, now) ->
                finish(current, now, SessionOutcome.INTERRUPTED)

            TimerMath.isExpired(current, now) ->
                finish(current, now, SessionOutcome.COMPLETED)

            else -> current
        }
    }

    /** Dismisses a finished session so the timer returns to idle. */
    fun dismissFinished(): SessionSnapshot = store.clearSession()

    private suspend fun finish(
        current: SessionSnapshot,
        now: Long,
        outcome: SessionOutcome,
    ): SessionSnapshot {
        // Focused time excludes paused time: remaining is computed against the
        // absolute end time (which was pushed forward by any pause).
        val remaining = TimerMath.remainingMillis(current, now)
        val focused = (current.totalDurationMillis - remaining).coerceIn(
            0L,
            current.totalDurationMillis,
        )
        val record = FocusSession(
            id = current.sessionId,
            startedAt = current.startedAt,
            endedAt = now,
            durationMillis = if (outcome == SessionOutcome.COMPLETED) {
                current.totalDurationMillis
            } else {
                focused
            },
            status = outcome.name,
            strict = current.strict,
        )
        sessions.insert(record) // ignored if it already exists -> at most once
        return store.markFinished(now, outcome)
    }
}
