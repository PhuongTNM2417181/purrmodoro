package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.purrmodoro.app.data.local.entity.CafeSlotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CafeSlotDao {
    @Query("SELECT * FROM CafeSlot ORDER BY slot_number ASC")
    fun observeAll(): Flow<List<CafeSlotEntity>>

    @Query("SELECT * FROM CafeSlot ORDER BY slot_number ASC")
    suspend fun getAll(): List<CafeSlotEntity>

    @Query("SELECT * FROM CafeSlot WHERE owned_cat_id = :ownedCatId")
    suspend fun getByOwnedCatId(ownedCatId: Long): CafeSlotEntity?

    @Query("UPDATE CafeSlot SET owned_cat_id = :ownedCatId, status = :status WHERE slot_number = :slotNumber")
    suspend fun updateSlot(slotNumber: Int, ownedCatId: Long?, status: String)

    @Query("UPDATE CafeSlot SET status = :status WHERE slot_number = :slotNumber")
    suspend fun updateStatus(slotNumber: Int, status: String)
}
