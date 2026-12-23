package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme

data class FloatingNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun FloatingLiquidGlassNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val clampedIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val palette = EclipseTheme.palette
    val shadowBaseColor = if (palette.isDark) Color.Black else palette.inkPrimary
    val springStiffness = if (palette.animationScale < 0.5f) Spring.StiffnessHigh else Spring.StiffnessMedium

    val shellBorderBrush = remember(palette.isDark, palette.hairline) {
        Brush.linearGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.24f),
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
    val pillBorderBrush = remember(palette.isDark, palette.glow, palette.primary) {
        Brush.linearGradient(
            colors = if (palette.isDark) {
                listOf(
                    Color.White.copy(alpha = 0.34f),
                    palette.glow.copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.16f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    palette.primary.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.86f)
                )
            }
        )
    }

    Box(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .height(68.dp)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = shadowBaseColor.copy(alpha = 0.45f),
                spotColor = shadowBaseColor.copy(alpha = 0.55f)
            )
            .clip(CircleShape)
            .background(brush = Brush.verticalGradient(colors = palette.navShellColors))
            .border(width = 1.dp, brush = shellBorderBrush, shape = CircleShape)
            .drawWithCache {
                val sheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.50f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.48f
                )
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                onDrawBehind {
                    drawRoundRect(brush = sheenBrush, cornerRadius = corner)
                }
            }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 5.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
            // Keep animated state read strictly in graphicsLayer (GPU translation, zero relayout!)
            val lensOffsetPxState = animateFloatAsState(
                targetValue = slotWidthPx * clampedIndex,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = springStiffness
                ),
                label = "liquid_glass_lens_tx"
            )

            // Sliding Liquid Glass Active Lens Pill
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = lensOffsetPxState.value }
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(brush = Brush.verticalGradient(colors = palette.navPillColors))
                    .border(width = 1.2.dp, brush = pillBorderBrush, shape = CircleShape)
                    .drawWithCache {
                        val glowRadius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
                        val glowCenter = Offset(size.width * 0.5f, size.height * 0.55f)
                        val radialGlow = Brush.radialGradient(
                            colors = listOf(
                                palette.glow.copy(alpha = if (palette.isDark) 0.22f else 0.12f),
                                Color.Transparent
                            ),
                            center = glowCenter,
                            radius = glowRadius
                        )
                        val specularBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.85f),
                                Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.14f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.48f
                        )
                        val topSpecOffset = Offset(size.width * 0.08f, 2.dp.toPx())
                        val topSpecSize = Size(size.width * 0.84f, size.height * 0.38f)
                        val corner = CornerRadius(size.height / 2f, size.height / 2f)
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
            )

            // Tab Buttons Row (5 existing buttons preserved unchanged)
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == clampedIndex
                    val tintColor = if (isSelected) palette.navSelectedTint else palette.navUnselectedTint
                    val interactionSource = remember(item.route) { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = palette.primary),
                                role = Role.Tab,
                                onClick = { onSelectIndex(index) }
                            )
                            .testTag(item.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = tintColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    val s = if (isSelected) 1.04f else 1f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp
                            ),
                            color = tintColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
