# Implementation Plan: Task & Custom Tag Management (`004-task-management`)

**Branch**: `spec/004-task-management` *(drafted on `spec/003-004-cafe-tasks`)* | **Date**: 2026-12-16 | **Spec**: [`spec.md`](./spec.md)

**Input**: Feature specification from `/specs/004-task-management/spec.md`

**Note**: This plan was generated via `/speckit-plan` against `.specify/memory/constitution.md`, `specs/001-core-architecture/spec.md`, `specs/001-core-architecture/ui-guidelines.md`, `specs/003-cafe-catdex-economy/spec.md`, and GitHub Issue `#6` (covering implementation Issues `#14` and `#15`).

---

## Summary

`004-task-management` delivers two cohesive layers while preserving clean boundaries with `002-pomodoro-timer`, `003-cafe-catdex-economy`, and `005-statistics`:

1. **Pure-Kotlin Task & Anti-Farm Domain Core + Atomic Room/DataStore Repository (`domain/` + `data/`)**:
   - Implements `TaskModels.kt` (`TaskItem`, `Tag`, `TaskPriority`, `TaskStatus`, `TaskFilter`, `TagColorPalette`, `TaskValidationError`, `ActiveTimerLinkState`) and pure-Kotlin engines `LocalDateResolver` (`kotlinx-datetime`), `TaskValidator`, `TaskSorter`, and `TaskRewardPolicy` (`+20` Fish Coins when transitioning `ACTIVE → COMPLETED`, `completionBonusClaimed == false`, `totalFocusedMinutes >= 25`, on time `deadline == null || completedTime <= deadline`, and `dailyBonusClaimedCount < 3` per local date).
   - Implements `RoomTaskRepository` behind `domain/repository/TaskRepository.kt`, executing atomic Room transactions (`database.withTransaction`) for task completion + `+20` `Wallet` credit, enforcing the active-timer mutation lock via `UserPrefsDataStore.timerState`, and maintaining a monotonic same-day bonus quota (`task_bonus_quota_date`, `task_bonus_quota_count`) in `UserPrefsDataStore` so deleting a rewarded task never reopens its daily cap slot—all with zero Room schema changes.
2. **Tasks Tab UI & UDF ViewModel (`feature/tasks/`)**:
   - Builds `TasksScreen`, `TaskCard`, `AddEditTaskModal` (Title, inline custom-color `Tag` picker/manager with curated swatches + hex input, `Low/Med/High` priority, Date + optional `HH:mm` deadline picker defaulting to `23:59:59.999`), Daily Anti-Farm Reward Banner (`Today's Task Bonus: X / 3`), status chips (`All` / `Active` / `Completed`) intersected with a horizontally scrollable single-select `Tag` filter row (`All Tags` or one `Tag`), live `OVERDUE` badges (`ClockProvider` ticker), and one-tap `Focus` launch.
   - **Out of Scope**: Countdown timer execution & `FocusSessionScreen` (`002-pomodoro-timer`), Cafe/Catdex/Shop/Gacha (`003-cafe-catdex-economy`), and Stats aggregation (`005-statistics`).

---

## Technical Context

