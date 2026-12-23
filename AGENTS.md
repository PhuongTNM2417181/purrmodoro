# AGENTS.md — Purrmodoro AI Agent Guidelines

This file defines mandatory operating rules for all AI coding agents working in the **Purrmodoro** repository.

---

## 1. Sources of Truth (Read First)

Before planning or editing code, always read:
1. `.specify/memory/constitution.md` — non-negotiable architecture, conventions, and testing rules.
2. `specs/001-core-architecture/spec.md` & `specs/001-core-architecture/ui-guidelines.md` — shared DB schema, navigation routes, design tokens, and UI rules.
3. The active feature folder `specs/00X-<feature>/` (`spec.md`, `plan.md`, `tasks.md`).

**Rule**: Never invent business logic, economy formulas, or UI flows not defined in `specs/`. If a requirement is ambiguous, stop and clarify in `spec.md` first.

### 1.1 Repo Map (Where to Look)

#### Existing Files & Directories
- **Constitution & Agent Rules**: `.specify/memory/constitution.md`, `AGENTS.md`
- **Specs & UI Guidelines**: `specs/001-core-architecture/` (`spec.md`, `ui-guidelines.md`), `specs/002-pomodoro-timer/` (`spec.md`, `plan.md`, `tasks.md`, `research.md`, `data-model.md`, `quickstart.md`, `contracts/` — Focus/Break timer, FGS, Grace Period & Solo Recovery), `specs/003-cafe-catdex-economy/` (`spec.md`, `plan.md`, `tasks.md`, `research.md`, `data-model.md`, `quickstart.md`, `contracts/`, `checklists/` — Cafe, Catdex, Shop, Bag & Gacha economy), `specs/004-task-management/` (`spec.md`, `plan.md`, `tasks.md`, `research.md`, `data-model.md`, `quickstart.md`, `contracts/`, `checklists/` — Task & Tag CRUD, filters, `OVERDUE` & anti-farm coin bonus policy), `specs/005-statistics/` (`spec.md`, `plan.md`, `tasks.md`, `research.md`, `data-model.md`, `quickstart.md`, `contracts/`, `checklists/` — Local-date Streak, KPIs, 7d/30d Canvas chart & Recent Sessions), `specs/00X-<feature>/`
- **Build & Version Catalog**: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `settings.gradle.kts`
- **App Entry & Manifest**: `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/purrmodoro/app/MainActivity.kt`
- **Bundled Fonts**: `app/src/main/res/font/` (Silkscreen & Plus Jakarta Sans)
- **GitHub Templates**: `.github/pull_request_template.md`, `.github/ISSUE_TEMPLATE/`
- **Agent Skills**: `.agents/skills/`

#### Target Android Package Layout
*(Under `app/src/main/java/com/purrmodoro/app/` unless noted — marked `[planned]` until scaffolded; remove `[planned]` once created.)*
- **App & Manual DI**: `PurrmodoroApp.kt`, `core/di/AppContainer.kt`
- **Navigation**: `core/navigation/NavGraph.kt`
- **Theme & Shared UI**: `core/theme/{Color,Type,Theme}.kt`, `core/ui/components/`, `core/ui/{SpriteMapper,TagColorUtils}.kt`
- **Platform & Timer Service**: `core/platform/` (`ClockProvider.kt`, `BackgroundTimerDriver.kt`), `core/platform/android/` (`SystemClockProvider.kt`, `TimerForegroundService.kt`)
- **Domain & Config**: `domain/common/{StreakCalculator,TimerFormatter}.kt`, `domain/model/{CatCatalog,EconomyConfig,EconomyCafeModels,FocusSessionRecord,TaskModels}.kt`, `domain/economy/{CoinRewardCalculator,GachaEngine,CompanionEligibilityPolicy,DebugDemoSeeder,DebugGachaOverrideHolder}.kt`, `domain/tasks/{LocalDateResolver,TaskValidator,TaskSorter,TaskRewardPolicy}.kt`, `domain/repository/{EconomyRepository,CafeRepository,StatsRepository,TaskRepository}.kt`
- **Local Storage (Room/DataStore)**: `data/local/PurrmodoroDatabase.kt`, `data/local/{entity,dao,datastore}/`, `data/repository/{RoomEconomyRepository,RoomCafeRepository,RoomStatsRepository,RoomTaskRepository,RoomDebugDemoSeeder}.kt`
- **Features**: `feature/{cafe,tasks}/{ui,viewmodel}/`, `feature/pomodoro/{domain,data,ui,viewmodel}/`, `feature/stats/{domain,ui,viewmodel}/`
- **Pixel Sprites**: `app/src/main/res/drawable-nodpi/`
- **Unit Tests**: `app/src/test/java/com/purrmodoro/app/` (`ExampleUnitTest.kt`, `CatCatalogTest.kt`, `CoinRewardCalculatorTest.kt`, `GachaEngineTest.kt`, `CompanionEligibilityPolicyTest.kt`, `CafeViewModelTest.kt`, `TaskRewardPolicyTest.kt`, `TaskSorterTest.kt`, `TaskValidatorTest.kt`, `TasksViewModelTest.kt`, `TimerStateMachineTest.kt`, `FocusSessionViewModelTest.kt`, `StreakCalculatorTest.kt`, `StatsCalculatorTest.kt`, `StatsViewModelTest.kt`)

