package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme

/**
 * Floating rounded liquid-glass popover matching [FloatingLiquidGlassNavBar]:
 * frosted vertical glass gradient (`navShellColors`), specular top sheen,
 * diagonal rim border, and zero rectangular Material background behind it.
 */
@Composable
fun LiquidGlassPopover(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    popoverWidth: Dp = 320.dp,
    maxHeight: Dp = 520.dp,
    offset: DpOffset = DpOffset(0.dp, 8.dp),
    cornerRadius: Dp = 28.dp,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = EclipseTheme.palette
    val outerShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val shadowBaseColor = if (palette.isDark) Color(0xFF000000) else Color(0xFF1F2A44)
    val shadowAmbientColor = remember(shadowBaseColor) { shadowBaseColor.copy(alpha = 0.44f) }
    val shadowSpotColor = remember(shadowBaseColor) { shadowBaseColor.copy(alpha = 0.54f) }
    val shellBorderBrush = remember(palette.isDark, palette.hairline) {
        Brush.linearGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.26f),
                    palette.hairline.copy(alpha = 0.90f),
                    Color.White.copy(alpha = 0.10f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    palette.hairline.copy(alpha = 0.88f),
                    Color.White.copy(alpha = 0.78f)
                )
            }
        )
    }
    // Slight frost lift over the nav bar gradient so text stays ultra-legible over chat messages.
    val shellFillBrush = remember(palette.navShellColors, palette.isDark) {
        val fillColors = palette.navShellColors.map { c ->
            val targetAlpha = if (palette.isDark) maxOf(c.alpha, 0.92f) else maxOf(c.alpha, 0.95f)
            c.copy(alpha = targetAlpha)
        }
        Brush.verticalGradient(colors = fillColors)
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = outerShape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        scrollState = rememberScrollState()
    ) {
        Box(
            modifier = modifier
                .width(popoverWidth)
                .heightIn(max = maxHeight)
                .shadow(
                    elevation = 12.dp,
                    shape = outerShape,
                    ambientColor = shadowAmbientColor,
                    spotColor = shadowSpotColor
                )
                .clip(outerShape)
                .background(brush = shellFillBrush)
                .border(width = 1.dp, brush = shellBorderBrush, shape = outerShape)
                .drawWithCache {
                    val cr = cornerRadius.toPx()
                    val sheenBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (palette.isDark) 0.13f else 0.52f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = (size.height * 0.28f).coerceAtLeast(1f)
                    )
                    val radiusObj = CornerRadius(cr, cr)
                    onDrawBehind {
                        drawRoundRect(brush = sheenBrush, cornerRadius = radiusObj)
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                content = content
            )
        }
    }
}

/**
 * Rounded row inside [LiquidGlassPopover] featuring the golden liquid-glass active
 * pill highlight (`navPillColors` + soft glow + specular top sheen) when [selected] is true.
 */
@Composable
fun LiquidGlassMenuRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val palette = EclipseTheme.palette
    val rowShape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pillBorderBrush = remember(palette.isDark, palette.glow, palette.primary) {
        Brush.linearGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    palette.glow.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.16f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    palette.primary.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.86f)
                )
            }
        )
    }

    val selectedVisualModifier = if (selected) {
        Modifier
            .background(brush = Brush.verticalGradient(colors = palette.navPillColors))
            .border(width = 1.1.dp, brush = pillBorderBrush, shape = rowShape)
            .drawWithCache {
                val glowRadius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                val glowCenter = Offset(size.width * 0.5f, size.height * 0.55f)
                val radialGlow = Brush.radialGradient(
                    colors = listOf(
                        palette.glow.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                )
                val specularBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.20f else 0.80f),
                        Color.White.copy(alpha = if (palette.isDark) 0.03f else 0.12f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = (size.height * 0.45f).coerceAtLeast(1f)
                )
                val topSpecOffset = Offset(size.width * 0.06f, 2.dp.toPx())
                val topSpecSize = Size(size.width * 0.88f, (size.height * 0.36f).coerceAtLeast(1f))
                val cr = cornerRadius.toPx()
                val corner = CornerRadius(cr, cr)
                onDrawBehind {
                    drawCircle(brush = radialGlow, center = glowCenter, radius = glowRadius)
                    drawRoundRect(
                        brush = specularBrush,
                        topLeft = topSpecOffset,
                        size = topSpecSize,
                        cornerRadius = corner
                    )
                }
            }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(rowShape)
            .then(selectedVisualModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingContent != null) {
            leadingContent()
            Spacer(modifier = Modifier.width(10.dp))
        }
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
        }
    }
}
