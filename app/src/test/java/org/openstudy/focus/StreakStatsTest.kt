package org.openstudy.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstudy.focus.data.db.FocusSession
import org.openstudy.focus.domain.SessionOutcome
import org.openstudy.focus.domain.StreakStats
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Streak and statistics logic.
 *
 * Rule under test: a calendar day (device timezone, Asia/Kolkata here) qualifies
 * at >= 25 minutes of recorded focus time; streaks walk backwards from today
 * (or from yesterday when today is not finished yet).
 */
class StreakStatsTest {

    private val zone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val today: LocalDate = LocalDate.of(2026, 12, 17) // a Thursday

    private var nextId = 1L

    private fun session(
        day: LocalDate,
        hour: Int = 10,
        minute: Int = 0,
        durationMillis: Long,
        status: String = SessionOutcome.COMPLETED.name,
        strict: Boolean = false,
    ): FocusSession {
        val start = LocalDateTime.of(day, java.time.LocalTime.of(hour, minute))
            .atZone(zone).toInstant().toEpochMilli()
        return FocusSession(
            id = nextId++,
            startedAt = start,
            endedAt = start + durationMillis,
            durationMillis = durationMillis,
            status = status,
            strict = strict,
        )
    }

    private val minute = 60_000L
    private val fullSession = 25 * minute

    // ---- week window ----------------------------------------------------

    @Test
    fun weekStart_isMonday() {
        // 2026-12-17 is a Thursday; its week starts Monday 2026-12-14.
        assertEquals(LocalDate.of(2026, 12, 14), StreakStats.weekStart(today))
        // A Monday returns itself.
        assertEquals(LocalDate.of(2026, 12, 14), StreakStats.weekStart(LocalDate.of(2026, 12, 14)))
        // A Sunday belongs to the week that started on the previous Monday.
        assertEquals(LocalDate.of(2026, 12, 14), StreakStats.weekStart(LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun weekTotal_sumsOnlyCurrentWeekSessions() {
        val sessions = listOf(
            session(today.minusDays(1), durationMillis = fullSession),        // Wed, in week
            session(today, durationMillis = 40 * minute),                     // Thu, in week
            session(today.minusDays(10), durationMillis = fullSession),       // last week
        )
        val total = StreakStats.weekTotalMillis(sessions, zone, today)
        assertEquals(fullSession + 40 * minute, total)
    }

    @Test
    fun dayTotalsForWeek_returnsSevenDaysMondayToSunday() {
        val sessions = listOf(
            session(LocalDate.of(2026, 12, 14), durationMillis = 30 * minute), // Mon
            session(today, durationMillis = 50 * minute),                      // Thu
        )
        val bars = StreakStats.dayTotalsForWeek(sessions, zone, today)
        assertEquals(7, bars.size)
        assertEquals(LocalDate.of(2026, 12, 14), bars[0].first)
        assertEquals(LocalDate.of(2026, 12, 20), bars[6].first)
        assertEquals(30 * minute, bars[0].second)
        assertEquals(50 * minute, bars[3].second)
        assertEquals(0L, bars[1].second) // Tuesday has nothing
    }

    // ---- threshold ------------------------------------------------------

    @Test
    fun qualifies_atLeast25Minutes() {
        assertTrue(StreakStats.qualifies(25 * minute))
        assertTrue(StreakStats.qualifies(26 * minute))
        assertFalse(StreakStats.qualifies(25 * minute - 1))
        assertFalse(StreakStats.qualifies(0L))
    }

    @Test
    fun multipleShortSessionsOnOneDay_sumTowardsThreshold() {
        val day = today
        val sessions = listOf(
            session(day, hour = 9, durationMillis = 15 * minute),
            session(day, hour = 14, durationMillis = 10 * minute),
        )
        val totals = StreakStats.millisByDay(sessions, zone, day, day.plusDays(1))
        assertEquals(fullSession, totals[day])
        assertTrue(StreakStats.qualifies(totals[day]!!))
    }

    // ---- streak ---------------------------------------------------------

    @Test
    fun streak_countsConsecutiveQualifyingDaysEndingToday() {
        val sessions = listOf(
            session(today, durationMillis = fullSession),
            session(today.minusDays(1), durationMillis = fullSession),
            session(today.minusDays(2), durationMillis = 30 * minute),
        )
        assertEquals(3, StreakStats.streakDays(sessions, zone, today))
    }

    @Test
    fun streak_todaysUnfinishedButYesterdayQualified_stillAlive() {
        val sessions = listOf(
            // Today: only 10 minutes so far (not yet qualified).
            session(today, durationMillis = 10 * minute),
            session(today.minusDays(1), durationMillis = fullSession),
            session(today.minusDays(2), durationMillis = fullSession),
        )
        assertEquals(2, StreakStats.streakDays(sessions, zone, today))
    }

    @Test
    fun streak_brokenByMissedDay() {
        val sessions = listOf(
            session(today, durationMillis = fullSession),
            // Yesterday missing entirely -> streak is only today.
            session(today.minusDays(2), durationMillis = fullSession),
        )
        assertEquals(1, StreakStats.streakDays(sessions, zone, today))
    }

    @Test
    fun streak_zeroWhenNothingQualifies() {
        val sessions = listOf(
            session(today, durationMillis = 5 * minute),
            session(today.minusDays(1), durationMillis = 20 * minute),
        )
        assertEquals(0, StreakStats.streakDays(sessions, zone, today))
    }

    @Test
    fun streak_zeroWithNoSessions() {
        assertEquals(0, StreakStats.streakDays(emptyList(), zone, today))
    }

    @Test
    fun streak_interruptedSessionsCountWithFocusedTime() {
        val sessions = listOf(
            session(today, durationMillis = 26 * minute, status = SessionOutcome.INTERRUPTED.name),
            session(today.minusDays(1), durationMillis = 25 * minute),
        )
        assertEquals(2, StreakStats.streakDays(sessions, zone, today))
    }

    // ---- attribution & counts ------------------------------------------

    @Test
    fun dayAttribution_usesSessionStartInDeviceTimezone() {
        // 23:30 IST on Dec 16 stays on Dec 16 in IST.
        val lateNight = LocalDateTime.of(LocalDate.of(2026, 12, 16), java.time.LocalTime.of(23, 30))
            .atZone(zone).toInstant().toEpochMilli()
        val session = FocusSession(
            id = nextId++,
            startedAt = lateNight,
            endedAt = lateNight + fullSession,
            durationMillis = fullSession,
            status = SessionOutcome.COMPLETED.name,
            strict = false,
        )
        val totals = StreakStats.millisByDay(
            listOf(session), zone, LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 17),
        )
        assertEquals(fullSession, totals[LocalDate.of(2026, 12, 16)])
    }

    @Test
    fun completedCount_countsOnlyCompletedSessions() {
        val sessions = listOf(
            session(today, durationMillis = fullSession, status = SessionOutcome.COMPLETED.name),
            session(today.minusDays(1), durationMillis = 10 * minute, status = SessionOutcome.INTERRUPTED.name),
            session(today.minusDays(2), durationMillis = fullSession, status = SessionOutcome.COMPLETED.name),
        )
        assertEquals(2, StreakStats.completedCount(sessions))
        assertEquals(0, StreakStats.completedCount(emptyList()))
    }
}
