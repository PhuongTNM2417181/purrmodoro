# Domain, Repository & UI Contracts (`003-cafe-catdex-economy`)

**Feature**: [`spec.md`](./spec.md) | **Plan**: [`plan.md`](./plan.md) | **Date**: 2026-12-16

These contracts define the exact interfaces shared between `003-cafe-catdex-economy` (Dev B) and `002-pomodoro-timer` (Dev A), as well as the internal `feature/cafe/` UI state/event contract.

---

## 1. Centralized Constants (`domain/model/EconomyConfig.kt`)

```kotlin
package com.purrmodoro.app.domain.model

object EconomyConfig {
    // Wallet & Store Prices (synced with PurrmodoroDatabase seed)
    const val STARTER_FISH_COINS = 150
    const val PRICE_CAT_FOOD = 30
    const val PRICE_NORMAL_BAIT = 75
    const val PRICE_PREMIUM_BAIT = 150

    // Focus & Break Duration Bounds (minutes)
    const val MIN_FOCUS_MINUTES = 25
    const val MAX_FOCUS_MINUTES = 300
    const val MIN_BREAK_MINUTES = 5
    const val MAX_BREAK_MINUTES = 60

    // Reward, Penalty & Grace Period Constants
    const val FISH_COINS_PER_FOCUS_MINUTE = 1
    const val TASK_COMPLETION_BONUS_COINS = 20
    const val TASK_BONUS_MIN_FOCUS_MINUTES = 25
    const val TASK_DAILY_BONUS_CAP = 3
    const val FOCUS_GRACE_PERIOD_SECONDS = 15
    const val GIVE_UP_HP_PENALTY = 20
    const val MAX_CAT_HP = 100
    const val MIN_CAT_HP = 0

    // Gacha Base Drop Rates (Day 1 / Day 5 reset)
    const val GACHA_DROP_NONE = 0.20
    const val GACHA_DROP_NORMAL_BAIT = 0.45
    const val GACHA_DROP_PREMIUM_BAIT = 0.70

    // 4-Day Repeating Streak Bonus (+5% per step, resets on Day 5)
    const val STREAK_GACHA_CYCLE_DAYS = 4
    const val STREAK_GACHA_BONUS_PER_STEP = 0.05

    // Conditional Rarity Weights Given a Cat Drop (BASIC, EPIC, LEGENDARY; sum = 1.0)
    val RARITY_WEIGHTS_NONE = RarityWeights(basic = 0.70, epic = 0.20, legendary = 0.10)
    val RARITY_WEIGHTS_NORMAL_BAIT = RarityWeights(basic = 0.60, epic = 0.30, legendary = 0.10)
    val RARITY_WEIGHTS_PREMIUM_BAIT = RarityWeights(basic = 0.35, epic = 0.40, legendary = 0.25)

    // Debug-Only Demo Constant
    const val DEBUG_GRANT_COINS_AMOUNT = 500
}
```

---

## 2. Pure-Kotlin Domain Engines (`domain/economy/`)

### 2.1 `CoinRewardCalculator`

```kotlin
class CoinRewardCalculator {
    fun calculateFocusCoins(
        mode: SessionMode,
        outcome: SessionOutcomeStatus,
        actualDurationSeconds: Int
    ): Int
    // Returns (actualDurationSeconds / 60) * FISH_COINS_PER_FOCUS_MINUTE
    // ONLY when mode == FOCUS && outcome == COMPLETED; otherwise 0.
}
```

### 2.2 `GachaEngine`

```kotlin
data class ForcedGachaOverride(
    val rollCat: Boolean,
    val forcedCatId: Int? = null
)

class GachaEngine(
    private val random: Random = Random.Default
) {
    fun streakStep(streakDays: Int): Int
    // Returns if (streakDays <= 0) 0 else (streakDays - 1) % STREAK_GACHA_CYCLE_DAYS

    fun streakBonusChance(streakDays: Int): Double
    // Returns streakStep(streakDays) * STREAK_GACHA_BONUS_PER_STEP

    fun effectiveDropChance(baitTier: BaitTier, streakDays: Int): Double
    // Returns (baseDropChance(baitTier) + streakBonusChance(streakDays)).coerceAtMost(1.0)

    fun roll(
        baitTier: BaitTier,
        streakDays: Int,
        ownedCatIds: Set<Int>,
        isSoloRecoveryMode: Boolean,
        debugOverride: ForcedGachaOverride? = null
    ): GachaRollResult
    // If isSoloRecoveryMode == true -> immediately returns GachaRollResult(NONE, null, 0.0, 0.0).
    // If debugOverride != null -> uses override without mutating EconomyConfig.
    // Otherwise executes Stage 1 (drop vs NONE) + Stage 2 (rarity -> species) and classifies NEW vs DUPLICATE.
}
```

### 2.3 `CompanionEligibilityPolicy`

```kotlin
class CompanionEligibilityPolicy {
    fun evaluate(
        ownedCats: List<OwnedCat>,
        walletBalance: Int,
        catFoodQuantity: Int
    ): CompanionEligibility
    // Requires a HEALTHY cat when selectableHealthyCats.isNotEmpty().
    // Enters Solo Recovery Mode when all owned cats are SICK (0 HP), locking allowedBaitTiers to {NONE}
    // and exposing canCureImmediately = (catFoodQuantity >= 1 || walletBalance >= PRICE_CAT_FOOD).
}
```

---

## 3. Repository Interfaces (`domain/repository/`) — Shared with `002-pomodoro-timer`

### 3.1 `EconomyRepository`

