# Quickstart & Validation Guide (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Data Model**: [`data-model.md`](./data-model.md) | **Contracts**: [`contracts/timer-contracts.md`](./contracts/timer-contracts.md)

---

## 1. Prerequisites

1. Repository synced on your active feature branch (`feat/09-timer-focus-session` for `#9`, `#12`, `#13`; `feat/16-stats-and-qa` for `#19`).
2. Issue `#8` (`EconomyConfig`, `CoinRewardCalculator`, `GachaEngine`, `CafeRepository`, `EconomyRepository`) merged to `main` before wiring Phase 2 (`#12`) and Phase 3 (`#13`).
3. Android SDK (`compileSdk = 37`, `minSdk = 26`) and an Android Emulator or physical device (notifications enabled).

---

## 2. Automated Build & Unit Test Commands (Windows PowerShell)

Run both commands from the repository root before every commit and PR:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

To run only the `002-pomodoro-timer` unit test suite (`#9`):

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.purrmodoro.app.TimerStateMachineTest"
```

**Expected Result**: `BUILD SUCCESSFUL` with zero compilation errors and all `TimerStateMachineTest` cases passing (state transitions, single-session invariant, active-elapsed `15s` Grace Period across pauses, and `ClockProvider` recovery for both active and expired `endEpochMs`).

---

## 3. End-to-End Manual QA Scenarios

| # | Scenario | Steps | Expected Outcome |
| :--- | :--- | :--- | :--- |
| **1** | **Background Countdown & Expired Reopen (`#9`, `#13`)** | Start a `25m` `FOCUS` session (or fast-forward in `BuildConfig.DEBUG`), background the app, observe the FGS notification, force-stop/kill the process, wait past `endEpochMs`, and reopen the app. | Notification shows live countdown; on reopen after `endEpochMs`, `FocusSessionScreen` displays `"Session Finished"` (`00:00`) banner and waits for `"Claim Rewards"` tap before saving `FocusSession(COMPLETED)`, awarding coins, rolling Gacha, and showing `SessionCompleteModal`. |
| **2** | **Active-Elapsed `15s` Grace Period (`#12`)** | Select `Normal Bait`, tap `START FOCUS` (verify `InventoryItem` drops by `1`), pause at `24:55` (`5s` active elapsed), wait `20s` while `PAUSED`, then tap `CANCEL`. | `CANCEL` succeeds with `0` HP penalty, refunds `1` `Normal Bait`, writes **no** `FocusSession` row, and resets `UserPrefsDataStore` to `IDLE`. |
| **3** | **Post-Grace `Give Up` (`#12`, `#19`)** | Start `FOCUS` with a `HEALTHY` cat (`20 HP`), wait past `15s` active elapsed, hold `Give Up` (`~1.2–1.5s` in `#19`) and confirm. | Companion cat drops by `-20 HP` to `0 HP` (`SICK`) and is locked/removed from Cafe; Bait is **not** refunded; `FocusSession(GIVEN_UP, 0 coins)` is saved. |
| **4** | **Solo Recovery Focus Mode (`#12`, `#13`)** | Ensure all owned cats are `SICK` (`0 HP`). Open `FocusSession` with `Wallet < 30` and `0` `Cat Food`, then again with `Wallet >= 30`. | `selectedCompanionCatId` is `null`; cure reminder banner appears (with Bag/Shop shortcut when affordable); Bait is locked to `None`; Gacha is `0%`; `30m` Focus earns `30` Fish Coins (`1/min`). |
| **5** | **Active-Session Task-Switch Guard (`#12`, `#13`)** | Start `FOCUS` linked to Task A, navigate to `Tasks` (observe Mini Timer Bar), and tap `Focus` on Task B. | Navigates to `FocusSession` keeping Task A as `linkedTaskId` and displays a brief notice that a session is already in progress. |
| **6** | **Theme, Rotation & Debug Helper (`#19`)** | Toggle Light Mode & Dark Mode (`Espresso Night Mode`), rotate device during `RUNNING` and `SessionCompleteModal`, and test `Fast-forward Timer` in `BuildConfig.DEBUG`. | All UI uses `PurrmodoroTheme` tokens cleanly with zero clipped controls or timer reset on rotation. |
