package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.HighRiskActionSummary
import com.adamixeraiop.android.eclipsehome.core.PinnedAiPrompt
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

/**
 * Compact model pill shown inside the Eclipse AI chat bar when Eclipse AI 4.9 Energy is active.
 */
@Composable
fun EnergyModelBadgePill(
    ecoLocalEnabled: Boolean,
    onOpenEnergyDashboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = EmeraldSafe.copy(alpha = 0.16f),
        modifier = modifier
            .border(1.dp, EmeraldSafe.copy(alpha = 0.55f), CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onOpenEnergyDashboard)
            .testTag("chat_energy_model_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Eco,
                contentDescription = "4.9 Energy profile active",
                tint = EmeraldSafe,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (ecoLocalEnabled) "4.9 Energy • Eco" else "4.9 Energy",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldSafe,
                maxLines = 1
            )
        }
    }
}

/**
 * Horizontal strip of user-saved tappable Eclipse AI prompt buttons.
 */
@Composable
fun PinnedPromptsStrip(
    prompts: List<PinnedAiPrompt>,
    onRunPrompt: (PinnedAiPrompt) -> Unit,
    onManagePrompts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("pinned_prompts_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        prompts.forEach { prompt ->
            val icon = when (prompt.iconKey) {
                "lock" -> Icons.Rounded.Lock
                "light_off" -> Icons.Rounded.Lightbulb
                "map" -> Icons.Rounded.Map
                "energy" -> Icons.Rounded.Eco
                else -> Icons.Rounded.Bolt
            }
            val accent = if (prompt.isHighRisk) AmberWarning else palette.primary
            Surface(
                shape = CircleShape,
                color = palette.cardColor.copy(alpha = 0.9f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .border(1.dp, accent.copy(alpha = 0.38f), CircleShape)
                    .clip(CircleShape)
                    .clickable { onRunPrompt(prompt) }
                    .testTag("pinned_prompt_btn_${prompt.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = prompt.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Surface(
            shape = CircleShape,
            color = palette.primary.copy(alpha = 0.14f),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .border(1.dp, palette.primary.copy(alpha = 0.42f), CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onManagePrompts)
                .testTag("pinned_prompts_manage_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "Manage saved prompts", tint = palette.primary, modifier = Modifier.size(16.dp))
                Text("Pins", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.primary)
            }
        }
    }
}

@Composable
fun ManagePinnedPromptsDialog(
    prompts: List<PinnedAiPrompt>,
    confirmHighRiskEnabled: Boolean,
    onToggleConfirmHighRisk: (Boolean) -> Unit,
    onAddPrompt: (title: String, promptText: String) -> Unit,
    onRemovePrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    var newTitle by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = palette.primary) },
        title = {
            Text(
                text = "Saved Prompt Buttons",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardColor.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Confirm before executing",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Asks before locks, unlocks & Device Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                    Switch(
                        checked = confirmHighRiskEnabled,
                        onCheckedChange = onToggleConfirmHighRisk,
                        modifier = Modifier.testTag("safety_confirm_toggle_dialog")
                    )
                }

                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Button label") },
                    placeholder = { Text("Good night") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pinned_prompt_title_input")
                )
                OutlinedTextField(
                    value = newText,
                    onValueChange = { newText = it },
                    label = { Text("AI prompt to run") },
                    placeholder = { Text("Turn off all living room lights and lock doors") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("pinned_prompt_text_input")
                )
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newText.isNotBlank()) {
                            onAddPrompt(newTitle, newText)
                            newTitle = ""
                            newText = ""
                        }
                    },
                    enabled = newTitle.isNotBlank() && newText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pinned_prompt_add_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Prompt Button")
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(prompts, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.cardColor.copy(alpha = 0.55f))
                                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary)
                                Text(p.promptText, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onRemovePrompt(p.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${p.title}", tint = palette.inkSecondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Done")
            }
        },
        modifier = Modifier.testTag("manage_pinned_prompts_dialog")
    )
}

@Composable
fun HighRiskActionConfirmDialog(
    summary: HighRiskActionSummary,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = EclipseTheme.palette
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Safety confirmation",
                tint = CrimsonSos,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = summary.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Text(
                text = summary.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonSos, contentColor = WhitePure),
                modifier = Modifier.heightIn(min = 48.dp).testTag("high_risk_confirm_btn")
            ) {
                Text(summary.actionLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp).testTag("high_risk_cancel_btn")) {
                Text("Cancel", color = palette.inkSecondary)
            }
        },
        modifier = Modifier.testTag("high_risk_confirm_dialog")
    )
}
