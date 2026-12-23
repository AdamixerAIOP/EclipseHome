package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.data.model.AiPlanBlueprintPayload
import com.adamixeraiop.android.eclipsehome.data.model.AiPlanQuestionsPayload
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiPlanQuestionsCard(
    payload: AiPlanQuestionsPayload,
    enabled: Boolean,
    onSubmitAnswers: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val selected = remember(payload) { mutableStateMapOf<Int, String>() }
    var extraNote by remember(payload) { mutableStateOf("") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_plan_questions_card"),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = palette.glow,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Plan Mode • Quick Questions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
            }

            payload.questions.forEachIndexed { qIdx, item ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${qIdx + 1}. ${item.question}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item.options.forEach { option ->
                            val isSelected = selected[qIdx] == option
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) palette.geminiBlueAction.copy(alpha = 0.24f) else palette.cardHighlightedColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) palette.geminiBlueAction else palette.hairline
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable(enabled = enabled) {
                                        selected[qIdx] = option
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) palette.glow else palette.inkPrimary,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = extraNote,
                onValueChange = { extraNote = it },
                enabled = enabled,
                label = { Text("Extra details or preferences (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_plan_extra_note_input"),
                shape = RoundedCornerShape(14.dp),
                singleLine = false,
                maxLines = 3
            )

            val canSubmit = enabled && (selected.isNotEmpty() || extraNote.isNotBlank())
            Button(
                onClick = {
                    val formatted = buildString {
                        append("Here are my answers for your plan:\n")
                        payload.questions.forEachIndexed { idx, item ->
                            val ans = selected[idx]
                            if (!ans.isNullOrBlank()) {
                                append("- ").append(item.question).append(" -> ").append(ans).append("\n")
                            }
                        }
                        if (extraNote.isNotBlank()) {
                            append("- Additional notes: ").append(extraNote.trim()).append("\n")
                        }
                        append("\nNow present a clear step-by-step plan for me to approve.")
                    }
                    onSubmitAnswers(formatted)
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ai_plan_submit_answers_btn")
            ) {
                Text("Submit Answers & Build Plan", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun AiPlanBlueprintCard(
    blueprint: AiPlanBlueprintPayload,
    enabled: Boolean,
    onApproveAndExecute: () -> Unit,
    onRevise: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val clipboard = LocalClipboardManager.current
    var copied by remember(blueprint) { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_plan_blueprint_card"),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Assignment,
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = blueprint.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(blueprint.toMarkdown()))
                        copied = true
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy plan",
                        tint = if (copied) EmeraldSafe else palette.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        color = if (copied) EmeraldSafe else palette.inkSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (blueprint.summary.isNotBlank()) {
                Text(
                    text = blueprint.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }

            blueprint.steps.forEachIndexed { idx, step ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardHighlightedColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.glow
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            if (step.detail.isNotBlank()) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (blueprint.risksOrNotes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Notes",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkSecondary
                    )
                    blueprint.risksOrNotes.forEach { note ->
                        Text(
                            text = "• $note",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRevise,
                    enabled = enabled,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_plan_revise_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Revise", color = palette.inkPrimary)
                }
                Button(
                    onClick = onApproveAndExecute,
                    enabled = enabled,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_plan_approve_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Approve & Run", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
