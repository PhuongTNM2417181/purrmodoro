package com.purrmodoro.app.core.platform

/**
 * Minimal platform-agnostic clock abstraction for KMP/iOS readiness.
 */
interface ClockProvider {
    fun nowEpochMs(): Long
}
