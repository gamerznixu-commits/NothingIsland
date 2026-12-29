package com.example

import android.app.Application
import com.example.data.InstalledAppsRepository
import com.example.data.SettingsRepository

class AppContainer(application: Application) {
    val settingsRepository = SettingsRepository(application.applicationContext)
    val installedAppsRepository = InstalledAppsRepository(application.applicationContext)
}

class NothingIslandApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
