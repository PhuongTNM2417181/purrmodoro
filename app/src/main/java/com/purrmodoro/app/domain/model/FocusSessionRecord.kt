package com.purrmodoro.app.domain.model

/**
 * Platform-agnostic projection of a persisted FocusSession row.
 * Contains zero Room, Android, or java.time types for KMP/iOS readiness.
 */
data class FocusSessionRecord(
    val sessionId: Long,
    val taskId: Long?,
    val mode: String,
    val outcomeStatus: String,
    val actualDurationSec: Int,
    val startTimeEpochMs: Long,
    val endTimeEpochMs: Long,
    val localDate: String,
    val fishCoinsEarned: Int,
    val taskTitleSnapshot: String? = null
)
