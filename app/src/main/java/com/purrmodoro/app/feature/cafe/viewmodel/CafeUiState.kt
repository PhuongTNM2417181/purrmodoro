package com.purrmodoro.app.feature.cafe.viewmodel

import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.SpriteKey
import com.purrmodoro.app.domain.model.StoreItemWithInventory

enum class CafeDrawerTab {
    CATDEX,
    SHOP,
    BAG
}

data class PetReactionState(
    val pose: CatPose,
    val overlayKey: SpriteKey,
    val triggeredAtToken: Long
)

data class CafeActiveTimerPill(
    val isRunning: Boolean,
    val isBreak: Boolean,
    val formattedRemaining: String,
    val isExpiredPendingClaim: Boolean = false
)

/**
 * Pure-Kotlin projection of persisted timer status so CafeViewModel remains decoupled from DataStore.
 */
data class CafeTimerSnapshot(
    val timerStatus: String = "IDLE",
    val sessionMode: String = "FOCUS",
    val endEpochMs: Long? = null,
    val pausedRemainingMs: Long = 0L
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
    val forcedGachaLabel: String = "Auto",
    val activeTimerPill: CafeActiveTimerPill? = null
)
