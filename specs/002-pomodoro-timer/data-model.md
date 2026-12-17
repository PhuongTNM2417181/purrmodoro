# Data Model: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Spec**: [`spec.md`](./spec.md)

---

## 1. Preferences DataStore (`UserPrefsDataStore.kt`)

Existing DataStore models in `app/src/main/java/com/purrmodoro/app/data/local/datastore/UserPrefsDataStore.kt` require **no schema changes**:

### `TimerPersistedState`
| Field | Type | Default | Semantics & Rules |
| :--- | :--- | :--- | :--- |
| `timerStatus` | `String` | `"IDLE"` | `"IDLE" \| "RUNNING" \| "PAUSED"` |
| `sessionMode` | `String` | `"FOCUS"` | `"FOCUS" \| "BREAK"` |
| `endEpochMs` | `Long?` | `null` | Target completion timestamp when `RUNNING`; `null` when `IDLE`/`PAUSED`. If `RUNNING` and `nowEpochMs >= endEpochMs` on reopen, UI enters `"Session Finished"` pending-claim state. |
| `pausedRemainingMs` | `Long` | `0L` | Remaining ms captured on `PAUSE`; `>= 0L`. |
| `plannedDurationSec` | `Int` | `25 * 60` | `FOCUS`: `1500..18000` (`25–300m`); `BREAK`: `300..3600` (`5–60m`). |
| `startedEpochMs` | `Long?` | `null` | Initial start timestamp of the active session. |
| `linkedTaskId` | `Long?` | `null` | Optional `Task.task_id`; preserved by the active-session task-switch guard. |
| `selectedCompanionCatId` | `Long?` | `null` | `OwnedCat.owned_cat_id` (`HEALTHY` cat in normal mode); `null` during `BREAK` or **Solo Recovery Focus Mode**. *(Note: `UserPrefsDataStore.clearTimerState()` preserves `selectedCompanionCatId` across normal sessions; Solo Recovery clears it explicitly via `saveTimerState(selectedCompanionCatId = null)`.)* |
| `consumedBaitItemId` | `Long?` | `null` | `InventoryItem.item_id` (`NORMAL_BAIT` / `PREMIUM_BAIT` only); `null` during `BREAK` or **Solo Recovery Focus Mode**. |

### `TimerPreferences`
| Field | Type | Default | Bounds |
| :--- | :--- | :--- | :--- |
| `defaultFocusMinutes` | `Int` | `25` | `25..300` |
| `defaultBreakMinutes` | `Int` | `5` | `5..60` |

---

## 2. Room Entities Read / Mutated (`PurrmodoroDatabase`)

| Entity | Role in `002-pomodoro-timer` | Constraints & Invariants |
| :--- | :--- | :--- |
| **`FocusSessionEntity`** (`FocusSession`) | Inserted on `COMPLETED` (`FOCUS` / `BREAK`), `GIVEN_UP` (`FOCUS`), or `SKIPPED` (`BREAK`). **Not** inserted on `<= 15s` `CANCEL`. | `task_id` → `Task` (`ON DELETE SET NULL`); `item_id` → `InventoryItem` (`ON DELETE SET NULL`, bait only); `cat_id` → `CatCatalog` (`ON DELETE RESTRICT`). `local_date` (`YYYY-MM-DD`) computed via `kotlinx-datetime`. `BREAK` or Solo Recovery `GIVEN_UP` has `fish_coins_earned = 0`, `cat_id = NULL`. |
| **`TaskEntity`** (`Task`) | Read for Active Task Banner; updated on `FOCUS` `COMPLETED` when `linkedTaskId != null`. | `total_focused_minutes += plannedDurationSec / 60`. |
| **`OwnedCatEntity`** (`OwnedCat`) | Read for Companion Picker (`HEALTHY` vs all `SICK` check); mutated on post-Grace `Give Up` (`-20 HP`) and New Cat Gacha drop (`HEALTHY`, `100 HP`, `UNIQUE(cat_id)`). | If `health_point` drops to `0`, `health_status` becomes `"SICK"`. In Solo Recovery (`selectedCompanionCatId == null`), `0` HP deducted. |
| **`CafeSlotEntity`** (`CafeSlot`) | Updated when a companion cat transitions to `"SICK"` (`0 HP`) on `Give Up`. | `SICK` cat is locked/removed per `001-core-architecture`. |
| **`InventoryItemEntity`** (`InventoryItem`) | `-1` bait on `FOCUS` start (normal mode with bait); `+1` bait refund on `<= 15s` `CANCEL`. | `owned_quantity >= 0`; `CAT_FOOD` never accepted as bait. |
| **`WalletEntity`** (`Wallet`) | Read for Solo Recovery cure shortcut (`>= CAT_FOOD_PRICE`); incremented on `FOCUS` `COMPLETED`. | Singleton `wallet_id = 1`; `fish_coin_balance >= 0`. |

