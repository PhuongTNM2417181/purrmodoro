# Tasks: Statistics & Streak (`005-statistics`)

**Input**: [`spec.md`](./spec.md), [`plan.md`](./plan.md)  
**Issue Mapping**: Each Phase maps 1:1 to a GitHub Code Issue so `/speckit.implement` can execute one Issue at a time.

---

## Phase 1: Stats Repository & Calculator (Issue `#16`)

- [ ] **T001** Create `domain/repository/StatsRepository.kt` and `data/repository/RoomStatsRepository.kt` exposing reactive `FocusSession` + `Task` title streams, and register in `AppContainer.kt`.
- [ ] **T002** Implement `feature/stats/domain/StatsCalculator.kt` (pure Kotlin + `kotlinx-datetime`): local-date `Streak` (`>= 1` completed `FOCUS`/day), `Total Focus`, `Completed` count, and `7d`/`30d` daily bucket series.
- [ ] **T003** Write `app/src/test/java/com/purrmodoro/app/StatsCalculatorTest.kt` covering consecutive streaks, mid-day grace, missed-day reset, `BREAK`/`GIVEN_UP` exclusions, and `7d`/`30d` zero-filled buckets.

---

## Phase 2: Stats Screen & Canvas Area Line Chart (Issue `#17`)

- [ ] **T004** Create `feature/stats/viewmodel/StatsUiState.kt` and `StatsViewModel.kt` (single `StateFlow<StatsUiState>`, `Week (7d)` / `Month (30d)` toggle, no `android.*` imports).
- [ ] **T005** Build `feature/stats/ui/FocusAreaLineChart.kt` using pure Compose `Canvas` (dashed gridlines, translucent `Primary` area fill, tap/drag point selection with tooltip).
- [ ] **T006** Build `feature/stats/ui/StatsScreen.kt` with 3 KPI cards (`Streak`, `Total Focus`, `Completed`), `Week`/`Month` toggle, `Recent Sessions` list, and Day 1 Empty State (`0m`), and wire into `NavGraph.kt`.
