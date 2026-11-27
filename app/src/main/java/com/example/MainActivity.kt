package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.designsystem.AppLanguage
import com.example.core.designsystem.BanglaNovaStrings
import com.example.core.designsystem.EnglishNovaStrings
import com.example.core.designsystem.LocalNovaStrings
import com.example.feature.NovaMainViewModel
import com.example.feature.activation.ActivationCenterScreen
import com.example.feature.activation.PermissionsManagementScreen
import com.example.feature.activation.WirelessActivationScreen
import com.example.feature.calibration.CalibrationScreen
import com.example.feature.devices.DevicesScreen
import com.example.feature.devices.GamepadTestScreen
import com.example.feature.devices.KeyboardTestScreen
import com.example.feature.devices.MouseTestScreen
import com.example.feature.diagnostics.DiagnosticsScreen
import com.example.feature.games.AddGameScreen
import com.example.feature.home.MainPageScreen
import com.example.feature.mapper.MappingEditorScreen
import com.example.feature.mapper.MappingEditorViewModel
import com.example.feature.more.MoreScreen
import com.example.feature.pro.CpsStatsScreen
import com.example.feature.pro.CrosshairStudioScreen
import com.example.feature.pro.ProPointerSettingsScreen
import com.example.feature.tools.ToolsHubScreen
import com.example.service.overlay.FloatingToolbarService
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaKeymapperTheme

object NovaRoutes {
    const val MAIN_PAGE = "home"
    const val TOOLS = "tools"
    const val MORE = "settings"
    const val ADD_GAME = "add_game"
    const val WIRELESS_TOOL = "wireless_tool"
    const val PERMISSIONS = "permissions"
    const val MAPPER = "mapper"
    const val DEVICES = "devices"
    const val ACTIVATION = "activation"
    const val KEYBOARD_TEST = "keyboard_test"
    const val MOUSE_TEST = "mouse_test"
    const val GAMEPAD_TEST = "gamepad_test"
    const val CROSSHAIR_STUDIO = "crosshair_studio"
    const val PRO_POINTER = "pro_pointer"
    const val CPS_STATS = "cps_stats"
    const val CALIBRATION = "calibration"
    const val DIAGNOSTICS = "diagnostics"
}

private data class SimpleNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialNavTarget = intent?.getStringExtra(FloatingToolbarService.EXTRA_NAV_TARGET)
        setContent {
            val app = application as NovaApplication
            val mainViewModel: NovaMainViewModel = viewModel(
                factory = NovaMainViewModel.Factory(app, app.container),
            )
            val editorViewModel: MappingEditorViewModel = viewModel(
                factory = MappingEditorViewModel.Factory(app.container),
            )
            NovaKeymapperApp(
                mainViewModel = mainViewModel,
                editorViewModel = editorViewModel,
                initialNavTarget = initialNavTarget,
            )
        }
    }
}