**Language/Version**: Kotlin `2.2.10` (`JavaVersion.VERSION_11`)  
**Primary Dependencies**: Jetpack Compose BOM `2026.02.01` (Material 3), Navigation Compose `2.10.2`, AndroidX Lifecycle Runtime/ViewModel Compose `2.11.1`, Room `2.8.5` (KSP `2.3.6`), Preferences DataStore `1.3.0`, Kotlin Coroutines, `kotlinx-datetime` `0.6.2` *(added to version catalog)*  
**Storage**: Offline-first Room SQLite (`PurrmodoroDatabase` / `purrmodoro.db`, `version = 1`, `PRAGMA foreign_keys = ON`, zero DDL changes) + Preferences DataStore (`UserPrefsDataStore` for monotonic daily bonus quota and active-timer link observation)  
**Testing**: JUnit `4.13.2` + `kotlinx-coroutines-test` `1.11.0` (`TaskRewardPolicyTest`, `TaskSorterTest`, `TaskValidatorTest`); manual emulator/device QA checklist  
**Target Platform**: Android (`minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`) with KMP/iOS-ready `domain/` and `ViewModel` boundaries  
**Project Type**: Single-module Android mobile app (`com.purrmodoro.app`)  
**Performance Goals**: Instantaneous in-memory status × tag filtering & deterministic sorting; `30s` active-screen clock tick for live `OVERDUE` / midnight banner rollover with `0` UI-thread DB blocking  
**Constraints**: 100% offline, `0` hardcoded `Color(0x...)` or custom fonts in `feature/tasks/`, `48.dp` minimum touch targets, Light Warm Cream & Dark Espresso contrast compliance on custom tag chips, zero `android.*`/`java.time.*`/`java.util.Date`/`R.drawable.*` in `domain/` or `TasksViewModel`  
**Scale/Scope**: 1 primary `Tasks` tab screen + Add/Edit Task modal + inline Tag picker/editor + confirmation/notice prompts (`Task` & `Tag` Room tables)

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Guardrail | Pre-Research | Post-Design | Notes |
| :--- | :--- | :--- | :--- |
| **I. Simplicity First** | PASS | PASS | Reuses existing `TaskEntity`, `TagEntity`, `WalletDao`, `TaskDao`, `TagDao`, `PurrCard`, `PurrButton`; no speculative abstractions or DB migrations. |
| **II. Offline-First** | PASS | PASS | 100% local Room + Preferences DataStore; zero network calls. |
| **III. Spec-Driven Development** | PASS | PASS | Every CRUD, filter, `OVERDUE`, active-timer lock, and `+20` anti-farm rule traces directly to `specs/004-task-management/spec.md` (including Clarifications Q1–Q4). |
| **IV. Strict Scope** | PASS | PASS | Subtasks, recurring tasks, deadline notifications, and drag-and-drop sorting deferred; Focus timer execution stays in `002-pomodoro-timer`. |
| **Single-Module MVVM + UDF** | PASS | PASS | `TasksViewModel` exposes single `StateFlow<TasksUiState>` collected via `collectAsStateWithLifecycle()`, exposes `onEvent(TasksUiEvent)`, holds zero `Context`/`Activity`, accesses DB/DataStore only via `TaskRepository`. |
| **Manual DI (`AppContainer`)** | PASS | PASS | `LocalDateResolver`, `TaskRewardPolicy`, `TaskSorter`, `TaskValidator`, and `RoomTaskRepository` wired lazily in `AppContainer.kt`. |
| **KMP / iOS-Ready Guardrails** | PASS | PASS | Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` in `domain/` or `TasksViewModel`; calendar math uses `kotlinx-datetime` (`0.6.2`). |
| **UI Consistency & Pixel Art** | PASS | PASS | Consumes `PurrmodoroTheme` tokens (Light & Dark), shared `core/ui/components/`, `core/ui/TagColorUtils.kt` for `#RRGGBB` parsing/contrast, `48.dp` touch targets, Vietnamese-safe `Plus Jakarta Sans` wrapping. |
| **No Magic Economy Numbers** | PASS | PASS | References `EconomyConfig.TASK_COMPLETION_BONUS_COINS`, `TASK_BONUS_MIN_FOCUS_MINUTES`, and `TASK_DAILY_BONUS_CAP`. |
| **Mandatory Unit Tests** | PASS | PASS | `TaskRewardPolicyTest` (plus `TaskSorterTest`, `TaskValidatorTest`) included in `app/src/test/java/com/purrmodoro/app/`. |
| **Shared Contract Coordination** | PASS | PASS | Shared edits to `gradle/libs.versions.toml`, `app/build.gradle.kts`, `UserPrefsDataStore.kt`, `core/ui/TagColorUtils.kt`, `AppContainer.kt`, and `NavGraph.kt` explicitly flagged for cross-review in PR. |

---

## Project Structure

### Documentation (this feature)

