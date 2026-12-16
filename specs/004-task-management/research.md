# Phase 0 Research & Architectural Decisions (`004-task-management`)

**Feature**: [`spec.md`](./spec.md) | **Date**: 2026-12-16 | **Branch**: `spec/004-task-management` *(drafted on `spec/003-004-cafe-tasks`)*

This document consolidates every architectural, persistence, KMP-readiness, anti-farm integrity, and UX decision needed to implement `004-task-management` cleanly without ambiguity.

---

## 1. Local Date & Deadline Calendar Arithmetic (`kotlinx-datetime`)

- **Decision**: Add `org.jetbrains.kotlinx:kotlinx-datetime:0.6.2` to `gradle/libs.versions.toml` and `app/build.gradle.kts`, and encapsulate all epoch-to-local-date and calendar-end-of-day arithmetic inside a pure-Kotlin `LocalDateResolver` (`domain/tasks/LocalDateResolver.kt`) with an injectable `TimeZone` (default `TimeZone.currentSystemDefault()`).
  - `toLocalDateString(epochMs: Long): String` converts `Instant.fromEpochMilliseconds(epochMs)` into `YYYY-MM-DD` in the active `TimeZone`.
  - `endOfLocalDayEpochMs(year: Int, monthNumber: Int, dayOfMonth: Int): Long` computes `23:59:59.999` on that local calendar date via `LocalDateTime(year, monthNumber, dayOfMonth, 23, 59, 59, 999_000_000).toInstant(timeZone).toEpochMilliseconds()`, so date-only deadlines (`Clarification Q1`) resolve accurately even across DST transitions.
