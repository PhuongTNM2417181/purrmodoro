# Data Model: Statistics & Streak (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Spec**: [`spec.md`](./spec.md)

---

## 1. Room Entities Read (`PurrmodoroDatabase` — No Schema Changes)

`005-statistics` reads from two existing Room tables in `app/src/main/java/com/purrmodoro/app/data/local/entity/` and requires **zero** schema or DAO migrations:

| Entity | Fields Read | Constraints & Invariants |
| :--- | :--- | :--- |
| **`FocusSessionEntity`** (`FocusSession`) | `sessionId`, `taskId` (`Long?`), `mode`, `outcomeStatus`, `plannedDuration`, `actualDuration`, `startTime`, `endTime`, `localDate` (`YYYY-MM-DD`), `fishCoinsEarned` | Only rows where `mode == "FOCUS"` and `outcomeStatus == "COMPLETED"` are eligible. `task_id` uses `ON DELETE SET NULL`, so deleted tasks keep their session history with `taskId == null`. `local_date` is ISO-8601 (`YYYY-MM-DD`) in the device's local timezone at completion time. |
| **`TaskEntity`** (`Task`) | `taskId`, `title` | Read via `TaskDao.observeAll()` to build a `Map<Long, String>` of `taskId -> title` for `Recent Sessions`. Missing or `null` `taskId` falls back to `"Free Focus"`. |

---

## 2. Pure-Kotlin Domain Models

All models below contain **zero** `android.*`, `java.time.*`, or `java.util.Date` imports:

### Shared Domain Model (`domain/model/FocusSessionRecord.kt`)
Platform-agnostic domain projection mapped from `FocusSessionEntity` inside `RoomStatsRepository` (placed under `domain/model/` so `domain/repository/StatsRepository.kt` never depends on `feature/`):
- `sessionId: Long`
- `taskId: Long?`
- `mode: String` (`"FOCUS"` | `"BREAK"`)
- `outcomeStatus: String` (`"COMPLETED"` | `"GIVEN_UP"` | `"SKIPPED"`)
- `actualDurationSec: Int` (`>= 0`; minutes derived as `actualDurationSec / 60`)
- `startTimeEpochMs: Long`
- `endTimeEpochMs: Long`
- `localDate: String` (`YYYY-MM-DD`)
- `fishCoinsEarned: Int` (`>= 0`)

### Feature Domain Models (`feature/stats/domain/StatsModels.kt`)

### `StatsRange`
```kotlin
enum class StatsRange(val dayCount: Int) {
    WEEK_7D(7),
    MONTH_30D(30)
}
```

### `StatsSummary`
All-time KPI summary displayed in the top 3 `PurrCard`s:
- `streakDays: Int` (`>= 0`, consecutive local days ending on `today` or `yesterday` with `>= 1` completed `FOCUS` session)
- `totalFocusMinutes: Int` (`>= 0`, sum of `actualDurationSec / 60` across all completed `FOCUS` sessions)
- `completedSessionsCount: Int` (`>= 0`, total count of completed `FOCUS` sessions)

### `DailyFocusBucket`
One contiguous day slot in the `7d` or `30d` window:
- `date: LocalDate` (`kotlinx.datetime.LocalDate`)
- `totalMinutes: Int` (`>= 0`, `0` when no completed `FOCUS` sessions occurred on `date`)
- `sessionCount: Int` (`>= 0`)
- `isToday: Boolean` (`date == todayLocalDate`)

### `ChartData`
Pre-computed chart model consumed by `FocusAreaLineChart` and `StatsViewModel`:
- `range: StatsRange`
- `buckets: List<DailyFocusBucket>` (size strictly `7` for `WEEK_7D`, `30` for `MONTH_30D`, chronological oldest → today)
- `yAxisMaxMinutes: Int` (`60` if `max == 0`; `((max + 29) / 30 * 30).coerceAtLeast(60)` if `max <= 120`; `((max + 59) / 60) * 60` if `max > 120`)
- `yAxisMidMinutes: Int` (`yAxisMaxMinutes / 2`, always an exact integer)
- `xAxisTicks: List<Pair<Int, String>>` (`7` `(index, "Mon")` pairs for `WEEK_7D`; `3` `(index, "MMM d")` pairs at 15-day intervals — indices `0, 15, 29` — for `MONTH_30D`)

### `RecentSessionItem`
Pre-formatted display model for one row in `Recent Sessions` (newest-first, max `20` items):
- `sessionId: Long`
- `taskTitle: String` (`Task.title`, or `"Free Focus"` when `taskId == null` or task not found)
- `timestampLabel: String` (`"Today · HH:mm"`, `"Yesterday · HH:mm"`, or `"MMM d · HH:mm"` in local timezone from `startTimeEpochMs`)
- `durationLabel: String` (`"25m"`, `"1h"`, `"1h 30m"`)
- `fishCoinsEarned: Int` (`>= 0`, rendered as `"+${fishCoinsEarned}"`)

---

## 3. Formatting & Calculation Rules Summary

| Output | Input Rule | Exact Format |
| :--- | :--- | :--- |
| **Streak Card Value** | `streakDays: Int` | `1` → `"1 day"`; otherwise `"$streakDays days"` (`"0 days"`, `"5 days"`) |
| **Total Focus Card Value** | `totalFocusMinutes: Int` | `0` → `"0m"`; `1..59` → `"${m}m"`; `>= 60 && m == 0` → `"${h}h"`; `>= 60 && m > 0` → `"${h}h ${m}m"` |
| **Completed Card Value** | `completedSessionsCount: Int` | `1` → `"1 session"`; otherwise `"$count sessions"` (`"0 sessions"`, `"12 sessions"`) |
| **Chart Tooltip (`WEEK_7D`)** | `DailyFocusBucket` | `"${dayShort}: ${totalMinutes}m (${sessionCount} ${if (sessionCount == 1) "session" else "sessions"})"` (e.g., `"Sun: 100m (3 sessions)"`) |
| **Chart Tooltip (`MONTH_30D`)** | `DailyFocusBucket` | `"${monthShort} ${dayOfMonth}: ${totalMinutes}m (${sessionCount} ${if (sessionCount == 1) "session" else "sessions"})"` (e.g., `"Dec 17: 100m (3 sessions)"`) |
| **Recent Session Cap** | Eligible sessions sorted `startTimeEpochMs DESC` | First `20` items (`take(20)`) |
