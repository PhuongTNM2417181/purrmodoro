package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.OwnedCat
import kotlinx.coroutines.flow.Flow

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
