package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.StoreItemWithInventory
import kotlinx.coroutines.flow.Flow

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
