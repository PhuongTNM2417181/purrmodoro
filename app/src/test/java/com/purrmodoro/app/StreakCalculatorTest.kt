package com.purrmodoro.app

import com.purrmodoro.app.domain.common.StreakCalculator
import com.purrmodoro.app.domain.common.TimerFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {

    @Test
    fun `handles mid-day grace, leap year, duplicates, and future clock rollback`() {
        val leapYearDates = listOf("2024-03-01", "2024-02-29", "2024-02-28", "2024-02-28", "2024-03-05")
        assertEquals(
            3,
            StreakCalculator.calculateLocalDateStreak(
                completedDates = leapYearDates,
                todayIsoDate = "2024-03-02"
            )
        )
    }

    @Test
    fun `returns zero when gap exceeds one day or today is invalid`() {
        assertEquals(
            0,
            StreakCalculator.calculateLocalDateStreak(
                completedDates = listOf("2026-12-14"),
                todayIsoDate = "2026-12-17"
            )
        )
        assertEquals(
            0,
            StreakCalculator.calculateLocalDateStreak(
                completedDates = listOf("2026-12-17"),
                todayIsoDate = "invalid-date"
            )
        )
    }

    @Test
    fun `handles year rollover and ignores invalid date entries`() {
        assertEquals(
            2,
            StreakCalculator.calculateLocalDateStreak(
                completedDates = listOf("2026-01-01", "not-a-date", "2025-12-31"),
                todayIsoDate = "2026-01-01"
            )
        )
    }

    @Test
    fun `TimerFormatter formats millis to MM SS using ceiling seconds and clamps negative values`() {
        assertEquals("00:00", TimerFormatter.formatMillis(-5_000L))
        assertEquals("00:00", TimerFormatter.formatMillis(0L))
        assertEquals("00:01", TimerFormatter.formatMillis(1L))
        assertEquals("00:01", TimerFormatter.formatMillis(999L))
        assertEquals("00:01", TimerFormatter.formatMillis(1_000L))
        assertEquals("00:02", TimerFormatter.formatMillis(1_001L))
        assertEquals("00:05", TimerFormatter.formatMillis(5_000L))
        assertEquals("25:00", TimerFormatter.formatMillis(25 * 60_000L))
        assertEquals("120:09", TimerFormatter.formatMillis((120 * 60 + 9) * 1_000L))
    }
}
