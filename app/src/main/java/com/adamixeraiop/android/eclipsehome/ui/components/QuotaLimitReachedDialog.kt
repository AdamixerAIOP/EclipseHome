package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QuotaCoral = Color(0xFFFF7A59)
private val QuotaCoralSoft = Color(0xFFFF8E66)
private val QuotaAmberGold = Color(0xFFFFCB77)
private val QuotaTrackDark = Color(0xFF2B2C32)
private val QuotaObsidianBg = Color(0xFF141517)
private val QuotaCardDark = Color(0xFF1E1F23)
private val QuotaHairlineDark = Color(0xFF33353C)
private val QuotaInkLight = Color(0xFFF5F5F7)
private val QuotaMutedLight = Color(0xFFA7ABB6)

data class QuotaLimitAlertState(
    val model: EclipseAiModel,
    val tokensUsed: Long,
    val tokenCap: Long,
    val resetAtEpochMs: Long,
    val resetWindowHours: Int,
    val isOverLimitOnly: Boolean = false,
    val fallbackModel: EclipseAiModel = EclipseAiModel.HYDROGEN
) {
    val usedPercent: Int
        get() = when {
            tokenCap <= 0L -> 100
            tokensUsed >= tokenCap -> 100
            else -> ((tokensUsed.toDouble() / tokenCap.toDouble()) * 100.0).toInt().coerceIn(0, 99)
        }

    val usedFraction: Float
        get() = when {
            tokenCap <= 0L -> 1f
            else -> (tokensUsed.toFloat() / tokenCap.toFloat()).coerceIn(0f, 1f)
        }

    val formattedUsageLine: String
        get() {
            val useFull = tokenCap <= 10_000_000L
            val usedText = if (useFull) {
                EclipsePlanLimits.formatFullTokenCount(tokensUsed.coerceAtMost(tokenCap.coerceAtLeast(0L)))
            } else {
                EclipsePlanLimits.formatCompactTokenCount(tokensUsed.coerceAtMost(tokenCap.coerceAtLeast(0L)))
            }
            val capText = if (useFull) {
                EclipsePlanLimits.formatFullTokenCount(tokenCap.coerceAtLeast(0L))
            } else {
                EclipsePlanLimits.formatCompactTokenCount(tokenCap.coerceAtLeast(0L))
            }
            return "Token Usage: $usedText / $capText tokens"
        }

    fun formatResetFooter(nowMs: Long = System.currentTimeMillis()): String {
        if (resetAtEpochMs > 0L) {
            val dateFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            val dateText = dateFmt.format(Date(resetAtEpochMs))
            val countdown = EclipsePlanLimits.formatDurationShort(resetAtEpochMs - nowMs)
            return "Quota resets on $dateText (in $countdown)."
        }
        return "Quota resets ${resetWindowHours}h after reaching 0."
    }

    companion object {
        fun resolveFallbackModel(
            wallet: WalletUiState,
            exhaustedModel: EclipseAiModel
        ): EclipseAiModel {
            val candidates = listOf(
                EclipseAiModel.HYDROGEN,
                EclipseAiModel.HELIUM,
                EclipseAiModel.CARBON
            )
            return candidates.firstOrNull { candidate ->
                candidate != exhaustedModel &&
                    wallet.canAccessModel(candidate) &&
                    (wallet.effectiveRemainingFor(candidate)?.let { it > 0L } ?: true)
            } ?: EclipseAiModel.CARBON
        }

        fun fromWallet(
            wallet: WalletUiState,
            model: EclipseAiModel,
            requiredTokens: Long = 0L
        ): QuotaLimitAlertState? {
            if (wallet.isFullPremium || model == EclipseAiModel.CARBON) return null
            if (!wallet.canAccessModel(model)) return null
            val cap = wallet.capForModel(model) ?: return null
            if (cap <= 0L) return null
            val rem = wallet.remainingModelCurrency(model) ?: return null
            val used = wallet.usedForModel(model).coerceIn(0L, cap)
            val isExhausted = rem <= 0L
            val isOver = !isExhausted && requiredTokens > rem
            if (!isExhausted && !isOver) return null
            val fallback = resolveFallbackModel(wallet, model)
            return QuotaLimitAlertState(
                model = model,
                tokensUsed = if (isExhausted) cap else used,
                tokenCap = cap,
                resetAtEpochMs = wallet.resetEpochMsForModel(model),
                resetWindowHours = wallet.tokenResetWindowHours.coerceAtLeast(1),
                isOverLimitOnly = isOver,
                fallbackModel = fallback
            )
        }
    }
}

