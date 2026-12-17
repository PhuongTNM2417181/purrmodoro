package com.purrmodoro.app.domain.model

enum class CatHealthStatus {
    HEALTHY,
    SICK
}

enum class CafeSlotStatus {
    EMPTY,
    IDLE,
    SLEEP,
    SICK
}

enum class StoreItemType {
    CAT_FOOD,
    NORMAL_BAIT,
    PREMIUM_BAIT;

    /**
     * Converts bait store item types to [BaitTier].
     * [CAT_FOOD] is never convertible to a [BaitTier] and returns null.
     */
    fun toBaitTierOrNull(): BaitTier? = when (this) {
        CAT_FOOD -> null
        NORMAL_BAIT -> BaitTier.NORMAL_BAIT
        PREMIUM_BAIT -> BaitTier.PREMIUM_BAIT
    }
}

enum class BaitTier {
    NONE,
    NORMAL_BAIT,
    PREMIUM_BAIT;

    companion object {
        /**
         * Maps an optional [StoreItemType] to [BaitTier].
         * Returns [NONE] for null, matching bait tier for bait types, and null for [StoreItemType.CAT_FOOD].
         */
        fun fromStoreItemTypeOrNull(type: StoreItemType?): BaitTier? = when (type) {
            null -> NONE
            StoreItemType.NORMAL_BAIT -> NORMAL_BAIT
            StoreItemType.PREMIUM_BAIT -> PREMIUM_BAIT
            StoreItemType.CAT_FOOD -> null
        }
    }
}

enum class GachaOutcomeType {
    NEW,
    DUPLICATE,
    NONE
}

enum class SessionMode {
    FOCUS,
    BREAK
}

/**
 * Outcome statuses for Focus and Break sessions.
 * [CANCEL] represents cancelling within the opening 15s Grace Period and is never persisted to FocusSession.
 */
enum class SessionOutcomeStatus {
    COMPLETED,
    GIVEN_UP,
    SKIPPED,
    CANCEL
}

data class OwnedCat(
    val ownedCatId: Long,
    val catId: Int,
    val species: CatSpecies,
    val healthStatus: CatHealthStatus,
    val healthPoint: Int,
    val unlockedTimeEpochMs: Long
) {
    init {
        require(catId == species.catId) {
            "OwnedCat.catId ($catId) must match species.catId (${species.catId})."
        }
        require(healthPoint in EconomyConfig.MIN_CAT_HP..EconomyConfig.MAX_CAT_HP) {
            "OwnedCat.healthPoint ($healthPoint) must be in ${EconomyConfig.MIN_CAT_HP}..${EconomyConfig.MAX_CAT_HP}."
        }
        require((healthStatus == CatHealthStatus.SICK) == (healthPoint == EconomyConfig.MIN_CAT_HP)) {
            "OwnedCat invariant violated: healthStatus=$healthStatus with healthPoint=$healthPoint."
        }
    }
}

data class CafeSlotAnchor(
    val slotNumber: Int,
    val anchorX: Float,
    val anchorY: Float
) {
    init {
        require(slotNumber in 1..3) {
            "CafeSlotAnchor.slotNumber ($slotNumber) must be in 1..3."
        }
        require(anchorX in 0f..1f && anchorY in 0f..1f) {
            "CafeSlotAnchor coordinates ($anchorX, $anchorY) must be normalized in 0f..1f."
        }
    }
}

data class CafeSlot(
    val slotNumber: Int,
    val ownedCat: OwnedCat?,
    val status: CafeSlotStatus,
    val anchorX: Float,
    val anchorY: Float
) {
    init {
        require(slotNumber in 1..3) {
            "CafeSlot.slotNumber ($slotNumber) must be in 1..3."
        }
        require((status == CafeSlotStatus.EMPTY) == (ownedCat == null)) {
            "CafeSlot invariant violated: status=$status with ownedCat=$ownedCat."
        }
        require((status == CafeSlotStatus.SICK) == (ownedCat?.healthStatus == CatHealthStatus.SICK)) {
            "CafeSlot invariant violated: status=$status with cat healthStatus=${ownedCat?.healthStatus}."
        }
        require(anchorX in 0f..1f && anchorY in 0f..1f) {
            "CafeSlot anchor ($anchorX, $anchorY) must be normalized in 0f..1f."
        }
    }
}

data class StoreItemWithInventory(
    val storeItemId: Int,
    val inventoryItemId: Long,
    val name: String,
    val type: StoreItemType,
    val price: Int,
    val description: String,
    val ownedQuantity: Int
) {
    init {
        require(price > 0) {
            "StoreItemWithInventory.price ($price) must be > 0."
        }
        require(ownedQuantity >= 0) {
            "StoreItemWithInventory.ownedQuantity ($ownedQuantity) must be >= 0."
        }
    }
}

data class GachaRollResult(
    val outcome: GachaOutcomeType,
    val rolledSpecies: CatSpecies?,
    val effectiveDropChance: Double,
    val streakBonusApplied: Double
) {
    init {
        require((rolledSpecies == null) == (outcome == GachaOutcomeType.NONE)) {
            "GachaRollResult invariant violated: outcome=$outcome with rolledSpecies=$rolledSpecies."
        }
        require(effectiveDropChance in 0.0..1.0) {
            "GachaRollResult.effectiveDropChance ($effectiveDropChance) must be in 0.0..1.0."
        }
        require(streakBonusApplied in 0.0..1.0) {
            "GachaRollResult.streakBonusApplied ($streakBonusApplied) must be in 0.0..1.0."
        }
    }
}

data class CompanionEligibility(
    val selectableHealthyCats: List<OwnedCat>,
    val sickCats: List<OwnedCat>,
    val isSoloRecoveryMode: Boolean,
    val canCureImmediately: Boolean,
    val allowedBaitTiers: Set<BaitTier>
) {
    init {
        require(isSoloRecoveryMode == selectableHealthyCats.isEmpty()) {
            "CompanionEligibility invariant violated: isSoloRecoveryMode=$isSoloRecoveryMode with healthyCount=${selectableHealthyCats.size}."
        }
        if (isSoloRecoveryMode) {
            require(allowedBaitTiers == setOf(BaitTier.NONE)) {
                "Solo Recovery Mode must restrict allowedBaitTiers to {NONE}, was $allowedBaitTiers."
            }
        }
    }
}

data class FocusSettlementResult(
    val coinsEarned: Int,
    val gachaResult: GachaRollResult,
    val updatedCompanionCat: OwnedCat?,
    val baitRefunded: Boolean
) {
    init {
        require(coinsEarned >= 0) {
            "FocusSettlementResult.coinsEarned ($coinsEarned) must be >= 0."
        }
    }
}
