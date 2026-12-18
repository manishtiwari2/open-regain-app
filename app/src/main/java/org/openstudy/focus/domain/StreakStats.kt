package org.openstudy.focus.domain

import org.openstudy.focus.data.db.FocusSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

/**
 * Pure statistics and streak calculations.
 *
 * Streak rule (documented in the README): a calendar day **qualifies** when the
 * sum of recorded focus time that day is at least [MIN_QUALIFYING_MILLIS]
 * (25 minutes). A day's focus time is attributed to the local date of the
 * session's start time. Interrupted sessions count with the time actually
 * focused; paused time is never counted. A streak survives until a full
 * qualifying day is missed: if today is not yet qualified, a streak that
 * reached yesterday is still reported (it ends once two days in a row fail).
 */
object StreakStats {

    const val MIN_QUALIFYING_MINUTES = 25
    const val MIN_QUALIFYING_MILLIS: Long = MIN_QUALIFYING_MINUTES * 60_000L

    /** Safety cap: the streak scan never walks back further than this many days. */
    const val MAX_STREAK_DAYS = 400

    /** Local calendar date of a timestamp in [zone]. */
    fun dayOf(epochMillis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    /** Monday-based start of the week containing [today]. */
    fun weekStart(today: LocalDate): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Monday-based start and exclusive end (next Monday) of the week containing [today]. */
    fun weekRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val start = weekStart(today)
        return start to start.plusDays(7)
    }

    /** Sums recorded focus millis per local day, attributed to session start dates. */
    fun millisByDay(
        sessions: List<FocusSession>,
        zone: ZoneId,
        from: LocalDate,
        toExclusive: LocalDate,
    ): Map<LocalDate, Long> {
        val totals = HashMap<LocalDate, Long>()
        for (session in sessions) {
            val day = dayOf(session.startedAt, zone)
            if (day.isBefore(from) || !day.isBefore(toExclusive)) continue
            totals[day] = (totals[day] ?: 0L) + session.durationMillis
        }
        return totals
    }

    /** Total focus time recorded in the current week (Monday 00:00 local time). */
    fun weekTotalMillis(sessions: List<FocusSession>, zone: ZoneId, today: LocalDate): Long {
        val (start, end) = weekRange(today)
        return millisByDay(sessions, zone, start, end).values.sum()
    }

    /**
     * Day-by-day totals for the current week, Monday..Sunday, always 7 entries.
     * Days without sessions have zero millis.
     */
    fun dayTotalsForWeek(
        sessions: List<FocusSession>,
        zone: ZoneId,
        today: LocalDate,
    ): List<Pair<LocalDate, Long>> {
        val (start, end) = weekRange(today)
        val totals = millisByDay(sessions, zone, start, end)
        return (0L until 7L).map { offset ->
            val day = start.plusDays(offset)
            day to (totals[day] ?: 0L)
        }
    }

    /** Whether a day's focus millis meet the qualifying threshold. */
    fun qualifies(millis: Long): Boolean = millis >= MIN_QUALIFYING_MILLIS

    /**
     * Current focus streak in days.
     *
     * - If today qualifies, count today and walk backwards.
     * - If today does not qualify yet but yesterday did, the streak is still
     *   alive and counted from yesterday.
     * - Otherwise the streak is 0.
     */
    fun streakDays(
        sessions: List<FocusSession>,
        zone: ZoneId,
        today: LocalDate,
        maxDays: Int = MAX_STREAK_DAYS,
    ): Int {
        // Only sessions from the look-back window matter.
        val from = today.minusDays(maxDays.toLong())
        val totals = millisByDay(sessions, zone, from, today.plusDays(1))

        var anchor = if (qualifies(totals[today] ?: 0L)) today else today.minusDays(1)
        if (!qualifies(totals[anchor] ?: 0L)) return 0

        var streak = 0
        while (streak < maxDays && qualifies(totals[anchor] ?: 0L)) {
            streak++
            anchor = anchor.minusDays(1)
        }
        return streak
    }

    /** Number of sessions that ran to completion. */
    fun completedCount(sessions: List<FocusSession>): Int =
        sessions.count { it.status == SessionOutcome.COMPLETED.name }

    /** Longest single day total in a day map (for chart scaling). */
    fun maxDayMillis(dayTotals: List<Pair<LocalDate, Long>>): Long =
        max(1L, dayTotals.maxOfOrNull { it.second } ?: 0L)
}
