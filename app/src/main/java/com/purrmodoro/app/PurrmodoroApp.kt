package com.purrmodoro.app

import android.app.Application
import com.purrmodoro.app.core.di.AppContainer

class PurrmodoroApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
