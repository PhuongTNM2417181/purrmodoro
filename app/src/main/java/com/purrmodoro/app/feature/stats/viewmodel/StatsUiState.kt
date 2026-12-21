package com.purrmodoro.app.feature.stats.viewmodel

import com.purrmodoro.app.feature.stats.domain.ChartData
import com.purrmodoro.app.feature.stats.domain.RecentSessionItem
import com.purrmodoro.app.feature.stats.domain.StatsRange
import com.purrmodoro.app.feature.stats.domain.StatsSummary

data class StatsUiState(
    val summary: StatsSummary = StatsSummary(
        streakDays = 0,
        totalFocusMinutes = 0,
        completedSessionsCount = 0
    ),
    val selectedRange: StatsRange = StatsRange.WEEK_7D,
    val chartData: ChartData = ChartData(
        range = StatsRange.WEEK_7D,
        buckets = emptyList(),
        yAxisMaxMinutes = 60,
        yAxisMidMinutes = 30,
        xAxisTicks = emptyList()
    ),
    val selectedPointIndex: Int = 0,
    val tooltipText: String = "",
    val recentSessions: List<RecentSessionItem> = emptyList(),
    val isEmptyDayOne: Boolean = true
)

sealed interface StatsEvent {
    data class OnSelectRange(val range: StatsRange) : StatsEvent
    data class OnSelectChartPoint(val index: Int) : StatsEvent
    data object OnRefreshDate : StatsEvent
}
