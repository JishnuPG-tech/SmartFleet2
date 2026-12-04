package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.components.VahanStatusChip
import com.example.ui.screens.AdminDispatchScreen
import com.example.ui.screens.AdminDriversComplianceScreen
import com.example.ui.screens.AdminFleetCommandScreen
import com.example.ui.screens.DriverActiveTripScreen
import com.example.ui.screens.DriverEarningsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PendingVerificationScreen
import com.example.ui.screens.PodWizardScreen
import com.example.ui.screens.RegisterDriverScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.theme.LocalVahanColors
import com.example.ui.theme.SmartFleetVahanTheme

private data class NavTab(
    val label: String,
    val icon: ImageVector,
    val tag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFleetApp(
    viewModel: SmartFleetViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(state.preferences.language) { stringsFor(state.preferences.language) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    SmartFleetVahanTheme(
        themeMode = state.preferences.themeMode,
        language = state.preferences.language,
        largeText = state.preferences.largeText,
    ) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            val colors = LocalVahanColors.current

            if (!state.isInitialized) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = colors.brand)
                }
                return@CompositionLocalProvider
            }

            val user = state.currentUser
            if (user == null) {
                var showRegister by rememberSaveable { mutableStateOf(false) }

                when {
                    !state.preferences.hasCompletedOnboarding -> OnboardingScreen(
                        currentLanguage = state.preferences.language,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onGetStarted = viewModel::completeOnboarding,
                    )
                    showRegister -> RegisterDriverScreen(
                        authError = state.authError,
                        onRegister = { name, phone, plate, license, password ->
                            viewModel.registerDriver(name, phone, plate, license, password)
                        },
                        onBack = {
                            viewModel.clearAuthError()
                            showRegister = false
                        },
                        onClearError = viewModel::clearAuthError,
                    )
                    else -> SignInScreen(
                        currentLanguage = state.preferences.language,
                        connectionMode = state.connectionMode,
                        authError = state.authError,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onSignIn = viewModel::signIn,
                        onOpenRegister = {
                            viewModel.clearAuthError()
                            showRegister = true
                        },
                        onClearError = viewModel::clearAuthError,
                    )
                }
                return@CompositionLocalProvider
            }

            if (user.role == "driver" && user.status == "pending") {
                PendingVerificationScreen(
                    user = user,
                    onSignOut = viewModel::signOut,
                )
                return@CompositionLocalProvider
            }

            var activePodShipmentId by rememberSaveable { mutableStateOf<String?>(null) }
            val podShipment = activePodShipmentId?.let { id -> state.shipments.firstOrNull { it.id == id } }
            if (podShipment != null) {
                PodWizardScreen(
                    shipment = podShipment,
                    connectionMode = state.connectionMode,
                    onVerifyOtp = { otp, cb -> viewModel.verifyDeliveryOtp(podShipment.id, otp, cb) },
                    onSubmitPod = { photoPath, signatureSvg ->
                        viewModel.submitProofOfDelivery(
                            shipmentId = podShipment.id,
                            photoPath = photoPath,
                            signatureSvg = signatureSvg,
                            onComplete = { activePodShipmentId = null },
                        )
                    },
                    onBack = { activePodShipmentId = null },
                )
                return@CompositionLocalProvider
            }

            val isAdmin = user.role == "admin"
            var selectedTab by rememberSaveable(user.id) { mutableIntStateOf(0) }

            val tabs = if (isAdmin) {
                listOf(
                    NavTab(strings.navFleet, Icons.Filled.Dashboard, "nav_admin_fleet"),
                    NavTab(strings.navDispatch, Icons.Filled.AddBox, "nav_admin_dispatch"),
                    NavTab(strings.navDrivers, Icons.Filled.Group, "nav_admin_drivers"),
                    NavTab(strings.navSettings, Icons.Filled.Settings, "nav_admin_settings"),
                )
            } else {
                listOf(
                    NavTab(strings.navActiveLoad, Icons.Filled.LocalShipping, "nav_driver_trip"),
                    NavTab(strings.navEarnings, Icons.Filled.AccountBalanceWallet, "nav_driver_ledger"),
                    NavTab(strings.navSettings, Icons.Filled.Settings, "nav_driver_settings"),
                )
            }
            if (selectedTab >= tabs.size) selectedTab = 0

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 680.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = colors.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(strings.appTitle, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = if (isAdmin) "Central Dispatch Control" else "Field Driver Terminal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onNavyHeader.copy(alpha = 0.78f),
                                    )
                                }
                            },
                            actions = {
                                VahanStatusChip(
                                    label = if (state.preferences.offlineSimulation) "OFFLINE SIM" else state.connectionMode.name.replace("_", " "),
                                    tone = if (state.preferences.offlineSimulation) "warning" else "live",
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.navyHeader,
                                titleContentColor = colors.onNavyHeader,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(containerColor = colors.surface) {
                                tabs.forEachIndexed { idx, tab ->
                                    NavigationBarItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.tag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = colors.surface,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                tabs.forEachIndexed { idx, tab ->
                                    NavigationRailItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.tag),
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp),
                            ) {
                                if (isAdmin) {
                                    when (selectedTab) {
                                        0 -> AdminFleetCommandScreen(
                                            shipments = state.shipments,
                                            eventsByShipment = state.eventsByShipment,
                                            users = state.users,
                                            alerts = state.alerts,
                                            pendingOutboxCount = state.outboxItems.size,
                                            onResolveAlert = viewModel::resolveSosAlert,
                                            onAdminOverrideOtp = viewModel::adminOverrideOtp,
                                            onMessage = viewModel::emitMessage,
                                        )
                                        1 -> AdminDispatchScreen(
                                            drivers = state.users,
                                            onDispatchLoad = { o, d, cargo, wt, rName, rPhone, drv, notes, onDone ->
                                                viewModel.dispatchLoad(o, d, cargo, wt, rName, rPhone, drv, notes) {
                                                    onDone()
                                                    selectedTab = 0
                                                }
                                            },
                                        )
                                        2 -> AdminDriversComplianceScreen(
                                            drivers = state.users,
                                            onApprove = viewModel::approveDriver,
                                            onSetBlocked = viewModel::setDriverBlocked,
                                        )
                                        else -> SettingsScreen(
                                            user = user,
                                            preferences = state.preferences,
                                            connectionMode = state.connectionMode,
                                            endpointSummary = state.endpointSummary,
                                            mdmPolicy = state.mdmPolicy,
                                            isKeystoreActive = state.isKeystoreActive,
                                            pendingOutboxCount = state.outboxItems.size,
                                            isSyncing = state.isSyncing,
                                            onSetLanguage = viewModel::setLanguage,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetLargeText = viewModel::setLargeText,
                                            onSetOfflineSimulation = viewModel::setOfflineSimulation,
                                            onFlushSync = viewModel::flushSyncOutbox,
                                            onSignOut = viewModel::signOut,
                                        )
                                    }
                                } else {
                                    val activeShipment = state.shipments.firstOrNull {
                                        it.driverId == user.id &&
                                            it.status in listOf("assigned", "accepted", "loading", "transit", "arriving")
                                    }
                                    when (selectedTab) {
                                        0 -> DriverActiveTripScreen(
                                            driver = user,
                                            activeShipment = activeShipment,
                                            events = activeShipment?.let { state.eventsByShipment[it.id] }.orEmpty(),
                                            liveGps = state.liveGps,
                                            isTrackingGps = state.isTrackingGps,
                                            hasLocationPermission = state.hasLocationPermission,
                                            pendingOutboxCount = state.outboxItems.size,
                                            onPermissionResult = viewModel::refreshLocationPermissionState,
                                            onStartGps = viewModel::startGpsTracking,
                                            onAdvanceMilestone = viewModel::advanceShipmentMilestone,
                                            onStartPodWizard = { shpId -> activePodShipmentId = shpId },
                                            onTriggerSos = viewModel::triggerEmergencySos,
                                            onMessage = viewModel::emitMessage,
                                        )
                                        1 -> DriverEarningsScreen(
                                            driver = user,
                                            shipments = state.shipments,
                                        )
                                        else -> SettingsScreen(
                                            user = user,
                                            preferences = state.preferences,
                                            connectionMode = state.connectionMode,
                                            endpointSummary = state.endpointSummary,
                                            mdmPolicy = state.mdmPolicy,
                                            isKeystoreActive = state.isKeystoreActive,
                                            pendingOutboxCount = state.outboxItems.size,
                                            isSyncing = state.isSyncing,
                                            onSetLanguage = viewModel::setLanguage,
                                            onSetThemeMode = viewModel::setThemeMode,
                                            onSetLargeText = viewModel::setLargeText,
                                            onSetOfflineSimulation = viewModel::setOfflineSimulation,
                                            onFlushSync = viewModel::flushSyncOutbox,
                                            onSignOut = viewModel::signOut,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
