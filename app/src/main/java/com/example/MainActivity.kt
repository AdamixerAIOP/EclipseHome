package com.example

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ConnectivityObserver
import com.example.core.configureAppCheck
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.local.EclipseCacheDatabase
import com.example.data.model.AdminInvitation
import com.example.data.model.UiState
import com.example.data.remote.SmartHomeRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.components.EclipseBackdrop
import com.example.ui.screens.AdminsSosScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AutomationsScreen
import com.example.ui.screens.BluetoothAddDeviceSheet
import com.example.ui.screens.ConnectivityGateOverlay
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceToolsSheet
import com.example.ui.screens.EmergencySosSheet
import com.example.ui.screens.IncomingAdminInviteDialog
import com.example.ui.screens.InvitationRefusedPopupDialog
import com.example.ui.screens.OfflineCachedBanner
import com.example.ui.screens.OfflineInviteEmailFallbackDialog
import com.example.ui.screens.SensorsScreen
import com.example.ui.screens.buildAdminInviteEmailBody
import com.example.ui.theme.EclipseHomeTheme
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LavenderSoftWash
import com.example.ui.theme.MatteCardWhite
import com.example.ui.theme.MatteHairline
import com.example.ui.theme.VioletDeep
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.SmartHomeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Home),
    SENSORS("sensors", "Sensors", Icons.Rounded.Sensors),
    AUTOMATIONS("automations", "Routines", Icons.Rounded.Bolt),
    ASSISTANT("assistant", "AI", Icons.Rounded.AutoAwesome),
    ADMINS("admins", "Admins", Icons.Rounded.AdminPanelSettings)
}

private fun extractInviteIdFromIntent(intent: Intent?): String? {
    val uri = intent?.data ?: return null
    if (uri.scheme == "eclipsehome" && uri.host == "invite") {
        return uri.getQueryParameter("id")?.trim()?.takeIf { it.isNotBlank() }
    }
    return null
}

