package com.purrmodoro.app.domain.tasks

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

interface LocalDateResolver {
    fun toLocalDateString(epochMs: Long): String
    fun endOfLocalDayEpochMs(year: Int, monthNumber: Int, dayOfMonth: Int): Long
    fun atLocalTimeEpochMs(
        year: Int,
        monthNumber: Int,
        dayOfMonth: Int,
        hour: Int,
        minute: Int
    ): Long
}

class KotlinxLocalDateResolver(
    private val timeZoneProvider: () -> TimeZone = { TimeZone.currentSystemDefault() }
) : LocalDateResolver {

    constructor(timeZone: TimeZone) : this({ timeZone })

    override fun toLocalDateString(epochMs: Long): String {
        val localDate = Instant.fromEpochMilliseconds(epochMs)
            .toLocalDateTime(timeZoneProvider())
            .date
        return localDate.toString()
    }

    override fun endOfLocalDayEpochMs(year: Int, monthNumber: Int, dayOfMonth: Int): Long {
        return LocalDateTime(
            year = year,
            monthNumber = monthNumber,
            dayOfMonth = dayOfMonth,
            hour = 23,
            minute = 59,
            second = 59,
            nanosecond = 999_000_000
        ).toInstant(timeZoneProvider()).toEpochMilliseconds()
    }

    override fun atLocalTimeEpochMs(
        year: Int,
        monthNumber: Int,
        dayOfMonth: Int,
        hour: Int,
        minute: Int
    ): Long {
        return LocalDateTime(
            year = year,
            monthNumber = monthNumber,
            dayOfMonth = dayOfMonth,
            hour = hour,
            minute = minute,
            second = 0,
            nanosecond = 0
        ).toInstant(timeZoneProvider()).toEpochMilliseconds()
    }
}
