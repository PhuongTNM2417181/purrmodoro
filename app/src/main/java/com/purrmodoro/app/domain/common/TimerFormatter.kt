package com.purrmodoro.app.domain.common

/**
 * Pure-Kotlin countdown duration formatter (MM:SS).
 */
object TimerFormatter {
    fun formatMillis(millis: Long): String {
        val totalSeconds = if (millis <= 0L) 0L else (millis + 999L) / 1_000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }
}