class MainActivity : ComponentActivity() {
    private var pendingInviteIdState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        pendingInviteIdState = extractInviteIdFromIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            )
        )

        setContent {
            EclipseHomeTheme {
                AppNavigation(
                    pendingDeepLinkInviteId = pendingInviteIdState,
                    onConsumeDeepLinkInviteId = { pendingInviteIdState = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractInviteIdFromIntent(intent)?.let { id ->
            pendingInviteIdState = id
        }
    }
}

@Composable
fun AppNavigation(
    pendingDeepLinkInviteId: String? = null,
    onConsumeDeepLinkInviteId: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("eclipse_home_prefs", Context.MODE_PRIVATE)
    }
    var guestModeActive by remember {
        mutableStateOf(prefs.getBoolean("guest_mode_active", false))
    }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    LaunchedEffect(user) {
        if (user != null && guestModeActive) {
            guestModeActive = false
            prefs.edit().putBoolean("guest_mode_active", false).apply()
        }
    }

    if (user != null) {
        key(user.uid) {
            EclipseHomeShell(
                currentUserId = user.uid,
                currentUserEmail = user.email.orEmpty(),
                currentUserName = user.displayName.orEmpty().ifBlank {
                    user.email?.substringBefore("@").orEmpty().ifBlank { "Home Member" }
                },
                isDeviceOnlyMode = false,
                pendingDeepLinkInviteId = pendingDeepLinkInviteId,
                onConsumeDeepLinkInviteId = onConsumeDeepLinkInviteId,
                onExitGuest = {}
            )
        }
    } else if (guestModeActive) {
        key(SmartHomeRepository.GUEST_USER_ID) {
            EclipseHomeShell(
                currentUserId = SmartHomeRepository.GUEST_USER_ID,
                currentUserEmail = "",
                currentUserName = "Guest User",
                isDeviceOnlyMode = true,
                pendingDeepLinkInviteId = pendingDeepLinkInviteId,
                onConsumeDeepLinkInviteId = onConsumeDeepLinkInviteId,
                onExitGuest = {
                    guestModeActive = false
                    prefs.edit().putBoolean("guest_mode_active", false).apply()
                }
            )
        }
    } else {
        AuthScreen(
            onAuthSuccess = {
                guestModeActive = false
                prefs.edit().putBoolean("guest_mode_active", false).apply()
            },
            onContinueAsGuest = {
                guestModeActive = true
                prefs.edit().putBoolean("guest_mode_active", true).apply()
            }
        )
    }
}

@Composable
private fun EclipseHomeShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    isDeviceOnlyMode: Boolean,
    pendingDeepLinkInviteId: String?,
    onConsumeDeepLinkInviteId: () -> Unit,
    onExitGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val connectivityObserver = remember(context) { ConnectivityObserver(context) }
    DisposableEffect(connectivityObserver) {
        onDispose { connectivityObserver.unregister() }
    }

    val repository = remember(context) {
        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
        val dao = EclipseCacheDatabase.getInstance(context.applicationContext).cacheDao()
        SmartHomeRepository(db, dao)
    }

    val smartHomeVm: SmartHomeViewModel = viewModel(
        key = "smart_home_$currentUserId",
        factory = viewModelFactory {
            initializer {
                checkNotNull(this[APPLICATION_KEY])
                SmartHomeViewModel(
                    repository = repository,
                    connectivityObserver = connectivityObserver,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName,
                    isDeviceOnlyMode = isDeviceOnlyMode
                )
            }
        }
    )

    val aiVm: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AiAssistantViewModel(SmartHomeAiAssistant(repository))
            }
        }
    )

    val isOnline by smartHomeVm.isOnline.collectAsStateWithLifecycle()
    val viewCachedOffline by smartHomeVm.viewCachedOffline.collectAsStateWithLifecycle()
    val householdState by smartHomeVm.householdState.collectAsStateWithLifecycle()
    val devices by smartHomeVm.effectiveDevices.collectAsStateWithLifecycle()
    val sensors by smartHomeVm.effectiveSensors.collectAsStateWithLifecycle()
    val routines by smartHomeVm.effectiveRoutines.collectAsStateWithLifecycle()
    val rules by smartHomeVm.effectiveRules.collectAsStateWithLifecycle()
    val admins by smartHomeVm.effectiveAdmins.collectAsStateWithLifecycle()
    val alerts by smartHomeVm.effectiveAlerts.collectAsStateWithLifecycle()
    val selectedRoom by smartHomeVm.selectedRoom.collectAsStateWithLifecycle()
    val feedbackMessage by smartHomeVm.feedbackMessage.collectAsStateWithLifecycle()
    val lanStatusByDeviceId by smartHomeVm.lanStatusByDeviceId.collectAsStateWithLifecycle()
    val outgoingInvitations by smartHomeVm.outgoingInvitations.collectAsStateWithLifecycle()
    val isCheckingInviteAccount by smartHomeVm.isCheckingInviteAccount.collectAsStateWithLifecycle()
    val adminInviteEmailError by smartHomeVm.adminInviteEmailError.collectAsStateWithLifecycle()
    val adminInviteSuccessTick by smartHomeVm.adminInviteSuccessTick.collectAsStateWithLifecycle()
    val pendingEmailDispatch by smartHomeVm.pendingEmailDispatch.collectAsStateWithLifecycle()
    val activeIncomingInvitation by smartHomeVm.activeIncomingInvitation.collectAsStateWithLifecycle()
    val refusedInvitationPopup by smartHomeVm.refusedInvitationPopup.collectAsStateWithLifecycle()
    val isRespondingToInvite by smartHomeVm.isRespondingToInvite.collectAsStateWithLifecycle()

    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val aiInputState by aiVm.inputState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showSosSheet by remember { mutableStateOf(false) }
    var addDeviceFromSensors by remember { mutableStateOf<Boolean?>(null) }
    var activeToolsDeviceId by remember { mutableStateOf<String?>(null) }
    var fallbackEmailInvite by remember { mutableStateOf<AdminInvitation?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingDeepLinkInviteId, isOnline, isDeviceOnlyMode) {
        val inviteId = pendingDeepLinkInviteId
        if (!inviteId.isNullOrBlank() && isOnline && !isDeviceOnlyMode) {
            smartHomeVm.openInvitationFromDeepLink(inviteId)
            onConsumeDeepLinkInviteId()
        }
    }

    LaunchedEffect(pendingEmailDispatch) {
        val invite = pendingEmailDispatch ?: return@LaunchedEffect
        val body = buildAdminInviteEmailBody(invite)
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(invite.inviteeEmail)}")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(invite.inviteeEmail))
            putExtra(
                Intent.EXTRA_SUBJECT,
                "EclipseHome Admin Invitation from ${invite.inviterEmail}"
            )
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(emailIntent)
        } catch (_: ActivityNotFoundException) {
            fallbackEmailInvite = invite
        } finally {
            smartHomeVm.consumePendingEmailDispatch()
        }
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            smartHomeVm.clearFeedback()
        }
    }

    if (currentTab != AppTab.DASHBOARD) {
        BackHandler { currentTab = AppTab.DASHBOARD }
    }

    if (!isOnline && viewCachedOffline) {
        BackHandler { smartHomeVm.setViewCachedOffline(false) }
    }

    val showOfflineGate = !isOnline && !viewCachedOffline
    val readOnlyOffline = !isOnline && viewCachedOffline

    if (showOfflineGate) {
        ConnectivityGateOverlay(
            cachedDeviceCount = devices.size,
            cachedSensorCount = sensors.size,
            cachedAdminCount = admins.size,
            onRetryConnection = {
                val connected = smartHomeVm.retryConnection()
                if (!connected) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Still offline. Please check Wi-Fi or mobile data.")
                    }
                }
            },
            onOpenCachedMode = { smartHomeVm.setViewCachedOffline(true) },
            onOpenEmergencySos = { showSosSheet = true }
        )
    } else {
        val householdName = (householdState as? UiState.Success)?.data?.name ?: "Eclipse Residence"

        EclipseBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            Column {
                                androidx.compose.material3.HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MatteHairline
                                )
                                NavigationBar(
                                    containerColor = MatteCardWhite,
                                    contentColor = InkPrimary,
                                    tonalElevation = 0.dp
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = VioletDeep,
                                                selectedTextColor = VioletDeep,
                                                indicatorColor = LavenderSoftWash,
                                                unselectedIconColor = InkSecondary,
                                                unselectedTextColor = InkSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.route}")
                                        )
                                    }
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
                                containerColor = MatteCardWhite,
                                contentColor = InkPrimary
                            ) {
                                AppTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = VioletDeep,
                                            selectedTextColor = VioletDeep,
                                            indicatorColor = LavenderSoftWash,
                                            unselectedIconColor = InkSecondary,
                                            unselectedTextColor = InkSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                            androidx.compose.material3.VerticalDivider(
                                thickness = 1.dp,
                                color = MatteHairline
                            )
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                            if (readOnlyOffline) {
                                OfflineCachedBanner(
                                    onReturnToGate = { smartHomeVm.setViewCachedOffline(false) },
                                    onOpenSos = { showSosSheet = true }
                                )
                            }

                            if (isOnline && householdState is UiState.Loading && devices.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .safeDrawingPadding(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = VioletDeep)
                                        Text(
                                            text = "Syncing your smart home…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = InkSecondary,
                                            modifier = Modifier.padding(top = 12.dp)
                                        )
                                    }
                                }
                            } else {
                                when (currentTab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        householdName = householdName,
                                        devices = devices,
                                        sensors = sensors,
                                        routines = routines,
                                        alerts = alerts,
                                        selectedRoom = selectedRoom,
                                        readOnlyOffline = readOnlyOffline,
                                        isDeviceOnlyMode = isDeviceOnlyMode,
                                        onSelectRoom = smartHomeVm::selectRoom,
                                        onToggleDevice = smartHomeVm::toggleDevice,
                                        onAdjustDeviceValue = smartHomeVm::setDeviceNumericValue,
                                        onRunRoutine = smartHomeVm::runRoutine,
                                        onOpenAddDevice = { addDeviceFromSensors = false },
                                        onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                        onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                        onOpenSosSheet = { showSosSheet = true },
                                        onOpenRoutinesTab = { currentTab = AppTab.AUTOMATIONS }
                                    )

                                    AppTab.SENSORS -> SensorsScreen(
                                        sensors = sensors,
                                        readOnlyOffline = readOnlyOffline,
                                        isDeviceOnlyMode = isDeviceOnlyMode,
                                        onSimulateSensorReading = smartHomeVm::updateSensorReading,
                                        onOpenAddDevice = { addDeviceFromSensors = true }
                                    )

                                    AppTab.AUTOMATIONS -> AutomationsScreen(
                                        routines = routines,
                                        rules = rules,
                                        sensors = sensors,
                                        devices = devices,
                                        readOnlyOffline = readOnlyOffline,
                                        onRunRoutine = smartHomeVm::runRoutine,
                                        onCreateRoutine = smartHomeVm::createRoutine,
                                        onToggleRule = smartHomeVm::toggleRule,
                                        onCreateRule = smartHomeVm::createRule
                                    )

                                    AppTab.ASSISTANT -> AiAssistantScreen(
                                        messages = aiMessages,
                                        inputState = aiInputState,
                                        readOnlyOffline = readOnlyOffline,
                                        onSendPrompt = { prompt ->
                                            aiVm.sendMessage(
                                                prompt = prompt,
                                                household = smartHomeVm.currentHousehold(),
                                                devices = devices,
                                                sensors = sensors,
                                                routines = routines,
                                                rules = rules
                                            )
                                        }
                                    )

                                    AppTab.ADMINS -> AdminsSosScreen(
                                        currentUserEmail = currentUserEmail,
                                        admins = admins,
                                        outgoingInvitations = outgoingInvitations,
                                        alerts = alerts,
                                        readOnlyOffline = readOnlyOffline,
                                        isDeviceOnlyMode = isDeviceOnlyMode,
                                        isCheckingInviteAccount = isCheckingInviteAccount,
                                        adminInviteEmailError = adminInviteEmailError,
                                        adminInviteSuccessTick = adminInviteSuccessTick,
                                        onClearInviteError = smartHomeVm::clearAdminInviteEmailError,
                                        onAddAdmin = smartHomeVm::addAdminContact,
                                        onRemoveAdmin = smartHomeVm::removeAdmin,
                                        onOpenSosSheet = { showSosSheet = true },
                                        onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                        onRequireGoogleSignIn = onExitGuest,
                                        onSignOut = {
                                            if (isDeviceOnlyMode) {
                                                onExitGuest()
                                            } else {
                                                scope.launch {
                                                    withContext(NonCancellable) {
                                                        smartHomeVm.markOfflineBeforeSignOut()
                                                    }
                                                    signOutUser(credentialManager, scope)
                                                }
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
    }

    val fromSensors = addDeviceFromSensors
    if (fromSensors != null) {
        BluetoothAddDeviceSheet(
            openedFromSensors = fromSensors,
            onDismiss = { addDeviceFromSensors = null },
            onLinkDevice = smartHomeVm::linkBluetoothOrManualDevice
        )
    }

    val toolsDevice = activeToolsDeviceId?.let { targetId ->
        devices.firstOrNull { it.id == targetId }
    }
    if (toolsDevice != null) {
        DeviceToolsSheet(
            device = toolsDevice,
            readOnlyOffline = readOnlyOffline,
            lanStatus = lanStatusByDeviceId[toolsDevice.id],
            onTestLan = { smartHomeVm.testDeviceLan(toolsDevice) },
            onDismiss = { activeToolsDeviceId = null },
            onUpdateTools = { powerOn, numericValue, toolsMap ->
                smartHomeVm.updateDeviceTools(toolsDevice, powerOn, numericValue, toolsMap)
            },
            onUnlinkDevice = {
                smartHomeVm.removeDevice(toolsDevice)
                activeToolsDeviceId = null
            }
        )
    }

    if (showSosSheet) {
        EmergencySosSheet(
            isOnline = isOnline,
            isDeviceOnlyMode = isDeviceOnlyMode,
            senderName = currentUserName,
            admins = admins,
            onDismiss = { showSosSheet = false },
            onSendOnlineSos = smartHomeVm::broadcastOnlineSos,
            resolveAdminPhones = smartHomeVm::resolveAdminPhonesOfflineSafe
        )
    }

    val incomingInvite = activeIncomingInvitation
    if (incomingInvite != null && !isDeviceOnlyMode) {
        IncomingAdminInviteDialog(
            invitation = incomingInvite,
            isResponding = isRespondingToInvite,
            onAccept = { smartHomeVm.respondToIncomingInvitation(incomingInvite, accept = true) },
            onRefuse = { smartHomeVm.respondToIncomingInvitation(incomingInvite, accept = false) }
        )
    }

    val refusedInvite = refusedInvitationPopup
    if (refusedInvite != null && !isDeviceOnlyMode) {
        InvitationRefusedPopupDialog(
            invitation = refusedInvite,
            onDismiss = { smartHomeVm.dismissRefusedInvitationPopup(refusedInvite) }
        )
    }

    val fallbackInvite = fallbackEmailInvite
    if (fallbackInvite != null) {
        OfflineInviteEmailFallbackDialog(
            invitation = fallbackInvite,
            context = context,
            onDismiss = { fallbackEmailInvite = null },
            onCopiedLink = {
                scope.launch {
                    snackbarHostState.showSnackbar("Invitation link copied")
                }
            }
        )
    }
}


