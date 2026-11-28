package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.DeviceRevokedException
import com.example.data.telephony.DeviceTelemetryHelper
import com.example.service.RelayForegroundService
import com.example.ui.AdminDevicesViewModel
import com.example.ui.RelayTab
import com.example.ui.RelayViewModel
import com.example.ui.components.StatusPulseBadge
import com.example.ui.screens.AdminLoginDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.RelayDashboardScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.theme.DarkNavyElevated
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.SmsRelayTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmsRelayTheme {
                SmsRelayAppRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsRelayAppRoot(
    viewModel: RelayViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(RelayTab.RELAY) }
    var isAdminVerified by remember { mutableStateOf(false) }
    var showAdminLoginDialog by remember { mutableStateOf(false) }
    var isAdminPanelOpen by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshPermissionsAndSims()
    }

    val requestAllPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.READ_PHONE_NUMBERS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    LaunchedEffect(
        uiState.config.isRelayActive,
        uiState.config.fullSimNumber,
        uiState.config.simLabel,
        uiState.config.isDeviceRevoked,
    ) {
        if (uiState.config.isRelayActive && !uiState.config.isDeviceRevoked) {
            RelayForegroundService.start(context)
        } else if (uiState.config.isDeviceRevoked) {
            RelayForegroundService.stop(context)
        }
        if (!uiState.config.isDeviceRevoked) {
            val app = context.applicationContext as SmsRelayApplication
            val result = app.deviceRegistryRepository.upsertDeviceHeartbeat(
                deviceId = app.currentDeviceId,
                deviceName = DeviceTelemetryHelper.resolveDeviceName(),
                simNumber = uiState.config.fullSimNumber,
                simLabel = uiState.config.simLabel,
                relayState = if (uiState.config.isRelayActive) "ACTIVE" else "STANDBY",
                onlineStatus = "ONLINE",
                forwardedCount = uiState.totalForwardedCount.toLong(),
                networkType = DeviceTelemetryHelper.readNetworkType(app),
                batteryLevel = DeviceTelemetryHelper.readBatteryPercent(app),
            )
            if (result.exceptionOrNull() is DeviceRevokedException) {
                app.preferencesRepository.updateConfig {
                    it.copy(isRelayActive = false, activatedAtMillis = 0L, isDeviceRevoked = true)
                }
            }
        }
    }

    LaunchedEffect(uiState.feedback) {
        val feedback = uiState.feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(feedback.message)
        viewModel.dismissFeedback()
    }

    if (showAdminLoginDialog) {
        AdminLoginDialog(
            localAdminRecord = uiState.adminCredentials,
            onSaveInitialCredentials = viewModel::saveInitialAdminCredentials,
            onAdminSuccess = {
                showAdminLoginDialog = false
                isAdminVerified = true
                isAdminPanelOpen = true
            },
            onDismiss = { showAdminLoginDialog = false },
        )
    }

    BackHandler(enabled = isAdminPanelOpen || currentTab != RelayTab.RELAY) {
        if (isAdminPanelOpen) {
            isAdminPanelOpen = false
        } else {
            currentTab = RelayTab.RELAY
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DeepBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isAdminPanelOpen) "XYZ GATEWAY ADMIN" else "XYZ GATEWAY",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextWhite,
                        )
                    },
                    actions = {
                        StatusPulseBadge(
                            isActive = uiState.config.isRelayActive && !uiState.config.isDeviceRevoked,
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MidnightNavy,
                        titleContentColor = TextWhite,
                    ),
                )
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = DarkNavyElevated,
                        contentColor = TextWhite,
                        actionColor = ElectricBlue,
                    )
                }
            },
            bottomBar = {
                if (!useRail && !isAdminPanelOpen) {
                    RelayBottomNav(
                        currentTab = currentTab,
                        failedCount = uiState.totalFailedCount,
                        onSelectTab = { currentTab = it },
                    )
                }
            },
        ) { innerPadding ->
            if (isAdminPanelOpen && isAdminVerified) {
                val adminViewModel: AdminDevicesViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) as SmsRelayApplication
                            AdminDevicesViewModel(
                                deviceRegistry = app.deviceRegistryRepository,
                                preferencesRepository = app.preferencesRepository,
                                messageRepository = app.messageRepository,
                                currentDeviceId = app.currentDeviceId,
                                deviceNameProvider = { DeviceTelemetryHelper.resolveDeviceName() },
                                batteryProvider = { DeviceTelemetryHelper.readBatteryPercent(app) },
                                networkProvider = { DeviceTelemetryHelper.readNetworkType(app) },
                            )
                        }
                    },
                )

                AdminPanelScreen(
                    adminViewModel = adminViewModel,
                    onBackToRules = { isAdminPanelOpen = false },
                    onLockAdminSession = {
                        isAdminPanelOpen = false
                        isAdminVerified = false
                    },
                    onShowMessage = { msg ->
                        scope.launch {
                            snackbarHostState.showSnackbar(msg)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        RelayNavRail(
                            currentTab = currentTab,
                            failedCount = uiState.totalFailedCount,
                            onSelectTab = { currentTab = it },
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                                .navigationBarsPadding(),
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (currentTab) {
                            RelayTab.RELAY -> RelayDashboardScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                onRequestPermissions = requestAllPermissions,
                            )
                            RelayTab.LOGS -> LogsScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                onOtpCopied = { otp ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Copied OTP $otp to clipboard")
                                    }
                                },
                            )
                            RelayTab.RULES -> RulesScreen(
                                uiState = uiState,
                                viewModel = viewModel,
                                isAdminUnlocked = isAdminVerified,
                                onOpenAdminLogin = {
                                    if (isAdminVerified) {
                                        isAdminPanelOpen = true
                                    } else {
                                        showAdminLoginDialog = true
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelayBottomNav(
    currentTab: RelayTab,
    failedCount: Int,
    onSelectTab: (RelayTab) -> Unit,
) {
    NavigationBar(
        containerColor = MidnightNavy,
        contentColor = TextWhite,
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        RelayTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = tabIcon(tab, selected)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(
                        tab = tab,
                        icon = icon,
                        failedCount = failedCount,
                    )
                },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricBlue,
                    selectedTextColor = ElectricBlue,
                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun RelayNavRail(
    currentTab: RelayTab,
    failedCount: Int,
    onSelectTab: (RelayTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MidnightNavy,
        contentColor = TextWhite,
    ) {
        RelayTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val icon = tabIcon(tab, selected)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(
                        tab = tab,
                        icon = icon,
                        failedCount = failedCount,
                    )
                },
                label = { Text(tab.label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ElectricBlue,
                    selectedTextColor = ElectricBlue,
                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted,
                ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: RelayTab,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    failedCount: Int,
) {
    if (tab == RelayTab.LOGS && failedCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = ErrorCrimson,
                    contentColor = TextWhite,
                ) {
                    Text(failedCount.toString())
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}

private fun tabIcon(tab: RelayTab, selected: Boolean) = when (tab) {
    RelayTab.RELAY -> if (selected) Icons.Filled.SettingsEthernet else Icons.Outlined.SettingsEthernet
    RelayTab.LOGS -> if (selected) Icons.Filled.Inbox else Icons.Outlined.Inbox
    RelayTab.RULES -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
}
