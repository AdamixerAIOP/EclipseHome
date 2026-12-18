package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.VectorEmblemSpec
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.TrustedAppChecker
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
import com.example.ui.components.AppIconPresetGrid
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WhitePure

enum class StudioSheetSection(val title: String) {
    PLANS_COINS("Plans & Coins"),
    APPEARANCE("Themes & Logo"),
    ECOSYSTEMS("Trusted Apps"),
    HISTORY("History")
}

private enum class UpgradeTierTab(val label: String) {
    FREE("Free"),
    LITE("Lite"),
    PRO("Premium")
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
    onRedeemPremiumLite: () -> Unit = {},
    onRedeemPremium: () -> Unit,
    onSelectThemeMode: (ThemeModeSetting) -> Unit,
    onSelectCustomPreset: (CustomThemePreset) -> Unit,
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
    onLoadAiThread: (CachedAiThreadEntity) -> Unit,
    onStartSevenDayTrial: () -> Unit = {},
    onOpenGiftDialog: () -> Unit = {},
    onRequireGoogleSignIn: () -> Unit,
    isGuestMode: Boolean,
    onDismiss: () -> Unit
) {
    if (initialSection == StudioSheetSection.PLANS_COINS) {
        MinimalistUpgradePlanDialog(
            currentUserEmail = currentUserEmail,
            walletState = walletState,
            preferences = preferences,
            isGuestMode = isGuestMode,
            onRedeemPremiumLite = onRedeemPremiumLite,
            onRedeemPremium = onRedeemPremium,
            onStartSevenDayTrial = onStartSevenDayTrial,
            onOpenGiftDialog = onOpenGiftDialog,
            onRequireGoogleSignIn = onRequireGoogleSignIn,
            onDismiss = onDismiss
        )
        return
    }

    val palette = EclipseTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetSurface,
        contentColor = palette.inkPrimary
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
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
                    EclipseBadgeOrb(size = 34.dp, customBadgeBase64 = preferences.customBadgeBase64)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = activeSection.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        val isOwnerPassHeader = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail)
                        Text(
                            text = when {
                                isOwnerPassHeader -> "Owner Pass • $currentUserEmail"
                                walletState.isFullPremium -> "EclipseHome Premium"
                                walletState.isPremiumLite -> "EclipseHome Premium-Lite"
                                else -> "EclipseHome Free"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = palette.inkSecondary
                    )
                }
            }

            when (activeSection) {
                StudioSheetSection.PLANS_COINS -> Unit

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
                    logoErrorMessage = logoErrorMessage,
                    onDismissLogoError = onDismissLogoError,
                    onApplyVectorEmblem = onApplyVectorEmblem,
                    isGeneratingAiSvg = isGeneratingAiSvg,
                    aiSvgProgressText = aiSvgProgressText,
                    generatedAiSvgLogo = generatedAiSvgLogo,
                    onGenerateAiSvgLogo = onGenerateAiSvgLogo,
                    onApplyGeneratedAiSvgLogo = onApplyGeneratedAiSvgLogo,
                    onSwitchToPlans = { activeSection = StudioSheetSection.PLANS_COINS }
                )

                StudioSheetSection.ECOSYSTEMS -> TrustedEcosystemsSection(
                    isPremium = walletState.isFullPremium,
                    linkedEcosystems = linkedEcosystems,
                    onToggleEcosystem = onToggleEcosystem,
                    onSwitchToPlans = { activeSection = StudioSheetSection.PLANS_COINS }
                )

                StudioSheetSection.HISTORY -> HistorySection(
                    hasHistoryAccess = walletState.hasPremiumLiteOrFull,
                    isGuestMode = isGuestMode,
                    isFullPremium = walletState.isFullPremium,
                    maxHistoryLimit = walletState.maxSavedHistory,
                    aiThreads = aiThreads,
                    activityLogs = activityLogs,
                    onLoadAiThread = {
                        onLoadAiThread(it)
                        onDismiss()
                    },
                    onSwitchToPlans = { activeSection = StudioSheetSection.PLANS_COINS }
                )
            }

            Spacer(modifier = Modifier.height(76.dp))
        }
        FloatingActionButton(
            onClick = {
                if (isGuestMode) onRequireGoogleSignIn() else onOpenGiftDialog()
            },
            containerColor = if (isGuestMode) palette.cardColor else palette.primary,
            contentColor = if (isGuestMode) palette.inkSecondary else (if (palette.isDark) ObsidianVoid else WhitePure),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 18.dp)
                .testTag("studio_sheet_gift_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.CardGiftcard,
                contentDescription = if (isGuestMode) "Sign in to gift a plan" else "Gift a Plan"
            )
        }
        }
    }
}

