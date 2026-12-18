package com.purrmodoro.app.core.platform

/**
 * Platform-agnostic contract for driving a background countdown notification/service.
 */
interface BackgroundTimerDriver {
    fun start(endEpochMs: Long, sessionMode: String, taskTitle: String?)
    fun pause(remainingMs: Long, sessionMode: String, taskTitle: String?)
    fun resume(endEpochMs: Long, sessionMode: String, taskTitle: String?)
    fun stop()
}
