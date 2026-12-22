# Feature Specification: Task & Custom Tag Management (`004-task-management`)

**Feature Branch**: `spec/004-task-management` *(drafted on `spec/003-004-cafe-tasks`)*  
**Created**: 2026-12-16  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)  
**Related Economy Spec**: [`specs/003-cafe-catdex-economy/spec.md`](../003-cafe-catdex-economy/spec.md)  
**Issue Reference**: `#6` (`spec(tasks): write 004-task-management spec, plan & tasks`)

**Input**: User description: "Spec 004-task-management (spec.md, plan.md, tasks.md): Chốt CRUD Task & custom color Tag, bộ lọc All/Active/Completed, trạng thái OVERDUE, và chính sách chống cày xu (+20 xu khi hoàn thành Task có >= 25m focus, không trễ hạn, tối đa 3 task/ngày)."

---

## Clarifications

### Session 2026-12-16

- Q: How should task deadlines be selected and validated when creating or editing a task? → A: Option A — Date + optional Time (`HH:mm`), defaulting to `23:59:59.999` local end-of-day if only a date is picked; when setting or changing a deadline, it must be strictly in the future (`deadline > current_time`) or cleared (leaving an existing deadline unchanged while editing other fields remains allowed).
- Q: When an active task has already passed its deadline (`OVERDUE`), should editing or clearing its deadline restore `+20` Fish Coin bonus eligibility? → A: Option A — Allow rescheduling (to a future timestamp) or clearing the deadline while `ACTIVE`; `+20` bonus eligibility is evaluated strictly against the task's current deadline at completion time (`deadline == null` or `completed_time <= deadline`), requiring zero extra schema fields on `Task`.
- Q: What should happen if a user tries to mark a task `COMPLETED` or delete it while a `RUNNING` or `PAUSED` Focus session is currently linked to that task? → A: Option A — Block both completing and deleting the linked task while its Focus session is `RUNNING` or `PAUSED`, displaying a clear notice (`"Finish or cancel your active Focus session first"`) with a shortcut to `Focus Session`.
- Q: Should the `Tasks` tab also allow filtering the task list by `Tag` in addition to the `All` / `Active` / `Completed` status chips? → A: Option B — Provide both the status filter row (`All` / `Active` / `Completed`) and a single-select horizontally scrollable `Tag` filter row (`All Tags` [default] or one selected `Tag`) combined as an intersection filter; deleting the currently selected `Tag` automatically resets the Tag filter to `All Tags`.

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Task CRUD, Custom Color Tags & History-Safe Deletion (Priority: P1)

From the `Tasks` tab, a user can create, view, edit, and delete tasks, and organize them with custom-colored `Tag` labels created and managed directly from the task workflow. Each task has a required title (supporting full Vietnamese diacritics), an optional single `Tag`, a priority (`LOW`, `MEDIUM`, or `HIGH`), and an optional deadline. Deleting a `Tag` unlinks it from all associated tasks without deleting those tasks, and deleting a `Task` preserves all historical focus sessions (`task_id = null` with `task_title_snapshot` saved) so statistics, streaks, the task title in History, and Fish Coin balances remain untouched.

**Why this priority**: Task and Tag organization is the structural foundation of the `Tasks` tab; without reliable CRUD, custom tag coloring, and history-safe deletion, filtering, focus linking, and anti-farm coin rewards cannot operate safely.

**Independent Test**: Open the `Tasks` tab in an empty state, create custom-color tags and tasks with varied priorities and deadlines, edit task and tag properties, delete a tag and verify tasks remain intact, and delete a task that has completed focus history while verifying focus statistics and Wallet coins are preserved.

**Acceptance Scenarios**:

