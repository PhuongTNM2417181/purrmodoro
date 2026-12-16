# Feature Specification: Statistics & Streak (`005-statistics`)

**Feature Branch**: `spec/002-005-timer-stats`  
**Spec Issue**: `#7`  
**Code Issues**: `#16`, `#17`  
**Created**: 2026-12-16  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)

---

## 1. Purpose & Scope

`005-statistics` defines the **Statistics & Streak** vertical slice for Purrmodoro:
1. **Local-Date Streak Calculation (`StatsCalculator`)**: Consecutive days with `>= 1` `COMPLETED` `FOCUS` session using `kotlinx-datetime` in the device's local timezone.
2. **3 KPI Summary Cards**: `Streak` (days), `Total Focus` (hours/minutes), and `Completed` (session count).
3. **Week (`7d`) / Month (`30d`) Area Line Chart**: Pure Compose `Canvas` chart with dashed gridlines, translucent `Primary` area fill, and interactive tap/drag point tooltip.
4. **Recent Sessions & Day 1 Empty State**: Chronological list of recent sessions and a clean `0m` Day 1 Empty State.

---

## 2. User Scenarios & Testing *(mandatory)*

### User Story 1 - Streak, KPIs & 7d/30d Aggregation (Priority: P1, Issue `#16`)

A user's completed `FOCUS` sessions are aggregated into a local-date Streak, 3 KPI totals, and daily focus-minute series for `7d` and `30d` windows.

**Independent Test**: Run `StatsCalculatorTest` with mocked `FocusSession` rows across consecutive days, missed days, midnight boundaries, `GIVEN_UP`/`SKIPPED`/`BREAK` exclusions, and `7d`/`30d` window boundaries.

**Acceptance Scenarios**:
1. **Given** `FocusSession` rows in Room, **When** `StatsCalculator` computes KPIs, **Then** only `mode = 'FOCUS'` and `outcome_status = 'COMPLETED'` sessions count toward `Streak`, `Total Focus` (sum of `actual_duration` or `planned_duration` in minutes), and `Completed` count.
2. **Given** today (`todayLocalDate` via `kotlinx-datetime`) has `>= 1` completed `FOCUS` session, **When** `Streak` is computed, **Then** `Streak` counts consecutive days backward from `todayLocalDate` that each have `>= 1` completed `FOCUS` session.
3. **Given** `todayLocalDate` has `0` completed `FOCUS` sessions, **When** `yesterday` has `>= 1` completed `FOCUS` session, **Then** `Streak` preserves the consecutive count ending yesterday (grace until end of today) rather than resetting to `0` mid-day; if `yesterday` also has `0`, `Streak = 0`.
4. **Given** a `Week (7d)` or `Month (30d)` range is selected, **When** `StatsCalculator` builds chart points, **Then** it returns exactly `7` (or `30`) contiguous daily buckets ending on `todayLocalDate`, filling days with no completed `FOCUS` sessions as `0` minutes.

---

### User Story 2 - Stats Screen, Canvas Area Chart & Recent Sessions (Priority: P1, Issue `#17`)

A user opens the `Stats` tab to view their 3 KPI cards, toggle between `Week (7d)` and `Month (30d)`, inspect daily focus minutes via tap/drag on the Canvas Area Line Chart, and browse `Recent Sessions`.

**Independent Test**: Open `StatsScreen` with `0` sessions (verify Day 1 Empty State `0m`), then with multiple sessions across days (verify 3 KPI cards, `Week`/`Month` toggle, Canvas chart tap/drag tooltip, and `Recent Sessions` list).

**Acceptance Scenarios**:
1. **Given** no completed `FOCUS` sessions exist (Day 1), **When** `StatsScreen` renders, **Then** it displays `0` Streak, `0m` Total Focus, `0` Completed, a flat `0m` chart baseline, and a friendly Empty State message.
2. **Given** the user taps `Week (7d)` or `Month (30d)`, **When** the range changes, **Then** the Canvas Area Line Chart updates its x-axis and curve smoothly, showing dashed gridlines and a translucent `Primary` area fill.
3. **Given** the user taps or drags across the Canvas Area Line Chart, **When** a data point is selected, **Then** a tooltip displays that day's date and focused minutes.
4. **Given** `FocusSession` rows exist, **When** viewing `Recent Sessions`, **Then** sessions are listed newest-first with mode/outcome, duration, coins earned, and linked task title (or `"No task"` if `task_id == null`).

---

## 3. Requirements *(mandatory)*

### 3.1 Functional Requirements

- **FR-001**: `StatsCalculator` MUST be pure Kotlin (no `android.*`, `java.time.*`, or `java.util.Date`) and use `kotlinx-datetime` (`TimeZone.currentSystemDefault()`) for local-date streak and `7d`/`30d` bucket calculations.
- **FR-002**: `StatsRepository` MUST expose reactive `Flow`s from `FocusSessionDao` (and `TaskDao` for task titles) to `StatsViewModel`.
- **FR-003**: `StatsViewModel` MUST expose a single `StateFlow<StatsUiState>` observed via `collectAsStateWithLifecycle()`.
- **FR-004**: The `Week (7d)` / `Month (30d)` Area Line Chart MUST be drawn using pure Compose `Canvas` (no Android View-based chart libraries) and use `PurrmodoroTheme` tokens.

### 3.2 Success Criteria

- **SC-001**: `StatsCalculatorTest` passes all streak, midnight rollover, `BREAK`/`GIVEN_UP` exclusion, and `7d`/`30d` bucket tests.
- **SC-002**: `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest` pass with zero errors.
