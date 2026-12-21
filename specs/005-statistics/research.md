# Research & Architectural Decisions (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Spec**: [`spec.md`](./spec.md)

---

## D1 — `kotlinx-datetime` Dependency (`0.6.2`) & Injectable `TimeZone`

- **Decision**: Add `org.jetbrains.kotlinx:kotlinx-datetime:0.6.2` to `gradle/libs.versions.toml` and `app/build.gradle.kts` in Phase 1 (`#16`), and inject `TimeZone` (default `TimeZone.currentSystemDefault()`) alongside `ClockProvider` into `StatsCalculator`.
- **Rationale**:
  - `constitution.md` requires `kotlinx-datetime` for all local-date calculations (`Streak`, `7d`/`30d` bucketing, relative session timestamps) and prohibits `java.time.*` / `java.util.Date` in `domain/` and ViewModels.
  - `gradle/libs.versions.toml` does not yet declare `kotlinx-datetime`. Pinning `0.6.2` provides stable `Instant.fromEpochMilliseconds(...)`, `toLocalDateTime(timeZone)`, `LocalDate.parse(...)`, and `LocalDate.minus(1, DateTimeUnit.DAY)` on Kotlin `2.2.10` without requiring experimental `kotlin.time.Instant` opt-in introduced in `0.7.x`.
  - Injecting `TimeZone` lets `StatsCalculatorTest` verify UTC+7, UTC-5, DST transitions, and midnight rollovers deterministically without mutating `java.util.TimeZone.setDefault(...)`.
- **Alternatives considered**:
  - Manual epoch-millisecond day division (`epochMs / 86_400_000L`): Breaks across non-UTC timezones and DST shifts.
  - `java.time.LocalDate`: Prohibited in `domain/` and ViewModels by KMP/iOS-ready constitution guardrails.

---

## D2 — Duration Basis (`actualDuration / 60`) & All-Time KPI Scope

- **Decision**: Compute focus minutes per eligible session using integer division `actualDuration / 60` (`COMPLETED` `FOCUS` sessions always have `actual_duration == planned_duration`, a whole multiple of `60` seconds between `25..300` minutes). Keep `Total Focus` and `Completed` KPI cards **all-time** above the `Week (7d)` / `Month (30d)` switcher, while the chart tooltip reports the selected day's minutes and session count.
- **Rationale**:
  - Using `actualDuration` (rather than `plannedDuration`) keeps a single consistent duration source across KPIs, daily chart buckets, and `Recent Sessions` rows.
  - Keeping the 3 KPI cards (`Streak`, `Total Focus`, `Completed`) above the `Week (7d)` / `Month (30d)` toggle matches `ui-guidelines.md` §5.6: users see stable global milestones at the top and switch the trend chart below without KPI numbers jumping unexpectedly.
- **Alternatives considered**:
  - Recomputing `Total Focus` and `Completed` per selected `7d`/`30d` window: Confuses users when `Streak` stays `45 days` while `Completed` drops to `7 sessions`.

---

## D3 — Reusing Existing `FocusSessionDao.observeCompletedFocusSessions()`

- **Decision**: Back `RoomStatsRepository` with the existing `FocusSessionDao.observeCompletedFocusSessions()` (which already filters `WHERE mode = 'FOCUS' AND outcome_status = 'COMPLETED' ORDER BY start_time DESC`) and `TaskDao.observeAll()`, performing date-window slicing and `taskId -> title` lookup in `StatsCalculator`.
- **Rationale**:
  - Zero Room schema, entity, or DAO changes are needed, avoiding cross-developer merge conflicts in `data/local/` and `PurrmodoroDatabase.kt`.
  - Filtering exclusively to `FOCUS` + `COMPLETED` aligns with `ui-guidelines.md` §5.6 ("completed Focus sessions") and keeps `GIVEN_UP`/`SKIPPED`/`BREAK` noise out of `Recent Sessions` and metrics.
  - Deleting a `Task` triggers `ON DELETE SET NULL` on `FocusSession.task_id`, so `observeCompletedFocusSessions()` retains the session and `StatsCalculator` resolves missing/null `taskId` cleanly to `"Free Focus"`.
- **Alternatives considered**:
  - Adding custom SQL `SUM` / `GROUP BY local_date` queries in `FocusSessionDao`: Splits streak/bucket logic between SQLite and Kotlin, duplicating rules that `StatsCalculatorTest` must verify in pure Kotlin.

---

## D4 — Pure Compose `Canvas` Chart Scaling & Gesture Snapping

- **Decision**: Render `FocusAreaLineChart` purely with Compose `Canvas` + `TextMeasurer` / layout axis labels, using clean integer Y-axis ceilings (`60`, `90`, `120`, `180`, `240`, ...) with 3 dashed `Border` gridlines (`0m`, `yAxisMax / 2`, `yAxisMax`), 7 weekday labels for `Week (7d)`, 3 evenly spaced `"MMM d"` labels at 15-day intervals (indices `0, 15, 29`) for `Month (30d)`, and `detectTapGestures` + `detectHorizontalDragGestures` index snapping.
- **Rationale**:
  - Complies strictly with `constitution.md` ("Charts MUST be drawn using pure Compose `Canvas`").
  - `60` minimum Y-axis ceiling guarantees `yAxisMax / 2` is always an integer (`>= 30`), avoids divide-by-zero when all days are `0m`, and ensures a `0m` flat baseline sits cleanly on the X-axis.
  - `3` ticks at 15-day intervals in `Month (30d)` prevent label collision on `360.dp` narrow phones.
- **Alternatives considered**:
  - Drawing all `30` date labels in `Month (30d)`: Unreadable overlap on `360.dp` screens.
  - Third-party Android View charting libraries (`MPAndroidChart` / `Vico`): Disallowed by `constitution.md` for KMP/iOS readiness.

---

## D5 — Shared Streak Reuse for Cafe Home HUD

- **Decision**: Expose `StatsRepository` and `StatsCalculator` via `AppContainer` so `CafeViewModel` (`#10`) can observe the exact same local-date `Streak` count for the Cafe Home floating `Streak Pill` (`Xd`), without reimplementing streak logic in `feature/cafe/`.
- **Rationale**: Prevents streak drift between the Cafe Home `Xd` badge and the `Stats` screen `Streak` KPI card (`constitution.md` DRY + single source of truth).
- **Alternatives considered**:
  - Separate streak query inside `CafeRepository`: Duplicates `kotlinx-datetime` mid-day grace rules in two places.