```kotlin
sealed interface EconomyMutationResult {
    data object Success : EconomyMutationResult
    data class Rejected(val reason: String) : EconomyMutationResult
}

interface EconomyRepository {
    fun observeWalletBalance(): Flow<Int>
    fun observeStoreInventory(): Flow<List<StoreItemWithInventory>>

    suspend fun getWalletBalance(): Int
    suspend fun buyItem(storeItemId: Int): EconomyMutationResult
    suspend fun reserveBait(inventoryItemId: Long): EconomyMutationResult
    suspend fun refundBait(inventoryItemId: Long): EconomyMutationResult
    suspend fun creditFocusCoins(amount: Int): EconomyMutationResult
    suspend fun debugGrantCoins(amount: Int)
}
```

### 3.2 `CafeRepository`

```kotlin
sealed interface CafeMutationResult {
    data object Success : CafeMutationResult
    data class Rejected(val reason: String) : CafeMutationResult
}

interface CafeRepository {
    fun observeCafeSlots(): Flow<List<CafeSlot>>
    fun observeOwnedCats(): Flow<List<OwnedCat>>

    suspend fun getOwnedCats(): List<OwnedCat>
    suspend fun randomizeHealthySlotPoses()
    suspend fun placeOrSwapCat(slotNumber: Int, ownedCatId: Long): CafeMutationResult
    suspend fun removeCatFromSlot(slotNumber: Int): CafeMutationResult
    suspend fun cureOrHealCat(ownedCatId: Long): CafeMutationResult
    suspend fun applyGiveUpPenalty(ownedCatId: Long): OwnedCat?
    suspend fun unlockCatIfAbsent(catId: Int, unlockedTimeEpochMs: Long): Boolean
}
```

### 3.3 `DebugGachaOverrideHolder` (In-Memory, Wired in `AppContainer` for Debug Builds Only)

```kotlin
class DebugGachaOverrideHolder {
    fun setOverride(override: ForcedGachaOverride?)
    fun consumeOverride(): ForcedGachaOverride?
    fun peekOverride(): ForcedGachaOverride?
}
```

> **Integration Note for `002-pomodoro-timer` (Issues `#12`, `#13`, `#18`)**:
> - At `FOCUS` start: `FocusSessionViewModel` calls `CompanionEligibilityPolicy.evaluate(...)`; if a bait chip is selected (`NORMAL_BAIT` / `PREMIUM_BAIT`), calls `EconomyRepository.reserveBait(...)`.
> - On `<= 15s` `CANCEL`: calls `EconomyRepository.refundBait(...)` if bait was reserved; `0` HP penalty; `0` coins.
> - On `> 15s` `GIVEN_UP`: if a companion cat was attached, calls `CafeRepository.applyGiveUpPenalty(companionOwnedCatId)` (`-20 HP`, locks slot if `0 HP`).
> - On `COMPLETED` `FOCUS`: computes inclusive `streakDays` including this completed session, calls `CoinRewardCalculator.calculateFocusCoins(...)` and `GachaEngine.roll(...)` (consuming `DebugGachaOverrideHolder` if `BuildConfig.DEBUG`), atomically credits coins (`EconomyRepository.creditFocusCoins`), unlocks new cat (`CafeRepository.unlockCatIfAbsent`), and passes `FocusSettlementResult` to `002`'s `SessionCompleteModal`.

---

## 4. Cafe UI State & Events (`feature/cafe/viewmodel/`)

```kotlin
enum class CafeDrawerTab { CATDEX, SHOP, BAG }

data class PetReactionState(
    val pose: CatPose,
    val overlayKey: SpriteKey,
    val triggeredAtToken: Long
)

data class CafeUiState(
    val walletBalance: Int = EconomyConfig.STARTER_FISH_COINS,
    val streakDays: Int = 0,
    val cafeSlots: List<CafeSlot> = emptyList(),
    val ownedCats: List<OwnedCat> = emptyList(),
    val storeInventory: List<StoreItemWithInventory> = emptyList(),
    val sickCatCount: Int = 0,
    val healthyCatCount: Int = 0,
    val isDrawerOpen: Boolean = false,
    val activeDrawerTab: CafeDrawerTab = CafeDrawerTab.CATDEX,
    val pendingTargetSlotNumber: Int? = null,
    val isHealthModalOpen: Boolean = false,
    val promptCureForCatId: Long? = null,
    val activePetReactions: Map<Int, PetReactionState> = emptyMap(),
    val feedbackMessage: String? = null,
    val forcedGachaLabel: String = "Auto"
)

sealed interface CafeUiEvent {
    data object OnEnterCafe : CafeUiEvent
    data class OnTapCatInSlot(val slotNumber: Int) : CafeUiEvent
    data class OnTapEmptySlot(val slotNumber: Int) : CafeUiEvent
    data object OnOpenMenuDrawer : CafeUiEvent
    data object OnOpenShopDrawer : CafeUiEvent
    data object OnDismissDrawer : CafeUiEvent
    data class OnSelectDrawerTab(val tab: CafeDrawerTab) : CafeUiEvent
    data object OnOpenHealthModal : CafeUiEvent
    data object OnDismissHealthModal : CafeUiEvent
    data class OnPlaceOrSwapCat(val ownedCatId: Long, val targetSlotNumber: Int) : CafeUiEvent
    data class OnRemoveCatFromSlot(val slotNumber: Int) : CafeUiEvent
    data class OnCureOrHealCat(val ownedCatId: Long) : CafeUiEvent
    data class OnBuyStoreItem(val storeItemId: Int) : CafeUiEvent
    data object OnUseCatFoodFromBag : CafeUiEvent
    data object OnDismissCurePrompt : CafeUiEvent
    data object OnConsumeFeedbackMessage : CafeUiEvent
    data object OnDebugGrantCoins : CafeUiEvent
    data class OnDebugSetForcedGacha(val override: ForcedGachaOverride?, val label: String) : CafeUiEvent
}
```
