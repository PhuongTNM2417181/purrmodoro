# Statistics & Navigation Contracts (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`../plan.md`](../plan.md) | **Spec**: [`../spec.md`](../spec.md)

---

## 1. Repository Contract (`domain/repository/StatsRepository.kt` & `data/repository/RoomStatsRepository.kt`)

```kotlin
package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.FocusSessionRecord
import kotlinx.coroutines.flow.Flow

interface StatsRepository {
    /** Emits completed FOCUS sessions ordered newest-first (start_time DESC). */
    fun observeCompletedFocusSessions(): Flow<List<FocusSessionRecord>>

    /** Emits a live map of taskId -> title for Recent Sessions display. */
    fun observeTaskTitles(): Flow<Map<Long, String>>
}
```

- **`RoomStatsRepository`**: Reads `FocusSessionDao.observeCompletedFocusSessions()` and `TaskDao.observeAll()`, mapping Room entities into pure-Kotlin `FocusSessionRecord` and `Map<Long, String>` without exposing Room types outside `data/`.
- **`AppContainer.kt`**: Registers `val statsRepository: StatsRepository by lazy { RoomStatsRepository(focusSessionDao, taskDao) }` and `val statsCalculator: StatsCalculator by lazy { StatsCalculator(clockProvider) }`.

---

## 2. Pure-Kotlin Calculator Contract (`feature/stats/domain/StatsCalculator.kt`)

Must contain **zero** `android.*`, `java.time.*`, or `java.util.Date` imports; uses `ClockProvider` and `kotlinx.datetime.TimeZone`:

```kotlin
class StatsCalculator(
    private val clockProvider: ClockProvider,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault()
) {
    fun todayLocalDate(): LocalDate

    /** Returns eligible (mode == "FOCUS" && outcomeStatus == "COMPLETED") records. */
    fun filterEligible(sessions: List<FocusSessionRecord>): List<FocusSessionRecord>

    /** Local-date consecutive days ending today or yesterday (mid-day grace). */
    fun calculateStreak(
        sessions: List<FocusSessionRecord>,
        today: LocalDate = todayLocalDate()
    ): Int

    /** All-time KPI summary (Streak, Total Focus minutes, Completed count). */
    fun calculateSummary(
        sessions: List<FocusSessionRecord>,
        today: LocalDate = todayLocalDate()
    ): StatsSummary

    /** Zero-filled chronological daily buckets + Y-axis ceiling + X-axis ticks. */
    fun buildChartData(
        sessions: List<FocusSessionRecord>,
        range: StatsRange,
        today: LocalDate = todayLocalDate()
    ): ChartData

    /** Newest-first completed FOCUS items, capped at 20, with "Free Focus" fallback. */
    fun buildRecentSessions(
        sessions: List<FocusSessionRecord>,
        taskTitles: Map<Long, String>,
        today: LocalDate = todayLocalDate(),
        limit: Int = MAX_RECENT_SESSIONS // 20
    ): List<RecentSessionItem>

    fun formatDuration(totalMinutes: Int): String
    fun formatStreak(days: Int): String
    fun formatCompletedCount(count: Int): String
    fun formatTooltip(bucket: DailyFocusBucket, range: StatsRange): String
}
```

---

## 3. ViewModel & UI State Contract (`feature/stats/viewmodel/`)

`StatsViewModel` exposes a single `StateFlow<StatsUiState>` observed with `collectAsStateWithLifecycle()`:

```kotlin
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
```

- **Range Switch Reset & Empty Guard**: `StatsUiState` starts with `selectedPointIndex = 0`; once `chartData.buckets` is populated, `StatsViewModel` clamps or defaults `selectedPointIndex` to `chartData.buckets.lastIndex.coerceAtLeast(0)` (`today`). Handling `OnSelectRange(range)` updates `selectedRange`, rebuilds `chartData`, and resets `selectedPointIndex` to `chartData.buckets.lastIndex.coerceAtLeast(0)` (`today`).
- **Day 1 Empty State**: `isEmptyDayOne = summary.completedSessionsCount == 0`. While `isEmptyDayOne == true`, the chart header hides the tooltip pill and `StatsScreen` displays the Day 1 Empty State `PurrCard`.
- **Midnight / Resume Refresh**: `StatsScreen` dispatches `StatsEvent.OnRefreshDate` on `ON_RESUME` (via `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)`) so `StatsViewModel` refreshes `todayLocalDate` from `ClockProvider.nowEpochMs()` and recomputes `Streak`, `7d`/`30d` buckets, and relative timestamps cleanly across local midnight.
- **Manual DI Factory (`ViewModelProvider.Factory`)**: `StatsViewModel` exposes a companion `factory(statsRepository: StatsRepository, statsCalculator: StatsCalculator): ViewModelProvider.Factory` (no Hilt/Dagger) instantiated in `MainActivity.kt` via `viewModel(factory = StatsViewModel.factory(appContainer.statsRepository, appContainer.statsCalculator))`.

---

## 4. UI & Navigation Contracts (`feature/stats/ui/` & `core/navigation/NavGraph.kt`)

### `FocusAreaLineChart` (`feature/stats/ui/FocusAreaLineChart.kt`)
- Stateless composable taking `chartData: ChartData`, `selectedPointIndex: Int`, `onSelectPoint: (Int) -> Unit`, `modifier: Modifier = Modifier`.
- Safety guard: if `chartData.buckets.isEmpty()`, skip point-dot drawing and gesture snapping cleanly; resolve the active point safely via `chartData.buckets.getOrNull(selectedPointIndex)` (never unchecked `buckets[selectedPointIndex]`).
- Pure Compose `Canvas` (no Android View chart libraries) using `PurrmodoroTheme.colors`:
  - Horizontal dashed `Border` gridlines at `0m`, `yAxisMidMinutes`, and `yAxisMaxMinutes`.
  - Continuous `2.5.dp` `Primary` stroke (`StrokeCap.Round`, `StrokeJoin.Round`) + vertical gradient `Primary` fill (`0.28f` → `0.04f` alpha).
  - Point circles (`Surface` fill / `Primary` stroke; solid `Primary` highlight on `selectedPointIndex`).
  - `pointerInput` handling both tap and horizontal drag to snap to the closest index `0..buckets.lastIndex`.

### `NavGraph.kt` Integration (Shared File Coordination per `AGENTS.md` §4)
- Update `PurrmodoroNavShell` parameter from `statsContent: @Composable () -> Unit` to `statsContent: @Composable (onStartFocus: () -> Unit) -> Unit` so `StatsScreen`'s Day 1 Empty State `"Start Focus"` button navigates directly to `PurrmodoroRoute.FocusSession.createRoute()`.
- Coordinate this small signature update with Dev B before editing `NavGraph.kt` on `feat/16-stats-and-qa`.
