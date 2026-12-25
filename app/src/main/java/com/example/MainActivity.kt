package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.GateAiAnalyzerRepository
import com.example.data.RequestStatus
import com.example.data.SiteAccessRepository
import com.example.data.StreamState
import com.example.firebase.configureAppCheck
import com.example.ui.components.StatusPill
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GateMonitorScreen
import com.example.ui.screens.ManagementScreen
import com.example.ui.screens.ResidentScreen
import com.example.ui.screens.SavingsSimulatorScreen
import com.example.ui.theme.AkilliKapiTheme
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.NightSlateSurface
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.SavingsSimulatorViewModel
import com.example.viewmodel.SiteConsoleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class ConsoleTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
) {
    GATE_MONITOR(R.string.nav_gate_monitor, Icons.Filled.Videocam, Icons.Outlined.Videocam, "tab_gate_monitor"),
    RESIDENT(R.string.nav_resident, Icons.Filled.Home, Icons.Outlined.Home, "tab_resident"),
    MANAGEMENT(R.string.nav_management, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "tab_management"),
    SAVINGS(R.string.nav_savings, Icons.Filled.Savings, Icons.Outlined.Savings, "tab_savings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch Intent BEFORE Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            AkilliKapiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AkilliKapiRoot()
                }
            }
        }
    }
}

@Composable
private fun AkilliKapiRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedConsoleShell(currentUserId = uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedConsoleShell(
    currentUserId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val consoleViewModel: SiteConsoleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                SiteConsoleViewModel(
                    repository = SiteAccessRepository(context.applicationContext),
                    aiRepository = GateAiAnalyzerRepository()
                )
            }
        }
    )
    val savingsViewModel: SavingsSimulatorViewModel = viewModel(key = currentUserId)

    val uiState by consoleViewModel.uiState.collectAsStateWithLifecycle()
    val apartmentsState by consoleViewModel.apartmentsState.collectAsStateWithLifecycle()
    val platesState by consoleViewModel.vehiclePlatesState.collectAsStateWithLifecycle()
    val requestsState by consoleViewModel.gateRequestsState.collectAsStateWithLifecycle()
    val passesState by consoleViewModel.guestPassesState.collectAsStateWithLifecycle()
    val logsState by consoleViewModel.entryLogsState.collectAsStateWithLifecycle()
    val savingsState by savingsViewModel.state.collectAsStateWithLifecycle()

    val apartments = (apartmentsState as? StreamState.Success)?.data.orEmpty()
    val plates = (platesState as? StreamState.Success)?.data.orEmpty()
    val requests = (requestsState as? StreamState.Success)?.data.orEmpty()
    val passes = (passesState as? StreamState.Success)?.data.orEmpty()
    val logs = (logsState as? StreamState.Success)?.data.orEmpty()

    val pendingRequestCount = remember(requests) {
        requests.count { it.status == RequestStatus.PENDING.name }
    }

    val streamError = remember(apartmentsState, platesState, requestsState, passesState, logsState) {
        listOf(apartmentsState, platesState, requestsState, passesState, logsState)
            .filterIsInstance<StreamState.Error>()
            .firstOrNull()?.message
    }

    var currentTab by rememberSaveable { mutableStateOf(ConsoleTab.GATE_MONITOR) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            consoleViewModel.clearActionMessage()
        }
    }

    LaunchedEffect(streamError) {
        if (!streamError.isNullOrBlank()) {
            snackbarHostState.showSnackbar("Veri senkronizasyon hatası: $streamError")
        }
    }

    BackHandler(enabled = currentTab != ConsoleTab.GATE_MONITOR) {
        currentTab = ConsoleTab.GATE_MONITOR
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianCanvas,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = NightSlateSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldContainer,
                                border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    tint = EmeraldSignal,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = stringResource(currentTab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    },
                    actions = {
                        StatusPill(
                            text = if (uiState.barrierOpen) "AÇIK" else "AKTİF",
                            accentColor = EmeraldSignal,
                            containerColor = EmeraldContainer
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out),
                                tint = TextSecondary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = NightSlateSurface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        ConsoleTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTagName),
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingCount = if (tab == ConsoleTab.RESIDENT) pendingRequestCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldSignal,
                                    selectedTextColor = EmeraldSignal,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = NightSlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.padding(top = 12.dp))
                        ConsoleTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.testTagName),
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        pendingCount = if (tab == ConsoleTab.RESIDENT) pendingRequestCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldSignal,
                                    selectedTextColor = EmeraldSignal,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(ConsoleBorder)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        when (currentTab) {
                            ConsoleTab.GATE_MONITOR -> GateMonitorScreen(
                                uiState = uiState,
                                apartments = apartments,
                                activePasses = passes,
                                onAnalyzeBitmap = consoleViewModel::analyzeCameraFrame,
                                onSelectTargetUnit = consoleViewModel::selectTargetUnit,
                                onSendAnalysisRequest = consoleViewModel::sendGateRequestFromAnalysis,
                                onSendQuickIntercom = consoleViewModel::sendQuickIntercomRequest,
                                onVerifyPinOrQr = consoleViewModel::verifyPinOrQr,
                                onResetAiScan = consoleViewModel::resetAiScan,
                                onClearPinFeedback = consoleViewModel::clearPinFeedback
                            )

                            ConsoleTab.RESIDENT -> ResidentScreen(
                                selectedUnitFilter = uiState.activeResidentUnit,
                                apartments = apartments,
                                gateRequests = requests,
                                guestPasses = passes,
                                vehiclePlates = plates,
                                latestCreatedPass = uiState.latestCreatedPass,
                                onSelectUnitFilter = consoleViewModel::selectActiveResidentUnit,
                                onRespondToRequest = consoleViewModel::respondToGateRequest,
                                onCreateGuestPass = consoleViewModel::createGuestPass,
                                onRevokeGuestPass = consoleViewModel::revokeGuestPass,
                                onDismissLatestPass = consoleViewModel::clearLatestCreatedPass,
                                onAddPlate = consoleViewModel::addVehiclePlate,
                                onTogglePlateAutoOpen = consoleViewModel::togglePlateAutoOpen,
                                onDeletePlate = consoleViewModel::deleteVehiclePlate
                            )

                            ConsoleTab.MANAGEMENT -> ManagementScreen(
                                apartments = apartments,
                                vehiclePlates = plates,
                                entryLogs = logs,
                                aiBriefingState = uiState.aiBriefingState,
                                isBusy = uiState.isBusy,
                                onGenerateBriefing = consoleViewModel::generateSecurityBriefing,
                                onAddApartment = consoleViewModel::addApartment,
                                onDeleteApartment = consoleViewModel::deleteApartment,
                                onSeedStarterData = consoleViewModel::seedStarterSiteConfig
                            )

                            ConsoleTab.SAVINGS -> SavingsSimulatorScreen(
                                state = savingsState,
                                onUpdateApartments = savingsViewModel::updateApartmentCount,
                                onUpdateGuards = savingsViewModel::updateGuardCount,
                                onUpdateGuardCost = savingsViewModel::updateMonthlyCostPerGuard,
                                onUpdateAiOpsCost = savingsViewModel::updateAiMonthlyOpsCost,
                                onUpdateSetupCost = savingsViewModel::updateInitialSetupCost
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: ConsoleTab,
    selected: Boolean,
    pendingCount: Int
) {
    if (pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = CrimsonAlert,
                    contentColor = Color.White
                ) {
                    Text(pendingCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = stringResource(tab.labelRes)
            )
        }
    } else {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = stringResource(tab.labelRes)
        )
    }
}
