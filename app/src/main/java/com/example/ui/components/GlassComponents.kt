package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.LauncherIconManager
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.CrimsonSosDeep
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.WhitePure

@Composable
fun EclipseBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = EclipseTheme.palette
    val drift = if (palette.ambientMotionEnabled) {
        val transition = rememberInfiniteTransition(label = "backdrop_ambient")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween((6000 * palette.animationScale).toInt().coerceAtLeast(1800)),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_drift"
        )
        value
    } else {
        0.5f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backdropTop,
                        palette.backdropMid,
                        palette.backdropBottom
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topAlpha = if (palette.isDark) 0.42f else 0.65f
            val bottomAlpha = if (palette.isDark) 0.34f else 0.45f
            val topCenter = Offset(size.width * (0.86f - 0.08f * drift), size.height * (0.08f + 0.04f * drift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.ambientTopGlow.copy(alpha = topAlpha),
                        palette.ambientTopGlow.copy(alpha = topAlpha * 0.32f),
                        Color.Transparent
                    ),
                    center = topCenter,
                    radius = size.minDimension * 0.78f
                ),
                center = topCenter,
                radius = size.minDimension * 0.78f
            )

            val botCenter = Offset(size.width * (0.14f + 0.06f * drift), size.height * 0.88f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.ambientBottomGlow.copy(alpha = bottomAlpha),
                        Color.Transparent
                    ),
                    center = botCenter,
                    radius = size.minDimension * 0.64f
                ),
                center = botCenter,
                radius = size.minDimension * 0.64f
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = EclipseTheme.palette.primary,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = EclipseTheme.palette
    val stiffness = if (palette.animationScale < 0.5f) Spring.StiffnessHigh else Spring.StiffnessMediumLow
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) palette.cardHighlightedColor else palette.cardColor,
        animationSpec = spring(stiffness = stiffness),
        label = "matteBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) accentColor.copy(alpha = 0.36f) else palette.hairline,
        animationSpec = spring(stiffness = stiffness),
        label = "matteBorder"
    )
    val elevation by animateDpAsState(
        targetValue = if (highlighted) 4.dp else 1.5.dp,
        animationSpec = spring(stiffness = stiffness),
        label = "matteElevation"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bgColor,
        tonalElevation = 0.dp,
        shadowElevation = elevation,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isDark = EclipseTheme.palette.isDark
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = if (isDark) 0.18f else 0.11f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDark) 0.38f else 0.22f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isDark) accentColor.copy(alpha = 0.96f) else accentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SosQuickButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "SOS"
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("emergency_sos_button"),
        shape = RoundedCornerShape(999.dp),
        color = CrimsonSosDeep,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, CrimsonSos.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Sos,
                contentDescription = "Emergency SOS",
                tint = WhitePure,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = WhitePure
            )
        }
    }
}

@Composable
fun SensorSparkline(
    points: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val primary = EclipseTheme.palette.primary
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        if (points.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.45f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val min = points.minOrNull() ?: 0.0
        val max = points.maxOrNull() ?: 1.0
        val range = (max - min).takeIf { it > 0.0001 } ?: 1.0
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val verticalPad = 6.dp.toPx()
        val usableH = (size.height - verticalPad * 2).coerceAtLeast(4f)

        val path = Path()
        val fillPath = Path()
        points.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = ((value - min) / range).toFloat()
            val y = size.height - verticalPad - (normalized * usableH)
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.16f), Color.Transparent)
            )
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        val lastX = (points.size - 1) * stepX
        val lastNorm = (((points.last()) - min) / range).toFloat()
        val lastY = size.height - verticalPad - (lastNorm * usableH)
        drawCircle(
            color = WhitePure,
            radius = 5.5.dp.toPx(),
            center = Offset(lastX, lastY)
        )
        drawCircle(
            color = primary,
            radius = 3.8.dp.toPx(),
            center = Offset(lastX, lastY)
        )
    }
}

@Composable
fun EclipseBadgeOrb(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    customBadgeBase64: String = ""
) {
    val palette = EclipseTheme.palette
    val customBitmap = androidx.compose.runtime.remember(customBadgeBase64) {
        LauncherIconManager.decodeBase64Badge(customBadgeBase64)
    }

    if (customBitmap != null) {
        Image(
            bitmap = customBitmap.asImageBitmap(),
            contentDescription = "Custom EclipseHome Logo",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(2.dp, palette.glow.copy(alpha = 0.85f), CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.primaryDeep, palette.primary, palette.accent)
                    )
                )
                .border(2.dp, WhitePure.copy(alpha = 0.9f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(size * 0.46f)
                    .clip(CircleShape)
                    .background(WhitePure.copy(alpha = 0.92f))
            )
            Box(
                modifier = Modifier
                    .size(size * 0.34f)
                    .offset(x = size * 0.10f, y = -size * 0.08f)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.85f))
            )
        }
    }
}
