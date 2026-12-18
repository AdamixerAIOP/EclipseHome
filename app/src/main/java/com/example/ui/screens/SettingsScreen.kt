package com.example.ui.screens

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AssistActivity
import com.example.R
import com.example.core.EclipseAccessibilityService
import com.example.core.EclipseLiveCoordinator
import com.example.core.LocationPermissionLevel
import com.example.core.TrustedAppChecker
import com.example.core.VectorEmblemSpec
import com.example.core.getAppCheckStatus
import com.example.data.model.AiSkill
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CloudSyncUiState
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.EcosystemDeviceTemplate
import com.example.data.model.LauncherLogoPreset
import com.example.data.model.LinkedEcosystemDoc
import com.example.data.model.ThemeModeSetting
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.example.ui.components.AppIconPresetGrid
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.rememberLocationPermissionFlow
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WhitePure
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(
    currentUserEmail: String,
    isGuestMode: Boolean,
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    cloudSyncState: CloudSyncUiState,
    linkedEcosystems: List<LinkedEcosystemDoc>,
    isGeneratingLogo: Boolean,
    onSyncCloudNow: () -> Unit,
    onSelectThemeMode: (ThemeModeSetting) -> Unit,
    onSelectCustomPreset: (CustomThemePreset) -> Unit,
    onUpdateCustomColors: (Long, Long, Long, Boolean) -> Unit,
    onSetAnimationStyle: (AnimationStyleSetting, Boolean) -> Unit,
    onSelectLauncherPreset: (LauncherLogoPreset) -> Unit,
    onImportCustomLogoUri: (Uri) -> Unit,
    onGenerateCustomLogoPrompt: (String) -> Unit,
    onClearCustomLogo: () -> Unit,
    logoErrorMessage: String? = null,
    onDismissLogoError: () -> Unit = {},
    onApplyVectorEmblem: (VectorEmblemSpec) -> Unit = {},
    isGeneratingAiSvg: Boolean = false,
    aiSvgProgressText: String? = null,
    generatedAiSvgLogo: com.example.ui.viewmodel.GeneratedAiSvgLogoState? = null,
    onGenerateAiSvgLogo: (String) -> Unit = {},
    onApplyGeneratedAiSvgLogo: () -> Unit = {},
    onToggleEcosystem: (TrustedEcosystem, Boolean, String) -> Unit,
    onImportEcosystemDevices: (TrustedEcosystem, List<EcosystemDeviceTemplate>) -> Unit,
    onToggleAiSkill: (AiSkill, Boolean) -> Unit,
    onEnableAllAiSkills: () -> Unit,
    onOpenStudioSection: (StudioSheetSection) -> Unit,
    onOpenGiftDialog: () -> Unit = {},
    versionInfo: com.example.core.AppVersionInfo = com.example.core.AppVersionInfo(),
    isPublishingVersion: Boolean = false,
    onCheckVersionNow: () -> Unit = {},
    onPublishCurrentVersion: () -> Unit = {},
    onReplayTutorial: () -> Unit = {},
    onShowWhatsNew: () -> Unit = {},
    onRequireGoogleSignIn: () -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val isPremium = walletState.isFullPremium
    val hasLiteOrFull = walletState.hasPremiumLiteOrFull

    val currentTheme = ThemeModeSetting.fromRaw(preferences.themeMode)
    val currentPreset = CustomThemePreset.fromRaw(preferences.customThemePreset)
    val currentAnim = AnimationStyleSetting.fromRaw(preferences.animationStyle)
    val currentLogoPreset = LauncherLogoPreset.fromId(preferences.launcherLogoPreset)
    val disabledSkillSet = remember(preferences.disabledSkills) { preferences.disabledSkills.toSet() }

    val accConnected by EclipseAccessibilityService.isConnected.collectAsStateWithLifecycle()
    val overlayActive by EclipseAccessibilityService.overlayEnabled.collectAsStateWithLifecycle()
    val locationFlow = rememberLocationPermissionFlow()
    val lifecycleOwner = LocalLifecycleOwner.current
    var installCheckTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                installCheckTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var logoPrompt by remember { mutableStateOf("") }
    var importDialogEcosystem by remember { mutableStateOf<TrustedEcosystem?>(null) }

    var builderPrimary by remember(preferences.customPrimaryHex) { mutableLongStateOf(preferences.customPrimaryHex) }
    var builderAccent by remember(preferences.customAccentHex) { mutableLongStateOf(preferences.customAccentHex) }
    var builderSurface by remember(preferences.customSurfaceHex) { mutableLongStateOf(preferences.customSurfaceHex) }
    var builderDark by remember(preferences.customDarkSurface) { mutableStateOf(preferences.customDarkSurface) }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportCustomLogoUri(uri)
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        installCheckTick++
    }
    val isAssistantRoleHeld = remember(installCheckTick) {
        val roleHeld = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        } else {
            false
        }
        val activeVis = runCatching {
            Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
        }.getOrNull().orEmpty()
        roleHeld || activeVis.startsWith(context.packageName)
    }
    val systemVoiceServiceLabel = remember(installCheckTick) {
        val raw = runCatching {
            Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
                ?: Settings.Secure.getString(context.contentResolver, "assistant")
        }.getOrNull().orEmpty()
        when {
            raw.isBlank() -> "None configured"
            raw.startsWith(context.packageName) -> "EclipseHome"
            else -> raw.substringBefore("/").substringAfterLast('.')
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = extraBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    EclipseBadgeOrb(size = 44.dp, customBadgeBase64 = preferences.customBadgeBase64)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "EclipseHome Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (isGuestMode) "Local Guest Profile" else currentUserEmail.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
                    modifier = Modifier.testTag("settings_plan_button")
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = palette.glow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    val isOwnerAccount = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail)
                    Text(
                        text = when {
                            isOwnerAccount -> "Owner • ${walletState.coins}c"
                            isPremium -> "Pro • ${walletState.coins}c"
                            hasLiteOrFull -> "Lite • ${walletState.coins}c"
                            else -> "${walletState.coins}c"
                        },
                        color = palette.glow
                    )
                }
            }
        }

        // 1. Google Cloud Sync Card
        item {
            GlassCard(highlighted = true, accentColor = palette.accent, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (cloudSyncState.lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                            contentDescription = "Google Cloud Sync",
                            tint = palette.accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GOOGLE CLOUD SYNC", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    }
                    StatusPill(
                        text = if (isGuestMode) "LOCAL ONLY" else if (cloudSyncState.isSyncing) "SYNCING" else "CLOUD READY",
                        accentColor = if (isGuestMode) AmberWarning else EmeraldSafe
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = cloudSyncState.statusLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkPrimary
                )
                if (cloudSyncState.lastSyncedAtMillis > 0L) {
                    val timeText = remember(cloudSyncState.lastSyncedAtMillis) {
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(cloudSyncState.lastSyncedAtMillis))
                    }
                    Text(
                        text = "Last synced at $timeText • Preferences, Wallet, Ecosystems & History",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (isGuestMode) {
                    Button(
                        onClick = onRequireGoogleSignIn,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign in with Google for Cloud Sync")
                    }
                } else {
                    Button(
                        onClick = onSyncCloudNow,
                        enabled = !cloudSyncState.isSyncing,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_cloud_sync_button")
                    ) {
                        if (cloudSyncState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Syncing with Google Cloud…")
                        } else {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync All with Google Cloud")
                        }
                    }
                }
            }
        }

        // 1A. Location Access ("Always Allow") Card
        item {
            val locStatusText = when (locationFlow.level) {
                LocationPermissionLevel.ALWAYS_ALLOWED -> stringResource(R.string.location_status_always)
                LocationPermissionLevel.FOREGROUND_ONLY -> stringResource(R.string.location_status_while_using)
                LocationPermissionLevel.DENIED -> stringResource(R.string.location_status_denied)
            }
            val locAccent = when (locationFlow.level) {
                LocationPermissionLevel.ALWAYS_ALLOWED -> EmeraldSafe
                LocationPermissionLevel.FOREGROUND_ONLY -> AmberWarning
                LocationPermissionLevel.DENIED -> CrimsonSos
            }
            GlassCard(
                highlighted = locationFlow.level != LocationPermissionLevel.ALWAYS_ALLOWED,
                accentColor = locAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_location_always_allow_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Location Access",
                            tint = locAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LOCATION ACCESS (ALWAYS ALLOW)",
                            style = MaterialTheme.typography.labelSmall,
                            color = locAccent
                        )
                    }
                    StatusPill(text = locStatusText, accentColor = locAccent)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when (locationFlow.level) {
                        LocationPermissionLevel.ALWAYS_ALLOWED ->
                            "\"${locationFlow.backgroundOptionLabel}\" is active for Locate Lost Devices, Emergency SOS, and Home Automations."
                        LocationPermissionLevel.FOREGROUND_ONLY ->
                            "Currently limited to while using EclipseHome. Upgrade to \"${locationFlow.backgroundOptionLabel}\" so Lost Device tracking, Emergency SOS, and Home Automations stay active in the background."
                        LocationPermissionLevel.DENIED ->
                            "Grant location access and enable \"${locationFlow.backgroundOptionLabel}\" to power Locate Lost Devices, Emergency SOS, and Arrive/Leave Home Automations."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (locationFlow.hasAlwaysAllowPermission) {
                    OutlinedButton(
                        onClick = { locationFlow.openSystemSettings() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_location_always_allow_button")
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manage Location Settings", color = palette.glow)
                    }
                } else {
                    Button(
                        onClick = { locationFlow.requestAlwaysAllowLocation() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_location_always_allow_button")
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (locationFlow.hasForegroundPermission) {
                                "Upgrade to \"${locationFlow.backgroundOptionLabel}\""
                            } else {
                                "Enable \"${locationFlow.backgroundOptionLabel}\" Location"
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { locationFlow.openSystemSettings() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_location_settings_button")
                    ) {
                        Text(
                            text = stringResource(R.string.location_open_app_settings),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }

        // 1B. Coins, Streaks & Saved History Card (moved cleanly out of minimalist Upgrade popup)
        item {
            val streakProgress = (walletState.streakDays.toFloat() / EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS).coerceIn(0f, 1f)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Stars, contentDescription = null, tint = palette.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("COINS, STREAKS & HISTORY", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                    }
                    StatusPill(
                        text = "${walletState.coins}c • ${walletState.streakDays}d",
                        accentColor = palette.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { streakProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = palette.primary,
                    trackColor = palette.hairline
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Today: ${walletState.todayActiveSeconds}s / 30s active OR ${walletState.todayOpenCount} / 15 opens\n" +
                        "• Daily streak: +1 coin/day • Every 7 days: +7 bonus coins\n" +
                        "• Google Sign-In bonus: +5 coins ${if (walletState.googleSignInBonusClaimed) "(Claimed)" else "(Available)"}\n" +
                        "• 250c or ${EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS}d streak unlocks Premium-Lite • 500c unlocks Full Premium",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenStudioSection(StudioSheetSection.HISTORY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_history_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.glow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("History", color = palette.glow)
                    }
                    OutlinedButton(
                        onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("View Plans", color = palette.primary)
                    }
                }
            }
        }

        // 2. Custom Themes & Color Builder Card
        item {
            GlassCard(highlighted = currentTheme == ThemeModeSetting.CUSTOM, accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.glow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CUSTOM THEMES & COLOR BUILDER", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeModeSetting.entries.forEach { mode ->
                        val locked = mode == ThemeModeSetting.CUSTOM && !hasLiteOrFull
                        FilterChip(
                            selected = currentTheme == mode,
                            onClick = {
                                if (locked) onOpenStudioSection(StudioSheetSection.PLANS_COINS)
                                else onSelectThemeMode(mode)
                            },
                            label = {
                                Text(if (locked) "Custom (Lite+)" else mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            },
                            leadingIcon = if (locked) {
                                { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                        )
                    }
                }

                if (hasLiteOrFull) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isPremium) "Presets" else "Starter Presets (Lite+)",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkPrimary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CustomThemePreset.entries.filter { it != CustomThemePreset.CUSTOM_BUILDER }) { preset ->
                            val presetLocked = !isPremium && !preset.availableInLite
                            FilterChip(
                                selected = currentTheme == ThemeModeSetting.CUSTOM && currentPreset == preset,
                                onClick = {
                                    if (presetLocked) onOpenStudioSection(StudioSheetSection.PLANS_COINS)
                                    else onSelectCustomPreset(preset)
                                },
                                label = { Text(if (presetLocked) "${preset.label} (Pro)" else preset.label) },
                                leadingIcon = {
                                    if (presetLocked) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(12.dp))
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color(preset.primaryHex))
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (isPremium) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Custom Color Builder", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        ColorSwatchRow(
                            title = "Primary",
                            selectedHex = builderPrimary,
                            options = listOf(0xFFF7C670, 0xFF3B72FF, 0xFF7C3AED, 0xFF059669, 0xFFE11D48, 0xFFD97706),
                            onSelect = {
                                builderPrimary = it
                                onUpdateCustomColors(builderPrimary, builderAccent, builderSurface, builderDark)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ColorSwatchRow(
                            title = "Accent",
                            selectedHex = builderAccent,
                            options = listOf(0xFFC27918, 0xFF38BDF8, 0xFF06B6D4, 0xFFA855F7, 0xFF14B8A6, 0xFFFB7185),
                            onSelect = {
                                builderAccent = it
                                onUpdateCustomColors(builderPrimary, builderAccent, builderSurface, builderDark)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ColorSwatchRow(
                            title = "Backdrop",
                            selectedHex = builderSurface,
                            options = if (builderDark) {
                                listOf(0xFF0D131F, 0xFF0A0F1F, 0xFF0F1024, 0xFF081C15, 0xFF170B16)
                            } else {
                                listOf(0xFFF5F7FF, 0xFFF2FBF7, 0xFFFFF8F1, 0xFFFDF2F8, 0xFFF0F9FF)
                            },
                            onSelect = {
                                builderSurface = it
                                onUpdateCustomColors(builderPrimary, builderAccent, builderSurface, builderDark)
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dark Custom Canvas", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                            Switch(
                                checked = builderDark,
                                onCheckedChange = { dark ->
                                    builderDark = dark
                                    builderSurface = if (dark) 0xFF0D131F else 0xFFF5F7FF
                                    onUpdateCustomColors(builderPrimary, builderAccent, builderSurface, dark)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Custom Animations Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Animation, contentDescription = null, tint = palette.glow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CUSTOM ANIMATIONS", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (!isPremium) {
                    Text(
                        text = "Upgrade to EclipseHome Premium to customize UI motion curves and ambient backdrop drift.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AnimationStyleSetting.entries) { style ->
                            FilterChip(
                                selected = currentAnim == style,
                                onClick = { onSetAnimationStyle(style, preferences.ambientMotionEnabled) },
                                label = { Text(style.label) },
                                modifier = Modifier.testTag("anim_style_${style.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ambient Backdrop Motion", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        Switch(
                            checked = preferences.ambientMotionEnabled,
                            onCheckedChange = { onSetAnimationStyle(currentAnim, it) }
                        )
                    }
                }
            }
        }

        // 4. Custom App Logo Card (Uranium AI + Photo Picker + Launcher Presets)
        item {
            GlassCard(highlighted = preferences.customBadgeBase64.isNotBlank(), accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EclipseBadgeOrb(size = 48.dp, customBadgeBase64 = preferences.customBadgeBase64)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CUSTOM APP LOGO", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                        Text(
                            text = "Create with Eclipse AI 5 Uranium, import a photo, or swap home-screen icon presets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                AppIconPresetGrid(
                    currentPreset = currentLogoPreset,
                    canUsePresets = hasLiteOrFull,
                    onSelectPreset = onSelectLauncherPreset,
                    onRequireUpgrade = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) }
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (!hasLiteOrFull) {
                    OutlinedButton(onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) }) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock App Icons & Custom Badge (Lite+)")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_import_logo_button")
                        ) {
                            Text("Import Photo", color = palette.glow)
                        }
                        if (preferences.customBadgeBase64.isNotBlank()) {
                            TextButton(onClick = onClearCustomLogo) {
                                Text("Reset Logo", color = palette.inkSecondary)
                            }
                        }
                    }
                    if (isPremium) {
                        Spacer(modifier = Modifier.height(10.dp))
                        DualLogoCreatorCard(
                            isPremium = isPremium,
                            isGeneratingLogo = isGeneratingLogo,
                            logoErrorMessage = logoErrorMessage,
                            onDismissLogoError = onDismissLogoError,
                            onGenerateCustomLogoPrompt = onGenerateCustomLogoPrompt,
                            onApplyVectorEmblem = onApplyVectorEmblem,
                            isGeneratingAiSvg = isGeneratingAiSvg,
                            aiSvgProgressText = aiSvgProgressText,
                            generatedAiSvgLogo = generatedAiSvgLogo,
                            onGenerateAiSvgLogo = onGenerateAiSvgLogo,
                            onApplyGeneratedAiSvgLogo = onApplyGeneratedAiSvgLogo
                        )
                    }
                    val appCheckInfo = remember { getAppCheckStatus() }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = EmeraldSafe,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = appCheckInfo.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }

        // 5. Trusted Apps Allowlist (SmartThings, Google Home, SmartLife ONLY)
        item {
            GlassCard(highlighted = true, accentColor = EmeraldSafe, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldSafe)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("TRUSTED SMART HOME APPS ONLY", style = MaterialTheme.typography.labelSmall, color = EmeraldSafe)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "For security, EclipseHome strictly permits linking ONLY SmartThings, Google Home, and SmartLife.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrustedEcosystem.entries.forEach { eco ->
                        val doc = linkedEcosystems.firstOrNull { it.provider == eco.providerId }
                        val installed = remember(eco.packageName, installCheckTick) {
                            TrustedAppChecker.isInstalled(context, eco)
                        }
                        val isLinked = installed && (doc?.linked == true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isLinked) palette.cardHighlightedColor else palette.cardColor,
                            border = BorderStroke(1.dp, if (isLinked) EmeraldSafe.copy(alpha = 0.5f) else palette.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_eco_${eco.providerId.lowercase()}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isLinked) Icons.Rounded.CheckCircle else Icons.Rounded.Link,
                                                contentDescription = null,
                                                tint = if (isLinked) EmeraldSafe else if (installed) palette.glow else CrimsonSos,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(eco.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                                        }
                                        Text(eco.capabilitiesSummary, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                                        Text(
                                            text = if (installed) "Installed on this device" else "Not installed on this device • Linking blocked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (installed) EmeraldSafe else CrimsonSos
                                        )
                                    }
                                    if (!isPremium) {
                                        OutlinedButton(onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) }) {
                                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Pro")
                                        }
                                    } else if (!installed) {
                                        OutlinedButton(
                                            onClick = { TrustedAppChecker.openPlayStoreInstall(context, eco) },
                                            modifier = Modifier.testTag("install_eco_${eco.providerId.lowercase()}")
                                        ) {
                                            Text("Install App")
                                        }
                                    } else {
                                        Button(
                                            onClick = { onToggleEcosystem(eco, !isLinked, eco.displayName) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isLinked) palette.cardColor else palette.geminiBlueAction,
                                                contentColor = if (isLinked) palette.inkPrimary else WhitePure
                                            )
                                        ) {
                                            Text(if (isLinked) "Unlink" else "Link")
                                        }
                                    }
                                }
                                if (isLinked && isPremium && installed) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { TrustedAppChecker.openInstalledApp(context, eco) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Open App")
                                        }
                                        Button(
                                            onClick = { importDialogEcosystem = eco },
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("import_devices_${eco.providerId.lowercase()}")
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Import Devices")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Uranium AI Skills & Modes Card (Strictly Eclipse AI 5 Uranium only)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = palette.glow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("URANIUM AI SKILLS & TOOLS", style = MaterialTheme.typography.labelSmall, color = palette.glow)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(text = "Uranium Only", accentColor = palette.accent)
                        if (isPremium && disabledSkillSet.isNotEmpty()) {
                            TextButton(onClick = onEnableAllAiSkills) {
                                Text("Enable All", color = palette.glow)
                            }
                        }
                    }
                }
                Text(
                    text = if (isPremium) {
                        "Skills and studio modes apply exclusively to Eclipse AI 5 Uranium. Carbon, Helium, Hydrogen, and Radium stay unrestricted."
                    } else {
                        "EclipseHome Premium unlocks Eclipse AI 5 Uranium skills and studio modes. Other models ignore skill toggles."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiSkill.entries.forEach { skill ->
                        val enabled = skill.id !in disabledSkillSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = skill.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isPremium) palette.inkPrimary else palette.inkSecondary
                                )
                                Text(
                                    text = skill.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                            Switch(
                                checked = if (isPremium) enabled else false,
                                enabled = isPremium,
                                onCheckedChange = {
                                    if (isPremium) {
                                        onToggleAiSkill(skill, it)
                                    } else {
                                        onOpenStudioSection(StudioSheetSection.PLANS_COINS)
                                    }
                                },
                                modifier = Modifier.testTag("skill_switch_${skill.id}")
                            )
                        }
                    }
                }
                if (!isPremium) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock Eclipse AI 5 Uranium")
                    }
                }
            }
        }

        // 7. Default Phone Assistant & Voice Access Card
        item {
            val activeAssistantModel = if (isPremium) EclipseAiModel.URANIUM else EclipseAiModel.RADIUM
            GlassCard(highlighted = true, accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Assistant, contentDescription = null, tint = palette.glow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DEFAULT PHONE ASSISTANT & VOICE ACCESS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.glow
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        StatusPill(
                            text = if (isAssistantRoleHeld) "Active" else "Setup Needed",
                            accentColor = if (isAssistantRoleHeld) EmeraldSafe else AmberWarning
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Home button Assist routes to ${activeAssistantModel.displayName} (${activeAssistantModel.backendModelName}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = if (isAssistantRoleHeld) {
                        if (isPremium) "Active Default Assistant ($systemVoiceServiceLabel): long-pressing Home launches Eclipse AI 5 Uranium."
                        else "Active Default Assistant ($systemVoiceServiceLabel): long-pressing Home launches Eclipse AI 4 Radium."
                    } else {
                        "Current system assistant: $systemVoiceServiceLabel. Set EclipseHome as Default Digital Assistant app AND ensure Home button long-press is mapped to Digital Assistant in device Navigation Settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                val rm = context.getSystemService(RoleManager::class.java)
                                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
                                    return@Button
                                }
                            }
                            val fallback = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            val defaultApps = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(fallback) }
                                .onFailure { runCatching { context.startActivity(defaultApps) } }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAssistantRoleHeld) EmeraldSafe else palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("set_default_assistant_button")
                    ) {
                        Text(if (isAssistantRoleHeld) "Assistant Settings" else "Set Default")
                    }
                    OutlinedButton(
                        onClick = {
                            val testIntent = Intent(context, AssistActivity::class.java).apply {
                                action = Intent.ACTION_ASSIST
                            }
                            context.startActivity(testIntent)
                        },
                        modifier = Modifier.weight(1f).testTag("test_home_assist_button")
                    ) {
                        Text("Test Home Assist", color = palette.glow)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        val defaultApps = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(defaultApps) }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("open_default_apps_button")
                ) {
                    Text(
                        text = "Open Android Default Apps -> Digital Assistant App",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = if (accConnected) EmeraldSafe else AmberWarning, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (accConnected) "Voice Access Service Connected" else "Accessibility Service Required",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary
                        )
                    }
                    TextButton(onClick = { EclipseAccessibilityService.openAccessibilitySettings(context) }) {
                        Text(if (accConnected) "Configure" else "Enable", color = palette.glow)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Voice Access Numbered Overlay", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                    Switch(
                        checked = overlayActive,
                        enabled = accConnected,
                        onCheckedChange = { EclipseAccessibilityService.toggleVoiceAccessOverlay(it) },
                        modifier = Modifier.testTag("voice_access_overlay_switch")
                    )
                }

                val canOverlay = remember(installCheckTick) {
                    EclipseLiveCoordinator.canDrawOverlays(context)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "AI Live Display Over Other Apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (canOverlay) "Granted • Floating AI Live & orb enabled" else "Required to show AI Live & orb over other apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canOverlay) EmeraldSafe else AmberWarning
                        )
                    }
                    TextButton(
                        onClick = { EclipseLiveCoordinator.openOverlayPermissionSettings(context) },
                        modifier = Modifier.testTag("settings_overlay_permission_button")
                    ) {
                        Text(if (canOverlay) "Configured" else "Allow", color = palette.glow)
                    }
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_guide_whats_new_card")
            ) {
                Text(
                    text = "App Guide & Release Notes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Replay the interactive 7-step EclipseHome tour or review everything new in v${BuildConfig.VERSION_NAME}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReplayTutorial,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_replay_tutorial_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("App Tutorial", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onShowWhatsNew,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("settings_whats_new_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NewReleases,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("What's New", maxLines = 1)
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppVersionStatusCard(
                    versionInfo = versionInfo,
                    isOwner = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail),
                    isGuestMode = isGuestMode,
                    isPublishing = isPublishingVersion,
                    onCheckNow = onCheckVersionNow,
                    onPublishCurrentVersion = onPublishCurrentVersion
                )
                Text(
                    text = "Eclipse AI 5 Uranium • End-to-End Encrypted Cloud",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary.copy(alpha = 0.7f)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(76.dp)) }
    }

    FloatingActionButton(
        onClick = {
            if (isGuestMode) onRequireGoogleSignIn() else onOpenGiftDialog()
        },
        containerColor = if (isGuestMode) palette.cardColor else palette.primary,
        contentColor = if (isGuestMode) palette.inkSecondary else (if (palette.isDark) ObsidianVoid else WhitePure),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = extraBottomPadding + 12.dp)
            .testTag("settings_gift_fab")
    ) {
        Icon(
            imageVector = Icons.Rounded.CardGiftcard,
            contentDescription = if (isGuestMode) "Sign in to gift a plan" else "Gift a Plan"
        )
    }
    }

    val ecoToImport = importDialogEcosystem
    if (ecoToImport != null) {
        val templates = remember(ecoToImport) { ecoToImport.importableTemplates() }
        val checkedMap = remember(ecoToImport) {
            mutableStateMapOf<String, Boolean>().apply {
                templates.forEach { put(it.id, true) }
            }
        }
        AlertDialog(
            onDismissRequest = { importDialogEcosystem = null },
            containerColor = palette.sheetSurface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text("Import from ${ecoToImport.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Select compatible devices to add to your EclipseHome household:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    templates.forEach { tmpl ->
                        val checked = checkedMap[tmpl.id] == true
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { checkedMap[tmpl.id] = !checked }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { checkedMap[tmpl.id] = it }
                            )
                            Column {
                                Text(tmpl.name, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                Text("${tmpl.room} • ${tmpl.deviceType.label}", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = templates.filter { checkedMap[it.id] == true }
                        onImportEcosystemDevices(ecoToImport, chosen)
                        importDialogEcosystem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
                ) {
                    Text("Import Selected")
                }
            },
            dismissButton = {
                TextButton(onClick = { importDialogEcosystem = null }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedHex: Long,
    options: List<Long>,
    onSelect: (Long) -> Unit
) {
    val palette = EclipseTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { hex ->
                val isSelected = hex == selectedHex
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.inkPrimary else palette.hairline,
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected $title color",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
