# Feature Specification: Statistics & Streak (`005-statistics`)

**Feature Branch**: `spec/002-005-timer-stats`  
**Spec Issue**: `#7`  
**Code Issues**: `#16`, `#17`  
**Created**: 2026-12-16  
**Updated**: 2026-12-17  
**Status**: Ready for Review  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)

---

## 1. Purpose & Scope

`005-statistics` defines the **Statistics & Streak** vertical slice for Purrmodoro:
1. **Local-Date Streak Calculation (`StatsCalculator`)**: Consecutive calendar days with `>= 1` `COMPLETED` `FOCUS` session using `kotlinx-datetime` in the device's local timezone, including mid-day grace while today's session is still pending.
2. **3 KPI Summary Cards**: `Streak` (consecutive days), `Total Focus` (all-time cumulative focused duration), and `Completed` (all-time completed focus session count).
3. **Week (`7d`) / Month (`30d`) Aggregation & Pure Compose `Canvas` Area Line Chart**: Contiguous zero-filled daily minute buckets, clean integer Y-axis ceiling, dashed `Border` gridlines, translucent `Primary` area fill, and interactive tap/drag point tooltip.
4. **Recent Sessions List & Day 1 Empty State**: Reverse-chronological completed `FOCUS` history (capped at the 20 most recent items) displaying live `Task.title`, saved `task_title_snapshot` for deleted tasks, or `"Free Focus"` for unlinked sessions, plus an encouraging `0m` Day 1 Empty State with a `Start Focus` CTA.

---

## Clarifications

### Session 2026-12-17
- Q: Should Total Focus and Completed KPI cards show all-time totals or filter by the selected Week (7d) / Month (30d) period? → A: Option A — All-Time totals for both Total Focus and Completed across all completed FOCUS sessions; the Week (7d) / Month (30d) switcher controls only the Area Line Chart below.
- Q: What should the Recent Sessions list include and how should it be bounded? → A: Option A — Only completed FOCUS sessions (mode == "FOCUS" && outcome_status == "COMPLETED"), ordered newest-first, capped at the 20 most recent all-time entries (aligns with ui-guidelines.md §5.6 and reuses FocusSessionDao.observeCompletedFocusSessions() with zero DAO changes).
- Q: For midnight-crossing sessions and overnight app resume, should Recent Sessions show end_time or start_time and should todayLocalDate auto-refresh on ON_RESUME? → A: Option B — Keep start_time for the Recent Sessions timestamp caption (e.g., "Yesterday · 23:50" even though local_date counts toward completion day for Streak/chart), AND automatically refresh todayLocalDate via StatsEvent.OnRefreshDate whenever StatsScreen enters ON_RESUME so Streak and 7d/30d windows roll over across midnight without restarting the app.

---

## 2. Clarified Business Rules & Formulas

All domain calculations in `005-statistics` MUST follow these exact rules without inventing alternative formulas during implementation:

### 2.1 Session Eligibility Filter
- Only `FocusSession` rows where `mode == "FOCUS"` **AND** `outcome_status == "COMPLETED"` are eligible for `Streak`, `Total Focus`, `Completed`, `Week (7d)` / `Month (30d)` chart buckets, and `Recent Sessions`.
- Excluded sessions:
  - All `BREAK` sessions (`COMPLETED` or `SKIPPED`).
  - All `FOCUS` sessions with `outcome_status == "GIVEN_UP"`.
  - Focus sessions cancelled within the `15s` Grace Period (`CANCEL` discards the session and never persists a `FocusSession` row).

