package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.FarmConfig
import com.example.ui.auth.signOutFromQfCloud
import com.example.ui.components.GatewaySettingsDialog
import com.example.ui.components.StatusPill
import com.example.ui.screens.AiAgentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceFullScreenDialog
import com.example.ui.screens.DeviceGridScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QfCloudTheme
import com.example.ui.viewmodel.QfCloudViewModel
import com.example.ui.viewmodel.UiState

private enum class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", Icons.Filled.Dashboard),
    DEVICES("devices", "Devices", Icons.Filled.Devices),
    AI_AGENT("ai_agent", "AI Agent", Icons.Filled.Psychology),
    PROFILES("profiles", "Profiles", Icons.Filled.Public),
    REPORTS("reports", "Reports", Icons.Filled.Assessment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QfCloudApp(
    viewModel: QfCloudViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val farmConfigState by viewModel.farmConfigState.collectAsStateWithLifecycle()
    val countryProfilesState by viewModel.countryProfilesState.collectAsStateWithLifecycle()
    val testAccountsState by viewModel.testAccountsState.collectAsStateWithLifecycle()
    val testReportsState by viewModel.testReportsState.collectAsStateWithLifecycle()
    val aiCommandsState by viewModel.aiCommandsState.collectAsStateWithLifecycle()

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val gatewayStatus by viewModel.gatewayStatus.collectAsStateWithLifecycle()
    val localSession by viewModel.localSession.collectAsStateWithLifecycle()
    val selectedDeviceIds by viewModel.selectedDeviceIds.collectAsStateWithLifecycle()
    val deviceLogs by viewModel.deviceLogs.collectAsStateWithLifecycle()
    val fullscreenDeviceId by viewModel.fullscreenDeviceId.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    val config = (farmConfigState as? UiState.Success)?.data ?: FarmConfig()
    val countryProfiles = (countryProfilesState as? UiState.Success)?.data.orEmpty()
    val testAccounts = (testAccountsState as? UiState.Success)?.data.orEmpty()
    val testReports = (testReportsState as? UiState.Success)?.data.orEmpty()
    val aiCommands = (aiCommandsState as? UiState.Success)?.data.orEmpty()

    val connectedDevices = remember(config, gatewayStatus, localSession) {
        viewModel.buildVisibleDeviceList(config, gatewayStatus, localSession)
    }

    var showGatewayDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavDestination.DASHBOARD.route

    QfCloudTheme(darkTheme = config.darkThemeEnabled) {
        if (showGatewayDialog) {
            GatewaySettingsDialog(
                currentEndpoint = config.workerEndpointUrl,
                gatewayMessage = gatewayStatus.message,
                simulationDemoMode = config.simulationDemoMode,
                onToggleSimulationDemo = viewModel::setSimulationDemoMode,
                onProbeAndSave = viewModel::configureAndProbeGateway,
                onDismiss = { showGatewayDialog = false }
            )
        }

        val activeFullscreen = fullscreenDeviceId
        if (activeFullscreen != null) {
            DeviceFullScreenDialog(
                deviceId = activeFullscreen,
                config = config,
                localSession = localSession,
                logs = deviceLogs,
                onClose = viewModel::closeDeviceFullscreen,
                onRunUrl = { url -> viewModel.startUrlCompatibilityTest(url) },
                onPause = viewModel::pauseLocalSession,
                onResume = viewModel::resumeLocalSession,
                onStop = viewModel::stopLocalSession,
                onRecover = viewModel::recoverLocalSession,
                onSetViewportWidth = viewModel::setViewportWidth,
                onCaptureScreenshotDone = viewModel::onScreenshotCaptured,
                onDiagnosticsDone = viewModel::onWebViewDiagnosticsCompleted,
                onAppendLog = viewModel::appendLog
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useSidebarRail = maxWidth >= 640.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "QF Cloud",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        text = "${connectedDevices.size} Online",
                                        color = EmeraldOnline,
                                        showPulse = true
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.setDarkTheme(!config.darkThemeEnabled) },
                                    modifier = Modifier.testTag("theme_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (config.darkThemeEnabled) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                        contentDescription = "Toggle Dark/Light Theme"
                                    )
                                }
                                IconButton(
                                    onClick = { showGatewayDialog = true },
                                    modifier = Modifier.testTag("topbar_gateway_button")
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Worker Gateway Settings")
                                }
                                IconButton(
                                    onClick = {
                                        signOutFromQfCloud(credentialManager, scope, onSignedOut)
                                    },
                                    modifier = Modifier.testTag("sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useSidebarRail) {
                            NavigationBar {
                                NavDestination.entries.forEach { dest ->
                                    NavigationBarItem(
                                        selected = currentRoute == dest.route,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                                        label = { Text(dest.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${dest.route}")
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
                        if (useSidebarRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.width(8.dp))
                                NavDestination.entries.forEach { dest ->
                                    NavigationRailItem(
                                        selected = currentRoute == dest.route,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                                        label = { Text(dest.label) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            NavHost(
                                navController = navController,
                                startDestination = NavDestination.DASHBOARD.route
                            ) {
                                composable(NavDestination.DASHBOARD.route) {
                                    DashboardScreen(
                                        config = config,
                                        telemetry = telemetry,
                                        gatewayStatus = gatewayStatus,
                                        localSession = localSession,
                                        reports = testReports,
                                        onUpdateCapacity = viewModel::setProvisionedCapacity,
                                        onRunUrlTest = viewModel::startUrlCompatibilityTest,
                                        onOpenGatewaySettings = { showGatewayDialog = true },
                                        onOpenLocalDeviceFullscreen = {
                                            viewModel.openDeviceFullscreen(QfCloudViewModel.LOCAL_DEVICE_ID)
                                        },
                                        onShowMessage = viewModel::showBanner
                                    )
                                }
                                composable(NavDestination.DEVICES.route) {
                                    DeviceGridScreen(
                                        config = config,
                                        connectedDevices = connectedDevices,
                                        selectedIds = selectedDeviceIds,
                                        onToggleSelect = viewModel::toggleDeviceSelection,
                                        onSelectAllOnline = viewModel::selectOnlineDevices,
                                        onClearSelection = viewModel::clearDeviceSelection,
                                        onBulkAction = viewModel::bulkAction,
                                        onOpenFullscreen = viewModel::openDeviceFullscreen,
                                        onPauseLocal = viewModel::pauseLocalSession,
                                        onResumeLocal = viewModel::resumeLocalSession,
                                        onStopLocal = viewModel::stopLocalSession,
                                        onRecoverLocal = viewModel::recoverLocalSession,
                                        onUpdateCapacity = viewModel::setProvisionedCapacity
                                    )
                                }
                                composable(NavDestination.AI_AGENT.route) {
                                    AiAgentScreen(
                                        commands = aiCommands,
                                        streamState = aiStreamState,
                                        pendingConfirmation = pendingConfirmation,
                                        onSubmitCommand = viewModel::submitAiCommand,
                                        onConfirmSensitiveAction = viewModel::confirmPendingAgentAction,
                                        onCancelSensitiveAction = viewModel::cancelPendingAgentAction,
                                        onShowMessage = viewModel::showBanner
                                    )
                                }
                                composable(NavDestination.PROFILES.route) {
                                    ProfilesScreen(
                                        countryProfiles = countryProfiles,
                                        testAccounts = testAccounts,
                                        onSelectCountry = viewModel::selectCountryProfile,
                                        onAddCountry = viewModel::addCustomCountryProfile,
                                        onAddAccount = viewModel::addTestAccount,
                                        onRenewAccount = viewModel::renewAccountSession,
                                        onSignOutAccount = viewModel::signOutAccountSession,
                                        onDeleteAccount = viewModel::deleteTestAccount
                                    )
                                }
                                composable(NavDestination.REPORTS.route) {
                                    ReportsScreen(reports = testReports)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