@Composable
private fun MinimalistUpgradePlanDialog(
    currentUserEmail: String,
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    isGuestMode: Boolean,
    onRedeemPremiumLite: () -> Unit,
    onRedeemPremium: () -> Unit,
    onStartSevenDayTrial: () -> Unit,
    onOpenGiftDialog: () -> Unit,
    onRequireGoogleSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val isOwnerPass = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail)
    val effectiveFullPremium = walletState.isFullPremium || isOwnerPass
    val effectiveLiteOrFull = walletState.hasPremiumLiteOrFull || isOwnerPass
    val initialTier = remember(effectiveFullPremium, walletState.isPremiumLite) {
        when {
            effectiveFullPremium || walletState.isPremiumLite -> UpgradeTierTab.PRO
            else -> UpgradeTierTab.LITE
        }
    }
    var selectedTier by remember(initialTier) { mutableStateOf(initialTier) }

    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    val activeSegmentTextColor = if (palette.isDark) ObsidianVoid else WhitePure

    val upgradeFullCoinCost = if (walletState.isPremiumLite) {
        EclipsePlanLimits.PREMIUM_COIN_COST - EclipsePlanLimits.PREMIUM_LITE_COIN_COST
    } else {
        EclipsePlanLimits.PREMIUM_COIN_COST
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.68f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Surface(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .widthIn(max = 408.dp)
                    .fillMaxWidth()
                    .testTag("upgrade_plan_dialog"),
                shape = RoundedCornerShape(28.dp),
                color = palette.sheetSurface,
                shadowElevation = 24.dp,
                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.30f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact Gemini-style header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            EclipseBadgeOrb(
                                size = 34.dp,
                                customBadgeBase64 = preferences.customBadgeBase64
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "EclipseHome Plans",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = when {
                                        isOwnerPass -> "Owner Pass · Lifetime Premium"
                                        walletState.hasActiveFreeGiftingPass -> "${walletState.coins} Coins · Free Gifting Active"
                                        else -> "${walletState.coins} Coins · ${walletState.streakDays}d Streak"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOwnerPass || walletState.hasActiveFreeGiftingPass) EmeraldSafe else palette.glow
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("upgrade_dialog_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Upgrade Plans",
                                tint = palette.inkSecondary
                            )
                        }
                    }

                    // 3-Tier Segmented Pill Switcher
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            UpgradeTierTab.entries.forEach { tier ->
                                val selected = selectedTier == tier
                                Surface(
                                    onClick = { selectedTier = tier },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) palette.primary else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 40.dp)
                                        .testTag("upgrade_tier_tab_${tier.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = tier.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) activeSegmentTextColor else palette.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Single selected tier body
                    AnimatedContent(
                        targetState = selectedTier,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                        },
                        label = "upgrade_tier_content"
                    ) { tier ->
                        val perks = remember(tier) {
                            when (tier) {
                                UpgradeTierTab.FREE -> listOf(
                                    "AI 1 Carbon unlimited · AI 2–4 (1k tokens/hr)",
                                    "Up to 15 Devices, Sensors, Routines & Rules",
                                    "Up to 5 Household Admins & Emergency SOS",
                                    "Obsidian & Gold Dark or Light Mode"
                                )
                                UpgradeTierTab.LITE -> listOf(
                                    "AI 3.5 Light (1M) · AI 1–4 (25k tokens/hr)",
                                    "25% off all plan gifts (Lite, Premium & Free Gifting)",
                                    "Up to 25 Devices, Sensors, Admins & Rules",
                                    "3D Virtual House Map & Locate Lost Device",
                                    "App Icon Presets, 25 Saved Threads & Starter Themes"
                                )
                                UpgradeTierTab.PRO -> listOf(
                                    "Eclipse AI 5 Uranium + unlimited tokens on all models",
                                    "75% off all plan gifts (Lite, Premium & Free Gifting)",
                                    "Uranium Studio: Images, Music, Research & AI Live",
                                    "Unlimited Devices, Admins, Rules & Cloud History",
                                    "Custom Theme Builder, App Icons & Smart App Links"
                                )
                            }
                        }

                        val tierTitle = when (tier) {
                            UpgradeTierTab.FREE -> "EclipseHome Free"
                            UpgradeTierTab.LITE -> "EclipseHome Premium-Lite"
                            UpgradeTierTab.PRO -> "EclipseHome Premium"
                        }

                        val statusBadgeText = when (tier) {
                            UpgradeTierTab.FREE -> if (!effectiveLiteOrFull) "Current" else "Included"
                            UpgradeTierTab.LITE -> if (effectiveLiteOrFull) "Active" else "250c · 183d"
                            UpgradeTierTab.PRO -> when {
                                isOwnerPass -> "OWNER PASS"
                                effectiveFullPremium -> "Active"
                                else -> "${upgradeFullCoinCost}c"
                            }
                        }
                        val statusBadgeColor = when (tier) {
                            UpgradeTierTab.FREE -> if (!effectiveLiteOrFull) EmeraldSafe else palette.inkSecondary
                            UpgradeTierTab.LITE -> if (effectiveLiteOrFull) EmeraldSafe else palette.primary
                            UpgradeTierTab.PRO -> if (effectiveFullPremium) EmeraldSafe else palette.glow
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tierTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                StatusPill(
                                    text = statusBadgeText,
                                    accentColor = statusBadgeColor
                                )
                            }

                            HorizontalDivider(color = palette.hairline)

                            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                perks.forEach { line ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (tier == UpgradeTierTab.FREE) palette.inkSecondary else palette.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            when (tier) {
                                UpgradeTierTab.FREE -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (!effectiveLiteOrFull) "Continue with Free" else "Close",
                                            color = palette.inkPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                UpgradeTierTab.LITE -> {
                                    if (effectiveLiteOrFull) {
                                        if (!effectiveFullPremium) {
                                            OutlinedButton(
                                                onClick = { selectedTier = UpgradeTierTab.PRO },
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    text = "Compare Full Premium (${upgradeFullCoinCost}c)",
                                                    color = palette.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        } else {
                                            StatusPill(
                                                text = if (isOwnerPass) "INCLUDED IN OWNER PASS" else "INCLUDED IN FULL PREMIUM",
                                                accentColor = EmeraldSafe
                                            )
                                        }
                                    } else {
                                        val canRedeemLite = walletState.coins >= EclipsePlanLimits.PREMIUM_LITE_COIN_COST
                                        val liteProgress = (walletState.coins.toFloat() / EclipsePlanLimits.PREMIUM_LITE_COIN_COST).coerceIn(0f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${walletState.coins} / ${EclipsePlanLimits.PREMIUM_LITE_COIN_COST} Coins",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary
                                                )
                                                Text(
                                                    text = "Streak ${walletState.streakDays}/${EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS}d",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { liteProgress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape),
                                                color = palette.primary,
                                                trackColor = palette.hairline
                                            )
                                        }
                                        Button(
                                            onClick = onRedeemPremiumLite,
                                            enabled = canRedeemLite,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.primary,
                                                contentColor = ctaTextColor
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("redeem_premium_lite_button")
                                        ) {
                                            Icon(Icons.Rounded.Stars, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (canRedeemLite) {
                                                    "Unlock Premium-Lite · 250 Coins"
                                                } else {
                                                    "Need ${EclipsePlanLimits.PREMIUM_LITE_COIN_COST - walletState.coins} More Coins"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                UpgradeTierTab.PRO -> {
                                    if (effectiveFullPremium) {
                                        OutlinedButton(
                                            onClick = onDismiss,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = if (isOwnerPass) "Owner Pass Active · All Unlocked" else "Full Premium Active",
                                                color = EmeraldSafe,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    } else {
                                        val canRedeemFull = walletState.coins >= upgradeFullCoinCost
                                        val fullProgress = (walletState.coins.toFloat() / upgradeFullCoinCost).coerceIn(0f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${walletState.coins} / $upgradeFullCoinCost Coins",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary
                                                )
                                                if (walletState.isPremiumLite) {
                                                    Text(
                                                        text = "Lite discount applied",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = EmeraldSafe
                                                    )
                                                }
                                            }
                                            LinearProgressIndicator(
                                                progress = { fullProgress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape),
                                                color = palette.primary,
                                                trackColor = palette.hairline
                                            )
                                        }
                                        Button(
                                            onClick = onRedeemPremium,
                                            enabled = canRedeemFull,
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.primary,
                                                contentColor = ctaTextColor
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("redeem_premium_button")
                                        ) {
                                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = when {
                                                    canRedeemFull && walletState.isPremiumLite ->
                                                        "Upgrade to Premium · $upgradeFullCoinCost Coins"
                                                    canRedeemFull ->
                                                        "Unlock Premium · ${EclipsePlanLimits.PREMIUM_COIN_COST} Coins"
                                                    else ->
                                                        "Need ${upgradeFullCoinCost - walletState.coins} More Coins"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (!isGuestMode && walletState.canStartSevenDayTrial && walletState.trialPromptDismissed) {
                                OutlinedButton(
                                    onClick = {
                                        onStartSevenDayTrial()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, palette.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("upgrade_try_seven_day_trial_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Try 7 days trial",
                                        color = palette.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (isGuestMode && !walletState.isFullPremium) {
                                TextButton(
                                    onClick = onRequireGoogleSignIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                ) {
                                    Text(
                                        text = "Sign in with Google (+5 Coins & Cloud Sync)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.glow
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    if (isGuestMode) onRequireGoogleSignIn() else onOpenGiftDialog()
                },
                containerColor = if (isGuestMode) palette.cardColor else palette.primary,
                contentColor = if (isGuestMode) palette.inkSecondary else ctaTextColor,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 20.dp)
                    .testTag("studio_gift_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = if (isGuestMode) "Sign in to gift a plan" else "Gift a Plan"
                )
            }
        }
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
    logoErrorMessage: String? = null,
    onDismissLogoError: () -> Unit = {},
    onApplyVectorEmblem: (VectorEmblemSpec) -> Unit = {},
    isGeneratingAiSvg: Boolean = false,
    aiSvgProgressText: String? = null,
    generatedAiSvgLogo: com.example.ui.viewmodel.GeneratedAiSvgLogoState? = null,
    onGenerateAiSvgLogo: (String) -> Unit = {},
    onApplyGeneratedAiSvgLogo: () -> Unit = {},
    onSwitchToPlans: () -> Unit
) {
    val palette = EclipseTheme.palette
    val currentTheme = ThemeModeSetting.fromRaw(preferences.themeMode)
    val currentPreset = CustomThemePreset.fromRaw(preferences.customThemePreset)
    val currentAnim = AnimationStyleSetting.fromRaw(preferences.animationStyle)
    val currentLogoPreset = LauncherLogoPreset.fromId(preferences.launcherLogoPreset)

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportCustomLogoUri(uri)
    }

    val hasLiteOrFull = walletState.hasPremiumLiteOrFull
    val isFull = walletState.isFullPremium

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text("THEME MODE", style = MaterialTheme.typography.labelSmall, color = palette.glow)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeModeSetting.entries.forEach { mode ->
                val locked = mode == ThemeModeSetting.CUSTOM && !hasLiteOrFull
                FilterChip(
                    selected = currentTheme == mode,
                    onClick = {
                        if (locked) onSwitchToPlans() else onSelectThemeMode(mode)
                    },
                    label = {
                        Text(
                            if (locked) "Custom (Lite+)" else mode.name.lowercase().replaceFirstChar { it.uppercase() }
                        )
                    },
                    leadingIcon = if (locked) {
                        { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                )
            }
        }

        if (hasLiteOrFull) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isFull) "PREMIUM CUSTOM THEMES" else "STARTER CUSTOM THEMES (LITE+)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.glow
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CustomThemePreset.entries.filter { it != CustomThemePreset.CUSTOM_BUILDER }) { preset ->
                    val presetLocked = !isFull && !preset.availableInLite
                    FilterChip(
                        selected = currentTheme == ThemeModeSetting.CUSTOM && currentPreset == preset,
                        onClick = { if (presetLocked) onSwitchToPlans() else onSelectCustomPreset(preset) },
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

            if (isFull) {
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
    }

    GlassCard(highlighted = hasLiteOrFull, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.glow)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isFull) "CUSTOM APP LOGO (FULL PREMIUM)" else "CUSTOM APP BADGE & LOGO",
                style = MaterialTheme.typography.labelSmall,
                color = palette.glow
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        AppIconPresetGrid(
            currentPreset = currentLogoPreset,
            canUsePresets = hasLiteOrFull,
            onSelectPreset = onSelectLauncherPreset,
            onRequireUpgrade = onSwitchToPlans
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (!hasLiteOrFull) {
            Text(
                text = "Unlock Premium-Lite (250 coins) for App Icon presets & custom badge import, or Full Premium (500 coins) for Uranium AI logo generation.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onSwitchToPlans) {
                Text("View Upgrade Options", color = palette.glow)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        logoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import Badge Image", color = palette.glow)
                }
                if (preferences.customBadgeBase64.isNotBlank()) {
                    TextButton(onClick = onClearCustomLogo) {
                        Text("Reset Badge", color = palette.inkSecondary)
                    }
                }
            }

            if (isFull) {
                Spacer(modifier = Modifier.height(10.dp))
                DualLogoCreatorCard(
                    isPremium = isFull,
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

    GlassCard(highlighted = true, accentColor = Color(0xFF16A34A), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFF16A34A))
            Spacer(modifier = Modifier.width(8.dp))
            Text("TRUSTED 3-APP ALLOWLIST ONLY", style = MaterialTheme.typography.labelSmall, color = Color(0xFF16A34A))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "For maximum home security, EclipseHome permits linking ONLY SmartThings, Google Home, and SmartLife when installed on your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
    }

    TrustedEcosystem.entries.forEach { eco ->
        val doc = linkedEcosystems.firstOrNull { it.provider == eco.providerId }
        val installed = remember(eco.packageName, installCheckTick) {
            TrustedAppChecker.isInstalled(context, eco)
        }
        val isLinked = installed && (doc?.linked == true)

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
                            tint = if (isLinked) Color(0xFF16A34A) else if (installed) palette.glow else CrimsonSos,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(eco.displayName, style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    }
                    Text(eco.capabilitiesSummary, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(
                        text = if (installed) "Installed on this device" else "Not installed on this device • Linking blocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (installed) Color(0xFF16A34A) else CrimsonSos
                    )
                }
                if (!isPremium) {
                    OutlinedButton(onClick = onSwitchToPlans) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pro")
                    }
                } else if (!installed) {
                    OutlinedButton(onClick = { TrustedAppChecker.openPlayStoreInstall(context, eco) }) {
                        Text("Install")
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
            if (isLinked && installed) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = { TrustedAppChecker.openInstalledApp(context, eco) }) {
                    Text("Open ${eco.displayName}", color = palette.glow)
                }
            }
        }
    }
}

@Composable
private fun HistorySection(
    hasHistoryAccess: Boolean,
    isGuestMode: Boolean,
    isFullPremium: Boolean,
    maxHistoryLimit: Int,
    aiThreads: List<CachedAiThreadEntity>,
    activityLogs: List<CachedActivityLogEntity>,
    onLoadAiThread: (CachedAiThreadEntity) -> Unit,
    onSwitchToPlans: () -> Unit
) {
    val palette = EclipseTheme.palette
    val canShowThreads = hasHistoryAccess || isGuestMode
    if (!canShowThreads) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.glow)
            Spacer(modifier = Modifier.height(6.dp))
            Text("History Saving is a Premium-Lite & Pro Feature", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            Text(
                text = "Unlock Premium-Lite (250 coins / 183d streak) for up to 25 saved AI threads & logs, or Full Premium (500 coins) for unlimited history.",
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

    val capLabel = when {
        isFullPremium -> "Unlimited"
        hasHistoryAccess -> "Max $maxHistoryLimit"
        else -> "Local Guest • Max ${EclipsePlanLimits.LITE_MAX_SAVED_HISTORY}"
    }
    Text("SAVED AI THREADS (${aiThreads.size} • $capLabel)", style = MaterialTheme.typography.labelSmall, color = palette.glow)
    if (aiThreads.isEmpty()) {
        Text("No saved AI threads yet.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
    } else {
        aiThreads.take(25).forEach { thread ->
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
    if (!hasHistoryAccess && isGuestMode) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.glow)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Activity Logs & Cloud History Sync", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
            Text(
                text = "Your Guest AI chats are saved locally on this device. Sign in and unlock Premium-Lite or Full Premium for Activity Logs & Google Cloud history sync.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onSwitchToPlans,
                colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
            ) {
                Text("View Plans")
            }
        }
    } else {
        Text("ACTIVITY LOGS (${activityLogs.size} • $capLabel)", style = MaterialTheme.typography.labelSmall, color = palette.accent)
        if (activityLogs.isEmpty()) {
            Text("No activity logs recorded yet.", style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        } else {
            activityLogs.take(25).forEach { log ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Text("${log.category} • ${log.title}", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                    if (log.details.isNotBlank()) {
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    }
                }
            }
        }
    }
}
