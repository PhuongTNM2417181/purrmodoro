# Tasks: Task & Custom Tag Management (`004-task-management`)

**Input**: Design documents from `specs/004-task-management/`  
**Prerequisites**: [`plan.md`](./plan.md), [`spec.md`](./spec.md), [`research.md`](./research.md), [`data-model.md`](./data-model.md), [`contracts/task-management-contracts.md`](./contracts/task-management-contracts.md), [`quickstart.md`](./quickstart.md)  
**Issue Alignment**: Phase 1 = `#14` (`TaskRepository`, `TaskRewardPolicy`, Test) · Phase 2 = `#15` (`TasksScreen` & `Tag`/`Task` Modal) · Spec Issue = `#6`

**Tests**: Mandatory unit tests (`TaskRewardPolicyTest`, plus `TaskSorterTest` and `TaskValidatorTest`) are explicitly required by `.specify/memory/constitution.md` and `specs/004-task-management/spec.md` (`SC-001`, `SC-004`).

**Organization**: Tasks follow the 2 issue-aligned delivery phases while mapping every story deliverable to `[US1]`–`[US4]` from `spec.md` so each phase is independently testable and verifiable.

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps to User Story in `spec.md` (`[US1]`–`[US4]`); omitted on shared foundation and final cross-cutting polish tasks
- All file paths are relative to the repository root (`e:/Project/AndroidProject/purrmodoro/`)

---

## Phase 1: Issue `#14` — `TaskRepository`, `TaskRewardPolicy`, Domain Engines & Mandatory Unit Tests (`Foundational`, `US1`, `US2`, `US3`, `US4`) 🎯 MVP Core

**Goal**: Deliver the pure-Kotlin task/tag domain models, `kotlinx-datetime` calendar resolver, input validator, deterministic sorter, 5-rule `+20` Fish Coin anti-farm reward policy, atomic Room + DataStore `TaskRepository` (including active-timer mutation lock and monotonic daily bonus quota), `AppContainer` DI wiring, and mandatory JVM unit tests.

**Independent Test**: Run `.\gradlew.bat testDebugUnitTest` and verify `TaskRewardPolicyTest`, `TaskSorterTest`, and `TaskValidatorTest` pass all 5 anti-farm rules, `1ms` deadline boundary (`==` vs `+1ms`), reopen/re-complete prevention, `3/day` cap, midnight rollover, deterministic `All`/`Active`/`Completed` × `Tag` sorting, and Vietnamese/hex validation with zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports in `domain/`.

### Shared Dependencies & DataStore Quota (Foundational)

