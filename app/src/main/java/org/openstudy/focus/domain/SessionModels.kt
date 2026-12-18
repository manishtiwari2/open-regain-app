package org.openstudy.focus.domain

/**
 * Lifecycle of a focus session. This is the single source of truth used by the
 * UI, the repositories and the Accessibility Service.
 */
enum class SessionStatus {
    /** No session is stored. */
    IDLE,

    /** A session is running; the end time is an absolute epoch-millis timestamp. */
    RUNNING,

    /** A normal-mode session is paused; remaining time is stored explicitly. */
    PAUSED,

    /** The session ended (completed or interrupted) and is waiting to be dismissed. */
    FINISHED,
}

/** How a session ended. Recorded at most once per session. */
enum class SessionOutcome {
    /** The full planned duration elapsed. */
    COMPLETED,

    /** The user stopped early or a Strict Mode exit countdown elapsed. */
    INTERRUPTED,
}

/**
 * Immutable, platform-free snapshot of the active (or last) session.
 *
 * The Accessibility Service reads this synchronously; it must never perform
 * database work on the main thread, so all values needed for blocking live here.
 */
data class SessionSnapshot(
    val sessionId: Long = NO_SESSION,
    val status: SessionStatus = SessionStatus.IDLE,
    /** Epoch millis when the session started. */
    val startedAt: Long = 0L,
    /** Planned total duration in millis. */
    val totalDurationMillis: Long = 0L,
    /** Absolute epoch millis at which a RUNNING session ends. */
    val endEpochMillis: Long = 0L,
    /** Remaining millis while PAUSED. */
    val pausedRemainingMillis: Long = 0L,
    /** Strict Mode sessions cannot be paused. */
    val strict: Boolean = false,
    /** Package names the user chose to block during this session. */
    val blockedPackages: Set<String> = emptySet(),
    /** Absolute epoch millis when a Strict Mode early-exit countdown ends (0 = none). */
    val exitCountdownEndAt: Long = 0L,
    /** Epoch millis when the session was finished (0 = not finished). */
    val finishedAt: Long = 0L,
    /** Outcome once finished, otherwise null. */
    val outcome: SessionOutcome? = null,
    /** True once the session row has been written to the database. */
    val recorded: Boolean = false,
) {
    /** Whether the blocker should currently enforce this session. */
    val isBlockingActive: Boolean
        get() = status == SessionStatus.RUNNING || status == SessionStatus.PAUSED

    /** True while a Strict Mode early-exit countdown is running. */
    val isExitCountdownActive: Boolean
        get() = exitCountdownEndAt > 0L

    companion object {
        const val NO_SESSION = -1L
    }
}
