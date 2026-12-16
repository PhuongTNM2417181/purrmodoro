# Data Model & State Transitions (`004-task-management`)

**Feature**: [`spec.md`](./spec.md) | **Plan**: [`plan.md`](./plan.md) | **Date**: 2026-12-16

All persistence entities already exist in `data/local/entity/` (`PurrmodoroDatabase.kt`, `version = 1`). This document defines the zero-DDL storage mapping, Preferences DataStore additions, pure-Kotlin domain models, validation rules, and state transitions for `004-task-management`.

---

## 1. Existing Room Entities & Triggers (No Schema Changes)

| Room Table | Entity Class | Role in `004` | Existing DB Constraints & Referential Actions |
| :--- | :--- | :--- | :--- |
| `Tag` | `TagEntity` | Stores reusable custom-color tags (`tag_id`, `tag_name`, `custom_color`) | `UNIQUE(tag_name)` index; `1:N` optional link with `Task` |
| `Task` | `TaskEntity` | Stores task metadata, focus minutes, completion time, and bonus claim flag/date | `tag_id → Tag(tag_id)` `ON DELETE SET NULL ON UPDATE CASCADE`; triggers `trg_task_bonus_daily_limit_insert` & `trg_task_bonus_daily_limit_update` enforce `<= 3` rows per `bonus_claimed_date` |
| `Wallet` | `WalletEntity` | Singleton currency store (`wallet_id = 1`, `fish_coin_balance >= 0`) | Credited atomically with `+20` Fish Coins when a task completion qualifies |
| `FocusSession` | `FocusSessionEntity` | Shared focus history (`task_id`, `mode`, `outcome_status`, `actual_duration`) | `task_id → Task(task_id)` `ON DELETE SET NULL ON UPDATE CASCADE` preserves `"Free Focus"` stats on task deletion |

---

## 2. Preferences DataStore Additions (`UserPrefsDataStore.kt`)

`UserPrefsDataStore` (`purrmodoro_prefs`) already persists `TimerPersistedState` (`timer_status`, `linked_task_id`, etc.). `004` adds two keys for monotonic same-day bonus quota tracking (`FR-019`) without touching `PurrmodoroDatabase` schema:

| DataStore Key | Type | Default | Role |
| :--- | :--- | :--- | :--- |
| `task_bonus_quota_date` | `String?` | `null` | Local calendar date (`YYYY-MM-DD`) of the persisted quota counter |
| `task_bonus_quota_count` | `Int` | `0` | Monotonic count (`0..3`) of task completion bonuses claimed on `task_bonus_quota_date` (never decremented on task deletion or uncheck) |

**Derived Effective Daily Count (`localDate: String`)**:
- `effectiveCount = maxOf(taskDao.getDailyBonusCount(localDate), if (prefs.date == localDate) prefs.count else 0).coerceAtMost(EconomyConfig.TASK_DAILY_BONUS_CAP)`

---

## 3. Pure-Kotlin Domain Models (`domain/model/TaskModels.kt`)

> **KMP/iOS-Ready Rule**: Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports.

### 3.1 Enums & Value Types

- **`TaskPriority`**: `LOW`, `MEDIUM`, `HIGH`
- **`TaskStatus`**: `ACTIVE`, `COMPLETED` *(persisted DB values only; `OVERDUE` is never persisted)*
- **`TaskFilter`**: `ALL`, `ACTIVE`, `COMPLETED`
- **`TaskBonusIneligibilityReason`**: `NONE_ELIGIBLE`, `ALREADY_CLAIMED`, `OVERDUE`, `INSUFFICIENT_FOCUS`, `DAILY_CAP_REACHED`
- **`TagColorPalette`**: Fixed curated list of 8 cozy `#RRGGBB` hex swatches (`#C85A32`, `#5E9A7E`, `#E6A119`, `#7B61B8`, `#3E7CB1`, `#B85D7A`, `#6B8E4E`, `#7A6A5F`)

### 3.2 Core Domain Data Classes

