package com.adamixeraiop.android.eclipsehome.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.ui.screens.AiModelLogoAvatar
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme

@Composable
fun NewModelAnnouncementDialog(
    model: EclipseAiModel,
    onTryIt: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val tierBadge = when (model.minimumTier) {
        EclipseTier.PREMIUM_FULL -> "Full Premium"
        EclipseTier.PREMIUM_LITE -> "Premium-Lite+"
        EclipseTier.FREE -> "Free for Everyone"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .testTag("new_model_announcement_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = palette.sheetSurface,
            border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.35f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.geminiBlueAction.copy(alpha = 0.14f),
                                palette.sheetSurface
                            )
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.geminiBlueAction.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.45f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "NEW MODEL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.glow
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Box(contentAlignment = Alignment.Center) {
                    AiModelLogoAvatar(
                        model = model,
                        size = 84.dp,
                        showBorder = true
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Check out our new model, meet ${model.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = model.effectiveSubtitle(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Text(
                            text = tierBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.glow,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Text(
                            text = model.effectiveCapacityBadge(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onTryIt,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("new_model_try_it_btn")
                ) {
                    Text(
                        text = "Try It",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("new_model_dismiss_btn")
                ) {
                    Text(
                        text = "Dismiss",
                        color = palette.inkSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
