package com.adamixeraiop.android.eclipsehome

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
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
import com.adamixeraiop.android.eclipsehome.core.BetaFeaturesStore
import com.adamixeraiop.android.eclipsehome.core.ConnectivityObserver
import com.adamixeraiop.android.eclipsehome.core.EcoRouteResult
import com.adamixeraiop.android.eclipsehome.core.EclipseAccessibilityService
import com.adamixeraiop.android.eclipsehome.core.EclipseDeviceAdminReceiver
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator
import com.adamixeraiop.android.eclipsehome.core.EclipseQuickActionIntents
import com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.EnergyTelemetryEngine
import com.adamixeraiop.android.eclipsehome.core.LostDeviceAlarmController
import com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker
import com.adamixeraiop.android.eclipsehome.core.configureAppCheck
import com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumMediaEngine
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.data.model.AnimationStyleSetting
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.UiState
import com.adamixeraiop.android.eclipsehome.data.remote.EclipseCloudRepository
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import com.adamixeraiop.android.eclipsehome.ui.auth.AuthScreen
import com.adamixeraiop.android.eclipsehome.ui.auth.authStateFlow
import com.adamixeraiop.android.eclipsehome.ui.auth.signOutUser
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseBackdrop
import com.adamixeraiop.android.eclipsehome.ui.components.FloatingLiquidGlassNavBar
import com.adamixeraiop.android.eclipsehome.ui.components.FloatingNavItem
import com.adamixeraiop.android.eclipsehome.ui.components.HighRiskActionConfirmDialog
import com.adamixeraiop.android.eclipsehome.ui.components.ManagePinnedPromptsDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.AiAssistantScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.AutomationsScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.BluetoothAddDeviceSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.CreateRoutineOverlay
import com.adamixeraiop.android.eclipsehome.ui.screens.OfflineMissingDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.DashboardScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.DeviceToolsSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.DevicesHubScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.EclipseMapScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.EmergencySosSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.EnergyDashboardSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftReceivedPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.GiftSubscriptionDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.IncomingAdminInviteDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.InsufficientCoinsDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.InvitationRefusedPopupDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.LostDeviceLocateScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.MenuHubScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.OfflineCachedBanner
import com.adamixeraiop.android.eclipsehome.ui.screens.OfflineInviteEmailFallbackDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.PlansAndRewardsSheet
import com.adamixeraiop.android.eclipsehome.ui.screens.PremiumHomeScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.StudioSheetSection
import com.adamixeraiop.android.eclipsehome.ui.screens.TrialExpiredDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.TrialStartPromptDialog
import com.adamixeraiop.android.eclipsehome.ui.screens.VirtualHouseMapScreen
import com.adamixeraiop.android.eclipsehome.ui.screens.buildAdminInviteEmailBody
import com.adamixeraiop.android.eclipsehome.ui.screens.readBatteryPercent
import com.adamixeraiop.android.eclipsehome.ui.screens.resolveDeviceFriendlyName
import com.adamixeraiop.android.eclipsehome.ui.screens.resolveHostTrackerDeviceId
import com.adamixeraiop.android.eclipsehome.ui.theme.DarkEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.resolveEclipsePalette
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiAssistantViewModel
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.EclipseAccountViewModel
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.SmartHomeViewModel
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
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    DEVICES("devices", "Devices", Icons.Rounded.DevicesOther, Icons.Outlined.DevicesOther),
    ROUTINES("routines", "Routines", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    AI("ai", "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    MAP("map", "Map", Icons.Rounded.Map, Icons.Outlined.Map),
    MENU("menu", "Menu", Icons.Rounded.Menu, Icons.Outlined.Menu);

    companion object {
        fun visibleTabs(isBetaBuild: Boolean = true): List<AppTab> =
            if (isBetaBuild) entries else entries.filterNot { it == MAP }
    }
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
    private var pendingHpsThreatIdState by mutableStateOf<String?>(null)
    private var pendingOpenTabRouteState by mutableStateOf<String?>(null)
    private var pendingQuickActionState by mutableStateOf<String?>(null)
    private var pendingLaunchPromptState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        pendingInviteIdState = extractInviteIdFromIntent(intent)
        pendingHpsThreatIdState = intent?.getStringExtra(com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard.EXTRA_OPEN_HPS_THREAT_ID)
        captureQuickActionExtras(intent)
        com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard.loadStatus(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            AppNavigation(
                pendingDeepLinkInviteId = pendingInviteIdState,
                onConsumeDeepLinkInviteId = { pendingInviteIdState = null },
                pendingHpsThreatId = pendingHpsThreatIdState,
                onConsumeHpsThreatId = { pendingHpsThreatIdState = null },
                pendingOpenTabRoute = pendingOpenTabRouteState,
                pendingQuickAction = pendingQuickActionState,
                pendingLaunchPrompt = pendingLaunchPromptState,
                onConsumeQuickActionExtras = {
                    pendingOpenTabRouteState = null
                    pendingQuickActionState = null
                    pendingLaunchPromptState = null
                }
            )
        }

        // Non-blocking background token verification so Diagnostics reflects real attestation state
        lifecycleScope.launch {
            com.adamixeraiop.android.eclipsehome.core.verifyAppCheckToken(forceRefresh = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        extractInviteIdFromIntent(intent)?.let { id ->
            pendingInviteIdState = id
        }
        intent.getStringExtra(com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard.EXTRA_OPEN_HPS_THREAT_ID)?.let { threatId ->
            pendingHpsThreatIdState = threatId
        }
        captureQuickActionExtras(intent)
    }

    private fun captureQuickActionExtras(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra(EclipseQuickActionIntents.EXTRA_OPEN_TAB)?.let {
            pendingOpenTabRouteState = it
        }
        intent.getStringExtra(EclipseQuickActionIntents.EXTRA_QUICK_ACTION)?.let {
            pendingQuickActionState = it
        }
        intent.getStringExtra(EclipseQuickActionIntents.EXTRA_LAUNCH_PROMPT)?.let {
            pendingLaunchPromptState = it
        }
    }
}

@Composable
fun AppNavigation(
    pendingDeepLinkInviteId: String? = null,
    onConsumeDeepLinkInviteId: () -> Unit = {},
    pendingHpsThreatId: String? = null,
    onConsumeHpsThreatId: () -> Unit = {},
    pendingOpenTabRoute: String? = null,
    pendingQuickAction: String? = null,
    pendingLaunchPrompt: String? = null,
    onConsumeQuickActionExtras: () -> Unit = {}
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
        val resolvedEmail = user.email?.trim()?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { info ->
                info.email?.trim()?.takeIf { it.isNotBlank() }
            }.orEmpty()
        key(user.uid) {
            EclipseHomeShell(
                currentUserId = user.uid,
                currentUserEmail = resolvedEmail,
                currentUserName = user.displayName.orEmpty().ifBlank {
                    resolvedEmail.substringBefore("@").ifBlank { "Home Member" }
                },
                currentEmailVerified = user.isEmailVerified,
                isDeviceOnlyMode = false,
                pendingDeepLinkInviteId = pendingDeepLinkInviteId,
                onConsumeDeepLinkInviteId = onConsumeDeepLinkInviteId,
                pendingHpsThreatId = pendingHpsThreatId,
                onConsumeHpsThreatId = onConsumeHpsThreatId,
                pendingOpenTabRoute = pendingOpenTabRoute,
                pendingQuickAction = pendingQuickAction,
                pendingLaunchPrompt = pendingLaunchPrompt,
                onConsumeQuickActionExtras = onConsumeQuickActionExtras,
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
                pendingHpsThreatId = pendingHpsThreatId,
                onConsumeHpsThreatId = onConsumeHpsThreatId,
                pendingOpenTabRoute = pendingOpenTabRoute,
                pendingQuickAction = pendingQuickAction,
                pendingLaunchPrompt = pendingLaunchPrompt,
                onConsumeQuickActionExtras = onConsumeQuickActionExtras,
                onExitGuest = {
                    guestModeActive = false
                    prefs.edit().putBoolean("guest_mode_active", false).apply()
                }
            )
        }
    } else {
        EclipseHomeTheme(palette = DarkEclipsePalette) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EclipseHomeShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    currentEmailVerified: Boolean,
    isDeviceOnlyMode: Boolean,
    pendingDeepLinkInviteId: String?,
    onConsumeDeepLinkInviteId: () -> Unit,
    pendingHpsThreatId: String? = null,
    onConsumeHpsThreatId: () -> Unit = {},
    pendingOpenTabRoute: String? = null,
    pendingQuickAction: String? = null,
    pendingLaunchPrompt: String? = null,
    onConsumeQuickActionExtras: () -> Unit = {},
    onExitGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val connectivityObserver = remember(context) { ConnectivityObserver(context) }
    DisposableEffect(connectivityObserver) {
        onDispose { connectivityObserver.unregister() }
    }

    val dao = remember(context) {
        EclipseCacheDatabase.getInstance(context.applicationContext).cacheDao()
    }

    val repository = remember(context, dao) {
        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
        SmartHomeRepository(db, dao)
    }

    val walletStore = remember(context) {
        EncryptedWalletStore.getInstance(context.applicationContext)
    }

    val cloudRepository = remember(context, walletStore) {
        EclipseCloudRepository(context.applicationContext, walletStore)
    }

    val mediaEngine = remember(context) {
        UraniumMediaEngine(context.applicationContext)
    }

    val sharedAiAssistant = remember(context, repository) {
        SmartHomeAiAssistant(context.applicationContext, repository)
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
                    isDeviceOnlyMode = isDeviceOnlyMode,
                    appContext = context.applicationContext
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
                    initialUserEmail = currentUserEmail,
                    initialEmailVerified = currentEmailVerified
                )
            }
        }
    )

    LaunchedEffect(currentUserId, currentUserEmail, currentEmailVerified) {
        accountVm.updateSignedInIdentity(currentUserEmail, currentEmailVerified)
    }

    val aiVm: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AiAssistantViewModel(
                    appContext = context.applicationContext,
                    assistant = sharedAiAssistant,
                    walletStore = walletStore,
                    currentUserId = currentUserId,
                    cacheDao = dao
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
    val lostDevices by smartHomeVm.lostDevices.collectAsStateWithLifecycle()
    val smartRoutines by smartHomeVm.smartRoutines.collectAsStateWithLifecycle()
    val automationState by smartHomeVm.automationState.collectAsStateWithLifecycle()
    val routineProgress by smartHomeVm.routineProgress.collectAsStateWithLifecycle()
    val pendingRoutineConfirmation by smartHomeVm.pendingRoutineConfirmation.collectAsStateWithLifecycle()

    val walletState by accountVm.walletState.collectAsStateWithLifecycle()
    val resolvedUserEmail by accountVm.resolvedUserEmail.collectAsStateWithLifecycle()
    val effectiveUserEmail = resolvedUserEmail.ifBlank { currentUserEmail }
    val preferences by accountVm.preferences.collectAsStateWithLifecycle()
    val aiThreads by accountVm.aiThreads.collectAsStateWithLifecycle()
    val activityLogs by accountVm.activityLogs.collectAsStateWithLifecycle()
    val accountFeedback by accountVm.feedbackMessage.collectAsStateWithLifecycle()
    val isGeneratingLogo by accountVm.isGeneratingLogo.collectAsStateWithLifecycle()
    val logoErrorMessage by accountVm.logoErrorMessage.collectAsStateWithLifecycle()
    val isGeneratingAiSvg by accountVm.isGeneratingAiSvg.collectAsStateWithLifecycle()
    val aiSvgProgressText by accountVm.aiSvgProgressText.collectAsStateWithLifecycle()
    val generatedAiSvgLogo by accountVm.generatedAiSvgLogo.collectAsStateWithLifecycle()
    val insufficientCoinsPopupVisible by accountVm.insufficientCoinsPopupVisible.collectAsStateWithLifecycle()
    val isSendingGift by accountVm.isSendingGift.collectAsStateWithLifecycle()
    val giftDialogError by accountVm.giftDialogError.collectAsStateWithLifecycle()
    val giftSentSuccessTick by accountVm.giftSentSuccessTick.collectAsStateWithLifecycle()
    val activeReceivedGiftPopup by accountVm.activeReceivedGiftPopup.collectAsStateWithLifecycle()
    val activeOwnerBugPopup by accountVm.activeOwnerBugPopup.collectAsStateWithLifecycle()
    val activeUserBugReplyPopup by accountVm.activeUserBugReplyPopup.collectAsStateWithLifecycle()
    val isSubmittingBugReport by accountVm.isSubmittingBugReport.collectAsStateWithLifecycle()
    val isSendingBugReply by accountVm.isSendingBugReply.collectAsStateWithLifecycle()
    val bugReportError by accountVm.bugReportError.collectAsStateWithLifecycle()
    val bugReportSentTick by accountVm.bugReportSentTick.collectAsStateWithLifecycle()
    val cloudSyncState by accountVm.cloudSyncState.collectAsStateWithLifecycle()
    val isGeneratingCustomFunction by smartHomeVm.isGeneratingCustomFunction.collectAsStateWithLifecycle()

    val selectedAiModel by aiVm.selectedModel.collectAsStateWithLifecycle()
    val creationMode by aiVm.creationMode.collectAsStateWithLifecycle()
    val svgStylePreset by aiVm.svgStylePreset.collectAsStateWithLifecycle()
    val veoAspectRatio by aiVm.veoAspectRatio.collectAsStateWithLifecycle()
    val veoResolution by aiVm.veoResolution.collectAsStateWithLifecycle()
    val attachments by aiVm.attachments.collectAsStateWithLifecycle()
    val aiMessages by aiVm.messages.collectAsStateWithLifecycle()
    val liveMessages by aiVm.liveReplies.collectAsStateWithLifecycle()
    val aiInputState by aiVm.inputState.collectAsStateWithLifecycle()
    val activeThreadId by aiVm.activeThreadIdFlow.collectAsStateWithLifecycle()
    val thinkingLevel by aiVm.thinkingLevel.collectAsStateWithLifecycle()
    val workMode by aiVm.workMode.collectAsStateWithLifecycle()
    val quotaReachedEvent by aiVm.quotaReachedEvent.collectAsStateWithLifecycle()
    val hpsGhostModeEnabled by aiVm.isHpsGhostModeEnabled.collectAsStateWithLifecycle()
    val hpsVaultThreads by aiVm.hpsVaultThreads.collectAsStateWithLifecycle()
    val hpsIsScanning by aiVm.isHpsScanning.collectAsStateWithLifecycle()
    val hpsAlerts = remember(devices, sensors, automationState.securityMode) {
        com.adamixeraiop.android.eclipsehome.core.HpsSecurityEngine.evaluateActiveThreatAlerts(
            devices = devices,
            sensors = sensors,
            securityMode = automationState.securityMode
        )
    }

    LaunchedEffect(sharedAiAssistant, smartHomeVm) {
        sharedAiAssistant.securityModeProvider = { smartHomeVm.automationState.value.securityMode }
        sharedAiAssistant.onSecurityModeChange = { mode -> smartHomeVm.setSecurityMode(mode) }
    }

    val experiencePrefs = remember(context) {
        com.adamixeraiop.android.eclipsehome.core.AppExperiencePrefsStore(context.applicationContext)
    }
    LaunchedEffect(currentUserId) {
        experiencePrefs.loadForUser(currentUserId)
    }
    val pinnedThreadIds by experiencePrefs.pinnedThreadIds.collectAsStateWithLifecycle()
    val chatNotebooks by experiencePrefs.notebooks.collectAsStateWithLifecycle()

    val betaStore = remember(context) { BetaFeaturesStore.getInstance(context.applicationContext) }
    val betaState by betaStore.state.collectAsStateWithLifecycle()
    val visibleTabs = remember { AppTab.visibleTabs() }
    var showEnergyDashboard by remember { mutableStateOf(false) }
    var showManagePinnedPrompts by remember { mutableStateOf(false) }
    var pendingHighRiskPrompt by remember { mutableStateOf<String?>(null) }
    var showBetaAiSettings by remember { mutableStateOf(false) }
    var showBetaReportBugDialog by remember { mutableStateOf(false) }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showVirtualHouseMap by remember { mutableStateOf(false) }
    var showLostDeviceFinder by remember { mutableStateOf(false) }
    var showCreateRoutineBuilder by remember { mutableStateOf(false) }
    var editingSmartRoutine by remember { mutableStateOf<SmartRoutine?>(null) }
    var showSosSheet by remember { mutableStateOf(false) }
    var showGiftDialog by remember { mutableStateOf(false) }
    var showRecentChatsDrawer by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember {
        mutableStateOf(experiencePrefs.shouldShowWhatsNew(BuildConfig.VERSION_CODE))
    }
    var showTutorialDialog by remember {
        mutableStateOf(
            !experiencePrefs.shouldShowWhatsNew(BuildConfig.VERSION_CODE) &&
                experiencePrefs.shouldShowTutorialOnFirstLaunch()
        )
    }
    var unannouncedModelToShow by remember {
        val nextId = experiencePrefs.nextUnannouncedModelId(EclipseAiModel.availableForBuild().map { it.id })
        mutableStateOf(nextId?.let { EclipseAiModel.fromId(it) })
    }
    LaunchedEffect(pendingHpsThreatId) {
        if (!pendingHpsThreatId.isNullOrBlank()) {
            com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard.findThreatById(context, pendingHpsThreatId)?.let { alert ->
                currentTab = AppTab.AI
                aiVm.openBackgroundThreatReport(alert)
                accountVm.saveSelectedAiModel(EclipseAiModel.HPS_4_5)
            }
            onConsumeHpsThreatId()
        }
    }
    var versionInfo by remember { mutableStateOf(com.adamixeraiop.android.eclipsehome.core.AppVersionInfo()) }
    var isPublishingVersion by remember { mutableStateOf(false) }
    var showPublishReleaseDialog by remember { mutableStateOf(false) }
    var publishReleaseError by remember { mutableStateOf<String?>(null) }
    var dismissedOutdatedVersionCode by remember { mutableStateOf<Int?>(null) }
    var addDeviceFromSensors by remember { mutableStateOf<Boolean?>(null) }
    var activeToolsDeviceId by remember { mutableStateOf<String?>(null) }
    var fallbackEmailInvite by remember { mutableStateOf<AdminInvitation?>(null) }
    var activeStudioSection by remember { mutableStateOf<StudioSheetSection?>(null) }
    var pendingUpgradeTargetTier by remember {
        mutableStateOf<com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier?>(null)
    }
    var offlineDialogDismissed by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val openUpgradePlans: (com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier?) -> Unit = { targetTier ->
        pendingUpgradeTargetTier = targetTier
        activeStudioSection = StudioSheetSection.PLANS_COINS
    }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            offlineDialogDismissed = false
        }
    }

    val openCloudUpdateUrl: (String) -> Unit = { url ->
        val opened = com.adamixeraiop.android.eclipsehome.core.AppVersionChecker.openUpdateUrl(context, url)
        if (!opened) {
            scope.launch {
                snackbarHostState.showSnackbar("Unable to open the update link on this device.")
            }
        }
    }

    LaunchedEffect(currentUserId, isDeviceOnlyMode) {
        versionInfo = versionInfo.copy(status = com.adamixeraiop.android.eclipsehome.core.AppVersionStatus.CHECKING)
        versionInfo = cloudRepository.checkLatestVersion()
    }

    LaunchedEffect(giftSentSuccessTick) {
        if (giftSentSuccessTick > 0) {
            showGiftDialog = false
        }
    }

    LaunchedEffect(bugReportSentTick) {
        if (bugReportSentTick > 0) {
            showBetaReportBugDialog = false
        }
    }

    val openVirtualHouseIfPremium: () -> Unit = {
        if (walletState.hasPremiumLiteOrFull) {
            showVirtualHouseMap = true
        } else {
            openUpgradePlans(com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.LITE)
            scope.launch {
                snackbarHostState.showSnackbar("Interactive 3D/2D Virtual House Map requires EclipseHome Lite or higher.")
            }
        }
    }
    val openLostDeviceFinderIfAllowed: () -> Unit = {
        if (walletState.hasPremiumLiteOrFull) {
            showLostDeviceFinder = true
        } else {
            openUpgradePlans(com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.LITE)
            scope.launch {
                snackbarHostState.showSnackbar("Locate Lost Host & Admin Device requires EclipseHome Lite or higher.")
            }
        }
    }

    val systemInDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
    val resolvedPalette = remember(
        preferences,
        walletState.hasPremiumLiteOrFull,
        walletState.isFullPremium,
        betaState.aiThemeFollowSystem,
        systemInDarkTheme
    ) {
        resolveEclipsePalette(
            themeMode = ThemeModeSetting.fromRaw(preferences.themeMode),
            customPreset = CustomThemePreset.fromRaw(preferences.customThemePreset),
            customPrimaryHex = preferences.customPrimaryHex,
            customAccentHex = preferences.customAccentHex,
            customSurfaceHex = preferences.customSurfaceHex,
            customDarkSurface = preferences.customDarkSurface,
            animationStyle = AnimationStyleSetting.fromRaw(preferences.animationStyle),
            ambientMotionEnabled = preferences.ambientMotionEnabled,
            isPremium = walletState.hasPremiumLiteOrFull,
            isFullPremium = walletState.isFullPremium,
            systemInDarkTheme = systemInDarkTheme,
            followSystemTheme = betaState.aiThemeFollowSystem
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

    // Coin Earning (1 coin/hour active, no cap) & Streak Tracking (>= 30s active OR >= 15 opens/day)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                accountVm.onAppForeground()
            } else if (event == Lifecycle.Event.ON_STOP) {
                accountVm.onAppBackground()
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

    LaunchedEffect(currentUserName, preferences.disabledSkills) {
        EclipseLiveCoordinator.updateUserContext(
            firstName = currentUserName,
            disabledSkills = preferences.disabledSkills.toSet()
        )
    }

    var didRestoreInitialModel by remember(accountVm) { mutableStateOf(false) }

    LaunchedEffect(accountVm, walletState.tier) {
        val preferred = EclipseAiModel.fromId(preferences.selectedAiModel)
        if (!didRestoreInitialModel) {
            if (walletState.canAccessModel(preferred)) {
                aiVm.selectModel(preferred)
                didRestoreInitialModel = true
            } else if (!walletState.canAccessModel(selectedAiModel)) {
                val fallback = if (walletState.hasPremiumLiteOrFull) {
                    EclipseAiModel.LIGHT_3_5
                } else {
                    EclipseAiModel.CARBON
                }
                aiVm.selectModel(fallback)
            }
        } else if (!walletState.canAccessModel(selectedAiModel)) {
            val fallback = if (walletState.hasPremiumLiteOrFull) {
                EclipseAiModel.LIGHT_3_5
            } else {
                EclipseAiModel.CARBON
            }
            aiVm.selectModel(fallback)
            accountVm.saveSelectedAiModel(fallback)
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
            openUpgradePlans(
                com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.nextTierAbove(
                    walletState.subscriptionTier
                )
            )
            smartHomeVm.clearUpgradePromptEvent()
        }
    }

    val hostDeviceId = remember(context) { resolveHostTrackerDeviceId(context) }
    val hostDeviceName = remember { resolveDeviceFriendlyName() }
    val activeHousehold = (householdState as? UiState.Success)?.data
    val isHostHouseholdOwner = activeHousehold?.ownerUid == currentUserId

    var lastHandledNonce by remember { mutableStateOf(-1L) }
    LaunchedEffect(lostDevices, activeHousehold?.id, isOnline, isDeviceOnlyMode) {
        if (isDeviceOnlyMode || !isOnline || activeHousehold == null) return@LaunchedEffect
        val localRecord = lostDevices.firstOrNull { it.id == hostDeviceId } ?: return@LaunchedEffect
        if (localRecord.parsedCommand == LostDeviceCommand.NONE) return@LaunchedEffect
        if (localRecord.commandNonce > 0L && localRecord.commandNonce == lastHandledNonce) return@LaunchedEffect
        lastHandledNonce = localRecord.commandNonce

        when (localRecord.parsedCommand) {
            LostDeviceCommand.PING -> {
                val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
                smartHomeVm.upsertLostDeviceState(
                    deviceId = hostDeviceId,
                    deviceName = hostDeviceName,
                    isHostDevice = isHostHouseholdOwner,
                    location = loc,
                    batteryPercent = readBatteryPercent(context),
                    deviceAdminEnabled = EclipseDeviceAdminReceiver.isAdminActive(context),
                    lostModeActive = localRecord.lostModeActive,
                    lostMessage = localRecord.lostModeMessage,
                    ringing = LostDeviceAlarmController.isRinging.value
                )
            }
            LostDeviceCommand.RING -> {
                LostDeviceAlarmController.startAlarm(context)
                smartHomeVm.acknowledgeLostDeviceCommand(hostDeviceId, ringing = true)
            }
            LostDeviceCommand.STOP_RING -> {
                LostDeviceAlarmController.stopAlarm(context)
                smartHomeVm.acknowledgeLostDeviceCommand(hostDeviceId, ringing = false)
            }
            LostDeviceCommand.LOCK -> {
                EclipseDeviceAdminReceiver.lockDeviceNow(context)
                smartHomeVm.acknowledgeLostDeviceCommand(hostDeviceId)
            }
            LostDeviceCommand.LOST_MODE -> {
                val msg = localRecord.lostModeMessage.ifBlank {
                    "This device has been placed in EclipseHome Lost Mode."
                }
                LostModeActivity.launch(
                    context = context,
                    deviceName = hostDeviceName,
                    ownerEmail = localRecord.targetEmail.ifBlank { currentUserEmail },
                    lostMessage = msg
                )
                EclipseDeviceAdminReceiver.lockDeviceNow(context)
                smartHomeVm.acknowledgeLostDeviceCommand(hostDeviceId, lostModeActive = true)
            }
            LostDeviceCommand.NONE -> Unit
        }
    }

    if (currentTab != AppTab.HOME && !showVirtualHouseMap && !showLostDeviceFinder && !showCreateRoutineBuilder && !showEnergyDashboard) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val executeAiPrompt: (String, Boolean) -> Unit = { promptText, bypassConfirm ->
        val clean = promptText.trim()
        if (clean.isNotEmpty()) {
            if (!bypassConfirm && betaState.confirmHighRiskAiActions && EnergyTelemetryEngine.isHighRiskCommand(clean)) {
                pendingHighRiskPrompt = clean
            } else {
                var handledLocally = false
                if (selectedAiModel == EclipseAiModel.ENERGY_4_9) {
                    EnergyTelemetryEngine.parsePeakHourSchedulePrompt(clean, devices)?.let { rule ->
                        betaStore.saveEnergySchedule(rule)
                        scope.launch {
                            snackbarHostState.showSnackbar("Saved schedule: ${rule.title}")
                        }
                    }
                    if (betaState.ecoModeLocalRoutingEnabled) {
                        val route = EnergyTelemetryEngine.tryRouteEcoLocal(clean, devices)
                        if (route is EcoRouteResult.HandledLocally) {
                            route.deviceIdsToSet.forEach { (id, targetOn) ->
                                devices.firstOrNull { it.id == id }?.let { dev ->
                                    if (dev.powerOn != targetOn) {
                                        smartHomeVm.toggleDevice(dev)
                                    }
                                }
                            }
                            aiVm.appendEcoLocalExchange(
                                userPrompt = clean,
                                localReply = route.responseText,
                                routeLabel = route.routeLabel,
                                modelId = selectedAiModel.id
                            )
                            handledLocally = true
                        }
                    }
                }
                if (!handledLocally) {
                    aiVm.sendMessage(
                        prompt = clean,
                        household = smartHomeVm.currentHousehold(),
                        devices = devices,
                        sensors = sensors,
                        routines = routines,
                        rules = rules,
                        disabledSkills = preferences.disabledSkills.toSet(),
                        isPremium = walletState.isPremium,
                        onNeedUpgrade = {
                            val target = if (!walletState.canAccessModel(selectedAiModel)) {
                                com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.betaMinimumSubscriptionTierFor(
                                    selectedAiModel
                                )
                            } else {
                                com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.nextTierAbove(
                                    walletState.subscriptionTier
                                )
                            }
                            openUpgradePlans(target)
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
                }
            }
        }
    }

    LaunchedEffect(devices) {
        val lightsOn = devices.any { it.parsedType == DeviceType.LIGHT && it.powerOn }
        val locks = devices.filter { it.parsedType == DeviceType.LOCK }
        val allLocked = locks.isNotEmpty() && locks.all { it.powerOn }
        EclipseQuickActionIntents.updateCachedHomeStatus(
            context = context,
            anyLightsOn = lightsOn,
            allDoorsLocked = allLocked
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L * 5L)
            val activeIds = devices.filter { it.powerOn }.map { it.id }
            if (activeIds.isNotEmpty()) {
                betaStore.recordActiveDevicesRuntime(activeIds, deltaMinutes = 5)
            }
        }
    }

    LaunchedEffect(pendingOpenTabRoute, pendingQuickAction, pendingLaunchPrompt, devices.isNotEmpty()) {
        if (pendingOpenTabRoute == null && pendingQuickAction == null && pendingLaunchPrompt == null) return@LaunchedEffect
        pendingOpenTabRoute?.let { route ->
            visibleTabs.firstOrNull { it.route == route }?.let { tab ->
                currentTab = tab
            }
        }
        when (pendingQuickAction) {
            EclipseQuickActionIntents.ACTION_TOGGLE_LIGHTS -> {
                val lights = devices.filter { it.parsedType == DeviceType.LIGHT }
                if (lights.isNotEmpty()) {
                    val anyOn = lights.any { it.powerOn }
                    lights.forEach { light ->
                        if (light.powerOn == anyOn) smartHomeVm.toggleDevice(light)
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar(if (anyOn) "Turning off household lights." else "Turning on household lights.")
                    }
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar("No linked lights found yet.")
                    }
                }
            }
            EclipseQuickActionIntents.ACTION_LOCK_DOORS -> {
                currentTab = AppTab.AI
                executeAiPrompt(pendingLaunchPrompt ?: "Lock all doors", false)
            }
            EclipseQuickActionIntents.ACTION_ASK_AI -> {
                currentTab = AppTab.AI
            }
            else -> {
                pendingLaunchPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                    currentTab = AppTab.AI
                    executeAiPrompt(prompt, false)
                }
            }
        }
        onConsumeQuickActionExtras()
    }

    val energySummary = remember(devices, betaState.runtimeMinutesByDevice) {
        EnergyTelemetryEngine.buildDashboardSummary(
            devices = devices,
            runtimeMinutesByDevice = betaState.runtimeMinutesByDevice
        )
    }

    val aiOffline = !isOnline
    val readOnlyOffline = !isOnline && !isDeviceOnlyMode
    val showOfflinePopup = !isOnline && !offlineDialogDismissed && currentTab != AppTab.AI

    val languageManager = remember(context) { com.adamixeraiop.android.eclipsehome.core.AppLanguageManager.getInstance(context) }
    val languageState by languageManager.state.collectAsStateWithLifecycle()
    LaunchedEffect(languageManager) {
        languageManager.seedBackgroundStrings(com.adamixeraiop.android.eclipsehome.ui.screens.whatsNewAndTutorialSeedStrings())
    }
    val effectiveLayoutDir = if (languageState.isRtl) {
        androidx.compose.ui.unit.LayoutDirection.Rtl
    } else {
        androidx.compose.ui.unit.LayoutDirection.Ltr
    }

    EclipseHomeTheme(palette = resolvedPalette) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.adamixeraiop.android.eclipsehome.core.LocalAppLanguageState provides languageState,
            com.adamixeraiop.android.eclipsehome.core.LocalAppLanguageManager provides languageManager,
            androidx.compose.ui.platform.LocalLayoutDirection provides effectiveLayoutDir
        ) {
        if (true) {
            val rawHouseholdName = (householdState as? UiState.Success)?.data?.name ?: "Eclipse Residence"
            val householdName = remember(rawHouseholdName) {
                BetaFeaturesStore.formatHouseholdDisplayLabel(rawHouseholdName)
            }

            EclipseBackdrop {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    val isImeVisible = WindowInsets.isImeVisible
                    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val floatingBarClearance = if (useRail || isImeVisible) 24.dp else 98.dp + navBarBottomInset
                    val floatingNavItems = remember(languageState.language.code, languageState.revision, visibleTabs) {
                        visibleTabs.map { tab ->
                            FloatingNavItem(
                                route = tab.route,
                                label = languageState.tr(tab.label),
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
                                    visibleTabs.forEach { tab ->
                                        val selected = currentTab == tab
                                        val translatedLabel = languageState.tr(tab.label)
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = translatedLabel
                                                )
                                            },
                                            label = { Text(translatedLabel) },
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
                                if (!isOnline) {
                                    OfflineCachedBanner(
                                        isGuestMode = isDeviceOnlyMode,
                                        onRetryConnection = {
                                            val connected = smartHomeVm.retryConnection()
                                            if (!connected) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Your Internet connexion is missing, return later.")
                                                }
                                            }
                                        },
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
                                    val animMs = (120 * resolvedPalette.animationScale).toInt().coerceIn(50, 180)
                                    val exitMs = (animMs * 0.7f).toInt().coerceAtLeast(45)
                                    AnimatedContent(
                                        targetState = currentTab,
                                        transitionSpec = {
                                            fadeIn(tween(animMs)) togetherWith fadeOut(tween(exitMs))
                                        },
                                        label = "tab_transition",
                                        modifier = Modifier.weight(1f)
                                    ) { activeTab ->
                                        when (activeTab) {
                                            AppTab.HOME -> {
                                                if (walletState.isPremium) {
                                                    PremiumHomeScreen(
                                                        currentUserId = currentUserId,
                                                        householdName = householdName,
                                                        devices = devices,
                                                        sensors = sensors,
                                                        routines = routines,
                                                        alerts = alerts,
                                                        walletState = walletState,
                                                        currentUserEmail = effectiveUserEmail,
                                                        customBadgeBase64 = preferences.customBadgeBase64,
                                                        readOnlyOffline = readOnlyOffline,
                                                        aiOffline = aiOffline,
                                                        isGeneratingCustomFunction = isGeneratingCustomFunction,
                                                        onOpenVirtualHouseMap = openVirtualHouseIfPremium,
                                                        onToggleDevice = smartHomeVm::toggleDevice,
                                                        onSetDeviceFavorite = smartHomeVm::setDeviceFavorite,
                                                        onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                                        onApplyCustomFunction = smartHomeVm::applyCustomDeviceFunction,
                                                        onGenerateCustomFunctionWithUranium = { dev, goal ->
                                                            smartHomeVm.generateCustomDeviceFunctionWithUranium(
                                                                device = dev,
                                                                goalPrompt = goal,
                                                                assistant = sharedAiAssistant,
                                                                isPremium = walletState.isPremium
                                                            )
                                                        },
                                                        onRunRoutine = smartHomeVm::runRoutine,
                                                        onOpenAddDevice = { addDeviceFromSensors = false },
                                                        onOpenDevicesTab = { currentTab = AppTab.DEVICES },
                                                        onOpenRoutinesTab = { currentTab = AppTab.ROUTINES },
                                                        onOpenMenuTab = { currentTab = AppTab.MENU },
                                                        onOpenStudio = { openUpgradePlans(null) },
                                                        onOpenSosSheet = { showSosSheet = true },
                                                        onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                                        extraBottomPadding = floatingBarClearance
                                                    )
                                                } else {
                                                    DashboardScreen(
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
                                                        currentUserEmail = effectiveUserEmail,
                                                        onOpenStudio = { openUpgradePlans(null) },
                                                        onSelectRoom = smartHomeVm::selectRoom,
                                                        onToggleDevice = smartHomeVm::toggleDevice,
                                                        onAdjustDeviceValue = smartHomeVm::setDeviceNumericValue,
                                                        onRunRoutine = smartHomeVm::runRoutine,
                                                        onOpenAddDevice = { addDeviceFromSensors = false },
                                                        onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                                        onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                                        onOpenSosSheet = { showSosSheet = true },
                                                        onOpenRoutinesTab = { currentTab = AppTab.ROUTINES },
                                                        onOpenSettings = { currentTab = AppTab.MENU },
                                                        extraBottomPadding = floatingBarClearance
                                                    )
                                                }
                                            }

                                            AppTab.DEVICES -> DevicesHubScreen(
                                                devices = devices,
                                                sensors = sensors,
                                                selectedRoom = selectedRoom,
                                                isPremium = walletState.isPremium,
                                                readOnlyOffline = readOnlyOffline,
                                                aiOffline = aiOffline,
                                                isDeviceOnlyMode = isDeviceOnlyMode,
                                                isGeneratingCustomFunction = isGeneratingCustomFunction,
                                                onSelectRoom = smartHomeVm::selectRoom,
                                                onToggleDevice = smartHomeVm::toggleDevice,
                                                onSetDeviceFavorite = smartHomeVm::setDeviceFavorite,
                                                onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                                onApplyCustomFunction = smartHomeVm::applyCustomDeviceFunction,
                                                onGenerateCustomFunctionWithUranium = { dev, goal ->
                                                    smartHomeVm.generateCustomDeviceFunctionWithUranium(
                                                        device = dev,
                                                        goalPrompt = goal,
                                                        assistant = sharedAiAssistant,
                                                        isPremium = walletState.isPremium
                                                    )
                                                },
                                                onSimulateSensorReading = smartHomeVm::updateSensorReading,
                                                onOpenAddDevice = { fromSens -> addDeviceFromSensors = fromSens },
                                                onOpenVirtualHouseMap = openVirtualHouseIfPremium,
                                                onRequestUpgrade = {
                                                    openUpgradePlans(com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.ULTRA)
                                                },
                                                extraBottomPadding = floatingBarClearance
                                            )

                                            AppTab.ROUTINES -> AutomationsScreen(
                                                routines = routines,
                                                smartRoutines = smartRoutines,
                                                automationState = automationState,
                                                executionProgress = routineProgress,
                                                rules = rules,
                                                sensors = sensors,
                                                devices = devices,
                                                readOnlyOffline = false,
                                                aiOffline = aiOffline,
                                                isFullPremium = walletState.isFullPremium,
                                                onGenerateFullRoutine = { prompt ->
                                                    aiVm.generateFullRoutine(
                                                        prompt = prompt,
                                                        devices = devices,
                                                        existingRoutines = smartRoutines,
                                                        isFullPremium = walletState.isFullPremium
                                                    )
                                                },
                                                onGenerateAiConditions = { prompt ->
                                                    aiVm.generateRoutineConditions(
                                                        prompt = prompt,
                                                        devices = devices,
                                                        isFullPremium = walletState.isFullPremium
                                                    )
                                                },
                                                onGenerateAiActions = { prompt ->
                                                    aiVm.generateRoutineActions(
                                                        prompt = prompt,
                                                        devices = devices,
                                                        existingRoutines = smartRoutines,
                                                        isFullPremium = walletState.isFullPremium
                                                    )
                                                },
                                                onRunRoutine = smartHomeVm::runRoutine,
                                                onCreateRoutine = { name, subtitle, actionsSummary, specs ->
                                                    smartHomeVm.createRoutine(name, subtitle, actionsSummary, specs, walletState)
                                                },
                                                onOpenCreateRoutineBuilder = { toEdit ->
                                                    editingSmartRoutine = toEdit
                                                    showCreateRoutineBuilder = true
                                                },
                                                onRunSmartRoutine = { smartHomeVm.runSmartRoutine(it) },
                                                onToggleSmartRoutineEnabled = smartHomeVm::toggleSmartRoutineEnabled,
                                                onDeleteSmartRoutine = smartHomeVm::deleteSmartRoutine,
                                                onSetLocationMode = smartHomeVm::setLocationMode,
                                                onSetSecurityMode = smartHomeVm::setSecurityMode,
                                                onToggleRule = smartHomeVm::toggleRule,
                                                onCreateRule = { name, sensor, op, threshold, dev, pOn, targetVal ->
                                                    smartHomeVm.createRule(name, sensor, op, threshold, dev, pOn, targetVal, walletState)
                                                },
                                                extraBottomPadding = floatingBarClearance
                                            )

                                            AppTab.AI -> AiAssistantScreen(
                                                userDisplayName = currentUserName,
                                                currentUserEmail = effectiveUserEmail,
                                                customBadgeBase64 = preferences.customBadgeBase64,
                                                selectedModel = selectedAiModel,
                                                creationMode = creationMode,
                                                disabledSkills = preferences.disabledSkills.toSet(),
                                                attachments = attachments,
                                                messages = aiMessages,
                                                liveMessages = liveMessages,
                                                inputState = aiInputState,
                                                devices = devices,
                                                walletState = walletState,
                                                readOnlyOffline = aiOffline,
                                                isImeVisible = isImeVisible,
                                                quotaReachedEvent = quotaReachedEvent,
                                                onConsumeQuotaReachedEvent = aiVm::consumeQuotaReachedEvent,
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
                                                    didRestoreInitialModel = true
                                                    aiVm.selectModel(model)
                                                    accountVm.saveSelectedAiModel(model)
                                                },
                                                onSelectCreationMode = aiVm::selectCreationMode,
                                                onToggleSkill = accountVm::toggleAiSkill,
                                                onAttachFileUri = { uri ->
                                                    aiVm.attachFile(uri) { err ->
                                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                                    }
                                                },
                                                onAttachMultipleFileUris = { uris ->
                                                    aiVm.attachMultipleFiles(uris) { warning ->
                                                        scope.launch { snackbarHostState.showSnackbar(warning) }
                                                    }
                                                },
                                                onAttachMultipleLocalFiles = { files ->
                                                    aiVm.attachMultipleLocalFiles(files) { warning ->
                                                        scope.launch { snackbarHostState.showSnackbar(warning) }
                                                    }
                                                },
                                                onAttachBitmap = aiVm::attachCameraBitmap,
                                                onAttachAudioFile = { file, name ->
                                                    aiVm.attachAudioFile(file, name)
                                                },
                                                onAttachEditedBitmap = { bmp, label ->
                                                    aiVm.attachEditedBitmap(bmp, label)
                                                },
                                                onRemoveAttachment = aiVm::removeAttachment,
                                                onNewChat = aiVm::startNewChat,
                                                onSendPrompt = { prompt ->
                                                    executeAiPrompt(prompt, false)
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
                                                        disabledSkills = preferences.disabledSkills.toSet(),
                                                        onReplyReady = onReply
                                                    )
                                                },
                                                onSetGeneratedLogoBadge = { bmp ->
                                                    accountVm.applyCustomLogoBitmap(bmp)
                                                },
                                                onOpenStudioSection = { section ->
                                                    if (section == StudioSheetSection.PLANS_COINS) {
                                                        openUpgradePlans(null)
                                                    } else {
                                                        activeStudioSection = section
                                                    }
                                                },
                                                onOpenUpgradePlanForTier = openUpgradePlans,
                                                onOpenRecentChatsDrawer = {
                                                    showRecentChatsDrawer = true
                                                },
                                                onOpenSettings = { currentTab = AppTab.MENU },
                                                onOpenVideoEditor = { app -> aiVm.openVideoEditor(app) },
                                                svgStylePreset = svgStylePreset,
                                                veoAspectRatio = veoAspectRatio,
                                                veoResolution = veoResolution,
                                                onSelectSvgStylePreset = aiVm::selectSvgStylePreset,
                                                onSelectVeoAspectRatio = aiVm::selectVeoAspectRatio,
                                                onSelectVeoResolution = aiVm::selectVeoResolution,
                                                onRefineAiSvg = { msg, instruction, style, transparentBg ->
                                                    aiVm.refineAiSvgMessage(
                                                        sourcePrompt = msg.sourcePrompt ?: msg.svgTitle ?: "vector emblem",
                                                        currentSvgMarkup = msg.svgMarkup.orEmpty(),
                                                        instruction = instruction,
                                                        stylePreset = style,
                                                        transparentBackground = transparentBg,
                                                        onPersistThreadIfPremium = { id, title, modelId, preview, jsonStr ->
                                                            accountVm.saveAiThreadIfPremium(id, title, modelId, preview, jsonStr)
                                                        }
                                                    )
                                                },
                                                onRegenerateVeoVideo = { msg, aspect, resolution ->
                                                    aiVm.regenerateVeoVideoMessage(
                                                        messageId = msg.id,
                                                        sourcePrompt = msg.sourcePrompt ?: msg.videoTitle ?: "cinematic clip",
                                                        aspectRatio = aspect,
                                                        resolution = resolution,
                                                        onPersistThreadIfPremium = { id, title, modelId, preview, jsonStr ->
                                                            accountVm.saveAiThreadIfPremium(id, title, modelId, preview, jsonStr)
                                                        }
                                                    )
                                                },
                                                onEditFileArtifact = { artifact ->
                                                    aiVm.attachFileArtifactForEdit(artifact)
                                                },
                                                onSaveFileArtifactInline = { msgId, artifact, newText, onDone ->
                                                    aiVm.updateFileArtifactText(
                                                        messageId = msgId,
                                                        artifact = artifact,
                                                        newText = newText,
                                                        onPersistThreadIfPremium = { id, title, modelId, preview, jsonStr ->
                                                            accountVm.saveAiThreadIfPremium(id, title, modelId, preview, jsonStr)
                                                        },
                                                        onResult = { res ->
                                                            onDone(
                                                                res.fold(
                                                                    onSuccess = { "Saved inline edits to ${it.fileName}." },
                                                                    onFailure = { it.localizedMessage ?: "Failed to save edits." }
                                                                )
                                                            )
                                                        }
                                                    )
                                                },
                                                onShowFileNotice = { notice ->
                                                    scope.launch { snackbarHostState.showSnackbar(notice) }
                                                },
                                                thinkingLevel = thinkingLevel,
                                                onSelectThinkingLevel = aiVm::selectThinkingLevel,
                                                workMode = workMode,
                                                onSelectWorkMode = aiVm::selectWorkMode,
                                                onOpenHpsBackgroundThreat = { alert ->
                                                    didRestoreInitialModel = true
                                                    aiVm.openBackgroundThreatReport(alert)
                                                    accountVm.saveSelectedAiModel(EclipseAiModel.HPS_4_5)
                                                },
                                                hpsGhostModeEnabled = hpsGhostModeEnabled,
                                                hpsVaultThreads = hpsVaultThreads,
                                                hpsIsScanning = hpsIsScanning,
                                                hpsSecurityMode = automationState.securityMode,
                                                hpsAlerts = hpsAlerts,
                                                onToggleHpsGhostMode = aiVm::toggleHpsGhostMode,
                                                onLoadHpsVaultThread = { thread ->
                                                    didRestoreInitialModel = true
                                                    aiVm.loadHpsVaultThread(thread)
                                                    accountVm.saveSelectedAiModel(EclipseAiModel.HPS_4_5)
                                                },
                                                onDeleteHpsVaultThread = aiVm::deleteHpsVaultThread,
                                                onShredHpsVault = aiVm::shredHpsVault,
                                                onRunHpsHomeAudit = {
                                                    aiVm.runHpsHomeAudit(
                                                        devices = devices,
                                                        sensors = sensors,
                                                        securityMode = automationState.securityMode
                                                    )
                                                },
                                                onScanHpsContent = aiVm::scanHpsSuspiciousContent,
                                                onInspectHpsFileUri = aiVm::inspectHpsPickedFile,
                                                onHpsQuickAction = { action ->
                                                    when (action) {
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.LOCK_ALL_DOORS -> {
                                                            devices
                                                                .filter { it.parsedType == com.adamixeraiop.android.eclipsehome.data.model.DeviceType.LOCK && !it.powerOn }
                                                                .forEach { smartHomeVm.toggleDevice(it) }
                                                            scope.launch { snackbarHostState.showSnackbar("Locking all open door locks.") }
                                                        }
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.ARM_AWAY -> {
                                                            smartHomeVm.setSecurityMode(com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode.ARMED_AWAY)
                                                        }
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.ARM_STAY -> {
                                                            smartHomeVm.setSecurityMode(com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode.ARMED_STAY)
                                                        }
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.DISARM -> {
                                                            smartHomeVm.setSecurityMode(com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode.DISARMED)
                                                        }
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.RUN_AUDIT -> {
                                                            aiVm.runHpsHomeAudit(
                                                                devices = devices,
                                                                sensors = sensors,
                                                                securityMode = automationState.securityMode
                                                            )
                                                        }
                                                        com.adamixeraiop.android.eclipsehome.core.ThreatQuickAction.NONE -> Unit
                                                    }
                                                },
                                                onHpsSetSecurityMode = smartHomeVm::setSecurityMode,
                                                pinnedPrompts = betaState.pinnedPrompts,
                                                ecoModeLocalRoutingEnabled = betaState.ecoModeLocalRoutingEnabled,
                                                onRunPinnedPrompt = { pinned ->
                                                    if (pinned.iconKey == "map" || pinned.promptText.equals("Navigate home", ignoreCase = true)) {
                                                        currentTab = AppTab.MAP
                                                    } else if (pinned.iconKey == "energy" && pinned.promptText.contains("spot idling", ignoreCase = true)) {
                                                        showEnergyDashboard = true
                                                    } else {
                                                        executeAiPrompt(pinned.promptText, false)
                                                    }
                                                },
                                                onOpenManagePinnedPrompts = { showManagePinnedPrompts = true },
                                                onOpenEnergyDashboard = { showEnergyDashboard = true },
                                                extraBottomPadding = floatingBarClearance
                                            )

                                            AppTab.MAP -> {
                                                val hasLocPerm = remember(context) {
                                                    ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.ACCESS_FINE_LOCATION
                                                    ) == PackageManager.PERMISSION_GRANTED ||
                                                        ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                }
                                                EclipseMapScreen(
                                                    savedPlaces = betaState.savedPlaces,
                                                    onSavePlace = { place ->
                                                        betaStore.savePlace(place)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Saved \"${place.label}\" to Eclipse Map.")
                                                        }
                                                    },
                                                    onDeletePlace = { placeId ->
                                                        betaStore.removePlace(placeId)
                                                    },
                                                    onShowMessage = { msg ->
                                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                                    },
                                                    hasLocationPermission = hasLocPerm,
                                                    extraBottomPadding = floatingBarClearance
                                                )
                                            }

                                            AppTab.MENU -> MenuHubScreen(
                                                currentUserEmail = effectiveUserEmail,
                                                isGuestMode = isDeviceOnlyMode,
                                                walletState = walletState,
                                                preferences = preferences,
                                                cloudSyncState = cloudSyncState,
                                                isGeneratingLogo = isGeneratingLogo,
                                                admins = admins,
                                                outgoingInvitations = outgoingInvitations,
                                                alerts = alerts,
                                                readOnlyOffline = readOnlyOffline,
                                                isCheckingInviteAccount = isCheckingInviteAccount,
                                                adminInviteEmailError = adminInviteEmailError,
                                                adminInviteSuccessTick = adminInviteSuccessTick,
                                                onSyncCloudNow = accountVm::syncAllWithCloud,
                                                onSelectThemeMode = { mode ->
                                                    betaStore.setAiThemeFollowSystem(false)
                                                    accountVm.setThemeMode(mode)
                                                },
                                                onSelectCustomPreset = { preset ->
                                                    betaStore.setAiThemeFollowSystem(false)
                                                    accountVm.applyCustomThemePreset(preset)
                                                },
                                                onUpdateCustomColors = { p, a, s, d ->
                                                    betaStore.setAiThemeFollowSystem(false)
                                                    accountVm.updateCustomColors(p, a, s, d)
                                                },
                                                onSetAnimationStyle = accountVm::setAnimationStyle,
                                                onSelectLauncherPreset = accountVm::setLauncherLogoPreset,
                                                onImportCustomLogoUri = accountVm::importCustomLogoFromUri,
                                                onGenerateCustomLogoPrompt = accountVm::generateCustomLogoWithUranium,
                                                onClearCustomLogo = accountVm::clearCustomLogoBadge,
                                                logoErrorMessage = logoErrorMessage,
                                                onDismissLogoError = accountVm::clearLogoErrorMessage,
                                                onApplyVectorEmblem = accountVm::createAndApplyVectorEmblem,
                                                isGeneratingAiSvg = isGeneratingAiSvg,
                                                aiSvgProgressText = aiSvgProgressText,
                                                generatedAiSvgLogo = generatedAiSvgLogo,
                                                onGenerateAiSvgLogo = accountVm::generateAiSvgLogo,
                                                onApplyGeneratedAiSvgLogo = accountVm::applyGeneratedAiSvgLogo,
                                                onToggleAiSkill = accountVm::toggleAiSkill,
                                                onEnableAllAiSkills = accountVm::enableAllAiSkills,
                                                onOpenStudioSection = { sec ->
                                                    if (sec == StudioSheetSection.PLANS_COINS) {
                                                        openUpgradePlans(null)
                                                    } else {
                                                        activeStudioSection = sec
                                                    }
                                                },
                                                onOpenUpgradePlanForTier = openUpgradePlans,
                                                onOpenGiftDialog = {
                                                    if (isDeviceOnlyMode) {
                                                        onExitGuest()
                                                    } else if (!isOnline) {
                                                        offlineDialogDismissed = false
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Your Internet connexion is missing, return later.")
                                                        }
                                                    } else {
                                                        accountVm.clearGiftDialogError()
                                                        showGiftDialog = true
                                                    }
                                                },
                                                versionInfo = versionInfo,
                                                isPublishingVersion = isPublishingVersion,
                                                onCheckVersionNow = {
                                                    scope.launch {
                                                        versionInfo = versionInfo.copy(status = com.adamixeraiop.android.eclipsehome.core.AppVersionStatus.CHECKING)
                                                        val checked = cloudRepository.checkLatestVersion()
                                                        versionInfo = checked
                                                        val msg = when {
                                                            checked.isOutdated -> "Update available: v${checked.latestVersionName} (you have v${checked.installedVersionName})"
                                                            checked.isError || checked.isNotPublished -> checked.errorMessage ?: "Cloud check unavailable. Tap Retry."
                                                            else -> "You're up to date on EclipseHome v${checked.installedVersionName}!"
                                                        }
                                                        snackbarHostState.showSnackbar(msg)
                                                    }
                                                },
                                                onOpenPublishReleaseDialog = {
                                                    publishReleaseError = null
                                                    showPublishReleaseDialog = true
                                                },
                                                onOpenUpdateUrl = openCloudUpdateUrl,
                                                onReplayTutorial = { showTutorialDialog = true },
                                                onShowWhatsNew = { showWhatsNewDialog = true },
                                                confirmHighRiskAiActions = betaState.confirmHighRiskAiActions,
                                                onToggleConfirmHighRiskAiActions = betaStore::setConfirmHighRiskAiActions,
                                                onOpenEnergyDashboard = { showEnergyDashboard = true },
                                                onClearInviteError = smartHomeVm::clearAdminInviteEmailError,
                                                onAddAdmin = { name, email, phone, role ->
                                                    smartHomeVm.addAdminContact(
                                                        displayName = name,
                                                        email = email,
                                                        phone = phone,
                                                        roleLabel = role,
                                                        isPremium = walletState.isFullPremium,
                                                        walletState = walletState
                                                    )
                                                },
                                                onRemoveAdmin = smartHomeVm::removeAdmin,
                                                onOpenSosSheet = { showSosSheet = true },
                                                onAcknowledgeAlert = smartHomeVm::acknowledgeAlert,
                                                onOpenVirtualHouseMap = openVirtualHouseIfPremium,
                                                onOpenLostDeviceFinder = openLostDeviceFinderIfAllowed,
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
                                                },
                                                extraBottomPadding = floatingBarClearance
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showVirtualHouseMap && walletState.hasPremiumLiteOrFull) {
                            VirtualHouseMapScreen(
                                householdName = householdName,
                                devices = devices,
                                sensors = sensors,
                                routines = routines,
                                readOnlyOffline = readOnlyOffline,
                                isGeneratingCustomFunction = isGeneratingCustomFunction,
                                onBack = { showVirtualHouseMap = false },
                                onToggleDevice = smartHomeVm::toggleDevice,
                                onOpenDeviceTools = { dev -> activeToolsDeviceId = dev.id },
                                onApplyCustomFunction = smartHomeVm::applyCustomDeviceFunction,
                                onGenerateCustomFunctionWithUranium = { dev, goal ->
                                    smartHomeVm.generateCustomDeviceFunctionWithUranium(
                                        device = dev,
                                        goalPrompt = goal,
                                        assistant = sharedAiAssistant,
                                        isPremium = walletState.isPremium
                                    )
                                },
                                onRunRoutine = smartHomeVm::runRoutine,
                                onOpenAddDevice = { addDeviceFromSensors = false }
                            )
                        }

                        if (showLostDeviceFinder && walletState.hasPremiumLiteOrFull) {
                            LostDeviceLocateScreen(
                                lostDevices = lostDevices,
                                isHostHouseholdOwner = isHostHouseholdOwner,
                                isDeviceOnlyMode = isDeviceOnlyMode,
                                readOnlyOffline = readOnlyOffline,
                                onSyncLocalDevice = { loc, battery, adminActive, lostModeActive, lostMsg ->
                                    smartHomeVm.upsertLostDeviceState(
                                        deviceId = hostDeviceId,
                                        deviceName = hostDeviceName,
                                        isHostDevice = isHostHouseholdOwner,
                                        location = loc,
                                        batteryPercent = battery,
                                        deviceAdminEnabled = adminActive,
                                        lostModeActive = lostModeActive,
                                        lostMessage = lostMsg,
                                        ringing = LostDeviceAlarmController.isRinging.value
                                    )
                                },
                                onIssueCommand = { target, cmd, message ->
                                    smartHomeVm.issueLostDeviceCommand(target, cmd, message)
                                },
                                onBack = { showLostDeviceFinder = false }
                            )
                        }

                        if (showCreateRoutineBuilder) {
                            CreateRoutineOverlay(
                                editingRoutine = editingSmartRoutine,
                                devices = devices,
                                admins = admins,
                                existingRoutines = smartRoutines,
                                isFullPremium = walletState.isFullPremium,
                                onGenerateAiDeviceActions = { prompt ->
                                    aiVm.generateRoutineDeviceActions(
                                        prompt = prompt,
                                        devices = devices,
                                        isFullPremium = walletState.isFullPremium
                                    )
                                },
                                onGenerateAiConditions = { prompt ->
                                    aiVm.generateRoutineConditions(
                                        prompt = prompt,
                                        devices = devices,
                                        isFullPremium = walletState.isFullPremium
                                    )
                                },
                                onGenerateAiActions = { prompt ->
                                    aiVm.generateRoutineActions(
                                        prompt = prompt,
                                        devices = devices,
                                        existingRoutines = smartRoutines,
                                        isFullPremium = walletState.isFullPremium
                                    )
                                },
                                onCancel = {
                                    showCreateRoutineBuilder = false
                                    editingSmartRoutine = null
                                },
                                onSave = { builtRoutine ->
                                    smartHomeVm.saveSmartRoutine(builtRoutine, walletState)
                                    showCreateRoutineBuilder = false
                                    editingSmartRoutine = null
                                }
                            )
                        }

                        if (showRecentChatsDrawer) {
                            com.adamixeraiop.android.eclipsehome.ui.screens.RecentChatsDrawerOverlay(
                                threads = aiThreads,
                                pinnedThreadIds = pinnedThreadIds,
                                notebooks = chatNotebooks,
                                activeThreadId = activeThreadId,
                                isAiBusy = aiInputState is AiInputState.Thinking || aiInputState is AiInputState.Streaming,
                                isFullPremium = walletState.isFullPremium,
                                onClose = { showRecentChatsDrawer = false },
                                onSelectThread = { thread ->
                                    didRestoreInitialModel = true
                                    val restoredModel = aiVm.loadSavedThread(thread)
                                    accountVm.saveSelectedAiModel(restoredModel)
                                    currentTab = AppTab.AI
                                },
                                onNewChat = {
                                    aiVm.startNewChat()
                                    currentTab = AppTab.AI
                                },
                                onOpenSettings = {
                                    showBetaAiSettings = true
                                },
                                onOpenUpgradePlan = { openUpgradePlans(null) },
                                onOpenLibrary = { activeStudioSection = StudioSheetSection.HISTORY },
                                onOpenImagesPortal = {
                                    val portal = com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel.PORTAL_3_9
                                    if (walletState.canAccessModel(portal)) {
                                        didRestoreInitialModel = true
                                        aiVm.selectModel(portal)
                                        accountVm.saveSelectedAiModel(portal)
                                        currentTab = AppTab.AI
                                    } else {
                                        openUpgradePlans(
                                            com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.betaMinimumSubscriptionTierFor(portal)
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Eclipse AI 3.9 Portal requires EclipseHome Lite or higher.")
                                        }
                                    }
                                },
                                onOpenScheduledRoutines = { currentTab = AppTab.ROUTINES },
                                onOpenCustomize = { activeStudioSection = StudioSheetSection.APPEARANCE },
                                onOpenAudioVideoWave = {
                                    val wave = com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel.WAVE_3_7
                                    if (walletState.canAccessModel(wave)) {
                                        didRestoreInitialModel = true
                                        aiVm.selectModel(wave)
                                        accountVm.saveSelectedAiModel(wave)
                                        currentTab = AppTab.AI
                                    } else {
                                        openUpgradePlans(
                                            com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.betaMinimumSubscriptionTierFor(wave)
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Eclipse AI 3.7 Wave requires EclipseHome Essential or higher.")
                                        }
                                    }
                                },
                                onCreateNotebook = { name ->
                                    val created = experiencePrefs.createNotebook(name)
                                    if (created != null) {
                                        scope.launch { snackbarHostState.showSnackbar("Created notebook \"${created.name}\"") }
                                    }
                                },
                                onDeleteNotebook = { nbId ->
                                    experiencePrefs.deleteNotebook(nbId)
                                },
                                onToggleThreadInNotebook = { nbId, threadId ->
                                    experiencePrefs.toggleThreadInNotebook(nbId, threadId)
                                },
                                onTogglePinThread = { threadId ->
                                    val pinned = experiencePrefs.togglePinThread(threadId)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(if (pinned) "Chat pinned to top" else "Chat unpinned")
                                    }
                                },
                                onRenameThread = { threadId, newTitle ->
                                    accountVm.renameAiThread(threadId, newTitle)
                                },
                                onDeleteThread = { threadId ->
                                    experiencePrefs.removeThreadMetadata(threadId)
                                    accountVm.deleteAiThread(threadId)
                                    aiVm.onThreadDeleted(threadId)
                                }
                            )
                        }

                        if (showBetaAiSettings) {
                            com.adamixeraiop.android.eclipsehome.ui.screens.BetaAiSettingsOverlay(
                                walletState = walletState,
                                currentThemeMode = ThemeModeSetting.fromRaw(preferences.themeMode),
                                betaState = betaState,
                                onSetNotifScheduledActions = betaStore::setNotifScheduledActions,
                                onSetNotifAiResponses = betaStore::setNotifAiResponses,
                                onSetNotifProductUpdates = betaStore::setNotifProductUpdates,
                                onSetNotifSuggestions = betaStore::setNotifSuggestions,
                                onSelectSystemTheme = { betaStore.setAiThemeFollowSystem(true) },
                                onSelectLightTheme = {
                                    betaStore.setAiThemeFollowSystem(false)
                                    accountVm.setThemeMode(ThemeModeSetting.LIGHT)
                                },
                                onSelectDarkTheme = {
                                    betaStore.setAiThemeFollowSystem(false)
                                    accountVm.setThemeMode(ThemeModeSetting.DARK)
                                },
                                onSetShowMediaWatermark = betaStore::setShowMediaWatermark,
                                onOpenUpgradePlan = {
                                    showBetaAiSettings = false
                                    openUpgradePlans(null)
                                },
                                onOpenUpgradePlanForTier = { targetTier ->
                                    showBetaAiSettings = false
                                    openUpgradePlans(targetTier)
                                },
                                onOpenReportBugDialog = {
                                    accountVm.clearBugReportError()
                                    showBetaReportBugDialog = true
                                },
                                onClose = { showBetaAiSettings = false }
                            )
                        }

                        if (currentTab == AppTab.AI && !isOnline && !showBetaAiSettings && !showRecentChatsDrawer) {
                            com.adamixeraiop.android.eclipsehome.ui.components.OfflineAiBubbleOverlay(
                                onRetry = {
                                    val connected = smartHomeVm.retryConnection()
                                    if (!connected) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Still offline. Please check your internet connection.")
                                        }
                                    }
                                },
                                onDismissToHome = {
                                    currentTab = AppTab.HOME
                                }
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    bottom = if (useRail || isImeVisible || showVirtualHouseMap || showLostDeviceFinder || showCreateRoutineBuilder || showRecentChatsDrawer || showBetaAiSettings) 16.dp else floatingBarClearance + 4.dp,
                                    start = 16.dp,
                                    end = 16.dp
                                )
                        )

                        if (!useRail && !isImeVisible && !showVirtualHouseMap && !showLostDeviceFinder && !showCreateRoutineBuilder && !showRecentChatsDrawer && !showBetaAiSettings) {
                            FloatingLiquidGlassNavBar(
                                items = floatingNavItems,
                                selectedIndex = visibleTabs.indexOf(currentTab).coerceAtLeast(0),
                                onSelectIndex = { index ->
                                    visibleTabs.getOrNull(index)?.let { currentTab = it }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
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
                        isPremium = walletState.isFullPremium,
                        walletState = walletState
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
                aiOffline = aiOffline,
                isPremium = walletState.isPremium,
                isGeneratingCustomFunction = isGeneratingCustomFunction,
                lanStatus = lanStatusByDeviceId[toolsDevice.id],
                onTestLan = { smartHomeVm.testDeviceLan(toolsDevice) },
                onPairSamsungTv = { smartHomeVm.pairSamsungTv(toolsDevice) },
                onSendSamsungTvKey = { key, updates, nextVol ->
                    smartHomeVm.sendSamsungTvKey(toolsDevice, key, updates, nextVol)
                },
                onLaunchSamsungTvApp = { tvApp ->
                    smartHomeVm.launchSamsungTvApp(toolsDevice, tvApp.appId, tvApp.label)
                },
                onUpdateLocalConnection = { ip, port, protoId, onUrl, offUrl, mac, ble ->
                    smartHomeVm.updateDeviceLocalConnection(
                        device = toolsDevice,
                        ipAddress = ip,
                        ipPort = port,
                        lanProtocolId = protoId,
                        customOnUrl = onUrl,
                        customOffUrl = offUrl,
                        macAddress = mac,
                        bluetoothAddress = ble
                    )
                },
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
                onGenerateCustomFunctionWithUranium = { goalPrompt ->
                    smartHomeVm.generateCustomDeviceFunctionWithUranium(
                        device = toolsDevice,
                        goalPrompt = goalPrompt,
                        assistant = sharedAiAssistant,
                        isPremium = walletState.isPremium
                    )
                },
                onRequestUpgrade = {
                    openUpgradePlans(com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.ULTRA)
                },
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

        val pendingConfirm = pendingRoutineConfirmation
        if (pendingConfirm != null) {
            AlertDialog(
                onDismissRequest = { smartHomeVm.resolveRoutineConfirmation(false) },
                containerColor = resolvedPalette.sheetSurface,
                titleContentColor = resolvedPalette.inkPrimary,
                textContentColor = resolvedPalette.inkSecondary,
                title = { Text(stringResource(R.string.routines_confirm_dialog_title)) },
                text = { Text(pendingConfirm.promptMessage) },
                confirmButton = {
                    Button(
                        onClick = { smartHomeVm.resolveRoutineConfirmation(true) },
                        modifier = Modifier.testTag("routine_confirm_run_btn")
                    ) {
                        Text(stringResource(R.string.routines_confirm_dialog_run))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { smartHomeVm.resolveRoutineConfirmation(false) },
                        modifier = Modifier.testTag("routine_confirm_cancel_btn")
                    ) {
                        Text(stringResource(R.string.routines_btn_cancel))
                    }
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
                currentUserEmail = effectiveUserEmail,
                walletState = walletState,
                preferences = preferences,
                aiThreads = aiThreads,
                activityLogs = activityLogs,
                isGeneratingLogo = isGeneratingLogo,
                onRedeemPremiumLite = accountVm::redeemPremiumLiteWithCoins,
                onRedeemPremium = accountVm::redeemPremiumWithCoins,
                onRedeemSubscriptionTier = accountVm::redeemSubscriptionTier,
                initialTargetTier = pendingUpgradeTargetTier,
                onSelectThemeMode = { mode ->
                    betaStore.setAiThemeFollowSystem(false)
                    accountVm.setThemeMode(mode)
                },
                onSelectCustomPreset = { preset ->
                    betaStore.setAiThemeFollowSystem(false)
                    accountVm.applyCustomThemePreset(preset)
                },
                onSetAnimationStyle = accountVm::setAnimationStyle,
                onSelectLauncherPreset = accountVm::setLauncherLogoPreset,
                onImportCustomLogoUri = accountVm::importCustomLogoFromUri,
                onGenerateCustomLogoPrompt = accountVm::generateCustomLogoWithUranium,
                onClearCustomLogo = accountVm::clearCustomLogoBadge,
                logoErrorMessage = logoErrorMessage,
                onDismissLogoError = accountVm::clearLogoErrorMessage,
                onApplyVectorEmblem = accountVm::createAndApplyVectorEmblem,
                isGeneratingAiSvg = isGeneratingAiSvg,
                aiSvgProgressText = aiSvgProgressText,
                generatedAiSvgLogo = generatedAiSvgLogo,
                onGenerateAiSvgLogo = accountVm::generateAiSvgLogo,
                onApplyGeneratedAiSvgLogo = accountVm::applyGeneratedAiSvgLogo,
                onLoadAiThread = { thread ->
                    didRestoreInitialModel = true
                    val restoredModel = aiVm.loadSavedThread(thread)
                    accountVm.saveSelectedAiModel(restoredModel)
                    currentTab = AppTab.AI
                },
                onStartSevenDayTrial = accountVm::startSevenDayTrial,
                onOpenGiftDialog = {
                    if (isDeviceOnlyMode) {
                        activeStudioSection = null
                        onExitGuest()
                    } else if (!isOnline) {
                        offlineDialogDismissed = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Your Internet connexion is missing, return later.")
                        }
                    } else {
                        accountVm.clearGiftDialogError()
                        showGiftDialog = true
                    }
                },
                onRequireGoogleSignIn = {
                    activeStudioSection = null
                    onExitGuest()
                },
                isGuestMode = isDeviceOnlyMode,
                onDismiss = {
                    activeStudioSection = null
                    pendingUpgradeTargetTier = null
                }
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

        if (showWhatsNewDialog) {
            com.adamixeraiop.android.eclipsehome.ui.screens.WhatsNewDialog(
                versionName = BuildConfig.VERSION_NAME,
                onStartTutorial = {
                    experiencePrefs.markWhatsNewSeen(BuildConfig.VERSION_CODE)
                    showWhatsNewDialog = false
                    showTutorialDialog = true
                },
                onDismiss = {
                    experiencePrefs.markWhatsNewSeen(BuildConfig.VERSION_CODE)
                    showWhatsNewDialog = false
                    if (experiencePrefs.shouldShowTutorialOnFirstLaunch()) {
                        showTutorialDialog = true
                    }
                }
            )
        }

        if (showTutorialDialog && !showWhatsNewDialog) {
            com.adamixeraiop.android.eclipsehome.ui.screens.FullAppTutorialDialog(
                onFinish = {
                    experiencePrefs.markTutorialCompleted()
                    showTutorialDialog = false
                },
                onSkip = {
                    experiencePrefs.markTutorialCompleted()
                    showTutorialDialog = false
                }
            )
        }

        val announcedModel = unannouncedModelToShow
        if (announcedModel != null && betaState.notifProductUpdates && !showWhatsNewDialog && !showTutorialDialog && activeStudioSection == null && !showGiftDialog) {
            com.adamixeraiop.android.eclipsehome.ui.components.NewModelAnnouncementDialog(
                model = announcedModel,
                onTryIt = {
                    experiencePrefs.markModelAnnounced(announcedModel.id)
                    unannouncedModelToShow = experiencePrefs.nextUnannouncedModelId(EclipseAiModel.availableForBuild().map { it.id })?.let { EclipseAiModel.fromId(it) }
                    currentTab = AppTab.AI
                    if (walletState.canAccessModel(announcedModel) || walletState.isFullPremium) {
                        didRestoreInitialModel = true
                        aiVm.selectModel(announcedModel)
                        accountVm.saveSelectedAiModel(announcedModel)
                    } else {
                        openUpgradePlans(
                            com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.betaMinimumSubscriptionTierFor(
                                announcedModel
                            )
                        )
                    }
                },
                onDismiss = {
                    experiencePrefs.markModelAnnounced(announcedModel.id)
                    unannouncedModelToShow = experiencePrefs.nextUnannouncedModelId(EclipseAiModel.availableForBuild().map { it.id })?.let { EclipseAiModel.fromId(it) }
                }
            )
        }

        if (showEnergyDashboard) {
            EnergyDashboardSheet(
                summary = energySummary,
                schedules = betaState.energySchedules,
                ecoModeLocalRouting = betaState.ecoModeLocalRoutingEnabled,
                onToggleEcoModeRouting = betaStore::setEcoModeLocalRoutingEnabled,
                onShutdownDevices = { ids ->
                    ids.forEach { targetId ->
                        devices.firstOrNull { it.id == targetId && it.powerOn }?.let { dev ->
                            smartHomeVm.toggleDevice(dev)
                        }
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar("Shutting down ${ids.size} high-draw device(s).")
                    }
                },
                onToggleDevicePower = { deviceId, targetOn ->
                    devices.firstOrNull { it.id == deviceId }?.let { dev ->
                        if (dev.powerOn != targetOn) smartHomeVm.toggleDevice(dev)
                    }
                },
                onAddQuickSchedule = { rule ->
                    betaStore.saveEnergySchedule(rule)
                    scope.launch {
                        snackbarHostState.showSnackbar("Added schedule: ${rule.title}")
                    }
                },
                onToggleSchedule = betaStore::toggleEnergySchedule,
                onDeleteSchedule = betaStore::removeEnergySchedule,
                onDismiss = { showEnergyDashboard = false }
            )
        }

        if (showManagePinnedPrompts) {
            ManagePinnedPromptsDialog(
                prompts = betaState.pinnedPrompts,
                confirmHighRiskEnabled = betaState.confirmHighRiskAiActions,
                onToggleConfirmHighRisk = betaStore::setConfirmHighRiskAiActions,
                onAddPrompt = { title, text ->
                    betaStore.savePinnedPrompt(
                        com.adamixeraiop.android.eclipsehome.core.PinnedAiPrompt(
                            title = title,
                            promptText = text
                        )
                    )
                },
                onRemovePrompt = betaStore::removePinnedPrompt,
                onDismiss = { showManagePinnedPrompts = false }
            )
        }

        pendingHighRiskPrompt?.let { riskyPrompt ->
            val summary = remember(riskyPrompt) {
                EnergyTelemetryEngine.describeHighRiskCommand(riskyPrompt)
            }
            HighRiskActionConfirmDialog(
                summary = summary,
                onConfirm = {
                    pendingHighRiskPrompt = null
                    executeAiPrompt(riskyPrompt, true)
                },
                onCancel = { pendingHighRiskPrompt = null }
            )
        }

        if (!isDeviceOnlyMode && walletState.shouldShowInitialTrialPrompt && activeStudioSection == null && !showGiftDialog && !showWhatsNewDialog && !showTutorialDialog && unannouncedModelToShow == null && activeReceivedGiftPopup == null) {
            TrialStartPromptDialog(
                onStartTrial = accountVm::startSevenDayTrial,
                onLater = accountVm::dismissTrialPrompt
            )
        }

        if (!isDeviceOnlyMode && walletState.shouldShowTrialExpiredPopup && !showWhatsNewDialog && !showTutorialDialog && activeReceivedGiftPopup == null) {
            TrialExpiredDialog(
                onOk = accountVm::markTrialExpiredPopupShown,
                onUpgradeNow = {
                    accountVm.markTrialExpiredPopupShown()
                    openUpgradePlans(null)
                }
            )
        }

        if (!isDeviceOnlyMode && showGiftDialog) {
            GiftSubscriptionDialog(
                senderEmail = effectiveUserEmail,
                currentCoins = walletState.coins,
                senderTier = walletState.tier,
                hasFreeGiftingPass = walletState.hasActiveFreeGiftingPass,
                freeGiftingCredits = walletState.giftedFreeGiftingCredits,
                isPermanentFreeGifting = walletState.giftedFreeGiftingPermanent,
                isOnline = isOnline,
                senderDisplayName = currentUserName,
                isFullPremium = walletState.isFullPremium,
                senderSubscriptionTier = walletState.subscriptionTier,
                isSending = isSendingGift,
                errorMessage = giftDialogError,
                onClearError = accountVm::clearGiftDialogError,
                onCalculateGiftQuote = { text, giftType ->
                    accountVm.calculateGiftDurationQuote(text, giftType)
                },
                onSendGift = { email, giftType, duration, quote, hideSenderName ->
                    if (!isOnline) {
                        offlineDialogDismissed = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Your Internet connexion is missing, return later.")
                        }
                    } else {
                        accountVm.sendTierGift(
                            recipientEmail = email,
                            giftType = giftType,
                            duration = duration,
                            quote = quote,
                            hideSenderName = hideSenderName,
                            senderDisplayName = currentUserName
                        )
                    }
                },
                onDismiss = {
                    accountVm.clearGiftDialogError()
                    showGiftDialog = false
                }
            )
        }

        if (showOfflinePopup) {
            OfflineMissingDialog(
                onOk = { offlineDialogDismissed = true }
            )
        }

        activeReceivedGiftPopup?.let { giftPopup ->
            GiftReceivedPopupDialog(
                notification = giftPopup,
                onDismiss = accountVm::dismissCurrentReceivedGiftPopup,
                onOpenGiftDialog = if (!isDeviceOnlyMode && giftPopup.giftType == com.adamixeraiop.android.eclipsehome.data.model.GiftType.FREE_GIFTING) {
                    {
                        accountVm.dismissCurrentReceivedGiftPopup()
                        if (!isOnline) {
                            offlineDialogDismissed = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Your Internet connexion is missing, return later.")
                            }
                        } else {
                            showGiftDialog = true
                        }
                    }
                } else null
            )
        }

        if (insufficientCoinsPopupVisible) {
            InsufficientCoinsDialog(
                onOk = accountVm::dismissInsufficientCoinsPopup
            )
        }

        if (showBetaReportBugDialog) {
            val appVersionLabel = remember { "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" }
            val deviceInfoLabel = remember {
                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} • Android ${android.os.Build.VERSION.RELEASE}".trim()
            }
            com.adamixeraiop.android.eclipsehome.ui.components.BetaReportBugDialog(
                isGuestMode = isDeviceOnlyMode,
                appVersionLabel = appVersionLabel,
                isSubmitting = isSubmittingBugReport,
                errorMessage = bugReportError,
                onClearError = accountVm::clearBugReportError,
                onSendBugReport = { issueText ->
                    accountVm.submitBugReport(
                        issueText = issueText,
                        senderDisplayName = currentUserName,
                        appVersion = appVersionLabel,
                        deviceInfo = deviceInfoLabel
                    )
                },
                onDismiss = {
                    accountVm.clearBugReportError()
                    showBetaReportBugDialog = false
                }
            )
        }

        val ownerBugPopup = activeOwnerBugPopup
        val userBugReplyPopup = activeUserBugReplyPopup
        if (ownerBugPopup != null && !isDeviceOnlyMode && com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.isOwnerEmail(effectiveUserEmail)) {
            com.adamixeraiop.android.eclipsehome.ui.components.OwnerBugReportPopupDialog(
                report = ownerBugPopup,
                isSendingReply = isSendingBugReply,
                errorMessage = bugReportError,
                onClearError = accountVm::clearBugReportError,
                onSendReply = { replyText ->
                    accountVm.sendOwnerBugReply(ownerBugPopup.id, replyText)
                },
                onDismiss = {
                    accountVm.clearBugReportError()
                    accountVm.dismissOwnerBugPopup(ownerBugPopup.id)
                }
            )
        } else if (userBugReplyPopup != null && !isDeviceOnlyMode) {
            com.adamixeraiop.android.eclipsehome.ui.components.UserBugReplyPopupDialog(
                report = userBugReplyPopup,
                onAcknowledge = {
                    accountVm.acknowledgeUserBugReplyPopup(userBugReplyPopup.id)
                }
            )
        }

        if (showPublishReleaseDialog) {
            com.adamixeraiop.android.eclipsehome.ui.screens.PublishCloudReleaseDialog(
                versionInfo = versionInfo,
                isPublishing = isPublishingVersion,
                errorMessage = publishReleaseError,
                onClearError = { publishReleaseError = null },
                onSubmit = { request ->
                    scope.launch {
                        isPublishingVersion = true
                        publishReleaseError = null
                        val res = cloudRepository.publishVersion(request)
                        isPublishingVersion = false
                        res.onSuccess { published ->
                            versionInfo = published
                            showPublishReleaseDialog = false
                            snackbarHostState.showSnackbar("Published v${published.latestVersionName} (Build ${published.latestVersionCode}) to the cloud.")
                        }.onFailure { err ->
                            publishReleaseError = err.localizedMessage ?: "Failed to publish cloud release. Please try again."
                        }
                    }
                },
                onDismiss = {
                    if (!isPublishingVersion) {
                        publishReleaseError = null
                        showPublishReleaseDialog = false
                    }
                }
            )
        }

        if (
            versionInfo.isOutdated &&
            dismissedOutdatedVersionCode != versionInfo.latestVersionCode &&
            activeStudioSection == null &&
            !showPublishReleaseDialog &&
            !showGiftDialog &&
            !showWhatsNewDialog &&
            !showTutorialDialog &&
            !insufficientCoinsPopupVisible &&
            activeReceivedGiftPopup == null &&
            !walletState.shouldShowInitialTrialPrompt &&
            !walletState.shouldShowTrialExpiredPopup
        ) {
            com.adamixeraiop.android.eclipsehome.ui.screens.OutdatedVersionDialog(
                versionInfo = versionInfo,
                onViewDetails = {
                    dismissedOutdatedVersionCode = versionInfo.latestVersionCode
                    currentTab = AppTab.MENU
                },
                onOpenUpdateUrl = { url ->
                    dismissedOutdatedVersionCode = versionInfo.latestVersionCode
                    openCloudUpdateUrl(url)
                },
                onDismiss = {
                    dismissedOutdatedVersionCode = versionInfo.latestVersionCode
                }
            )
        }

        if (languageState.phase != com.adamixeraiop.android.eclipsehome.core.TranslationPhase.IDLE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                com.adamixeraiop.android.eclipsehome.ui.components.AppTranslationProgressPill(state = languageState)
            }
        }
        }
    }
}