### 1.2 Repo Map Maintenance Rule (Mandatory)
Whenever you **add, rename, move, or delete** any feature spec (`specs/00X-<feature>/`), core/shared contract (`core/`, `data/`, `domain/`), top-level feature package (`feature/<name>/`), or agent skill (`.agents/skills/<name>/`):
1. Update **Section 1.1 Repo Map** in `AGENTS.md` **in the same commit/PR** (and remove `[planned]` tags as files/packages are created).
2. Keep entries strictly as **path + short role** — never paste file contents, schemas, or long docs into `AGENTS.md` to preserve the always-loaded context token budget.
3. For deep, infrequently needed workflows (e.g., sprite import steps, DB migration guides), put them in `.agents/skills/<skill-name>/SKILL.md` instead of `AGENTS.md`.

---

## 2. Automated Git Workflow (Branching & Commits)

### 2.1 Pre-Flight Branch Check (Mandatory Before Any Edit)
1. Check the current branch (`git branch --show-current`) and working tree (`git status`).
2. **Never edit or commit directly on `main`.**
3. If you are on `main`:
   - If the working tree is clean, run `git pull origin main`.
   - Automatically create and switch to a new branch following the naming convention below:
     - `spec/00X-<short-desc>` — creating/updating specs, plans, or tasks
     - `feat/<issue>-<short-desc>` — implementing a feature or user story
     - `fix/<issue>-<short-desc>` — fixing a bug
     - `chore/<issue>-<short-desc>` (or `chore/<short-desc>` if no issue) — repo setup, tooling, docs, shared contracts
   - If creating a `feat/` or `fix/` branch and the GitHub `#issue` number is not yet known, **ask the user** for the issue number before creating the branch.
4. If you are already on a non-`main` working branch (e.g. `chore/02-speckit-constitution-agents`), continue working on that branch unless the user requests a new branch.

> **Note on `speckit` naming**: `specs/00X-<feature>/` is the **directory** convention for feature specifications. If a `speckit` helper script defaults to creating a git branch named `00X-<feature>`, prefer keeping git branches aligned with `spec/00X-<feature>` or `feat/<issue>-<short-desc>`.

### 2.2 Automated Local Commits
After completing a coherent task (or logical group of tasks from `tasks.md`):
1. **Verify before committing**:
   - For Android code changes: run `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` (or `.\gradlew.bat` on Windows) and ensure both pass.
   - For docs/spec-only changes: review `git diff` to ensure formatting and links are clean.
2. **Stage intentionally**: run `git add <specific-files>` — never blindly stage unrelated files, local IDE configs (`.idea/`, `local.properties`), or secrets.
3. **Commit automatically** using **Conventional Commits**:
   ```text
   <type>(<scope>): <short imperative summary> (#<issue>)
   ```
   *(Omit `(#<issue>)` only for `chore`/`docs` commits that have no associated GitHub issue.)*
   - **Types**: `feat`, `fix`, `spec`, `refactor`, `test`, `chore`, `docs`
   - **Scopes**: `timer`, `cafe`, `catdex`, `tasks`, `stats`, `db`, `core`, `speckit`, `docs`
   - **Examples**:
     - `chore(speckit): add AGENTS.md and project constitution (#2)`
     - `spec(tasks): define focus-linked coin reward policy (#8)`
     - `feat(timer): persist endEpochMs in DataStore (#14)`
     - `test(cafe): add unit tests for gacha tier probabilities (#19)`

### 2.3 Safety Boundaries (Require Explicit User Approval)
- **Allowed automatically (local only)**: `git status`, `git diff`, `git pull origin main` (on clean `main`), `git checkout -b`, `git add`, `git commit`.
- **Must ask user first**: `git push`, opening/merging Pull Requests, rebasing/resolving merge conflicts, `git reset --hard`, `git checkout -- .`, or any force operation (`--force`).

