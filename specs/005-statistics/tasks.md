# Tasks: Statistics & Streak (`005-statistics`)

**Input**: [`spec.md`](./spec.md), [`plan.md`](./plan.md), [`research.md`](./research.md), [`data-model.md`](./data-model.md), [`contracts/stats-contracts.md`](./contracts/stats-contracts.md)  
**Issue Mapping**: Each Phase maps 1:1 to a GitHub Code Issue so `/speckit-implement` can execute one Issue at a time on `feat/16-stats-and-qa`.

---

## Phase 1: Stats Repository & Calculator (Issue `#16` — `[US1]`)

**Goal**: Pure-Kotlin local-date Streak, all-time KPIs, `7d`/`30d` zero-filled daily buckets, Recent Sessions projection, Room-backed `StatsRepository`, and `StatsCalculatorTest`.  
**Independent Test**: `.\gradlew.bat testDebugUnitTest --tests "com.purrmodoro.app.StatsCalculatorTest"` passes 100% of streak, mid-day grace, exclusion, `7d`/`30d` bucket, and Recent Sessions unit tests.

- [X] **T001** [US1] Add `org.jetbrains.kotlinx:kotlinx-datetime:0.6.2` to `gradle/libs.versions.toml` and `app/build.gradle.kts` per `research.md` (D1).
- [X] **T002** [P] [US1] Create `app/src/main/java/com/purrmodoro/app/domain/model/FocusSessionRecord.kt` (`FocusSessionRecord.mode`, `FocusSessionRecord.outcomeStatus`, `FocusSessionRecord.actualDurationSec`, `FocusSessionRecord.startTimeEpochMs`, `FocusSessionRecord.endTimeEpochMs`, `FocusSessionRecord.localDate`, `FocusSessionRecord.fishCoinsEarned` per `data-model.md`) and `app/src/main/java/com/purrmodoro/app/feature/stats/domain/StatsModels.kt` (`StatsRange.dayCount`, `StatsSummary.streakDays`, `StatsSummary.totalFocusMinutes`, `StatsSummary.completedSessionsCount`, `DailyFocusBucket.date`, `DailyFocusBucket.totalMinutes`, `DailyFocusBucket.sessionCount`, `DailyFocusBucket.isToday`, `ChartData.buckets`, `ChartData.yAxisMaxMinutes`, `ChartData.yAxisMidMinutes`, `ChartData.xAxisTicks`, `RecentSessionItem.taskTitle`, `RecentSessionItem.timestampLabel`, `RecentSessionItem.durationLabel`, `RecentSessionItem.fishCoinsEarned` per `data-model.md`).
- [X] **T003** [P] [US1] Create `app/src/main/java/com/purrmodoro/app/domain/repository/StatsRepository.kt` (importing `domain/model/FocusSessionRecord.kt`) and `app/src/main/java/com/purrmodoro/app/data/repository/RoomStatsRepository.kt` mapping `FocusSessionEntity.mode`, `FocusSessionEntity.outcomeStatus`, `FocusSessionEntity.taskId`, `FocusSessionEntity.localDate`, `FocusSessionEntity.actualDuration`, `FocusSessionEntity.startTime`, `FocusSessionEntity.endTime`, `FocusSessionEntity.fishCoinsEarned`, `TaskEntity.taskId`, and `TaskEntity.title` (per `data-model.md` & `contracts/stats-contracts.md` §1) from `FocusSessionDao.observeCompletedFocusSessions()` and `TaskDao.observeAll()`, and register `statsRepository` and `statsCalculator` in `app/src/main/java/com/purrmodoro/app/core/di/AppContainer.kt`.
- [X] **T004** [US1] Implement `app/src/main/java/com/purrmodoro/app/feature/stats/domain/StatsCalculator.kt` (pure Kotlin + `kotlinx-datetime`, zero `android.*`/`java.time.*`/`java.util.Date`, injectable `ClockProvider` & `TimeZone`): session eligibility filter on `FocusSessionRecord.mode` & `FocusSessionRecord.outcomeStatus`, local-date `Streak` via `FocusSessionRecord.localDate` with mid-day grace & future-date guard, all-time `StatsSummary.streakDays`, `StatsSummary.totalFocusMinutes` (`FocusSessionRecord.actualDurationSec / 60`), and `StatsSummary.completedSessionsCount`, `7d`/`30d` zero-filled `DailyFocusBucket.totalMinutes` & `DailyFocusBucket.sessionCount` into `ChartData.buckets` + `ChartData.yAxisMaxMinutes` + `ChartData.yAxisMidMinutes` + `ChartData.xAxisTicks`, and `RecentSessionItem` projection (`RecentSessionItem.taskTitle` `"Free Focus"` fallback, `RecentSessionItem.timestampLabel` from `start_time`, `RecentSessionItem.durationLabel`, `RecentSessionItem.fishCoinsEarned`) capped at `20` per `data-model.md` & `contracts/stats-contracts.md` §2.
- [X] **T005** [US1] Write `app/src/test/java/com/purrmodoro/app/StatsCalculatorTest.kt` covering consecutive streaks, same-day multi-session deduplication, mid-day grace (`yesterday` active, `today` empty), missed-day reset, month/year/leap-year boundaries (`Feb 28` → `Feb 29` → `Mar 1`, `Dec 31` → `Jan 1`), device clock rollback (future `localDate` ignored), `BREAK`/`GIVEN_UP`/`SKIPPED` exclusions, `7d`/`30d` zero-filled buckets, `yAxisMaxMinutes` scaling (`0`, `45`, `100`, `250`), Recent Sessions ordering/20-item cap/`"Free Focus"` fallback, and KPI/tooltip formatters.

