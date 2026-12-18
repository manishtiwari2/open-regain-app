package org.openstudy.focus.domain

import java.util.Locale
import kotlin.math.max

/**
 * Pure timer calculations. Every function takes an explicit `now` timestamp so
 * the logic is deterministic and unit-testable without an Android device.
 */
object TimerMath {

    /** Strict Mode early-exit delay: a visible, cancellable 30 second countdown. */
    const val STRICT_EXIT_DELAY_MILLIS = 30_000L

    const val MIN_CUSTOM_MINUTES = 1
    const val MAX_CUSTOM_MINUTES = 180

    /** Preset durations offered before a session starts, in minutes. */
    val PRESET_MINUTES = listOf(25, 50, 90)

    /**
     * Formats a duration as `MM:SS` below one hour and `H:MM:SS` above it.
     * Negative input is clamped to zero.
     */
    fun format(remainingMillis: Long): String {
        val totalSeconds = max(0L, remainingMillis) / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        // Locale.ROOT: countdown digits must stay Latin in every locale.
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    /** Milliseconds left in the session at [now]; zero when idle or finished. */
    fun remainingMillis(snapshot: SessionSnapshot, now: Long): Long = when (snapshot.status) {
        SessionStatus.RUNNING -> max(0L, snapshot.endEpochMillis - now)
        SessionStatus.PAUSED -> max(0L, snapshot.pausedRemainingMillis)
        SessionStatus.FINISHED -> 0L
        SessionStatus.IDLE -> 0L
    }

    /** Milliseconds of focus recorded so far (excludes paused time). */
    fun elapsedMillis(snapshot: SessionSnapshot, now: Long): Long {
        if (snapshot.status == SessionStatus.IDLE) return 0L
        if (snapshot.status == SessionStatus.FINISHED) return snapshot.totalDurationMillis
        return (snapshot.totalDurationMillis - remainingMillis(snapshot, now)).coerceAtLeast(0L)
    }

    /** True when a RUNNING session has reached (or passed) its absolute end time. */
    fun isExpired(snapshot: SessionSnapshot, now: Long): Boolean =
        snapshot.status == SessionStatus.RUNNING && now >= snapshot.endEpochMillis

    /** Milliseconds left in a Strict Mode early-exit countdown (0 when none). */
    fun exitCountdownRemainingMillis(snapshot: SessionSnapshot, now: Long): Long {
        if (snapshot.exitCountdownEndAt <= 0L) return 0L
        return max(0L, snapshot.exitCountdownEndAt - now)
    }

    /** True when a Strict Mode early-exit countdown has elapsed. */
    fun isExitCountdownDue(snapshot: SessionSnapshot, now: Long): Boolean =
        snapshot.exitCountdownEndAt > 0L && now >= snapshot.exitCountdownEndAt

    /** Clamps a requested custom duration (minutes) into the supported range. */
    fun clampCustomMinutes(minutes: Int): Int = minutes.coerceIn(MIN_CUSTOM_MINUTES, MAX_CUSTOM_MINUTES)

    fun minutesToMillis(minutes: Int): Long = clampCustomMinutes(minutes) * 60_000L
}
