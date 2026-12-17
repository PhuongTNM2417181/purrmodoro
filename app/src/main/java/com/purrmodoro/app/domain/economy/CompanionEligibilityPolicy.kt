package com.purrmodoro.app.domain.economy

import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.CompanionEligibility
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat

/**
 * Pure-Kotlin policy determining Focus companion eligibility and automatic Solo Recovery Mode.
 *
 * Rules (FR-012, FR-013):
 * - When >= 1 owned cat is HEALTHY, a HEALTHY companion is required and all Bait tiers are allowed.
 * - When all owned cats are SICK (0 HP), Solo Recovery Mode activates automatically:
 *   no companion is required, allowed Bait tiers are locked to {NONE}, and [CompanionEligibility.canCureImmediately]
 *   indicates whether the user can immediately cure a cat via Bag (`catFoodQuantity >= 1`) or Shop (`walletBalance >= 30`).
 */
class CompanionEligibilityPolicy {

    fun evaluate(
        ownedCats: List<OwnedCat>,
        walletBalance: Int,
        catFoodQuantity: Int
    ): CompanionEligibility {
        val healthyCats = ownedCats.filter { it.healthStatus == CatHealthStatus.HEALTHY }
        val sickCats = ownedCats.filter { it.healthStatus == CatHealthStatus.SICK }
        val isSoloRecoveryMode = healthyCats.isEmpty()
        val canCureImmediately = catFoodQuantity >= 1 || walletBalance >= EconomyConfig.PRICE_CAT_FOOD
        val allowedBaitTiers = if (isSoloRecoveryMode) {
            setOf(BaitTier.NONE)
        } else {
            setOf(BaitTier.NONE, BaitTier.NORMAL_BAIT, BaitTier.PREMIUM_BAIT)
        }

        return CompanionEligibility(
            selectableHealthyCats = healthyCats,
            sickCats = sickCats,
            isSoloRecoveryMode = isSoloRecoveryMode,
            canCureImmediately = canCureImmediately,
            allowedBaitTiers = allowedBaitTiers
        )
    }
}
