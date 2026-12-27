package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import kotlin.math.abs
import kotlin.math.sin

enum class SubscriptionTierShine {
    NONE,
    SUBTLE_CYAN,
    MEDIUM_GOLD,
    ULTRA_PRISMATIC,
    OWNER_PRESTIGE
}

data class SubscriptionTierBadgeSpec(
    val id: String,
    val label: String,
    val displayTitle: String,
    val isOwner: Boolean,
    val resolvedTier: EclipseSubscriptionTier,
    val containerColor: Color,
    val containerEndColor: Color,
    val borderColor: Color,
    val borderEndColor: Color,
    val contentColor: Color,
    val iconTint: Color,
    val shine: SubscriptionTierShine,
    val contentDescription: String
)

fun resolveSubscriptionBadgeSpec(
    walletState: WalletUiState,
    currentUserEmail: String = ""
): SubscriptionTierBadgeSpec {
    val isOwner = walletState.isLifetimeOwner || EclipsePlanLimits.isOwnerEmail(currentUserEmail)
    if (isOwner) {
        return SubscriptionTierBadgeSpec(
            id = "OWNER",
            label = "OWNER",
            displayTitle = "Owner",
            isOwner = true,
            resolvedTier = EclipseSubscriptionTier.ULTRA,
            containerColor = Color(0xFF0F172A),
            containerEndColor = Color(0xFF1E293B),
            borderColor = Color(0xFFFBBF24),
            borderEndColor = Color(0xFF38BDF8),
            contentColor = Color(0xFFFDE68A),
            iconTint = Color(0xFFFBBF24),
            shine = SubscriptionTierShine.OWNER_PRESTIGE,
            contentDescription = "EclipseHome Owner Studio"
        )
    }

    val tier = walletState.subscriptionTier
    return when (tier) {
        EclipseSubscriptionTier.FREE -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "FREE",
            displayTitle = "Free",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFF334155).copy(alpha = 0.55f),
            containerEndColor = Color(0xFF475569).copy(alpha = 0.45f),
            borderColor = Color(0xFF94A3B8).copy(alpha = 0.72f),
            borderEndColor = Color(0xFF64748B).copy(alpha = 0.65f),
            contentColor = Color(0xFFE2E8F0),
            iconTint = Color(0xFF94A3B8),
            shine = SubscriptionTierShine.NONE,
            contentDescription = "EclipseHome Free plan"
        )

        EclipseSubscriptionTier.LITE -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "LITE",
            displayTitle = "Lite",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFF16A34A).copy(alpha = 0.22f),
            containerEndColor = Color(0xFF15803D).copy(alpha = 0.20f),
            borderColor = Color(0xFF22C55E).copy(alpha = 0.78f),
            borderEndColor = Color(0xFF4ADE80).copy(alpha = 0.72f),
            contentColor = Color(0xFF86EFAC),
            iconTint = Color(0xFF4ADE80),
            shine = SubscriptionTierShine.NONE,
            contentDescription = "EclipseHome Lite plan"
        )

        EclipseSubscriptionTier.ESSENTIAL -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "ESSENTIAL",
            displayTitle = "Essential",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFFEA580C).copy(alpha = 0.22f),
            containerEndColor = Color(0xFFC2410C).copy(alpha = 0.20f),
            borderColor = Color(0xFFF97316).copy(alpha = 0.82f),
            borderEndColor = Color(0xFFFB923C).copy(alpha = 0.75f),
            contentColor = Color(0xFFFDBA74),
            iconTint = Color(0xFFFB923C),
            shine = SubscriptionTierShine.NONE,
            contentDescription = "EclipseHome Essential plan"
        )

        EclipseSubscriptionTier.PLUS -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "PLUS",
            displayTitle = "Plus",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFFCA8A04).copy(alpha = 0.24f),
            containerEndColor = Color(0xFFEAB308).copy(alpha = 0.18f),
            borderColor = Color(0xFFFACC15).copy(alpha = 0.86f),
            borderEndColor = Color(0xFFEAB308).copy(alpha = 0.80f),
            contentColor = Color(0xFFFEF08A),
            iconTint = Color(0xFFFACC15),
            shine = SubscriptionTierShine.NONE,
            contentDescription = "EclipseHome Plus plan"
        )

        EclipseSubscriptionTier.PRO -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "PRO",
            displayTitle = "Pro",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFF0891B2).copy(alpha = 0.24f),
            containerEndColor = Color(0xFF0E7490).copy(alpha = 0.26f),
            borderColor = Color(0xFF22D3EE).copy(alpha = 0.85f),
            borderEndColor = Color(0xFF67E8F9).copy(alpha = 0.80f),
            contentColor = Color(0xFFA5F3FC),
            iconTint = Color(0xFF22D3EE),
            shine = SubscriptionTierShine.SUBTLE_CYAN,
            contentDescription = "EclipseHome Pro plan"
        )

        EclipseSubscriptionTier.MAX -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "MAX",
            displayTitle = "Max",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFFD97706).copy(alpha = 0.26f),
            containerEndColor = Color(0xFFF59E0B).copy(alpha = 0.22f),
            borderColor = Color(0xFFFBBF24).copy(alpha = 0.92f),
            borderEndColor = Color(0xFFFDE68A).copy(alpha = 0.88f),
            contentColor = Color(0xFFFEF3C7),
            iconTint = Color(0xFFFBBF24),
            shine = SubscriptionTierShine.MEDIUM_GOLD,
            contentDescription = "EclipseHome Max plan"
        )

        EclipseSubscriptionTier.ULTRA -> SubscriptionTierBadgeSpec(
            id = tier.id,
            label = "ULTRA",
            displayTitle = "Ultra",
            isOwner = false,
            resolvedTier = tier,
            containerColor = Color(0xFFFFFFFF),
            containerEndColor = Color(0xFFEFF6FF),
            borderColor = Color(0xFF38BDF8),
            borderEndColor = Color(0xFFFBBF24),
            contentColor = Color(0xFF0F172A),
            iconTint = Color(0xFF2563EB),
            shine = SubscriptionTierShine.ULTRA_PRISMATIC,
            contentDescription = "EclipseHome Ultra plan"
        )
    }
}

