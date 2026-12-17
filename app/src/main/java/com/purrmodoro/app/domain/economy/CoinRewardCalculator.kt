package com.purrmodoro.app.domain.economy

import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SessionOutcomeStatus

/**
 * Pure-Kotlin calculator for Fish Coin rewards earned from Pomodoro sessions.
 *
 * Rules (FR-001, FR-002):
 * - Awards 1 Fish Coin per completed Focus minute (`actualDurationSeconds / 60`)
 *   ONLY when `mode == FOCUS` and `outcome == COMPLETED`.
 * - Awards 0 Fish Coins for `CANCEL`, `GIVEN_UP`, `SKIPPED`, and `BREAK` sessions.
 */
class CoinRewardCalculator {

    fun calculateFocusCoins(
        mode: SessionMode,
        outcome: SessionOutcomeStatus,
        actualDurationSeconds: Int
    ): Int {
        if (mode != SessionMode.FOCUS || outcome != SessionOutcomeStatus.COMPLETED) {
            return 0
        }
        if (actualDurationSeconds <= 0) {
            return 0
        }
        val completedMinutes = actualDurationSeconds / 60
        return completedMinutes * EconomyConfig.FISH_COINS_PER_FOCUS_MINUTE
    }
}
