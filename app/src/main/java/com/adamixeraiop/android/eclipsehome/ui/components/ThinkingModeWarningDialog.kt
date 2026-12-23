package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel

/**
 * Determines whether switching to [targetLevel] on [activeModel] should display the
 * Max (×3) or Ultra (×5) confirmation warning dialog.
 */
fun shouldShowThinkingWarning(
    targetLevel: EclipseThinkingLevel,
    currentLevel: EclipseThinkingLevel,
    activeModel: EclipseAiModel,
    isWarningDismissed: Boolean
): Boolean {
    if (targetLevel != EclipseThinkingLevel.MAX && targetLevel != EclipseThinkingLevel.ULTRA) return false
    if (targetLevel == currentLevel) return false
    if (activeModel == EclipseAiModel.CARBON) return false
    return !isWarningDismissed
}

private data class ThinkingWarningVisualSpec(
    val cardTopColor: Color,
    val cardBottomColor: Color,
    val cardBorderColor: Color,
    val accentColor: Color,
    val badgeBgColor: Color,
    val badgeBorderColor: Color,
    val badgeText: String,
    val title: String,
    val description: String,
    val heroText: String,
    val heroSubLabel: String?,
    val heroBgColor: Color,
    val heroBorderColor: Color,
    val bullets: List<String>,
    val enableButtonLabel: String,
    val enableButtonTextColor: Color,
    val cancelBorderColor: Color
)

private fun visualSpecFor(level: EclipseThinkingLevel): ThinkingWarningVisualSpec =
    if (level == EclipseThinkingLevel.ULTRA) {
        ThinkingWarningVisualSpec(
            cardTopColor = Color(0xFF3E1618),
            cardBottomColor = Color(0xFF280D0F),
            cardBorderColor = Color(0xFFB63F42).copy(alpha = 0.65f),
            accentColor = Color(0xFFF45B5B),
            badgeBgColor = Color(0xFF5A1D20).copy(alpha = 0.85f),
            badgeBorderColor = Color(0xFFDE5252).copy(alpha = 0.72f),
            badgeText = "×5 TOKENS",
            title = "Entering Ultra Mode",
            description = "Warning: Ultra mode enables maximum deep reasoning and ultra-scale context, but consumes 5× tokens compared to Standard mode.",
            heroText = "×5",
            heroSubLabel = "5× TOKEN MULTIPLIER",
            heroBgColor = Color(0xFF4D181B).copy(alpha = 0.72f),
            heroBorderColor = Color(0xFFF25555).copy(alpha = 0.85f),
            bullets = listOf(
                "5× token cost per prompt / generation",
                "High-speed consumption of remaining balance",
                "Recommended for ultra-complex reasoning only",
                "Extreme processing power and extended context"
            ),
            enableButtonLabel = "Enable Ultra (5× tokens)",
            enableButtonTextColor = Color.White,
            cancelBorderColor = Color(0xFF9E5A5C).copy(alpha = 0.65f)
        )
    } else {
        ThinkingWarningVisualSpec(
            cardTopColor = Color(0xFF1D2430),
            cardBottomColor = Color(0xFF131922),
            cardBorderColor = Color(0xFF525D70).copy(alpha = 0.55f),
            accentColor = Color(0xFFFFA726),
            badgeBgColor = Color(0xFF3C2E14).copy(alpha = 0.88f),
            badgeBorderColor = Color(0xFFC98A28).copy(alpha = 0.75f),
            badgeText = "×3 TOKENS",
            title = "Entering Max Mode",
            description = "You are now selecting Max level thinking, which uses 3× token usage. Click Enable Max to continue, or Cancel to keep your current level.",
            heroText = "×3",
            heroSubLabel = null,
            heroBgColor = Color(0xFF3A3122).copy(alpha = 0.85f),
            heroBorderColor = Color(0xFFE0A43B).copy(alpha = 0.78f),
            bullets = listOf(
                "3× token cost per prompt / generation",
                "Fast consumption of remaining balance",
                "Designed for complex tasks & deep analysis"
            ),
            enableButtonLabel = "Enable Max (3× tokens)",
            enableButtonTextColor = Color(0xFF15181E),
            cancelBorderColor = Color(0xFF5A6577).copy(alpha = 0.75f)
        )
    }

/**
 * Large centered confirmation dialog displayed when switching to **Max (×3)** or **Ultra (×5)**
 * thinking mode on a metered AI model. Matches the dark slate/amber Max and deep burgundy/crimson
 * Ultra reference designs with an independent "Don't show this warning again" checkbox.
 */
@Composable
fun ThinkingModeWarningDialog(
    level: EclipseThinkingLevel,
    onCancel: () -> Unit,
    onConfirm: (dontShowAgain: Boolean) -> Unit
) {
    val spec = remember(level) { visualSpecFor(level) }
    var dontShowAgain by remember(level) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onCancel
                )
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, spec.cardBorderColor),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("thinking_warning_dialog")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(spec.cardTopColor, spec.cardBottomColor)
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        spec.accentColor.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                                    radius = size.maxDimension * 0.55f
                                ),
                                radius = size.maxDimension * 0.55f,
                                center = Offset(size.width * 0.5f, size.height * 0.12f)
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = if (level == EclipseThinkingLevel.ULTRA) {
                                "Ultra mode warning"
                            } else {
                                "Max mode warning"
                            },
                            tint = spec.accentColor,
                            modifier = Modifier.size(34.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = spec.badgeBgColor,
                            border = BorderStroke(1.dp, spec.badgeBorderColor),
                            modifier = Modifier.testTag("thinking_warning_badge")
                        ) {
                            Text(
                                text = spec.badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = spec.accentColor,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = spec.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = spec.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.84f),
                            textAlign = TextAlign.Center,
                            lineHeight = 21.sp
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        // Prominent framed multiplier hero box
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = spec.heroBgColor,
                            border = BorderStroke(1.5.dp, spec.heroBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("thinking_warning_hero")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = if (spec.heroSubLabel != null) 20.dp else 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = spec.heroText,
                                    fontSize = 46.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = spec.accentColor,
                                    lineHeight = 48.sp
                                )
                                if (spec.heroSubLabel != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = spec.heroSubLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.0.sp,
                                        color = spec.accentColor.copy(alpha = 0.90f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            spec.bullets.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(spec.accentColor)
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // "Don't show this warning again" row with full 48.dp touch target
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { dontShowAgain = !dontShowAgain }
                                .padding(horizontal = 2.dp)
                                .testTag("thinking_warning_dont_show_checkbox"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = dontShowAgain,
                                onCheckedChange = { dontShowAgain = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = spec.accentColor,
                                    uncheckedColor = Color.White.copy(alpha = 0.45f),
                                    checkmarkColor = spec.enableButtonTextColor
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Don't show this warning again",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancel,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, spec.cancelBorderColor),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("thinking_warning_cancel_button")
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = { onConfirm(dontShowAgain) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = spec.accentColor,
                                    contentColor = spec.enableButtonTextColor
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 48.dp)
                                    .testTag("thinking_warning_enable_button")
                            ) {
                                Text(
                                    text = spec.enableButtonLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
