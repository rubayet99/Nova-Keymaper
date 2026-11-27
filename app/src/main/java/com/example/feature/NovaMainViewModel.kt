package com.example.feature

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.adb.AdbAutoActivator
import com.example.adb.AdbDiscoveredPorts
import com.example.adb.DaemonActivationState
import com.example.adb.PairingResult
import com.example.core.database.NovaRepository
import com.example.core.datastore.ActivationMode
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.datastore.CrosshairConfig
import com.example.core.datastore.FpsViewConfig
import com.example.core.datastore.HudProConfig
import com.example.core.datastore.MouseCursorStyle
import com.example.core.datastore.PointerProConfig
import com.example.core.datastore.SmartModeConfig
import com.example.core.designsystem.AppLanguage
import com.example.core.device.InstalledAppsRepository
import com.example.core.device.SystemChecksSnapshot
import com.example.core.device.SystemSettingsInspector
import com.example.core.model.CalibrationSnapshot
import com.example.core.model.GameInfo
import com.example.core.model.KeymapProfile
import com.example.core.model.ObservedKeyEvent
import com.example.core.model.ObservedMouseEvent
import com.example.core.model.OfficialKeymapTemplates
import com.example.core.serialization.ProfileJsonCodec
import com.example.feature.diagnostics.DiagnosticsReportBuilder
import com.example.input.InputEngineCoordinator
import com.example.input.InputEngineSnapshot
import com.example.input.api.DispatchResult
import com.example.input.api.MappedAction
import com.example.service.accessibility.GestureDispatchRecord
import com.example.service.accessibility.NovaAccessibilityService
import com.example.service.overlay.FloatingToolbarService
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class GameSortMode(val label: String) {
    GAMES_FIRST("Games First"),
    NAME_ASC("Name (A-Z)"),
    PROFILES_DESC("Most Profiles"),
}

data class GamesUiState(
    val apps: List<GameInfo> = emptyList(),
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val gamesOnly: Boolean = false,
    val sortMode: GameSortMode = GameSortMode.GAMES_FIRST,
    val manualLookupMessage: String? = null,
)