@Composable
fun NovaKeymapperApp(
    mainViewModel: NovaMainViewModel,
    editorViewModel: MappingEditorViewModel,
    initialNavTarget: String? = null,
) {
    val context = LocalContext.current
    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val profiles by mainViewModel.profiles.collectAsStateWithLifecycle()
    val activeProfile by mainViewModel.activeProfile.collectAsStateWithLifecycle()
    val snapshot by mainViewModel.engineSnapshot.collectAsStateWithLifecycle()
    val systemChecks by mainViewModel.systemChecks.collectAsStateWithLifecycle()
    val gamesState by mainViewModel.gamesUiState.collectAsStateWithLifecycle()
    val myAddedGames by mainViewModel.myAddedGames.collectAsStateWithLifecycle()
    val lastHotplug by mainViewModel.lastHotplugEvent.collectAsStateWithLifecycle()
    val observedKeys by mainViewModel.observedKeys.collectAsStateWithLifecycle()
    val pressedKeyCodes by mainViewModel.pressedKeyCodes.collectAsStateWithLifecycle()
    val observedMouse by mainViewModel.observedMouseEvents.collectAsStateWithLifecycle()
    val gestureLog by mainViewModel.gestureTestLog.collectAsStateWithLifecycle()
    val toolbarRunning by mainViewModel.toolbarRunning.collectAsStateWithLifecycle()
    val statusBanner by mainViewModel.statusBanner.collectAsStateWithLifecycle()
    val lastError by mainViewModel.lastError.collectAsStateWithLifecycle()
    val adbState by mainViewModel.adbActivationState.collectAsStateWithLifecycle()
    val discoveredAdbPorts by mainViewModel.discoveredAdbPorts.collectAsStateWithLifecycle()
    val editorState by editorViewModel.state.collectAsStateWithLifecycle()

    // Re-check real OS settings & permissions whenever returning from Android Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Ensure editor always has a usable profile (loads active profile or Official Keymap 4 preview)
    LaunchedEffect(activeProfile?.profileId) {
        if (activeProfile != null && editorState.draft == null) {
            editorViewModel.loadProfile(activeProfile)
        } else if (activeProfile == null && editorState.draft == null) {
            editorViewModel.loadProfile(mainViewModel.officialTemplates.first())
        }
    }

    val strings = when (preferences.language) {
        AppLanguage.EN -> EnglishNovaStrings
        AppLanguage.BN -> BanglaNovaStrings
    }

    NovaKeymapperTheme(themeMode = preferences.themeMode) {
        CompositionLocalProvider(LocalNovaStrings provides strings) {
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }
            val novaColors = LocalNovaColors.current

            LaunchedEffect(initialNavTarget) {
                when (initialNavTarget) {
                    "mapper", "configs" -> navController.navigate(NovaRoutes.MAPPER)
                    "pro_pointer" -> navController.navigate(NovaRoutes.PRO_POINTER)
                    "cps_stats" -> navController.navigate(NovaRoutes.CPS_STATS)
                    "calibration" -> navController.navigate(NovaRoutes.CALIBRATION)
                    "diagnostics" -> navController.navigate(NovaRoutes.DIAGNOSTICS)
                    "settings" -> navController.navigate(NovaRoutes.MORE)
                    "home" -> navController.navigate(NovaRoutes.MAIN_PAGE)
                }
            }

            LaunchedEffect(statusBanner) {
                statusBanner?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    mainViewModel.clearStatusBanner()
                }
            }

            // Clean 3-tab Bottom Navigation Bar matching Screenshots 1, 3, and 6
            val topTabs = remember {
                listOf(
                    SimpleNavTab(
                        route = NovaRoutes.MAIN_PAGE,
                        label = "Main Page",
                        selectedIcon = Icons.Filled.SportsEsports,
                        unselectedIcon = Icons.Outlined.SportsEsports,
                        testTag = "nav_home",
                    ),
                    SimpleNavTab(
                        route = NovaRoutes.TOOLS,
                        label = "Keymaps",
                        selectedIcon = Icons.Filled.Tune,
                        unselectedIcon = Icons.Outlined.Tune,
                        testTag = "nav_mapper",
                    ),
                    SimpleNavTab(
                        route = NovaRoutes.MORE,
                        label = "More",
                        selectedIcon = Icons.Filled.GridView,
                        unselectedIcon = Icons.Outlined.GridView,
                        testTag = "nav_settings",
                    ),
                )
            }

            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: NovaRoutes.MAIN_PAGE
            val isTopLevelRoute = topTabs.any { it.route == currentRoute }

            fun navigateTopLevel(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (isTopLevelRoute && !useNavigationRail) {
                            CleanPillBottomBar(
                                tabs = topTabs,
                                currentRoute = currentRoute,
                                onSelectTab = ::navigateTopLevel,
                            )
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (isTopLevelRoute && useNavigationRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                topTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = NovaRoutes.MAIN_PAGE,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(NovaRoutes.MAIN_PAGE) {
                                MainPageScreen(
                                    snapshot = snapshot,
                                    systemChecks = systemChecks,
                                    adbState = adbState,
                                    selectedActivationMode = preferences.activationMode,
                                    myGames = myAddedGames,
                                    activeProfile = activeProfile,
                                    onOneClickActivate = { mainViewModel.activateOneClick() },
                                    onStopDaemon = mainViewModel::stopUid2000Daemon,
                                    onSelectActivationMode = mainViewModel::setActivationMode,
                                    onOpenWirelessTool = { navController.navigate(NovaRoutes.WIRELESS_TOOL) },
                                    onOpenActivationCenter = { navController.navigate(NovaRoutes.ACTIVATION) },
                                    onOpenPermissions = { navController.navigate(NovaRoutes.PERMISSIONS) },
                                    onOpenAddGame = {
                                        mainViewModel.updateSearchQuery("")
                                        navController.navigate(NovaRoutes.ADD_GAME)
                                    },
                                    onLaunchGame = { game ->
                                        mainViewModel.launchGame(context, game.packageName, game.name)
                                    },
                                    onEditGameKeymap = { game ->
                                        val existing = profiles.firstOrNull { it.gamePackageName == game.packageName }
                                        if (existing != null) {
                                            mainViewModel.selectActiveProfile(existing.profileId)
                                            editorViewModel.loadProfile(existing)
                                            navController.navigate(NovaRoutes.MAPPER)
                                        } else {
                                            mainViewModel.applyOfficialTemplate(
                                                template = mainViewModel.officialTemplates.first(),
                                                gameName = game.name,
                                                gamePackageName = game.packageName,
                                            ) { created ->
                                                editorViewModel.loadProfile(created)
                                                navController.navigate(NovaRoutes.MAPPER)
                                            }
                                        }
                                    },
                                    onRemoveGame = { game ->
                                        mainViewModel.removeGameFromLibrary(game.packageName, game.name)
                                    },
                                    onOpenQuickEditor = { navController.navigate(NovaRoutes.MAPPER) },
                                )
                            }

                            composable(NovaRoutes.TOOLS) {
                                ToolsHubScreen(
                                    snapshot = snapshot,
                                    officialKeymaps = mainViewModel.officialTemplates,
                                    savedProfiles = profiles,
                                    activeProfile = activeProfile,
                                    onOpenEditor = { profile ->
                                        if (profile != null) {
                                            mainViewModel.selectActiveProfile(profile.profileId)
                                            editorViewModel.loadProfile(profile)
                                        }
                                        navController.navigate(NovaRoutes.MAPPER)
                                    },
                                    onApplyOfficialTemplate = { template ->
                                        mainViewModel.applyOfficialTemplate(template) { created ->
                                            editorViewModel.loadProfile(created)
                                            navController.navigate(NovaRoutes.MAPPER)
                                        }
                                    },
                                    onOpenDevices = { navController.navigate(NovaRoutes.DEVICES) },
                                    onOpenKeyboardTest = { navController.navigate(NovaRoutes.KEYBOARD_TEST) },
                                    onOpenMouseTest = { navController.navigate(NovaRoutes.MOUSE_TEST) },
                                    onOpenGamepadTest = { navController.navigate(NovaRoutes.GAMEPAD_TEST) },
                                    onOpenCrosshairStudio = { navController.navigate(NovaRoutes.CROSSHAIR_STUDIO) },
                                    onOpenProPointer = { navController.navigate(NovaRoutes.PRO_POINTER) },
                                    onOpenCpsStats = { navController.navigate(NovaRoutes.CPS_STATS) },
                                    onOpenCalibration = { navController.navigate(NovaRoutes.CALIBRATION) },
                                    onOpenDiagnostics = { navController.navigate(NovaRoutes.DIAGNOSTICS) },
                                )
                            }

                            composable(NovaRoutes.MORE) {
                                MoreScreen(
                                    preferences = preferences,
                                    systemChecks = systemChecks,
                                    toolbarRunning = toolbarRunning,
                                    hasBackup = mainViewModel.hasLastBackup(),
                                    onSelectActivationMode = mainViewModel::setActivationMode,
                                    onOpenWirelessTool = { navController.navigate(NovaRoutes.WIRELESS_TOOL) },
                                    onOpenActivationCenter = { navController.navigate(NovaRoutes.ACTIVATION) },
                                    onOpenPermissions = { navController.navigate(NovaRoutes.PERMISSIONS) },
                                    onSetTouchCompatible = mainViewModel::setTouchCompatibleMode,
                                    onSetGameOnlyOverlay = mainViewModel::setGameOnlyOverlayMode,
                                    onSetMouseCursor = mainViewModel::setMouseCursor,
                                    onToggleToolbar = { enable -> mainViewModel.toggleFloatingToolbar(context, enable) },
                                    onOpenDiagnostics = { navController.navigate(NovaRoutes.DIAGNOSTICS) },
                                    onOpenKeyboardTest = { navController.navigate(NovaRoutes.KEYBOARD_TEST) },
                                    onOpenMouseTest = { navController.navigate(NovaRoutes.MOUSE_TEST) },
                                    onOpenGamepadTest = { navController.navigate(NovaRoutes.GAMEPAD_TEST) },
                                    onOpenCrosshairStudio = { navController.navigate(NovaRoutes.CROSSHAIR_STUDIO) },
                                    onOpenProPointer = { navController.navigate(NovaRoutes.PRO_POINTER) },
                                    onOpenCalibration = { navController.navigate(NovaRoutes.CALIBRATION) },
                                    onSetTheme = mainViewModel::setThemeMode,
                                    onSetLanguage = mainViewModel::setLanguage,
                                    onRestoreBackup = mainViewModel::restoreLastBackup,
                                    onResetAllSettings = mainViewModel::resetAllSettings,
                                )
                            }

                            composable(NovaRoutes.ADD_GAME) {
                                AddGameScreen(
                                    uiState = gamesState,
                                    addedPackages = preferences.addedGamePackages,
                                    onSearchChange = mainViewModel::updateSearchQuery,
                                    onAddGame = mainViewModel::addGameToLibrary,
                                    onRemoveGame = mainViewModel::removeGameFromLibrary,
                                    onDone = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.WIRELESS_TOOL) {
                                WirelessActivationScreen(
                                    systemChecks = systemChecks,
                                    adbState = adbState,
                                    discoveredPorts = discoveredAdbPorts,
                                    onStartPortScanner = mainViewModel::startAdbPortScanner,
                                    onStopPortScanner = mainViewModel::stopAdbPortScanner,
                                    onPairOnce = mainViewModel::pairWirelessAdb,
                                    onActivateOneClick = mainViewModel::activateOneClick,
                                    onStopDaemon = mainViewModel::stopUid2000Daemon,
                                    onPostPairingNotification = mainViewModel::postInlinePairingNotification,
                                    onRevokeKeys = mainViewModel::revokeAdbKeys,
                                    onRefresh = mainViewModel::refreshSystemState,
                                    onOpenFullActivationCenter = { navController.navigate(NovaRoutes.ACTIVATION) },
                                    onDone = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.PERMISSIONS) {
                                PermissionsManagementScreen(
                                    systemChecks = systemChecks,
                                    engineSnapshot = snapshot,
                                    onDone = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.MAPPER) {
                                MappingEditorScreen(
                                    editorState = editorState,
                                    officialKeymaps = mainViewModel.officialTemplates,
                                    allProfiles = profiles,
                                    engineSnapshot = snapshot,
                                    inputEngine = mainViewModel.inputEngine,
                                    cursorStyle = preferences.mouseCursorStyle,
                                    cursorScale = preferences.mouseCursorScale,
                                    crosshairConfig = preferences.crosshair,
                                    hudProConfig = preferences.hudPro,
                                    fpsViewConfig = preferences.fpsView,
                                    onExit = { navController.popBackStack() },
                                    onHome = { navigateTopLevel(NovaRoutes.MAIN_PAGE) },
                                    onSelectOfficialKeymap = { template ->
                                        mainViewModel.applyOfficialTemplate(template) { created ->
                                            editorViewModel.loadProfile(created)
                                        }
                                    },
                                    onSelectProfile = { profile ->
                                        mainViewModel.selectActiveProfile(profile.profileId)
                                        editorViewModel.loadProfile(profile)
                                    },
                                    onDeleteProfile = { prof -> mainViewModel.deleteProfile(prof.profileId) },
                                    onCreateStarterProfile = {
                                        mainViewModel.createProfileForGame(
                                            profileName = "New keymap ${profiles.size + 1}",
                                            gameName = "Custom Layout",
                                            gamePackageName = "",
                                        ) { created ->
                                            editorViewModel.loadProfile(created)
                                        }
                                    },
                                    onAddControl = editorViewModel::addControl,
                                    onAddControlAt = editorViewModel::addControlAt,
                                    onConvertToJoystick = editorViewModel::convertControlToJoystick,
                                    onSelectControl = editorViewModel::selectControl,
                                    onSetActiveScene = editorViewModel::setActiveScene,
                                    onAddCustomScene = editorViewModel::addCustomScene,
                                    onNudgeControl = editorViewModel::nudgeControl,
                                    onUpdateFpsViewConfig = mainViewModel::updateFpsViewConfig,
                                    onUpdateCrosshairConfig = mainViewModel::updateCrosshairConfig,
                                    onUpdateHudProConfig = mainViewModel::updateHudProConfig,
                                    onOpenCrosshairStudio = { navController.navigate(NovaRoutes.CROSSHAIR_STUDIO) },
                                    onOpenProSettings = { navController.navigate(NovaRoutes.PRO_POINTER) },
                                    onOpenCalibration = { navController.navigate(NovaRoutes.CALIBRATION) },
                                    onOpenCpsStats = { navController.navigate(NovaRoutes.CPS_STATS) },
                                    onBeginDrag = editorViewModel::beginDragSnapshot,
                                    onMoveControl = editorViewModel::moveControlNormalized,
                                    onUpdateControl = editorViewModel::updateControl,
                                    onDeleteControl = editorViewModel::deleteControl,
                                    onToggleSnap = editorViewModel::toggleSnapToGrid,
                                    onToggleOrientation = editorViewModel::toggleOrientationMode,
                                    onSetZoom = editorViewModel::setZoom,
                                    onSetReferenceImage = editorViewModel::setReferenceImageUri,
                                    onUndo = editorViewModel::undo,
                                    onRedo = editorViewModel::redo,
                                    onResetLayout = editorViewModel::resetLayout,
                                    onSave = editorViewModel::saveDraft,
                                    onClearSavedToast = editorViewModel::clearSavedToast,
                                    onExportJson = editorViewModel::exportDraftAsJson,
                                    onImportJson = editorViewModel::processImportedJson,
                                    onResolveConflict = editorViewModel::resolveImportConflict,
                                    onDismissMessages = editorViewModel::dismissMessages,
                                )
                            }

                            composable(NovaRoutes.DEVICES) {
                                DevicesScreen(
                                    devices = snapshot.connectedDevices,
                                    lastHotplugEvent = lastHotplug,
                                    onRefresh = mainViewModel::refreshSystemState,
                                    onOpenKeyboardTest = { navController.navigate(NovaRoutes.KEYBOARD_TEST) },
                                    onOpenMouseTest = { navController.navigate(NovaRoutes.MOUSE_TEST) },
                                    onOpenGamepadTest = { navController.navigate(NovaRoutes.GAMEPAD_TEST) },
                                    onOpenCalibration = { navController.navigate(NovaRoutes.CALIBRATION) },
                                )
                            }

                            composable(NovaRoutes.ACTIVATION) {
                                ActivationCenterScreen(
                                    snapshot = snapshot,
                                    shizukuBackend = mainViewModel.inputEngine.shizukuBackend,
                                    gestureTestLog = gestureLog,
                                    onBack = { navController.popBackStack() },
                                    onRefresh = mainViewModel::refreshSystemState,
                                    onRunControlledTap = mainViewModel::runControlledTapTest,
                                    onRunControlledSwipe = mainViewModel::runControlledSwipeTest,
                                )
                            }

                            composable(NovaRoutes.KEYBOARD_TEST) {
                                KeyboardTestScreen(
                                    connectedKeyboards = mainViewModel.inputEngine.nativeMonitor.externalKeyboards(),
                                    observedEvents = observedKeys,
                                    pressedKeyCodes = pressedKeyCodes,
                                    onObserveKey = mainViewModel::recordObservedKeyEvent,
                                    onClear = mainViewModel::clearObservedKeys,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.MOUSE_TEST) {
                                MouseTestScreen(
                                    connectedMice = mainViewModel.inputEngine.nativeMonitor.externalMice(),
                                    observedEvents = observedMouse,
                                    sensX = preferences.defaultSensitivityX,
                                    sensY = preferences.defaultSensitivityY,
                                    smoothing = preferences.defaultSmoothing,
                                    onObserveMouse = mainViewModel::recordObservedMouseEvent,
                                    onUpdateDefaults = mainViewModel::setDefaultSensitivity,
                                    onClear = mainViewModel::clearObservedMouseEvents,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.GAMEPAD_TEST) {
                                GamepadTestScreen(
                                    allDevices = snapshot.connectedDevices,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.CROSSHAIR_STUDIO) {
                                CrosshairStudioScreen(
                                    config = preferences.crosshair,
                                    overlayPermissionGranted = snapshot.overlayPermissionGranted,
                                    toolbarRunning = toolbarRunning,
                                    onUpdateConfig = mainViewModel::updateCrosshairConfig,
                                    onApplyToFloatingOverlay = { cfg ->
                                        mainViewModel.applyCrosshairToOverlay(context, cfg)
                                    },
                                    onOpenPermissions = { navController.navigate(NovaRoutes.PERMISSIONS) },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.PRO_POINTER) {
                                ProPointerSettingsScreen(
                                    preferences = preferences,
                                    onUpdateSmartMode = mainViewModel::updateSmartModeConfig,
                                    onUpdatePointerPro = mainViewModel::updatePointerProConfig,
                                    onUpdateDefaultSensitivity = mainViewModel::setDefaultSensitivity,
                                    onUpdateHudPro = mainViewModel::updateHudProConfig,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.CPS_STATS) {
                                CpsStatsScreen(
                                    systemChecks = systemChecks,
                                    hudProConfig = preferences.hudPro,
                                    onUpdateHudPro = mainViewModel::updateHudProConfig,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.CALIBRATION) {
                                CalibrationScreen(
                                    savedCalibration = preferences.calibration,
                                    onSaveCalibration = mainViewModel::saveCalibration,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(NovaRoutes.DIAGNOSTICS) {
                                DiagnosticsScreen(
                                    snapshot = snapshot,
                                    savedProfileCount = profiles.size,
                                    lastError = lastError,
                                    onBuildReportJson = { mainViewModel.buildSanitizedDiagnosticsJson(context) },
                                    onRefresh = mainViewModel::refreshSystemState,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean 3-tab bottom bar with active solid indigo capsule pill matching Screenshots 1, 3, and 6.
 * Explicitly applies WindowInsets.navigationBars padding so gesture pills / 3-button nav never overlap.
 */
@Composable
private fun CleanPillBottomBar(
    tabs: List<SimpleNavTab>,
    currentRoute: String,
    onSelectTab: (String) -> Unit,
) {
    val novaColors = LocalNovaColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val pillColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                    val contentColor = if (selected) Color.White else MaterialTheme.colorScheme.primary

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor)
                            .clickable { onSelectTab(tab.route) }
                            .padding(horizontal = if (selected) 20.dp else 16.dp)
                            .testTag(tab.testTag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp),
                        )
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