---

## Phase 2: Stats Screen & Canvas Area Line Chart (Issue `#17` — `[US2]`)

**Goal**: Reactive `StatsViewModel`, pure Compose `Canvas` `FocusAreaLineChart`, `StatsScreen` (3 KPI cards, `Week`/`Month` toggle, `Recent Sessions`, Day 1 Empty State), and `NavGraph.kt` integration.  
**Independent Test**: Verify `StatsScreen` in Light Mode & Espresso Night Dark Mode with `0` sessions (Day 1 Empty State `0m` + `"Start Focus"`) and multi-day sessions (`Week (7d)`/`Month (30d)` switching, Canvas tap/drag tooltip updates, `Recent Sessions` list, rotation, and `360.dp` width).

- [X] **T006** [US2] Create `app/src/main/java/com/purrmodoro/app/feature/stats/viewmodel/StatsUiState.kt` (`selectedPointIndex = 0` default) and `app/src/main/java/com/purrmodoro/app/feature/stats/viewmodel/StatsViewModel.kt` (single `StateFlow<StatsUiState>`, `StatsEvent.OnSelectRange` resetting `selectedPointIndex` to `today`, `StatsEvent.OnSelectChartPoint`, `StatsEvent.OnRefreshDate` refreshing `todayLocalDate` from `ClockProvider`, companion `factory(statsRepository, statsCalculator): ViewModelProvider.Factory`, zero `android.*`/`java.time.*`/`java.util.Date` imports) per `contracts/stats-contracts.md` §3.
- [X] **T007** [P] [US2] Build `app/src/main/java/com/purrmodoro/app/feature/stats/ui/FocusAreaLineChart.kt` using pure Compose `Canvas` and `PurrmodoroTheme` tokens (`Border` dashed horizontal gridlines at `0m` / `ChartData.yAxisMidMinutes` / `ChartData.yAxisMaxMinutes`, `2.5.dp` rounded `Primary` line, vertical gradient `Primary` area fill `28%`→`4%`, `Surface`/`Primary` data dots, tap & horizontal drag gesture snap updating tooltip, `7` weekdays for `7d` and `3` `"MMM d"` ticks (every 15 days) for `30d`, flat `0m` baseline, and `buckets.isEmpty()` / `buckets.getOrNull(selectedPointIndex)` safety guard).
- [X] **T008** [US2] Build `app/src/main/java/com/purrmodoro/app/feature/stats/ui/StatsScreen.kt` observing `StateFlow<StatsUiState>` via `collectAsStateWithLifecycle()` and dispatching `StatsEvent.OnRefreshDate` on `ON_RESUME` (`LifecycleEventEffect(Lifecycle.Event.ON_RESUME)`): top 3 KPI `PurrCard`s (`Streak`, `Total Focus`, `Completed`), `Week (7d)` / `Month (30d)` segmented toggle, `FocusAreaLineChart` card (hiding tooltip pill when `isEmptyDayOne == true`), `Recent Sessions` `PurrCard` list (`RecentSessionItem.taskTitle`, `RecentSessionItem.timestampLabel` from `start_time`, `RecentSessionItem.durationLabel`, `+XX` `AccentCoin` from `RecentSessionItem.fishCoinsEarned`), and Day 1 Empty State (`"Complete your first Focus session to see your progress!"` + `"Start Focus"` `PurrButton`).
- [X] **T009** [US2] Wire `StatsScreen` (updating `statsContent` in `app/src/main/java/com/purrmodoro/app/core/navigation/NavGraph.kt` to pass `onStartFocus` after coordinating shared-file edit per `AGENTS.md` §4) and instantiate `StatsViewModel` via `viewModel(factory = StatsViewModel.factory(...))` in `app/src/main/java/com/purrmodoro/app/MainActivity.kt`, update `AGENTS.md` §1.1 Repo Map (add `domain/model/FocusSessionRecord.kt`, remove `[planned]` on `feature/stats/` and `domain/repository/`), and run full Light/Dark Mode, rotation, and `360.dp` manual QA per `quickstart.md`.

---

## Dependencies & Execution Order

- **Phase Order**: Phase 1 (`#16`: `T001` → `T002`/`T003` → `T004` → `T005`) → Phase 2 (`#17`: `T006` → `T007`/`T008` → `T009`).
- **Parallel Opportunities**: `T002` and `T003` can run in parallel after `T001`; `T007` (`FocusAreaLineChart.kt`) can be drafted in parallel with `T006` (`StatsUiState.kt`).
- **Shared File Coordination**: `T003` touches `AppContainer.kt` and `T009` touches `NavGraph.kt` / `MainActivity.kt` / `AGENTS.md` — coordinate with Dev B before editing shared files per `AGENTS.md` §4.
- **Verification Gate (before every commit & PR)**:
  ```powershell
  .\gradlew.bat assembleDebug
  .\gradlew.bat testDebugUnitTest
  ```
