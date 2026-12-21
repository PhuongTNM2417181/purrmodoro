package com.purrmodoro.app.feature.stats.domain

import kotlinx.datetime.LocalDate

enum class StatsRange(val dayCount: Int) {
    WEEK_7D(7),
    MONTH_30D(30)
}

data class StatsSummary(
    val streakDays: Int,
    val totalFocusMinutes: Int,
    val completedSessionsCount: Int
)

data class DailyFocusBucket(
    val date: LocalDate,
    val totalMinutes: Int,
    val sessionCount: Int,
    val isToday: Boolean
)

data class ChartData(
    val range: StatsRange,
    val buckets: List<DailyFocusBucket>,
    val yAxisMaxMinutes: Int,
    val yAxisMidMinutes: Int,
    val xAxisTicks: List<Pair<Int, String>>
)

data class RecentSessionItem(
    val sessionId: Long,
    val taskTitle: String,
    val timestampLabel: String,
    val durationLabel: String,
    val fishCoinsEarned: Int
)
