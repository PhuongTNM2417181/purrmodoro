package com.purrmodoro.app.feature.stats.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purrmodoro.app.domain.repository.StatsRepository
import com.purrmodoro.app.feature.stats.domain.StatsCalculator
import com.purrmodoro.app.feature.stats.domain.StatsRange
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Pure-Kotlin ViewModel exposing a single StateFlow<StatsUiState> for StatsScreen.
 * Contains zero android.*, java.time.*, or java.util.Date imports for KMP/iOS readiness.
 */
class StatsViewModel(
    private val statsRepository: StatsRepository,
    private val statsCalculator: StatsCalculator
) : ViewModel() {

    private val selectedRange = MutableStateFlow(StatsRange.WEEK_7D)
    private val selectedPointIndex = MutableStateFlow<Int?>(null)
    private val todayLocalDate = MutableStateFlow(statsCalculator.todayLocalDate())

    val uiState: StateFlow<StatsUiState> = combine(
        statsRepository.observeCompletedFocusSessions(),
        statsRepository.observeTaskTitles(),
        selectedRange,
        selectedPointIndex,
        todayLocalDate
    ) { sessions, taskTitles, range, rawSelectedIndex, today ->
        val summary = statsCalculator.calculateSummary(sessions = sessions, today = today)
        val chartData = statsCalculator.buildChartData(
            sessions = sessions,
            range = range,
            today = today
        )
        val lastIdx = chartData.buckets.lastIndex.coerceAtLeast(0)
        val resolvedIndex = (rawSelectedIndex ?: lastIdx).coerceIn(0, lastIdx)
        val tooltipText = chartData.buckets
            .getOrNull(resolvedIndex)
            ?.let { bucket -> statsCalculator.formatTooltip(bucket, range) }
            .orEmpty()
        val recentSessions = statsCalculator.buildRecentSessions(
            sessions = sessions,
            taskTitles = taskTitles,
            today = today
        )

        StatsUiState(
            summary = summary,
            selectedRange = range,
            chartData = chartData,
            selectedPointIndex = resolvedIndex,
            tooltipText = tooltipText,
            recentSessions = recentSessions,
            isEmptyDayOne = summary.completedSessionsCount == 0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState()
    )

    fun onEvent(event: StatsEvent) {
        when (event) {
            is StatsEvent.OnSelectRange -> {
                selectedRange.value = event.range
                selectedPointIndex.value = null
            }

            is StatsEvent.OnSelectChartPoint -> {
                selectedPointIndex.value = event.index.coerceAtLeast(0)
            }

            StatsEvent.OnRefreshDate -> {
                val latestToday = statsCalculator.todayLocalDate()
                if (latestToday != todayLocalDate.value) {
                    todayLocalDate.value = latestToday
                    selectedPointIndex.value = null
                }
            }
        }
    }

    companion object {
        fun factory(
            statsRepository: StatsRepository,
            statsCalculator: StatsCalculator
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(StatsViewModel::class.java)) {
                    return StatsViewModel(
                        statsRepository = statsRepository,
                        statsCalculator = statsCalculator
                    ) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
