package com.purrmodoro.app.core.platform.android

import com.purrmodoro.app.core.platform.ClockProvider

class SystemClockProvider : ClockProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}
