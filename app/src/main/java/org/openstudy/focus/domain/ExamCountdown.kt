package org.openstudy.focus.domain

import java.time.LocalDate

/**
 * Pure exam countdown calculations. Dates are epoch-day based (no time of day),
 * so results are stable across timezone changes of the device clock.
 */
sealed interface ExamCountdown {

    /** The exam is scheduled for [date]. */
    data class Upcoming(val date: LocalDate, val daysRemaining: Long) : ExamCountdown

    /** The exam is today. */
    data object Today : ExamCountdown

    /** The exam date is in the past. */
    data class Passed(val daysAgo: Long) : ExamCountdown

    companion object {
        /** Days between [today] and [examDate]: positive = future, negative = past. */
        fun daysBetween(today: LocalDate, examDate: LocalDate): Long =
            examDate.toEpochDay() - today.toEpochDay()

        /** Classifies an exam date relative to today. */
        fun classify(today: LocalDate, examDate: LocalDate): ExamCountdown =
            when (val days = daysBetween(today, examDate)) {
                0L -> ExamCountdown.Today
                in 1..Long.MAX_VALUE -> ExamCountdown.Upcoming(examDate, days)
                else -> ExamCountdown.Passed(-days)
            }

        /** Convenience: classify from epoch-day values. */
        fun classify(todayEpochDay: Long, examEpochDay: Long): ExamCountdown =
            classify(LocalDate.ofEpochDay(todayEpochDay), LocalDate.ofEpochDay(examEpochDay))
    }
}
