# Implementation Plan: Statistics & Streak (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Code Branch**: `feat/16-stats-and-qa` (`#16`, `#17`)  
**Spec**: [`spec.md`](./spec.md)  
**Design Artifacts**: [`research.md`](./research.md) · [`data-model.md`](./data-model.md) · [`contracts/stats-contracts.md`](./contracts/stats-contracts.md) · [`quickstart.md`](./quickstart.md)

---

## 1. Technical Context

- **Architecture**: Single-module MVVM + UDF (`StateFlow<StatsUiState>`, `collectAsStateWithLifecycle()`), Manual DI via `AppContainer`.
- **Date & Time**: Add `org.jetbrains.kotlinx:kotlinx-datetime:0.6.2` to `gradle/libs.versions.toml` and `app/build.gradle.kts` (`#16`).
- **KMP / iOS-Ready**: `StatsRepository`, `FocusSessionRecord`, `StatsModels`, `StatsCalculator`, and `StatsViewModel` MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`. Use `kotlinx-datetime` (`LocalDate`, `Instant`, `TimeZone`, `DateTimeUnit.DAY`), `ClockProvider.nowEpochMs(): Long`, and epoch millis `Long`.
- **Persistence**: Read-only access to existing Room DAOs (`FocusSessionDao.observeCompletedFocusSessions()`, `TaskDao.observeAll()`) via `RoomStatsRepository` — zero Room schema or migration changes required.
- **Charts & Theme**: Pure Compose `Canvas` (`FocusAreaLineChart.kt`) with `PurrmodoroTheme` tokens and `core/ui/components/` (`PurrCard`, `PurrButton`); no third-party Android View chart libraries.

---

## 2. Constitution Check

- [x] **Offline-First**: Reads exclusively from local `PurrmodoroDatabase` (`purrmodoro.db`); zero network/backend calls.
- [x] **Single-Module MVVM + UDF & Manual DI**: `StatsViewModel` exposes one `StateFlow<StatsUiState>` wired via `AppContainer`; no Hilt/Dagger, no `Context`/`Activity` in ViewModel.
- [x] **Repository Boundary**: `RoomStatsRepository` is the sole layer accessing `FocusSessionDao` and `TaskDao`; domain & ViewModel consume pure-Kotlin `FocusSessionRecord` models.
- [x] **KMP / iOS-Ready**: Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports in `domain/`, `feature/stats/domain/`, and `feature/stats/viewmodel/`.
- [x] **UI & Assets**: Pure Compose `Canvas` chart + `PurrmodoroTheme` tokens (`Primary`, `Border`, `Surface`, `AccentCoin`, `TextPrimary`, `TextSecondary`) with zero hardcoded `Color(0x...)` in `feature/stats/`.
- [x] **Mandatory Tests**: `StatsCalculatorTest` covers local-date Streak, mid-day grace, missed-day reset, month/year/leap-year boundaries, clock rollback, `BREAK`/`GIVEN_UP` exclusions, `7d`/`30d` zero-filled buckets, Y-axis scaling, and Recent Sessions mapping.

---

## 3. Package & File Structure

```text
gradle/
└── libs.versions.toml                            # Add kotlinx-datetime 0.6.2 (#16)
app/
├── build.gradle.kts                              # Implementation dependency kotlinx-datetime (#16)
└── src/
    ├── main/java/com/purrmodoro/app/
    │   ├── core/
    │   │   ├── di/
    │   │   │   └── AppContainer.kt               # Register statsRepository & statsCalculator (#16)
    │   │   └── navigation/
    │   │       └── NavGraph.kt                   # Wire StatsScreen + onStartFocus CTA (#17)
    │   ├── MainActivity.kt                       # Instantiate StatsViewModel via StatsViewModel.factory(...) (#17)
    │   ├── domain/
    │   │   ├── model/
    │   │   │   └── FocusSessionRecord.kt         # Shared pure-Kotlin session projection (#16)
    │   │   └── repository/
    │   │       └── StatsRepository.kt            # Repository interface (#16)
    │   ├── data/
    │   │   └── repository/
    │   │       └── RoomStatsRepository.kt        # Room-backed FocusSession/Task stream mapper (#16)
    │   └── feature/
    │       └── stats/
    │           ├── domain/
    │           │   ├── StatsModels.kt            # Feature models: StatsRange, StatsSummary, DailyFocusBucket, ChartData, RecentSessionItem (#16)
    │           │   └── StatsCalculator.kt        # Streak, KPIs, 7d/30d buckets, Recent Sessions (#16)
    │           ├── viewmodel/
    │           │   ├── StatsUiState.kt           # Immutable UI state + StatsEvent (#17)
    │           │   └── StatsViewModel.kt         # StateFlow<StatsUiState> + range/point selection (#17)
    │           └── ui/
    │               ├── FocusAreaLineChart.kt     # Pure Compose Canvas Area Line Chart + tooltip (#17)
    │               └── StatsScreen.kt            # 3 KPI cards, toggle, Recent Sessions, Empty State (#17)
    └── test/java/com/purrmodoro/app/
        └── StatsCalculatorTest.kt                # Mandatory JUnit4 unit tests (#16)
