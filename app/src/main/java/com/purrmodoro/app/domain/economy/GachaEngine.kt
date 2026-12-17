package com.purrmodoro.app.domain.economy

import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.CatSpecies
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.GachaOutcomeType
import com.purrmodoro.app.domain.model.GachaRollResult
import com.purrmodoro.app.domain.model.RarityWeights
import kotlin.random.Random

/**
 * Pure-Kotlin two-stage Gacha probability engine with 4-day repeating Streak bonus.
 *
 * Stage 1: Roll Cat Drop vs No Cat using `min(1.0, baseDropChance + streakBonus)`.
 * Stage 2: Given a Cat Drop, roll conditional rarity (`BASIC` / `EPIC` / `LEGENDARY`)
 *          and select a species from [CatCatalog].
 */
class GachaEngine(
    private val random: Random = Random.Default
) {

    fun streakStep(streakDays: Int): Int {
        if (streakDays <= 0) return 0
        return (streakDays - 1) % EconomyConfig.STREAK_GACHA_CYCLE_DAYS
    }

    fun streakBonusChance(streakDays: Int): Double {
        return streakStep(streakDays) * EconomyConfig.STREAK_GACHA_BONUS_PER_STEP
    }

    fun baseDropChance(baitTier: BaitTier): Double = when (baitTier) {
        BaitTier.NONE -> EconomyConfig.GACHA_DROP_NONE
        BaitTier.NORMAL_BAIT -> EconomyConfig.GACHA_DROP_NORMAL_BAIT
        BaitTier.PREMIUM_BAIT -> EconomyConfig.GACHA_DROP_PREMIUM_BAIT
    }

    fun effectiveDropChance(baitTier: BaitTier, streakDays: Int): Double {
        return (baseDropChance(baitTier) + streakBonusChance(streakDays)).coerceAtMost(1.0)
    }

    fun roll(
        baitTier: BaitTier,
        streakDays: Int,
        ownedCatIds: Set<Int>,
        isSoloRecoveryMode: Boolean,
        debugOverride: ForcedGachaOverride? = null
    ): GachaRollResult {
        if (isSoloRecoveryMode) {
            return GachaRollResult(
                outcome = GachaOutcomeType.NONE,
                rolledSpecies = null,
                effectiveDropChance = 0.0,
                streakBonusApplied = 0.0
            )
        }

        val streakBonus = streakBonusChance(streakDays)
        val effectiveDrop = effectiveDropChance(baitTier, streakDays)

        if (debugOverride != null) {
            if (!debugOverride.rollCat) {
                return GachaRollResult(
                    outcome = GachaOutcomeType.NONE,
                    rolledSpecies = null,
                    effectiveDropChance = effectiveDrop,
                    streakBonusApplied = streakBonus
                )
            }
            val species = debugOverride.forcedCatId?.let { CatCatalog.getById(it) }
                ?: rollSpeciesForBait(baitTier)
            return buildCatResult(species, ownedCatIds, effectiveDrop, streakBonus)
        }

        val dropSample = random.nextDouble()
        if (dropSample >= effectiveDrop) {
            return GachaRollResult(
                outcome = GachaOutcomeType.NONE,
                rolledSpecies = null,
                effectiveDropChance = effectiveDrop,
                streakBonusApplied = streakBonus
            )
        }

        val rolledSpecies = rollSpeciesForBait(baitTier)
        return buildCatResult(rolledSpecies, ownedCatIds, effectiveDrop, streakBonus)
    }

    private fun buildCatResult(
        species: CatSpecies,
        ownedCatIds: Set<Int>,
        effectiveDropChance: Double,
        streakBonusApplied: Double
    ): GachaRollResult {
        val outcome = if (species.catId in ownedCatIds) {
            GachaOutcomeType.DUPLICATE
        } else {
            GachaOutcomeType.NEW
        }
        return GachaRollResult(
            outcome = outcome,
            rolledSpecies = species,
            effectiveDropChance = effectiveDropChance,
            streakBonusApplied = streakBonusApplied
        )
    }

    private fun rollSpeciesForBait(baitTier: BaitTier): CatSpecies {
        val weights = rarityWeightsFor(baitTier)
        val raritySample = random.nextDouble()
        val rolledRarity = when {
            raritySample < weights.basic -> CatRarity.BASIC
            raritySample < weights.basic + weights.epic -> CatRarity.EPIC
            else -> CatRarity.LEGENDARY
        }
        val candidates = CatCatalog.species.filter { it.rarity == rolledRarity }
        check(candidates.isNotEmpty()) {
            "CatCatalog must contain at least one species for rarity $rolledRarity."
        }
        return if (candidates.size == 1) {
            candidates[0]
        } else {
            candidates[random.nextInt(candidates.size)]
        }
    }

    private fun rarityWeightsFor(baitTier: BaitTier): RarityWeights = when (baitTier) {
        BaitTier.NONE -> EconomyConfig.RARITY_WEIGHTS_NONE
        BaitTier.NORMAL_BAIT -> EconomyConfig.RARITY_WEIGHTS_NORMAL_BAIT
        BaitTier.PREMIUM_BAIT -> EconomyConfig.RARITY_WEIGHTS_PREMIUM_BAIT
    }
}
