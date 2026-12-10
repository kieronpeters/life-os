package com.lifeos.hub

import android.app.Application
import com.lifeos.hub.di.AppContainer

/**
 * Process-wide entry point. LifeOS keeps a single [AppContainer] so repositories,
 * the sync engine and the settings store are shared by every screen.
 */
class LifeOsApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.bootstrap()
    }
}
