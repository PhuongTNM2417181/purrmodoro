# Quickstart & Validation Guide (`005-statistics`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Data Model**: [`data-model.md`](./data-model.md) | **Contracts**: [`contracts/stats-contracts.md`](./contracts/stats-contracts.md)

---

## 1. Prerequisites

1. Repository synced on your active feature branch (`feat/16-stats-and-qa` for `#16` and `#17`).
2. `org.jetbrains.kotlinx:kotlinx-datetime:0.6.2` configured in `gradle/libs.versions.toml` and `app/build.gradle.kts` (`T001`).
3. Android SDK (`compileSdk = 37`, `minSdk = 26`) and an Android Emulator or physical device.

---

## 2. Automated Build & Unit Test Commands (Windows PowerShell)

Run both commands from the repository root before every commit and PR:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

To run only the `005-statistics` unit test suite (`#16`):

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.purrmodoro.app.StatsCalculatorTest"
```

**Expected Result**: `BUILD SUCCESSFUL` with zero compilation errors and 100% of `StatsCalculatorTest` cases passing (consecutive streaks, same-day dedup, mid-day grace, missed-day reset, month/year/leap-year boundaries, clock-rollback future-date guard, `BREAK`/`GIVEN_UP`/`SKIPPED` exclusions, `7d`/`30d` zero-filled buckets, Y-axis scaling, Recent Sessions cap/order/`"Free Focus"` fallback, and KPI formatters).

---

## 3. End-to-End Manual QA Scenarios

| # | Scenario | Steps | Expected Outcome |
| :--- | :--- | :--- | :--- |
| **1** | **Day 1 Empty State (`#17`)** | Freshly install the app with `0` completed `FOCUS` sessions and tap the `Stats` tab. | 3 KPI cards read `0 days`, `0m`, `0 sessions`; Canvas chart renders flat `0m` baseline (`0m` / `30m` / `60m` dashed gridlines); Empty State `PurrCard` shows encouraging copy and `"Start Focus"` button navigates to `FocusSession`. |
| **2** | **Session Eligibility & KPIs (`#16`, `#17`)** | Complete a `25m` `FOCUS` session (linked to a task), complete a `5m` `BREAK` session, and give up a `FOCUS` session after `15s`. Open `Stats`. | KPIs reflect only the `25m` completed `FOCUS` session (`1 day`, `25m`, `1 session`); `BREAK` and `GIVEN_UP` rows do not appear in `Recent Sessions` or chart totals. |
| **3** | **Local-Date Streak, Mid-Day Grace & Overnight Resume (`#16`, `#17`)** | Seed or advance device local date across consecutive days (`Day 1`, `Day 2`), leave the app alive in memory and move across midnight into `Day 3` before completing a session (return to `Stats`), then advance to `Day 4` without completing `Day 3`. | On `Day 3` `ON_RESUME` (without killing the app), `todayLocalDate` rolls forward, `Streak` remains `2 days` (mid-day grace), and the chart shifts to end on `Day 3`. On `Day 4` (with `Day 3` missed), `Streak` resets to `0 days`. |
| **4** | **Week (`7d`) / Month (`30d`) Toggle & Tap/Drag Tooltip (`#17`)** | Tap `Month (30d)`, tap or horizontally drag across data points on the Canvas chart, then switch back to `Week (7d)`. | Chart switches smoothly between `7` weekday labels and `3` `"MMM d"` ticks (every 15 days); tapping/dragging highlights the active dot and updates the tooltip (`"Sun: 100m (3 sessions)"` / `"Dec 17: 100m (3 sessions)"`); switching range resets selection to `today`. |
| **5** | **Deleted Task History Preservation (`#16`, `#17`)** | Complete a `FOCUS` session linked to Task A, delete Task A on `Tasks`, and return to `Stats`. | `Total Focus`, `Completed`, `Streak`, and chart totals remain unchanged; the row in `Recent Sessions` displays `"Free Focus"` instead of crashing or disappearing. |
| **6** | **Light/Dark Theme & Narrow Screen (`#17`)** | Toggle Light Mode & Espresso Night Dark Mode, rotate device, and test on a `360.dp`-wide emulator. | All colors/typography resolve through `PurrmodoroTheme`; `StatsUiState` keeps selected range across rotation; zero overlapping chart labels or clipped KPI cards. |
