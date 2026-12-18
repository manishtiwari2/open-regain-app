package org.openstudy.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openstudy.focus.domain.ExamCountdown
import java.time.LocalDate

/** Exam countdown calculations (today, future and past dates). */
class ExamCountdownTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 17)

    // Thin wrappers: companion members of ExamCountdown.
    private fun classify(todayDate: LocalDate, examDate: LocalDate): ExamCountdown =
        ExamCountdown.classify(todayDate, examDate)

    private fun classify(todayEpochDay: Long, examEpochDay: Long): ExamCountdown =
        ExamCountdown.classify(todayEpochDay, examEpochDay)

    @Test
    fun daysBetween_countsCalendarDays() {
        assertEquals(0L, ExamCountdown.daysBetween(today, today))
        assertEquals(1L, ExamCountdown.daysBetween(today, today.plusDays(1)))
        assertEquals(30L, ExamCountdown.daysBetween(today, today.plusDays(30)))
        assertEquals(-1L, ExamCountdown.daysBetween(today, today.minusDays(1)))
        assertEquals(-10L, ExamCountdown.daysBetween(today, today.minusDays(10)))
    }

    @Test
    fun classify_today() {
        assertEquals(ExamCountdown.Today, classify(today, today))
    }

    @Test
    fun classify_futureDate_reportsDaysRemaining() {
        val result = classify(today, today.plusDays(7))
        assertTrue(result is ExamCountdown.Upcoming)
        result as ExamCountdown.Upcoming
        assertEquals(7L, result.daysRemaining)
        assertEquals(today.plusDays(7), result.date)
    }

    @Test
    fun classify_singleDayRemaining() {
        val result = classify(today, today.plusDays(1))
        assertTrue(result is ExamCountdown.Upcoming)
        assertEquals(1L, (result as ExamCountdown.Upcoming).daysRemaining)
    }

    @Test
    fun classify_pastDate_reportsDaysAgo() {
        val result = classify(today, today.minusDays(3))
        assertTrue(result is ExamCountdown.Passed)
        result as ExamCountdown.Passed
        assertEquals(3L, result.daysAgo)
    }

    @Test
    fun classify_epochDayVariant_matchesLocalDateVariant() {
        val exam = LocalDate.of(2027, 5, 2)
        assertEquals(
            classify(today, exam),
            classify(today.toEpochDay(), exam.toEpochDay()),
        )
    }

    @Test
    fun classify_handlesYearBoundary() {
        val newYear = LocalDate.of(2027, 1, 1)
        val result = classify(today, newYear)
        assertTrue(result is ExamCountdown.Upcoming)
        assertEquals(newYear.toEpochDay() - today.toEpochDay(),
            (result as ExamCountdown.Upcoming).daysRemaining)
    }
}
