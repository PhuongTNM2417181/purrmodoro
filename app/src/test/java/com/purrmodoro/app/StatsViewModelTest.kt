package com.purrmodoro.app

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.model.FocusSessionRecord
import com.purrmodoro.app.domain.repository.StatsRepository
import com.purrmodoro.app.feature.stats.domain.StatsCalculator
import com.purrmodoro.app.feature.stats.domain.StatsRange
import com.purrmodoro.app.feature.stats.viewmodel.StatsEvent
import com.purrmodoro.app.feature.stats.viewmodel.StatsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val hcmZone = TimeZone.of("Asia/Ho_Chi_Minh")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeClock(var epochMs: Long) : ClockProvider {
        override fun nowEpochMs(): Long = epochMs
    }

    private class FakeStatsRepository(
        sessions: List<FocusSessionRecord> = emptyList(),
        titles: Map<Long, String> = emptyMap()
    ) : StatsRepository {
        val sessionsFlow = MutableStateFlow(sessions)
        val titlesFlow = MutableStateFlow(titles)

        override fun observeCompletedFocusSessions(): Flow<List<FocusSessionRecord>> = sessionsFlow
        override fun observeTaskTitles(): Flow<Map<Long, String>> = titlesFlow
    }

    private fun epochAt(date: String, hour: Int = 10, minute: Int = 0): Long {
        val local = LocalDate.parse(date)
        return LocalDateTime(local.year, local.monthNumber, local.dayOfMonth, hour, minute)
            .toInstant(hcmZone)
            .toEpochMilliseconds()
    }

    private fun session(
        id: Long,
        localDate: String,
        minutes: Int = 25,
        taskId: Long? = null
    ): FocusSessionRecord {
        val start = epochAt(localDate, 10, 0)
        return FocusSessionRecord(
            sessionId = id,
            taskId = taskId,
            mode = "FOCUS",
            outcomeStatus = "COMPLETED",
            actualDurationSec = minutes * 60,
            startTimeEpochMs = start,
            endTimeEpochMs = start + minutes * 60_000L,
            localDate = localDate,
            fishCoinsEarned = minutes
        )
    }

    @Test
    fun `transitions from Day 1 empty state to populated state when sessions emit`() = runTest {
        val repo = FakeStatsRepository()
        val calc = StatsCalculator(FakeClock(epochAt("2026-12-17")), hcmZone)
        val viewModel = StatsViewModel(repo, calc)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        runCurrent()

        assertTrue(viewModel.uiState.value.isEmptyDayOne)
        assertEquals(0, viewModel.uiState.value.summary.completedSessionsCount)

        repo.titlesFlow.value = mapOf(7L to "Write Specs")
        repo.sessionsFlow.value = listOf(session(1L, "2026-12-17", minutes = 50, taskId = 7L))
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.isEmptyDayOne)
        assertEquals(1, state.summary.streakDays)
        assertEquals(50, state.summary.totalFocusMinutes)
        assertEquals(1, state.summary.completedSessionsCount)
        assertEquals(6, state.selectedPointIndex)
        assertEquals("Thu: 50m (1 session)", state.tooltipText)
        assertEquals("Write Specs", state.recentSessions.single().taskTitle)

        collectJob.cancel()
    }

    @Test
    fun `OnSelectRange resets selectedPointIndex to today and updates bucket count`() = runTest {
        val repo = FakeStatsRepository(
            sessions = listOf(session(1L, "2026-12-17", minutes = 25))
        )
        val calc = StatsCalculator(FakeClock(epochAt("2026-12-17")), hcmZone)
        val viewModel = StatsViewModel(repo, calc)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        runCurrent()

        viewModel.onEvent(StatsEvent.OnSelectChartPoint(2))
        runCurrent()
        assertEquals(2, viewModel.uiState.value.selectedPointIndex)

        viewModel.onEvent(StatsEvent.OnSelectRange(StatsRange.MONTH_30D))
        runCurrent()

        val monthState = viewModel.uiState.value
        assertEquals(StatsRange.MONTH_30D, monthState.selectedRange)
        assertEquals(30, monthState.chartData.buckets.size)
        assertEquals(29, monthState.selectedPointIndex)
        assertEquals("Dec 17: 25m (1 session)", monthState.tooltipText)

        collectJob.cancel()
    }

    @Test
    fun `OnSelectChartPoint updates tooltipText for selected bucket`() = runTest {
        val repo = FakeStatsRepository(
            sessions = listOf(
                session(1L, "2026-12-13", minutes = 100), // Sunday, index 2
                session(2L, "2026-12-17", minutes = 25)   // Thursday, index 6
            )
        )
        val calc = StatsCalculator(FakeClock(epochAt("2026-12-17")), hcmZone)
        val viewModel = StatsViewModel(repo, calc)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        runCurrent()

        viewModel.onEvent(StatsEvent.OnSelectChartPoint(2))
        runCurrent()

        assertEquals(2, viewModel.uiState.value.selectedPointIndex)
        assertEquals("Sun: 100m (1 session)", viewModel.uiState.value.tooltipText)

        collectJob.cancel()
    }

    @Test
    fun `OnRefreshDate rolls streak and chart window forward across local midnight`() = runTest {
        val clock = FakeClock(epochAt("2026-12-17", hour = 23, minute = 59))
        val repo = FakeStatsRepository(
            sessions = listOf(
                session(1L, "2026-12-17", minutes = 25),
                session(2L, "2026-12-16", minutes = 25)
            )
        )
        val calc = StatsCalculator(clock, hcmZone)
        val viewModel = StatsViewModel(repo, calc)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        runCurrent()

        assertEquals(2, viewModel.uiState.value.summary.streakDays)
        assertEquals(LocalDate.parse("2026-12-17"), viewModel.uiState.value.chartData.buckets.last().date)

        // Advance to next day: mid-day grace keeps streak at 2, chart shifts to Dec 18
        clock.epochMs = epochAt("2026-12-18", hour = 0, minute = 5)
        viewModel.onEvent(StatsEvent.OnRefreshDate)
        runCurrent()

        assertEquals(2, viewModel.uiState.value.summary.streakDays)
        assertEquals(LocalDate.parse("2026-12-18"), viewModel.uiState.value.chartData.buckets.last().date)

        // Advance another day with Dec 18 missed: streak resets to 0
        clock.epochMs = epochAt("2026-12-19", hour = 8, minute = 0)
        viewModel.onEvent(StatsEvent.OnRefreshDate)
        runCurrent()

        assertEquals(0, viewModel.uiState.value.summary.streakDays)
        assertEquals(LocalDate.parse("2026-12-19"), viewModel.uiState.value.chartData.buckets.last().date)

        collectJob.cancel()
    }
}
