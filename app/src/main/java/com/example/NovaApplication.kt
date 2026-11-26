package com.example

import android.app.Application
import com.example.core.database.NovaDatabase
import com.example.core.database.NovaRepository
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.device.InstalledAppsRepository
import com.example.input.InputEngineCoordinator
import com.example.input.backends.AccessibilityGestureBackend
import com.example.input.backends.NativeInputMonitor
import com.example.input.backends.RootBackend
import com.example.input.backends.ShizukuBackend

class AppContainer(application: Application) {
    val database: NovaDatabase by lazy { NovaDatabase.getInstance(application) }
    val repository: NovaRepository by lazy { NovaRepository(application, database) }
    val preferences: AppPreferencesRepository by lazy { AppPreferencesRepository(application) }
    val installedApps: InstalledAppsRepository by lazy { InstalledAppsRepository(application) }

    val inputEngine: InputEngineCoordinator by lazy {
        InputEngineCoordinator(
            context = application,
            nativeMonitor = NativeInputMonitor(application),
            accessibilityBackend = AccessibilityGestureBackend(application),
            shizukuBackend = ShizukuBackend(application),
            rootBackend = RootBackend(),
        )
    }
}

class NovaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.inputEngine.start()
    }
}