- **Rationale**:
  - Directly satisfies `.specify/memory/constitution.md` (`domain/` and `ViewModel` classes MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`; calendar/local-date math MUST use `kotlinx-datetime`).
  - Injectable `TimeZone` + `ClockProvider` makes midnight rollover (`23:59:59.999` → `00:00:00.000`) 100% deterministic in JVM unit tests (`TaskRewardPolicyTest`).
- **Alternatives considered**:
  - *`java.util.Calendar` / `java.time.LocalDate`*: Rejected because both are prohibited by the KMP/iOS-ready guardrail in `constitution.md`.
  - *Manual `86_400_000L` millis division*: Rejected because UTC-day division drifts from device local midnight and fails on non-UTC timezones (`+07:00`).
- **Shared Contract Note**: Modifying `gradle/libs.versions.toml` and `app/build.gradle.kts` will be explicitly flagged in the PR for cross-review.

---

## 2. Monotonic Same-Day Task Bonus Quota (`FR-019`, Delete-After-Claim Prevention)

- **Decision**: Keep `PurrmodoroDatabase` at `version = 1` with **zero schema changes**, and add two Preferences DataStore keys to `UserPrefsDataStore.kt`:
  - `task_bonus_quota_date: String?` (`YYYY-MM-DD`)
  - `task_bonus_quota_count: Int` (default `0`)
  Inside `RoomTaskRepository` (wrapped in `database.withTransaction`), when evaluating or observing today's daily claimed bonus count for `localDate`:
  - `val dbCount = taskDao.getDailyBonusCount(localDate)`
  - `val prefsCount = if (quotaPrefs.date == localDate) quotaPrefs.count else 0`
  - `val effectiveCount = maxOf(dbCount, prefsCount).coerceAtMost(EconomyConfig.TASK_DAILY_BONUS_CAP)`
  When a task completion earns `+20` Fish Coins inside `database.withTransaction`:
  1. Re-verify `effectiveCount < EconomyConfig.TASK_DAILY_BONUS_CAP`.
  2. Update `TaskEntity` (`status = "COMPLETED"`, `completedTime = nowEpochMs`, `completionBonusClaimedStatus = true`, `bonusClaimedDate = localDate`).
  3. Credit `WalletDao.addCoins(EconomyConfig.TASK_COMPLETION_BONUS_COINS)`.
  4. Persist `userPrefsDataStore.recordTaskBonusClaimed(localDate, newCount = effectiveCount + 1)`.
- **Rationale**:
  - Deleting a task that claimed `+20` coins today removes its `Task` row (`taskDao.getDailyBonusCount(localDate)` drops by `1`), which would otherwise reopen a slot in the `3/day` cap (`FR-019`). Storing the monotonic per-day high-water mark in `UserPrefsDataStore` closes the delete-after-claim loophole with zero Room migrations, while preserving Room's `trg_task_bonus_daily_limit_insert` / `trg_task_bonus_daily_limit_update` triggers as a DB-level safety net.
- **Alternatives considered**:
  - *Adding a `DailyBonusLedger` Room table*: Rejected because it alters `PurrmodoroDatabase` schema/version (`version = 1` → `2`) and creates unnecessary merge risk with Dev A.
  - *Soft-deleting `Task` rows (`is_deleted` flag)*: Rejected for the same schema-change reason and because `Task.delete` expects `ON DELETE SET NULL` cascade to `FocusSession`.
- **Shared Contract Note**: Extending `UserPrefsDataStore.kt` will be explicitly flagged in the PR for cross-review.

---

## 3. Active Timer Lock & Single-Session Guard (`FR-005`, `FR-014`, Clarification Q3)

- **Decision**: Expose `observeActiveTimerLink(): Flow<ActiveTimerLinkState>` (`isTimerActive: Boolean`, `linkedTaskId: Long?`) on `TaskRepository`, backed by `UserPrefsDataStore.timerState` (`isTimerActive = timerStatus == "RUNNING" || timerStatus == "PAUSED"`).
  - `TasksViewModel` observes `observeActiveTimerLink()` (never importing or reading DataStore directly) and enforces two guards:
    1. **Mutating Actively Linked Task (`FR-005`, Clarification Q3)**: If `activeTimerLink.isTimerActive && activeTimerLink.linkedTaskId == taskId`, both `ToggleTaskCompletion` and `DeleteTask` are blocked before DB mutation and emit a snackbar/banner notice `"Finish or cancel your active Focus session first"` with an `"Open Focus"` action navigating to `FocusSession`. Editing non-destructive metadata (`title`, `tag`, `priority`, `deadline`) remains allowed.
    2. **Single-Session Guard (`FR-014`)**: Tapping `Focus` on any `ACTIVE` task when `activeTimerLink.isTimerActive` is `true` blocks launching a second session; if `linkedTaskId == task.taskId`, routes back to the running `FocusSession`, otherwise notifies `"A timer session is already active"` with `"Open Focus"`.
- **Rationale**:
  - Reuses the single source of truth already persisted in `UserPrefsDataStore` (`timer_status`, `linked_task_id`) for process-death recovery (`001-core-architecture`), eliminating cross-feature race conditions between `004-task-management` and `002-pomodoro-timer`.
- **Alternatives considered**:
  - *Allowing deletion and detaching `UserPrefsDataStore.linkedTaskId` mid-session*: Explicitly rejected in Clarification Q3 (Option A) to protect users from accidentally losing their `+20` bonus mid-session.

---

## 4. Live `OVERDUE` & Midnight Rollover Refresh (`FR-012`, `FR-020`)

- **Decision**: Keep `TaskEntity.status` strictly `"ACTIVE"` or `"COMPLETED"` (never writing `"OVERDUE"` to Room). Inside `TasksViewModel`, drive a lifecycle-aware coroutine ticker emitting `ClockProvider.nowEpochMs()` every `30` seconds while `TasksScreen` is active, plus immediate refresh on `ON_RESUME` and on every Task/Tag/Timer mutation.
  - Each `TaskCardUiModel` derives `isOverdue = (status == TaskStatus.ACTIVE && deadlineEpochMs != null && nowEpochMs > deadlineEpochMs)`.
  - `localDateResolver.toLocalDateString(nowEpochMs)` updates `todayLocalDate` automatically across local midnight so the Daily Anti-Farm Reward Banner (`Today's Task Bonus: X / 3`) resets to `0 / 3` without requiring app restart.
- **Rationale**:
  - Ensures `current_time > deadline` and midnight boundaries update live on screen with negligible battery/CPU overhead (`30s` tick only while collected via `WhileSubscribed(5_000)`), and stays 100% pure-Kotlin via `ClockProvider.nowEpochMs()`.
- **Alternatives considered**:
  - *1-second polling loop*: Unnecessary churn on the task list when deadlines only have minute (`HH:mm`) resolution.
  - *Static evaluation only at DB query time*: Fails when a user leaves the `Tasks` tab open across a deadline or midnight.

---

## 5. Custom Tag Color Storage, Curated Swatches & Light/Dark Contrast (`FR-007`, `FR-008`)

- **Decision**:
  - Persist `custom_color` as `#RRGGBB` (or `#AARRGGBB`) uppercase hex `String` in `TagEntity.customColor`.
  - Define a curated 8-color cozy palette (`TagColorPalette`) in `domain/model/TaskModels.kt` (warm terracotta, sage, honey, berry, slate blue, plum, olive, mocha) alongside a custom `#RRGGBB` hex input field with live preview.
  - Place Compose `Color` conversion and WCAG relative-luminance contrast selection (`parseTagHexColor(hex: String): Color?` and `contrastingTagTextColor(backgroundColor: Color): Color`) in `core/ui/TagColorUtils.kt` (shared UI helper).
- **Rationale**:
  - Keeps `domain/` and `TasksViewModel` free of `androidx.compose.ui.graphics.Color` or `android.graphics.Color`, while preventing `feature/tasks/` from hardcoding `Color(0x...)` literals (`constitution.md` & `ui-guidelines.md`).
  - Relative luminance check guarantees crisp legibility on user-chosen custom tag chips in both Warm Cream Light Mode and Espresso Night Dark Mode.
- **Alternatives considered**:
  - *Storing `Long` ARGB ints only*: Room `TagEntity.customColor` is already `String` (`purrmodoro_schema.sql` / `TagEntity.kt`), and `#RRGGBB` strings are directly KMP-portable.

---

## 6. Date + Optional Time (`HH:mm`) Deadline Picker UX (`Clarification Q1`)

- **Decision**: Inside `AddEditTaskModal`, provide a Deadline row displaying the formatted local deadline (or `"No deadline"`), with `Set Date`, optional `Set Time (HH:mm)`, and `Clear` actions:
  - Selecting a date via Material 3 `DatePickerDialog` without picking a time sets `23:59:59.999` local time on that date (`LocalDateResolver.endOfLocalDayEpochMs`).
  - Optionally opening Material 3 `TimePickerDialog` updates the hour and minute (`second = 0, millisecond = 0` or `59_999`? — use `second = 0, nano = 0` for exact `HH:mm:00.000` so `"14:30"` expires cleanly at `14:30:00.001`).
  - `TaskValidator` enforces `deadlineEpochMs > nowEpochMs` whenever a deadline is newly added or changed during creation/editing; editing non-deadline fields on an already-overdue task preserves its existing `deadlineEpochMs` without blocking Save.
- **Rationale**:
  - Gives students a fast 1-step date deadline (`23:59` today/tomorrow) while also letting users or QA testers pick a near-future `HH:mm` deadline (`+1–2` minutes) to demonstrate live `OVERDUE` transitions without changing device system time.
- **Alternatives considered**:
  - *Date-only picker*: Rejected in Clarification Q1.

---

## 7. Status + Horizontal Single-Select `Tag` Filter Intersection (`Clarification Q4`)

- **Decision**: Store `selectedStatusFilter: TaskFilter` (`ALL` [default], `ACTIVE`, `COMPLETED`) and `selectedTagId: Long?` (`null` = `All Tags` [default]) in `TasksUiState` (via `MutableStateFlow`). Combine `observeTasksWithTags()`, `observeTags()`, `statusFilter`, `selectedTagId`, `nowEpochMs`, and `dailyBonusCount` in `TasksViewModel` using `TaskSorter`:
  - Apply intersection predicate: `(status matches selectedStatusFilter) && (selectedTagId == null || task.tag?.tagId == selectedTagId)`.
  - If `selectedTagId != null` and that `tagId` is no longer present in `observeTags()` (deleted), automatically reset `selectedTagId` to `null` (`All Tags`).
  - Omit the horizontal `Tag` filter row when `tags.isEmpty()` so new users have an uncluttered screen until they create their first tag.
- **Rationale**:
  - Deterministic, instantaneous in-memory filtering & sorting over a personal student task list (`10–200` items), with zero extra DAO queries per chip tap and clean empty-state messaging when an intersection matches `0` tasks.
- **Alternatives considered**:
  - *Separate Room SQL queries per filter combination*: Unnecessary boilerplate and flicker on filter switch when `TaskDao.observeAll()` already streams the full table reactively.