class NovaMainViewModel(
    private val appContext: Context,
    private val repository: NovaRepository,
    private val preferencesRepo: AppPreferencesRepository,
    private val installedAppsRepo: InstalledAppsRepository,
    val inputEngine: InputEngineCoordinator,
    val adbActivator: AdbAutoActivator,
) : ViewModel() {

    val adbActivationState: StateFlow<DaemonActivationState> = adbActivator.state
    val discoveredAdbPorts: StateFlow<AdbDiscoveredPorts> = adbActivator.mdnsDiscovery.discovered

    val preferences: StateFlow<AppPreferences> = preferencesRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences(),
    )

    val profiles: StateFlow<List<KeymapProfile>> = repository.allProfiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val officialTemplates: List<KeymapProfile> = OfficialKeymapTemplates.allTemplates()

    val engineSnapshot: StateFlow<InputEngineSnapshot> = inputEngine.snapshot
    val lastHotplugEvent: StateFlow<String> = inputEngine.lastHotplugEvent
    val accessibilityConnected: StateFlow<Boolean> = NovaAccessibilityService.isConnected
    val lastAccessibilityGesture: StateFlow<GestureDispatchRecord?> = NovaAccessibilityService.lastGesture
    val toolbarRunning: StateFlow<Boolean> = FloatingToolbarService.isRunning
    val toolbarPaused: StateFlow<Boolean> = FloatingToolbarService.isMappingPaused

    private val _systemChecks = MutableStateFlow(SystemSettingsInspector.inspect(appContext))
    val systemChecks: StateFlow<SystemChecksSnapshot> = _systemChecks.asStateFlow()

    val activeProfile: StateFlow<KeymapProfile?> = combine(profiles, preferences) { list, prefs ->
        val id = prefs.activeProfileId
        list.firstOrNull { it.profileId == id } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )

    private val _rawApps = MutableStateFlow<List<GameInfo>>(emptyList())
    private val _appsLoading = MutableStateFlow(true)
    private val _searchQuery = MutableStateFlow("")
    private val _gamesOnly = MutableStateFlow(false)
    private val _sortMode = MutableStateFlow(GameSortMode.GAMES_FIRST)
    private val _manualLookupMsg = MutableStateFlow<String?>(null)

    val myAddedGames: StateFlow<List<GameInfo>> = combine(_rawApps, preferences, profiles) { apps, prefs, allProfiles ->
        val profileByPkg = allProfiles.groupBy { it.gamePackageName }
        apps.filter { it.packageName in prefs.addedGamePackages }
            .map { app ->
                val pList = profileByPkg[app.packageName].orEmpty()
                app.copy(
                    profileCount = pList.size,
                    lastEditedAt = pList.maxByOrNull { it.updatedAt }?.updatedAt,
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val gamesUiState: StateFlow<GamesUiState> = combine(
        _rawApps,
        profiles,
        _appsLoading,
        _searchQuery,
        _gamesOnly,
        _sortMode,
        _manualLookupMsg,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val apps = values[0] as List<GameInfo>
        @Suppress("UNCHECKED_CAST")
        val allProfiles = values[1] as List<KeymapProfile>
        val loading = values[2] as Boolean
        val query = values[3] as String
        val gamesOnly = values[4] as Boolean
        val sortMode = values[5] as GameSortMode
        val lookupMsg = values[6] as String?

        val profileByPkg = allProfiles.groupBy { it.gamePackageName }
        val enriched = apps.map { app ->
            val pList = profileByPkg[app.packageName].orEmpty()
            app.copy(
                profileCount = pList.size,
                lastEditedAt = pList.maxByOrNull { it.updatedAt }?.updatedAt,
            )
        }
        val filtered = enriched.filter { app ->
            (!gamesOnly || app.isGameCategory) &&
                (query.isBlank() ||
                    app.name.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
        val sorted = when (sortMode) {
            GameSortMode.GAMES_FIRST -> filtered.sortedWith(
                compareByDescending<GameInfo> { it.isGameCategory }
                    .thenByDescending { it.profileCount }
                    .thenBy { it.name.lowercase() },
            )
            GameSortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            GameSortMode.PROFILES_DESC -> filtered.sortedWith(
                compareByDescending<GameInfo> { it.profileCount }.thenBy { it.name.lowercase() },
            )
        }
        GamesUiState(
            apps = sorted,
            isLoading = loading,
            searchQuery = query,
            gamesOnly = gamesOnly,
            sortMode = sortMode,
            manualLookupMessage = lookupMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GamesUiState(),
    )

    // Bounded focused-window event logs for Hardware Keyboard & Mouse tests
    private val _observedKeys = MutableStateFlow<List<ObservedKeyEvent>>(emptyList())
    val observedKeys: StateFlow<List<ObservedKeyEvent>> = _observedKeys.asStateFlow()

    private val _pressedKeyCodes = MutableStateFlow<Set<Int>>(emptySet())
    val pressedKeyCodes: StateFlow<Set<Int>> = _pressedKeyCodes.asStateFlow()

    private val _observedMouseEvents = MutableStateFlow<List<ObservedMouseEvent>>(emptyList())
    val observedMouseEvents: StateFlow<List<ObservedMouseEvent>> = _observedMouseEvents.asStateFlow()

    private val _gestureTestLog = MutableStateFlow<List<String>>(emptyList())
    val gestureTestLog: StateFlow<List<String>> = _gestureTestLog.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshSystemState()
        refreshInstalledApps()
    }

    fun refreshSystemState() {
        viewModelScope.launch {
            _systemChecks.value = SystemSettingsInspector.inspect(appContext)
            adbActivator.refreshStatus()
            val snap = inputEngine.refreshAll()
            snap.connectedDevices.filter { it.isExternal }.forEach { dev ->
                repository.recordDeviceSnapshot(dev)
            }
        }
    }

    fun activateOneClick(manualPort: Int? = null) {
        viewModelScope.launch {
            val ok = adbActivator.activateOneClick(manualConnectPort = manualPort)
            if (ok) {
                val active = activeProfile.value
                if (active != null) {
                    pushProfileToDaemon(active)
                }
                _statusBanner.value = "UID 2000 Input Daemon activated! Ready to play."
            } else {
                _statusBanner.value = adbActivator.state.value.lastError
                    ?: "Could not activate daemon. Check Wireless Debugging."
            }
            refreshSystemState()
        }
    }

    fun pairWirelessAdb(code: String, manualPort: Int? = null) {
        viewModelScope.launch {
            when (val res = adbActivator.pairOnce(pairingCode = code, manualPort = manualPort)) {
                is PairingResult.Success -> {
                    _statusBanner.value = "Paired permanently (RSA ${res.fingerprint}). Running 1-click activate..."
                    adbActivator.activateOneClick()
                    refreshSystemState()
                }
                is PairingResult.Failure -> {
                    _statusBanner.value = res.reason
                }
            }
        }
    }

    fun postInlinePairingNotification(): Boolean {
        val posted = adbActivator.pairingManager.showPairingNotification()
        _statusBanner.value = if (posted) {
            "Pairing notification posted! Open Developer Options and enter the 6-digit code in the notification."
        } else {
            "Grant Notification permission first to use Inline Notification Pairing."
        }
        return posted
    }

    fun startAdbPortScanner() = adbActivator.startPortScanner()
    fun stopAdbPortScanner() = adbActivator.stopPortScanner()

    fun stopUid2000Daemon() {
        viewModelScope.launch {
            adbActivator.stopDaemon()
            _statusBanner.value = "UID 2000 Daemon stopped."
            refreshSystemState()
        }
    }

    fun revokeAdbKeys() {
        adbActivator.revokeKeys()
        _statusBanner.value = "Persisted RSA keys revoked & regenerated."
    }

    fun toggleDaemonPointerLock() {
        viewModelScope.launch {
            val locked = adbActivator.daemonClient.togglePointerLock()
            _statusBanner.value = if (locked) "FPS Pointer Lock ENABLED" else "Pointer Lock disabled (Cursor Mode)"
            adbActivator.refreshStatus()
        }
    }

    private suspend fun pushProfileToDaemon(profile: KeymapProfile) {
        val dm = appContext.resources.displayMetrics
        val prefs = preferences.value
        adbActivator.daemonClient.pushProfile(
            profile = profile,
            screenWidthPx = dm.widthPixels,
            screenHeightPx = dm.heightPixels,
            fpsConfig = prefs.fpsView,
            pointerPro = prefs.pointerPro,
        )
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _appsLoading.value = true
            _rawApps.value = installedAppsRepo.loadLaunchableApps()
            _appsLoading.value = false
        }
    }

    fun addGameToLibrary(packageName: String, gameName: String) {
        viewModelScope.launch {
            preferencesRepo.addGamePackage(packageName)
            repository.upsertGameCache(packageName, gameName)
            _statusBanner.value = "Added $gameName to My Games."
        }
    }

    fun removeGameFromLibrary(packageName: String, gameName: String) {
        viewModelScope.launch {
            preferencesRepo.removeGamePackage(packageName)
            _statusBanner.value = "Removed $gameName from My Games."
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setGamesOnly(only: Boolean) {
        _gamesOnly.value = only
    }

    fun setSortMode(mode: GameSortMode) {
        _sortMode.value = mode
    }

    fun addManualGameByPackage(packageName: String) {
        viewModelScope.launch {
            val found = installedAppsRepo.lookupPackageIfInstalled(packageName)
            if (found == null) {
                _manualLookupMsg.value =
                    "Package '$packageName' is not installed or not launchable/visible via Android Package Manager."
            } else {
                repository.upsertGameCache(found.packageName, found.name)
                preferencesRepo.addGamePackage(found.packageName)
                if (_rawApps.value.none { it.packageName == found.packageName }) {
                    _rawApps.value = listOf(found) + _rawApps.value
                }
                _manualLookupMsg.value = "Verified & added: ${found.name} (${found.packageName})."
            }
        }
    }

    fun clearManualLookupMessage() {
        _manualLookupMsg.value = null
    }

    fun launchGame(context: Context, packageName: String, gameName: String = "") {
        val snap = engineSnapshot.value
        val prefs = preferences.value
        val matchedProfile = profiles.value.firstOrNull { it.gamePackageName == packageName }
            ?: activeProfile.value
        val label = matchedProfile?.profileName ?: gameName.ifBlank { "Nova HUD" }
        val profileJson = matchedProfile?.let { ProfileJsonCodec.encode(it) }

        // Automatically trigger 1-click activation if paired & inactive, then push profile to daemon
        viewModelScope.launch {
            val actState = adbActivator.state.value
            if (!actState.daemonHealth.isAlive && actState.isPaired) {
                adbActivator.activateOneClick()
            }
            if (matchedProfile != null && adbActivator.state.value.daemonHealth.isAlive) {
                pushProfileToDaemon(matchedProfile)
                if (prefs.barrelRecoilSpeed > 0f) {
                    adbActivator.daemonClient.updateBarrelControl(
                        prefs.barrelRecoilSpeed,
                        prefs.barrelRecoilDelayMs.toLong(),
                    )
                }
            }
        }

        if (snap.overlayPermissionGranted) {
            val daemonLabel = if (adbActivator.state.value.daemonHealth.isAlive) "UID 2000" else snap.activeBackendState.name
            FloatingToolbarService.start(
                context = context,
                profileName = label,
                backendStatus = daemonLabel,
                crosshair = prefs.crosshair,
                smartModeEnabled = prefs.smartMode.enabled,
                showPerfOverlay = prefs.hudPro.showDeviceInfoMonitor || prefs.hudPro.showPerfOverlay,
                keepScreenOn = prefs.hudPro.keepScreenOn,
                profileJson = profileJson,
                overlayOpacity = prefs.toolbarOpacity,
                gameOnlyMode = prefs.gameOnlyOverlayMode,
                targetGamePackage = packageName,
                allowedGamePackages = prefs.addedGamePackages + packageName,
                barrelRecoilSpeed = prefs.barrelRecoilSpeed,
                barrelRecoilDelayMs = prefs.barrelRecoilDelayMs,
            )
        }
        val ok = installedAppsRepo.launchApp(packageName)
        if (!ok) {
            _lastError.value = "Could not launch package $packageName."
            _statusBanner.value = "Unable to launch $packageName. Confirm the app is still installed."
        }
    }

    fun createProfileForGame(
        profileName: String,
        gameName: String,
        gamePackageName: String,
        onCreated: (KeymapProfile) -> Unit = {},
    ) {
        viewModelScope.launch {
            val created = repository.createStarterProfile(profileName, gameName, gamePackageName)
            preferencesRepo.setActiveProfileId(created.profileId)
            _statusBanner.value = "Created profile '${created.profileName}'."
            onCreated(created)
        }
    }

    fun applyOfficialTemplate(
        template: KeymapProfile,
        gameName: String = template.gameName,
        gamePackageName: String = "",
        onApplied: (KeymapProfile) -> Unit = {},
    ) {
        viewModelScope.launch {
            val now = ProfileJsonCodec.nowIsoUtc()
            val copy = template.copy(
                profileId = "profile_${UUID.randomUUID().toString().take(8)}",
                profileName = template.profileName,
                gameName = gameName.ifBlank { template.gameName },
                gamePackageName = gamePackageName,
                createdAt = now,
                updatedAt = now,
            )
            repository.saveProfile(copy)
            preferencesRepo.setActiveProfileId(copy.profileId)
            _statusBanner.value = "Loaded '${copy.profileName}' (${copy.controls.size} components)."
            onApplied(copy)
        }
    }

    fun selectActiveProfile(profileId: String) {
        viewModelScope.launch {
            preferencesRepo.setActiveProfileId(profileId)
        }
    }

    fun duplicateProfile(profile: KeymapProfile) {
        viewModelScope.launch {
            val copy = repository.duplicateProfile(profile)
            preferencesRepo.setActiveProfileId(copy.profileId)
            _statusBanner.value = "Duplicated as '${copy.profileName}'."
        }
    }

    fun renameProfile(profileId: String, newName: String) {
        viewModelScope.launch {
            repository.renameProfile(profileId, newName)
            _statusBanner.value = "Profile renamed."
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
            _statusBanner.value = "Profile deleted (backup retained)."
        }
    }

    fun restoreLastBackup() {
        viewModelScope.launch {
            val restored = repository.restoreLastBackup()
            _statusBanner.value = if (restored != null) {
                preferencesRepo.setActiveProfileId(restored.profileId)
                "Restored backup '${restored.profileName}'."
            } else {
                "No valid profile backup found."
            }
        }
    }

    fun hasLastBackup(): Boolean = repository.hasLastBackup()

    // Focused-window Hardware Keyboard observation (bounded buffer)
    fun recordObservedKeyEvent(event: ObservedKeyEvent) {
        _observedKeys.value = (listOf(event) + _observedKeys.value).take(40)
        _pressedKeyCodes.value = if (event.action == "DOWN") {
            _pressedKeyCodes.value + event.keyCode
        } else {
            _pressedKeyCodes.value - event.keyCode
        }
    }

    fun clearObservedKeys() {
        _observedKeys.value = emptyList()
        _pressedKeyCodes.value = emptySet()
    }

    // Focused-window Mouse/Pointer observation (bounded buffer)
    fun recordObservedMouseEvent(event: ObservedMouseEvent) {
        _observedMouseEvents.value = (listOf(event) + _observedMouseEvents.value).take(35)
    }

    fun clearObservedMouseEvents() {
        _observedMouseEvents.value = emptyList()
    }

    // Controlled Accessibility Gesture Test
    fun runControlledTapTest(targetXPx: Float, targetYPx: Float) {
        viewModelScope.launch {
            val result = inputEngine.dispatchControlledTestAction(
                MappedAction.Tap(targetXPx, targetYPx, durationMs = 70L),
            )
            appendGestureResult(result)
            refreshSystemState()
        }
    }

    fun runControlledSwipeTest(startX: Float, startY: Float, endX: Float, endY: Float) {
        viewModelScope.launch {
            val result = inputEngine.dispatchControlledTestAction(
                MappedAction.Swipe(startX, startY, endX, endY, durationMs = 260L),
            )
            appendGestureResult(result)
            refreshSystemState()
        }
    }

    private fun appendGestureResult(result: DispatchResult) {
        val stamp = ProfileJsonCodec.nowIsoUtc().substringAfter('T').removeSuffix("Z")
        val entry = when (result) {
            is DispatchResult.Dispatched -> "[$stamp] COMPLETED: ${result.detail}"
            is DispatchResult.Cancelled -> "[$stamp] CANCELLED: ${result.detail}"
            is DispatchResult.Unsupported -> "[$stamp] UNSUPPORTED: ${result.reason}"
            is DispatchResult.Failed -> "[$stamp] FAILED: ${result.error}"
        }
        _gestureTestLog.value = (listOf(entry) + _gestureTestLog.value).take(20)
    }

    // Floating Toolbar overlay control
    fun toggleFloatingToolbar(context: Context, enable: Boolean) {
        if (enable) {
            val snap = engineSnapshot.value
            val prefs = preferences.value
            if (!snap.overlayPermissionGranted) {
                _statusBanner.value = "Overlay permission is required before starting the Floating Toolbar."
                return
            }
            val profileLabel = activeProfile.value?.profileName ?: "Nova HUD"
            val profileJson = activeProfile.value?.let { ProfileJsonCodec.encode(it) }
            FloatingToolbarService.start(
                context = context,
                profileName = profileLabel,
                backendStatus = if (adbActivator.state.value.daemonHealth.isAlive) "UID 2000" else snap.activeBackendState.name,
                crosshair = prefs.crosshair,
                smartModeEnabled = prefs.smartMode.enabled,
                showPerfOverlay = prefs.hudPro.showDeviceInfoMonitor || prefs.hudPro.showPerfOverlay,
                keepScreenOn = prefs.hudPro.keepScreenOn,
                profileJson = profileJson,
                overlayOpacity = prefs.toolbarOpacity,
                gameOnlyMode = prefs.gameOnlyOverlayMode,
                allowedGamePackages = prefs.addedGamePackages,
                barrelRecoilSpeed = prefs.barrelRecoilSpeed,
                barrelRecoilDelayMs = prefs.barrelRecoilDelayMs,
            )
            if (prefs.gameOnlyOverlayMode) {
                _statusBanner.value = "Floating HUD armed — will appear automatically when you open a game."
            }
        } else {
            FloatingToolbarService.stop(context)
        }
    }

    fun applyCrosshairToOverlay(context: Context, config: CrosshairConfig) {
        val snap = engineSnapshot.value
        if (!snap.overlayPermissionGranted) {
            _statusBanner.value = "Grant Overlay Window permission to display floating crosshair."
            return
        }
        val prefs = preferences.value
        val profileLabel = activeProfile.value?.profileName ?: "Nova HUD"
        FloatingToolbarService.start(
            context = context,
            profileName = profileLabel,
            backendStatus = snap.activeBackendState.name,
            crosshair = config,
            smartModeEnabled = prefs.smartMode.enabled,
            showPerfOverlay = prefs.hudPro.showDeviceInfoMonitor || prefs.hudPro.showPerfOverlay,
            keepScreenOn = prefs.hudPro.keepScreenOn,
            gameOnlyMode = prefs.gameOnlyOverlayMode,
            allowedGamePackages = prefs.addedGamePackages,
            barrelRecoilSpeed = prefs.barrelRecoilSpeed,
            barrelRecoilDelayMs = prefs.barrelRecoilDelayMs,
        )
    }

    // Preferences
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { preferencesRepo.setLanguage(lang) }
    fun setActivationMode(mode: ActivationMode) = viewModelScope.launch {
        preferencesRepo.setActivationMode(mode)
        _statusBanner.value = "Activation mode set to ${mode.label}."
    }
    fun setTouchCompatibleMode(enabled: Boolean) = viewModelScope.launch {
        preferencesRepo.setTouchCompatibleMode(enabled)
    }
    fun setGameOnlyOverlayMode(enabled: Boolean) = viewModelScope.launch {
        preferencesRepo.setGameOnlyOverlayMode(enabled)
        _statusBanner.value = if (enabled) {
            "Game-Only Overlay ON — floating icon appears only inside games."
        } else {
            "Game-Only Overlay OFF — floating icon stays visible everywhere."
        }
    }
    fun setBarrelControl(speedPxPerSec: Float, delayMs: Int) = viewModelScope.launch {
        preferencesRepo.setBarrelControl(speedPxPerSec, delayMs)
        adbActivator.daemonClient.updateBarrelControl(speedPxPerSec, delayMs.toLong())
    }
    fun setMouseCursor(style: MouseCursorStyle, scale: Float) = viewModelScope.launch {
        preferencesRepo.setMouseCursor(style, scale)
        _statusBanner.value = "Mouse cursor updated: ${style.label}."
    }
    fun updateCrosshairConfig(config: CrosshairConfig) = viewModelScope.launch {
        preferencesRepo.updateCrosshairConfig(config)
    }
    fun updateSmartModeConfig(config: SmartModeConfig) = viewModelScope.launch {
        preferencesRepo.updateSmartModeConfig(config)
    }
    fun updatePointerProConfig(config: PointerProConfig) = viewModelScope.launch {
        preferencesRepo.updatePointerProConfig(config)
    }
    fun updateHudProConfig(config: HudProConfig) = viewModelScope.launch {
        preferencesRepo.updateHudProConfig(config)
    }
    fun updateFpsViewConfig(config: FpsViewConfig) = viewModelScope.launch {
        preferencesRepo.updateFpsViewConfig(config)
    }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { preferencesRepo.setHapticsEnabled(enabled) }
    fun setSound(enabled: Boolean) = viewModelScope.launch { preferencesRepo.setSoundEnabled(enabled) }
    fun setDefaultSensitivity(x: Float, y: Float, smoothing: Float) =
        viewModelScope.launch { preferencesRepo.setDefaultSensitivity(x, y, smoothing) }
    fun setSnapToGridDefault(enabled: Boolean) =
        viewModelScope.launch { preferencesRepo.setSnapToGridDefault(enabled) }
    fun setToolbarOpacity(opacity: Float) =
        viewModelScope.launch { preferencesRepo.setToolbarOpacity(opacity) }
    fun resetAllSettings() = viewModelScope.launch {
        preferencesRepo.resetAllSettings()
        _statusBanner.value = "All app settings reset to defaults."
    }

    fun saveCalibration(snapshot: CalibrationSnapshot) {
        viewModelScope.launch {
            preferencesRepo.saveCalibration(snapshot.copy(calibratedAtIso = ProfileJsonCodec.nowIsoUtc()))
            _statusBanner.value = "Calibration metadata saved (${snapshot.widthPx}x${snapshot.heightPx})."
        }
    }

    fun buildSanitizedDiagnosticsJson(context: Context): String =
        DiagnosticsReportBuilder.buildSanitizedReportJson(
            context = context,
            snapshot = engineSnapshot.value,
            savedProfileCount = profiles.value.size,
            lastError = _lastError.value,
        )

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    class Factory(
        private val context: Context,
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NovaMainViewModel(
                appContext = context.applicationContext,
                repository = container.repository,
                preferencesRepo = container.preferences,
                installedAppsRepo = container.installedApps,
                inputEngine = container.inputEngine,
                adbActivator = container.adbActivator,
            ) as T
    }
}
