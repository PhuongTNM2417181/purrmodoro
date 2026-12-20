package com.purrmodoro.app.domain.common

/**
 * Pure-Kotlin countdown duration formatter (MM:SS).
 */
object TimerFormatter {
    fun formatMillis(millis: Long): String {
        val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }
}