@Composable
fun SubscriptionTierBadge(
    spec: SubscriptionTierBadgeSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textOverride: String? = null,
    customBadgeBase64: String = "",
    showLeadingIcon: Boolean = true,
    iconSize: Dp = 16.dp,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 6.dp,
    tag: String? = null
) {
    val shape = RoundedCornerShape(999.dp)
    val baseModifier = modifier
        .minimumInteractiveComponentSize()
        .let { if (tag != null) it.testTag(tag) else it }

    val primaryProgress: Float
    val secondaryProgress: Float
    val tertiaryProgress: Float

    when (spec.shine) {
        SubscriptionTierShine.NONE -> {
            primaryProgress = 0f
            secondaryProgress = 0f
            tertiaryProgress = 0f
        }
        SubscriptionTierShine.SUBTLE_CYAN -> {
            val transition = rememberInfiniteTransition(label = "pro_cyan_shine")
            val p by transition.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pro_sweep"
            )
            primaryProgress = p
            secondaryProgress = 0f
            tertiaryProgress = 0f
        }
        SubscriptionTierShine.MEDIUM_GOLD -> {
            val transition = rememberInfiniteTransition(label = "max_gold_shine")
            val p by transition.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "max_sweep_1"
            )
            val s by transition.animateFloat(
                initialValue = -0.8f,
                targetValue = 1.8f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "max_sweep_2"
            )
            primaryProgress = p
            secondaryProgress = s
            tertiaryProgress = 0f
        }
        SubscriptionTierShine.ULTRA_PRISMATIC -> {
            val transition = rememberInfiniteTransition(label = "ultra_prismatic_shine")
            val p by transition.animateFloat(
                initialValue = -0.7f,
                targetValue = 1.7f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ultra_blue_sweep"
            )
            val s by transition.animateFloat(
                initialValue = 1.7f,
                targetValue = -0.7f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ultra_gold_sweep"
            )
            val t by transition.animateFloat(
                initialValue = -0.5f,
                targetValue = 1.5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1450, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ultra_white_glint"
            )
            primaryProgress = p
            secondaryProgress = s
            tertiaryProgress = t
        }
        SubscriptionTierShine.OWNER_PRESTIGE -> {
            val transition = rememberInfiniteTransition(label = "owner_prestige_shine")
            val p by transition.animateFloat(
                initialValue = -0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2300, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "owner_gold_sweep"
            )
            val s by transition.animateFloat(
                initialValue = 1.6f,
                targetValue = -0.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3100, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "owner_blue_sweep"
            )
            primaryProgress = p
            secondaryProgress = s
            tertiaryProgress = 0f
        }
    }

    val borderBrush = remember(spec.borderColor, spec.borderEndColor, spec.shine) {
        when (spec.shine) {
            SubscriptionTierShine.ULTRA_PRISMATIC -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF38BDF8),
                    Color(0xFFFFFFFF),
                    Color(0xFFFBBF24),
                    Color(0xFF2563EB),
                    Color(0xFFFFFFFF)
                )
            )
            SubscriptionTierShine.OWNER_PRESTIGE -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFBBF24),
                    Color(0xFFFFFFFF),
                    Color(0xFF38BDF8),
                    Color(0xFFF59E0B)
                )
            )
            else -> Brush.linearGradient(
                colors = listOf(spec.borderColor, spec.borderEndColor)
            )
        }
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = if (spec.shine == SubscriptionTierShine.ULTRA_PRISMATIC || spec.shine == SubscriptionTierShine.OWNER_PRESTIGE) 1.5.dp else 1.dp,
            brush = borderBrush
        ),
        modifier = baseModifier
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .drawWithContent {
                    val w = size.width.coerceAtLeast(1f)
                    val h = size.height.coerceAtLeast(1f)

                    // Base fill gradient
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(spec.containerColor, spec.containerEndColor),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    )

                    when (spec.shine) {
                        SubscriptionTierShine.NONE -> Unit
                        SubscriptionTierShine.SUBTLE_CYAN -> {
                            val x = primaryProgress * w
                            val band = w * 0.36f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF67E8F9).copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    start = Offset(x - band, 0f),
                                    end = Offset(x + band, h)
                                )
                            )
                        }
                        SubscriptionTierShine.MEDIUM_GOLD -> {
                            val x1 = primaryProgress * w
                            val band1 = w * 0.38f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFFBBF24).copy(alpha = 0.30f),
                                        Color.White.copy(alpha = 0.28f),
                                        Color(0xFFF59E0B).copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    start = Offset(x1 - band1, 0f),
                                    end = Offset(x1 + band1, h)
                                )
                            )
                            val x2 = secondaryProgress * w
                            val band2 = w * 0.24f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFFEF3C7).copy(alpha = 0.26f),
                                        Color.Transparent
                                    ),
                                    start = Offset(x2 - band2, h),
                                    end = Offset(x2 + band2, 0f)
                                )
                            )
                        }
                        SubscriptionTierShine.ULTRA_PRISMATIC -> {
                            // Blue electric wash sweep
                            val bx = primaryProgress * w
                            val bBand = w * 0.42f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF38BDF8).copy(alpha = 0.42f),
                                        Color(0xFF2563EB).copy(alpha = 0.26f),
                                        Color(0xFFBAE6FD).copy(alpha = 0.48f),
                                        Color.Transparent
                                    ),
                                    start = Offset(bx - bBand, 0f),
                                    end = Offset(bx + bBand, h)
                                )
                            )
                            // Counter-flowing radiant gold sweep
                            val gx = secondaryProgress * w
                            val gBand = w * 0.36f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFFBBF24).copy(alpha = 0.40f),
                                        Color(0xFFFDE68A).copy(alpha = 0.52f),
                                        Color(0xFFF59E0B).copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    start = Offset(gx - gBand, h),
                                    end = Offset(gx + gBand, 0f)
                                )
                            )
                            // Bright white specular flash beam
                            val wx = tertiaryProgress * w
                            val wBand = w * 0.22f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.78f),
                                        Color.White.copy(alpha = 0.90f),
                                        Color.Transparent
                                    ),
                                    start = Offset(wx - wBand, 0f),
                                    end = Offset(wx + wBand, h)
                                )
                            )
                            // Extra sparkle glints in blue, gold, and white
                            val pulseA = abs(sin(tertiaryProgress * 3.14159f)).coerceIn(0f, 1f)
                            val pulseB = abs(sin(primaryProgress * 3.14159f)).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color(0xFF38BDF8).copy(alpha = 0.55f * pulseA),
                                radius = h * 0.28f,
                                center = Offset(w * 0.20f, h * 0.22f)
                            )
                            drawCircle(
                                color = Color(0xFFFBBF24).copy(alpha = 0.58f * pulseB),
                                radius = h * 0.26f,
                                center = Offset(w * 0.80f, h * 0.74f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f * pulseA),
                                radius = h * 0.16f,
                                center = Offset(w * 0.62f, h * 0.25f)
                            )
                        }
                        SubscriptionTierShine.OWNER_PRESTIGE -> {
                            val gx = primaryProgress * w
                            val gBand = w * 0.38f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFFFBBF24).copy(alpha = 0.28f),
                                        Color.White.copy(alpha = 0.26f),
                                        Color.Transparent
                                    ),
                                    start = Offset(gx - gBand, 0f),
                                    end = Offset(gx + gBand, h)
                                )
                            )
                            val bx = secondaryProgress * w
                            val bBand = w * 0.30f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF38BDF8).copy(alpha = 0.26f),
                                        Color.Transparent
                                    ),
                                    start = Offset(bx - bBand, h),
                                    end = Offset(bx + bBand, 0f)
                                )
                            )
                        }
                    }

                    drawContent()
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding)
            ) {
                if (customBadgeBase64.isNotBlank()) {
                    EclipseBadgeOrb(size = iconSize + 2.dp, customBadgeBase64 = customBadgeBase64)
                } else if (showLeadingIcon) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = spec.contentDescription,
                        tint = spec.iconTint,
                        modifier = Modifier.size(iconSize)
                    )
                }
                Text(
                    text = textOverride ?: spec.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.6.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