```

---

## 4. Data & State Flow

1. **Reactive Observation (`RoomStatsRepository`)**:
   - `FocusSessionDao.observeCompletedFocusSessions()` streams `FocusSessionEntity` rows (`mode = 'FOCUS' AND outcome_status = 'COMPLETED'`, ordered `start_time DESC`) mapped to `FocusSessionRecord`.
   - `TaskDao.observeAll()` streams `TaskEntity` rows mapped to `Map<Long, String>` (`taskId -> title`).
2. **Domain Aggregation (`StatsCalculator`)**:
   - `filterEligible` guards against any non-`FOCUS` / non-`COMPLETED` record passed directly in tests or callers.
   - `calculateStreak` deduplicates `localDate` (`YYYY-MM-DD`, ignoring dates `> today`), anchors on `today` or `yesterday` (mid-day grace), and counts consecutive backward days via `LocalDate.minus(1, DateTimeUnit.DAY)`.
   - `calculateSummary` computes all-time `totalFocusMinutes` (`sumOf { actualDurationSec / 60 }`), `completedSessionsCount`, and `streakDays`.
   - `buildChartData` emits `7` or `30` zero-filled chronological `DailyFocusBucket`s ending on `today`, computes `yAxisMaxMinutes` (`60` min floor, `30m`/`60m` step rounding), and builds X-axis ticks (`7` weekdays or `3` `"MMM d"` ticks at 15-day intervals).
   - `buildRecentSessions` joins `taskTitles` (`"Free Focus"` fallback when `taskId == null` or deleted) and caps at `20` newest sessions.
3. **ViewModel State (`StatsViewModel`)**:
   - Combines `observeCompletedFocusSessions()`, `observeTaskTitles()`, `selectedRange` (`MutableStateFlow(StatsRange.WEEK_7D)`), `selectedPointIndex` (`MutableStateFlow<Int?>(null)` defaulting to `today`), and `todayLocalDate` (refreshed via `StatsEvent.OnRefreshDate` when `StatsScreen` enters `ON_RESUME`).
   - Switching `StatsRange` resets `selectedPointIndex` to `null` (resolving to `today` index `6` or `29`) and updates `tooltipText`.
4. **UI Rendering (`StatsScreen` & `FocusAreaLineChart`)**:
   - Observes `StatsUiState` via `collectAsStateWithLifecycle()`.
   - Renders 3 KPI `PurrCard`s, `Week (7d)` / `Month (30d)` segmented toggle, `FocusAreaLineChart` (`Canvas` dashed gridlines, `Primary` curve + gradient fill, tap/drag point selection), and either `Recent Sessions` (`<= 20` `PurrCard`s) or the Day 1 Empty State `PurrCard` with `"Start Focus"` navigating to `FocusSession`.
