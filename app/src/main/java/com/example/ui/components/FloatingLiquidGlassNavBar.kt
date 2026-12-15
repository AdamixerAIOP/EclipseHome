package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EclipseTheme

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
    val springStiffness = if (palette.animationScale < 0.5f) Spring.StiffnessMedium else Spring.StiffnessMediumLow

    Box(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .height(68.dp)
            .drawBehind {
                val baseRadius = size.height / 2f
                val shadowSteps = listOf(
                    Triple(12.dp.toPx(), 6.dp.toPx(), if (palette.isDark) 0.14f else 0.035f),
                    Triple(9.dp.toPx(), 5.dp.toPx(), if (palette.isDark) 0.16f else 0.045f),
                    Triple(6.dp.toPx(), 4.dp.toPx(), if (palette.isDark) 0.18f else 0.055f),
                    Triple(3.5.dp.toPx(), 2.5.dp.toPx(), if (palette.isDark) 0.22f else 0.065f),
                    Triple(1.5.dp.toPx(), 1.5.dp.toPx(), if (palette.isDark) 0.25f else 0.075f)
                )
                shadowSteps.forEach { (spread, yOffset, alpha) ->
                    val radius = baseRadius + spread
                    drawRoundRect(
                        color = shadowBaseColor.copy(alpha = alpha),
                        topLeft = Offset(-spread, -spread * 0.35f + yOffset),
                        size = Size(size.width + spread * 2f, size.height + spread * 1.4f),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                }
            }
            .shadow(
                elevation = 18.dp,
                shape = CircleShape,
                ambientColor = shadowBaseColor.copy(alpha = 0.55f),
                spotColor = shadowBaseColor.copy(alpha = 0.65f)
            )
            .clip(CircleShape)
            .background(
                brush = Brush.verticalGradient(colors = palette.navShellColors)
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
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
                ),
                shape = CircleShape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.12f else 0.52f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.48f
                ),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 5.dp)
        ) {
            val slotWidth = maxWidth / items.size
            val lensOffset by animateDpAsState(
                targetValue = slotWidth * clampedIndex,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = springStiffness
                ),
                label = "liquid_glass_lens_offset"
            )

            // Sliding Liquid Glass Active Lens Pill
            Box(
                modifier = Modifier
                    .offset(x = lensOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .drawBehind {
                        val baseRadius = size.height / 2f
                        val innerSteps = listOf(
                            Triple(4.dp.toPx(), 2.dp.toPx(), 0.06f),
                            Triple(2.dp.toPx(), 1.5.dp.toPx(), 0.08f),
                            Triple(0.8.dp.toPx(), 1.dp.toPx(), 0.09f)
                        )
                        innerSteps.forEach { (spread, yOffset, alpha) ->
                            val radius = baseRadius + spread
                            drawRoundRect(
                                color = palette.primary.copy(alpha = alpha),
                                topLeft = Offset(-spread * 0.6f, -spread * 0.25f + yOffset),
                                size = Size(size.width + spread * 1.2f, size.height + spread * 1.1f),
                                cornerRadius = CornerRadius(radius, radius)
                            )
                        }
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = palette.primary.copy(alpha = 0.45f),
                        spotColor = shadowBaseColor.copy(alpha = 0.50f)
                    )
                    .clip(CircleShape)
                    .background(
                        brush = Brush.verticalGradient(colors = palette.navPillColors)
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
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
                        ),
                        shape = CircleShape
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.glow.copy(alpha = if (palette.isDark) 0.22f else 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.55f),
                            radius = size.maxDimension * 0.62f
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.55f),
                        radius = size.maxDimension * 0.62f
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.88f),
                                Color.White.copy(alpha = if (palette.isDark) 0.04f else 0.15f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.48f
                        ),
                        topLeft = Offset(size.width * 0.08f, 2.dp.toPx()),
                        size = Size(size.width * 0.84f, size.height * 0.38f),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }

            // Tab Buttons Row (5 existing buttons preserved unchanged)
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == clampedIndex
                    val tintColor by animateColorAsState(
                        targetValue = if (isSelected) palette.navSelectedTint else palette.navUnselectedTint,
                        animationSpec = spring(stiffness = springStiffness),
                        label = "nav_item_color_${item.route}"
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.04f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = springStiffness
                        ),
                        label = "nav_item_scale_${item.route}"
                    )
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
                                    scaleX = scale
                                    scaleY = scale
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
