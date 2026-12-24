package com.purrmodoro.app.data.repository

import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.domain.economy.DebugDemoSeeder
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Room-backed implementation of [DebugDemoSeeder].
 * Respects all foreign keys and SQLite triggers in [PurrmodoroDatabase].
 */
class RoomDebugDemoSeeder(
    private val database: PurrmodoroDatabase,
    private val clockProvider: ClockProvider,
    private val localDateResolver: LocalDateResolver
) : DebugDemoSeeder {

    override suspend fun seedDemoData() {
        val nowEpochMs = clockProvider.nowEpochMs()
        val today = LocalDate.parse(localDateResolver.toLocalDateString(nowEpochMs))

        database.withTransaction {
            val db = database.openHelper.writableDatabase
            clearMutableTables(db)

            // 1. Wallet & Store Inventory
            db.execSQL("UPDATE Wallet SET fish_coin_balance = 260 WHERE wallet_id = 1")
            db.execSQL("UPDATE InventoryItem SET owned_quantity = 2 WHERE item_id = 1") // Cat Food
            db.execSQL("UPDATE InventoryItem SET owned_quantity = 2 WHERE item_id = 2") // Normal Bait
            db.execSQL("UPDATE InventoryItem SET owned_quantity = 2 WHERE item_id = 3") // Premium Bait

            // 2. OwnedCats & CafeSlots
            // Mochi (BASIC) healthy in Slot 1; Matcha (EPIC) sick & locked in Slot 2;
            // Yuzu (LEGENDARY) intentionally locked so Gacha unlock can be demoed live.
            val unlockedOldMs = epochAt(today.minus(14, DateTimeUnit.DAY), 9, 0)
            val unlockedMatchaMs = epochAt(today.minus(5, DateTimeUnit.DAY), 15, 20)
            db.execSQL(
                "INSERT INTO OwnedCat (owned_cat_id, cat_id, health_status, health_point, unlocked_time) " +
                    "VALUES (1, 1, 'HEALTHY', ${EconomyConfig.MAX_CAT_HP}, $unlockedOldMs)"
            )
            db.execSQL(
                "INSERT INTO OwnedCat (owned_cat_id, cat_id, health_status, health_point, unlocked_time) " +
                    "VALUES (2, 2, 'HEALTHY', ${EconomyConfig.MAX_CAT_HP}, $unlockedMatchaMs)"
            )
            // Place while HEALTHY first to satisfy trg_cafe_slot_prevent_place_sick_cat
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = 1, status = 'IDLE' WHERE slot_number = 1")
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = 2, status = 'SICK' WHERE slot_number = 2")
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = NULL, status = 'EMPTY' WHERE slot_number = 3")
            // Now mark Matcha SICK so she stays locked in Slot 2 until cured with Cat Food
            db.execSQL("UPDATE OwnedCat SET health_status = 'SICK', health_point = 0 WHERE owned_cat_id = 2")

            // 3. Tags (cozy palette)
            db.execSQL("INSERT INTO Tag (tag_id, tag_name, custom_color) VALUES (1, 'Capstone', '#C86D73')")
            db.execSQL("INSERT INTO Tag (tag_id, tag_name, custom_color) VALUES (2, 'Study', '#5B7A5E')")
            db.execSQL("INSERT INTO Tag (tag_id, tag_name, custom_color) VALUES (3, 'Research', '#C28E36')")
            db.execSQL("INSERT INTO Tag (tag_id, tag_name, custom_color) VALUES (4, 'Personal', '#6D7FA3')")

            // 4. Tasks covering Active (bonus-ready & fresh), Overdue, and Completed (bonus claimed)
            val createdWeekAgo = epochAt(today.minus(7, DateTimeUnit.DAY), 9, 0)
            val createdThreeDaysAgo = epochAt(today.minus(3, DateTimeUnit.DAY), 10, 0)
            val createdYesterday = epochAt(today.minus(1, DateTimeUnit.DAY), 8, 30)
            val yesterdayIso = today.minus(1, DateTimeUnit.DAY).toString()

            val tomorrowEndMs = endOfDay(today.plus(1, DateTimeUnit.DAY))
            val yesterdayEndMs = endOfDay(today.minus(1, DateTimeUnit.DAY))
            val inTwoDaysEndMs = endOfDay(today.plus(2, DateTimeUnit.DAY))
            val completedTwoDaysAgoMs = epochAt(today.minus(2, DateTimeUnit.DAY), 11, 30)
            val completedYesterdayMs = epochAt(today.minus(1, DateTimeUnit.DAY), 16, 15)
            val twoDaysAgoIso = today.minus(2, DateTimeUnit.DAY).toString()

            // Task 1: ACTIVE + 50m focused -> tick Done during demo to claim +20 Fish Coins!
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (1, 1, 'Prepare capstone defense slides', 'HIGH', $tomorrowEndMs, 'ACTIVE', 50, 0, NULL, $createdWeekAgo, NULL)"
            )
            // Task 2: OVERDUE (deadline yesterday, still ACTIVE)
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (2, 1, 'Submit database ERD report', 'HIGH', $yesterdayEndMs, 'ACTIVE', 25, 0, NULL, $createdWeekAgo, NULL)"
            )
            // Task 3: Fresh ACTIVE (0m focused -> demo Focus link or anti-farm 0-coin completion)
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (3, 2, 'Rehearse 5-minute live demo', 'MEDIUM', $inTwoDaysEndMs, 'ACTIVE', 0, 0, NULL, $createdYesterday, NULL)"
            )
            // Task 4: Low priority, no deadline
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (4, 4, 'Organize itch.io asset credits', 'LOW', NULL, 'ACTIVE', 0, 0, NULL, $createdYesterday, NULL)"
            )
            // Task 5: COMPLETED 2 days ago with bonus claimed
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (5, 3, 'Verify Room SQLite triggers', 'HIGH', NULL, 'COMPLETED', 50, 1, '$twoDaysAgoIso', $createdThreeDaysAgo, $completedTwoDaysAgoMs)"
            )
            // Task 6: COMPLETED yesterday with bonus claimed
            db.execSQL(
                "INSERT INTO Task (task_id, tag_id, title, priority, deadline, status, total_focused_minutes, " +
                    "completion_bonus_claimed_status, bonus_claimed_date, created_time, completed_time) " +
                    "VALUES (6, 2, 'Audit KMP domain boundaries', 'MEDIUM', NULL, 'COMPLETED', 25, 1, '$yesterdayIso', $createdThreeDaysAgo, $completedYesterdayMs)"
            )

            // 5. FocusSessions across past 21 days (NO sessions on today / daysAgo = 0 so live demo
            // sessions always appear first in Recent Sessions and grow today's bar from 0m).
            // Consecutive daysAgo = 1..4 keeps a 4-day streak via mid-day grace.
            insertSession(db, today, 1, 9, 15, 50, taskId = 1, itemId = 3, catId = 2, snapshot = "Prepare capstone defense slides")
            insertSession(db, today, 1, 15, 30, 25, taskId = 6, itemId = null, catId = 1, snapshot = "Audit KMP domain boundaries")

            insertSession(db, today, 2, 10, 30, 50, taskId = 5, itemId = 2, catId = 1, snapshot = "Verify Room SQLite triggers")
            insertSession(db, today, 2, 14, 0, 45, taskId = null, itemId = 2, catId = 1, snapshot = "Sprint 3 UI Polish") // Deleted task snapshot
            insertSession(db, today, 2, 19, 20, 30, taskId = null, itemId = null, catId = 1, snapshot = null) // Free Focus

            insertSession(db, today, 3, 11, 0, 25, taskId = 2, itemId = null, catId = 1, snapshot = "Submit database ERD report")
            insertSession(
                db = db,
                today = today,
                daysAgo = 3,
                hour = 16,
                minute = 10,
                minutes = 25,
                taskId = null,
                itemId = null,
                catId = 2,
                snapshot = null,
                outcome = "GAVE_UP",
                actualSecOverride = 420,
                coinsOverride = 0
            )

            insertSession(db, today, 4, 10, 0, 60, taskId = null, itemId = 3, catId = 1, snapshot = null) // Free Focus
            insertSession(db, today, 4, 14, 40, 25, taskId = 1, itemId = null, catId = 1, snapshot = "Prepare capstone defense slides")

            // daysAgo = 5 intentionally empty to create a natural valley in the 7d chart
            insertSession(db, today, 6, 16, 0, 35, taskId = 5, itemId = 2, catId = 1, snapshot = "Verify Room SQLite triggers")

            // Earlier sessions for 30d Month chart richness
            insertSession(db, today, 9, 9, 30, 45, taskId = null, itemId = null, catId = 1, snapshot = null)
            insertSession(db, today, 12, 13, 15, 75, taskId = null, itemId = 2, catId = 1, snapshot = "Literature Review")
            insertSession(db, today, 16, 10, 20, 50, taskId = null, itemId = null, catId = 1, snapshot = null)
            insertSession(db, today, 21, 15, 0, 90, taskId = null, itemId = 3, catId = 1, snapshot = "Architecture Blueprint")
        }
        database.invalidationTracker.refreshVersionsAsync()
    }

    override suspend fun resetToFreshState() {
        val nowEpochMs = clockProvider.nowEpochMs()
        database.withTransaction {
            val db = database.openHelper.writableDatabase
            clearMutableTables(db)

            db.execSQL("UPDATE Wallet SET fish_coin_balance = ${EconomyConfig.STARTER_FISH_COINS} WHERE wallet_id = 1")
            db.execSQL("UPDATE InventoryItem SET owned_quantity = 0 WHERE item_id IN (1, 2, 3)")
            db.execSQL(
                "INSERT INTO OwnedCat (owned_cat_id, cat_id, health_status, health_point, unlocked_time) " +
                    "VALUES (1, 1, 'HEALTHY', ${EconomyConfig.MAX_CAT_HP}, $nowEpochMs)"
            )
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = 1, status = 'IDLE' WHERE slot_number = 1")
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = NULL, status = 'EMPTY' WHERE slot_number = 2")
            db.execSQL("UPDATE CafeSlot SET owned_cat_id = NULL, status = 'EMPTY' WHERE slot_number = 3")
        }
        database.invalidationTracker.refreshVersionsAsync()
    }

    private fun clearMutableTables(db: SupportSQLiteDatabase) {
        // Heal cats first so trg_cafe_slot_prevent_remove_sick_cat allows clearing CafeSlot
        db.execSQL("UPDATE OwnedCat SET health_status = 'HEALTHY', health_point = ${EconomyConfig.MAX_CAT_HP}")
        db.execSQL("UPDATE CafeSlot SET owned_cat_id = NULL, status = 'EMPTY'")
        db.execSQL("DELETE FROM FocusSession")
        db.execSQL("DELETE FROM Task")
        db.execSQL("DELETE FROM Tag")
        db.execSQL("DELETE FROM OwnedCat")
    }

    private fun insertSession(
        db: SupportSQLiteDatabase,
        today: LocalDate,
        daysAgo: Int,
        hour: Int,
        minute: Int,
        minutes: Int,
        taskId: Long?,
        itemId: Long?,
        catId: Int?,
        snapshot: String?,
        outcome: String = "COMPLETED",
        actualSecOverride: Int? = null,
        coinsOverride: Int? = null
    ) {
        val date = today.minus(daysAgo, DateTimeUnit.DAY)
        val startMs = epochAt(date, hour, minute)
        val plannedSec = minutes * 60
        val actualSec = actualSecOverride ?: plannedSec
        val endMs = startMs + actualSec * 1_000L
        val coins = coinsOverride ?: (minutes * EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE)

        db.execSQL(
            "INSERT INTO FocusSession (task_id, item_id, cat_id, mode, outcome_status, " +
                "planned_duration, actual_duration, start_time, end_time, local_date, fish_coins_earned, task_title_snapshot) " +
                "VALUES (?, ?, ?, 'FOCUS', ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(
                taskId,
                itemId,
                catId,
                outcome,
                plannedSec,
                actualSec,
                startMs,
                endMs,
                date.toString(),
                coins,
                snapshot
            )
        )
    }

    private fun epochAt(date: LocalDate, hour: Int, minute: Int): Long {
        return localDateResolver.atLocalTimeEpochMs(
            year = date.year,
            monthNumber = date.monthNumber,
            dayOfMonth = date.dayOfMonth,
            hour = hour,
            minute = minute
        )
    }

    private fun endOfDay(date: LocalDate): Long {
        return localDateResolver.endOfLocalDayEpochMs(
            year = date.year,
            monthNumber = date.monthNumber,
            dayOfMonth = date.dayOfMonth
        )
    }
}