| Model | Fields | Validation / Invariants |
| :--- | :--- | :--- |
| **`Tag`** | `tagId: Long`, `name: String`, `customColorHex: String` | `name.trim()` length `1..30`; unique case-insensitively; `customColorHex` matches `^#([0-9A-Fa-f]{6}\|[0-9A-Fa-f]{8})$` uppercase |
| **`TaskItem`** | `taskId: Long`, `title: String`, `tag: Tag?`, `priority: TaskPriority`, `deadlineEpochMs: Long?`, `status: TaskStatus`, `totalFocusedMinutes: Int`, `completionBonusClaimed: Boolean`, `bonusClaimedDate: String?`, `createdTimeEpochMs: Long`, `completedTimeEpochMs: Long?` | `title.trim()` length `1..120`; `totalFocusedMinutes >= 0`; `COMPLETED` requires `completedTimeEpochMs != null && completedTimeEpochMs >= createdTimeEpochMs`; `ACTIVE` requires `completedTimeEpochMs == null` |
| **`TaskBonusEvaluation`** | `isEligibleForBonus: Boolean`, `coinsToAward: Int`, `reason: TaskBonusIneligibilityReason` | `coinsToAward == 20` iff `isEligibleForBonus == true`, else `0` |
| **`TaskCompletionResult`** | `task: TaskItem`, `coinsAwarded: Int`, `ineligibilityReason: TaskBonusIneligibilityReason?`, `updatedDailyBonusCount: Int` | Returned atomically from `toggleTaskCompletion(...)` |
| **`ActiveTimerLinkState`** | `isTimerActive: Boolean`, `linkedTaskId: Long?` | `isTimerActive == true` when DataStore `timerStatus` is `"RUNNING"` or `"PAUSED"` |

### 3.3 Validation Errors (`TaskValidationError`)

- `BlankTitle` / `TitleTooLong(max = 120)`
- `PastDeadline` *(only when a deadline is newly set or changed to `<= nowEpochMs`)*
- `BlankTagName` / `TagNameTooLong(max = 30)` / `DuplicateTagName`
- `InvalidTagColorHex`

---

## 4. State Transitions & Invariants

### 4.1 Task Completion & Derived `OVERDUE` Transitions

| Current State | Event / Condition | Next Persisted State | Derived `isOverdue` | Bonus / Coin Effect |
| :--- | :--- | :--- | :--- | :--- |
| `ACTIVE`, `deadline = null` or `now <= deadline` | Time passes past `deadline` (`now > deadline`) | `ACTIVE` (unchanged) | `false` → **`true`** | Ready status flips to `"Overdue · +20c bonus unavailable"` |
| `ACTIVE`, `isOverdue = true` | User reschedules `deadline > now` or clears `deadline = null` | `ACTIVE`, updated `deadline` | `true` → **`false`** | On-time bonus eligibility restored |
| `ACTIVE`, `linkedTaskId == taskId` & `isTimerActive` | User taps checkbox or Delete | **Blocked** | Unchanged | Notice: `"Finish or cancel your active Focus session first"` |
| `ACTIVE` (unblocked) | Check complete, all 5 anti-farm rules pass | `COMPLETED`, `completedTime = now`, `bonusClaimed = true`, `bonusClaimedDate = today` | **`false`** | **`+20` Fish Coins** to `Wallet`; `dailyBonusCount += 1` |
| `ACTIVE` (unblocked) | Check complete, any rule fails (`<25m`, `now > deadline`, `cap >= 3`, or `alreadyClaimed`) | `COMPLETED`, `completedTime = now` (retains prior `bonusClaimed*`) | **`false`** | **`+0` Fish Coins**; non-blocking reason message |
| `COMPLETED` | Uncheck (reopen) | `ACTIVE`, `completedTime = null` (retains `totalFocusedMinutes`, `bonusClaimed`, `bonusClaimedDate`) | Re-evaluated (`now > deadline`) | **`0` Coin Change** (no clawback, no future double claim) |

### 4.2 Daily Task Bonus Quota Lifecycle

| Event | `task_bonus_quota_date` | `task_bonus_quota_count` | Banner Display (`Today's Task Bonus: X / 3`) |
| :--- | :--- | :--- | :--- |
| First `+20` claim on `2026-12-16` | `"2026-12-16"` | `1` | `1 / 3` |
| Claimed task deleted same day (`2026-12-16`) | `"2026-12-16"` | `1` *(unchanged)* | `1 / 3` (`effectiveCount = max(0, 1) = 1`) |
| 3rd `+20` claim on `2026-12-16` | `"2026-12-16"` | `3` | `3 / 3` (4th task earns `+0c`) |
| Local clock rolls to `2026-12-17` | `"2026-12-16"` *(stale)* | `3` *(ignored for new date)* | `0 / 3` (`prefs.date != "2026-12-17"`) |
