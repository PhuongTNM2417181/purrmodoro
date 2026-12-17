# Validation & Quickstart Guide (`004-task-management`)

**Feature**: [`spec.md`](./spec.md) | **Plan**: [`plan.md`](./plan.md) | **Contracts**: [`contracts/task-management-contracts.md`](./contracts/task-management-contracts.md)

Use this guide after implementing `004-task-management` to verify build health, mandatory pure-Kotlin unit tests, KMP guardrails, and manual QA scenarios on an emulator or device.

---

## 1. Automated Build & Unit Test Verification

Run from the repository root (`e:\Project\AndroidProject\purrmodoro`):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

Expected results:
- `assembleDebug` compiles cleanly with zero errors.
- `testDebugUnitTest` passes `TaskRewardPolicyTest`, `TaskSorterTest`, and `TaskValidatorTest` (in addition to existing `CatCatalogTest` and `003` tests):
  - `TaskRewardPolicyTest`: verifies `+20` Fish Coins when all 5 anti-farm rules hold, `+0` when `totalFocusedMinutes < 25` (`0`, `24`), `+0` when `completedTimeEpochMs > deadlineEpochMs` (`deadline + 1ms`), `+20` at the exact boundary (`completedTimeEpochMs == deadlineEpochMs`), `+0` when `dailyBonusClaimedCount >= 3`, `+0` when `completionBonusClaimed == true` (reopen/re-complete), and local midnight rollover (`YYYY-MM-DD`).
  - `TaskSorterTest`: verifies `ACTIVE` above `COMPLETED`, earliest `deadlineEpochMs` ascending before undated tasks, `HIGH > MEDIUM > LOW` tie-break, `createdTimeEpochMs` descending, `completedTimeEpochMs` descending, and status × tag intersection.
  - `TaskValidatorTest`: verifies trimmed `1..120` title (including Vietnamese diacritics), past-deadline rejection on newly set/modified deadlines while permitting unchanged overdue deadlines, case-insensitive tag uniqueness, and `#RRGGBB` / `#AARRGGBB` validation.

---

## 2. KMP / Constitution Static Guardrail Check

Verify zero forbidden imports exist inside `domain/` and `feature/tasks/viewmodel/`:

```powershell
Select-String -Path "app\src\main\java\com\purrmodoro\app\domain\**\*.kt","app\src\main\java\com\purrmodoro\app\feature\tasks\viewmodel\*.kt" -Pattern "android\.|java\.time\.|java\.util\.Date|R\.drawable\."
```

Expected result: **0 matches**.

Also verify zero hardcoded `Color(0x...)` literals exist inside `feature/tasks/`:

```powershell
Select-String -Path "app\src\main\java\com\purrmodoro\app\feature\tasks\**\*.kt" -Pattern "Color\(0x"
```

Expected result: **0 matches**.

---

## 3. Manual End-to-End QA Scenarios (Emulator / Device)

1. **Task & Custom Color Tag CRUD + Vietnamese Text (`User Story 1`)**:
   - Open the `Tasks` tab when empty; verify the empty state (`"No tasks yet — add one or start Free Focus!"`) and `Add Task` / `+` FAB.
   - Create a custom tag `"Đồ án tốt nghiệp"` with a custom `#RRGGBB` hex color and create a `HIGH` priority task linked to it.
   - Verify crisp Vietnamese rendering and legible tag chip contrast in both Warm Cream Light Mode and Espresso Night Dark Mode.
   - Rename/recolor the tag and confirm the task card updates immediately; delete the tag and verify the task remains intact with no tag.
   - Delete a task with historical focus sessions (after confirming prompt) and verify `Stats` / `Wallet` preserve all prior focus history and coins.
2. **Status + Tag Filtering, Ordering & Live `OVERDUE` (`User Story 2`)**:
   - Create one task with a deadline `2` minutes in the future (`HH:mm`), one date-only task (verify `23:59` end-of-day), and one undated task.
   - Switch between `All`, `Active`, and `Completed`, and tap tags in the horizontal `Tag` filter row (`All Tags` vs specific `Tag`); confirm deleting a selected tag resets to `All Tags`.
   - Wait `2` minutes for the near-future deadline to pass; confirm `OVERDUE` badge and `"Overdue · +20c bonus unavailable"` appear live, then edit/reschedule the deadline to a future time and confirm `OVERDUE` clears.
3. **Focus Linking & Active-Timer Lock (`User Story 3`)**:
   - Tap `Focus` on an `ACTIVE` task when idle → verify `FocusSession` opens with that task pre-linked.
   - While that Focus session is `RUNNING` or `PAUSED`, return to `Tasks` and try checking the task complete, deleting it, or tapping `Focus` on another task → verify the non-destructive block notice (`"Finish or cancel your active Focus session first"`) and `"Open Focus"` shortcut.
4. **Anti-Farm `+20` Fish Coin Policy & Same-Day Delete Cap (`User Story 4`)**:
   - Complete a `< 25m` task (`+0` coins), an `OVERDUE` task (`+0` coins), and `3` eligible `>= 25m` on-time tasks (`+20` coins each, banner progresses `0/3` → `3/3`).
   - Delete one of the `3` rewarded tasks today and verify banner remains `3 / 3`; complete a `4th` eligible task today and confirm `+0` coins.
   - Uncheck and re-check a previously rewarded task and confirm `+0` coins (no double payout).