1. **Given** the `Tasks` tab has no tasks yet, **When** the user views the screen, **Then** an encouraging empty state (`"No tasks yet — add one or start Free Focus!"`) with a quick `Add Task` action and the floating `+` button are shown; tapping either opens the Add/Edit Task modal, and saving a valid non-blank title (trimmed, `1–120` characters, default `MEDIUM` priority) adds the task immediately to the list.
2. **Given** the Add/Edit Task modal is open, **When** the user enters a blank or whitespace-only title and attempts to save, **Then** saving is rejected with an inline validation message and no empty task is created.
3. **Given** the user opens the Tag picker/manager inside the Add/Edit Task modal, **When** the user creates a new tag with a unique non-blank name (e.g., `"Đồ án tốt nghiệp"`) and chooses a custom `#RRGGBB` color from curated swatches or a custom hex input, or renames/recolors an existing tag, **Then** the tag appears alphabetically alongside `"No Tag"` and all tasks assigned to that tag immediately reflect the updated name and color.
4. **Given** one or more tasks are linked to an existing `Tag` (e.g., `"Study"`), **When** the user deletes that `Tag` from the Tag manager, **Then** the tag is removed from the list and every previously linked task remains intact with no tag assigned (`tag_id = null`).
5. **Given** an existing `Task` in the list, **When** the user opens it for editing and updates its title, tag, priority, or deadline (including setting a date-only deadline that defaults to `23:59:59.999` local end-of-day, or clearing the deadline), **Then** the updated attributes persist immediately without resetting `total_focused_minutes` or prior bonus-claim history.
6. **Given** a `Task` has previously recorded `FocusSession` history, **When** the user chooses Delete and confirms the deletion prompt, **Then** the task is removed from the `Tasks` list while all linked historical `FocusSession` records remain preserved (`task_id = null`, `task_title_snapshot` keeping the task's title) and previously earned Fish Coins remain in the `Wallet`.

---

### User Story 2 - `All` / `Active` / `Completed` & `Tag` Filtering, Deterministic Ordering & `OVERDUE` State (Priority: P1)

Users can switch effortlessly between `All`, `Active`, and `Completed` status views—and optionally narrow the list to a single custom-colored `Tag` via a horizontally scrollable `Tag` filter row (`All Tags` or a selected `Tag`)—on the `Tasks` tab while seeing tasks in a predictable priority-and-deadline order. Any `ACTIVE` task whose deadline has passed is automatically surfaced as `OVERDUE` with a clear alert badge indicating that its `+20` completion coin bonus is no longer available, without corrupting the underlying persisted `ACTIVE` vs `COMPLETED` task status.

**Why this priority**: Clear status and tag filtering, predictable sorting, and unambiguous `OVERDUE` detection let students immediately see what needs focus next and understand why late tasks cannot be farmed for completion bonuses.

**Independent Test**: Populate a mix of `ACTIVE` tasks (overdue, due soon, due later, and no deadline) and `COMPLETED` tasks across multiple tags, switch across `All`, `Active`, and `Completed` filter chips and the horizontal `Tag` filter row (`All Tags` vs a specific `Tag`), verify deterministic sort order, and advance or cross a deadline boundary by `1` millisecond to confirm live `OVERDUE` status transitions.

**Acceptance Scenarios**:

1. **Given** the user has both `ACTIVE` and `COMPLETED` tasks, **When** the user selects `All` (default), `Active`, or `Completed`, **Then** `All` shows both groups, `Active` shows only `ACTIVE` tasks (including overdue ones), and `Completed` shows only `COMPLETED` tasks, updating immediately without losing scroll stability.
2. **Given** multiple `ACTIVE` and `COMPLETED` tasks exist in `All` view, **When** the list renders, **Then** all `ACTIVE` tasks appear above `COMPLETED` tasks; within `ACTIVE` tasks, tasks with deadlines appear before tasks without deadlines sorted by earliest deadline ascending (putting overdue items at the top), ties break by priority (`HIGH` → `MEDIUM` → `LOW`) then newest creation time; and `COMPLETED` tasks sort by most recent completion time descending.
3. **Given** an `ACTIVE` task has a `deadline` and the current device timestamp moves past that deadline (`current_time > deadline`), **When** the user views the `Tasks` tab (`All` or `Active` filter), **Then** the task remains in the `Active` filter (persisted status stays `ACTIVE`) and displays a high-contrast `OVERDUE` alert badge plus a clear cue that the `+20` completion bonus is forfeited.
4. **Given** an `ACTIVE` task has `current_time <= deadline` (including the exact boundary `current_time == deadline`) or has no deadline (`deadline == null`), **When** the user views the task, **Then** it is treated as on time and does **not** display an `OVERDUE` badge.
5. **Given** an `OVERDUE` active task has its deadline rescheduled to a future timestamp (`deadline > current_time`) or cleared (`deadline = null`) while still `ACTIVE`, **When** saved, **Then** the `OVERDUE` badge clears immediately and the task becomes eligible for the `+20` bonus upon completion (if `>= 25` focused minutes, unclaimed, and `< 3/day` cap); conversely, a `COMPLETED` task never retroactively turns `OVERDUE` or gains a bonus from post-completion deadline edits.
6. **Given** multiple tasks exist across different tags (`"Study"`, `"Work"`, and untagged), **When** the user selects `Active` and taps the `"Study"` chip in the horizontal Tag filter row, **Then** only `ACTIVE` tasks assigned to `"Study"` are displayed; if `"Study"` is deleted while selected, the Tag filter automatically resets to `All Tags`.

---

### User Story 3 - Focus-Linked Task Progress & One-Tap Focus Launch (Priority: P1)

Each `ACTIVE` task card shows its accumulated focus progress toward the `25`-minute threshold (`0/25m to unlock +20c` up to `24/25m`, or `Focused >=25m · +20c ready` once eligible) and provides a one-tap `Focus` button that jumps straight into `Focus Session` linked to that task. Only genuine completed `FOCUS` sessions add minutes to the task's `total_focused_minutes` counter; cancelled, given-up, and break sessions add `0` minutes.

**Why this priority**: Linking Focus sessions to tasks is the direct link between time spent studying and unlocking the `+20` Fish Coin completion bonus; preventing cancelled, abandoned, or break sessions from inflating task focus minutes is essential to the anti-farm design.

**Independent Test**: Tap `Focus` on an active task both when idle and when another timer session is already running/paused; complete a linked `25`-minute Focus session and confirm `total_focused_minutes` increases to `25` and updates the card cue; run a `<= 15s` cancel, a post-grace `GIVEN_UP`, and a `BREAK` session linked to a task and confirm `0` focused minutes are added.

**Acceptance Scenarios**:

1. **Given** an `ACTIVE` task and no timer session is currently `RUNNING` or `PAUSED`, **When** the user taps the task's `Focus` button, **Then** the app navigates directly to `Focus Session` with that task pre-attached in the Active Task Banner.
2. **Given** another Focus or Break session is already `RUNNING` or `PAUSED`, **When** the user taps `Focus` on a task card, **Then** starting a second concurrent timer is blocked and the user is notified or routed to the active session instead.
3. **Given** a linked `FOCUS` session completes (`outcome_status = COMPLETED`) with `25` minutes of actual focus duration (`1,500` seconds), **When** the session settles, **Then** the linked task's `total_focused_minutes` increases by `25` (`0/25m` becomes `Focused >=25m · +20c ready` if on time, unclaimed, and below the daily cap).
4. **Given** a linked `FOCUS` session ends within the `15`-second opening grace period (`CANCEL`), ends as post-grace `GIVEN_UP`, or a `BREAK` session finishes (`COMPLETED` or `SKIPPED`), **When** the session ends, **Then** the task's `total_focused_minutes` increases by `0` minutes.

---

### User Story 4 - Anti-Farm Task Completion Coin Bonus Policy (`+20` Fish Coins, Max `3/Day`) (Priority: P1)

When a user checks off an `ACTIVE` task as `COMPLETED`, the system evaluates five strict anti-farm conditions before awarding the one-time `+20` Fish Coin task completion bonus: the task must be transitioning to `COMPLETED`, must never have claimed its bonus before, must have accumulated at least `25` focused minutes (`total_focused_minutes >= 25`), must be completed on time (`deadline == null` or `completed_time <= deadline`), and fewer than `3` tasks may already have claimed the bonus on the current local calendar date. Tasks that do not qualify can still be completed freely for task tracking, earning `+0` bonus coins.

**Why this priority**: Preventing rapid create-and-check-off coin farming is one of the core rules of Purrmodoro's economy, ensuring Fish Coins come from authentic focus effort rather than empty checklist spam.

**Independent Test**: Test task completion across all five conditions: (a) eligible `>= 25m` on-time task under daily cap (`+20` coins, banner `1/3`), (b) `< 25m` focus (`+0`), (c) overdue (`+0`), (d) 4th eligible task on the same local date (`+0`), (e) uncheck and re-complete (`+0`), and (f) local midnight rollover (`0/3` next day).

**Acceptance Scenarios**:

1. **Given** an `ACTIVE` task has `total_focused_minutes >= 25`, has `completion_bonus_claimed_status == false`, is on time (`deadline == null` or `completed_time <= deadline`), and today's local-date claimed count is `< 3` (e.g., `0 / 3`), **When** the user checks the task as `COMPLETED`, **Then** the task becomes `COMPLETED`, `completion_bonus_claimed_status` becomes `true` with `bonus_claimed_date` set to today's local `YYYY-MM-DD`, the `Wallet` increases atomically by `+20` Fish Coins, and the Daily Anti-Farm Reward Banner updates to `Today's Task Bonus: 1 / 3 (+20 coins after >=25m focus)`.
2. **Given** an `ACTIVE` task has `total_focused_minutes < 25` (e.g., `0` or `24` minutes), **When** the user checks the task as `COMPLETED`, **Then** the task completes normally (`status = COMPLETED`), the `Wallet` changes by `+0` coins, the daily bonus count does not increment, and a clear non-blocking message informs the user that `25+` focused minutes were required for the `+20` bonus.
3. **Given** an `ACTIVE` task has `total_focused_minutes >= 25` but is `OVERDUE` (`completed_time > deadline`), **When** the user checks the task as `COMPLETED`, **Then** the task completes normally, `+0` bonus coins are awarded, `completion_bonus_claimed_status` remains `false`, and the user is informed that overdue tasks do not award the `+20` bonus.
4. **Given** the user has already claimed `+20` Fish Coins on `3` distinct tasks today (`Today's Task Bonus: 3 / 3`), **When** the user completes a 4th eligible on-time task with `>= 25` focused minutes on the same local calendar day, **Then** the 4th task completes normally with `+0` bonus coins and the banner remains `3 / 3` (`Daily bonus limit reached`).
5. **Given** a task previously claimed its `+20` completion bonus (`completion_bonus_claimed_status == true`), **When** the user unchecks it back to `ACTIVE` and later checks it as `COMPLETED` again (even on a new calendar day), **Then** `+0` additional coins are credited, `Wallet` is never reduced on uncheck, and `completion_bonus_claimed_status` stays `true`.
6. **Given** `3` task bonuses were claimed yesterday (`YYYY-MM-DD`), **When** the device clock crosses midnight into the new local calendar date, **Then** the Daily Anti-Farm Reward Banner resets to `Today's Task Bonus: 0 / 3 (+20 coins after >=25m focus)` and up to `3` eligible tasks can earn `+20` coins today.

---

### Edge Cases

- **Reopen & Re-Complete Exploit Prevention**: Unchecking a `COMPLETED` task back to `ACTIVE` clears `completed_time` (`null`) while permanently preserving `total_focused_minutes`, `completion_bonus_claimed_status`, `bonus_claimed_date`, and previously awarded `Wallet` coins so toggling completion never grants duplicate rewards or clawbacks.
- **Same-Day Delete-After-Claim Cap Bypass Prevention**: If a user completes a task, claims `+20` Fish Coins today (`1 / 3`), and then deletes that task on the same local calendar day, the day's `X / 3` bonus quota MUST NOT decrease back to `0 / 3`. Across all combinations of creating, completing, and deleting tasks on one local day, a user can claim at most `3` task completion bonuses (`+60` Fish Coins maximum per local day).
- **Exact Deadline Boundary (`1ms` Precision)**: Completing a task at `completed_time == deadline` is treated as on time (eligible for `+20` coins if other criteria hold); completing at `completed_time == deadline + 1ms` is `OVERDUE` and awards `+0` bonus coins.
- **Date-Only Deadline Default & Future Validation**: Selecting a calendar date without specifying an explicit time defaults the task deadline to `23:59:59.999` on that local calendar date so a task due "today" stays on time through the end of the day; attempting to save a newly set or modified deadline in the past (`deadline <= current_time`) is rejected with inline validation feedback.
- **Mutating an Actively Linked Task**: While a `RUNNING` or `PAUSED` Focus session is linked to a task, attempting to check that task off (`COMPLETED`) or delete it MUST be blocked with a clear notice (`"Finish or cancel your active Focus session first"`) and a quick shortcut back to `Focus Session`, preventing accidental `+20` bonus forfeiture or mid-session state conflicts.
- **Single Active/Paused Timer Guard**: Tapping `Focus` on any task while another Focus or Break session is already `RUNNING` or `PAUSED` MUST NOT start or overwrite the running timer.
- **Tag Input & Color Validation**: Blank or whitespace-only tag names, duplicate tag names differing only by case or outer whitespace (e.g., `"Work"` vs `" work "`), and invalid hex color strings outside `#RRGGBB` or `#AARRGGBB` MUST be rejected with clear validation feedback.
- **Cross-Midnight Focus & Completion**: If a user starts focusing before midnight and finishes the task after local midnight, `bonus_claimed_date` (`YYYY-MM-DD`) is evaluated using the device's local timezone at the exact moment of task completion (`completed_time`).
- **Vietnamese Diacritics & Narrow Viewport Wrapping**: Long Vietnamese task titles wrap up to `2` lines with ellipsis on task cards and `1` line with ellipsis on the Active Focus Banner without clipping upper/lower diacritic marks on `360dp`-wide screens.

---

## Requirements *(mandatory)*

### Functional Requirements

#### 1. Task CRUD & Display
- **FR-001**: System MUST allow users to create and edit tasks from the `Tasks` tab via the Add/Edit Task modal, capturing:
  - `title`: required, trimmed non-blank string (`1–120` characters) supporting full Vietnamese diacritics.
  - `tag`: optional single `Tag` (`0..1` per task) or `"No Tag"`.
  - `priority`: `LOW`, `MEDIUM` (default), or `HIGH`.
  - `deadline`: optional local date and optional time (`HH:mm`); selecting a date without an explicit time defaults to `23:59:59.999` local end-of-day; whenever a user sets or modifies a deadline, it MUST be strictly in the future (`deadline > current_time`) or cleared (`null`), while editing non-deadline fields on an already-overdue task keeps its existing deadline unchanged.
- **FR-002**: System MUST reject saving a task with an empty or whitespace-only title and display inline validation feedback without dismissing the modal.
- **FR-003**: System MUST preserve `total_focused_minutes`, `completion_bonus_claimed_status`, `bonus_claimed_date`, `created_time`, and `completed_time` when editing a task's title, tag, priority, or deadline.
- **FR-004**: System MUST require confirmation before deleting a task and, upon confirmation, delete the task while preserving all linked historical `FocusSession` records (`task_id = null`, keeping `task_title_snapshot` so Recent Sessions still displays the plain task title; falling back to `"Free Focus"` only when no task was ever linked) and keeping all previously earned Fish Coins in `Wallet`.
- **FR-005**: While a task is linked to an active (`RUNNING` or `PAUSED`) Focus session, the system MUST block both marking that task `COMPLETED` and deleting it, displaying a clear notice (`"Finish or cancel your active Focus session first"`) with a shortcut to return to `Focus Session`. (Editing non-destructive metadata such as title, tag, or priority remains allowed.)

#### 2. Custom Color Tag CRUD
- **FR-006**: System MUST provide inline `Tag` creation, editing (rename and recolor), alphabetical listing, and deletion directly inside the Add/Edit Task Tag picker/manager so users can organize tasks without leaving the `Tasks` flow.
- **FR-007**: System MUST enforce trimmed, non-blank, case-insensitive unique `tag_name` values (`1–30` characters) and valid hex `custom_color` values (`#RRGGBB` or `#AARRGGBB`) selectable from curated theme-harmonized color swatches or custom hex input.
- **FR-008**: Updating a `Tag`'s name or `custom_color` MUST immediately reflect across all tasks referencing that tag and ensure legible text contrast over the tag chip in both Light and Dark themes.
- **FR-009**: Deleting a `Tag` MUST clear the tag assignment (`tag_id = null`) on all tasks referencing it without deleting any tasks or altering any task's focus history or bonus status.

#### 3. Filtering, Ordering & `OVERDUE` Status
- **FR-010**: The `Tasks` tab MUST provide:
  - Status filter chips for `All` (default), `Active` (all tasks with `status = ACTIVE`, including overdue tasks), and `Completed` (all tasks with `status = COMPLETED`).
  - A horizontally scrollable single-select `Tag` filter row (`All Tags` [default] followed by all saved tags in alphabetical order with each tag's custom color indicator; omitted when zero tags exist), applied as a logical intersection (`status` AND `tag`), and automatically resetting to `All Tags` if the currently selected `Tag` is deleted.
  - An encouraging empty state when the list has no tasks, or a filter-specific empty message when the active status/tag filter combination yields zero matches.
- **FR-011**: System MUST order displayed tasks deterministically:
  - In `All`: `ACTIVE` tasks first, followed by `COMPLETED` tasks.
  - Within `ACTIVE` tasks: tasks with a `deadline` first (sorted by `deadline` ascending, so overdue and earliest-due tasks appear at the top), followed by tasks without a `deadline`; ties break by `priority` (`HIGH` → `MEDIUM` → `LOW`), then `created_time` descending.
  - Within `COMPLETED` tasks: sorted by `completed_time` descending.
- **FR-012**: Persisted `Task.status` MUST remain strictly `ACTIVE` or `COMPLETED`. `OVERDUE` MUST be computed dynamically whenever `status == ACTIVE`, `deadline != null`, and `current_time > deadline` (refreshed reactively as time passes and on screen resume).
- **FR-013**: Every task card MUST display its checkbox, title (`max 2` lines with ellipsis), optional colored `Tag` chip, `Priority` badge, `Deadline` or `OVERDUE` alert badge (when overdue), focus progress / bonus status indicator, and (for `ACTIVE` tasks only) a compact `Focus` button meeting minimum `48dp × 48dp` interactive touch targets.

#### 4. Focus Session Linking & Focus Minute Accumulation
- **FR-014**: Tapping `Focus` on an `ACTIVE` task card when no timer session is `RUNNING` or `PAUSED` MUST open `Focus Session` linked to that task (`taskId`); tapping `Focus` while another timer session is already `RUNNING` or `PAUSED` MUST prevent starting a concurrent session and guide the user back to the active session.
- **FR-015**: System MUST expose task lookup and focus-minute accumulation operations so when a linked `FOCUS` session finishes with `outcome_status = COMPLETED`, the linked task's `total_focused_minutes` atomically increments by `actual_duration_seconds / 60`.
- **FR-016**: Sessions ending as opening-grace `CANCEL` (`<= 15s`), post-grace `GIVEN_UP`, or `BREAK` (`COMPLETED` or `SKIPPED`) MUST add `0` minutes to `total_focused_minutes`.

#### 5. Anti-Farm Task Completion Bonus Policy (`+20` Coins, `>= 25m` Focus, On Time, Max `3/Day`)
- **FR-017**: Checking an `ACTIVE` task as `COMPLETED` MUST record `status = COMPLETED`, `completed_time = currentEpochMs`, and atomically evaluate the `+20` Fish Coin completion bonus using the exact decision matrix below:

  | Case | Prior Status | `total_focused_minutes` | On Time (`deadline == null` or `completed_time <= deadline`) | Bonus Already Claimed? | Claimed Today (`YYYY-MM-DD`) | Resulting Status & Bonus Action |
  | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
  | **Eligible** | `ACTIVE` | `>= 25` | Yes | No (`false`) | `< 3` (`0`, `1`, or `2`) | `COMPLETED`, `bonus_claimed = true`, `bonus_claimed_date = today`, **`+20` Fish Coins** |
  | **Insufficient Focus** | `ACTIVE` | `< 25` (`0–24`) | Any | No | Any | `COMPLETED`, `bonus_claimed = false`, **`+0` Fish Coins** |
  | **Overdue** | `ACTIVE` | Any | No (`completed_time > deadline`) | No | Any | `COMPLETED`, `bonus_claimed = false`, **`+0` Fish Coins** |
  | **Daily Cap Reached** | `ACTIVE` | `>= 25` | Yes | No | `>= 3` | `COMPLETED`, `bonus_claimed = false`, **`+0` Fish Coins** |
  | **Already Claimed** | `ACTIVE` | Any | Any | Yes (`true`) | Any | `COMPLETED`, retains original `bonus_claimed = true` & `bonus_claimed_date`, **`+0` Fish Coins** |
  | **Reopen (Uncheck)** | `COMPLETED` | Preserved | N/A | Preserved | Preserved | `ACTIVE`, `completed_time = null`, retains `bonus_claimed` & `bonus_claimed_date`, **`0` Coin Change** |

  - Rescheduling an `ACTIVE` overdue task's deadline to a future timestamp (`deadline > current_time`) or clearing it (`deadline = null`) restores on-time eligibility when subsequently checked as `COMPLETED` (still subject to `>= 25` focused minutes, one-time per task, and `< 3/day` cap). Editing a `COMPLETED` task's deadline never retroactively grants a `+20` bonus.

- **FR-018**: When all 5 conditions hold, marking the task `COMPLETED`, setting `completion_bonus_claimed_status = true` with `bonus_claimed_date = today` (`YYYY-MM-DD` in device local timezone), incrementing today's claimed bonus counter, and crediting `+20` Fish Coins to singleton `Wallet` MUST execute in a single atomic transaction so partial rewards never occur.
- **FR-019**: Deleting a task that already claimed its `+20` bonus on the current local calendar date MUST NOT decrement or reset today's claimed count (`X / 3`); the daily cap of `3` claimed task bonuses (`+60` coins max) per local calendar date MUST hold across all task deletions.
- **FR-020**: The `Tasks` tab MUST display the Daily Anti-Farm Reward Banner (`"Today's Task Bonus: X / 3 (+20 coins after >=25m focus)"`) reflecting the live count of bonuses claimed on the current local date (`0..3`), rolling over automatically to `0 / 3` at local midnight.
- **FR-021**: Each `ACTIVE` task card MUST communicate accurate bonus readiness to the user:
  - When `completion_bonus_claimed_status == true`: `"Bonus already claimed"`
  - Else when `OVERDUE`: `"Overdue · +20c bonus unavailable"`
  - Else when `total_focused_minutes < 25`: `"X/25m to unlock +20c"`
  - Else when `todayClaimedCount >= 3`: `"Focused >=25m · Daily bonus cap (3/3) reached"`
  - Else: `"Focused >=25m · +20c ready"`
- **FR-022**: The `Tasks` tab MUST support long-press multi-selection on task cards to enter Selection Mode (`Back` or `×` exits, `All` toggles all visible filtered tasks), enabling:
  - **Batch Edit Tag**: Assign a single `Tag` or clear to `"No Tag"` across all selected tasks in one transaction (allowed even if a selected task is linked to an active Focus session).
  - **Batch Delete**: Display a confirmation warning dialog before deleting; atomically snapshot `task_title_snapshot` and preserve daily bonus quota for deleted tasks, and **skip** any task currently linked to a `RUNNING` or `PAUSED` Focus session (deleting all other selected tasks and surfacing a notice with a shortcut to `Focus Session`).

---

### Key Entities

- **`Task`**: A user-managed study or work item with `task_id`, optional `tag_id`, `title`, `priority` (`LOW | MEDIUM | HIGH`), optional `deadline` (epoch ms), persisted `status` (`ACTIVE | COMPLETED`), `total_focused_minutes` (`>= 0`), `completion_bonus_claimed_status` (`Boolean`), `bonus_claimed_date` (`YYYY-MM-DD?`), `created_time`, and `completed_time`. `OVERDUE` is derived from `status == ACTIVE && deadline != null && current_time > deadline`.
- **`Tag`**: A reusable user-defined category label with `tag_id`, unique non-blank `tag_name`, and `custom_color` (`#RRGGBB` / `#AARRGGBB`) linked `0..N` to `Task` rows (`ON DELETE SET NULL`).
- **`Daily Task Bonus Quota`**: The per-local-date (`YYYY-MM-DD`) record of how many tasks have claimed the `+20` Fish Coin completion bonus on that date (`0..3`), which remains monotonic for that date even if a rewarded task is subsequently deleted.
- **`Wallet`**: The singleton currency balance (`wallet_id = 1`) credited with `+20` Fish Coins per eligible task completion.
- **`FocusSession`**: Shared session log referencing optional `task_id` (`ON DELETE SET NULL`), contributing `actual_duration / 60` minutes to `Task.total_focused_minutes` solely on `COMPLETED` `FOCUS` sessions.

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: `100%` of task completion evaluations across all test cases (eligible, `< 25m` focus, `1ms` past deadline, `4th` eligible task on the same local day, reopen/re-complete, and same-day delete-after-claim) enforce the exact `+20` Fish Coin reward and `3/day` (`+60` coins max) cap with `0` double payouts or negative balances.
- **SC-002**: Users can create a task with a custom-colored tag in under `15` seconds, filter instantaneously across `All`/`Active`/`Completed` and optional `Tag` filters, and launch a task-linked Focus session in `1` tap from any `ACTIVE` task card.
- **SC-003**: `100%` of tag deletions leave all linked tasks intact without tags, and `100%` of task deletions preserve all linked focus session records (retaining `task_title_snapshot`) without reducing Focus statistics, streaks, or Wallet balances.
- **SC-004**: `100%` of `ACTIVE` tasks past their deadline display the `OVERDUE` indicator and forfeit the `+20` bonus at the exact `current_time > deadline` boundary while on-time tasks (`current_time <= deadline`) remain eligible.
- **SC-005**: `100%` of Vietnamese diacritic task titles and custom `#RRGGBB` tag chips render cleanly without clipping or unreadable contrast across Light and Dark modes on `360dp`-wide viewports.

---

## Assumptions

- **Inherited Foundation (`001-core-architecture`)**: Shared persistence schema (`Task`, `Tag`, `Wallet`, `FocusSession`), `All/Active/Completed` screen layout (extended with the horizontally scrollable single-select `Tag` filter row while preserving `360dp` layout clarity), Light/Dark design tokens, typography (`Plus Jakarta Sans` for Vietnamese user text, `Silkscreen` for badges/counters), and `48dp` minimum touch targets follow `specs/001-core-architecture/spec.md` and `specs/001-core-architecture/ui-guidelines.md`.
- **Anti-Farm Economy Constants (`003-cafe-catdex-economy`)**: The `+20` Fish Coin task bonus, `25`-minute minimum focus threshold, and `3`-task daily cap reside in the shared centralized economy configuration alongside coin earn rates (`1` coin/min) and shop item prices.
- **Feature Ownership Boundaries (`004` vs `002`, `003` & `005`)**:
  - **`004-task-management` owns (In Scope)**: All Task & Tag CRUD, Task filtering/ordering/`OVERDUE` derivation, the `Tasks` tab screen and Add/Edit Task & Tag modals, task focus-progress accumulation contract, and the atomic `+20` coin anti-farm completion reward policy.
  - **`002-pomodoro-timer` owns (Out of Scope for `004`)**: Rendering the Active Task Banner inside `Focus Session`, running the countdown timer, enforcing the single-active-timer guard during session start, and invoking `004`'s task focus-minute accumulation contract upon `COMPLETED` `FOCUS` sessions.
  - **`003-cafe-catdex-economy` owns (Out of Scope for `004`)**: Wallet currency storage/Gacha/Shop/Catdex mechanics beyond receiving `+20` task bonus credits into the shared singleton `Wallet`.
  - **`005-statistics` owns (Out of Scope for `004`)**: Aggregating `FocusSession` history (including `task_title_snapshot` records preserved after task deletion) into Streak, KPI cards, and charts.
- **MVP Exclusions**: Subtasks, recurring tasks, calendar sync, deadline push notifications/alarms, and manual drag-and-drop task reordering are deferred outside MVP scope.
