package com.purrmodoro.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.purrmodoro.app.data.local.dao.CafeSlotDao
import com.purrmodoro.app.data.local.dao.CatCatalogDao
import com.purrmodoro.app.data.local.dao.FocusSessionDao
import com.purrmodoro.app.data.local.dao.InventoryItemDao
import com.purrmodoro.app.data.local.dao.OwnedCatDao
import com.purrmodoro.app.data.local.dao.StoreItemDao
import com.purrmodoro.app.data.local.dao.TagDao
import com.purrmodoro.app.data.local.dao.TaskDao
import com.purrmodoro.app.data.local.dao.WalletDao
import com.purrmodoro.app.data.local.entity.CafeSlotEntity
import com.purrmodoro.app.data.local.entity.CatCatalogEntity
import com.purrmodoro.app.data.local.entity.FocusSessionEntity
import com.purrmodoro.app.data.local.entity.InventoryItemEntity
import com.purrmodoro.app.data.local.entity.OwnedCatEntity
import com.purrmodoro.app.data.local.entity.StoreItemEntity
import com.purrmodoro.app.data.local.entity.TagEntity
import com.purrmodoro.app.data.local.entity.TaskEntity
import com.purrmodoro.app.data.local.entity.WalletEntity
import com.purrmodoro.app.domain.model.EconomyConfig

