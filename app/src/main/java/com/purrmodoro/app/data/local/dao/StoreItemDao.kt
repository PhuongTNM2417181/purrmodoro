package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.StoreItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreItemDao {
    @Query("SELECT * FROM StoreItem ORDER BY store_item_id ASC")
    fun observeAll(): Flow<List<StoreItemEntity>>

    @Query("SELECT * FROM StoreItem WHERE store_item_id = :storeItemId")
    suspend fun getById(storeItemId: Int): StoreItemEntity?

    @Query("SELECT * FROM StoreItem WHERE type = :type")
    suspend fun getByType(type: String): StoreItemEntity?
}
