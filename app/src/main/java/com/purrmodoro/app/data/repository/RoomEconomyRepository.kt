package com.purrmodoro.app.data.repository

import androidx.room.withTransaction
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.model.StoreItemWithInventory
import com.purrmodoro.app.domain.repository.EconomyMutationResult
import com.purrmodoro.app.domain.repository.EconomyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class RoomEconomyRepository(
    private val database: PurrmodoroDatabase
) : EconomyRepository {

    private val walletDao = database.walletDao()
    private val storeItemDao = database.storeItemDao()
    private val inventoryItemDao = database.inventoryItemDao()

    override fun observeWalletBalance(): Flow<Int> {
        return walletDao.observeWallet().map { wallet ->
            wallet?.fishCoinBalance ?: EconomyConfig.STARTER_FISH_COINS
        }
    }

    override fun observeStoreInventory(): Flow<List<StoreItemWithInventory>> {
        return combine(
            storeItemDao.observeAll(),
            inventoryItemDao.observeAll()
        ) { storeItems, inventoryItems ->
            val inventoryByStoreId = inventoryItems.associateBy { it.storeItemId }
            storeItems.mapNotNull { storeItem ->
                val inventory = inventoryByStoreId[storeItem.storeItemId] ?: return@mapNotNull null
                val itemType = runCatching { StoreItemType.valueOf(storeItem.type) }.getOrNull()
                    ?: return@mapNotNull null
                StoreItemWithInventory(
                    storeItemId = storeItem.storeItemId,
                    inventoryItemId = inventory.itemId,
                    name = storeItem.name,
                    type = itemType,
                    price = storeItem.price,
                    description = storeItem.description,
                    ownedQuantity = inventory.ownedQuantity
                )
            }
        }
    }

    override suspend fun getWalletBalance(): Int {
        return walletDao.getBalance() ?: EconomyConfig.STARTER_FISH_COINS
    }

    override suspend fun buyItem(storeItemId: Int): EconomyMutationResult {
        return database.withTransaction {
            val storeItem = storeItemDao.getById(storeItemId)
                ?: return@withTransaction EconomyMutationResult.Rejected("Store item not found.")

            val deductedRows = walletDao.deductCoinsIfSufficient(storeItem.price)
            if (deductedRows == 0) {
                return@withTransaction EconomyMutationResult.Rejected("Not enough Fish Coins.")
            }

            inventoryItemDao.incrementByStoreItemId(storeItemId)
            EconomyMutationResult.Success
        }
    }

    override suspend fun reserveBait(inventoryItemId: Long): EconomyMutationResult {
        return database.withTransaction {
            val inventoryItem = inventoryItemDao.getById(inventoryItemId)
                ?: return@withTransaction EconomyMutationResult.Rejected("Bait item not found.")
            val storeItem = storeItemDao.getById(inventoryItem.storeItemId)
                ?: return@withTransaction EconomyMutationResult.Rejected("Store item not found.")

            val itemType = runCatching { StoreItemType.valueOf(storeItem.type) }.getOrNull()
            if (itemType == null || itemType.toBaitTierOrNull() == null) {
                return@withTransaction EconomyMutationResult.Rejected("Only Bait items can be used in Focus.")
            }

            val decrementedRows = inventoryItemDao.decrementIfAvailable(inventoryItemId)
            if (decrementedRows == 0) {
                return@withTransaction EconomyMutationResult.Rejected("No ${storeItem.name} available in Bag.")
            }

            EconomyMutationResult.Success
        }
    }

    override suspend fun refundBait(inventoryItemId: Long): EconomyMutationResult {
        return database.withTransaction {
            val inventoryItem = inventoryItemDao.getById(inventoryItemId)
                ?: return@withTransaction EconomyMutationResult.Rejected("Bait item not found.")
            val storeItem = storeItemDao.getById(inventoryItem.storeItemId)
                ?: return@withTransaction EconomyMutationResult.Rejected("Store item not found.")

            val itemType = runCatching { StoreItemType.valueOf(storeItem.type) }.getOrNull()
            if (itemType == null || itemType.toBaitTierOrNull() == null) {
                return@withTransaction EconomyMutationResult.Rejected("Only Bait items can be refunded.")
            }

            inventoryItemDao.incrementByItemId(inventoryItemId)
            EconomyMutationResult.Success
        }
    }

    override suspend fun creditFocusCoins(amount: Int): EconomyMutationResult {
        if (amount < 0) {
            return EconomyMutationResult.Rejected("Coin credit amount cannot be negative.")
        }
        if (amount == 0) {
            return EconomyMutationResult.Success
        }
        database.withTransaction {
            walletDao.addCoins(amount)
        }
        return EconomyMutationResult.Success
    }

    override suspend fun debugGrantCoins(amount: Int) {
        if (amount <= 0) return
        database.withTransaction {
            walletDao.addCoins(amount)
        }
    }
}
