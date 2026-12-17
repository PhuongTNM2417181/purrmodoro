package com.purrmodoro.app

import com.purrmodoro.app.domain.economy.CompanionEligibilityPolicy
import com.purrmodoro.app.domain.model.BaitTier
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.OwnedCat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionEligibilityPolicyTest {

    private val policy = CompanionEligibilityPolicy()

    private fun ownedCat(
        ownedCatId: Long,
        catId: Int,
        hp: Int
    ): OwnedCat {
        val species = CatCatalog.getById(catId)!!
        val status = if (hp == 0) CatHealthStatus.SICK else CatHealthStatus.HEALTHY
        return OwnedCat(
            ownedCatId = ownedCatId,
            catId = catId,
            species = species,
            healthStatus = status,
            healthPoint = hp,
            unlockedTimeEpochMs = 1_000L
        )
    }

    @Test
    fun requiresHealthyCompanionWhenAtLeastOneHealthyCatExists() {
        val healthyMochi = ownedCat(ownedCatId = 1L, catId = 1, hp = 80)
        val sickMatcha = ownedCat(ownedCatId = 2L, catId = 2, hp = 0)

        val eligibility = policy.evaluate(
            ownedCats = listOf(healthyMochi, sickMatcha),
            walletBalance = 10,
            catFoodQuantity = 0
        )

        assertFalse(eligibility.isSoloRecoveryMode)
        assertEquals(listOf(healthyMochi), eligibility.selectableHealthyCats)
        assertEquals(listOf(sickMatcha), eligibility.sickCats)
        assertEquals(
            setOf(BaitTier.NONE, BaitTier.NORMAL_BAIT, BaitTier.PREMIUM_BAIT),
            eligibility.allowedBaitTiers
        )
    }

    @Test
    fun activatesSoloRecoveryWhenAllCatsSickAndCannotCureImmediately() {
        val sickMochi = ownedCat(ownedCatId = 1L, catId = 1, hp = 0)
        val sickMatcha = ownedCat(ownedCatId = 2L, catId = 2, hp = 0)

        val eligibility = policy.evaluate(
            ownedCats = listOf(sickMochi, sickMatcha),
            walletBalance = 29,
            catFoodQuantity = 0
        )

        assertTrue(eligibility.isSoloRecoveryMode)
        assertFalse(eligibility.canCureImmediately)
        assertTrue(eligibility.selectableHealthyCats.isEmpty())
        assertEquals(listOf(sickMochi, sickMatcha), eligibility.sickCats)
        assertEquals(setOf(BaitTier.NONE), eligibility.allowedBaitTiers)
    }

    @Test
    fun soloRecoveryExposesCanCureImmediatelyWhenWalletCanAffordCatFood() {
        val sickMochi = ownedCat(ownedCatId = 1L, catId = 1, hp = 0)

        val eligibility = policy.evaluate(
            ownedCats = listOf(sickMochi),
            walletBalance = 30,
            catFoodQuantity = 0
        )

        assertTrue(eligibility.isSoloRecoveryMode)
        assertTrue(eligibility.canCureImmediately)
        assertEquals(setOf(BaitTier.NONE), eligibility.allowedBaitTiers)
    }

    @Test
    fun soloRecoveryExposesCanCureImmediatelyWhenCatFoodIsInBag() {
        val sickMochi = ownedCat(ownedCatId = 1L, catId = 1, hp = 0)

        val eligibility = policy.evaluate(
            ownedCats = listOf(sickMochi),
            walletBalance = 0,
            catFoodQuantity = 1
        )

        assertTrue(eligibility.isSoloRecoveryMode)
        assertTrue(eligibility.canCureImmediately)
        assertEquals(setOf(BaitTier.NONE), eligibility.allowedBaitTiers)
    }

    @Test
    fun curingOneCatClearsSoloRecoveryAndRestoresBaitEligibility() {
        val curedMochi = ownedCat(ownedCatId = 1L, catId = 1, hp = 100)
        val stillSickMatcha = ownedCat(ownedCatId = 2L, catId = 2, hp = 0)

        val eligibility = policy.evaluate(
            ownedCats = listOf(curedMochi, stillSickMatcha),
            walletBalance = 0,
            catFoodQuantity = 0
        )

        assertFalse(eligibility.isSoloRecoveryMode)
        assertEquals(listOf(curedMochi), eligibility.selectableHealthyCats)
        assertEquals(
            setOf(BaitTier.NONE, BaitTier.NORMAL_BAIT, BaitTier.PREMIUM_BAIT),
            eligibility.allowedBaitTiers
        )
    }
}
