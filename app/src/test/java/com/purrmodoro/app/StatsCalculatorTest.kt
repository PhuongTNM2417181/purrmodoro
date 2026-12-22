package com.purrmodoro.app

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.model.FocusSessionRecord
import com.purrmodoro.app.feature.stats.domain.DailyFocusBucket
import com.purrmodoro.app.feature.stats.domain.StatsCalculator
import com.purrmodoro.app.feature.stats.domain.StatsRange
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsCalculatorTest {

    private class FakeClockProvider(var epochMs: Long) : ClockProvider {
        override fun nowEpochMs(): Long = epochMs
    }

    private val hcmZone = TimeZone.of("Asia/Ho_Chi_Minh") // UTC+7

    private fun epochAt(
        date: String,
        hour: Int,
        minute: Int,
        zone: TimeZone = hcmZone
    ): Long {
        val local = LocalDate.parse(date)
        return LocalDateTime(local.year, local.monthNumber, local.dayOfMonth, hour, minute)
            .toInstant(zone)
            .toEpochMilliseconds()
    }

    private fun calculatorAt(
        date: String,
        hour: Int = 12,
        minute: Int = 0,
        zone: TimeZone = hcmZone
    ): StatsCalculator = StatsCalculator(
        clockProvider = FakeClockProvider(epochAt(date, hour, minute, zone)),
        timeZone = zone
    )

    private fun session(
        id: Long,
        localDate: String,
        minutes: Int = 25,
        taskId: Long? = null,
        mode: String = "FOCUS",
        outcomeStatus: String = "COMPLETED",
        startTimeEpochMs: Long = epochAt(localDate, 10, 0),
        endTimeEpochMs: Long = startTimeEpochMs + minutes * 60_000L,
        fishCoinsEarned: Int = 10
    ): FocusSessionRecord = FocusSessionRecord(
        sessionId = id,
        taskId = taskId,
        mode = mode,
        outcomeStatus = outcomeStatus,
        actualDurationSec = minutes * 60,
        startTimeEpochMs = startTimeEpochMs,
        endTimeEpochMs = endTimeEpochMs,
        localDate = localDate,
        fishCoinsEarned = fishCoinsEarned
    )

    @Test
    fun `todayLocalDate converts clock epoch using injected timezone`() {
        // 2026-12-17 18:30 UTC == 2026-12-18 01:30 Asia/Ho_Chi_Minh (UTC+7)
        val instantUtc = epochAt("2026-12-17", 18, 30, TimeZone.UTC)
        val utcCalc = StatsCalculator(FakeClockProvider(instantUtc), TimeZone.UTC)
        val hcmCalc = StatsCalculator(FakeClockProvider(instantUtc), hcmZone)

        assertEquals(LocalDate.parse("2026-12-17"), utcCalc.todayLocalDate())
        assertEquals(LocalDate.parse("2026-12-18"), hcmCalc.todayLocalDate())
    }

    @Test
    fun `consecutive multi-day streak ending today`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-17"),
            session(2, "2026-12-16"),
            session(3, "2026-12-15"),
            session(4, "2026-12-14")
        )
        assertEquals(4, calc.calculateStreak(sessions))
    }

    @Test
    fun `same-day multi-session deduplicates streak and aggregates all-time KPIs`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-17", minutes = 25),
            session(2, "2026-12-17", minutes = 25),
            session(3, "2026-12-16", minutes = 25),
            session(4, "2026-12-15", minutes = 25)
        )
        val summary = calc.calculateSummary(sessions)
        assertEquals(3, summary.streakDays)
        assertEquals(100, summary.totalFocusMinutes)
        assertEquals(4, summary.completedSessionsCount)
    }

    @Test
    fun `mid-day grace preserves streak when yesterday is active and today is empty`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-16"),
            session(2, "2026-12-15")
        )
        assertEquals(2, calc.calculateStreak(sessions))
    }

    @Test
    fun `missed-day reset and empty sessions return zero streak`() {
        val calc = calculatorAt("2026-12-17")
        assertEquals(0, calc.calculateStreak(emptyList()))
        assertEquals(0, calc.calculateStreak(listOf(session(1, "2026-12-15"))))

        val emptySummary = calc.calculateSummary(emptyList())
        assertEquals(0, emptySummary.streakDays)
        assertEquals(0, emptySummary.totalFocusMinutes)
        assertEquals(0, emptySummary.completedSessionsCount)
    }

    @Test
    fun `handles month, year, and leap-year boundaries including mid-day grace`() {
        val monthCalc = calculatorAt("2026-04-01")
        assertEquals(
            2,
            monthCalc.calculateStreak(
                listOf(
                    session(1, "2026-04-01"),
                    session(2, "2026-03-31")
                )
            )
        )

        val yearCalc = calculatorAt("2026-01-01")
        assertEquals(
            2,
            yearCalc.calculateStreak(
                listOf(
                    session(1, "2026-01-01"),
                    session(2, "2025-12-31")
                )
            )
        )

        val leapCalc = calculatorAt("2024-03-02")
        assertEquals(
            3,
            leapCalc.calculateStreak(
                listOf(
                    session(1, "2024-03-01"),
                    session(2, "2024-02-29"),
                    session(3, "2024-02-28")
                )
            )
        )
    }

    @Test
    fun `ignores future localDate from device clock rollback and malformed dates`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-20", minutes = 50),
            session(2, "not-a-date", minutes = 30, startTimeEpochMs = epochAt("2026-12-17", 10, 0)),
            session(3, "2026-12-17", minutes = 25),
            session(4, "2026-12-16", minutes = 25)
        )

        assertEquals(2, calc.calculateStreak(sessions))

        val chart = calc.buildChartData(sessions, StatsRange.WEEK_7D)
        assertEquals(7, chart.buckets.size)
        assertEquals(25, chart.buckets.last().totalMinutes)
        assertEquals(50, chart.buckets.sumOf { it.totalMinutes })
    }

    @Test
    fun `excludes BREAK and GIVEN_UP sessions from eligibility, streak, KPIs, chart, and recent`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-17", minutes = 25, mode = "FOCUS", outcomeStatus = "COMPLETED"),
            session(2, "2026-12-17", minutes = 5, mode = "BREAK", outcomeStatus = "COMPLETED"),
            session(3, "2026-12-17", minutes = 5, mode = "BREAK", outcomeStatus = "SKIPPED"),
            session(4, "2026-12-16", minutes = 20, mode = "FOCUS", outcomeStatus = "GIVEN_UP")
        )

        assertEquals(listOf(1L), calc.filterEligible(sessions).map { it.sessionId })
        assertEquals(1, calc.calculateStreak(sessions))

        val summary = calc.calculateSummary(sessions)
        assertEquals(1, summary.streakDays)
        assertEquals(25, summary.totalFocusMinutes)
        assertEquals(1, summary.completedSessionsCount)

        val chart = calc.buildChartData(sessions, StatsRange.WEEK_7D)
        assertEquals(25, chart.buckets.sumOf { it.totalMinutes })
        assertEquals(1, chart.buckets.sumOf { it.sessionCount })

        val recent = calc.buildRecentSessions(sessions, emptyMap())
        assertEquals(listOf(1L), recent.map { it.sessionId })
    }

    @Test
    fun `buildChartData builds 7d zero-filled buckets and weekday ticks`() {
        // 2026-12-17 is Thursday
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-11", minutes = 30),
            session(2, "2026-12-17", minutes = 25),
            session(3, "2026-12-17", minutes = 25)
        )

        val chart = calc.buildChartData(sessions, StatsRange.WEEK_7D)
        assertEquals(StatsRange.WEEK_7D, chart.range)
        assertEquals(7, chart.buckets.size)
        assertEquals(LocalDate.parse("2026-12-11"), chart.buckets.first().date)
        assertEquals(LocalDate.parse("2026-12-17"), chart.buckets.last().date)

        assertEquals(30, chart.buckets[0].totalMinutes)
        assertEquals(1, chart.buckets[0].sessionCount)
        assertEquals(0, chart.buckets[1].totalMinutes)
        assertEquals(0, chart.buckets[1].sessionCount)
        assertEquals(50, chart.buckets[6].totalMinutes)
        assertEquals(2, chart.buckets[6].sessionCount)

        chart.buckets.forEachIndexed { index, bucket ->
            if (index == 6) assertTrue(bucket.isToday) else assertFalse(bucket.isToday)
        }

        assertEquals(
            listOf(
                0 to "Fri",
                1 to "Sat",
                2 to "Sun",
                3 to "Mon",
                4 to "Tue",
                5 to "Wed",
                6 to "Thu"
            ),
            chart.xAxisTicks
        )
    }

    @Test
    fun `buildChartData builds 30d zero-filled buckets and 15-day MMM d ticks`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-11-18", minutes = 25),
            session(2, "2026-12-17", minutes = 60)
        )

        val chart = calc.buildChartData(sessions, StatsRange.MONTH_30D)
        assertEquals(StatsRange.MONTH_30D, chart.range)
        assertEquals(30, chart.buckets.size)
        assertEquals(LocalDate.parse("2026-11-18"), chart.buckets.first().date)
        assertEquals(LocalDate.parse("2026-12-17"), chart.buckets.last().date)
        assertEquals(25, chart.buckets[0].totalMinutes)
        assertEquals(0, chart.buckets[15].totalMinutes)
        assertEquals(60, chart.buckets[29].totalMinutes)

        chart.buckets.forEachIndexed { index, bucket ->
            if (index == 29) assertTrue(bucket.isToday) else assertFalse(bucket.isToday)
        }

        assertEquals(
            listOf(
                0 to "Nov 18",
                15 to "Dec 3",
                29 to "Dec 17"
            ),
            chart.xAxisTicks
        )
    }

    @Test
    fun `yAxisMaxMinutes and yAxisMidMinutes scale cleanly across all ranges`() {
        val calc = calculatorAt("2026-12-17")
        val cases = listOf(
            0 to (60 to 30),
            45 to (60 to 30),
            60 to (60 to 30),
            61 to (90 to 45),
            100 to (120 to 60),
            120 to (120 to 60),
            121 to (180 to 90),
            250 to (300 to 150)
        )

        for ((minutes, expected) in cases) {
            val sessions = if (minutes == 0) {
                emptyList()
            } else {
                listOf(session(1, "2026-12-17", minutes = minutes))
            }
            val chart = calc.buildChartData(sessions, StatsRange.WEEK_7D)
            assertEquals("max for $minutes", expected.first, chart.yAxisMaxMinutes)
            assertEquals("mid for $minutes", expected.second, chart.yAxisMidMinutes)
        }
    }

    @Test
    fun `buildRecentSessions sorts newest-first, caps at 20, keeps all 25 in KPIs, and falls back to Free Focus`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = (1..25).map { i ->
            session(
                id = i.toLong(),
                localDate = "2026-12-17",
                minutes = 25,
                taskId = when (i) {
                    25 -> null
                    24 -> 999L // deleted task
                    else -> 10L
                },
                startTimeEpochMs = epochAt("2026-12-17", 10, i)
            )
        }

        val summary = calc.calculateSummary(sessions)
        assertEquals(25, summary.completedSessionsCount)
        assertEquals(625, summary.totalFocusMinutes)

        val recent = calc.buildRecentSessions(
            sessions = sessions,
            taskTitles = mapOf(10L to "Study Math")
        )
        assertEquals(20, recent.size)
        assertEquals(25L, recent.first().sessionId)
        assertEquals(6L, recent.last().sessionId)
        assertEquals("Free Focus", recent[0].taskTitle)
        assertEquals("Free Focus", recent[1].taskTitle)
        assertEquals("Study Math", recent[2].taskTitle)
    }

    @Test
    fun `buildRecentSessions formats relative timestamps including midnight-crossing sessions`() {
        val calc = calculatorAt("2026-12-17", hour = 12, minute = 0)
        val sessions = listOf(
            session(
                id = 1,
                localDate = "2026-12-17",
                minutes = 25,
                startTimeEpochMs = epochAt("2026-12-17", 9, 5)
            ),
            session(
                id = 2,
                localDate = "2026-12-17", // completed after midnight
                minutes = 25,
                startTimeEpochMs = epochAt("2026-12-16", 23, 50)
            ),
            session(
                id = 3,
                localDate = "2026-12-10",
                minutes = 90,
                startTimeEpochMs = epochAt("2026-12-10", 8, 30)
            )
        )

        val recent = calc.buildRecentSessions(sessions, emptyMap())
        assertEquals("Today \u00B7 09:05", recent[0].timestampLabel)
        assertEquals("Yesterday \u00B7 23:50", recent[1].timestampLabel)
        assertEquals("Dec 10 \u00B7 08:30", recent[2].timestampLabel)
        assertEquals("25m", recent[0].durationLabel)
        assertEquals("1h 30m", recent[2].durationLabel)
    }

    @Test
    fun `KPI and tooltip formatters match spec`() {
        val calc = calculatorAt("2026-12-17")

        assertEquals("0 days", calc.formatStreak(0))
        assertEquals("1 day", calc.formatStreak(1))
        assertEquals("14 days", calc.formatStreak(14))

        assertEquals("0m", calc.formatDuration(0))
        assertEquals("25m", calc.formatDuration(25))
        assertEquals("2h", calc.formatDuration(120))
        assertEquals("2h 15m", calc.formatDuration(135))

        assertEquals("0 sessions", calc.formatCompletedCount(0))
        assertEquals("1 session", calc.formatCompletedCount(1))
        assertEquals("12 sessions", calc.formatCompletedCount(12))

        val sunday = DailyFocusBucket(
            date = LocalDate.parse("2026-12-13"), // Sunday
            totalMinutes = 100,
            sessionCount = 3,
            isToday = false
        )
        val singleSession = DailyFocusBucket(
            date = LocalDate.parse("2026-12-17"), // Thursday
            totalMinutes = 25,
            sessionCount = 1,
            isToday = true
        )
        val zeroSession = DailyFocusBucket(
            date = LocalDate.parse("2026-12-14"), // Monday
            totalMinutes = 0,
            sessionCount = 0,
            isToday = false
        )

        assertEquals("Sun: 100m (3 sessions)", calc.formatTooltip(sunday, StatsRange.WEEK_7D))
        assertEquals("Thu: 25m (1 session)", calc.formatTooltip(singleSession, StatsRange.WEEK_7D))
        assertEquals("Mon: 0m (0 sessions)", calc.formatTooltip(zeroSession, StatsRange.WEEK_7D))
        assertEquals("Dec 13: 100m (3 sessions)", calc.formatTooltip(sunday, StatsRange.MONTH_30D))
        assertEquals("Dec 17: 25m (1 session)", calc.formatTooltip(singleSession, StatsRange.MONTH_30D))
        assertEquals("Dec 14: 0m (0 sessions)", calc.formatTooltip(zeroSession, StatsRange.MONTH_30D))
    }

    @Test
    fun `StatsCalculator resolves dynamic timeZoneProvider changes at runtime`() {
        var currentZone: TimeZone = TimeZone.UTC
        // 2026-12-17T20:00:00Z -> Dec 17 in UTC, Dec 18 in Asia/Ho_Chi_Minh (UTC+7)
        val clock = object : ClockProvider {
            override fun nowEpochMs(): Long = Instant.parse("2026-12-17T20:00:00Z").toEpochMilliseconds()
        }
        val calc = StatsCalculator(
            clockProvider = clock,
            timeZoneProvider = { currentZone }
        )

        assertEquals(LocalDate.parse("2026-12-17"), calc.todayLocalDate())
        currentZone = TimeZone.of("Asia/Ho_Chi_Minh")
        assertEquals(LocalDate.parse("2026-12-18"), calc.todayLocalDate())
    }

    @Test
    fun `buildRecentSessions prefers live task title, falls back to taskTitleSnapshot, then Free Focus`() {
        val calc = calculatorAt("2026-12-17")
        val sessions = listOf(
            session(1, "2026-12-17", taskId = 10L, startTimeEpochMs = 3_000L).copy(
                taskTitleSnapshot = "Old Name"
            ),
            session(2, "2026-12-17", taskId = null, startTimeEpochMs = 2_000L).copy(
                taskTitleSnapshot = "Deleted Task Name"
            ),
            session(3, "2026-12-17", taskId = null, startTimeEpochMs = 1_000L).copy(
                taskTitleSnapshot = null
            )
        )

        val recent = calc.buildRecentSessions(
            sessions = sessions,
            taskTitles = mapOf(10L to "Renamed Task")
        )

        assertEquals(
            listOf("Renamed Task", "Deleted Task Name", StatsCalculator.FREE_FOCUS_LABEL),
            recent.map { it.taskTitle }
        )
    }
}
