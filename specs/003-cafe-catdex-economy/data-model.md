# Data Model & State Transitions (`003-cafe-catdex-economy`)

**Feature**: [`spec.md`](./spec.md) | **Plan**: [`plan.md`](./plan.md) | **Date**: 2026-12-16

All persistence entities already live in `data/local/entity/` (`PurrmodoroDatabase.kt`, `version = 1`). This document maps those Room tables to pure-Kotlin domain models (`domain/model/`) and defines validation invariants and state transitions.

---

## 1. Room Entities Touched (Existing Schema — No DDL Changes)

| Room Table | Entity Class | Role in `003` | Seed / Constraint Sync |
| :--- | :--- | :--- | :--- |
| `CatCatalog` | `CatCatalogEntity` | Read-only catalog of 3 MVP species (`1` Mochi `BASIC`, `2` Matcha `EPIC`, `3` Yuzu `LEGENDARY`) | Seeded as-is (`1..3`) |
| `OwnedCat` | `OwnedCatEntity` | Unlocked species ownership, HP (`0..100`), status (`HEALTHY \| SICK`), `unlocked_time` | `UNIQUE(cat_id)`; starter `Mochi` (`100 HP`, `HEALTHY`) |
| `CafeSlot` | `CafeSlotEntity` | 3 fixed Cafe display slots (`1..3`), optional `owned_cat_id`, `status` (`EMPTY \| IDLE \| SLEEP \| SICK`) | `UNIQUE(owned_cat_id)`; Slot 1 seeded `Mochi` `IDLE`, Slots 2–3 `EMPTY`; DB triggers block removing/placing `SICK` cats |
| `Wallet` | `WalletEntity` | Singleton currency row (`wallet_id = 1`, `fish_coin_balance >= 0`) | **Seed sync**: `50` → **`150`** Fish Coins |
| `StoreItem` | `StoreItemEntity` | Fixed 3 items (`CAT_FOOD`, `NORMAL_BAIT`, `PREMIUM_BAIT`) | **Seed sync**: `CAT_FOOD = 30`, `NORMAL_BAIT = 75`, `PREMIUM_BAIT = 150` |
| `InventoryItem` | `InventoryItemEntity` | 1:1 owned stock per `StoreItem` (`owned_quantity >= 0`) | Seeded at `0` each |
| `FocusSession` | `FocusSessionEntity` | Read/write boundary shared with `002`/`005` (`fish_coins_earned`, `item_id` bait-only trigger, `cat_id`) | Bait trigger enforces `NORMAL_BAIT \| PREMIUM_BAIT` only |

---

## 2. Pure-Kotlin Domain Models (`domain/model/`)

> **KMP/iOS-Ready Rule**: Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports.

### 2.1 Enums & Value Types

- **`CatHealthStatus`**: `HEALTHY`, `SICK`
- **`CafeSlotStatus`**: `EMPTY`, `IDLE`, `SLEEP`, `SICK`
- **`StoreItemType`**: `CAT_FOOD`, `NORMAL_BAIT`, `PREMIUM_BAIT`
- **`BaitTier`**: `NONE`, `NORMAL_BAIT`, `PREMIUM_BAIT`
  - Helper mapping: `StoreItemType.NORMAL_BAIT -> BaitTier.NORMAL_BAIT`, `StoreItemType.PREMIUM_BAIT -> BaitTier.PREMIUM_BAIT`, `null -> BaitTier.NONE` (`CAT_FOOD` is never convertible to `BaitTier`).
- **`GachaOutcomeType`**: `NEW`, `DUPLICATE`, `NONE`
- **`SessionMode`**: `FOCUS`, `BREAK`
- **`SessionOutcomeStatus`**: `COMPLETED`, `GIVEN_UP`, `SKIPPED`, `CANCEL` *(where `CANCEL` is <=15s Grace Period and is never written to `FocusSession`)*

### 2.2 Core Domain Data Classes

| Model | Fields | Validation / Invariants |
| :--- | :--- | :--- |
| **`OwnedCat`** | `ownedCatId: Long`, `catId: Int`, `species: CatSpecies`, `healthStatus: CatHealthStatus`, `healthPoint: Int`, `unlockedTimeEpochMs: Long` | `healthPoint in 0..100`; `healthStatus == SICK <-> healthPoint == 0`; `healthStatus == HEALTHY <-> healthPoint in 1..100` |
| **`CafeSlot`** | `slotNumber: Int`, `ownedCat: OwnedCat?`, `status: CafeSlotStatus`, `anchorX: Float`, `anchorY: Float` | `slotNumber in 1..3`; `status == EMPTY <-> ownedCat == null`; `status == SICK <-> ownedCat?.healthStatus == SICK`; `anchorX/Y in 0f..1f` |
| **`StoreItemWithInventory`** | `storeItemId: Int`, `inventoryItemId: Long`, `name: String`, `type: StoreItemType`, `price: Int`, `description: String`, `ownedQuantity: Int` | `price > 0`; `ownedQuantity >= 0` |
| **`GachaRollResult`** | `outcome: GachaOutcomeType`, `rolledSpecies: CatSpecies?`, `effectiveDropChance: Double`, `streakBonusApplied: Double` | `rolledSpecies == null <-> outcome == NONE`; `outcome == NEW` only when `catId` was not in `ownedCatIds` prior to roll |
| **`CompanionEligibility`** | `selectableHealthyCats: List<OwnedCat>`, `sickCats: List<OwnedCat>`, `isSoloRecoveryMode: Boolean`, `canCureImmediately: Boolean`, `allowedBaitTiers: Set<BaitTier>` | `isSoloRecoveryMode == selectableHealthyCats.isEmpty()`; when `isSoloRecoveryMode`: `allowedBaitTiers == setOf(BaitTier.NONE)` and `canCureImmediately == (catFoodQuantity >= 1 || walletBalance >= 30)` |
| **`FocusSettlementResult`** | `coinsEarned: Int`, `gachaResult: GachaRollResult`, `updatedCompanionCat: OwnedCat?`, `baitRefunded: Boolean` | `BREAK`, `CANCEL`, `GIVEN_UP` -> `coinsEarned == 0`, `gachaResult.outcome == NONE` |
| **`CafeSlotAnchor`** | `slotNumber: Int`, `anchorX: Float`, `anchorY: Float` | Static normalized image coordinates for Slots `1..3` on `BG_CAFE` (`cafe_bg.png`) |

