package com.adamixeraiop.android.eclipsehome.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleAmberGlow
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleAmberMid
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleAmberStart
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleControlFill
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleCyanTint
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleDeepBg
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleGlassBottom
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleGlassTop
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleMidBg
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleMutedText
import com.adamixeraiop.android.eclipsehome.ui.theme.OfflineBubbleVioletTint
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class FloatingBubbleSpec(
    val xFraction: Float,
    val startYFraction: Float,
    val radiusFraction: Float,
    val driftAmpFraction: Float,
    val speedMultiplier: Float,
    val phaseOffset: Float,
    val isAmberAccent: Boolean
)

private val OFFLINE_BUBBLE_SPECS = listOf(
    FloatingBubbleSpec(0.10f, 0.14f, 0.23f, 0.030f, 1.0f, 0.00f, isAmberAccent = false),
    FloatingBubbleSpec(0.88f, 0.22f, 0.27f, 0.035f, 1.0f, 0.21f, isAmberAccent = true),
    FloatingBubbleSpec(0.24f, 0.78f, 0.21f, 0.025f, 1.0f, 0.43f, isAmberAccent = true),
    FloatingBubbleSpec(0.84f, 0.80f, 0.24f, 0.028f, 1.0f, 0.65f, isAmberAccent = false),
    FloatingBubbleSpec(0.06f, 0.50f, 0.09f, 0.022f, 2.0f, 0.12f, isAmberAccent = false),
    FloatingBubbleSpec(0.92f, 0.52f, 0.08f, 0.020f, 2.0f, 0.55f, isAmberAccent = true),
    FloatingBubbleSpec(0.46f, 0.08f, 0.07f, 0.024f, 2.0f, 0.34f, isAmberAccent = false),
    FloatingBubbleSpec(0.62f, 0.90f, 0.11f, 0.018f, 1.0f, 0.78f, isAmberAccent = false),
    FloatingBubbleSpec(0.32f, 0.34f, 0.045f, 0.015f, 3.0f, 0.19f, isAmberAccent = true),
    FloatingBubbleSpec(0.73f, 0.40f, 0.038f, 0.016f, 3.0f, 0.61f, isAmberAccent = false),
    FloatingBubbleSpec(0.16f, 0.64f, 0.032f, 0.014f, 3.0f, 0.82f, isAmberAccent = false),
    FloatingBubbleSpec(0.88f, 0.68f, 0.036f, 0.012f, 3.0f, 0.40f, isAmberAccent = true)
)

