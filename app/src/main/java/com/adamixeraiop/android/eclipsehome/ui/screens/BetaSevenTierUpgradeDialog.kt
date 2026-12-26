package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseBadgeOrb
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldAccent
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassCard
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassRim
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldTextCream
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
internal fun BetaSevenTierUpgradeDialog(
    currentUserEmail: String,
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    isGuestMode: Boolean,
    initialTargetTier: EclipseSubscriptionTier? = null,
    onRedeemSubscriptionTier: (EclipseSubscriptionTier) -> Unit,
    onStartSevenDayTrial: () -> Unit,
    onOpenGiftDialog: () -> Unit,
    onRequireGoogleSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val isOwnerPass = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail)
    val currentTier = if (isOwnerPass) EclipseSubscriptionTier.ULTRA else walletState.subscriptionTier
    val defaultSelection = remember(initialTargetTier, currentTier) {
        when {
            initialTargetTier != null -> initialTargetTier
            currentTier == EclipseSubscriptionTier.ULTRA -> EclipseSubscriptionTier.ULTRA
            else -> EclipseSubscriptionTier.entries.firstOrNull { it.rank == currentTier.rank + 1 }
                ?: EclipseSubscriptionTier.LITE
        }
    }
    var selectedTier by remember(defaultSelection) { mutableStateOf(defaultSelection) }
    val tabListState = rememberLazyListState()
    LaunchedEffect(selectedTier) {
        val idx = EclipseSubscriptionTier.entries.indexOf(selectedTier).coerceAtLeast(0)
        tabListState.animateScrollToItem(idx)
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
                    .background(ObsidianVoid.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Surface(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .testTag("upgrade_plan_dialog"),
                shape = RoundedCornerShape(28.dp),
                color = if (palette.isDark) SettingsGoldGlassCard else palette.sheetSurface,
                shadowElevation = 24.dp,
                border = BorderStroke(1.dp, if (palette.isDark) SettingsGoldGlassRim else palette.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                    color = if (palette.isDark) SettingsGoldTextCream else palette.inkPrimary
                                )
                                Text(
                                    text = when {
                                        isOwnerPass -> "Owner Pass · EclipseHome Ultra"
                                        else -> "${walletState.coins} Coins · ${currentTier.label}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOwnerPass) EmeraldSafe else SettingsGoldAccent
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

                    LazyRow(
                        state = tabListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_tier_tab_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(EclipseSubscriptionTier.entries) { _, tier ->
                            val selected = selectedTier == tier
                            Surface(
                                onClick = { selectedTier = tier },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) SettingsGoldAccent else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SettingsGoldAccent else palette.hairline
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("upgrade_tier_tab_${tier.id.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = tier.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) ObsidianVoid else palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedTier,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                        },
                        label = "beta_seven_tier_content"
                    ) { tier ->
                        val isCurrent = tier == currentTier
                        val isIncluded = tier.rank < currentTier.rank
                        val upgradeCost = EclipseSubscriptionTier.upgradeCostCoins(currentTier, tier)
                        val perks = remember(tier) { betaPerksForTier(tier) }
                        val badgeText = when {
                            isOwnerPass && tier == EclipseSubscriptionTier.ULTRA -> "OWNER PASS"
                            isCurrent -> "Current"
                            isIncluded -> "Included"
                            tier == EclipseSubscriptionTier.FREE -> "Free"
                            else -> "${tier.coinCost}c"
                        }
                        val badgeColor = when {
                            isCurrent || isIncluded -> EmeraldSafe
                            else -> SettingsGoldAccent
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (palette.isDark) SettingsGoldTextCream else palette.inkPrimary
                                )
                                StatusPill(text = badgeText, accentColor = badgeColor)
                            }

                            HorizontalDivider(color = palette.hairline)

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                perks.forEach { line ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (tier == EclipseSubscriptionTier.FREE) palette.inkSecondary else SettingsGoldAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (palette.isDark) SettingsGoldTextCream else palette.inkPrimary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            when {
                                isCurrent || isIncluded || tier == EclipseSubscriptionTier.FREE -> {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                isCurrent -> "${tier.label} Active"
                                                isIncluded -> "Included in ${currentTier.shortLabel}"
                                                else -> "Continue with Free"
                                            },
                                            color = if (isCurrent || isIncluded) EmeraldSafe else palette.inkPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                else -> {
                                    val canAfford = walletState.coins >= upgradeCost
                                    val progress = if (upgradeCost > 0) {
                                        (walletState.coins.toFloat() / upgradeCost.toFloat()).coerceIn(0f, 1f)
                                    } else 1f
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${walletState.coins} / $upgradeCost Coins",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkSecondary
                                            )
                                            if (currentTier.rank > 0 && upgradeCost < tier.coinCost) {
                                                Text(
                                                    text = "Upgrade credit applied",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldSafe
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(CircleShape),
                                            color = SettingsGoldAccent,
                                            trackColor = palette.hairline
                                        )
                                    }
                                    Button(
                                        onClick = { onRedeemSubscriptionTier(tier) },
                                        enabled = canAfford,
                                        shape = RoundedCornerShape(999.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SettingsGoldAccent,
                                            contentColor = ObsidianVoid
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("redeem_tier_${tier.id.lowercase()}_button")
                                    ) {
                                        Icon(
                                            imageVector = if (tier == EclipseSubscriptionTier.ULTRA) {
                                                Icons.Rounded.Diamond
                                            } else {
                                                Icons.Rounded.Stars
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (canAfford) {
                                                "Unlock ${tier.shortLabel} · ${upgradeCost}c"
                                            } else {
                                                "Need ${upgradeCost - walletState.coins} More Coins"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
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
                                    border = BorderStroke(1.dp, SettingsGoldAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("upgrade_try_seven_day_trial_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = SettingsGoldAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Try 7 days trial",
                                        color = SettingsGoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (isGuestMode && !walletState.isFullPremium) {
                                TextButton(
                                    onClick = onRequireGoogleSignIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "Sign in with Google (+5 Coins & Cloud Sync)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SettingsGoldAccent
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
                containerColor = if (isGuestMode) palette.cardColor else SettingsGoldAccent,
                contentColor = if (isGuestMode) palette.inkPrimary else ObsidianVoid,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .testTag("upgrade_dialog_gift_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = if (isGuestMode) "Sign in to gift a plan" else "Gift a Plan"
                )
            }
        }
    }
}

private fun betaPerksForTier(tier: EclipseSubscriptionTier): List<String> = when (tier) {
    EclipseSubscriptionTier.FREE -> listOf(
        "Carbon unlimited · Helium 50K · Hydrogen 35K",
        "Light 3.5, Wave 3.7 & Portal 3.9: 10K each",
        "Up to 5 Routines • 15 Devices, Sensors & Rules",
        "24h token reset • 5 Household Admins",
        "1 coin per 1h 30m active time (no 7-day bonus)"
    )
    EclipseSubscriptionTier.LITE -> listOf(
        "All Premium-Lite advantages (3D Map, App Icons, Themes)",
        "2× tokens: Helium 100K · Hydrogen 70K · L/W/P 20K",
        "Up to 15 Routines • 25 Devices, Sensors, Admins & Rules",
        "8h token reset • 25% off all plan gifts",
        "183-day streak also unlocks Lite perks"
    )
    EclipseSubscriptionTier.ESSENTIAL -> listOf(
        "Everything in Lite + Eclipse AI 4.9 Energy",
        "3× everything limits (45 Devices, Routines, Admins & Rules)",
        "3× tokens: Helium 150K · Hydrogen 105K · L/W/P 30K",
        "4h token reset window",
        "30% reduction on gifting plans"
    )
    EclipseSubscriptionTier.PLUS -> listOf(
        "Everything in Essential + Eclipse AI 4 Radium (22.5K)",
        "4.5× everything limits (68 Devices, Routines, Admins & Rules)",
        "4.5× tokens: Helium 225K · Hydrogen 157.5K · L/W/P 45K",
        "2h 30m token reset window",
        "35% reduction on gifting plans"
    )
    EclipseSubscriptionTier.PRO -> listOf(
        "Everything in Plus + Eclipse AI 4.7 OmniMatter (5K)",
        "5× everything limits (75 Devices, Routines, Admins & Rules)",
        "5× tokens: Helium 250K · Hydrogen 175K · L/W/P 50K · Radium 25K",
        "2h token reset window",
        "50% reduction on gifting plans"
    )
    EclipseSubscriptionTier.MAX -> listOf(
        "Everything in Pro + Eclipse AI 4.5 H.P.S (Ghost Mode)",
        "5.5× everything limits (83 Devices, Routines, Admins & Rules)",
        "5.5× tokens across capped models (OmniMatter 5.5K)",
        "2h token reset window",
        "50% reduction on gifting plans"
    )
    EclipseSubscriptionTier.ULTRA -> listOf(
        "Full Premium + Eclipse AI 5 Uranium",
        "Unlimited tokens on every AI model (instant access)",
        "Unlimited Devices, Sensors, Routines, Rules & History",
        "Uranium Studio: Images, Music, Video, Research & Live",
        "75% reduction on gifting plans"
    )
}