---

## 3. State Transitions

### 3.1 `OwnedCat` Health Lifecycle

| Current State | Trigger / Action | Guard | Next State | Side Effects |
| :--- | :--- | :--- | :--- | :--- |
| `HEALTHY` (`hp > 20`) | Post-grace `GIVEN_UP` (`-20 HP`) | Companion is `HEALTHY` | `HEALTHY` (`hp - 20`) | None on `CafeSlot` |
| `HEALTHY` (`1..20 HP`) | Post-grace `GIVEN_UP` (`-20 HP`) | Companion is `HEALTHY` | `SICK` (`0 HP`) | If slotted, `CafeSlot.status -> SICK` (locked) |
| `SICK` (`0 HP`) or `HEALTHY` (`1..99 HP`) | Use `1` `Cat Food` | `catFoodQty >= 1` | `HEALTHY` (`100 HP`) | `catFoodQty -= 1`; if slotted, `CafeSlot.status -> IDLE` or `SLEEP` (`50% / 50%`) |
| `HEALTHY` (`100 HP`) | Use `Cat Food` | Rejected | `HEALTHY` (`100 HP`) | `0` inventory deducted |

### 3.2 `CafeSlot` (`1..3`) Lifecycle

| Current `CafeSlot.status` | Action | Guard | Next `CafeSlot.status` |
| :--- | :--- | :--- | :--- |
| `EMPTY` | Place `Available` cat | Target cat `HEALTHY` & not in another slot | `IDLE` (`50%`) or `SLEEP` (`50%`) |
| `EMPTY` | Place `SICK` cat | **Blocked** (`trg_cafe_slot_prevent_place_sick_cat`) | `EMPTY` (rejected) |
| `IDLE` / `SLEEP` | Enter Cafe Home (refresh poses) | Slot cat is `HEALTHY` | `IDLE` (`50%`) or `SLEEP` (`50%`) |
| `IDLE` / `SLEEP` | Tap cat in Cafe | Transient UI reaction only | Remains `IDLE` / `SLEEP` in DB (plays `LICK_PAW` / `YAWN` / `MEOW` for `~1.2s`) |
| `IDLE` / `SLEEP` | Remove cat (`Remove`) | Cat is `HEALTHY` | `EMPTY` (`owned_cat_id = NULL`) |
| `IDLE` / `SLEEP` | Move/Swap cat to Slot `Y` | Both source & target cats `HEALTHY` (or target `EMPTY`) | Atomic swap/move; destination gets `IDLE`/`SLEEP` (`50/50`) |
| `IDLE` / `SLEEP` | Slotted companion reaches `0 HP` | Post-grace `GIVEN_UP` | `SICK` (cat stays bound to slot) |
| `SICK` | Remove or Swap out cat | **Blocked** (`trg_cafe_slot_prevent_remove_sick_cat`) | `SICK` (rejected with `"Cure before swapping"`) |
| `SICK` | Tap cat in Cafe | None | Remains `SICK` (plays `FERAL` for `~1.2s` + opens Cure prompt) |
| `SICK` | Cure with `1` `Cat Food` | `catFoodQty >= 1` | `IDLE` (`50%`) or `SLEEP` (`50%`) (slot unlocked) |

### 3.3 `Solo Recovery Mode` Lifecycle

| Owned Cats State | `isSoloRecoveryMode` | Allowed Bait Tiers | Gacha Roll | Coin Rate (`COMPLETED` `FOCUS`) |
| :--- | :--- | :--- | :--- | :--- |
| `>= 1` cat `HEALTHY` | `false` | `NONE`, `NORMAL_BAIT` (if qty>0), `PREMIUM_BAIT` (if qty>0) | Enabled (base `20%/45%/70%` + 4-day Streak `+0..15%`) | `1` coin / completed min |
| All owned cats `SICK` (`0 HP`) | `true` | `NONE` only (Bait locked) | Disabled (`0%`, `outcome = NONE`) | `1` coin / completed min (`30m` -> `30` coins = `1` `Cat Food`) |
