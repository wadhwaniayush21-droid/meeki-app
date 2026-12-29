package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ble.KeychainHapticEvent
import com.example.core.ConnectionStatus
import com.example.core.KeychainMode
import com.example.core.SafeFirebase
import com.example.data.AuthManager
import com.example.ui.screens.main.FacesScreen
import com.example.ui.screens.main.FeaturesScreen
import com.example.ui.screens.main.HomeScreen
import com.example.ui.screens.main.SettingsScreen
import com.example.ui.screens.main.TapTagStudioScreen
import com.example.ui.screens.onboarding.DeviceDiscoveryScreen
import com.example.ui.screens.onboarding.LoginScreen
import com.example.ui.screens.onboarding.PermissionSetupScreen
import com.example.ui.screens.onboarding.SplashScreen
import com.example.ui.theme.KeychainTheme
import com.example.util.PermissionHelper
import com.example.viewmodel.KeychainViewModel
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.SnackbarResult

private const val ROUTE_SPLASH = "splash"
private const val ROUTE_LOGIN = "login"
private const val ROUTE_PERMISSIONS = "permissions"
private const val ROUTE_DISCOVERY = "discovery"
private const val ROUTE_MAIN = "main"
private const val ROUTE_TAP_TAG = "tap_tag"

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "tab_home"),
    FACES("Faces", Icons.Rounded.Mood, Icons.Outlined.Mood, "tab_faces"),
    FEATURES("Features", Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_features"),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: KeychainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            KeychainTheme(darkTheme = settings.darkTheme) {
                KeychainAppRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun KeychainAppRoot(viewModel: KeychainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val scannedDevices by viewModel.scannedDevices.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val isBtHardwareAvailable by viewModel.isBluetoothHardwareAvailable.collectAsStateWithLifecycle()
    val isBtEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()
    val bleLogs by viewModel.bleLogs.collectAsStateWithLifecycle()

    val firebaseAuth = remember(context) { SafeFirebase.authOrNull(context) }
    var currentUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }

    DisposableEffect(firebaseAuth) {
        val auth = firebaseAuth ?: return@DisposableEffect onDispose { }
        val listener = FirebaseAuth.AuthStateListener { state ->
            currentUser = state.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (!uid.isNullOrBlank()) {
            viewModel.syncCloudProfileIfSignedIn(uid)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.dndPromptEvents.collect { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "Allow"
            )
            if (result == SnackbarResult.ActionPerformed) {
                PermissionHelper.openDndPolicySettings(context)
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                com.example.widget.MeekiWidgetProvider.refreshAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.hapticsEnabled) {
        viewModel.hapticEvents.collect { evt ->
            if (!settings.hapticsEnabled) return@collect
            when (evt) {
                KeychainHapticEvent.Petted,
                KeychainHapticEvent.Connected,
                KeychainHapticEvent.Alert -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_SPLASH,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(ROUTE_SPLASH) {
                SplashScreen(
                    onFinished = {
                        viewModel.refreshPermissions()
                        val hasSession = currentUser != null || settings.guestMode
                        val hasCorePerms = permissions.bluetoothGranted || !isBtHardwareAvailable
                        val target = when {
                            !hasSession -> ROUTE_LOGIN
                            !settings.onboardingComplete && !hasCorePerms -> ROUTE_PERMISSIONS
                            !settings.onboardingComplete -> ROUTE_PERMISSIONS
                            else -> ROUTE_MAIN
                        }
                        navController.navigate(target) {
                            popUpTo(ROUTE_SPLASH) { inclusive = true }
                        }
                    }
                )
            }

            composable(ROUTE_LOGIN) {
                LoginScreen(
                    onSignedIn = {
                        viewModel.refreshPermissions()
                        navController.navigate(ROUTE_PERMISSIONS) {
                            popUpTo(ROUTE_LOGIN) { inclusive = true }
                        }
                    },
                    onContinueGuest = {
                        viewModel.continueAsGuest()
                        viewModel.refreshPermissions()
                        navController.navigate(ROUTE_PERMISSIONS) {
                            popUpTo(ROUTE_LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(ROUTE_PERMISSIONS) {
                val canGoBack = navController.previousBackStackEntry != null
                PermissionSetupScreen(
                    permissions = permissions,
                    isBluetoothHardwareAvailable = isBtHardwareAvailable,
                    showBackButton = canGoBack,
                    onRefreshPermissions = { viewModel.refreshPermissions() },
                    onContinueToConnect = {
                        viewModel.completeOnboarding()
                        navController.navigate(ROUTE_DISCOVERY) {
                            if (!canGoBack) popUpTo(ROUTE_PERMISSIONS) { inclusive = true }
                        }
                    },
                    onUseDemoInstead = {
                        viewModel.completeOnboarding()
                        viewModel.enableDemoMode()
                        navController.navigate(ROUTE_MAIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onBack = if (canGoBack) { { navController.popBackStack() } } else null
                )
            }

            composable(ROUTE_DISCOVERY) {
                val canGoBack = navController.previousBackStackEntry != null
                LaunchedEffect(telemetry.connectionStatus) {
                    if (telemetry.connectionStatus == ConnectionStatus.CONNECTED ||
                        telemetry.connectionStatus == ConnectionStatus.DEMO
                    ) {
                        navController.navigate(ROUTE_MAIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                DeviceDiscoveryScreen(
                    devices = scannedDevices,
                    isScanning = isScanning,
                    isBluetoothHardwareAvailable = isBtHardwareAvailable,
                    isBluetoothEnabled = isBtEnabled,
                    bluetoothPermissionGranted = permissions.bluetoothGranted,
                    hapticsEnabled = settings.hapticsEnabled,
                    showBackButton = canGoBack,
                    onStartScan = { showAll -> viewModel.startBleScan(showAll) },
                    onStopScan = { viewModel.stopBleScan() },
                    onConnectDevice = { device ->
                        viewModel.connectDevice(device)
                        navController.navigate(ROUTE_MAIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onTryDemoMode = {
                        viewModel.enableDemoMode()
                        navController.navigate(ROUTE_MAIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onRefreshBluetoothState = { viewModel.refreshPermissions() },
                    onBack = if (canGoBack) { { navController.popBackStack() } } else null
                )
            }

            composable(ROUTE_MAIN) {
                val selectedTab = MainTab.entries[selectedTabIndex.coerceIn(0, MainTab.entries.lastIndex)]
                com.example.ui.components.AmbientGlowBackground(showSparkles = true) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        tonalElevation = 0.dp
                                    ) {
                                        MainTab.entries.forEachIndexed { idx, tab ->
                                            val selected = selectedTabIndex == idx
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { selectedTabIndex = idx },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    MainTab.entries.forEachIndexed { idx, tab ->
                                        val selected = selectedTabIndex == idx
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { selectedTabIndex = idx },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                when (selectedTab) {
                                    MainTab.HOME -> HomeScreen(
                                        telemetry = telemetry,
                                        settings = settings,
                                        weather = weather,
                                        nowPlaying = nowPlaying,
                                        onOpenDevicePicker = { navController.navigate(ROUTE_DISCOVERY) },
                                        onFindKeys = { viewModel.triggerFindKeys() },
                                        onSyncNow = { viewModel.syncNow() },
                                        onToggleDemoAwake = { viewModel.toggleDemoAwake(it) },
                                        onSleepDevice = { viewModel.sleepDevice() },
                                        onSelectMode = { viewModel.sendMode(it) },
                                        onSimulatePet = { viewModel.simulatePetTap() },
                                        onOpenMaps = { viewModel.openLastSeenInMaps() },
                                        onToggleSilentMode = { viewModel.toggleSilentMode() },
                                        onEnableSilentFor = { durationMs, label -> viewModel.enableSilentFor(durationMs, label) },
                                        onRefreshWeather = { viewModel.fetchWeatherByCity(settings.weatherCity) },
                                        onMusicToggle = { viewModel.bleManager.toggleMusicPlayback() },
                                        onMusicNext = {
                                            viewModel.bleManager.dispatchPhoneMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
                                            viewModel.emitMessage("Skipped to next track")
                                        }
                                    )

                                    MainTab.FACES -> FacesScreen(
                                        telemetry = telemetry,
                                        hapticsEnabled = settings.hapticsEnabled,
                                        onSelectExpression = { viewModel.sendExpression(it) },
                                        onAutoRotate = { viewModel.sendIdleAutoRotate() }
                                    )

                                    MainTab.FEATURES -> FeaturesScreen(
                                        telemetry = telemetry,
                                        settings = settings,
                                        weather = weather,
                                        nowPlaying = nowPlaying,
                                        onAutoSyncWeatherChange = { viewModel.setAutoSyncWeather(it) },
                                        onFetchWeatherCity = { viewModel.fetchWeatherByCity(it) },
                                        onFetchWeatherGps = { viewModel.fetchWeatherByGps() },
                                        onPushManualWeather = { city, temp, cond -> viewModel.pushManualWeather(city, temp, cond) },
                                        onSyncTimeNow = { viewModel.pushCurrentTime() },
                                        onMusicToggle = { viewModel.bleManager.toggleMusicPlayback() },
                                        onMusicNext = {
                                            viewModel.bleManager.dispatchPhoneMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
                                            viewModel.emitMessage("Skipped to next track")
                                        },
                                        onMusicPrev = {
                                            viewModel.bleManager.dispatchPhoneMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                                            viewModel.emitMessage("Returned to previous track")
                                        },
                                        onPushMusicNow = { play, title, artist -> viewModel.pushMusicNow(play, title, artist) },
                                        onAutoSyncMusicChange = { viewModel.setAutoSyncMusic(it) },
                                        onMediaKeyFallbackChange = { viewModel.setMediaKeyFallback(it) },
                                        onSendMessage = { s, b -> viewModel.sendCustomMessage(s, b) },
                                        onTestCall = { n, num -> viewModel.simulateTestCall(n, num) },
                                        onEndCall = { viewModel.endTestCall() },
                                        onTogglePackage = { pkg, en -> viewModel.togglePackageEnabled(pkg, en) },
                                        onUpdateQuietHours = { en, s, e -> viewModel.updateQuietHours(en, s, e) },
                                        onSendInstantReminder = { viewModel.sendInstantReminder(it) },
                                        onScheduleReminder = { text, trigger -> viewModel.scheduleReminder(text, trigger) },
                                        onDeleteReminder = { viewModel.deleteReminder(it) },
                                        onOpenFocusMode = {
                                            viewModel.sendMode(KeychainMode.FOCUS)
                                            selectedTabIndex = MainTab.HOME.ordinal
                                        },
                                        onSaveOwnerPhone = { viewModel.saveEmergencyPhone(it) },
                                        onFindKeychain = { viewModel.triggerFindKeys() },
                                        onOpenTapTag = { navController.navigate(ROUTE_TAP_TAG) }
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        isSignedIn = currentUser != null,
                                        userDisplayName = currentUser?.displayName,
                                        userEmail = currentUser?.email,
                                        telemetry = telemetry,
                                        settings = settings,
                                        logs = bleLogs,
                                        onSignInClick = {
                                            AuthManager.signInWithGoogle(
                                                context = context,
                                                scope = scope,
                                                onAuthSuccess = {
                                                    viewModel.emitMessage("Signed in with Google")
                                                    viewModel.syncCloudProfileIfSignedIn()
                                                },
                                                onAuthError = { msg -> viewModel.emitMessage(msg) },
                                                onAuthCancelled = { }
                                            )
                                        },
                                        onSignOutClick = {
                                            AuthManager.signOut(context, scope) {
                                                viewModel.resetGuestSession()
                                                navController.navigate(ROUTE_LOGIN) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            }
                                        },
                                        onOpenDevicePicker = { navController.navigate(ROUTE_DISCOVERY) },
                                        onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                                        onForgetDevice = { viewModel.forgetDevice() },
                                        onToggleAutoReconnect = { viewModel.setAutoReconnect(it) },
                                        onToggleDemoMode = { enabled ->
                                            if (enabled) viewModel.enableDemoMode() else viewModel.disableDemoMode()
                                        },
                                        onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                                        onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                                        onSendRawCommand = { viewModel.sendRawCommand(it) },
                                        onClearLogs = { viewModel.bleManager.clearLogs() },
                                        onCopiedToast = { viewModel.emitMessage("Logs copied") },
                                        onToggleLowBatteryAlert = { viewModel.setLowBatteryAlertEnabled(it) },
                                        onToggleDisconnectAlert = { viewModel.setDisconnectAlertEnabled(it) },
                                        onOpenTapTag = { navController.navigate(ROUTE_TAP_TAG) },
                                        onAddWidgetResult = { pinned ->
                                            if (pinned) {
                                                viewModel.emitMessage("Follow the prompt to pin the meeki widget")
                                            } else {
                                                viewModel.emitMessage("Long-press your home screen -> Widgets -> meeki")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }

            composable(ROUTE_TAP_TAG) {
                TapTagStudioScreen(
                    settings = settings,
                    onSaveDraft = { viewModel.saveNfcDraft(it) },
                    onShowMessage = { viewModel.emitMessage(it) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // Snackbar overlay visible on onboarding screens too
        val backStackEntry by navController.currentBackStackEntryAsState()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 84.dp)
        ) {
            if (backStackEntry?.destination?.route != ROUTE_MAIN) {
                SnackbarHost(hostState = snackbarHostState)
            }
        }
    }
}
