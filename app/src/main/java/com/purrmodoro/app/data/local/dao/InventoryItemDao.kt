package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.InventoryItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryItemDao {
    @Query("SELECT * FROM InventoryItem ORDER BY store_item_id ASC")
    fun observeAll(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM InventoryItem WHERE item_id = :itemId")
    suspend fun getById(itemId: Long): InventoryItemEntity?

    @Query("SELECT * FROM InventoryItem WHERE store_item_id = :storeItemId")
    suspend fun getByStoreItemId(storeItemId: Int): InventoryItemEntity?

    @Query("UPDATE InventoryItem SET owned_quantity = owned_quantity + 1 WHERE store_item_id = :storeItemId")
    suspend fun incrementByStoreItemId(storeItemId: Int)

    @Query("UPDATE InventoryItem SET owned_quantity = owned_quantity + 1 WHERE item_id = :itemId")
    suspend fun incrementByItemId(itemId: Long)

    @Query(
        "UPDATE InventoryItem SET owned_quantity = owned_quantity - 1 " +
            "WHERE item_id = :itemId AND owned_quantity > 0"
    )
    suspend fun decrementIfAvailable(itemId: Long): Int
}
