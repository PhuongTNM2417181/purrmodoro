<!--
Sync Impact Report (temporary — remove before committing)
- Version change: template (unversioned) → 1.0.0 (initial ratification)
- Modified principles:
  - [PRINCIPLE_1_NAME] → I. Simplicity First
  - [PRINCIPLE_2_NAME] → II. Offline-First
  - [PRINCIPLE_3_NAME] → III. Spec-Driven Development (NON-NEGOTIABLE)
  - [PRINCIPLE_4_NAME] → IV. Strict Scope
- Removed template slots:
  - [PRINCIPLE_5_NAME] (project defines 4 core principles)
- Added sections:
  - Tech Stack & Architecture
  - Coding Conventions
  - Minimum Testing Standard
  - Git & Traceability Rules
  - Governance
- Follow-up TODOs: None (all template placeholders resolved)
-->

# Purrmodoro Constitution

## Core Principles

### I. Simplicity First

Purrmodoro is a 4-week student project built by 2 developers. All code MUST prefer simple,
readable, idiomatic Kotlin over unnecessary abstraction or speculative frameworks.
Over-engineering is prohibited.

### II. Offline-First

All user data MUST persist locally in Room (`purrmodoro.db`) and Preferences DataStore.
Features MUST NOT introduce backend services or network calls in MVP.

### III. Spec-Driven Development (NON-NEGOTIABLE)

Every feature MUST be specified in `specs/` before implementation. Developers and AI agents
MUST NOT invent business rules, economy formulas, or UI flows that are absent from `specs/`.
Whenever a requirement is ambiguous, work MUST stop to clarify and update `spec.md` first.

### IV. Strict Scope

Implementation MUST remain limited to MVP items unless a developer is explicitly assigned a
Should-have issue. Nice-to-have ideas MUST be deferred to the backlog.

## Tech Stack & Architecture

- **Language & UI**: Kotlin, Jetpack Compose (Material 3), and Navigation Compose.
- **Target SDK**: `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`.
- **Architecture**: Single-module MVVM with Unidirectional Data Flow (UDF).
  - UI screens MUST observe a single `StateFlow<UiState>` per screen using
    `collectAsStateWithLifecycle()`.
  - ViewModels MUST expose `onEvent(UiEvent)` or explicit action methods and MUST NOT hold
    references to `Context` or `Activity`.
  - Repositories MUST be the only layer accessing Room DAOs (`PurrmodoroDatabase`) and DataStore.
- **Dependency Injection**: Manual DI MUST be wired via `AppContainer` in `PurrmodoroApp`.
  Hilt and Dagger DI MUST NOT be introduced; KSP is used exclusively for the Room compiler.
- **Concurrency & Date/Time**: Kotlin Coroutines and Flow MUST be used for async work, and
  `kotlinx-datetime` MUST be used for calendar and local-date calculations (such as Streak and
  daily cap resets). Code MUST NOT use `GlobalScope` and MUST NOT block `Dispatchers.Main`.
- **Background Timer**:
  - Active countdowns MUST run via Android `TimerForegroundService`
    (`foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` declared in
    `AndroidManifest.xml`) behind a platform-agnostic `BackgroundTimerDriver` interface in
    `core/platform/`.
  - Remaining time MUST be computed from `endEpochMs` via `ClockProvider`, never by decrementing
    a UI counter.
  - `endEpochMs`, `timerStatus`, `sessionMode`, and `pausedRemainingMs` MUST be persisted in
    DataStore to survive pause and process death.
  - At most one active or paused focus session MUST be allowed at a time.
