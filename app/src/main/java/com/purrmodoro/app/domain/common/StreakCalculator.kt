package com.purrmodoro.app.domain.common

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Pure-Kotlin local-date streak calculation using kotlinx-datetime.
 * Supports mid-day grace (yesterday counts if today has no completed session yet),
 * deduplicates same-day entries, and ignores future dates after clock rollback.
 */
object StreakCalculator {
    fun calculateLocalDateStreak(
        completedDates: List<String>,
        todayIsoDate: String
    ): Int {
        val today = parseIsoDate(todayIsoDate) ?: return 0
        val validDates = completedDates
            .mapNotNull(::parseIsoDate)
            .filter { it <= today }
            .toSet()

        val oneDay = DatePeriod(days = 1)
        val yesterday = today.minus(oneDay)
        var cursor = when {
            today in validDates -> today
            yesterday in validDates -> yesterday
            else -> return 0
        }

        var streak = 0
        while (cursor in validDates) {
            streak += 1
            cursor = cursor.minus(oneDay)
        }
        return streak
    }

    private fun parseIsoDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()
}
