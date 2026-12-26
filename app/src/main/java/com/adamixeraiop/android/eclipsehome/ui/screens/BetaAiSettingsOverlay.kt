package com.adamixeraiop.android.eclipsehome.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.AiModelUsageSummary
import com.adamixeraiop.android.eclipsehome.core.BetaAiUsageCalculator
import com.adamixeraiop.android.eclipsehome.core.BetaFeaturesSnapshot
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldAccent
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldAmbientGlow
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldBackdropBottom
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldBackdropMid
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldBackdropTop
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldDivider
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassCard
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassCaustic
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassRim
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldGlassRimSoft
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldTextCream
import com.adamixeraiop.android.eclipsehome.ui.theme.SettingsGoldTextMuted
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

enum class BetaAiSettingsPage {
    HUB,
    USAGE_LIMITS,
    NOTIFICATIONS,
    MEDIA
}

@Composable
fun BetaAiSettingsOverlay(
    walletState: WalletUiState,
    currentThemeMode: ThemeModeSetting,
    betaState: BetaFeaturesSnapshot,
    onSetNotifScheduledActions: (Boolean) -> Unit,
    onSetNotifAiResponses: (Boolean) -> Unit,
    onSetNotifProductUpdates: (Boolean) -> Unit,
    onSetNotifSuggestions: (Boolean) -> Unit,
    onSelectSystemTheme: () -> Unit,
    onSelectLightTheme: () -> Unit,
    onSelectDarkTheme: () -> Unit,
    onSetShowMediaWatermark: (Boolean) -> Unit,
    onOpenUpgradePlan: () -> Unit = {},
    onOpenUpgradePlanForTier: (EclipseSubscriptionTier?) -> Unit = { onOpenUpgradePlan() },
    onOpenReportBugDialog: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(BetaAiSettingsPage.HUB) }
    var themeMenuExpanded by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    BackHandler(enabled = true) {
        if (currentPage == BetaAiSettingsPage.HUB) {
            onClose()
        } else {
            currentPage = BetaAiSettingsPage.HUB
        }
    }

    val primaryText = SettingsGoldTextCream
    val secondaryText = SettingsGoldTextMuted
    val accentGold = SettingsGoldAccent
    val dividerColor = SettingsGoldDivider.copy(alpha = 0.72f)
    val menuBg = SettingsGoldGlassCard

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        SettingsGoldBackdropTop,
                        SettingsGoldBackdropMid,
                        SettingsGoldBackdropBottom
                    )
                )
                val upperGlow = Brush.radialGradient(
                    colors = listOf(
                        SettingsGoldAmbientGlow.copy(alpha = 0.42f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.50f, size.height * 0.14f),
                    radius = size.width * 0.85f
                )
                val lowerGlow = Brush.radialGradient(
                    colors = listOf(
                        SettingsGoldAmbientGlow.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.72f),
                    radius = size.width * 0.80f
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawRect(brush = upperGlow)
                    drawRect(brush = lowerGlow)
                }
            }
            .testTag("beta_ai_settings_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                when (currentPage) {
                    BetaAiSettingsPage.HUB -> {
                        BetaSettingsCenteredTopBar(
                            title = stringResource(R.string.beta_settings_title),
                            primaryText = primaryText,
                            accentGold = accentGold,
                            backTag = "beta_settings_back_btn",
                            onBack = onClose
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (true) {
                                val upgradeTargets = remember(walletState.subscriptionTier) {
                                    BetaAiUsageCalculator.upgradeTargetsFor(walletState)
                                }
                                upgradeTargets.forEach { targetTier ->
                                    val iconVec = betaUpgradeIconFor(targetTier)
                                    GoldLiquidGlassPillCard(
                                        cornerRadius = 24.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("beta_settings_upgrade_tier_${targetTier.id.lowercase()}"),
                                        onClick = { onOpenUpgradePlanForTier(targetTier) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 66.dp)
                                                .padding(horizontal = 18.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = iconVec,
                                                contentDescription = null,
                                                tint = accentGold,
                                                modifier = Modifier.size(26.dp)
                                            )
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Text(
                                                text = "Upgrade To ${targetTier.label}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 17.sp
                                                ),
                                                color = primaryText,
                                                maxLines = 2,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = accentGold.copy(alpha = 0.85f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                if (BetaAiUsageCalculator.showUpgradeFullPremiumCard(walletState)) {
                                    GoldLiquidGlassPillCard(
                                        cornerRadius = 24.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("beta_settings_upgrade_premium_card"),
                                        onClick = { onOpenUpgradePlanForTier(EclipseSubscriptionTier.ULTRA) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 64.dp)
                                                .padding(horizontal = 18.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.WorkspacePremium,
                                                contentDescription = null,
                                                tint = accentGold,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Text(
                                                text = stringResource(R.string.beta_settings_upgrade_premium),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = primaryText,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = accentGold.copy(alpha = 0.85f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                                if (BetaAiUsageCalculator.showUpgradePremiumLiteCard(walletState)) {
                                    GoldLiquidGlassPillCard(
                                        cornerRadius = 24.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("beta_settings_upgrade_lite_card"),
                                        onClick = { onOpenUpgradePlanForTier(EclipseSubscriptionTier.LITE) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 64.dp)
                                                .padding(horizontal = 18.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                tint = accentGold,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Text(
                                                text = stringResource(R.string.beta_settings_upgrade_lite),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = primaryText,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = accentGold.copy(alpha = 0.85f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            GoldLiquidGlassPillCard(
                                cornerRadius = 24.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("beta_settings_usage_limits_card"),
                                onClick = { currentPage = BetaAiSettingsPage.USAGE_LIMITS }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 64.dp)
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = accentGold,
                                        modifier = Modifier.size(25.dp)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.beta_settings_usage_limits),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 17.sp
                                        ),
                                        color = primaryText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = accentGold.copy(alpha = 0.85f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.beta_settings_preferences),
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                fontWeight = FontWeight.Medium,
                                color = secondaryText,
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp)
                            )

                            val activeThemeLabel = when {
                                betaState.aiThemeFollowSystem -> stringResource(R.string.beta_settings_theme_system)
                                currentThemeMode == ThemeModeSetting.LIGHT -> stringResource(R.string.beta_settings_theme_light)
                                else -> stringResource(R.string.beta_settings_theme_dark)
                            }

                            GoldLiquidGlassGroupCard(
                                cornerRadius = 26.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    BetaSettingsGroupedRow(
                                        icon = Icons.Outlined.Notifications,
                                        title = stringResource(R.string.beta_settings_notifications),
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        accentGold = accentGold,
                                        testTag = "beta_pref_notifications_row",
                                        onClick = { currentPage = BetaAiSettingsPage.NOTIFICATIONS }
                                    )
                                    HorizontalDivider(
                                        color = dividerColor,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 62.dp)
                                            .clickable { themeMenuExpanded = true }
                                            .padding(horizontal = 18.dp, vertical = 14.dp)
                                            .testTag("beta_pref_theme_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DarkMode,
                                            contentDescription = null,
                                            tint = accentGold,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text(
                                            text = stringResource(R.string.beta_settings_theme),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 16.5.sp
                                            ),
                                            color = primaryText,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = activeThemeLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = secondaryText
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.UnfoldMore,
                                                    contentDescription = null,
                                                    tint = accentGold.copy(alpha = 0.8f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            val themeMenuShape = remember { RoundedCornerShape(18.dp) }
                                            DropdownMenu(
                                                expanded = themeMenuExpanded,
                                                onDismissRequest = { themeMenuExpanded = false },
                                                offset = DpOffset(x = 0.dp, y = (-36).dp),
                                                shape = themeMenuShape,
                                                containerColor = menuBg,
                                                modifier = Modifier
                                                    .widthIn(min = 168.dp)
                                                    .border(
                                                        width = 1.dp,
                                                        color = SettingsGoldGlassRimSoft.copy(alpha = 0.7f),
                                                        shape = themeMenuShape
                                                    )
                                                    .testTag("beta_theme_dropdown")
                                            ) {
                                                BetaThemeDropdownOption(
                                                    label = stringResource(R.string.beta_settings_theme_system),
                                                    selected = betaState.aiThemeFollowSystem,
                                                    primaryText = primaryText,
                                                    accentGold = accentGold,
                                                    testTag = "beta_theme_option_system",
                                                    onClick = {
                                                        themeMenuExpanded = false
                                                        onSelectSystemTheme()
                                                    }
                                                )
                                                BetaThemeDropdownOption(
                                                    label = stringResource(R.string.beta_settings_theme_light),
                                                    selected = !betaState.aiThemeFollowSystem && currentThemeMode == ThemeModeSetting.LIGHT,
                                                    primaryText = primaryText,
                                                    accentGold = accentGold,
                                                    testTag = "beta_theme_option_light",
                                                    onClick = {
                                                        themeMenuExpanded = false
                                                        onSelectLightTheme()
                                                    }
                                                )
                                                BetaThemeDropdownOption(
                                                    label = stringResource(R.string.beta_settings_theme_dark),
                                                    selected = !betaState.aiThemeFollowSystem && currentThemeMode != ThemeModeSetting.LIGHT,
                                                    primaryText = primaryText,
                                                    accentGold = accentGold,
                                                    testTag = "beta_theme_option_dark",
                                                    onClick = {
                                                        themeMenuExpanded = false
                                                        onSelectDarkTheme()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(
                                        color = dividerColor,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    BetaSettingsGroupedRow(
                                        icon = Icons.Outlined.LibraryMusic,
                                        title = stringResource(R.string.beta_settings_media),
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        accentGold = accentGold,
                                        testTag = "beta_pref_media_row",
                                        onClick = { currentPage = BetaAiSettingsPage.MEDIA }
                                    )
                                    HorizontalDivider(
                                        color = dividerColor,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    )
                                    BetaSettingsGroupedRow(
                                        icon = Icons.Outlined.BugReport,
                                        title = stringResource(R.string.beta_settings_report_bug),
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        accentGold = accentGold,
                                        testTag = "beta_pref_report_bug_row",
                                        onClick = onOpenReportBugDialog
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    BetaAiSettingsPage.USAGE_LIMITS -> {
                        val summaries = remember(walletState, betaState.aiModelTokensUsed) {
                            BetaAiUsageCalculator.buildAllBetaModelsUsage(
                                wallet = walletState,
                                betaTokensByModel = betaState.aiModelTokensUsed
                            )
                        }
                        BetaSettingsCenteredTopBar(
                            title = stringResource(R.string.beta_settings_usage_limits),
                            primaryText = primaryText,
                            accentGold = accentGold,
                            backTag = "beta_usage_back_btn",
                            onBack = { currentPage = BetaAiSettingsPage.HUB }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GoldLiquidGlassGroupCard(
                                cornerRadius = 22.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val planTitle = walletState.subscriptionTier.label
                                        Text(
                                            text = "Active Plan: $planTitle",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = primaryText
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Live token percentage and consumption across every Eclipse AI model",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = secondaryText
                                        )
                                    }
                                }
                            }

                            summaries.forEach { summary ->
                                BetaAiModelUsageCard(
                                    summary = summary,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    accentGold = accentGold,
                                    trackColor = dividerColor,
                                    onUpgradeClick = {
                                        val needed = com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
                                            .betaMinimumSubscriptionTierFor(summary.model)
                                        onOpenUpgradePlanForTier(needed)
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    BetaAiSettingsPage.NOTIFICATIONS -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { currentPage = BetaAiSettingsPage.HUB },
                                modifier = Modifier.testTag("beta_notifications_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = accentGold
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.beta_settings_notifications),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Normal,
                            color = primaryText,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GoldLiquidGlassGroupCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column {
                                BetaSettingsSwitchRow(
                                    title = stringResource(R.string.beta_notif_scheduled_actions),
                                    checked = betaState.notifScheduledActions,
                                    primaryText = primaryText,
                                    accentGold = accentGold,
                                    testTag = "beta_notif_scheduled_switch",
                                    onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!granted) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onSetNotifScheduledActions(enabled)
                                    }
                                )
                                HorizontalDivider(
                                    color = dividerColor,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                                BetaSettingsSwitchRow(
                                    title = stringResource(R.string.beta_notif_responses),
                                    checked = betaState.notifAiResponses,
                                    primaryText = primaryText,
                                    accentGold = accentGold,
                                    testTag = "beta_notif_responses_switch",
                                    onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!granted) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onSetNotifAiResponses(enabled)
                                    }
                                )
                                HorizontalDivider(
                                    color = dividerColor,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                                BetaSettingsSwitchRow(
                                    title = stringResource(R.string.beta_notif_product_updates),
                                    checked = betaState.notifProductUpdates,
                                    primaryText = primaryText,
                                    accentGold = accentGold,
                                    testTag = "beta_notif_updates_switch",
                                    onCheckedChange = onSetNotifProductUpdates
                                )
                                HorizontalDivider(
                                    color = dividerColor,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                                BetaSettingsSwitchRow(
                                    title = stringResource(R.string.beta_notif_suggestions),
                                    checked = betaState.notifSuggestions,
                                    primaryText = primaryText,
                                    accentGold = accentGold,
                                    testTag = "beta_notif_suggestions_switch",
                                    onCheckedChange = onSetNotifSuggestions
                                )
                            }
                        }
                    }

                    BetaAiSettingsPage.MEDIA -> {
                        BetaSettingsCenteredTopBar(
                            title = stringResource(R.string.beta_settings_media),
                            primaryText = primaryText,
                            accentGold = accentGold,
                            backTag = "beta_media_back_btn",
                            onBack = { currentPage = BetaAiSettingsPage.HUB }
                        )
                        GoldLiquidGlassGroupCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable { onSetShowMediaWatermark(!betaState.showMediaWatermark) }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.beta_media_watermark_title),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = primaryText
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.beta_media_watermark_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = secondaryText
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = betaState.showMediaWatermark,
                                    onCheckedChange = onSetShowMediaWatermark,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SettingsGoldBackdropBottom,
                                        checkedTrackColor = accentGold,
                                        uncheckedThumbColor = SettingsGoldTextMuted,
                                        uncheckedTrackColor = SettingsGoldDivider
                                    ),
                                    modifier = Modifier.testTag("beta_media_watermark_switch")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun betaUpgradeIconFor(tier: EclipseSubscriptionTier): ImageVector = when (tier) {
    EclipseSubscriptionTier.FREE -> Icons.Outlined.StarOutline
    EclipseSubscriptionTier.LITE -> Icons.Outlined.StarOutline
    EclipseSubscriptionTier.ESSENTIAL -> Icons.Outlined.AutoAwesome
    EclipseSubscriptionTier.PLUS -> Icons.Outlined.Verified
    EclipseSubscriptionTier.PRO -> Icons.Outlined.WorkspacePremium
    EclipseSubscriptionTier.MAX -> Icons.Outlined.MilitaryTech
    EclipseSubscriptionTier.ULTRA -> Icons.Outlined.Diamond
}

@Composable
private fun GoldLiquidGlassPillCard(
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val rPx = cornerRadius.toPx()
                val strokePx = 1.4.dp.toPx()
                val bodyFill = Brush.verticalGradient(
                    colors = listOf(
                        SettingsGoldGlassCard.copy(alpha = 0.88f),
                        SettingsGoldBackdropMid.copy(alpha = 0.90f),
                        SettingsGoldGlassCard.copy(alpha = 0.94f)
                    )
                )
                val rimBrush = Brush.linearGradient(
                    colors = listOf(
                        SettingsGoldGlassRim.copy(alpha = 0.85f),
                        SettingsGoldGlassRimSoft.copy(alpha = 0.55f),
                        SettingsGoldGlassCaustic.copy(alpha = 0.35f),
                        SettingsGoldGlassRim.copy(alpha = 0.78f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val leftSpecular = Brush.radialGradient(
                    colors = listOf(
                        SettingsGoldTextCream.copy(alpha = 0.24f),
                        SettingsGoldGlassCaustic.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.30f),
                    radius = size.height * 1.4f
                )
                val causticRibbon = Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.95f)
                    cubicTo(
                        size.width * 0.42f, size.height * 0.56f,
                        size.width * 0.68f, size.height * 1.05f,
                        size.width * 0.98f, size.height * 0.52f
                    )
                }
                val causticBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        SettingsGoldGlassCaustic.copy(alpha = 0.26f),
                        SettingsGoldGlassRim.copy(alpha = 0.20f),
                        SettingsGoldGlassCaustic.copy(alpha = 0.32f),
                        Color.Transparent
                    )
                )
                onDrawBehind {
                    drawRoundRect(
                        brush = bodyFill,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                    drawRoundRect(
                        brush = leftSpecular,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                    drawPath(
                        path = causticRibbon,
                        brush = causticBrush,
                        style = Stroke(width = size.height * 0.24f, cap = StrokeCap.Round)
                    )
                    // Subtle glossy top highlight line
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                SettingsGoldTextCream.copy(alpha = 0.45f),
                                SettingsGoldGlassRim.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        ),
                        start = Offset(rPx * 0.8f, strokePx * 1.4f),
                        end = Offset(size.width - rPx * 0.8f, strokePx * 1.4f),
                        strokeWidth = 1.1.dp.toPx()
                    )
                    drawRoundRect(
                        brush = rimBrush,
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(rPx, rPx),
                        style = Stroke(width = strokePx)
                    )
                }
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        content()
    }
}

@Composable
private fun GoldLiquidGlassGroupCard(
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val rPx = cornerRadius.toPx()
                val strokePx = 1.2.dp.toPx()
                val fill = Brush.verticalGradient(
                    colors = listOf(
                        SettingsGoldGlassCard.copy(alpha = 0.84f),
                        SettingsGoldBackdropMid.copy(alpha = 0.90f)
                    )
                )
                val rim = Brush.linearGradient(
                    colors = listOf(
                        SettingsGoldGlassRim.copy(alpha = 0.72f),
                        SettingsGoldGlassRimSoft.copy(alpha = 0.36f),
                        SettingsGoldGlassRimSoft.copy(alpha = 0.58f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val topWash = Brush.radialGradient(
                    colors = listOf(
                        SettingsGoldGlassCaustic.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.50f, 0f),
                    radius = size.width * 0.65f
                )
                onDrawBehind {
                    drawRoundRect(brush = fill, cornerRadius = CornerRadius(rPx, rPx))
                    drawRoundRect(brush = topWash, cornerRadius = CornerRadius(rPx, rPx))
                    drawRoundRect(
                        brush = rim,
                        topLeft = Offset(strokePx / 2f, strokePx / 2f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(rPx, rPx),
                        style = Stroke(width = strokePx)
                    )
                }
            }
    ) {
        content()
    }
}

@Composable
private fun BetaSettingsCenteredTopBar(
    title: String,
    primaryText: Color,
    accentGold: Color,
    backTag: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag(backTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = accentGold
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
            fontWeight = FontWeight.Medium,
            color = primaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun BetaSettingsGroupedRow(
    icon: ImageVector,
    title: String,
    primaryText: Color,
    secondaryText: Color,
    accentGold: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentGold,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 16.5.sp
            ),
            color = primaryText,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = secondaryText.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun BetaThemeDropdownOption(
    label: String,
    selected: Boolean,
    primaryText: Color,
    accentGold: Color,
    testTag: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = primaryText
                )
                Spacer(modifier = Modifier.width(16.dp))
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = accentGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun BetaSettingsSwitchRow(
    title: String,
    checked: Boolean,
    primaryText: Color,
    accentGold: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = primaryText,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SettingsGoldBackdropBottom,
                checkedTrackColor = accentGold,
                uncheckedThumbColor = SettingsGoldTextMuted,
                uncheckedTrackColor = SettingsGoldDivider
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun BetaAiModelUsageCard(
    summary: AiModelUsageSummary,
    primaryText: Color,
    secondaryText: Color,
    accentGold: Color,
    trackColor: Color,
    onUpgradeClick: () -> Unit
) {
    val percentText = remember(summary) { BetaAiUsageCalculator.formatPercentUsed(summary) }
    val tokensLine = remember(summary) { BetaAiUsageCalculator.formatTokensUsedLine(summary) }
    val progressColor = when {
        summary.isLockedForTier -> secondaryText.copy(alpha = 0.55f)
        summary.isUnlimitedForTier -> EmeraldSafe
        summary.percentUsed >= 95.0 -> CrimsonSos
        summary.percentUsed >= 75.0 -> AmberWarning
        else -> accentGold
    }
    val progressFraction = when {
        summary.isLockedForTier || summary.isUnlimitedForTier -> 0f
        else -> (summary.percentUsed / 100.0).toFloat().coerceIn(0f, 1f)
    }

    GoldLiquidGlassGroupCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (summary.isLockedForTier) Modifier.clickable(onClick = onUpgradeClick) else Modifier)
            .testTag("beta_usage_model_${summary.model.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AiModelLogoAvatar(model = summary.model, size = 36.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.model.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary.model.effectiveSubtitle(),
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = progressColor.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (summary.isLockedForTier) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = secondaryText,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = percentText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (summary.isLockedForTier) secondaryText else progressColor
                        )
                    }
                }
            }

            if (!summary.isLockedForTier && !summary.isUnlimitedForTier) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = progressColor,
                    trackColor = trackColor,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tokensLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryText
                )
                if (summary.resetCountdown.isNotBlank()) {
                    Text(
                        text = summary.resetCountdown,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarning,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
