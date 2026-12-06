package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CachedActivityLogEntity
import com.example.data.local.CachedAiThreadEntity
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.LauncherLogoPreset
import com.example.data.model.LinkedEcosystemDoc
import com.example.data.model.ThemeModeSetting
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.WhitePure

enum class StudioSheetSection(val title: String) {
    PLANS_COINS("Plans & Coins"),
    APPEARANCE("Themes & Logo"),
    ECOSYSTEMS("Trusted Apps"),
    HISTORY("History")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansAndRewardsSheet(
    initialSection: StudioSheetSection = StudioSheetSection.PLANS_COINS,
    currentUserEmail: String,
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    aiThreads: List<CachedAiThreadEntity>,
    activityLogs: List<CachedActivityLogEntity>,
    linkedEcosystems: List<LinkedEcosystemDoc>,
    isGeneratingLogo: Boolean,
    onRedeemPremium: () -> Unit,
    onSelectThemeMode: (ThemeModeSetting) -> Unit,
    onSelectCustomPreset: (CustomThemePreset) -> Unit,
    onSetAnimationStyle: (AnimationStyleSetting, Boolean) -> Unit,
    onSelectLauncherPreset: (LauncherLogoPreset) -> Unit,
    onImportCustomLogoUri: (Uri) -> Unit,
    onGenerateCustomLogoPrompt: (String) -> Unit,
    onClearCustomLogo: () -> Unit,
    onToggleEcosystem: (TrustedEcosystem, Boolean, String) -> Unit,
    onLoadAiThread: (CachedAiThreadEntity) -> Unit,
    onRequireGoogleSignIn: () -> Unit,
    isGuestMode: Boolean,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialSection) { mutableIntStateOf(initialSection.ordinal) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetSurface,
        contentColor = palette.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EclipseBadgeOrb(size = 40.dp, customBadgeBase64 = preferences.customBadgeBase64)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (walletState.isLifetimeOwner) "EclipseHome Owner Lifetime"
                            else if (walletState.isPremium) "EclipseHome Premium"
                            else "EclipseHome Free",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "${walletState.coins} Coins • ${walletState.streakDays}d Streak",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.glow
                        )
                    }
                }
                StatusPill(
                    text = if (walletState.integrityVerified) "AES-GCM ENCRYPTED" else "RECOVERED",
                    accentColor = Color(0xFF16A34A)
                )
            }

            ScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = Color.Transparent,
                contentColor = palette.primary,
                edgePadding = 0.dp
            ) {
                StudioSheetSection.entries.forEachIndexed { idx, sec ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(sec.title) }
                    )
                }
            }

            when (StudioSheetSection.entries[activeTab]) {
                StudioSheetSection.PLANS_COINS -> PlansCoinsSection(
                    currentUserEmail = currentUserEmail,
                    walletState = walletState,
                    isGuestMode = isGuestMode,
                    onRedeemPremium = onRedeemPremium,
                    onRequireGoogleSignIn = onRequireGoogleSignIn
                )

                StudioSheetSection.APPEARANCE -> AppearanceLogoSection(
                    walletState = walletState,
                    preferences = preferences,
                    isGeneratingLogo = isGeneratingLogo,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectCustomPreset = onSelectCustomPreset,
                    onSetAnimationStyle = onSetAnimationStyle,
                    onSelectLauncherPreset = onSelectLauncherPreset,
                    onImportCustomLogoUri = onImportCustomLogoUri,
                    onGenerateCustomLogoPrompt = onGenerateCustomLogoPrompt,
                    onClearCustomLogo = onClearCustomLogo,
                    onSwitchToPlans = { activeTab = StudioSheetSection.PLANS_COINS.ordinal }
                )

                StudioSheetSection.ECOSYSTEMS -> TrustedEcosystemsSection(
                    isPremium = walletState.isPremium,
                    linkedEcosystems = linkedEcosystems,
                    onToggleEcosystem = onToggleEcosystem,
                    onSwitchToPlans = { activeTab = StudioSheetSection.PLANS_COINS.ordinal }
                )

                StudioSheetSection.HISTORY -> HistorySection(
                    isPremium = walletState.isPremium,
                    aiThreads = aiThreads,
                    activityLogs = activityLogs,
                    onLoadAiThread = {
                        onLoadAiThread(it)
                        onDismiss()
                    },
                    onSwitchToPlans = { activeTab = StudioSheetSection.PLANS_COINS.ordinal }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PlansCoinsSection(
    currentUserEmail: String,
    walletState: WalletUiState,
    isGuestMode: Boolean,
    onRedeemPremium: () -> Unit,
    onRequireGoogleSignIn: () -> Unit
) {
    val palette = EclipseTheme.palette
    val canRedeem = !walletState.isPremium && walletState.coins >= EclipsePlanLimits.PREMIUM_COIN_COST
    val progress = (walletState.coins.toFloat() / EclipsePlanLimits.PREMIUM_COIN_COST).coerceIn(0f, 1f)

    GlassCard(highlighted = true, accentColor = palette.primary, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Stars, contentDescription = null, tint = Color(0xFFF59E0B))
            Spacer(modifier = Modifier.width(8.dp))
            Text("ENCRYPTED COIN WALLET & STREAKS", style = MaterialTheme.typography.labelSmall, color = palette.glow)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${walletState.coins} / ${EclipsePlanLimits.PREMIUM_COIN_COST} Coins",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = palette.inkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = palette.primary,
            trackColor = palette.hairline
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "• Today: ${walletState.todayActiveSeconds}s / 30s active OR ${walletState.todayOpenCount} / 15 opens\n" +
                "• Daily streak: +1 coin/day • Every 7-day streak: +7 bonus coins\n" +
                "• Google Sign-In bonus: +5 coins ${if (walletState.googleSignInBonusClaimed) "(Claimed)" else "(Available)"}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))
        when {
            walletState.isLifetimeOwner -> {
                StatusPill(
                    text = "OWNER LIFETIME PREMIUM ACTIVE ($currentUserEmail)",
                    accentColor = Color(0xFF16A34A)
                )
            }
            walletState.isPremium -> {
                StatusPill(text = "ECLIPSEHOME PREMIUM UNLOCKED", accentColor = Color(0xFF16A34A))
            }
            else -> {
                Button(
                    onClick = onRedeemPremium,
                    enabled = canRedeem,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("redeem_premium_button")
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (canRedeem) "Unlock EclipseHome Premium (500 Coins)"
                        else "Need ${EclipsePlanLimits.PREMIUM_COIN_COST - walletState.coins} more coins"
                    )
                }
                if (isGuestMode) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(onClick = onRequireGoogleSignIn, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign in with Google (+5 Coins & Cloud Sync)", color = palette.glow)
                    }
                }
            }
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("ECLIPSEHOME FREE", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
        Text(
            text = "• Eclipse AI 1 Carbon (Unlimited app help) + 2 Helium, 3 Hydrogen & 4 Radium sharing 1,000 tokens/hour pool (1 token = 1 letter)\n" +
                "• Up to 15 Smart Devices & 15 Sensors\n" +
                "• Up to 5 Household Admins\n" +
                "• Light Mode & Dark Mode",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkPrimary
        )
    }

    GlassCard(highlighted = walletState.isPremium, accentColor = palette.accent, modifier = Modifier.fillMaxWidth()) {
        Text("ECLIPSEHOME PREMIUM (500 COINS)", style = MaterialTheme.typography.labelSmall, color = palette.glow)
        Text(
            text = "• All 5 Models including Eclipse AI 5 Uranium + Unlimited Tokens\n" +
                "• Code, Image, Playable Music, Storyboard Video, Deep Research & Eclipse AI Live (Camera, Screen Share, Mic)\n" +
                "• Full Activity & AI History Saving + Google Cloud Sync\n" +
                "• Unlimited Devices, Sensors & Admins\n" +
                "• Custom Themes, Custom Animations & Custom App Logo\n" +
                "• Secure Link with SmartThings, Google Home & SmartLife ONLY\n" +
                "• Add custom AI device functions with Uranium",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkPrimary
        )
    }
}

@Composable
private fun AppearanceLogoSection(
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    isGeneratingLogo: Boolean,
    onSelectThemeMode: (ThemeModeSetting) -> Unit,
    onSelectCustomPreset: (CustomThemePreset) -> Unit,
    onSetAnimationStyle: (AnimationStyleSetting, Boolean) -> Unit,
    onSelectLauncherPreset: (LauncherLogoPreset) -> Unit,
    onImportCustomLogoUri: (Uri) -> Unit,
    onGenerateCustomLogoPrompt: (String) -> Unit,
    onClearCustomLogo: () -> Unit,
    onSwitchToPlans: () -> Unit
) {
    val palette = EclipseTheme.palette
    val currentTheme = ThemeModeSetting.fromRaw(preferences.themeMode)
    val currentPreset = CustomThemePreset.fromRaw(preferences.customThemePreset)
    val currentAnim = AnimationStyleSetting.fromRaw(preferences.animationStyle)
    val currentLogoPreset = LauncherLogoPreset.fromId(preferences.launcherLogoPreset)
    var logoPrompt by remember { mutableStateOf("") }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportCustomLogoUri(uri)
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("THEME MODE", style = MaterialTheme.typography.labelSmall, color = palette.glow)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeModeSetting.entries.forEach { mode ->
                val locked = mode == ThemeModeSetting.CUSTOM && !walletState.isPremium
                FilterChip(
                    selected = currentTheme == mode,
                    onClick = {
                        if (locked) onSwitchToPlans() else onSelectThemeMode(mode)
                    },
                    label = {
                        Text(
                            if (locked) "Custom (Pro)" else mode.name.lowercase().replaceFirstChar { it.uppercase() }
                        )
                    },
                    leadingIcon = if (locked) {
                        { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                )
            }
        }

        if (walletState.isPremium) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("PREMIUM CUSTOM THEMES", style = MaterialTheme.typography.labelSmall, color = palette.glow)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CustomThemePreset.entries.filter { it != CustomThemePreset.CUSTOM_BUILDER }) { preset ->
                    FilterChip(
                        selected = currentTheme == ThemeModeSetting.CUSTOM && currentPreset == preset,
                        onClick = { onSelectCustomPreset(preset) },
                        label = { Text(preset.label) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.primaryHex))
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("CUSTOM ANIMATIONS", style = MaterialTheme.typography.labelSmall, color = palette.glow)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimationStyleSetting.entries.forEach { style ->
                    FilterChip(
                        selected = currentAnim == style,
                        onClick = { onSetAnimationStyle(style, preferences.ambientMotionEnabled) },
                        label = { Text(style.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ambient Backdrop Motion", color = palette.inkPrimary)
                Switch(
                    checked = preferences.ambientMotionEnabled,
                    onCheckedChange = { onSetAnimationStyle(currentAnim, it) }
                )
            }
        }
    }

    GlassCard(highlighted = walletState.isPremium, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.glow)
            Spacer(modifier = Modifier.width(8.dp))
            Text("CUSTOM APP LOGO (PREMIUM)", style = MaterialTheme.typography.labelSmall, color = palette.glow)
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (!walletState.isPremium) {
            Text(
                text = "Unlock EclipseHome Premium to switch launcher icon presets, import a custom logo image, or generate one with Eclipse AI 5 Uranium.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onSwitchToPlans) {
                Text("View Upgrade Options", color = palette.glow)
            }
        } else {
            Text("Launcher Icon Presets", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LauncherLogoPreset.entries) { preset ->
                    FilterChip(
                        selected = currentLogoPreset == preset,
                        onClick = { onSelectLauncherPreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        logoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import Image", color = palette.glow)
                }
                if (preferences.customBadgeBase64.isNotBlank()) {
                    TextButton(onClick = onClearCustomLogo) {
                        Text("Reset Badge", color = palette.inkSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = logoPrompt,
                onValueChange = { logoPrompt = it },
                label = { Text("Create logo with Uranium AI…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = { onGenerateCustomLogoPrompt(logoPrompt) },
                enabled = !isGeneratingLogo,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = WhitePure
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isGeneratingLogo) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating with Uranium…")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate Logo with Eclipse AI 5 Uranium")
                }
            }
        }
    }
}

@Composable
private fun TrustedEcosystemsSection(
    isPremium: Boolean,
    linkedEcosystems: List<LinkedEcosystemDoc>,
    onToggleEcosystem: (TrustedEcosystem, Boolean, String) -> Unit,
    onSwitchToPlans: () -> Unit
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette

    GlassCard(highlighted = true, accentColor = Color(0xFF16A34A), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFF16A34A))
            Spacer(modifier = Modifier.width(8.dp))
            Text("TRUSTED 3-APP ALLOWLIST ONLY", style = MaterialTheme.typography.labelSmall, color = Color(0xFF16A34A))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "For maximum home security, EclipseHome permits linking ONLY SmartThings, Google Home, and SmartLife. Unverified third-party bridges are blocked by app & cloud rules.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
    }

    TrustedEcosystem.entries.forEach { eco ->
        val doc = linkedEcosystems.firstOrNull { it.provider == eco.providerId }
        val isLinked = doc?.linked == true
        val installed = remember(eco.packageName) {
            runCatching {
                context.packageManager.getPackageInfo(eco.packageName, 0)
                true
            }.getOrDefault(false)
        }

        GlassCard(
            highlighted = isLinked,
            accentColor = if (isLinked) Color(0xFF16A34A) else palette.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ecosystem_${eco.providerId.lowercase()}")
        ) {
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
                            tint = if (isLinked) Color(0xFF16A34A) else palette.glow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(eco.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Text(eco.capabilitiesSummary, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(
                        text = if (installed) "Installed on this device" else "Cloud bridge ready (companion app optional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                }
                if (!isPremium) {
                    OutlinedButton(onClick = onSwitchToPlans) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pro")
                    }
                } else {
                    Button(
                        onClick = { onToggleEcosystem(eco, !isLinked, eco.displayName) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLinked) palette.cardHighlightedColor else palette.geminiBlueAction,
                            contentColor = if (isLinked) palette.inkPrimary else WhitePure
                        )
                    ) {
                        Text(if (isLinked) "Unlink" else "Link")
                    }
                }
            }
            if (isLinked) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        val launch = context.packageManager.getLaunchIntentForPackage(eco.packageName)
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse(eco.webFallbackUrl))
                        runCatching { context.startActivity(launch) }
                    }
                ) {
                    Text("Open ${eco.displayName}", color = palette.glow)
                }
            }
        }
    }
}

