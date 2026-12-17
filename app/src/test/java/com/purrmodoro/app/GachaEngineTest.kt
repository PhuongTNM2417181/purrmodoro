package com.purrmodoro.app

import com.purrmodoro.app.domain.economy.ForcedGachaOverride
import com.purrmodoro.app.domain.economy.GachaEngine
import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.GachaOutcomeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class GachaEngineTest {

    private class SequenceRandom(private val doubles: List<Double>) : Random() {
        private var index = 0

        override fun nextBits(bitCount: Int): Int = 0

        override fun nextDouble(): Double {
            check(index < doubles.size) { "SequenceRandom exhausted at index $index" }
            return doubles[index++]
        }
    }

    @Test
    fun streakCycleComputesFourDayStepsAndResetsOnDayFive() {
        val engine = GachaEngine()

        assertEquals(0, engine.streakStep(0))
        assertEquals(0, engine.streakStep(1))
        assertEquals(1, engine.streakStep(2))
        assertEquals(2, engine.streakStep(3))
        assertEquals(3, engine.streakStep(4))
        assertEquals(0, engine.streakStep(5))
        assertEquals(3, engine.streakStep(8))
        assertEquals(0, engine.streakStep(9))

        assertEquals(0.00, engine.streakBonusChance(0), 1e-9)
        assertEquals(0.00, engine.streakBonusChance(1), 1e-9)
        assertEquals(0.05, engine.streakBonusChance(2), 1e-9)
        assertEquals(0.10, engine.streakBonusChance(3), 1e-9)
        assertEquals(0.15, engine.streakBonusChance(4), 1e-9)
        assertEquals(0.00, engine.streakBonusChance(5), 1e-9)

        assertEquals(0.20, engine.effectiveDropChance(BaitTier.NONE, 1), 1e-9)
        assertEquals(0.35, engine.effectiveDropChance(BaitTier.NONE, 4), 1e-9)
        assertEquals(0.20, engine.effectiveDropChance(BaitTier.NONE, 5), 1e-9)

        assertEquals(0.45, engine.effectiveDropChance(BaitTier.NORMAL_BAIT, 1), 1e-9)
        assertEquals(0.60, engine.effectiveDropChance(BaitTier.NORMAL_BAIT, 4), 1e-9)

        assertEquals(0.70, engine.effectiveDropChance(BaitTier.PREMIUM_BAIT, 1), 1e-9)
        assertEquals(0.85, engine.effectiveDropChance(BaitTier.PREMIUM_BAIT, 4), 1e-9)
    }

    @Test
    fun deterministicBoundaryRollsClassifyNewDuplicateAndNone() {
        // Exact boundary miss for NONE on Day 1 (effectiveDrop = 0.20)
        val missEngine = GachaEngine(SequenceRandom(listOf(0.20)))
        val miss = missEngine.roll(
            baitTier = BaitTier.NONE,
            streakDays = 1,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false
        )
        assertEquals(GachaOutcomeType.NONE, miss.outcome)
        assertNull(miss.rolledSpecies)
        assertEquals(0.20, miss.effectiveDropChance, 1e-9)
        assertEquals(0.00, miss.streakBonusApplied, 1e-9)

        // Hit on Day 1 NONE (0.1999 < 0.20), rarity 0.69 -> BASIC (Mochi, catId=1 -> DUPLICATE)
        val dupEngine = GachaEngine(SequenceRandom(listOf(0.1999, 0.69)))
        val duplicate = dupEngine.roll(
            baitTier = BaitTier.NONE,
            streakDays = 1,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false
        )
        assertEquals(GachaOutcomeType.DUPLICATE, duplicate.outcome)
        assertEquals(1, duplicate.rolledSpecies?.catId)

        // Hit on Day 4 NONE (0.3499 < 0.35), rarity 0.70 -> EPIC (Matcha, catId=2 -> NEW)
        val epicEngine = GachaEngine(SequenceRandom(listOf(0.3499, 0.70)))
        val newEpic = epicEngine.roll(
            baitTier = BaitTier.NONE,
            streakDays = 4,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false
        )
        assertEquals(GachaOutcomeType.NEW, newEpic.outcome)
        assertEquals(2, newEpic.rolledSpecies?.catId)
        assertEquals(0.35, newEpic.effectiveDropChance, 1e-9)
        assertEquals(0.15, newEpic.streakBonusApplied, 1e-9)

        // Hit on PREMIUM_BAIT Day 1 (0.699 < 0.70), rarity 0.75 -> LEGENDARY (Yuzu, catId=3 -> NEW)
        val legendaryEngine = GachaEngine(SequenceRandom(listOf(0.699, 0.75)))
        val newLegendary = legendaryEngine.roll(
            baitTier = BaitTier.PREMIUM_BAIT,
            streakDays = 1,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false
        )
        assertEquals(GachaOutcomeType.NEW, newLegendary.outcome)
        assertEquals(3, newLegendary.rolledSpecies?.catId)
    }

    @Test
    fun soloRecoveryModeLocksGachaToZeroPercentEvenWithBaitAndOverride() {
        val engine = GachaEngine(SequenceRandom(listOf(0.0, 0.0)))
        val result = engine.roll(
            baitTier = BaitTier.PREMIUM_BAIT,
            streakDays = 4,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = true,
            debugOverride = ForcedGachaOverride(rollCat = true, forcedCatId = 3)
        )
        assertEquals(GachaOutcomeType.NONE, result.outcome)
        assertNull(result.rolledSpecies)
        assertEquals(0.0, result.effectiveDropChance, 1e-9)
        assertEquals(0.0, result.streakBonusApplied, 1e-9)
    }

    @Test
    fun debugOverrideForcesOutcomeWithoutMutatingEconomyConfig() {
        val engine = GachaEngine(SequenceRandom(emptyList()))

        val forcedNoCat = engine.roll(
            baitTier = BaitTier.PREMIUM_BAIT,
            streakDays = 4,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false,
            debugOverride = ForcedGachaOverride(rollCat = false)
        )
        assertEquals(GachaOutcomeType.NONE, forcedNoCat.outcome)
        assertNull(forcedNoCat.rolledSpecies)

        val forcedYuzu = engine.roll(
            baitTier = BaitTier.NONE,
            streakDays = 1,
            ownedCatIds = setOf(1),
            isSoloRecoveryMode = false,
            debugOverride = ForcedGachaOverride(rollCat = true, forcedCatId = 3)
        )
        assertEquals(GachaOutcomeType.NEW, forcedYuzu.outcome)
        assertEquals(3, forcedYuzu.rolledSpecies?.catId)

        // Confirm EconomyConfig constants remain untouched
        assertEquals(0.20, EconomyConfig.GACHA_DROP_NONE, 1e-9)
        assertEquals(0.45, EconomyConfig.GACHA_DROP_NORMAL_BAIT, 1e-9)
        assertEquals(0.70, EconomyConfig.GACHA_DROP_PREMIUM_BAIT, 1e-9)
    }

    @Test
    fun tenThousandTrialDistributionMatchesBaseAndPeakTablesWithinTolerance() {
        val trials = 10_000
        val tolerance = 0.015

        // Day 1 (base) & Day 5 (reset)
        verifyDistribution(
            baitTier = BaitTier.NONE,
            streakDays = 1,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.140,
            expectedMatcha = 0.040,
            expectedYuzu = 0.020,
            expectedNone = 0.800
        )
        verifyDistribution(
            baitTier = BaitTier.NONE,
            streakDays = 5,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.140,
            expectedMatcha = 0.040,
            expectedYuzu = 0.020,
            expectedNone = 0.800
        )
        verifyDistribution(
            baitTier = BaitTier.NORMAL_BAIT,
            streakDays = 1,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.270,
            expectedMatcha = 0.135,
            expectedYuzu = 0.045,
            expectedNone = 0.550
        )
        verifyDistribution(
            baitTier = BaitTier.PREMIUM_BAIT,
            streakDays = 1,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.245,
            expectedMatcha = 0.280,
            expectedYuzu = 0.175,
            expectedNone = 0.300
        )

        // Day 4 (peak +15% Streak bonus)
        verifyDistribution(
            baitTier = BaitTier.NONE,
            streakDays = 4,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.245,
            expectedMatcha = 0.070,
            expectedYuzu = 0.035,
            expectedNone = 0.650
        )
        verifyDistribution(
            baitTier = BaitTier.NORMAL_BAIT,
            streakDays = 4,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.360,
            expectedMatcha = 0.180,
            expectedYuzu = 0.060,
            expectedNone = 0.400
        )
        verifyDistribution(
            baitTier = BaitTier.PREMIUM_BAIT,
            streakDays = 4,
            trials = trials,
            tolerance = tolerance,
            expectedMochi = 0.2975,
            expectedMatcha = 0.340,
            expectedYuzu = 0.2125,
            expectedNone = 0.150
        )
    }

    private fun verifyDistribution(
        baitTier: BaitTier,
        streakDays: Int,
        trials: Int,
        tolerance: Double,
        expectedMochi: Double,
        expectedMatcha: Double,
        expectedYuzu: Double,
        expectedNone: Double
    ) {
        val engine = GachaEngine(Random(seed = 42L + baitTier.ordinal * 100 + streakDays))
        var mochiCount = 0
        var matchaCount = 0
        var yuzuCount = 0
        var noneCount = 0

        repeat(trials) {
            val result = engine.roll(
                baitTier = baitTier,
                streakDays = streakDays,
                ownedCatIds = setOf(1),
                isSoloRecoveryMode = false
            )
            when (result.rolledSpecies?.catId) {
                1 -> mochiCount++
                2 -> matchaCount++
                3 -> yuzuCount++
                null -> noneCount++
            }
        }

        val label = "$baitTier day=$streakDays"
        assertEquals("$label Mochi rate", expectedMochi, mochiCount.toDouble() / trials, tolerance)
        assertEquals("$label Matcha rate", expectedMatcha, matchaCount.toDouble() / trials, tolerance)
        assertEquals("$label Yuzu rate", expectedYuzu, yuzuCount.toDouble() / trials, tolerance)
        assertEquals("$label NONE rate", expectedNone, noneCount.toDouble() / trials, tolerance)
    }
}
