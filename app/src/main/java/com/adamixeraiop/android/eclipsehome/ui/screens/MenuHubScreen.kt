package com.adamixeraiop.android.eclipsehome.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.VectorEmblemSpec
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.AnimationStyleSetting
import com.adamixeraiop.android.eclipsehome.data.model.CloudSyncUiState
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun MenuHubScreen(
    currentUserEmail: String,
    isGuestMode: Boolean,
    walletState: WalletUiState,
    preferences: UserPreferencesDoc,
    cloudSyncState: CloudSyncUiState,
    isGeneratingLogo: Boolean,
    admins: List<AdminContact>,
    outgoingInvitations: List<AdminInvitation>,
    alerts: List<EmergencyAlert>,
    readOnlyOffline: Boolean,
    isCheckingInviteAccount: Boolean,
    adminInviteEmailError: String?,
    adminInviteSuccessTick: Int,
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
    generatedAiSvgLogo: com.adamixeraiop.android.eclipsehome.ui.viewmodel.GeneratedAiSvgLogoState? = null,
    onGenerateAiSvgLogo: (String) -> Unit = {},
    onApplyGeneratedAiSvgLogo: () -> Unit = {},
    onToggleAiSkill: (AiSkill, Boolean) -> Unit,
    onEnableAllAiSkills: () -> Unit,
    onOpenStudioSection: (StudioSheetSection) -> Unit,
    onOpenUpgradePlanForTier: (EclipseSubscriptionTier?) -> Unit = { onOpenStudioSection(StudioSheetSection.PLANS_COINS) },
    onOpenGiftDialog: () -> Unit = {},
    versionInfo: com.adamixeraiop.android.eclipsehome.core.AppVersionInfo = com.adamixeraiop.android.eclipsehome.core.AppVersionInfo(),
    isPublishingVersion: Boolean = false,
    onCheckVersionNow: () -> Unit = {},
    onOpenPublishReleaseDialog: () -> Unit = {},
    onOpenUpdateUrl: (String) -> Unit = {},
    onReplayTutorial: () -> Unit = {},
    onShowWhatsNew: () -> Unit = {},
    confirmHighRiskAiActions: Boolean = true,
    onToggleConfirmHighRiskAiActions: (Boolean) -> Unit = {},
    onOpenEnergyDashboard: () -> Unit = {},
    onClearInviteError: () -> Unit,
    onAddAdmin: (String, String, String, String) -> Unit,
    onRemoveAdmin: (AdminContact) -> Unit,
    onOpenSosSheet: () -> Unit,
    onAcknowledgeAlert: (EmergencyAlert) -> Unit,
    onOpenVirtualHouseMap: () -> Unit,
    onOpenLostDeviceFinder: () -> Unit = {},
    onRequireGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var subTab by remember { mutableIntStateOf(0) } // 0 = Customization & Apps, 1 = Admins & SOS

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("menu_hub_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onOpenVirtualHouseMap,
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniIsometricHouseIcon(tint = palette.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("3D Map", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                        }
                    }
                    Surface(
                        onClick = onOpenLostDeviceFinder,
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("menu_locate_device_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = "Locate Lost Device", tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Find", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                        }
                    }
                    Surface(
                        onClick = { onOpenUpgradePlanForTier(null) },
                        shape = RoundedCornerShape(999.dp),
                        color = palette.lavenderWash
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = palette.glow, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            val isOwnerPass = walletState.isLifetimeOwner ||
                                com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.isOwnerEmail(currentUserEmail)
                            Text(
                                text = when {
                                    isOwnerPass -> "OWNER"
                                    walletState.isFullPremium -> "PRO"
                                    walletState.isPremiumLite -> "LITE"
                                    else -> "${walletState.coins}c"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.glow
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenSosSheet,
                        shape = RoundedCornerShape(999.dp),
                        color = CrimsonSos.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Sos, contentDescription = "SOS", tint = CrimsonSos, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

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
                    listOf(
                        Triple(0, "Settings & Studio", Icons.Rounded.Settings),
                        Triple(1, "Admins & SOS", Icons.Rounded.AdminPanelSettings)
                    ).forEach { (idx, title, icon) ->
                        val active = subTab == idx
                        Surface(
                            onClick = { subTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_subtab_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (active) WhitePure else palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) WhitePure else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (subTab == 0) {
            SettingsScreen(
                currentUserEmail = currentUserEmail,
                isGuestMode = isGuestMode,
                walletState = walletState,
                preferences = preferences,
                cloudSyncState = cloudSyncState,
                isGeneratingLogo = isGeneratingLogo,
                onSyncCloudNow = onSyncCloudNow,
                onSelectThemeMode = onSelectThemeMode,
                onSelectCustomPreset = onSelectCustomPreset,
                onUpdateCustomColors = onUpdateCustomColors,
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
                onToggleAiSkill = onToggleAiSkill,
                onEnableAllAiSkills = onEnableAllAiSkills,
                onOpenStudioSection = onOpenStudioSection,
                onOpenUpgradePlanForTier = onOpenUpgradePlanForTier,
                onOpenGiftDialog = onOpenGiftDialog,
                versionInfo = versionInfo,
                isPublishingVersion = isPublishingVersion,
                onCheckVersionNow = onCheckVersionNow,
                onOpenPublishReleaseDialog = onOpenPublishReleaseDialog,
                onOpenUpdateUrl = onOpenUpdateUrl,
                onReplayTutorial = onReplayTutorial,
                onShowWhatsNew = onShowWhatsNew,
                confirmHighRiskAiActions = confirmHighRiskAiActions,
                onToggleConfirmHighRiskAiActions = onToggleConfirmHighRiskAiActions,
                onOpenEnergyDashboard = onOpenEnergyDashboard,
                onRequireGoogleSignIn = onRequireGoogleSignIn,
                extraBottomPadding = extraBottomPadding,
                modifier = Modifier.weight(1f)
            )
        } else {
            AdminsSosScreen(
                currentUserEmail = currentUserEmail,
                admins = admins,
                outgoingInvitations = outgoingInvitations,
                alerts = alerts,
                readOnlyOffline = readOnlyOffline,
                isDeviceOnlyMode = isGuestMode,
                isCheckingInviteAccount = isCheckingInviteAccount,
                adminInviteEmailError = adminInviteEmailError,
                adminInviteSuccessTick = adminInviteSuccessTick,
                onClearInviteError = onClearInviteError,
                onAddAdmin = onAddAdmin,
                onRemoveAdmin = onRemoveAdmin,
                onOpenSosSheet = onOpenSosSheet,
                onAcknowledgeAlert = onAcknowledgeAlert,
                onRequireGoogleSignIn = onRequireGoogleSignIn,
                isPremium = walletState.isFullPremium,
                isPremiumLiteOrFull = walletState.hasPremiumLiteOrFull,
                onOpenLostDeviceFinder = onOpenLostDeviceFinder,
                onOpenStudio = { onOpenUpgradePlanForTier(null) },
                onSignOut = onSignOut,
                extraBottomPadding = extraBottomPadding,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
