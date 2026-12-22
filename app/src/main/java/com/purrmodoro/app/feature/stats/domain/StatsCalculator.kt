package com.purrmodoro.app.feature.stats.domain

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.common.StreakCalculator
import com.purrmodoro.app.domain.model.FocusSessionRecord
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Pure-Kotlin local-date streak, KPI, chart-bucket, and Recent Sessions calculator.
 * Uses only ClockProvider and kotlinx-datetime for KMP/iOS readiness.
 */
class StatsCalculator(
    private val clockProvider: ClockProvider,
    private val timeZoneProvider: () -> TimeZone = { TimeZone.currentSystemDefault() }
) {

    constructor(
        clockProvider: ClockProvider,
        timeZone: TimeZone
    ) : this(clockProvider = clockProvider, timeZoneProvider = { timeZone })

    fun todayLocalDate(): LocalDate {
        return Instant.fromEpochMilliseconds(clockProvider.nowEpochMs())
            .toLocalDateTime(timeZoneProvider())
            .date
    }

    /** Returns eligible (mode == "FOCUS" && outcomeStatus == "COMPLETED") records. */
    fun filterEligible(sessions: List<FocusSessionRecord>): List<FocusSessionRecord> {
        return sessions.filter { it.mode == MODE_FOCUS && it.outcomeStatus == OUTCOME_COMPLETED }
    }

    /** Local-date consecutive days ending today or yesterday (mid-day grace). */
    fun calculateStreak(
        sessions: List<FocusSessionRecord>,
        today: LocalDate = todayLocalDate()
    ): Int {
        return calculateStreakForEligible(filterEligible(sessions), today)
    }

    private fun calculateStreakForEligible(
        eligibleSessions: List<FocusSessionRecord>,
        today: LocalDate
    ): Int {
        return StreakCalculator.calculateLocalDateStreak(
            completedDates = eligibleSessions.map { it.localDate },
            todayIsoDate = today.toString()
        )
    }

    /** All-time KPI summary (Streak, Total Focus minutes, Completed count). */
    fun calculateSummary(
        sessions: List<FocusSessionRecord>,
        today: LocalDate = todayLocalDate()
    ): StatsSummary {
        val eligible = filterEligible(sessions)
        return StatsSummary(
            streakDays = calculateStreakForEligible(eligible, today),
            totalFocusMinutes = eligible.sumOf { it.actualDurationSec.coerceAtLeast(0) / 60 },
            completedSessionsCount = eligible.size
        )
    }

    /** Zero-filled chronological daily buckets + Y-axis ceiling + X-axis ticks. */
    fun buildChartData(
        sessions: List<FocusSessionRecord>,
        range: StatsRange,
        today: LocalDate = todayLocalDate()
    ): ChartData {
        val eligible = filterEligible(sessions)
        val startDate = today.minus(range.dayCount - 1, DateTimeUnit.DAY)

        val sessionsByDate = eligible
            .mapNotNull { record ->
                val date = parseIsoDate(record.localDate) ?: return@mapNotNull null
                if (date < startDate || date > today) return@mapNotNull null
                date to record
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })

        val buckets = List(range.dayCount) { offset ->
            val date = startDate.plus(offset, DateTimeUnit.DAY)
            val daySessions = sessionsByDate[date].orEmpty()
            DailyFocusBucket(
                date = date,
                totalMinutes = daySessions.sumOf { it.actualDurationSec.coerceAtLeast(0) / 60 },
                sessionCount = daySessions.size,
                isToday = date == today
            )
        }

        val maxMinutes = buckets.maxOfOrNull { it.totalMinutes } ?: 0
        val yAxisMaxMinutes = when {
            maxMinutes == 0 -> 60
            maxMinutes <= 120 -> ((maxMinutes + 29) / 30 * 30).coerceAtLeast(60)
            else -> ((maxMinutes + 59) / 60) * 60
        }
        val yAxisMidMinutes = yAxisMaxMinutes / 2

        val xAxisTicks = when (range) {
            StatsRange.WEEK_7D -> buckets.mapIndexed { index, bucket ->
                index to dayShortLabel(bucket.date.dayOfWeek)
            }
            StatsRange.MONTH_30D -> MONTH_TICK_INDICES.mapNotNull { index ->
                val bucket = buckets.getOrNull(index) ?: return@mapNotNull null
                index to "${monthShortLabel(bucket.date.month)} ${bucket.date.dayOfMonth}"
            }
        }

        return ChartData(
            range = range,
            buckets = buckets,
            yAxisMaxMinutes = yAxisMaxMinutes,
            yAxisMidMinutes = yAxisMidMinutes,
            xAxisTicks = xAxisTicks
        )
    }

    /** Newest-first completed FOCUS items, capped at 20, with "Free Focus" fallback. */
    fun buildRecentSessions(
        sessions: List<FocusSessionRecord>,
        taskTitles: Map<Long, String>,
        today: LocalDate = todayLocalDate(),
        limit: Int = MAX_RECENT_SESSIONS
    ): List<RecentSessionItem> {
        val safeLimit = limit.coerceAtLeast(0)
        if (safeLimit == 0) return emptyList()

        return filterEligible(sessions)
            .sortedWith(
                compareByDescending<FocusSessionRecord> { it.startTimeEpochMs }
                    .thenByDescending { it.sessionId }
            )
            .take(safeLimit)
            .map { session ->
                val taskTitle = session.taskId
                    ?.let { taskTitles[it] }
                    ?.takeIf { it.isNotBlank() }
                    ?: session.taskTitleSnapshot?.takeIf { it.isNotBlank() }
                    ?: FREE_FOCUS_LABEL
                RecentSessionItem(
                    sessionId = session.sessionId,
                    taskTitle = taskTitle,
                    timestampLabel = formatTimestamp(session.startTimeEpochMs, today),
                    durationLabel = formatDuration(session.actualDurationSec.coerceAtLeast(0) / 60),
                    fishCoinsEarned = session.fishCoinsEarned.coerceAtLeast(0)
                )
            }
    }

    fun formatDuration(totalMinutes: Int): String = formatDurationText(totalMinutes)

    fun formatStreak(days: Int): String = formatStreakText(days)

    fun formatCompletedCount(count: Int): String = formatCompletedCountText(count)

    fun formatTooltip(bucket: DailyFocusBucket, range: StatsRange): String {
        val dateLabel = when (range) {
            StatsRange.WEEK_7D -> dayShortLabel(bucket.date.dayOfWeek)
            StatsRange.MONTH_30D -> "${monthShortLabel(bucket.date.month)} ${bucket.date.dayOfMonth}"
        }
        val sessionWord = if (bucket.sessionCount == 1) "session" else "sessions"
        return "$dateLabel: ${bucket.totalMinutes}m (${bucket.sessionCount} $sessionWord)"
    }

    private fun formatTimestamp(startTimeEpochMs: Long, today: LocalDate): String {
        val localDateTime = Instant.fromEpochMilliseconds(startTimeEpochMs)
            .toLocalDateTime(timeZoneProvider())
        val hh = localDateTime.hour.toString().padStart(2, '0')
        val mm = localDateTime.minute.toString().padStart(2, '0')
        val yesterday = today.minus(1, DateTimeUnit.DAY)
        val dateLabel = when (localDateTime.date) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> "${monthShortLabel(localDateTime.month)} ${localDateTime.dayOfMonth}"
        }
        return "$dateLabel \u00B7 $hh:$mm"
    }

    private fun parseIsoDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    private fun dayShortLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Mon"
        DayOfWeek.TUESDAY -> "Tue"
        DayOfWeek.WEDNESDAY -> "Wed"
        DayOfWeek.THURSDAY -> "Thu"
        DayOfWeek.FRIDAY -> "Fri"
        DayOfWeek.SATURDAY -> "Sat"
        DayOfWeek.SUNDAY -> "Sun"
    }

    private fun monthShortLabel(month: Month): String = when (month) {
        Month.JANUARY -> "Jan"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Apr"
        Month.MAY -> "May"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Aug"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Oct"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Dec"
    }

    companion object {
        const val MAX_RECENT_SESSIONS = 20
        const val FREE_FOCUS_LABEL = "Free Focus"
        private const val MODE_FOCUS = "FOCUS"
        private const val OUTCOME_COMPLETED = "COMPLETED"
        private val MONTH_TICK_INDICES = listOf(0, 15, 29)

        fun formatDurationText(totalMinutes: Int): String {
            val safe = totalMinutes.coerceAtLeast(0)
            if (safe == 0) return "0m"
            val hours = safe / 60
            val minutes = safe % 60
            return when {
                hours == 0 -> "${minutes}m"
                minutes == 0 -> "${hours}h"
                else -> "${hours}h ${minutes}m"
            }
        }

        fun formatStreakText(days: Int): String {
            val safe = days.coerceAtLeast(0)
            return if (safe == 1) "1 day" else "$safe days"
        }

        fun formatCompletedCountText(count: Int): String {
            val safe = count.coerceAtLeast(0)
            return if (safe == 1) "1 session" else "$safe sessions"
        }
    }
}
