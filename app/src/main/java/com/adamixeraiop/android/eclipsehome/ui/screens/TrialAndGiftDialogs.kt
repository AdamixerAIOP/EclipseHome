package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationQuote
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.ReceivedGiftNotification
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.launch

@Composable
fun TrialStartPromptDialog(
    onStartTrial: () -> Unit,
    onLater: () -> Unit
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    AlertDialog(
        onDismissRequest = onLater,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Try 7 days trial for Premium!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Text(
                text = "Experience Eclipse AI 5 Uranium, unlimited tokens, custom themes, and smart ecosystem bridges free for 7 days.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onStartTrial,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = ctaTextColor
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("trial_start_lets_go_btn")
            ) {
                Text("Let's go!", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLater,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("trial_start_later_btn")
            ) {
                Text("Later", color = palette.inkSecondary)
            }
        },
        modifier = Modifier.testTag("trial_start_dialog")
    )
}

@Composable
fun TrialExpiredDialog(
    onOk: () -> Unit,
    onUpgradeNow: () -> Unit
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    AlertDialog(
        onDismissRequest = onOk,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.HourglassEmpty,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Your trial has expired.",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Text(
                text = "Your 7-day Premium trial has ended. Upgrade anytime with coins to keep Eclipse AI 5 Uranium and Premium tools unlocked.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onUpgradeNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = ctaTextColor
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("trial_expired_upgrade_btn")
            ) {
                Text("Upgrade Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onOk,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("trial_expired_ok_btn")
            ) {
                Text("OK", color = palette.inkPrimary)
            }
        },
        modifier = Modifier.testTag("trial_expired_dialog")
    )
}

@Composable
fun InsufficientCoinsDialog(
    onOk: () -> Unit
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    AlertDialog(
        onDismissRequest = onOk,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "You need more coins",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Text(
                text = "Collect more coins with your daily streak before sending this gift.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onOk,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = ctaTextColor
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("insufficient_coins_ok_btn")
            ) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        },
        modifier = Modifier.testTag("insufficient_coins_dialog")
    )
}

private val QuickGiftDurationPresets = listOf("7 days", "30 days", "3 months", "1 year", "Permanent")

