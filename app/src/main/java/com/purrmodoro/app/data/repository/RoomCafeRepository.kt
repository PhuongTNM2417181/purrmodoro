package com.purrmodoro.app.data.repository

import androidx.room.withTransaction
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.entity.OwnedCatEntity
import com.purrmodoro.app.domain.model.CafeSlot
import com.purrmodoro.app.domain.model.CafeSlotStatus
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.OwnedCat
import com.purrmodoro.app.domain.model.StoreItemType
import com.purrmodoro.app.domain.repository.CafeMutationResult
import com.purrmodoro.app.domain.repository.CafeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.random.Random

class RoomCafeRepository(
    private val database: PurrmodoroDatabase,
    private val random: Random = Random.Default
) : CafeRepository {

    private val ownedCatDao = database.ownedCatDao()
    private val cafeSlotDao = database.cafeSlotDao()
    private val storeItemDao = database.storeItemDao()
    private val inventoryItemDao = database.inventoryItemDao()

    override fun observeCafeSlots(): Flow<List<CafeSlot>> {
        return combine(
            cafeSlotDao.observeAll(),
            ownedCatDao.observeAll()
        ) { slotEntities, catEntities ->
            val catsById = catEntities.mapNotNull { it.toDomainOrNull() }.associateBy { it.ownedCatId }
            slotEntities.mapNotNull { slotEntity ->
                val anchor = EconomyConfig.CAFE_SLOT_ANCHORS[slotEntity.slotNumber]
                    ?: return@mapNotNull null
                val ownedCat = slotEntity.ownedCatId?.let { catsById[it] }
                val status = runCatching { CafeSlotStatus.valueOf(slotEntity.status) }.getOrNull()
                    ?: return@mapNotNull null
                CafeSlot(
                    slotNumber = slotEntity.slotNumber,
                    ownedCat = ownedCat,
                    status = status,
                    anchorX = anchor.anchorX,
                    anchorY = anchor.anchorY
                )
            }
        }
    }

    override fun observeOwnedCats(): Flow<List<OwnedCat>> {
        return ownedCatDao.observeAll().map { entities ->
            entities.mapNotNull { it.toDomainOrNull() }
        }
    }

    override suspend fun getOwnedCats(): List<OwnedCat> {
        return ownedCatDao.observeAll().first().mapNotNull { it.toDomainOrNull() }
    }

    override suspend fun randomizeHealthySlotPoses() {
        database.withTransaction {
            val slots = cafeSlotDao.getAll()
            for (slot in slots) {
                val ownedCatId = slot.ownedCatId ?: continue
                if (slot.status == CafeSlotStatus.SICK.name) continue
                val cat = ownedCatDao.getById(ownedCatId) ?: continue
                if (cat.healthStatus != CatHealthStatus.HEALTHY.name) continue
                cafeSlotDao.updateStatus(slot.slotNumber, randomHealthySlotStatus())
            }
        }
    }

    override suspend fun placeOrSwapCat(slotNumber: Int, ownedCatId: Long): CafeMutationResult {
        if (slotNumber !in 1..3) {
            return CafeMutationResult.Rejected("Invalid Cafe slot.")
        }
        return database.withTransaction {
            val catToPlace = ownedCatDao.getById(ownedCatId)
                ?: return@withTransaction CafeMutationResult.Rejected("Cat not found.")
            if (catToPlace.healthStatus == CatHealthStatus.SICK.name) {
                return@withTransaction CafeMutationResult.Rejected("Cure before placing in Cafe.")
            }

            val slots = cafeSlotDao.getAll()
            val targetSlot = slots.firstOrNull { it.slotNumber == slotNumber }
                ?: return@withTransaction CafeMutationResult.Rejected("Cafe slot not found.")
            val sourceSlot = slots.firstOrNull { it.ownedCatId == ownedCatId }

            if (sourceSlot != null && sourceSlot.slotNumber == slotNumber) {
                return@withTransaction CafeMutationResult.Success
            }

            val targetCatId = targetSlot.ownedCatId
            if (targetCatId != null) {
                val targetCat = ownedCatDao.getById(targetCatId)
                if (targetCat?.healthStatus == CatHealthStatus.SICK.name ||
                    targetSlot.status == CafeSlotStatus.SICK.name
                ) {
                    return@withTransaction CafeMutationResult.Rejected("Cure before swapping")
                }
            }

            when {
                sourceSlot == null -> {
                    cafeSlotDao.updateSlot(
                        slotNumber = slotNumber,
                        ownedCatId = ownedCatId,
                        status = randomHealthySlotStatus()
                    )
                }

                targetCatId == null -> {
                    cafeSlotDao.updateSlot(
                        slotNumber = sourceSlot.slotNumber,
                        ownedCatId = null,
                        status = CafeSlotStatus.EMPTY.name
                    )
                    cafeSlotDao.updateSlot(
                        slotNumber = slotNumber,
                        ownedCatId = ownedCatId,
                        status = randomHealthySlotStatus()
                    )
                }

                else -> {
                    // Vacate both slots first so UNIQUE(owned_cat_id) is never violated mid-swap.
                    cafeSlotDao.updateSlot(
                        slotNumber = sourceSlot.slotNumber,
                        ownedCatId = null,
                        status = CafeSlotStatus.EMPTY.name
                    )
                    cafeSlotDao.updateSlot(
                        slotNumber = slotNumber,
                        ownedCatId = null,
                        status = CafeSlotStatus.EMPTY.name
                    )
                    cafeSlotDao.updateSlot(
                        slotNumber = slotNumber,
                        ownedCatId = ownedCatId,
                        status = randomHealthySlotStatus()
                    )
                    cafeSlotDao.updateSlot(
                        slotNumber = sourceSlot.slotNumber,
                        ownedCatId = targetCatId,
                        status = randomHealthySlotStatus()
                    )
                }
            }

            CafeMutationResult.Success
        }
    }

    override suspend fun removeCatFromSlot(slotNumber: Int): CafeMutationResult {
        if (slotNumber !in 1..3) {
            return CafeMutationResult.Rejected("Invalid Cafe slot.")
        }
        return database.withTransaction {
            val slot = cafeSlotDao.getAll().firstOrNull { it.slotNumber == slotNumber }
                ?: return@withTransaction CafeMutationResult.Rejected("Cafe slot not found.")
            val occupantId = slot.ownedCatId ?: return@withTransaction CafeMutationResult.Success
            val occupant = ownedCatDao.getById(occupantId)
            if (occupant?.healthStatus == CatHealthStatus.SICK.name ||
                slot.status == CafeSlotStatus.SICK.name
            ) {
                return@withTransaction CafeMutationResult.Rejected("Cure before swapping")
            }

            cafeSlotDao.updateSlot(
                slotNumber = slotNumber,
                ownedCatId = null,
                status = CafeSlotStatus.EMPTY.name
            )
            CafeMutationResult.Success
        }
    }

    override suspend fun cureOrHealCat(ownedCatId: Long): CafeMutationResult {
        return database.withTransaction {
            val cat = ownedCatDao.getById(ownedCatId)
                ?: return@withTransaction CafeMutationResult.Rejected("Cat not found.")
            if (cat.healthPoint >= EconomyConfig.MAX_CAT_HP &&
                cat.healthStatus == CatHealthStatus.HEALTHY.name
            ) {
                return@withTransaction CafeMutationResult.Rejected("Cat is already at full HP!")
            }

            val catFoodStoreItem = storeItemDao.getByType(StoreItemType.CAT_FOOD.name)
                ?: return@withTransaction CafeMutationResult.Rejected("Cat Food item not found.")
            val catFoodInventory = inventoryItemDao.getByStoreItemId(catFoodStoreItem.storeItemId)
                ?: return@withTransaction CafeMutationResult.Rejected("Cat Food inventory not found.")

            val decrementedRows = inventoryItemDao.decrementIfAvailable(catFoodInventory.itemId)
            if (decrementedRows == 0) {
                return@withTransaction CafeMutationResult.Rejected(
                    "Need Cat Food (${EconomyConfig.PRICE_CAT_FOOD} coins)."
                )
            }

            ownedCatDao.updateHealth(
                ownedCatId = ownedCatId,
                healthPoint = EconomyConfig.MAX_CAT_HP,
                healthStatus = CatHealthStatus.HEALTHY.name
            )

            val occupiedSlot = cafeSlotDao.getByOwnedCatId(ownedCatId)
            if (occupiedSlot != null) {
                cafeSlotDao.updateStatus(occupiedSlot.slotNumber, randomHealthySlotStatus())
            }

            CafeMutationResult.Success
        }
    }

    override suspend fun applyGiveUpPenalty(ownedCatId: Long): OwnedCat? {
        return database.withTransaction {
            val cat = ownedCatDao.getById(ownedCatId) ?: return@withTransaction null
            val newHp = (cat.healthPoint - EconomyConfig.GIVE_UP_HP_PENALTY)
                .coerceAtLeast(EconomyConfig.MIN_CAT_HP)
            val newStatus = if (newHp == EconomyConfig.MIN_CAT_HP) {
                CatHealthStatus.SICK
            } else {
                CatHealthStatus.HEALTHY
            }

            ownedCatDao.updateHealth(
                ownedCatId = ownedCatId,
                healthPoint = newHp,
                healthStatus = newStatus.name
            )

            if (newStatus == CatHealthStatus.SICK) {
                val occupiedSlot = cafeSlotDao.getByOwnedCatId(ownedCatId)
                if (occupiedSlot != null) {
                    cafeSlotDao.updateStatus(occupiedSlot.slotNumber, CafeSlotStatus.SICK.name)
                }
            }

            cat.copy(
                healthPoint = newHp,
                healthStatus = newStatus.name
            ).toDomainOrNull()
        }
    }

    override suspend fun unlockCatIfAbsent(catId: Int, unlockedTimeEpochMs: Long): Boolean {
        if (CatCatalog.getById(catId) == null) {
            return false
        }
        return database.withTransaction {
            val insertedRowId = ownedCatDao.insertIfAbsent(
                OwnedCatEntity(
                    catId = catId,
                    healthStatus = CatHealthStatus.HEALTHY.name,
                    healthPoint = EconomyConfig.MAX_CAT_HP,
                    unlockedTime = unlockedTimeEpochMs
                )
            )
            insertedRowId != -1L
        }
    }

    private fun randomHealthySlotStatus(): String {
        return if (random.nextBoolean()) {
            CafeSlotStatus.IDLE.name
        } else {
            CafeSlotStatus.SLEEP.name
        }
    }

    private fun OwnedCatEntity.toDomainOrNull(): OwnedCat? {
        val species = CatCatalog.getById(catId) ?: return null
        val status = runCatching { CatHealthStatus.valueOf(healthStatus) }.getOrNull() ?: return null
        return OwnedCat(
            ownedCatId = ownedCatId,
            catId = catId,
            species = species,
            healthStatus = status,
            healthPoint = healthPoint,
            unlockedTimeEpochMs = unlockedTime
        )
    }
}
