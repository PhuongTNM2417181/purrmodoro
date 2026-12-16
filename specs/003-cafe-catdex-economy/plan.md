# Implementation Plan: Cat Cafe, Catdex & Gacha Economy (`003-cafe-catdex-economy`)

**Branch**: `spec/003-cafe-catdex-economy` *(drafted on `spec/003-004-cafe-tasks`)* | **Date**: 2026-12-16 | **Spec**: [`spec.md`](./spec.md)

**Input**: Feature specification from `/specs/003-cafe-catdex-economy/spec.md`

**Note**: This plan was generated via `/speckit-plan` against `.specify/memory/constitution.md`, `specs/001-core-architecture/spec.md`, `specs/001-core-architecture/ui-guidelines.md`, and GitHub Issue `#4` (covering implementation Issues `#8`, `#10`, `#11`, and debug economy controls in `#18`).

---

## Summary

`003-cafe-catdex-economy` delivers two cohesive layers while preserving a strict boundary from `002-pomodoro-timer`:

1. **Shared Pure-Kotlin Economy, Gacha, Health & Recovery Core (`domain/` + `data/repository/`)**:
   - Centralizes all MVP economy constants in `EconomyConfig.kt` (`150` starter Fish Coins, `Cat Food = 30`, `Normal Bait = 75`, `Premium Bait = 150`, `1` coin/min Focus rate, `15s` Grace Period, `-20 HP` penalty, `20%/45%/70%` Gacha base drop rates, 4-day repeating Streak `+5%`/step bonus).
   - Implements pure-Kotlin, JVM-unit-tested `CoinRewardCalculator`, `GachaEngine` (with injectable `Random` and debug override support), and `CompanionEligibilityPolicy` (enforcing `HEALTHY` companion selection or Solo Recovery Mode when all owned cats are `SICK` at `0 HP`).
   - Implements atomic Room-transactional `RoomEconomyRepository` and `RoomCafeRepository` wired via `AppContainer.kt`, plus syncing initial seed prices/balance (`150` starter coins, `30`/`75`/`150` items) in `PurrmodoroDatabase.kt`.
2. **Cafe Feature UI (`feature/cafe/`)**:
   - Full-bleed horizontally pannable `CafeScreen` (`cafe_bg.png` with `FilterQuality.None`), 3 normalized image-relative `CafeSlot`s (`50% IDLE / 50% SLEEP` for healthy cats, no `"Tap to pet!"` prompt, organic tap reactions, `SICK` slot-lock rendering), fixed floating HUD (`Streak`, `CoinBadge`, `HP` pill, `MENU` with sick badge dot, `FOCUS NOW` CTA), `UnifiedCafeDrawer` (`Catdex` / `Shop` / `Bag`), `CatHealthModal`, and `BuildConfig.DEBUG`-only demo controls (`+500 Fish Coins`, `Force Next Gacha Roll`).
   - **Out of Scope**: All Focus-flow UI (`FocusSessionScreen`, `SessionCompleteModal` coin/Gacha reveal UI) belongs exclusively to `002-pomodoro-timer`.

---

## Technical Context