@Composable
fun GiftSubscriptionDialog(
    senderEmail: String,
    currentCoins: Int,
    isFullPremium: Boolean = false,
    isSending: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCalculateQuote: (suspend (String, EclipseTier) -> Result<GiftDurationQuote>)? = null,
    onSendGift: (recipientEmail: String, tier: EclipseTier, duration: GiftDuration, quote: GiftDurationQuote?) -> Unit,
    onDismiss: () -> Unit
) {
    GiftSubscriptionDialog(
        senderEmail = senderEmail,
        currentCoins = currentCoins,
        senderTier = if (isFullPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE,
        hasFreeGiftingPass = false,
        senderDisplayName = "",
        isFullPremium = isFullPremium,
        isSending = isSending,
        errorMessage = errorMessage,
        onClearError = onClearError,
        onCalculateGiftQuote = if (onCalculateQuote != null) {
            { text, giftType ->
                val tier = giftType.toEclipseTierOrNull()
                if (tier != null) {
                    onCalculateQuote(text, tier)
                } else {
                    val parsed = EclipsePlanLimits.parseDurationTextFallback(
                        rawText = text,
                        giftType = giftType,
                        senderEmail = senderEmail,
                        modelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium",
                        senderTier = if (isFullPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE,
                        hasFreeGiftingPass = false
                    )
                    if (parsed != null) Result.success(parsed) else Result.failure(IllegalArgumentException("Invalid duration"))
                }
            }
        } else null,
        onSendGift = { email, giftType, duration, quote, _ ->
            onSendGift(email, giftType.toEclipseTierOrNull() ?: EclipseTier.PREMIUM_LITE, duration, quote)
        },
        onDismiss = onDismiss
    )
}

@Composable
fun GiftSubscriptionDialog(
    senderEmail: String,
    currentCoins: Int,
    senderTier: EclipseTier = EclipseTier.FREE,
    hasFreeGiftingPass: Boolean = false,
    freeGiftingCredits: Int = 0,
    isPermanentFreeGifting: Boolean = false,
    isOnline: Boolean = true,
    senderDisplayName: String = "",
    isFullPremium: Boolean = senderTier == EclipseTier.PREMIUM_FULL,
    senderSubscriptionTier: com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier? =
        com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.fromLegacy(
            rawSubscriptionId = null,
            isFullPremium = isFullPremium,
            hasLiteAccess = senderTier != EclipseTier.FREE
        ),
    isSending: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCalculateGiftQuote: (suspend (String, GiftType) -> Result<GiftDurationQuote>)? = null,
    onSendGift: (recipientEmail: String, giftType: GiftType, duration: GiftDuration, quote: GiftDurationQuote?, hideSenderName: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    val activePillTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    val aiModelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
    val availableGiftTypes = remember { GiftType.availableForBuild() }

    val isFreeOwner = remember(senderEmail) { EclipsePlanLimits.isOwnerEmail(senderEmail) }
    var targetEmail by remember { mutableStateOf("") }
    var selectedGiftType by remember {
        mutableStateOf(availableGiftTypes.firstOrNull() ?: GiftType.PREMIUM_LITE)
    }
    var hideSenderName by remember { mutableStateOf(false) }
    var durationInput by remember { mutableStateOf("1 year") }
    var freeGiftCreditInput by remember { mutableStateOf("1") }
    var freeGiftPermanent by remember { mutableStateOf(false) }

    val effectiveFreePassApplies = hasFreeGiftingPass && selectedGiftType != GiftType.FREE_GIFTING
    val discountPercent = remember(senderEmail, senderTier, senderSubscriptionTier, hasFreeGiftingPass, selectedGiftType) {
        if (senderSubscriptionTier != null) {
            EclipsePlanLimits.giftingDiscountPercentForSubscription(
                senderEmail = senderEmail,
                subscriptionTier = senderSubscriptionTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                giftType = selectedGiftType
            )
        } else {
            EclipsePlanLimits.giftingDiscountPercent(senderEmail, senderTier, hasFreeGiftingPass, selectedGiftType)
        }
    }
    val isFreeGiftActive = discountPercent >= 100
    val willConsumeCredit = !isFreeOwner && !isPermanentFreeGifting && effectiveFreePassApplies && freeGiftingCredits > 0
    val previewSenderLabel = remember(senderDisplayName, senderEmail) {
        senderDisplayName.trim().ifBlank { senderEmail.substringBefore("@").trim().ifBlank { "Your name" } }
    }

    var activeQuote by remember {
        mutableStateOf(
            EclipsePlanLimits.parseDurationTextFallback(
                rawText = "1 year",
                giftType = availableGiftTypes.firstOrNull() ?: GiftType.PREMIUM_LITE,
                senderEmail = senderEmail,
                modelLabel = aiModelLabel,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
        )
    }
    var isCalculating by remember { mutableStateOf(false) }
    var calcRequestSeq by remember { mutableStateOf(0) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun recalculate(text: String, giftType: GiftType, preferLocalImmediate: Boolean = false) {
        val clean = text.trim()
        if (clean.isBlank()) {
            calcRequestSeq += 1
            isCalculating = false
            activeQuote = null
            localError = null
            return
        }
        val quickLocal = EclipsePlanLimits.parseDurationTextFallback(
            rawText = clean,
            giftType = giftType,
            senderEmail = senderEmail,
            modelLabel = aiModelLabel,
            senderTier = senderTier,
            hasFreeGiftingPass = hasFreeGiftingPass,
            senderSubscriptionTier = senderSubscriptionTier
        )
        if (quickLocal != null && preferLocalImmediate) {
            activeQuote = quickLocal
        }
        if (onCalculateGiftQuote == null) {
            activeQuote = quickLocal
            if (quickLocal == null) {
                localError = "Enter a duration like \"30 days\", \"3 months\", or \"Permanent\"."
            }
            return
        }
        val reqId = calcRequestSeq + 1
        calcRequestSeq = reqId
        isCalculating = true
        scope.launch {
            val res = onCalculateGiftQuote(clean, giftType)
            if (calcRequestSeq != reqId) return@launch
            isCalculating = false
            res.onSuccess { q ->
                activeQuote = q
                localError = null
            }.onFailure { err ->
                if (quickLocal != null) {
                    activeQuote = quickLocal
                    localError = null
                } else {
                    activeQuote = null
                    localError = err.message ?: "Could not understand that duration."
                }
            }
        }
    }

    // Switching gift type, credit count, or discount eligibility updates the displayed quote instantaneously
    LaunchedEffect(selectedGiftType, senderTier, senderSubscriptionTier, hasFreeGiftingPass, senderEmail, freeGiftCreditInput, freeGiftPermanent) {
        if (selectedGiftType == GiftType.FREE_GIFTING) {
            if (freeGiftPermanent) {
                activeQuote = EclipsePlanLimits.calculateCustomGiftQuote(
                    giftType = GiftType.FREE_GIFTING,
                    unit = com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit.PERMANENT,
                    rawAmount = 1,
                    senderEmail = senderEmail,
                    modelLabel = "Credit Rate",
                    senderTier = senderTier,
                    hasFreeGiftingPass = hasFreeGiftingPass,
                    senderSubscriptionTier = senderSubscriptionTier
                )
            } else {
                val parsedCount = freeGiftCreditInput.trim().toIntOrNull()
                activeQuote = if (parsedCount != null && parsedCount > 0) {
                    EclipsePlanLimits.calculateCustomGiftQuote(
                        giftType = GiftType.FREE_GIFTING,
                        unit = com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit.CREDITS,
                        rawAmount = parsedCount,
                        senderEmail = senderEmail,
                        modelLabel = "Credit Rate",
                        senderTier = senderTier,
                        hasFreeGiftingPass = hasFreeGiftingPass,
                        senderSubscriptionTier = senderSubscriptionTier
                    )
                } else {
                    null
                }
            }
        } else if (durationInput.isNotBlank()) {
            val quick = EclipsePlanLimits.parseDurationTextFallback(
                rawText = durationInput,
                giftType = selectedGiftType,
                senderEmail = senderEmail,
                modelLabel = aiModelLabel,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
            if (quick != null) activeQuote = quick
        } else {
            activeQuote = null
        }
    }

    LaunchedEffect(errorMessage) {
        if (errorMessage != null) localError = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Gift a Plan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Gift Dialog",
                        tint = palette.inkSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = targetEmail,
                    onValueChange = {
                        targetEmail = it
                        localError = null
                        onClearError()
                    },
                    label = { Text("Recipient E-Mail") },
                    placeholder = { Text("friend@example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_email_input")
                )

                Text(
                    text = "Gift",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
                if (availableGiftTypes.size > 3) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gift_beta_tier_row")
                    ) {
                        items(availableGiftTypes) { giftType ->
                            val selected = selectedGiftType == giftType
                            val tag = "gift_tier_${giftType.id.lowercase()}"
                            val subHint = if (giftType == GiftType.FREE_GIFTING) {
                                "950c/ea"
                            } else {
                                val sub = giftType.subscriptionTierOrNull
                                if (sub != null) "${EclipsePlanLimits.betaPermanentGiftCostCoins(sub)}c perm" else ""
                            }
                            Surface(
                                onClick = { selectedGiftType = giftType },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) palette.primary else palette.cardColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primary else palette.hairline
                                ),
                                modifier = Modifier
                                    .heightIn(min = 56.dp)
                                    .testTag(tag)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = giftType.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) activePillTextColor else palette.inkPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = subHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) activePillTextColor.copy(alpha = 0.85f) else palette.inkSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Permanent tier gifts cost 3× the tier price; shorter durations scale proportionally.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableGiftTypes.forEach { giftType ->
                            val selected = selectedGiftType == giftType
                            val tag = when (giftType) {
                                GiftType.PREMIUM_LITE -> "gift_tier_premium_lite"
                                GiftType.PREMIUM_FULL -> "gift_tier_premium_full"
                                GiftType.FREE_GIFTING -> "gift_tier_free_gifting"
                                else -> "gift_tier_${giftType.id.lowercase()}"
                            }
                            val subHint = when (giftType) {
                                GiftType.PREMIUM_LITE -> "300c/1y"
                                GiftType.PREMIUM_FULL -> "600c/1y"
                                GiftType.FREE_GIFTING -> "950c/ea"
                                else -> ""
                            }
                            Surface(
                                onClick = { selectedGiftType = giftType },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) palette.primary else palette.cardColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.primary else palette.hairline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 54.dp)
                                    .testTag(tag)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = when (giftType) {
                                            GiftType.PREMIUM_LITE -> "Lite"
                                            GiftType.PREMIUM_FULL -> "Premium"
                                            GiftType.FREE_GIFTING -> "Free Gift"
                                            else -> giftType.shortLabel
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) activePillTextColor else palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) activePillTextColor.copy(alpha = 0.82f) else palette.inkSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedGiftType == GiftType.FREE_GIFTING) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldSafe.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EmeraldSafe.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (hasFreeGiftingPass && !isFreeOwner) {
                                "1 free gifting = 950c · Permanent = 3500c base. Coins are required to gift Free Gifting (tier discounts apply)."
                            } else {
                                "Free Gifting Credits: lets the recipient send Lite or Premium gifts for 0 coins (1 = 950c · Permanent = 3500c base)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // Sender Name Visibility Toggle
                Text(
                    text = "Sender Name",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SenderPrivacyOptionRow(
                        title = "Show my name",
                        subtitle = "Displays \"$previewSenderLabel\" on the gift pop-up",
                        icon = Icons.Rounded.Visibility,
                        selected = !hideSenderName,
                        onClick = { hideSenderName = false },
                        testTagName = "gift_show_name_option"
                    )
                    SenderPrivacyOptionRow(
                        title = "Do not show my name",
                        subtitle = "Delivered anonymously without your name or email",
                        icon = Icons.Rounded.VisibilityOff,
                        selected = hideSenderName,
                        onClick = { hideSenderName = true },
                        testTagName = "gift_hide_name_option"
                    )
                }

                if (selectedGiftType == GiftType.FREE_GIFTING) {
                    Text(
                        text = "How many Free Giftings?",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(listOf(1, 2, 3, 5)) { count ->
                            FilterChip(
                                selected = !freeGiftPermanent && freeGiftCreditInput == count.toString(),
                                onClick = {
                                    freeGiftPermanent = false
                                    freeGiftCreditInput = count.toString()
                                    localError = null
                                },
                                label = { Text("$count", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("gift_credit_preset_$count")
                            )
                        }
                        item {
                            FilterChip(
                                selected = freeGiftPermanent,
                                onClick = {
                                    freeGiftPermanent = true
                                    localError = null
                                },
                                label = { Text("Permanent", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("gift_credit_preset_permanent")
                            )
                        }
                    }
                    if (!freeGiftPermanent) {
                        OutlinedTextField(
                            value = freeGiftCreditInput,
                            onValueChange = { raw ->
                                freeGiftCreditInput = raw.filter { it.isDigit() }.take(2)
                                localError = null
                                onClearError()
                            },
                            label = { Text("Number of free giftings (1–${EclipsePlanLimits.GIFT_FREE_GIFTING_MAX_CREDITS_PER_GIFT})") },
                            placeholder = { Text("1") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gift_credit_count_input")
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Duration",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.accent.copy(alpha = 0.16f),
                            modifier = Modifier.testTag("gift_ai_model_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = aiModelLabel,
                                    tint = palette.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = aiModelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = {
                            durationInput = it
                            calcRequestSeq += 1
                            isCalculating = false
                            localError = null
                            onClearError()
                            activeQuote = if (it.isBlank()) null else EclipsePlanLimits.parseDurationTextFallback(
                                rawText = it,
                                giftType = selectedGiftType,
                                senderEmail = senderEmail,
                                modelLabel = aiModelLabel,
                                senderTier = senderTier,
                                hasFreeGiftingPass = hasFreeGiftingPass
                            )
                        },
                        label = { Text("Type duration (e.g. 30 days)") },
                        placeholder = { Text("30 days, 3 months, 1 year, permanent") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gift_duration_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(QuickGiftDurationPresets) { preset ->
                            FilterChip(
                                selected = durationInput.equals(preset, ignoreCase = true),
                                onClick = {
                                    durationInput = preset
                                    localError = null
                                    recalculate(preset, selectedGiftType, preferLocalImmediate = true)
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("gift_preset_${preset.lowercase().replace(' ', '_')}")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { recalculate(durationInput, selectedGiftType, preferLocalImmediate = true) },
                        enabled = !isCalculating && durationInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gift_calculate_btn")
                    ) {
                        if (isCalculating) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Calculating with $aiModelLabel…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Calculate Cost")
                        }
                    }
                }

                val quote = activeQuote
                val discountBadgeText = when {
                    isFreeOwner -> "OWNER PASS · FREE"
                    effectiveFreePassApplies && willConsumeCredit -> "FREE GIFTING · $freeGiftingCredits CREDIT${if (freeGiftingCredits == 1) "" else "S"}"
                    effectiveFreePassApplies -> "FREE GIFTING · 100% OFF"
                    senderSubscriptionTier != null && discountPercent > 0 ->
                        "${senderSubscriptionTier.shortLabel.uppercase()} · $discountPercent% OFF"
                    discountPercent == EclipsePlanLimits.GIFT_PREMIUM_DISCOUNT_PERCENT -> "PREMIUM · 75% OFF"
                    discountPercent == EclipsePlanLimits.GIFT_LITE_DISCOUNT_PERCENT -> "PREMIUM-LITE · 25% OFF"
                    discountPercent > 0 -> "$discountPercent% OFF"
                    else -> null
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardColor,
                    border = BorderStroke(
                        1.dp,
                        if (discountPercent > 0) EmeraldSafe.copy(alpha = 0.45f) else palette.hairline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${selectedGiftType.label} · ${quote?.displayLabel ?: "Enter a duration"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isFreeGiftActive) {
                                Text(
                                    text = "Balance: $currentCoins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        if (discountBadgeText != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EmeraldSafe.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = discountBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSafe,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .testTag("gift_discount_badge")
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = when {
                                    isFreeOwner -> "Free (Owner)"
                                    willConsumeCredit -> "Free (uses 1 credit)"
                                    effectiveFreePassApplies -> "Free (Pass)"
                                    quote != null -> "${quote.coinCost} Coins"
                                    else -> "—"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isFreeGiftActive) EmeraldSafe else palette.glow,
                                modifier = Modifier.testTag("gift_cost_label")
                            )
                            if (quote != null && discountPercent in 1..99 && quote.baseCoinCost > quote.coinCost) {
                                Text(
                                    text = "${quote.baseCoinCost}c",
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = palette.inkSecondary,
                                    modifier = Modifier.testTag("gift_base_cost_label")
                                )
                            }
                        }
                        if (quote != null) {
                            Text(
                                text = quote.formulaSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                modifier = Modifier.testTag("gift_formula_label")
                            )
                        }
                    }
                }

                val displayError = when {
                    !isOnline -> "Your Internet connexion is missing, return later."
                    else -> localError ?: errorMessage
                }
                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("gift_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedEmail = targetEmail.trim().lowercase()
                    val senderNorm = senderEmail.trim().lowercase()
                    when {
                        !isOnline -> {
                            localError = "Your Internet connexion is missing, return later."
                        }
                        trimmedEmail.isBlank() || !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
                            localError = "Please enter a valid e-mail address."
                        }
                        trimmedEmail == senderNorm -> {
                            localError = "You cannot gift a plan to yourself."
                        }
                        selectedGiftType == GiftType.FREE_GIFTING -> {
                            val resolved = activeQuote
                            if (resolved == null) {
                                localError = "Enter a valid number of free giftings (1–${EclipsePlanLimits.GIFT_FREE_GIFTING_MAX_CREDITS_PER_GIFT}) or choose Permanent."
                            } else {
                                localError = null
                                onSendGift(trimmedEmail, selectedGiftType, resolved.durationEnum, resolved, hideSenderName)
                            }
                        }
                        durationInput.isBlank() -> {
                            localError = "Please enter how long the gift should last."
                        }
                        else -> {
                            val resolved = activeQuote ?: EclipsePlanLimits.parseDurationTextFallback(
                                rawText = durationInput,
                                giftType = selectedGiftType,
                                senderEmail = senderEmail,
                                modelLabel = aiModelLabel,
                                senderTier = senderTier,
                                hasFreeGiftingPass = hasFreeGiftingPass,
                                senderSubscriptionTier = senderSubscriptionTier
                            )
                            if (resolved == null) {
                                localError = "Tap Calculate Cost or enter e.g. \"30 days\", \"3 months\", \"1 year\", or \"Permanent\"."
                            } else {
                                localError = null
                                onSendGift(trimmedEmail, selectedGiftType, resolved.durationEnum, resolved, hideSenderName)
                            }
                        }
                    }
                },
                enabled = isOnline && !isSending && !isCalculating,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = ctaTextColor
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("gift_send_btn")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                        color = ctaTextColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sending…")
                } else {
                    Text("Send", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = palette.inkPrimary)
            }
        },
        modifier = Modifier.testTag("gift_subscription_dialog")
    )
}

@Composable
private fun SenderPrivacyOptionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTagName: String
) {
    val palette = EclipseTheme.palette
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) palette.primary.copy(alpha = 0.14f) else palette.cardColor,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.primary else palette.hairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.inkSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = palette.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GiftReceivedPopupDialog(
    notification: ReceivedGiftNotification,
    onDismiss: () -> Unit,
    onOpenGiftDialog: (() -> Unit)? = null
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    val accentColor = when (notification.giftType) {
        GiftType.FREE_GIFTING -> EmeraldSafe
        GiftType.PREMIUM_FULL, GiftType.TIER_ULTRA -> palette.primary
        GiftType.PREMIUM_LITE, GiftType.TIER_LITE, GiftType.TIER_ESSENTIAL,
        GiftType.TIER_PLUS, GiftType.TIER_PRO, GiftType.TIER_MAX -> palette.accent
    }
    val giftTitle = when (notification.giftType) {
        GiftType.PREMIUM_LITE -> "EclipseHome Premium-Lite"
        GiftType.PREMIUM_FULL -> "EclipseHome Premium"
        GiftType.FREE_GIFTING -> "Free Gifting Pass"
        else -> notification.giftType.label
    }
    val perks = remember(notification.giftType, notification.durationLabel) {
        val sub = notification.giftType.subscriptionTierOrNull
        if (sub != null) {
            listOf(
                sub.unlockSummary,
                "Active duration: ${notification.durationLabel}",
                "Limits & token reset updated automatically"
            )
        } else when (notification.giftType) {
            GiftType.PREMIUM_LITE -> listOf(
                "AI 3.9 Portal unlocked (Wave: Essential+, Light: Pro+)",
                "25% off all plan gifts",
                "3D Virtual House Map & 2× AI limits (8h reset)"
            )
            GiftType.PREMIUM_FULL -> listOf(
                "Eclipse AI 5 Uranium + unlimited AI tokens",
                "75% off all plan gifts",
                "Uranium Studio, Custom Themes & File Studio"
            )
            GiftType.FREE_GIFTING -> listOf(
                "Send tier gifts for 0 coins",
                "Unlocked: ${notification.durationLabel}",
                "Coins are still required when gifting Free Gifting"
            )
            else -> emptyList()
        }
    }
    val senderLine = if (notification.hideSenderName) {
        "From an anonymous sender"
    } else {
        "From ${notification.senderDisplayName.ifBlank { "a friend" }}"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = palette.sheetSurface,
            shadowElevation = 24.dp,
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("gift_received_popup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "GIFT RECEIVED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.32f),
                                    accentColor.copy(alpha = 0.08f)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = if (notification.giftType == GiftType.FREE_GIFTING) {
                            Icons.Rounded.CardGiftcard
                        } else {
                            Icons.Rounded.WorkspacePremium
                        },
                        contentDescription = "Gift Unlocked",
                        tint = accentColor,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = "You received a gift!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = giftTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("gift_received_plan_title")
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = notification.durationLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                                    .testTag("gift_received_duration_label")
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (notification.hideSenderName) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Person
                                },
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = senderLine,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkSecondary,
                                modifier = Modifier.testTag("gift_received_sender_label")
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.hairline)

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    perks.forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = perk,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = ctaTextColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gift_received_awesome_btn")
                ) {
                    Text("Awesome!", fontWeight = FontWeight.Bold)
                }

                if (notification.giftType == GiftType.FREE_GIFTING && onOpenGiftDialog != null) {
                    OutlinedButton(
                        onClick = onOpenGiftDialog,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, EmeraldSafe),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gift_received_send_free_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = EmeraldSafe,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gift Someone Free",
                            color = EmeraldSafe,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
