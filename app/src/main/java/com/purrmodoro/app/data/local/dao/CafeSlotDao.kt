package com.purrmodoro.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.purrmodoro.app.data.local.entity.CafeSlotEntity
import com.purrmodoro.app.data.local.entity.OwnedCatEntity
import kotlinx.coroutines.flow.Flow

data class CafeSlotWithCat(
    @Embedded val slot: CafeSlotEntity,
    @Relation(
        parentColumn = "owned_cat_id",
        entityColumn = "owned_cat_id"
    )
    val ownedCat: OwnedCatEntity?
)

@Dao
interface CafeSlotDao {
    @Query("SELECT * FROM CafeSlot ORDER BY slot_number ASC")
    fun observeAll(): Flow<List<CafeSlotEntity>>

    @Transaction
    @Query("SELECT * FROM CafeSlot ORDER BY slot_number ASC")
    fun observeAllWithCats(): Flow<List<CafeSlotWithCat>>

    @Query("SELECT * FROM CafeSlot ORDER BY slot_number ASC")
    suspend fun getAll(): List<CafeSlotEntity>

    @Query("SELECT * FROM CafeSlot WHERE owned_cat_id = :ownedCatId")
    suspend fun getByOwnedCatId(ownedCatId: Long): CafeSlotEntity?

    @Query("UPDATE CafeSlot SET owned_cat_id = :ownedCatId, status = :status WHERE slot_number = :slotNumber")
    suspend fun updateSlot(slotNumber: Int, ownedCatId: Long?, status: String)

    @Query("UPDATE CafeSlot SET status = :status WHERE slot_number = :slotNumber")
    suspend fun updateStatus(slotNumber: Int, status: String)
}