**Language/Version**: Kotlin `2.2.10` (`JavaVersion.VERSION_11`)  
**Primary Dependencies**: Jetpack Compose BOM `2026.02.01` (Material 3), Navigation Compose `2.10.2`, AndroidX Lifecycle Runtime/ViewModel Compose `2.11.1`, Room `2.8.5` (KSP `2.3.6`), Preferences DataStore `1.3.0`, Kotlin Coroutines  
**Storage**: Offline-first Room SQLite (`PurrmodoroDatabase` / `purrmodoro.db`, `version = 1`, `PRAGMA foreign_keys = ON`) with `database.withTransaction` for multi-table economy/slot mutations; in-memory `DebugGachaOverrideHolder` for debug builds  
**Testing**: JUnit `4.13.2` + `kotlinx-coroutines-test` `1.11.0` (`GachaEngineTest`, `CoinRewardCalculatorTest`, plus `CompanionEligibilityPolicyTest` if desired); manual emulator/device QA checklist  
**Target Platform**: Android (`minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`) with KMP/iOS-ready `domain/` and `ViewModel` boundaries  
**Project Type**: Single-module Android mobile app (`com.purrmodoro.app`)  
**Performance Goals**: `60 fps` horizontal Cafe panning and 2-fps/4-fps pixel sprite playback with `0` UI-thread DB blocking; `< 1` tap from Cafe Home to core drawers/modals  
**Constraints**: 100% offline, `0` hardcoded `Color(0x...)` or custom fonts in `feature/cafe/`, `FilterQuality.None` on all pixel sprites, `48.dp` minimum touch targets, `BuildConfig.DEBUG`-gated demo controls (`buildFeatures { buildConfig = true }`), zero `android.*`/`java.time.*`/`java.util.Date`/`R.drawable.*` in `domain/` or `ViewModel`s  
**Scale/Scope**: 3 MVP cat species (`Mochi`, `Matcha`, `Yuzu`), 3 fixed `CafeSlot`s, 3 fixed `StoreItem`s, 1 Cafe Home screen + 2 modal sheets (`UnifiedCafeDrawer`, `CatHealthModal`)

