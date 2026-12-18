package org.openstudy.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstudy.focus.domain.SessionSnapshot
import org.openstudy.focus.domain.SessionStatus
import org.openstudy.focus.domain.TimerMath

/** Timer calculations: formatting, remaining time, expiry and exit countdown. */
class TimerMathTest {

    // ---- formatting -----------------------------------------------------

    @Test
    fun format_underOneHour_isMMSS() {
        assertEquals("00:00", TimerMath.format(0))
        assertEquals("25:00", TimerMath.format(25 * 60_000L))
        assertEquals("45:00", TimerMath.format(45 * 60_000L))
        assertEquals("01:05", TimerMath.format(65_000L))
    }

    @Test
    fun format_oneHourOrMore_isHMMSS() {
        assertEquals("1:00:00", TimerMath.format(60 * 60_000L))
        assertEquals("1:30:00", TimerMath.format(90 * 60_000L))
        assertEquals("2:00:00", TimerMath.format(2 * 60 * 60_000L))
        assertEquals("1:01:01", TimerMath.format(3_661_000L))
    }

    @Test
    fun format_negativeInput_clampsToZero() {
        assertEquals("00:00", TimerMath.format(-1_234L))
    }

    // ---- remaining / elapsed -------------------------------------------

    @Test
    fun remaining_running_usesAbsoluteEndTime() {
        val snapshot = runningSnapshot(endEpoch = 1_000_000L)
        assertEquals(400_000L, TimerMath.remainingMillis(snapshot, now = 600_000L))
        // After the end time it clamps at zero.
        assertEquals(0L, TimerMath.remainingMillis(snapshot, now = 1_500_000L))
    }

    @Test
    fun remaining_paused_usesStoredRemaining() {
        val snapshot = SessionSnapshot(
            status = SessionStatus.PAUSED,
            totalDurationMillis = 1_500_000L,
            pausedRemainingMillis = 600_000L,
        )
        assertEquals(600_000L, TimerMath.remainingMillis(snapshot, now = 999_999L))
        assertEquals(600_000L, TimerMath.remainingMillis(snapshot, now = 12_000L))
    }

    @Test
    fun remaining_idleAndFinished_isZero() {
        assertEquals(0L, TimerMath.remainingMillis(SessionSnapshot(), now = 10L))
        assertEquals(
            0L,
            TimerMath.remainingMillis(
                SessionSnapshot(status = SessionStatus.FINISHED, totalDurationMillis = 5L),
                now = 10L,
            ),
        )
    }

    @Test
    fun elapsed_excludesPausedTime() {
        // Planned 25 min; paused with 10 min left -> 15 min elapsed.
        val paused = SessionSnapshot(
            status = SessionStatus.PAUSED,
            totalDurationMillis = 25 * 60_000L,
            pausedRemainingMillis = 10 * 60_000L,
        )
        assertEquals(15 * 60_000L, TimerMath.elapsedMillis(paused, now = 123L))
    }

    // ---- expiry / strict exit countdown --------------------------------

    @Test
    fun isExpired_onlyWhileRunningAtOrPastEndTime() {
        val snapshot = runningSnapshot(endEpoch = 1_000L)
        assertFalse(TimerMath.isExpired(snapshot, now = 999L))
        assertTrue(TimerMath.isExpired(snapshot, now = 1_000L))
        assertTrue(TimerMath.isExpired(snapshot, now = 1_001L))
        // Paused sessions never "expire" via the clock.
        val paused = snapshot.copy(status = SessionStatus.PAUSED, endEpochMillis = 0L)
        assertFalse(TimerMath.isExpired(paused, now = 999_999L))
    }

    @Test
    fun exitCountdown_remainingAndDue() {
        val snapshot = SessionSnapshot(
            status = SessionStatus.RUNNING,
            totalDurationMillis = 1_500_000L,
            endEpochMillis = 1_500_000L,
            strict = true,
            exitCountdownEndAt = 1_030_000L,
        )
        assertEquals(30_000L, TimerMath.exitCountdownRemainingMillis(snapshot, now = 1_000_000L))
        assertEquals(0L, TimerMath.exitCountdownRemainingMillis(snapshot, now = 1_035_000L))
        assertFalse(TimerMath.isExitCountdownDue(snapshot, now = 1_029_999L))
        assertTrue(TimerMath.isExitCountdownDue(snapshot, now = 1_030_000L))
    }

    @Test
    fun exitCountdown_noneWhenZero() {
        val snapshot = SessionSnapshot(status = SessionStatus.RUNNING, endEpochMillis = 500L)
        assertEquals(0L, TimerMath.exitCountdownRemainingMillis(snapshot, now = 100L))
        assertFalse(TimerMath.isExitCountdownDue(snapshot, now = 999_999L))
    }

    // ---- custom duration clamping --------------------------------------

    @Test
    fun clampCustomMinutes_staysWithin1And180() {
        assertEquals(1, TimerMath.clampCustomMinutes(0))
        assertEquals(1, TimerMath.clampCustomMinutes(-42))
        assertEquals(90, TimerMath.clampCustomMinutes(90))
        assertEquals(180, TimerMath.clampCustomMinutes(500))
    }

    @Test
    fun minutesToMillis_convertsAndClamps() {
        assertEquals(25 * 60_000L, TimerMath.minutesToMillis(25))
        assertEquals(180 * 60_000L, TimerMath.minutesToMillis(999))
    }

    private fun runningSnapshot(endEpoch: Long) = SessionSnapshot(
        status = SessionStatus.RUNNING,
        totalDurationMillis = 600_000L,
        endEpochMillis = endEpoch,
    )
}