- [X] T001 Add `kotlinx-datetime` `0.6.2` library entry and dependency in `gradle/libs.versions.toml` and `app/build.gradle.kts` *(shared contract — flag in PR for cross-review)*
- [X] T002 [P] Add monotonic daily bonus quota keys (`task_bonus_quota_date`, `task_bonus_quota_count` per `data-model.md`) and `recordTaskBonusClaimed` / `taskBonusQuota` helpers in `app/src/main/java/com/purrmodoro/app/data/local/datastore/UserPrefsDataStore.kt` *(shared contract — flag in PR for cross-review)*
- [X] T003 [P] Create pure-Kotlin domain models, enums (`TaskPriority`, `TaskStatus`, `TaskFilter`, `TaskBonusIneligibilityReason`), `TagColorPalette`, `TaskValidationError`, `TaskBonusEvaluation`, `TaskCompletionResult`, and constrained entities (`Tag.name`, `Tag.customColorHex`, `TaskItem.title`, `TaskItem.priority`, `TaskItem.deadlineEpochMs`, `TaskItem.status`, `TaskItem.totalFocusedMinutes`, `TaskItem.completionBonusClaimed`, `TaskItem.bonusClaimedDate`, `TaskItem.createdTimeEpochMs`, `TaskItem.completedTimeEpochMs`, `TaskBonusEvaluation.coinsToAward`, `ActiveTimerLinkState.isTimerActive`, `ActiveTimerLinkState.linkedTaskId` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/domain/model/TaskModels.kt`
- [X] T004 [P] Implement pure-Kotlin `LocalDateResolver` (`toLocalDateString`, `endOfLocalDayEpochMs` for `23:59:59.999` local end-of-day, and `atLocalTimeEpochMs` using `kotlinx-datetime` with injectable `TimeZone`) in `app/src/main/java/com/purrmodoro/app/domain/tasks/LocalDateResolver.kt` (depends on T001)

### Pure-Kotlin Domain Engines & Shared Repository Contract

- [X] T005 [P] [US1] Implement `TaskValidator` (`validateTitle`, `validateDeadlineOnSave` enforcing future deadline on new/changed values while keeping unchanged overdue deadlines valid, and `validateTagInput` enforcing `TaskItem.title`, `TaskItem.deadlineEpochMs`, `Tag.name`, and `Tag.customColorHex` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/domain/tasks/TaskValidator.kt` (depends on T003)
- [X] T006 [P] [US2] Implement `TaskSorter` (`filterAndSort` for `All`/`Active`/`Completed` × single-select `Tag` intersection and deterministic ordering per `spec.md` `FR-011`) in `app/src/main/java/com/purrmodoro/app/domain/tasks/TaskSorter.kt` (depends on T003)
- [X] T007 [P] [US4] Implement `TaskRewardPolicy` (`evaluateCompletionBonus` enforcing all 5 anti-farm rules using `EconomyConfig` constants and `TaskItem.totalFocusedMinutes`, `TaskItem.deadlineEpochMs`, `TaskItem.completionBonusClaimed`, `TaskBonusEvaluation.coinsToAward` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/domain/tasks/TaskRewardPolicy.kt` (depends on T003)
- [X] T008 [P] [US1] Define shared `TaskRepository`, `TaskMutationResult`, and `TagMutationResult` contract (including `observeTaskById` and `recordCompletedFocusMinutes` consumed by `002-pomodoro-timer`) in `app/src/main/java/com/purrmodoro/app/domain/repository/TaskRepository.kt` (depends on T003)
- [X] T009 [US4] Implement `RoomTaskRepository` using `database.withTransaction` for atomic Task/Tag CRUD, `+20` Fish Coin `Wallet` credit, monotonic `UserPrefsDataStore` daily bonus quota (`task_bonus_quota_date`, `task_bonus_quota_count` per `data-model.md`, enforcing `FR-019`), active-timer lock (`ActiveTimerLinkState.isTimerActive`, `ActiveTimerLinkState.linkedTaskId` per `data-model.md`, enforcing `FR-005`), and `recordCompletedFocusMinutes` (`FR-015`) in `app/src/main/java/com/purrmodoro/app/data/repository/RoomTaskRepository.kt` (depends on T002, T004, T005, T007, T008)
- [X] T010 Wire `LocalDateResolver`, `TaskValidator`, `TaskSorter`, `TaskRewardPolicy`, and `TaskRepository` lazily in `app/src/main/java/com/purrmodoro/app/core/di/AppContainer.kt` *(shared contract — flag in PR for cross-review)* (depends on T009)

### Mandatory JVM Unit Tests & Phase 1 Verification

- [X] T011 [P] [US4] Write mandatory unit tests covering all 5 anti-farm rules (`>= 25m` vs `0–24m`, `1ms` deadline boundary `==` vs `+1ms`, `3/day` cap, reopen/re-complete prevention, and local midnight rollover) in `app/src/test/java/com/purrmodoro/app/TaskRewardPolicyTest.kt` (depends on T004, T007)
- [X] T012 [P] [US2] Write unit tests covering deterministic `ACTIVE` vs `COMPLETED` ordering and `All`/`Active`/`Completed` × `Tag` intersection in `app/src/test/java/com/purrmodoro/app/TaskSorterTest.kt` (depends on T006)
- [X] T013 [P] [US1] Write unit tests covering Vietnamese title bounds (`1..120`), past-deadline rejection vs unchanged overdue edits, case-insensitive tag uniqueness, and `#RRGGBB`/`#AARRGGBB` hex validation in `app/src/test/java/com/purrmodoro/app/TaskValidatorTest.kt` (depends on T005)
- [X] T014 Verify Phase 1 (`#14`): run `.\gradlew.bat testDebugUnitTest` and verify zero forbidden imports (`android.*`, `java.time.*`, `java.util.Date`, `R.drawable.*`) inside `app/src/main/java/com/purrmodoro/app/domain/`

**Checkpoint**: Phase 1 (`#14`) complete — all pure-Kotlin task/anti-farm rules, repository transactions, and unit tests pass independently.

---

## Phase 2: Issue `#15` — `TasksScreen`, Filters, `OVERDUE`, `AddEditTaskModal` & Inline Tag CRUD (`US1`, `US2`, `US3`, `US4`)

**Goal**: Deliver the full `Tasks` tab experience (`TasksViewModel`, `TasksScreen`, `TaskCard`, `AddEditTaskModal` with Date + optional `HH:mm` picker and inline custom-color `Tag` CRUD, Daily Anti-Farm Reward Banner, status × tag intersection filters, live `OVERDUE` ticker, active-timer lock notice, and `NavGraph` integration).

**Independent Test**: Launch the app, navigate to `Tasks`, create Vietnamese tasks and custom-color tags, test Date + `HH:mm` live `OVERDUE` badge and rescheduling, test `All`/`Active`/`Completed` × `Tag` filters, test active-timer lock notice when a linked Focus session is `RUNNING`/`PAUSED`, and verify `+20` coin awards up to `3/3` per day (surviving same-day task deletion).

### Shared UI Helper & ViewModel State/UDF

- [ ] T015 [P] Create `TagColorUtils` (`parseTagHexColor` and `contrastingTagTextColor` for Light Warm Cream & Dark Espresso legibility without hardcoded colors in `feature/`) in `app/src/main/java/com/purrmodoro/app/core/ui/TagColorUtils.kt` *(shared contract — flag in PR for cross-review)*
- [ ] T016 [P] [US2] Create `TasksUiState.kt` (`TasksUiState`, `TaskCardUiModel`, `TaskEditorDraft`, `TagEditorDraft`, `TasksSnackbarMessage`) and `TasksUiEvent.kt` per `contracts/task-management-contracts.md` in `app/src/main/java/com/purrmodoro/app/feature/tasks/viewmodel/TasksUiState.kt` and `app/src/main/java/com/purrmodoro/app/feature/tasks/viewmodel/TasksUiEvent.kt` (depends on T003)
- [ ] T017 [US2] Implement `TasksViewModel` (`StateFlow<TasksUiState>`, `30s` `ClockProvider` ticker + `RefreshClock` for live `OVERDUE` & midnight banner rollover, status × tag intersection with automatic reset to `All Tags` on deleted tag, active-timer lock notice, and single-session `Focus` guard) in `app/src/main/java/com/purrmodoro/app/feature/tasks/viewmodel/TasksViewModel.kt` (depends on T010, T016)

### Tasks UI Components & Modal Flows

- [ ] T018 [P] [US3] Build stateless `TaskCard` composable (checkbox, `maxLines = 2` Vietnamese-safe title with strikethrough when completed, colored `Tag` chip via `TagColorUtils`, `Priority` badge, `Deadline` / `OVERDUE` alert badge, `FR-021` bonus readiness line, compact `Focus` button on `ACTIVE` tasks, `48.dp` touch targets) in `app/src/main/java/com/purrmodoro/app/feature/tasks/ui/TaskCard.kt` (depends on T015, T016)
- [ ] T019 [P] [US1] Build `AddEditTaskModal` composable (Title input with inline error, `LOW`/`MEDIUM`/`HIGH` selector, Material 3 `DatePickerDialog` + optional `TimePickerDialog` defaulting to `23:59:59.999` + `Clear` action, inline `Tag` picker & Tag create/rename/recolor/delete manager with `TagColorPalette` swatches + custom `#RRGGBB` input, and Task delete confirmation dialog) in `app/src/main/java/com/purrmodoro/app/feature/tasks/ui/AddEditTaskModal.kt` (depends on T015, T016)
- [ ] T020 [US2] Build `TasksScreen` composable (Daily Anti-Farm Reward Banner `"Today's Task Bonus: X / 3"`, `All`/`Active`/`Completed` chips, horizontally scrollable single-select `Tag` filter row omitted when `tags.isEmpty()`, `LazyColumn` of `TaskCard`s, Empty State & Filter Empty State, `+` FAB, lifecycle `ON_RESUME` `RefreshClock`, and Snackbar host with `"Open Focus"` action) in `app/src/main/java/com/purrmodoro/app/feature/tasks/ui/TasksScreen.kt` (depends on T017, T018, T019)
- [ ] T021 [US3] Wire `TasksScreen`, `TasksViewModel`, `onFocusTask`, and `onOpenActiveFocus` callbacks in `app/src/main/java/com/purrmodoro/app/core/navigation/NavGraph.kt` *(shared contract — flag in PR for cross-review)* (depends on T020)

### Cross-Cutting Verification & Polish

- [ ] T022 Update Section `1.1 Repo Map` in `AGENTS.md` to remove `[planned]` tags for `domain/repository/`, `feature/tasks/`, and `TaskRewardPolicyTest` (depends on T021)
- [ ] T023 Run KMP & theme static checks (zero `android.*`/`java.time.*`/`java.util.Date`/`R.drawable.*` in `domain/` & `feature/tasks/viewmodel/`, zero `Color(0x...)` in `feature/tasks/`) per `specs/004-task-management/quickstart.md`
- [ ] T024 Run `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest` and verify zero build errors and 100% passing unit tests
- [ ] T025 Execute manual QA checklist (Vietnamese CRUD, Date+Time live `OVERDUE`, Status × Tag filter, active-timer lock, `+20` anti-farm cap & same-day delete monotonicity) per `specs/004-task-management/quickstart.md`

**Checkpoint**: Phase 2 (`#15`) complete — all `004-task-management` UI flows, filters, live `OVERDUE`, and anti-farm UX verified end-to-end.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (`#14` — Core Domain, Repo & Unit Tests)**: Blocks Phase 2 (`#15`); `T001`–`T004` initialize dependencies, DataStore quota keys, domain models, and `kotlinx-datetime` calendar math before `RoomTaskRepository` (`T009`).
- **Phase 2 (`#15` — Tasks UI & Navigation)**: Starts after `AppContainer` (`T010`) wires `TaskRepository` and engines; `T015` and `T016` can start in parallel right after `T003` (`TaskModels.kt`).

### User Story Dependencies

- **US1 (Task & Tag CRUD + History-Safe Delete)**: Implemented across `T005`, `T008`, `T009`, `T013`, `T019` — independently testable via `TaskValidatorTest` and modal CRUD.
- **US2 (Status × Tag Filters, Ordering & `OVERDUE`)**: Implemented across `T006`, `T012`, `T016`, `T017`, `T020` — independently testable via `TaskSorterTest` and filter/deadline transitions.
- **US3 (Focus Linking & Minute Accumulation)**: Implemented across `T008`, `T009` (`recordCompletedFocusMinutes`), `T018`, `T021` — exposes the clean boundary consumed by `002-pomodoro-timer`.
- **US4 (Anti-Farm `+20` Bonus & `3/Day` Cap)**: Implemented across `T002`, `T007`, `T009`, `T011`, `T020` — independently testable via `TaskRewardPolicyTest` and completion toggles.

---

## Parallel Examples

```text
# Phase 1 parallel batch after T001 & T003:
T002: Monotonic daily bonus quota keys in UserPrefsDataStore.kt
T004: LocalDateResolver in domain/tasks/LocalDateResolver.kt
T005: TaskValidator in domain/tasks/TaskValidator.kt
T006: TaskSorter in domain/tasks/TaskSorter.kt
T007: TaskRewardPolicy in domain/tasks/TaskRewardPolicy.kt
T008: TaskRepository interface in domain/repository/TaskRepository.kt

# Phase 1 unit tests parallel batch:
T011: TaskRewardPolicyTest.kt
T012: TaskSorterTest.kt
T013: TaskValidatorTest.kt

# Phase 2 UI parallel batch after T015 & T016:
T018: TaskCard.kt
T019: AddEditTaskModal.kt
```

---

## Implementation Strategy

### MVP First (Phase 1 = `#14` → Phase 2 = `#15`)

1. Complete **Phase 1 (`#14`)** first (`T001`–`T014`) and verify `.\gradlew.bat testDebugUnitTest` passes so `002-pomodoro-timer` (Dev A) can immediately consume `TaskRepository.observeTaskById` and `recordCompletedFocusMinutes` without waiting for `TasksScreen` UI.
2. Complete **Phase 2 (`#15`)** (`T015`–`T025`) to deliver the complete `Tasks` tab, custom-color `Tag` CRUD, `Status × Tag` intersection filtering, live `OVERDUE` alerts, and anti-farm Daily Reward Banner.
3. Flag all shared-contract edits (`gradle/libs.versions.toml`, `app/build.gradle.kts`, `UserPrefsDataStore.kt`, `AppContainer.kt`, `TagColorUtils.kt`, `NavGraph.kt`) in the corresponding PRs for cross-review.