---

## 3. Pure-Kotlin Domain Models (`feature/pomodoro/domain/`)

- **`TimerStatus`**: `IDLE`, `RUNNING`, `PAUSED`
- **`SessionMode`**: `FOCUS`, `BREAK`
- **`TimerSnapshot`**: Immutable state holding `status`, `mode`, `plannedDurationSec`, `endEpochMs`, `pausedRemainingMs`, `startedEpochMs`, `linkedTaskId`, `selectedCompanionCatId`, `consumedBaitItemId`, plus derived helpers `remainingMs(nowEpochMs)`, `activeElapsedMs(nowEpochMs)`, `isInGracePeriod(nowEpochMs)` (`activeElapsedMs <= 15_000L`), and `isExpiredPendingClaim(nowEpochMs)` (`status == RUNNING && nowEpochMs >= endEpochMs`).
- **`GachaOutcome`** (sealed interface): `NewCat(catId, name, rarity, spriteKey)`, `DuplicateCat(catId, name, rarity, spriteKey)`, `NoDrop`, `DisabledSoloRecovery`.

---

## 4. State Transitions

| From | Event / Condition | To | Side Effects |
| :--- | :--- | :--- | :--- |
| `IDLE` | `Start(FOCUS \| BREAK)` | `RUNNING` | Reject if not `IDLE`. Deduct `1` bait if `FOCUS` & normal mode & bait selected. Persist `TimerPersistedState`, start `TimerForegroundService`. |
| `RUNNING` | `Pause` | `PAUSED` | Capture `pausedRemainingMs = (endEpochMs - now).coerceAtLeast(0L)`, clear `endEpochMs`, persist & update notification. |
| `PAUSED` | `Resume` | `RUNNING` | Recompute `endEpochMs = now + pausedRemainingMs`, persist & update notification. |
| `RUNNING \| PAUSED` | `Cancel` (`FOCUS`, `activeElapsedMs <= 15_000L`) | `IDLE` | `0` HP penalty; refund `1` bait if consumed; **no** `FocusSession` row; clear DataStore; stop service. |
| `RUNNING \| PAUSED` | `GiveUp` (`FOCUS`, `activeElapsedMs > 15_000L`) | `IDLE` | If `selectedCompanionCatId != null`, `-20 HP` (clamp `0`, `SICK` if `0`); `0` HP if Solo Recovery; **no** bait refund; insert `FocusSession(GIVEN_UP)`; clear DataStore; stop service. |
| `RUNNING \| PAUSED` | `Skip` (`BREAK`) | `IDLE` | `0` HP, `0` coins, `0` cats; insert `FocusSession(SKIPPED)`; clear DataStore; stop service. |
| `RUNNING` | `now >= endEpochMs` (live `00:00`) OR `ClaimRewards` tap (reopen `"Session Finished"` banner) | `IDLE` | Insert `FocusSession(COMPLETED)`. For `FOCUS`: add `Task.total_focused_minutes` (if linked), award `CoinRewardCalculator` coins (`1/min` in Solo Recovery), run `GachaEngine` (`0%` in Solo Recovery), show `SessionCompleteModal`. Clear DataStore; stop service. |
