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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ConnectivityObserver
import com.example.core.EclipseAccessibilityService
import com.example.core.EncryptedWalletStore
import com.example.core.configureAppCheck
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.ai.UraniumMediaEngine
import com.example.data.local.EclipseCacheDatabase
import com.example.data.model.AdminInvitation
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.ThemeModeSetting
import com.example.data.model.UiState
import com.example.data.remote.EclipseCloudRepository
import com.example.data.remote.SmartHomeRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.components.EclipseBackdrop
import com.example.ui.components.FloatingLiquidGlassNavBar
import com.example.ui.components.FloatingNavItem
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
import com.example.ui.screens.PlansAndRewardsSheet
import com.example.ui.screens.SensorsScreen
import com.example.ui.screens.StudioSheetSection
import com.example.ui.screens.buildAdminInviteEmailBody
import com.example.ui.theme.EclipseHomeTheme
import com.example.ui.theme.resolveEclipsePalette
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.EclipseAccountViewModel
import com.example.ui.viewmodel.SmartHomeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    SENSORS("sensors", "Sensors", Icons.Rounded.Sensors, Icons.Outlined.Sensors),
    AUTOMATIONS("automations", "Routines", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    ASSISTANT("assistant", "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    ADMINS("admins", "Admins", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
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
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            AppNavigation(
                pendingDeepLinkInviteId = pendingInviteIdState,
                onConsumeDeepLinkInviteId = { pendingInviteIdState = null }
            )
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
    var authenticatedUser by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { fbAuth ->
            authenticatedUser = fbAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = authenticatedUser ?: currentUser ?: auth.currentUser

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
                currentEmailVerified = user.isEmailVerified,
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
                currentEmailVerified = false,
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
        EclipseHomeTheme {
            AuthScreen(
                onAuthSuccess = {
                    authenticatedUser = Firebase.auth.currentUser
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
}

@Composable
private fun EclipseHomeShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    currentEmailVerified: Boolean,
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

    val walletStore = remember(context) {
        EncryptedWalletStore(context.applicationContext)
    }

    val cloudRepository = remember(context, walletStore) {
        EclipseCloudRepository(context.applicationContext, walletStore)
    }

    val mediaEngine = remember(context) {
        UraniumMediaEngine(context.applicationContext)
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

    val accountVm: EclipseAccountViewModel = viewModel(
        key = "account_$currentUserId",
        factory = viewModelFactory {
            initializer {
                EclipseAccountViewModel(
                    appContext = context.applicationContext,
                    walletStore = walletStore,
                    cloudRepository = cloudRepository,
                    mediaEngine = mediaEngine,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentEmailVerified = currentEmailVerified
                )
            }
        }
    )

    val aiVm: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AiAssistantViewModel(
                    appContext = context.applicationContext,
                    assistant = SmartHomeAiAssistant(context.applicationContext, repository),
                    walletStore = walletStore
                )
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
    val upgradePromptEvent by smartHomeVm.upgradePromptEvent.collectAsStateWithLifecycle()
    val lanStatusByDeviceId by smartHomeVm.lanStatusByDeviceId.collectAsStateWithLifecycle()
    val outgoingInvitations by smartHomeVm.outgoingInvitations.collectAsStateWithLifecycle()
    val isCheckingInviteAccount by smartHomeVm.isCheckingInviteAccount.collectAsStateWithLifecycle()
    val adminInviteEmailError by smartHomeVm.adminInviteEmailError.collectAsStateWithLifecycle()
    val adminInviteSuccessTick by smartHomeVm.adminInviteSuccessTick.collectAsStateWithLifecycle()
    val pendingEmailDispatch by smartHomeVm.pendingEmailDispatch.collectAsStateWithLifecycle()
    val activeIncomingInvitation by smartHomeVm.activeIncomingInvitation.collectAsStateWithLifecycle()
    val refusedInvitationPopup by smartHomeVm.refusedInvitationPopup.collectAsStateWithLifecycle()
    val isRespondingToInvite by smartHomeVm.isRespondingToInvite.collectAsStateWithLifecycle()

    val walletState by accountVm.walletState.collectAsStateWithLifecycle()
    val preferences by accountVm.preferences.collectAsStateWithLifecycle()
    val aiThreads by accountVm.aiThreads.collectAsStateWithLifecycle()
    val activityLogs by accountVm.activityLogs.collectAsStateWithLifecycle()
    val linkedEcosystems by accountVm.linkedEcosystems.collectAsStateWithLifecycle()
    val accountFeedback by accountVm.feedbackMessage.collectAsStateWithLifecycle()
    val isGeneratingLogo by accountVm.isGeneratingLogo.collectAsStateWithLifecycle()

    val selectedAiModel by aiVm.selectedModel.collectAsStateWithLifecycle()
    val creationMode by aiVm.creationMode.collectAsStateWithLifecycle()
    val attachments by aiVm.attachments.collectAsStateWithLifecycle()
    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val liveMessages by aiVm.liveReplies.collectAsStateWithLifecycle()
    val aiInputState by aiVm.inputState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showSosSheet by remember { mutableStateOf(false) }
    var addDeviceFromSensors by remember { mutableStateOf<Boolean?>(null) }
    var activeToolsDeviceId by remember { mutableStateOf<String?>(null) }
    var fallbackEmailInvite by remember { mutableStateOf<AdminInvitation?>(null) }
    var activeStudioSection by remember { mutableStateOf<StudioSheetSection?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val resolvedPalette = remember(preferences, walletState.isPremium) {
        resolveEclipsePalette(
            themeMode = ThemeModeSetting.fromRaw(preferences.themeMode),
            customPreset = CustomThemePreset.fromRaw(preferences.customThemePreset),
            customPrimaryHex = preferences.customPrimaryHex,
            customAccentHex = preferences.customAccentHex,
            customSurfaceHex = preferences.customSurfaceHex,
            customDarkSurface = preferences.customDarkSurface,
            animationStyle = AnimationStyleSetting.fromRaw(preferences.animationStyle),
            ambientMotionEnabled = preferences.ambientMotionEnabled,
            isPremium = walletState.isPremium
        )
    }

    val activity = context as? ComponentActivity
    LaunchedEffect(resolvedPalette.isDark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (resolvedPalette.isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            },
            navigationBarStyle = if (resolvedPalette.isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                )
            }
        )
    }

    // Streak & Daily Coin Tracking (>= 30s active OR >= 15 app opens/day)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                accountVm.onAppForeground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycleOwner, currentUserId) {
        while (true) {
            delay(5_000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                accountVm.onForegroundTick()
            }
        }
    }

    LaunchedEffect(preferences.selectedAiModel, walletState.isPremium) {
        val preferred = EclipseAiModel.fromId(preferences.selectedAiModel)
        if (!preferred.requiresPremium || walletState.isPremium) {
            if (selectedAiModel != preferred) {
                aiVm.selectModel(preferred)
            }
        }
    }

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

    LaunchedEffect(accountFeedback) {
        val msg = accountFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            accountVm.clearFeedback()
        }
    }

    LaunchedEffect(upgradePromptEvent) {
        if (!upgradePromptEvent.isNullOrBlank()) {
            activeStudioSection = StudioSheetSection.PLANS_COINS
            smartHomeVm.clearUpgradePromptEvent()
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

    EclipseHomeTheme(palette = resolvedPalette) {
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
                    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val floatingBarClearance = if (useRail) 24.dp else 98.dp + navBarBottomInset
                    val floatingNavItems = remember {
                        AppTab.entries.map { tab ->
                            FloatingNavItem(
                                route = tab.route,
                                label = tab.label,
                                selectedIcon = tab.selectedIcon,
                                unselectedIcon = tab.unselectedIcon,
                                testTag = "nav_${tab.route}"
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(
                                    if (useRail) {
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                        )
                                    } else {
                                        WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                        )
                                    }
                                )
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = resolvedPalette.cardColor,
                                    contentColor = resolvedPalette.inkPrimary
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = resolvedPalette.navSelectedTint,
                                                selectedTextColor = resolvedPalette.navSelectedTint,
                                                indicatorColor = resolvedPalette.lavenderWash,
                                                unselectedIconColor = resolvedPalette.navUnselectedTint,
                                                unselectedTextColor = resolvedPalette.navUnselectedTint
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.route}")
                                        )
                                    }
                                }
                                VerticalDivider(
                                    thickness = 1.dp,
                                    color = resolvedPalette.hairline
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
                                            CircularProgressIndicator(color = resolvedPalette.primaryDeep)
                                            Text(
                                                text = "Syncing your smart home…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = resolvedPalette.inkSecondary,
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
                                            customBadgeBase64 = preferences.customBadgeBase64,
                                            walletState = walletState,
                                            onOpenStudio = { activeStudioSection = StudioSheetSection.PLANS_COINS },
                                            onSelectRoom = smartHomeVm::selectRoom,
                                            onToggleDevice = smartHomeVm::toggleDevice,
                                            onAdjustDeviceValue = smartHomeVm::setDeviceNumericValue,
                                            onRunRoutine = smartHomeVm::runRoutine,
                                            onOpenAddDevice = { addDeviceFromSensors = false },
                                            onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                            onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                            onOpenSosSheet = { showSosSheet = true },
                                            onOpenRoutinesTab = { currentTab = AppTab.AUTOMATIONS },
                                            extraBottomPadding = floatingBarClearance
                                        )

                                        AppTab.SENSORS -> SensorsScreen(
                                            sensors = sensors,
                                            readOnlyOffline = readOnlyOffline,
                                            isDeviceOnlyMode = isDeviceOnlyMode,
                                            onSimulateSensorReading = smartHomeVm::updateSensorReading,
                                            onOpenAddDevice = { addDeviceFromSensors = true },
                                            extraBottomPadding = floatingBarClearance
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
                                            onCreateRule = smartHomeVm::createRule,
                                            extraBottomPadding = floatingBarClearance
                                        )

                                        AppTab.ASSISTANT -> AiAssistantScreen(
                                            userDisplayName = currentUserName,
                                            customBadgeBase64 = preferences.customBadgeBase64,
                                            selectedModel = selectedAiModel,
                                            creationMode = creationMode,
                                            attachments = attachments,
                                            messages = aiMessages,
                                            liveMessages = liveMessages,
                                            inputState = aiInputState,
                                            devices = devices,
                                            walletState = walletState,
                                            readOnlyOffline = readOnlyOffline,
                                            isModelLocked = { model ->
                                                aiVm.isModelLocked(
                                                    model = model,
                                                    isPremium = walletState.isPremium,
                                                    freeTokensRemaining = walletState.freeTokensRemaining
                                                )
                                            },
                                            lockReasonFor = { model ->
                                                aiVm.lockReason(
                                                    model = model,
                                                    isPremium = walletState.isPremium,
                                                    freeTokensRemaining = walletState.freeTokensRemaining
                                                )
                                            },
                                            onSelectModel = { model ->
                                                aiVm.selectModel(model)
                                                accountVm.saveSelectedAiModel(model)
                                            },
                                            onSelectCreationMode = aiVm::selectCreationMode,
                                            onAttachFileUri = { uri ->
                                                aiVm.attachFile(uri) { err ->
                                                    scope.launch { snackbarHostState.showSnackbar(err) }
                                                }
                                            },
                                            onRemoveAttachment = aiVm::removeAttachment,
                                            onNewChat = aiVm::startNewChat,
                                            onSendPrompt = { prompt ->
                                                aiVm.sendMessage(
                                                    prompt = prompt,
                                                    household = smartHomeVm.currentHousehold(),
                                                    devices = devices,
                                                    sensors = sensors,
                                                    routines = routines,
                                                    rules = rules,
                                                    isPremium = walletState.isPremium,
                                                    onNeedUpgrade = {
                                                        activeStudioSection = StudioSheetSection.PLANS_COINS
                                                    },
                                                    onNeedAccessibility = {
                                                        EclipseAccessibilityService.openAccessibilitySettings(context)
                                                    },
                                                    onTokensConsumed = {
                                                        accountVm.pushWalletStateAfterAiConsumption()
                                                    },
                                                    onPersistThreadIfPremium = { id, title, modelId, preview, jsonStr ->
                                                        accountVm.saveAiThreadIfPremium(id, title, modelId, preview, jsonStr)
                                                    },
                                                    onRecordActivityIfPremium = { cat, title, details ->
                                                        accountVm.recordActivity(cat, title, details)
                                                    }
                                                )
                                            },
                                            onSendLiveTurn = { livePrompt, camBmp, screenBmp, onReply ->
                                                aiVm.sendLiveTurn(
                                                    prompt = livePrompt,
                                                    cameraBitmap = camBmp,
                                                    screenBitmap = screenBmp,
                                                    household = smartHomeVm.currentHousehold(),
                                                    devices = devices,
                                                    sensors = sensors,
                                                    routines = routines,
                                                    rules = rules,
                                                    onReplyReady = onReply
                                                )
                                            },
                                            onSetGeneratedLogoBadge = { bmp ->
                                                accountVm.applyCustomLogoBitmap(bmp)
                                            },
                                            onOpenStudioSection = { section ->
                                                activeStudioSection = section
                                            },
                                            extraBottomPadding = floatingBarClearance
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
                                            onAddAdmin = { name, email, phone, role ->
                                                smartHomeVm.addAdminContact(
                                                    displayName = name,
                                                    email = email,
                                                    phone = phone,
                                                    roleLabel = role,
                                                    isPremium = walletState.isPremium
                                                )
                                            },
                                            onRemoveAdmin = smartHomeVm::removeAdmin,
                                            onOpenSosSheet = { showSosSheet = true },
                                            onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                            onRequireGoogleSignIn = onExitGuest,
                                            isPremium = walletState.isPremium,
                                            onOpenStudio = { activeStudioSection = StudioSheetSection.PLANS_COINS },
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
                                            },
                                            extraBottomPadding = floatingBarClearance
                                        )
                                    }
                                }
                            }
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    bottom = if (useRail) 16.dp else floatingBarClearance + 4.dp,
                                    start = 16.dp,
                                    end = 16.dp
                                )
                        )

                        if (!useRail) {
                            FloatingLiquidGlassNavBar(
                                items = floatingNavItems,
                                selectedIndex = AppTab.entries.indexOf(currentTab),
                                onSelectIndex = { index -> currentTab = AppTab.entries[index] },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            )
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
                onLinkDevice = { name, room, type, addr, kind, ip, port, ensureSensor ->
                    smartHomeVm.linkBluetoothOrManualDevice(
                        name = name,
                        room = room,
                        type = type,
                        bluetoothAddress = addr,
                        connectionKind = kind,
                        ipAddress = ip,
                        ipPort = port,
                        ensureSensorEntry = ensureSensor,
                        isPremium = walletState.isPremium
                    )
                }
            )
        }

        val toolsDevice = activeToolsDeviceId?.let { targetId ->
            devices.firstOrNull { it.id == targetId }
        }
        if (toolsDevice != null) {
            DeviceToolsSheet(
                device = toolsDevice,
                readOnlyOffline = readOnlyOffline,
                isPremium = walletState.isPremium,
                lanStatus = lanStatusByDeviceId[toolsDevice.id],
                onTestLan = { smartHomeVm.testDeviceLan(toolsDevice) },
                onApplyCustomFunction = { fn ->
                    smartHomeVm.applyCustomDeviceFunction(toolsDevice, fn)
                },
                onAddCustomFunction = { fnName, desc, power, num, mode ->
                    smartHomeVm.addCustomDeviceFunction(
                        device = toolsDevice,
                        functionName = fnName,
                        description = desc,
                        targetPowerOn = power,
                        targetNumericValue = num,
                        modeOrInput = mode,
                        isPremium = walletState.isPremium
                    )
                },
                onRequestUpgrade = { activeStudioSection = StudioSheetSection.PLANS_COINS },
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

        val studioSection = activeStudioSection
        if (studioSection != null) {
            PlansAndRewardsSheet(
                initialSection = studioSection,
                currentUserEmail = currentUserEmail,
                walletState = walletState,
                preferences = preferences,
                aiThreads = aiThreads,
                activityLogs = activityLogs,
                linkedEcosystems = linkedEcosystems,
                isGeneratingLogo = isGeneratingLogo,
                onRedeemPremium = accountVm::redeemPremiumWithCoins,
                onSelectThemeMode = accountVm::setThemeMode,
                onSelectCustomPreset = accountVm::applyCustomThemePreset,
                onSetAnimationStyle = accountVm::setAnimationStyle,
                onSelectLauncherPreset = accountVm::setLauncherLogoPreset,
                onImportCustomLogoUri = accountVm::importCustomLogoFromUri,
                onGenerateCustomLogoPrompt = accountVm::generateCustomLogoWithUranium,
                onClearCustomLogo = accountVm::clearCustomLogoBadge,
                onToggleEcosystem = { eco, link, label ->
                    accountVm.toggleTrustedEcosystem(eco, link, label, devices.size)
                },
                onLoadAiThread = { thread ->
                    aiVm.loadSavedThread(thread)
                    currentTab = AppTab.ASSISTANT
                },
                onRequireGoogleSignIn = {
                    activeStudioSection = null
                    onExitGuest()
                },
                isGuestMode = isDeviceOnlyMode,
                onDismiss = { activeStudioSection = null }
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
}
