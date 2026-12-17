package com.purrmodoro.app

import com.purrmodoro.app.domain.economy.CoinRewardCalculator
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SessionOutcomeStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class CoinRewardCalculatorTest {

    private val calculator = CoinRewardCalculator()

    @Test
    fun completedFocusAwardsOneCoinPerMinuteAcrossValidDurations() {
        val cases = listOf(
            25 to 25,
            30 to 30,
            50 to 50,
            120 to 120,
            300 to 300
        )

        for ((minutes, expectedCoins) in cases) {
            val actual = calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = minutes * 60
            )
            assertEquals("Expected $expectedCoins coins for ${minutes}m FOCUS", expectedCoins, actual)
        }
    }

    @Test
    fun completedFocusTruncatesSubMinuteSeconds() {
        assertEquals(
            25,
            calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = 25 * 60 + 59
            )
        )
        assertEquals(
            0,
            calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = 59
            )
        )
        assertEquals(
            0,
            calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = 0
            )
        )
        assertEquals(
            0,
            calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = SessionOutcomeStatus.COMPLETED,
                actualDurationSeconds = -120
            )
        )
    }

    @Test
    fun nonCompletedFocusOutcomesAwardZeroCoins() {
        val nonCompleted = listOf(
            SessionOutcomeStatus.CANCEL,
            SessionOutcomeStatus.GIVEN_UP,
            SessionOutcomeStatus.SKIPPED
        )

        for (outcome in nonCompleted) {
            val coins = calculator.calculateFocusCoins(
                mode = SessionMode.FOCUS,
                outcome = outcome,
                actualDurationSeconds = 50 * 60
            )
            assertEquals("Expected 0 coins for FOCUS outcome $outcome", 0, coins)
        }
    }

    @Test
    fun breakSessionsAlwaysAwardZeroCoins() {
        for (outcome in SessionOutcomeStatus.entries) {
            val coins = calculator.calculateFocusCoins(
                mode = SessionMode.BREAK,
                outcome = outcome,
                actualDurationSeconds = 15 * 60
            )
            assertEquals("Expected 0 coins for BREAK outcome $outcome", 0, coins)
        }
    }
}
