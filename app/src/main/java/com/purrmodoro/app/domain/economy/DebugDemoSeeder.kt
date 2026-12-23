package com.purrmodoro.app.domain.economy

/**
 * Debug-only helper for populating or resetting representative demo data during
 * capstone walkthroughs and manual QA. Never exposed in release builds.
 */
interface DebugDemoSeeder {
    /**
     * Replaces local database records with a deterministic, trigger-safe demo dataset
     * covering Tasks (Active, Overdue, Completed, bonus-ready), Cafe (Healthy + Sick cats),
     * Inventory (Cat Food + Baits), and 7d/30d FocusSession history (Task, Free Focus,
     * and deleted-task snapshots).
     */
    suspend fun seedDemoData()

    /**
     * Resets local database tables back to the clean fresh-install starter state
     * (Mochi healthy in Slot 1, 150 Fish Coins, empty Bag/Tasks/Sessions).
     */
    suspend fun resetToFreshState()
}