@Composable
private fun HistorySection(
    isPremium: Boolean,
    aiThreads: List<CachedAiThreadEntity>,
    activityLogs: List<CachedActivityLogEntity>,
    onLoadAiThread: (CachedAiThreadEntity) -> Unit,
    onSwitchToPlans: () -> Unit
) {
    val palette = EclipseTheme.palette
    if (!isPremium) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.glow)
            Spacer(modifier = Modifier.height(6.dp))
            Text("History Saving is an EclipseHome Premium Feature", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            Text(
                text = "Upgrade with 500 earned coins to save all AI conversations and home activity timelines across Google Cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onSwitchToPlans,
                colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
            ) {
                Text("Unlock History Saving")
            }
        }
        return
    }

    Text("SAVED AI THREADS (${aiThreads.size})", style = MaterialTheme.typography.labelSmall, color = palette.glow)
    if (aiThreads.isEmpty()) {
        Text("No saved AI threads yet.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
    } else {
        aiThreads.take(12).forEach { thread ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLoadAiThread(thread) },
                shape = RoundedCornerShape(16.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(thread.title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                    Text(
                        text = "${thread.modelId.uppercase()} • ${thread.previewText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 2
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text("ACTIVITY LOGS (${activityLogs.size})", style = MaterialTheme.typography.labelSmall, color = palette.accent)
    if (activityLogs.isEmpty()) {
        Text("No activity logs recorded yet.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
    } else {
        activityLogs.take(20).forEach { log ->
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Text("${log.category} • ${log.title}", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                if (log.details.isNotBlank()) {
                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                }
            }
        }
    }
}