```text
specs/004-task-management/
├── spec.md                                 # Approved & clarified specification (Q1–Q4 resolved)
├── plan.md                                 # This implementation plan (/speckit-plan output)
├── research.md                             # Phase 0 architectural & UX decisions
├── data-model.md                           # Phase 1 domain models, DataStore quota & state transitions
├── quickstart.md                           # Phase 1 automated test & manual QA validation guide
├── checklists/
│   └── requirements.md                     # Spec quality checklist (16/16 passing)
├── contracts/
│   └── task-management-contracts.md        # Kotlin interfaces for Domain, TaskRepository, ViewModel & Nav
└── tasks.md                                # Phase 2 output (/speckit-tasks — not created by /speckit-plan)
```

### Source Code (repository root)

```text
gradle/libs.versions.toml                   # Add kotlinx-datetime 0.6.2 (shared)
app/
├── build.gradle.kts                        # Add implementation(libs.kotlinx.datetime) (shared)
├── src/main/java/com/purrmodoro/app/
│   ├── core/
│   │   ├── di/AppContainer.kt              # Wire TaskRepository, TaskRewardPolicy, TaskSorter, TaskValidator, LocalDateResolver (shared)
│   │   ├── navigation/NavGraph.kt          # Wire TasksScreen, onFocusTask & onOpenActiveFocus callbacks (shared)
│   │   └── ui/TagColorUtils.kt             # Hex parsing & Light/Dark WCAG contrast helpers for Tag chips (shared)
│   ├── data/
│   │   ├── local/datastore/UserPrefsDataStore.kt # Add monotonic task_bonus_quota_date & task_bonus_quota_count keys (shared)
│   │   └── repository/RoomTaskRepository.kt # Atomic Task/Tag CRUD, anti-farm +20 coin tx, active timer lock observation
│   ├── domain/
│   │   ├── model/TaskModels.kt             # TaskItem, Tag, TaskPriority, TaskStatus, TaskFilter, TagColorPalette, etc.
│   │   ├── repository/TaskRepository.kt    # Shared repository contract (consumed by feature/tasks & 002 feature/pomodoro)
│   │   └── tasks/
│   │       ├── LocalDateResolver.kt        # Pure-Kotlin kotlinx-datetime local date & end-of-day resolver
│   │       ├── TaskRewardPolicy.kt         # 5-rule +20 Fish Coin completion evaluation
│   │       ├── TaskSorter.kt               # Status × Tag intersection & deterministic sorting
│   │       └── TaskValidator.kt            # Title, future-deadline & unique tag/hex validation
│   └── feature/tasks/
│       ├── ui/
│       │   ├── TasksScreen.kt              # Daily banner, status/tag filter rows, LazyColumn, FAB, empty state, snackbar
│       │   ├── TaskCard.kt                 # Checkbox, title, Tag chip, Priority, OVERDUE/Deadline, bonus progress, Focus CTA
│       │   └── AddEditTaskModal.kt         # Task form, Date+Time deadline picker, inline Tag picker & Tag CRUD manager
│       └── viewmodel/
│           ├── TasksUiState.kt             # TasksUiState, TaskCardUiModel, drafts & snackbar types
│           ├── TasksUiEvent.kt             # Sealed UI events
│           └── TasksViewModel.kt           # UDF ViewModel (StateFlow<TasksUiState>, 30s clock tick, zero Context)
└── src/test/java/com/purrmodoro/app/
    ├── TaskRewardPolicyTest.kt             # Mandatory unit tests for 5 anti-farm rules, 1ms boundary, reopen, midnight
    ├── TaskSorterTest.kt                   # Unit tests for deterministic ordering & status × tag intersection
    └── TaskValidatorTest.kt                # Unit tests for Vietnamese titles, deadline validation & tag hex/uniqueness
```

**Structure Decision**: Follow the single-module package-by-feature Android layout mandated by `.specify/memory/constitution.md` and `AGENTS.md`. Pure-Kotlin task domain rules (`domain/tasks/`, `domain/model/TaskModels.kt`) and `domain/repository/TaskRepository.kt` are isolated cleanly from Android APIs, while `feature/tasks/` implements all Task & Tag UI screens.

---

## Complexity Tracking

No Constitution violations. All gates pass without exceptions.