@Composable
fun OfflineAiBubbleOverlay(
    onRetry: () -> Unit,
    onDismissToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    BackHandler(enabled = true) {
        onDismissToHome()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "offline_bubbles")
    val bubblePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_phase"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amber_glow_pulse"
    )

    val cardShape = remember { RoundedCornerShape(30.dp) }
    val btnShape = remember { RoundedCornerShape(14.dp) }
    val blockerInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        OfflineBubbleDeepBg.copy(alpha = 0.94f),
                        OfflineBubbleMidBg.copy(alpha = 0.90f),
                        OfflineBubbleDeepBg.copy(alpha = 0.96f)
                    )
                )
            )
            .clickable(
                interactionSource = blockerInteraction,
                indication = null,
                onClick = {}
            )
            .testTag("offline_ai_bubble_overlay")
    ) {
        // 60fps procedural iridescent floating bubbles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = minOf(w, h)

            // Soft ambient nebula washes behind bubbles
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        OfflineBubbleAmberGlow.copy(alpha = 0.14f * glowPulse),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.36f),
                    radius = minDim * 0.72f
                ),
                radius = minDim * 0.72f,
                center = Offset(w * 0.50f, h * 0.36f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        OfflineBubbleCyanTint.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.25f),
                    radius = minDim * 0.60f
                ),
                radius = minDim * 0.60f,
                center = Offset(w * 0.18f, h * 0.25f)
            )

            OFFLINE_BUBBLE_SPECS.forEach { spec ->
                drawIridescentBubble(
                    spec = spec,
                    phase = bubblePhase,
                    canvasW = w,
                    canvasH = h,
                    minDim = minDim,
                    glowPulse = glowPulse
                )
            }
        }

        // Centered liquid-glass modal card
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .clip(cardShape)
                    .drawWithCache {
                        val baseFill = Brush.verticalGradient(
                            colors = listOf(
                                OfflineBubbleGlassTop.copy(alpha = 0.80f),
                                OfflineBubbleGlassBottom.copy(alpha = 0.86f)
                            )
                        )
                        val rimBrush = Brush.linearGradient(
                            colors = listOf(
                                WhitePure.copy(alpha = 0.52f),
                                OfflineBubbleAmberGlow.copy(alpha = 0.34f),
                                OfflineBubbleCyanTint.copy(alpha = 0.26f),
                                OfflineBubbleAmberStart.copy(alpha = 0.48f),
                                WhitePure.copy(alpha = 0.24f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                        val topCornerSheen = Brush.radialGradient(
                            colors = listOf(
                                WhitePure.copy(alpha = 0.22f),
                                OfflineBubbleAmberGlow.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.18f, size.height * 0.08f),
                            radius = size.width * 0.65f
                        )
                        val bottomRightCaustic = Brush.radialGradient(
                            colors = listOf(
                                OfflineBubbleAmberStart.copy(alpha = 0.20f),
                                OfflineBubbleVioletTint.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.85f, size.height * 0.92f),
                            radius = size.width * 0.60f
                        )
                        val strokePx = 1.6.dp.toPx()
                        val cornerPx = 30.dp.toPx()
                        onDrawBehind {
                            drawRoundRect(
                                brush = baseFill,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            drawRoundRect(
                                brush = topCornerSheen,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            drawRoundRect(
                                brush = bottomRightCaustic,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                            // Internal liquid edge highlight ribbon on top-left and bottom-right
                            drawRoundRect(
                                brush = rimBrush,
                                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                style = Stroke(width = strokePx)
                            )
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 28.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlowingAmberOfflineEmblem(
                        glowPulse = glowPulse,
                        modifier = Modifier.size(126.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "No Internet Connection",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = WhitePure,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "AI is currently unavailable",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = OfflineBubbleMutedText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "AI models require an active internet connection to process AI requests. Please check your network settings and try again.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 21.sp
                        ),
                        color = OfflineBubbleMutedText.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(26.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(btnShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            OfflineBubbleAmberStart,
                                            OfflineBubbleAmberMid
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = OfflineBubbleAmberGlow.copy(alpha = 0.75f),
                                    shape = btnShape
                                )
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 22.dp, vertical = 12.dp)
                                .testTag("offline_ai_retry_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = WhitePure
                            )
                        }

                        Text(
                            text = "or",
                            style = MaterialTheme.typography.bodySmall,
                            color = OfflineBubbleMutedText.copy(alpha = 0.78f),
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(btnShape)
                                .background(OfflineBubbleControlFill.copy(alpha = 0.88f))
                                .border(
                                    width = 1.dp,
                                    color = WhitePure.copy(alpha = 0.24f),
                                    shape = btnShape
                                )
                                .clickable { openNetworkSettings(context) }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("offline_ai_check_connection_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Check Connection",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = WhitePure,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = onDismissToHome,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("offline_ai_dismiss_btn")
                    ) {
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = OfflineBubbleMutedText.copy(alpha = 0.90f)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawIridescentBubble(
    spec: FloatingBubbleSpec,
    phase: Float,
    canvasW: Float,
    canvasH: Float,
    minDim: Float,
    glowPulse: Float
) {
    val angle = (phase * spec.speedMultiplier + spec.phaseOffset) * 2.0 * PI
    val x = canvasW * (spec.xFraction + sin(angle).toFloat() * spec.driftAmpFraction)
    val y = canvasH * (spec.startYFraction + cos(angle * 0.5).toFloat() * spec.driftAmpFraction * 1.4f)
    val r = minDim * spec.radiusFraction
    val center = Offset(x, y)

    val rimPrimary = if (spec.isAmberAccent) OfflineBubbleAmberGlow else OfflineBubbleCyanTint
    val rimSecondary = if (spec.isAmberAccent) OfflineBubbleVioletTint else OfflineBubbleAmberStart

    // Translucent body wash
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                rimPrimary.copy(alpha = 0.05f),
                rimSecondary.copy(alpha = 0.14f * glowPulse),
                WhitePure.copy(alpha = 0.22f)
            ),
            center = Offset(x - r * 0.16f, y - r * 0.18f),
            radius = r * 1.05f
        ),
        radius = r,
        center = center
    )

    // Thin iridescent glass rim
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                WhitePure.copy(alpha = 0.45f),
                rimPrimary.copy(alpha = 0.36f),
                Color.Transparent,
                rimSecondary.copy(alpha = 0.34f)
            ),
            start = Offset(x - r, y - r),
            end = Offset(x + r, y + r)
        ),
        radius = r,
        center = center,
        style = Stroke(width = (r * 0.032f).coerceIn(1.2f, 3.6f))
    )

    // Glossy specular crescent highlight
    val specCenter = Offset(x - r * 0.32f, y - r * 0.34f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                WhitePure.copy(alpha = 0.52f),
                Color.Transparent
            ),
            center = specCenter,
            radius = r * 0.30f
        ),
        radius = r * 0.30f,
        center = specCenter
    )
    drawArc(
        color = rimPrimary.copy(alpha = 0.30f),
        startAngle = 205f,
        sweepAngle = 55f,
        useCenter = false,
        topLeft = Offset(x - r * 0.80f, y - r * 0.80f),
        size = Size(r * 1.60f, r * 1.60f),
        style = Stroke(width = (r * 0.04f).coerceIn(1.4f, 4.0f), cap = StrokeCap.Round)
    )
}

@Composable
private fun GlowingAmberOfflineEmblem(
    glowPulse: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.46f
        val topY = h * 0.14f
        val bottomY = h * 0.84f
        val halfBase = w * 0.38f

        // Warm outer corona glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    OfflineBubbleAmberStart.copy(alpha = 0.30f * glowPulse),
                    OfflineBubbleAmberMid.copy(alpha = 0.10f * glowPulse),
                    Color.Transparent
                ),
                center = Offset(w * 0.50f, h * 0.54f),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(w * 0.50f, h * 0.54f)
        )

        val triPath = Path().apply {
            moveTo(cx, topY)
            lineTo(cx + halfBase, bottomY)
            lineTo(cx - halfBase, bottomY)
            close()
        }

        // Soft glowing amber tube halo
        drawPath(
            path = triPath,
            color = OfflineBubbleAmberStart.copy(alpha = 0.28f * glowPulse),
            style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = triPath,
            color = OfflineBubbleAmberGlow.copy(alpha = 0.85f),
            style = Stroke(width = w * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = triPath,
            color = WhitePure.copy(alpha = 0.92f),
            style = Stroke(width = w * 0.018f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Exclamation mark inside triangle
        drawLine(
            color = OfflineBubbleAmberGlow.copy(alpha = 0.92f),
            start = Offset(cx, h * 0.34f),
            end = Offset(cx, h * 0.59f),
            strokeWidth = w * 0.056f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = WhitePure.copy(alpha = 0.90f),
            start = Offset(cx, h * 0.35f),
            end = Offset(cx, h * 0.58f),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = OfflineBubbleAmberGlow.copy(alpha = 0.95f),
            radius = w * 0.032f,
            center = Offset(cx, h * 0.70f)
        )

        // Subtle slashed Wi-Fi emblem in bottom-right corner
        val wifiCenter = Offset(w * 0.76f, h * 0.78f)
        drawCircle(
            color = OfflineBubbleDeepBg.copy(alpha = 0.86f),
            radius = w * 0.18f,
            center = Offset(w * 0.76f, h * 0.70f)
        )
        rotate(degrees = 20f, pivot = wifiCenter) {
            listOf(0.28f, 0.20f, 0.12f).forEach { rFrac ->
                val arcR = w * rFrac
                drawArc(
                    color = OfflineBubbleAmberGlow.copy(alpha = 0.90f),
                    startAngle = 228f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(wifiCenter.x - arcR, wifiCenter.y - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = w * 0.026f, cap = StrokeCap.Round)
                )
            }
            drawCircle(
                color = OfflineBubbleAmberGlow,
                radius = w * 0.024f,
                center = Offset(wifiCenter.x, wifiCenter.y - w * 0.03f)
            )
        }
        drawLine(
            color = OfflineBubbleAmberGlow.copy(alpha = 0.95f),
            start = Offset(w * 0.62f, h * 0.56f),
            end = Offset(w * 0.90f, h * 0.82f),
            strokeWidth = w * 0.032f,
            cap = StrokeCap.Round
        )
    }
}

private fun openNetworkSettings(context: Context) {
    val wirelessIntent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(wirelessIntent)
    } catch (_: ActivityNotFoundException) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    } catch (_: SecurityException) {
        // Gracefully ignore restricted settings intents
    }
}
