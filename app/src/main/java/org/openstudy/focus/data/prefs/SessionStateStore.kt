package org.openstudy.focus.data.prefs

import android.content.Context
import android.content.SharedPreferences
import org.openstudy.focus.domain.SessionOutcome
import org.openstudy.focus.domain.SessionSnapshot
import org.openstudy.focus.domain.SessionStatus

/**
 * Small synchronous local state store for the active focus session.
 *
 * The Accessibility Service reads this on its event handler thread, so it must
 * stay synchronous and allocation-light: SharedPreferences keeps its values in
 * memory after the first load, and every read here happens under the store's
 * monitor. No database access happens through this class.
 *
 * Session transitions are written with `commit()` (instead of `apply()`) so the
 * state is on disk before the method returns — this is what makes the session
 * survive process death reliably.
 */
class SessionStateStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Reads a consistent snapshot of the stored session. Cheap: memory only. */
    @Synchronized
    fun snapshot(): SessionSnapshot {
        val status = prefs.getString(KEY_STATUS, SessionStatus.IDLE.name)
            ?.let { name -> SessionStatus.entries.firstOrNull { it.name == name } }
            ?: SessionStatus.IDLE
        val outcome = prefs.getString(KEY_OUTCOME, null)?.let { name ->
            SessionOutcome.entries.firstOrNull { it.name == name }
        }
        return SessionSnapshot(
            sessionId = prefs.getLong(KEY_SESSION_ID, SessionSnapshot.NO_SESSION),
            status = status,
            startedAt = prefs.getLong(KEY_STARTED_AT, 0L),
            totalDurationMillis = prefs.getLong(KEY_TOTAL_DURATION, 0L),
            endEpochMillis = prefs.getLong(KEY_END_AT, 0L),
            pausedRemainingMillis = prefs.getLong(KEY_PAUSED_REMAINING, 0L),
            strict = prefs.getBoolean(KEY_STRICT, false),
            blockedPackages = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet()
                ?: emptySet(),
            exitCountdownEndAt = prefs.getLong(KEY_EXIT_COUNTDOWN_END_AT, 0L),
            finishedAt = prefs.getLong(KEY_FINISHED_AT, 0L),
            outcome = outcome,
            recorded = prefs.getBoolean(KEY_RECORDED, false),
        )
    }

    /** Starts a fresh session, replacing any previous state. */
    @Synchronized
    fun startSession(
        sessionId: Long,
        now: Long,
        totalDurationMillis: Long,
        strict: Boolean,
        blockedPackages: Set<String>,
    ): SessionSnapshot = write {
        putLong(KEY_SESSION_ID, sessionId)
        putString(KEY_STATUS, SessionStatus.RUNNING.name)
        putLong(KEY_STARTED_AT, now)
        putLong(KEY_TOTAL_DURATION, totalDurationMillis)
        putLong(KEY_END_AT, now + totalDurationMillis)
        putLong(KEY_PAUSED_REMAINING, 0L)
        putBoolean(KEY_STRICT, strict)
        putStringSet(KEY_BLOCKED_PACKAGES, blockedPackages)
        putLong(KEY_EXIT_COUNTDOWN_END_AT, 0L)
        putLong(KEY_FINISHED_AT, 0L)
        putString(KEY_OUTCOME, null)
        putBoolean(KEY_RECORDED, false)
    }

    /** Pauses a normal-mode session (Strict Mode sessions are never paused). */
    @Synchronized
    fun pause(now: Long): SessionSnapshot {
        val current = snapshot()
        if (current.status != SessionStatus.RUNNING || current.strict) return current
        val remaining = (current.endEpochMillis - now).coerceAtLeast(0L)
        return write {
            putString(KEY_STATUS, SessionStatus.PAUSED.name)
            putLong(KEY_PAUSED_REMAINING, remaining)
            putLong(KEY_END_AT, 0L)
            putLong(KEY_EXIT_COUNTDOWN_END_AT, 0L)
        }
    }

    /** Resumes a paused session by rebuilding the absolute end time. */
    @Synchronized
    fun resume(now: Long): SessionSnapshot {
        val current = snapshot()
        if (current.status != SessionStatus.PAUSED) return current
        return write {
            putString(KEY_STATUS, SessionStatus.RUNNING.name)
            putLong(KEY_END_AT, now + current.pausedRemainingMillis)
            putLong(KEY_PAUSED_REMAINING, 0L)
        }
    }

    /**
     * Starts the voluntary Strict Mode early-exit countdown. Only valid while
     * RUNNING; apps stay blocked until the countdown ends or is cancelled.
     */
    @Synchronized
    fun beginExitCountdown(now: Long, delayMillis: Long): SessionSnapshot {
        val current = snapshot()
        if (current.status != SessionStatus.RUNNING) return current
        return write { putLong(KEY_EXIT_COUNTDOWN_END_AT, now + delayMillis) }
    }

    @Synchronized
    fun cancelExitCountdown(): SessionSnapshot {
        if (snapshot().exitCountdownEndAt == 0L) return snapshot()
        return write { putLong(KEY_EXIT_COUNTDOWN_END_AT, 0L) }
    }

    /**
     * Marks the session FINISHED with [outcome]. Idempotent: only the first
     * call for a RUNNING/PAUSED session changes anything, so a session is
     * recorded at most even when observed from multiple places.
     */
    @Synchronized
    fun markFinished(now: Long, outcome: SessionOutcome): SessionSnapshot {
        val current = snapshot()
        if (current.status != SessionStatus.RUNNING && current.status != SessionStatus.PAUSED) {
            return current
        }
        return write {
            putString(KEY_STATUS, SessionStatus.FINISHED.name)
            putLong(KEY_FINISHED_AT, now)
            putString(KEY_OUTCOME, outcome.name)
            putBoolean(KEY_RECORDED, true)
            putLong(KEY_END_AT, 0L)
            putLong(KEY_PAUSED_REMAINING, 0L)
            putLong(KEY_EXIT_COUNTDOWN_END_AT, 0L)
        }
    }

    /** Clears the finished/idle session state (after the user dismisses it). */
    @Synchronized
    fun clearSession(): SessionSnapshot = write {
        putString(KEY_STATUS, SessionStatus.IDLE.name)
        putLong(KEY_SESSION_ID, SessionSnapshot.NO_SESSION)
        putLong(KEY_STARTED_AT, 0L)
        putLong(KEY_TOTAL_DURATION, 0L)
        putLong(KEY_END_AT, 0L)
        putLong(KEY_PAUSED_REMAINING, 0L)
        putBoolean(KEY_STRICT, false)
        putLong(KEY_EXIT_COUNTDOWN_END_AT, 0L)
        putLong(KEY_FINISHED_AT, 0L)
        putString(KEY_OUTCOME, null)
        putBoolean(KEY_RECORDED, false)
        // NOTE: blocked package selection is intentionally kept; it is a
        // preference, not session state.
    }

    /** Updates the user's blocked-app selection (kept across sessions). */
    @Synchronized
    fun setBlockedPackages(packages: Set<String>) {
        write { putStringSet(KEY_BLOCKED_PACKAGES, packages) }
    }

    private inline fun write(block: SharedPreferences.Editor.() -> Unit): SessionSnapshot {
        val editor = prefs.edit()
        editor.block()
        editor.commit() // durability first: state must survive process death
        return snapshot()
    }

    companion object {
        private const val PREFS_NAME = "session_state"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_STATUS = "status"
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_TOTAL_DURATION = "total_duration"
        private const val KEY_END_AT = "end_at"
        private const val KEY_PAUSED_REMAINING = "paused_remaining"
        private const val KEY_STRICT = "strict"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_EXIT_COUNTDOWN_END_AT = "exit_countdown_end_at"
        private const val KEY_FINISHED_AT = "finished_at"
        private const val KEY_OUTCOME = "outcome"
        private const val KEY_RECORDED = "recorded"
    }
}
