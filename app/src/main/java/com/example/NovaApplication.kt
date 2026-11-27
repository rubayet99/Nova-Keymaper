package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.example.adb.AdbAutoActivator
import com.example.core.database.NovaDatabase
import com.example.core.database.NovaRepository
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.device.InstalledAppsRepository
import com.example.input.InputEngineCoordinator
import com.example.input.backends.AccessibilityGestureBackend
import com.example.input.backends.NativeInputMonitor
import com.example.input.backends.RootBackend
import com.example.input.backends.ShizukuBackend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

class AppContainer(application: Application) {
    val database: NovaDatabase by lazy { NovaDatabase.getInstance(application) }
    val repository: NovaRepository by lazy { NovaRepository(application, database) }
    val preferences: AppPreferencesRepository by lazy { AppPreferencesRepository(application) }
    val installedApps: InstalledAppsRepository by lazy { InstalledAppsRepository(application) }
    val adbActivator: AdbAutoActivator by lazy { AdbAutoActivator(application) }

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

    private val resumedActivities = AtomicInteger(0)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.inputEngine.start()

        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityResumed(activity: Activity) {
                    resumedActivities.incrementAndGet()
                    _isHostAppInForeground.value = true
                }

                override fun onActivityPaused(activity: Activity) {
                    val remaining = resumedActivities.decrementAndGet().coerceAtLeast(0)
                    resumedActivities.set(remaining)
                    if (remaining == 0) {
                        _isHostAppInForeground.value = false
                    }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityStarted(activity: Activity) = Unit
                override fun onActivityStopped(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    companion object {
        private val _isHostAppInForeground = MutableStateFlow(false)
        val isHostAppInForeground: StateFlow<Boolean> = _isHostAppInForeground.asStateFlow()
    }
}