- **iOS-Ready (KMP-Friendly) Guardrails**:
  - `domain/` and `ViewModel` classes MUST NOT import `android.*`, `java.time.*`, or
    `java.util.Date`. Dates and times MUST use epoch millis (`Long`) and `kotlinx-datetime`; Tag
    colors MUST use `Long` (ARGB) or `#RRGGBB` strings.
  - Platform-specific capabilities (`BackgroundTimerDriver`, `TimerForegroundService`,
    notifications, `ClockProvider`) MUST live under `core/platform/` (with Android
    implementations under `core/platform/android/`) so `core/` never imports `feature/` and
    Android implementations can be swapped for iOS equivalents later. `ClockProvider` MUST stay
    minimal (`nowEpochMs(): Long`).
  - Runtime pixel sprites MUST be stored flat in `res/drawable-nodpi/` with metadata defined in
    `domain/model/CatCatalog.kt` (no `cats.json` or `AssetManager` dependency). `domain/` and
    `data/` MUST NOT reference `R.drawable.*`; sprites MUST be referenced via a `SpriteKey` enum
    mapped exclusively in `core/ui/SpriteMapper.kt`.
  - Charts MUST be drawn using pure Compose `Canvas` (no Android View-based chart libraries).

## Coding Conventions

- **Package Layout**: Package-by-feature under `com.purrmodoro.app.feature.<name>` (`ui/`,
  `viewmodel/`), with shared layers under `core/`, `data/`, and `domain/`.
- **Naming**:
  - Composables: `PascalCase`, stateless where possible via state hoisting.
  - ViewModels: `<Feature>ViewModel`; UI State: `<Feature>UiState`.
  - Room Database: `PurrmodoroDatabase`; Entities: `<Name>Entity`; DAOs: `<Name>Dao`.
- **Pixel Art Rendering**: Pixel sprites drawn in Compose MUST use `FilterQuality.None` to
  preserve crisp edges.
- **UI Consistency**: All screens MUST use `PurrmodoroTheme` tokens and shared components in
  `core/ui/components/` in accordance with `specs/001-core-architecture/ui-guidelines.md`.
  Hardcoding `Color(0x...)` values or custom font styles inside `feature/` is prohibited.
- **No Magic Economy Numbers**: Economy constants (coin rates, starter coins, gacha
  probabilities, daily caps) MUST live in `domain/model/EconomyConfig.kt` and MUST NOT be
  scattered across features.

## Minimum Testing Standard

- **Mandatory Unit Tests** (JUnit4 + `kotlinx-coroutines-test`) MUST cover pure business logic:
  - Economy and gacha probability calculations (`GachaEngineTest`, `CoinRewardCalculatorTest`).
  - Task anti-farm reward eligibility (`TaskRewardPolicyTest`).
  - Streak and statistics aggregation (`StatsCalculatorTest`).
  - Timer state transitions (`TimerStateMachineTest`).
- **UI & Manual QA**: Automated UI tests are optional in MVP; completing a manual QA checklist on
  an emulator or physical device before PR merge is mandatory.

## Git & Traceability Rules

- Direct pushes to `main` are prohibited; all changes MUST go through a Pull Request with
  cross-review.
- **Branch Naming**: `feat/<issue>-<short-desc>`, `fix/<issue>-<short-desc>`,
  `spec/00X-<short-desc>`, or `chore/<issue>-<short-desc>` (`chore/<short-desc>` when no issue
  exists).
- **Commit Format**: Conventional Commits (`<type>(<scope>): <summary> (#<issue>)`, e.g.,
  `feat(timer): add foreground service (#12)`). Omitting `(#<issue>)` is permitted only for
  `chore` or `docs` commits without an associated issue.
- **PR Traceability**: Every PR MUST reference a GitHub Issue (`Closes #XX` or `Refs #XX`) and
  the governing `specs/00X-<feature>/spec.md`.

## Governance

- This constitution supersedes all other coding and workflow practices in the repository.
- **Amendments**: Any change to this constitution MUST be proposed via a Pull Request reviewed
  and approved by the other developer, with a clear rationale and version bump.
- **Versioning Policy**: Semantic versioning (`MAJOR.MINOR.PATCH`):
  - `MAJOR`: Backward-incompatible principle removals or redefinitions.
  - `MINOR`: New principle or section added, or materially expanded guidance.
  - `PATCH`: Clarifications, wording improvements, or typo fixes.
- **Compliance & Runtime Guidance**: Every PR review MUST verify compliance with this
  constitution, and any exception or added complexity MUST be explicitly justified in the PR.
  Refer to `AGENTS.md` for operational Git workflow and AI agent execution rules.

**Version**: 1.0.0 | **Ratified**: 2026-11-28 | **Last Amended**: 2026-11-28