@Database(
    entities = [
        TagEntity::class,
        TaskEntity::class,
        CatCatalogEntity::class,
        OwnedCatEntity::class,
        CafeSlotEntity::class,
        WalletEntity::class,
        StoreItemEntity::class,
        InventoryItemEntity::class,
        FocusSessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PurrmodoroDatabase : RoomDatabase() {

    abstract fun tagDao(): TagDao
    abstract fun taskDao(): TaskDao
    abstract fun catCatalogDao(): CatCatalogDao
    abstract fun ownedCatDao(): OwnedCatDao
    abstract fun cafeSlotDao(): CafeSlotDao
    abstract fun walletDao(): WalletDao
    abstract fun storeItemDao(): StoreItemDao
    abstract fun inventoryItemDao(): InventoryItemDao
    abstract fun focusSessionDao(): FocusSessionDao

    companion object {
        const val DATABASE_NAME = "purrmodoro.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FocusSession ADD COLUMN task_title_snapshot TEXT")
                db.execSQL(
                    """
                    UPDATE FocusSession
                    SET task_title_snapshot = (
                        SELECT title FROM Task WHERE Task.task_id = FocusSession.task_id
                    )
                    WHERE task_id IS NOT NULL
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): PurrmodoroDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PurrmodoroDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(DatabaseCallback())
                .build()
        }
    }

    private class DatabaseCallback : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            db.execSQL("PRAGMA foreign_keys = ON;")
        }

        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            db.beginTransaction()
            try {
                createTriggers(db)
                seedInitialData(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }

        private fun createTriggers(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_task_bonus_daily_limit_insert
                BEFORE INSERT ON Task
                FOR EACH ROW
                WHEN NEW.completion_bonus_claimed_status = 1
                BEGIN
                    SELECT RAISE(ABORT, 'Daily limit of 3 task completion bonuses reached for this local date')
                    WHERE (
                        SELECT COUNT(*)
                        FROM Task
                        WHERE completion_bonus_claimed_status = 1
                          AND bonus_claimed_date = NEW.bonus_claimed_date
                    ) >= 3;
                END;
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_task_bonus_daily_limit_update
                BEFORE UPDATE OF completion_bonus_claimed_status, bonus_claimed_date ON Task
                FOR EACH ROW
                WHEN NEW.completion_bonus_claimed_status = 1
                  AND (OLD.completion_bonus_claimed_status = 0 OR OLD.bonus_claimed_date IS NOT NEW.bonus_claimed_date)
                BEGIN
                    SELECT RAISE(ABORT, 'Daily limit of 3 task completion bonuses reached for this local date')
                    WHERE (
                        SELECT COUNT(*)
                        FROM Task
                        WHERE completion_bonus_claimed_status = 1
                          AND bonus_claimed_date = NEW.bonus_claimed_date
                          AND task_id != NEW.task_id
                    ) >= 3;
                END;
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_session_bait_only_insert
                BEFORE INSERT ON FocusSession
                FOR EACH ROW
                WHEN NEW.item_id IS NOT NULL
                BEGIN
                    SELECT RAISE(ABORT, 'Only NORMAL_BAIT or PREMIUM_BAIT inventory items can be consumed in a FocusSession')
                    WHERE NOT EXISTS (
                        SELECT 1
                        FROM InventoryItem ii
                        JOIN StoreItem si ON si.store_item_id = ii.store_item_id
                        WHERE ii.item_id = NEW.item_id
                          AND si.type IN ('NORMAL_BAIT', 'PREMIUM_BAIT')
                    );
                END;
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_session_bait_only_update
                BEFORE UPDATE OF item_id ON FocusSession
                FOR EACH ROW
                WHEN NEW.item_id IS NOT NULL
                BEGIN
                    SELECT RAISE(ABORT, 'Only NORMAL_BAIT or PREMIUM_BAIT inventory items can be consumed in a FocusSession')
                    WHERE NOT EXISTS (
                        SELECT 1
                        FROM InventoryItem ii
                        JOIN StoreItem si ON si.store_item_id = ii.store_item_id
                        WHERE ii.item_id = NEW.item_id
                          AND si.type IN ('NORMAL_BAIT', 'PREMIUM_BAIT')
                    );
                END;
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_cafe_slot_prevent_remove_sick_cat
                BEFORE UPDATE OF owned_cat_id ON CafeSlot
                FOR EACH ROW
                WHEN OLD.owned_cat_id IS NOT NULL AND (NEW.owned_cat_id IS NULL OR NEW.owned_cat_id != OLD.owned_cat_id)
                BEGIN
                    SELECT RAISE(ABORT, 'A SICK cat is locked in its CafeSlot until cured')
                    WHERE EXISTS (
                        SELECT 1
                        FROM OwnedCat
                        WHERE owned_cat_id = OLD.owned_cat_id
                          AND health_status = 'SICK'
                    );
                END;
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS trg_cafe_slot_prevent_place_sick_cat
                BEFORE UPDATE OF owned_cat_id ON CafeSlot
                FOR EACH ROW
                WHEN NEW.owned_cat_id IS NOT NULL
                BEGIN
                    SELECT RAISE(ABORT, 'A SICK cat cannot be placed into a CafeSlot until cured')
                    WHERE EXISTS (
                        SELECT 1
                        FROM OwnedCat
                        WHERE owned_cat_id = NEW.owned_cat_id
                          AND health_status = 'SICK'
                    );
                END;
                """.trimIndent()
            )
        }

        private fun seedInitialData(db: SupportSQLiteDatabase) {
            val nowEpochMs = System.currentTimeMillis()

            // 1. Seed 3 fixed MVP CatCatalog species (1 BASIC, 1 EPIC, 1 LEGENDARY)
            db.execSQL("INSERT INTO CatCatalog (cat_id, name, rarity) VALUES (1, 'Mochi', 'BASIC')")
            db.execSQL("INSERT INTO CatCatalog (cat_id, name, rarity) VALUES (2, 'Matcha', 'EPIC')")
            db.execSQL("INSERT INTO CatCatalog (cat_id, name, rarity) VALUES (3, 'Yuzu', 'LEGENDARY')")

            // 2. Seed 1 starter BASIC OwnedCat
            db.execSQL(
                "INSERT INTO OwnedCat (owned_cat_id, cat_id, health_status, health_point, unlocked_time) " +
                    "VALUES (1, 1, 'HEALTHY', ${EconomyConfig.MAX_CAT_HP}, $nowEpochMs)"
            )

            // 3. Seed 3 fixed CafeSlots (Slot 1 occupied by starter cat, Slots 2 & 3 EMPTY)
            db.execSQL("INSERT INTO CafeSlot (slot_number, owned_cat_id, status) VALUES (1, 1, 'IDLE')")
            db.execSQL("INSERT INTO CafeSlot (slot_number, owned_cat_id, status) VALUES (2, NULL, 'EMPTY')")
            db.execSQL("INSERT INTO CafeSlot (slot_number, owned_cat_id, status) VALUES (3, NULL, 'EMPTY')")

            // 4. Seed 3 StoreItems and 1:1 InventoryItems (owned_quantity = 0)
            db.execSQL(
                "INSERT INTO StoreItem (store_item_id, name, type, price, description) " +
                    "VALUES (1, 'Cat Food', 'CAT_FOOD', ${EconomyConfig.PRICE_CAT_FOOD}, 'Cures a sick cat and restores full HP.')"
            )
            db.execSQL(
                "INSERT INTO StoreItem (store_item_id, name, type, price, description) " +
                    "VALUES (2, 'Normal Bait', 'NORMAL_BAIT', ${EconomyConfig.PRICE_NORMAL_BAIT}, 'Boosts cat discovery chance during Focus.')"
            )
            db.execSQL(
                "INSERT INTO StoreItem (store_item_id, name, type, price, description) " +
                    "VALUES (3, 'Premium Bait', 'PREMIUM_BAIT', ${EconomyConfig.PRICE_PREMIUM_BAIT}, 'Boosts cat discovery and higher rarity odds.')"
            )

            db.execSQL("INSERT INTO InventoryItem (item_id, store_item_id, owned_quantity) VALUES (1, 1, 0)")
            db.execSQL("INSERT INTO InventoryItem (item_id, store_item_id, owned_quantity) VALUES (2, 2, 0)")
            db.execSQL("INSERT INTO InventoryItem (item_id, store_item_id, owned_quantity) VALUES (3, 3, 0)")

            // 5. Seed singleton Wallet with enough Fish Coins to buy 1 Premium Bait
            db.execSQL(
                "INSERT INTO Wallet (wallet_id, fish_coin_balance) VALUES (1, ${EconomyConfig.STARTER_FISH_COINS})"
            )
        }
    }
}