### 2.2 Local-Date Streak Formula (`kotlinx-datetime`)
1. **Calendar Day Mapping**:
   - Each eligible `FocusSession` contributes its persisted `local_date` (`YYYY-MM-DD`, ISO-8601 local date recorded at session completion in the device's local timezone).
   - Parse each `local_date` into `kotlinx.datetime.LocalDate` and deduplicate into a `Set<LocalDate>` (`completedDates`). Multiple completed `FOCUS` sessions on the same local date count as `1` active streak day.
   - Ignore any `LocalDate` strictly greater than `todayLocalDate` (defensive guard against manual device clock rollback).
2. **Reference Today**:
   - Derive `todayLocalDate` from `ClockProvider.nowEpochMs()` converted via `kotlinx-datetime` using an injectable `TimeZone` (defaulting to `TimeZone.currentSystemDefault()` in production).
3. **Anchor & Mid-Day Grace**:
   - If `todayLocalDate in completedDates`: start counting backward from `cursor = todayLocalDate`.
   - Else if `todayLocalDate.minus(1, DateTimeUnit.DAY) in completedDates`: start counting backward from `cursor = yesterday` (`todayLocalDate - 1 day`). This preserves the user's existing streak until `23:59:59` local time rather than resetting it to `0` mid-day before they finish today's session.
   - Else (neither today nor yesterday has a completed `FOCUS` session): `streak = 0`.
4. **Backward Counting Loop**:
   - Initialize `streak = 0`. While `cursor in completedDates`, increment `streak += 1` and step `cursor = cursor.minus(1, DateTimeUnit.DAY)`.
   - Using `LocalDate.minus(1, DateTimeUnit.DAY)` natively handles month boundaries (28/29/30/31 days), year rollovers (`Jan 1` → `Dec 31`), and leap years (`Feb 29`).

### 2.3 Three KPI Summary Cards
Positioned above the `Week (7d)` / `Month (30d)` period switcher, representing the user's global milestones across all recorded history (`Streak` is live consecutive days; `Total Focus` and `Completed` are all-time totals):

| KPI Card | Formula | Display Formatting | Subtitle |
| :--- | :--- | :--- | :--- |
| **Streak** | `calculateStreak(eligibleSessions, todayLocalDate)` | `"$streak ${if (streak == 1) "day" else "days"}"` (e.g., `"0 days"`, `"1 day"`, `"14 days"`) | `"≥1 Focus/day"` |
| **Total Focus** | `sumOf { it.actualDuration / 60 }` (integer minutes across all eligible sessions; for `COMPLETED` `FOCUS` sessions `actual_duration == planned_duration`, always whole minutes `25..300`) | `0` → `"0m"`; `1..59` → `"${m}m"`; `>= 60 && m == 0` → `"${h}h"`; `>= 60 && m > 0` → `"${h}h ${m}m"` (e.g., `"25m"`, `"2h"`, `"2h 15m"`) | `"All-time focus"` |
| **Completed** | `eligibleSessions.size` | `"$count ${if (count == 1) "session" else "sessions"}"` (e.g., `"0 sessions"`, `"1 session"`, `"12 sessions"`) | `"Focus sessions"` |

### 2.4 Week (`7d`) / Month (`30d`) Aggregation & Canvas Area Line Chart
1. **Window & Buckets**:
   - `WEEK_7D` (default): `7` contiguous calendar days `[todayLocalDate - 6 days .. todayLocalDate]` in chronological order (oldest at index `0`, `todayLocalDate` at index `6`).
   - `MONTH_30D`: `30` contiguous calendar days `[todayLocalDate - 29 days .. todayLocalDate]` in chronological order (oldest at index `0`, `todayLocalDate` at index `29`).
   - Each `DailyFocusBucket` contains: `date: LocalDate`, `totalMinutes: Int` (`sumOf { it.actualDuration / 60 }` for eligible sessions with `localDate == date`, `0` if none), `sessionCount: Int`, and `isToday: Boolean` (`date == todayLocalDate`).
2. **Y-Axis Ceiling (`yAxisMaxMinutes`)**:
   - Let `maxMinutes = buckets.maxOfOrNull { it.totalMinutes } ?: 0`.
   - If `maxMinutes == 0`: `yAxisMaxMinutes = 60` (chart draws a flat `0m` baseline along the X-axis).
   - If `maxMinutes in 1..120`: round up to the nearest multiple of `30`, minimum `60` (i.e. `((maxMinutes + 29) / 30 * 30).coerceAtLeast(60)` → `60`, `90`, or `120`).
   - If `maxMinutes > 120`: round up to the nearest multiple of `60` (i.e. `((maxMinutes + 59) / 60) * 60` → `180`, `240`, `300`, ...).
   - Draw `3` horizontal dashed `Border` gridlines at `0m`, `yAxisMaxMinutes / 2` (always an exact integer: `30`, `45`, `60`, `90`, `120`, ...), and `yAxisMaxMinutes`.
3. **X-Axis Labels**:
   - `WEEK_7D`: Show all `7` 3-letter weekday abbreviations (`Mon`, `Tue`, `Wed`, `Thu`, `Fri`, `Sat`, `Sun`) derived from `LocalDate.dayOfWeek`.
   - `MONTH_30D`: Show `3` spaced `"MMM d"` labels at 15-day intervals (indices `0`, `15`, `29` — e.g., `"Nov 18"`, `"Dec 3"`, `"Dec 17"`) derived via pure-Kotlin month mapping so labels never collide on `360.dp` screens.
4. **Interactive Selection & Tooltip**:
   - Default selected index is the last bucket (`todayLocalDate`: index `6` for `WEEK_7D`, index `29` for `MONTH_30D`). Switching between `Week (7d)` and `Month (30d)` resets selection to `todayLocalDate`.
   - Tapping or horizontally dragging across the chart area snaps to the nearest bucket index `0..lastIndex` and updates the header tooltip pill:
     - `WEEK_7D`: `"$dayShort: ${totalMinutes}m (${sessionCount} ${if (sessionCount == 1) "session" else "sessions"})"` (e.g., `"Sun: 100m (3 sessions)"`).
     - `MONTH_30D`: `"$monthShort $dayOfMonth: ${totalMinutes}m (${sessionCount} ${if (sessionCount == 1) "session" else "sessions"})"` (e.g., `"Dec 17: 100m (3 sessions)"`).
5. **Canvas Visual Rules**:
   - Pure Compose `Canvas` using `PurrmodoroTheme` tokens only (no Android View chart libraries).
   - Continuous `2.5.dp` `Primary` stroke (`StrokeCap.Round`, `StrokeJoin.Round`), vertical gradient `Primary` shaded area fill (`28%` alpha down to `4%` alpha) beneath the curve down to the `0m` baseline, and data point circles (`Surface` fill, `Primary` stroke; selected/active point highlighted with solid `Primary` fill).

### 2.5 Recent Sessions List & Day 1 Empty State
1. **Recent Sessions List**:
   - Source: Eligible (`FOCUS` + `COMPLETED`) sessions ordered newest-first (`start_time DESC`), capped at the most recent **20** items for display (KPIs and chart continue aggregating full history / selected window).
   - Each `PurrCard` row displays:
     - Title: Linked `Task.title` (`maxLines = 1`, `TextOverflow.Ellipsis`), or the saved plain `task_title_snapshot` if the linked task was deleted (`ON DELETE SET NULL`), or `"Free Focus"` when no task was linked.
     - Timestamp caption: Relative local date + 24-hour time formatted via `kotlinx-datetime` from `start_time` (`"Today · HH:mm"`, `"Yesterday · HH:mm"`, or `"MMM d · HH:mm"`).
     - Duration badge: Formatted duration (`"25m"`, `"1h 30m"`).
     - Coin reward: `"+${fishCoinsEarned}"` styled with `AccentCoin`.
2. **Day 1 Empty State (`completedSessionsCount == 0`)**:
   - KPI cards display `"0 days"`, `"0m"`, and `"0 sessions"`.
   - `FocusAreaLineChart` renders a flat `0m` baseline along the X-axis with `0m / 30m / 60m` dashed gridlines, and the chart header tooltip pill is hidden while `isEmptyDayOne == true` (once `>= 1` completed `FOCUS` session exists, the tooltip pill renders for the selected day).
   - Below the chart, an Empty State `PurrCard` displays `"Complete your first Focus session to see your progress!"` and a `"Start Focus"` `PurrButton` navigating to `FocusSession`.

---

## 3. User Scenarios & Testing *(mandatory)*

### User Story 1 - Local-Date Streak, KPIs & 7d/30d Aggregation (Priority: P1, Issue `#16`)

A user's completed `FOCUS` sessions are aggregated accurately into a local-date Streak, 3 all-time KPI totals, daily focus-minute buckets for `7d` and `30d` windows, and a capped Recent Sessions feed.

**Why this priority**: All Statistics UI rendering and the Cafe Home `Streak` pill depend on deterministic, timezone-safe domain aggregation and reactive Repository flows before any chart or screen can display real data.

**Independent Test**: Run `StatsCalculatorTest` (JUnit4 + `kotlinx-coroutines-test`) with synthetic `FocusSession` rows covering consecutive days, same-day multiples, mid-day grace, missed-day resets, month/year/leap-year rollovers, clock rollback future dates, `BREAK`/`GIVEN_UP`/`SKIPPED` exclusions, `7d`/`30d` zero-filled buckets, Y-axis scaling, and Recent Sessions formatting.

**Acceptance Scenarios**:

1. **Given** a mix of `FOCUS (COMPLETED)`, `FOCUS (GIVEN_UP)`, `BREAK (COMPLETED)`, and `BREAK (SKIPPED)` rows in Room, **When** `StatsRepository` and `StatsCalculator` aggregate statistics, **Then** only `FOCUS (COMPLETED)` sessions contribute to `Streak`, `Total Focus`, `Completed`, chart buckets, and `Recent Sessions`.
2. **Given** `todayLocalDate` (`kotlinx-datetime`) has `2` completed `FOCUS` sessions (`25m` and `25m`) and each of the previous `2` consecutive days has `1` completed `FOCUS` session (`25m` each), **When** `StatsCalculator` computes KPIs, **Then** `Streak = 3`, `Total Focus = "1h 40m"` (`100m`), and `Completed = 4`.
3. **Given** `todayLocalDate` currently has `0` completed `FOCUS` sessions, **When** `yesterday` and the day before each had `>= 1` completed `FOCUS` session, **Then** `Streak` equals `2` (mid-day grace until `23:59:59` local time); if `yesterday` also has `0` sessions, `Streak = 0`.
4. **Given** a `Week (7d)` or `Month (30d)` range is selected, **When** `StatsCalculator` builds chart data, **Then** it emits `7` (or `30`) contiguous `DailyFocusBucket` entries ending on `todayLocalDate` with zero-filled gaps (`0m`, `0` sessions) and a clean integer `yAxisMaxMinutes` (`>= 60`).
5. **Given** `25` completed `FOCUS` sessions exist including `1` whose linked `Task` was deleted (`task_id = NULL`, `task_title_snapshot = "Study Kotlin"`), **When** `StatsCalculator` builds `Recent Sessions`, **Then** it returns the `20` newest sessions ordered by `start_time DESC`, displaying `"Study Kotlin"` for the deleted task and `"Free Focus"` for unlinked sessions while preserving all `25` sessions in KPI totals.

---

### User Story 2 - Stats Screen, Canvas Area Line Chart & Recent Sessions (Priority: P1, Issue `#17`)

A user opens the `Stats` tab to inspect their 3 KPI cards, toggle between `Week (7d)` and `Month (30d)`, tap or drag across the pure Compose `Canvas` Area Line Chart to inspect specific days, and review their `Recent Sessions` (or Day 1 Empty State).

**Why this priority**: Completes the right-tab `Stats` experience, validates focus effort visually across `7d`/`30d` trends, and connects the Empty State CTA directly to `FocusSession`.

**Independent Test**: Render `StatsScreen` in Light Mode and Espresso Night Dark Mode with `0` sessions (verify `0 days` / `0m` / `0 sessions`, flat `0m` chart baseline, and `"Start Focus"` Empty State), then with multi-day completed sessions (verify KPI cards, `Week (7d)`/`Month (30d)` switching, Canvas tap/drag tooltip updates, and `Recent Sessions` list).

**Acceptance Scenarios**:

1. **Given** zero completed `FOCUS` sessions exist (Day 1), **When** `StatsScreen` opens, **Then** the 3 KPI cards show `"0 days"`, `"0m"`, and `"0 sessions"`, the Canvas chart displays a flat `0m` baseline, and the Empty State `PurrCard` shows `"Complete your first Focus session to see your progress!"` with a `"Start Focus"` button that navigates to `FocusSession`.
2. **Given** completed `FOCUS` sessions exist, **When** the user switches between `Week (7d)` and `Month (30d)`, **Then** the Canvas Area Line Chart updates its data points, dashed gridlines, translucent `Primary` area fill, X-axis labels (`7` weekdays vs `3` `"MMM d"` ticks at 15-day intervals), and resets the selected point to `todayLocalDate`.
3. **Given** the Canvas Area Line Chart is visible, **When** the user taps or horizontally drags across the chart, **Then** the nearest day point highlights in solid `Primary` and the tooltip pill updates immediately with that day's label, focused minutes, and session count.
4. **Given** completed `FOCUS` sessions exist, **When** the user scrolls `Recent Sessions`, **Then** each card displays the task title (or `"Free Focus"`), local date/time caption, formatted duration, and `+XX` Fish Coins in `AccentCoin`.
5. **Given** the user toggles Light Mode / Dark Mode (`Espresso Night Mode`) or rotates the device, **When** `StatsScreen` recomposes, **Then** all colors and typography resolve from `PurrmodoroTheme`, `StatsUiState` survives rotation without losing selected range, and `360.dp` narrow widths show zero overlapping chart labels or clipped KPI text.

---

### Edge Cases

- **Midnight-Crossing Session**: A `FOCUS` session started at `23:50` and completed at `00:15` persists `local_date` of the completion day; it counts toward the completion day's `Streak` and chart bucket, while `Recent Sessions` displays `start_time` (`"Yesterday · 23:50"` or `"MMM d · HH:mm"`).
- **Overnight App Resume (`ON_RESUME` Refresh)**: When the app stays alive in memory across local midnight (`23:59` → `00:00`), resuming `StatsScreen` dispatches `StatsEvent.OnRefreshDate`, recomputing `todayLocalDate` from `ClockProvider.nowEpochMs()` so `Streak` (mid-day grace or reset) and the `7d`/`30d` chart window roll forward immediately without waiting for a new Room write.
- **Multiple Sessions on Same Day**: Completing `3` `FOCUS` sessions on the same `local_date` increments `Completed` by `3`, sums their durations into that day's `DailyFocusBucket`, and counts that day as `1` day toward `Streak`.
- **Month, Year & Leap-Year Boundaries**: Streaks spanning `Feb 28` → `Feb 29` → `Mar 1` or `Dec 31` → `Jan 1` remain unbroken via `kotlinx.datetime.LocalDate.minus(1, DateTimeUnit.DAY)`.
- **Device Clock Rollback / Future `local_date`**: Any session whose `local_date > todayLocalDate` is ignored by `calculateStreak` and excluded from `[today - N + 1 .. today]` chart buckets so manual clock changes never produce negative streaks or out-of-range chart indices.
- **Deleted Task Preservation**: Deleting a `Task` snapshots its latest `title` into `FocusSession.task_title_snapshot` and sets `FocusSession.task_id = NULL` (`ON DELETE SET NULL`). `StatsCalculator` retains all minutes, `Completed` count, `Streak`, and chart totals, displaying the plain `task_title_snapshot` in `Recent Sessions` (falling back to `"Free Focus"` only when no task title exists).
- **Zero & High-Volume Focus Days**: When `maxMinutes == 0`, `yAxisMaxMinutes` stays `60` so division-by-zero never occurs when normalizing Canvas Y coordinates. When `maxMinutes > 120` (e.g., `250m` on a heavy study day), `yAxisMaxMinutes` scales cleanly to `300` with `150m` midpoint gridline.

---

## 4. Requirements *(mandatory)*

### 4.1 Functional Requirements

- **FR-001**: `StatsRepository` (`domain/repository/StatsRepository.kt`) MUST expose reactive `Flow` streams of completed `FOCUS` sessions and task titles backed by `FocusSessionDao.observeCompletedFocusSessions()` and `TaskDao.observeAll()` in `RoomStatsRepository`, registered in `AppContainer`.
- **FR-002**: `StatsCalculator` MUST reside in pure Kotlin (`feature/stats/domain/`), contain zero `android.*`, `java.time.*`, or `java.util.Date` imports, and accept `ClockProvider` and `kotlinx.datetime.TimeZone` (default `TimeZone.currentSystemDefault()`) for deterministic local-date computation.
- **FR-003**: `StatsCalculator` MUST implement the exact session filter (`mode == "FOCUS" && outcomeStatus == "COMPLETED"`), local-date `Streak` with mid-day grace, All-Time KPI totals (`Streak`, `Total Focus`, `Completed`), `Week (7d)` / `Month (30d)` zero-filled daily buckets, Y-axis ceiling rounding, and `Recent Sessions` mapping capped at `20` items.
- **FR-004**: `StatsViewModel` MUST expose a single `StateFlow<StatsUiState>` observed in `StatsScreen` via `collectAsStateWithLifecycle()`, expose explicit `StatsEvent` handlers (`OnSelectRange`, `OnSelectChartPoint`, `OnRefreshDate`), refresh `todayLocalDate` whenever `StatsScreen` enters `ON_RESUME`, and contain zero `android.*`, `java.time.*`, or `java.util.Date` imports.
- **FR-005**: `FocusAreaLineChart` MUST be drawn using pure Compose `Canvas` (no Android View-based chart libraries), support tap and horizontal drag selection, render dashed `Border` gridlines, `2.5.dp` `Primary` stroke, translucent `Primary` gradient fill, and non-overlapping X-axis ticks (`7` weekdays for `7d`, `3` `"MMM d"` ticks at 15-day intervals for `30d`).
- **FR-006**: `StatsScreen` MUST render 3 KPI `PurrCard`s, `Week (7d)` / `Month (30d)` switcher, `FocusAreaLineChart` card with tooltip pill, `Recent Sessions` `PurrCard` list (`"Free Focus"` when `taskId == null`), and Day 1 Empty State with a `"Start Focus"` CTA wired to `PurrmodoroRoute.FocusSession` in `NavGraph.kt`.
- **FR-007**: All UI colors, typography, spacing, and shapes in `feature/stats/` MUST consume `PurrmodoroTheme` tokens and `core/ui/components/` (`PurrCard`, `PurrButton`) with zero hardcoded `Color(0x...)` or custom font declarations.

### 4.2 Key Entities (Read-Only from `PurrmodoroDatabase`)

`005-statistics` introduces **zero Room schema changes** and reads from two existing entities defined in [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md):
- **`FocusSession`** (`FocusSessionEntity`): Source for `session_id`, `task_id` (`Long?`), `task_title_snapshot` (`String?`), `mode` (`"FOCUS"`), `outcome_status` (`"COMPLETED"`), `actual_duration` (`Int` seconds), `start_time` (`Long` epoch ms), `end_time` (`Long` epoch ms), `local_date` (`String` `YYYY-MM-DD`), and `fish_coins_earned` (`Int`).
- **`Task`** (`TaskEntity`): Joined in-memory by `task_id` to resolve the latest `title` for `Recent Sessions`; if deleted (`task_id == null`), falls back to `task_title_snapshot`, and finally `"Free Focus"` when unlinked.

### 4.3 Success Criteria *(mandatory)*

#### Measurable Outcomes

- **SC-001**: `StatsCalculatorTest` passes 100% of unit test cases covering consecutive streaks, same-day deduplication, mid-day grace, missed-day resets, month/year/leap-year boundaries, clock-rollback guard, `BREAK`/`GIVEN_UP`/`SKIPPED` exclusions, `7d`/`30d` zero-filled buckets, Y-axis scaling, Recent Sessions cap/order/`"Free Focus"` fallback, and KPI formatters.
- **SC-002**: `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest` succeed with zero errors.
- **SC-003**: 100% of `feature/stats/domain/`, `feature/stats/viewmodel/`, and `domain/repository/` files contain zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports.
- **SC-004**: `StatsScreen` displays zero hardcoded `Color(0x...)` values, renders cleanly in both Warm Cream Light Mode and Espresso Night Dark Mode, and handles `0` sessions (Day 1 Empty State) as well as multi-month histories without clipping or overlapping labels on `360.dp`-wide screens.

---

## 5. Assumptions & Dependencies

- **Database Seeding & Session Recording**: Completed `FocusSession` rows are written by `002-pomodoro-timer` (`#13`) with valid ISO-8601 `local_date` (`YYYY-MM-DD`) computed at completion time via `kotlinx-datetime`.
- **`kotlinx-datetime` Library**: `org.jetbrains.kotlinx:kotlinx-datetime` is not yet declared in `gradle/libs.versions.toml` and MUST be added in Phase 1 (`#16`) to satisfy `constitution.md` KMP/local-date requirements.
- **No Room Schema Migration Needed**: `FocusSessionDao.observeCompletedFocusSessions()` and `TaskDao.observeAll()` already exist in `data/local/dao/` and cover all queries needed by `RoomStatsRepository`.
- **Shared Streak Reuse**: `CafeViewModel` (`#10`) may inject `StatsRepository` + `StatsCalculator` to keep the Cafe Home `Streak` pill (`Xd`) consistent with `StatsScreen` without duplicating streak logic.
- **All-Time KPI Scope**: `Total Focus` and `Completed` KPI cards intentionally reflect all-time progress above the `Week (7d)` / `Month (30d)` switcher, while the chart header tooltip displays the selected day's minutes and session count within the active window.