---

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Guardrail | Pre-Research | Post-Design | Notes |
| :--- | :--- | :--- | :--- |
| **I. Simplicity First** | PASS | PASS | Reuses existing 9 Room entities/DAOs, `CatCatalog`, `CatSprite`, `CatHpBar`, `CoinBadge`, `PurrButton`, `PurrCard`, `RarityBadge`; no speculative DI or chart frameworks. |
| **II. Offline-First** | PASS | PASS | 100% local Room + in-memory UI state; zero network calls. |
| **III. Spec-Driven Development** | PASS | PASS | Every formula, Gacha probability, 4-day Streak bonus, `SICK` slot-lock rule, and Solo Recovery rule traces directly to `specs/003-cafe-catdex-economy/spec.md`. |
| **IV. Strict Scope** | PASS | PASS | Focus UI and `SessionCompleteModal` cleanly excluded (`002-pomodoro-timer`); post-MVP toys/multi-room deferred. |
| **Single-Module MVVM + UDF** | PASS | PASS | `CafeViewModel` exposes single `StateFlow<CafeUiState>` collected via `collectAsStateWithLifecycle()`, exposes `onEvent(CafeUiEvent)`, holds no `Context`/`Activity`, accesses DB only via repositories. |
| **Manual DI (`AppContainer`)** | PASS | PASS | `EconomyRepository`, `CafeRepository`, `CoinRewardCalculator`, `GachaEngine`, `CompanionEligibilityPolicy`, and `DebugGachaOverrideHolder` wired lazily in `AppContainer.kt`. |
| **KMP / iOS-Ready Guardrails** | PASS | PASS | Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` in `domain/` or `CafeViewModel`; sprites mapped exclusively via `SpriteKey` in `core/ui/SpriteMapper.kt`. |
| **UI Consistency & Pixel Art** | PASS | PASS | Uses `PurrmodoroTheme` tokens (Light & Dark), `FilterQuality.None`, `statusBarsPadding()` + `displayCutoutPadding()` on top Cafe HUD, `navigationBarsPadding()` on bottom sheets/CTAs. |
| **No Magic Economy Numbers** | PASS | PASS | All constants centralized in `domain/model/EconomyConfig.kt`. |
| **Mandatory Unit Tests** | PASS | PASS | `GachaEngineTest` and `CoinRewardCalculatorTest` included in `app/src/test/java/com/purrmodoro/app/`. |
| **Shared Contract Coordination** | PASS | PASS | Syncing `PurrmodoroDatabase.kt` seed (`Wallet=150`, `Normal=75`, `Premium=150`), `AppContainer.kt`, `NavGraph.kt`, and `app/build.gradle.kts` (`buildConfig = true`) explicitly flagged for cross-review in PR. |

---

## Project Structure

### Documentation (this feature)

```text
specs/003-cafe-catdex-economy/
├── spec.md                                 # Approved feature specification (100% English, 16/16 checklist)
├── plan.md                                 # This implementation plan (/speckit-plan output)
├── research.md                             # Phase 0 architectural & UX decisions
├── data-model.md                           # Phase 1 domain models, invariants & state transitions
├── quickstart.md                           # Phase 1 automated test & manual QA validation guide
├── checklists/
│   └── requirements.md                     # Spec quality checklist (16/16 passing)
├── contracts/
│   └── economy-cafe-contracts.md           # Kotlin interfaces for Economy, Gacha, Eligibility & Cafe UI
└── tasks.md                                # Phase 2 output (/speckit-tasks — not created by /speckit-plan)
```

### Source Code (repository root)

```text
app/
├── build.gradle.kts                        # Enable buildFeatures.buildConfig = true for BuildConfig.DEBUG
├── src/main/java/com/purrmodoro/app/
│   ├── core/
│   │   ├── di/AppContainer.kt              # Wire EconomyRepository, CafeRepository, GachaEngine, Calculators
│   │   └── navigation/NavGraph.kt          # Wire CafeScreen, live CoinBadge balance, Shop/Stats shortcuts
│   ├── data/
│   │   ├── local/PurrmodoroDatabase.kt     # Sync seed constants: Wallet=150, NormalBait=75, PremiumBait=150
│   │   └── repository/
│   │       ├── RoomEconomyRepository.kt    # Transactional buy, reserveBait, refundBait, creditCoins, debugGrant
│   │       └── RoomCafeRepository.kt       # Transactional slots, 50/50 pose refresh, cure/heal, -20 HP, unlock
│   ├── domain/
│   │   ├── economy/
│   │   │   ├── CoinRewardCalculator.kt     # 1 Fish Coin / completed Focus min; 0 for CANCEL/GIVEN_UP/BREAK
│   │   │   ├── GachaEngine.kt              # 20%/45%/70% base + 4-day Streak (+5%/step) + debug override
│   │   │   ├── CompanionEligibilityPolicy.kt # Healthy companion vs Solo Recovery Mode rules
│   │   │   └── DebugGachaOverrideHolder.kt # In-memory debug-only forced roll holder
│   │   ├── model/
│   │   │   ├── EconomyConfig.kt            # Centralized MVP constants & Gacha weights
│   │   │   └── EconomyCafeModels.kt        # OwnedCat, CafeSlot, StoreItemWithInventory, GachaRollResult, etc.
│   │   └── repository/
│   │       ├── EconomyRepository.kt        # Shared economy repository interface
│   │       └── CafeRepository.kt           # Shared cafe & cat ownership repository interface
│   └── feature/cafe/
│       ├── ui/
│       │   ├── CafeScreen.kt               # Full-bleed horizontal panning room, 3 anchored slots, floating HUD
│       │   ├── UnifiedCafeDrawer.kt        # ~85% bottom sheet: Catdex, Shop (+ debug footer), Bag
│       │   └── CatHealthModal.kt           # 3 Cafe slots + unassigned sick cats with Cure/Heal actions
│       └── viewmodel/
│           ├── CafeUiState.kt              # CafeUiState, CafeDrawerTab, PetReactionState
│           ├── CafeUiEvent.kt              # Sealed UI events
│           └── CafeViewModel.kt            # UDF ViewModel (StateFlow<CafeUiState>, zero Context)
└── src/test/java/com/purrmodoro/app/
    ├── CoinRewardCalculatorTest.kt         # Mandatory unit tests for Focus/Break/Cancel/GiveUp payouts
    ├── GachaEngineTest.kt                  # Mandatory deterministic & 10,000-trial statistical tests + Streak
    └── CompanionEligibilityPolicyTest.kt   # Unit tests for healthy companion vs Solo Recovery soft-lock
```

**Structure Decision**: Keep the single-module package-by-feature Android structure mandated by `.specify/memory/constitution.md` and `AGENTS.md`. Domain engines (`domain/economy/`, `domain/model/`) and repository contracts (`domain/repository/`) live in pure Kotlin shared between `003-cafe-catdex-economy` and `002-pomodoro-timer`, while all `003` screens live cleanly under `feature/cafe/`.

---

## Complexity Tracking

No Constitution violations. All gates pass without exceptions.