---

## 3. GitHub Templates (PRs & Issues)

Always follow the existing templates in `.github/` instead of inventing ad-hoc formats:
- **Pull Requests**: Follow `.github/pull_request_template.md` when drafting PR descriptions or summaries (`Links` with `Closes #<issue>` & `specs/00X-<feature>/spec.md`, `Summary of Changes`, and `Pre-Review Checklist`).
- **GitHub Issues**: Follow the matching template in `.github/ISSUE_TEMPLATE/` when drafting or creating issues:
  - `.github/ISSUE_TEMPLATE/user_story.md` — new user stories / feature tasks synced from `tasks.md`
  - `.github/ISSUE_TEMPLATE/bug_report.md` — bug reports
  - `.github/ISSUE_TEMPLATE/spec_change.md` — proposals to change an existing `spec.md`

---

## 4. Spec-Driven Development (`speckit`) & Ownership

Follow the 6-step flow for every feature:
`/speckit.constitution` → `/speckit.specify` → `/speckit.clarify` → `/speckit.plan` → `/speckit.tasks` → `/speckit.implement`

### Feature Ownership (Avoid Merge Conflicts)
- **Shared (coordinate & merge small PR first)**: `specs/001-core-architecture/`, `core/`, `data/local/`, `domain/repository/`
- **Dev A**: `specs/002-pomodoro-timer/`, `specs/005-statistics/`, `feature/pomodoro/`, `feature/stats/`
- **Dev B**: `specs/003-cafe-catdex-economy/`, `specs/004-task-management/`, `feature/cafe/`, `feature/tasks/`

If a task requires editing a shared contract (`PurrmodoroDatabase`, DAOs, `NavGraph`, `Theme`, `EconomyConfig`, `CatCatalog`) or files owned by the other developer, explicitly flag it to the user before making changes.

---

## 5. Technical Guardrails (Quick Reference)

Full rules live in `.specify/memory/constitution.md`. Always enforce:
- **Offline-first**: Room (`PurrmodoroDatabase` / `purrmodoro.db`) + Preferences DataStore. No backend/network calls in MVP.
- **Architecture & SDK**: `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`. Single-module MVVM + UDF (`StateFlow<UiState>`, `collectAsStateWithLifecycle()`), Manual DI via `AppContainer` (no Hilt/Dagger; KSP is used exclusively for Room compiler).
- **Background Timer**: `TimerForegroundService` (`specialUse` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`) under `core/platform/android/` behind `BackgroundTimerDriver`; compute remaining time from `endEpochMs` via `ClockProvider`, persist `endEpochMs`, `timerStatus`, `sessionMode`, and `pausedRemainingMs` in DataStore, never decrement a UI counter, and enforce at most one active/paused session at a time.
- **KMP / iOS-Ready**:
  - `domain/` and ViewModels MUST NOT import `android.*`, `java.time.*`, or `java.util.Date` (use epoch millis `Long` and `kotlinx-datetime`).
  - Isolate platform APIs in `core/platform/` (`core/platform/android/` for Android implementations; keep `ClockProvider` minimal with `nowEpochMs(): Long`).
  - Store runtime pixel sprites flat in `res/drawable-nodpi/` with metadata in `domain/model/CatCatalog.kt` (no `cats.json` / `AssetManager`); map `SpriteKey` → `R.drawable.*` only in `core/ui/SpriteMapper.kt`.
  - Draw charts with pure Compose `Canvas`.
- **UI & Assets**:
  - Always use `PurrmodoroTheme` tokens and `core/ui/components/`; never hardcode `Color(0x...)` or custom fonts inside `feature/`.
  - Render pixel art sprites with `FilterQuality.None`.
  - Keep all economy/gacha constants in `domain/model/EconomyConfig.kt`.
- **Unit Tests (Mandatory for pure logic)**: `GachaEngineTest`, `CoinRewardCalculatorTest`, `TaskRewardPolicyTest`, `StatsCalculatorTest`, `TimerStateMachineTest`.

---

## 6. Definition of Done (Before PR)

Before telling the user a branch is ready for PR:
- [ ] On a properly named non-`main` branch with clean Conventional Commits.
- [ ] `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` pass (for code changes).
- [ ] All Acceptance Criteria from the governing `spec.md` and Issue are met.
- [ ] `Repo Map` in `AGENTS.md` updated if any spec, core contract, or top-level package was added, renamed, or moved.
- [ ] No unintended edits outside the assigned feature scope.
- [ ] Provide a PR description following `.github/pull_request_template.md`.