@Composable
fun QuotaLimitReachedDialog(
    state: QuotaLimitAlertState,
    onUpgradePlan: () -> Unit,
    onSwitchFallback: (EclipseAiModel) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val isDark = palette.isDark
    val containerColor = if (isDark) QuotaObsidianBg else palette.sheetSurface
    val cardColor = if (isDark) QuotaCardDark else palette.cardColor
    val hairline = if (isDark) QuotaHairlineDark else palette.hairline
    val primaryInk = if (isDark) QuotaInkLight else palette.inkPrimary
    val secondaryInk = if (isDark) QuotaMutedLight else palette.inkSecondary
    val trackColor = if (isDark) QuotaTrackDark else palette.hairline.copy(alpha = 0.45f)

    var animateBar by remember(state.model, state.tokensUsed, state.tokenCap) { mutableStateOf(false) }
    LaunchedEffect(state.model, state.tokensUsed, state.tokenCap) {
        animateBar = true
    }
    val progressAnim by animateFloatAsState(
        targetValue = if (animateBar) state.usedFraction else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "quota_progress"
    )

    val infinite = rememberInfiniteTransition(label = "quota_glow")
    val glowPulse by infinite.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "quota_glow_pulse"
    )

    val fallbackLabel = "Switch to ${state.fallbackModel.shortTitle}"
    val resetFooter = remember(state.resetAtEpochMs, state.resetWindowHours) {
        state.formatResetFooter()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 410.dp)
                .testTag("quota_limit_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            border = BorderStroke(1.dp, hairline),
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Branded Header matching reference
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EclipseCrescentEmblem(
                        color = primaryInk,
                        cutoutColor = containerColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "EclipseHome",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryInk,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("quota_alert_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close quota alert",
                            tint = secondaryInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = hairline.copy(alpha = 0.7f), thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Glowing coral-amber circular ring + hourglass badge
                    Box(
                        modifier = Modifier.size(136.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(136.dp)) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension * 0.34f
                            // Soft radial glow halo
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        QuotaAmberGold.copy(alpha = 0.24f * glowPulse),
                                        QuotaCoral.copy(alpha = 0.14f * glowPulse),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.minDimension * 0.56f
                                ),
                                radius = size.minDimension * 0.56f,
                                center = center
                            )
                            // Gradient ring stroke
                            val strokeW = 7.dp.toPx()
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        QuotaAmberGold,
                                        QuotaCoral,
                                        QuotaCoralSoft,
                                        QuotaAmberGold
                                    ),
                                    center = center
                                ),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(center.x - radius, center.y - radius),
                                size = Size(radius * 2f, radius * 2f),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-10).dp, y = (-8).dp)
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(containerColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassEmpty,
                                contentDescription = "Quota cooldown hourglass",
                                tint = QuotaCoralSoft,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Quota Limit Reached",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = QuotaCoral,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("quota_alert_title")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (state.isOverLimitOnly) {
                            "Not enough tokens left on ${state.model.displayName} to send this message."
                        } else {
                            "You have used all available tokens for ${state.model.displayName}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryInk,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Breakdown Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, hairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Breakdown",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryInk
                                )
                                Text(
                                    text = "${state.usedPercent}% used",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = QuotaCoral,
                                    modifier = Modifier.testTag("quota_alert_percent")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(trackColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressAnim.coerceIn(0f, 1f))
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(QuotaCoral, QuotaCoralSoft, QuotaAmberGold)
                                            )
                                        )
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = state.formattedUsageLine,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = secondaryInk,
                                modifier = Modifier.testTag("quota_alert_usage_text")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "To continue using ${state.model.shortTitle}, upgrade your plan or wait until your ${state.resetWindowHours}h quota resets.",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = secondaryInk
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Primary Gradient Button: Upgrade Plan
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(14.dp),
                                ambientColor = QuotaCoral.copy(alpha = 0.35f),
                                spotColor = QuotaAmberGold.copy(alpha = 0.35f)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(QuotaCoral, QuotaCoralSoft, QuotaAmberGold)
                                )
                            )
                            .clickable(onClick = onUpgradePlan)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("quota_alert_upgrade_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Upgrade Plan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF171615)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary Outlined Button: Switch to Hydrogen (or next available)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, hairline, RoundedCornerShape(14.dp))
                            .background(if (isDark) Color(0xFF191A1E) else palette.cardColor)
                            .clickable { onSwitchFallback(state.fallbackModel) }
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .testTag("quota_alert_switch_fallback_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fallbackLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "$resetFooter Need help? Contact Support.",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryInk.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("quota_alert_reset_footer")
                    )
                }
            }
        }
    }
}

@Composable
private fun EclipseCrescentEmblem(
    color: Color,
    cutoutColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.55f)),
                start = Offset(0f, size.height),
                end = Offset(size.width, 0f)
            ),
            radius = r,
            center = center
        )
        drawCircle(
            color = cutoutColor,
            radius = r * 0.82f,
            center = Offset(center.x - r * 0.28f, center.y - r * 0.16f)
        )
    }
}
