package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.SamsungTvKey
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.launch

enum class RoutineAiMode(val label: String, val placeholder: String) {
    FULL_ROUTINE(
        "Full Routine",
        "e.g. Weekdays at 7:00 AM when Home, turn kitchen lights on 80%, announce good morning, and disarm security"
    ),
    CONDITIONS(
        "Conditions",
        "e.g. When it's raining at 6:30 PM or when everyone leaves home"
    ),
    ACTIONS(
        "Actions",
        "e.g. Dim living lights to 20%, wait 30 seconds, lock doors, and notify members"
    )
}

fun formatAiConditionLabel(cond: RoutineCondition): String = when (cond) {
    is RoutineCondition.ManuallyRun -> "Manually run"
    is RoutineCondition.TimeSchedule -> "At ${cond.formattedTime()} (${if (cond.daysOfWeek.size == 7) "Every day" else "${cond.daysOfWeek.size} days/wk"})"
    is RoutineCondition.DeviceStatus -> "${cond.deviceName}: ${if (cond.expectedPowerOn) "ON" else "OFF"}${cond.thresholdValue?.let { " ($it)" } ?: ""}"
    is RoutineCondition.MemberLocation -> if (cond.presence == MemberPresenceTrigger.LEAVE_HOME) "When member leaves home" else "When member arrives home"
    is RoutineCondition.LocationModeTrigger -> "Location mode: ${cond.mode.name.lowercase().replaceFirstChar { it.uppercase() }}"
    is RoutineCondition.WeatherTrigger -> "Weather: ${cond.condition.name.lowercase().replaceFirstChar { it.uppercase() }}"
    is RoutineCondition.SecurityModeTrigger -> "Security: ${cond.mode.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}"
}

fun formatAiActionLabel(act: RoutineAction): String = when (act) {
    is RoutineAction.ControlDevice -> {
        val actionDesc = when {
            act.tvAppName.isNotBlank() || act.tvAppId.isNotBlank() -> "Launch ${act.tvAppName.ifBlank { act.tvAppId }}"
            act.tvKey.isNotBlank() -> SamsungTvKey.fromRawOrLabel(act.tvKey)?.label ?: act.tvKey
            else -> "${if (act.powerOn) "ON" else "OFF"}${if (act.powerOn && act.numericValue != null) " • ${act.numericValue}" else ""}"
        }
        val presetSuffix = if (act.modeOrPreset.isNotBlank()) " • ${act.modeOrPreset}" else ""
        "${act.deviceName}: $actionDesc$presetSuffix"
    }
    is RoutineAction.Delay -> "Wait ${act.formattedDuration()}"
    is RoutineAction.NotifyMembers -> "Notify: \"${act.message}\""
    is RoutineAction.SpeakOnSpeaker -> "Speak: \"${act.message}\""
    is RoutineAction.ConfirmToRun -> "Confirm before running"
    is RoutineAction.ChangeLocationMode -> "Set location: ${when (act.mode) {
        HouseholdLocationMode.PRESENT -> "Home"
        HouseholdLocationMode.AWAY -> "Away"
        HouseholdLocationMode.URGENT -> "Urgent"
    }}"
    is RoutineAction.RunAnotherRoutine -> "Run routine: ${act.targetRoutineName}"
    is RoutineAction.ChangeSecurityMode -> "Set security: ${when (act.mode) {
        HouseholdSecurityMode.ARMED_AWAY -> "Armed Away"
        HouseholdSecurityMode.ARMED_STAY -> "Armed Stay"
        HouseholdSecurityMode.DISARMED -> "Disarmed"
    }}"
}

@Composable
fun RoutineAiConditionsCard(
    isFullPremium: Boolean,
    onGenerate: suspend (String) -> Result<List<RoutineCondition>>,
    onAddSelected: (List<RoutineCondition>) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette
    val modelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
    var prompt by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generated by remember { mutableStateOf<List<RoutineCondition>>(emptyList()) }
    val selectedIds = remember { mutableStateListOf<String>() }

    RoutineCardContainer {
        Column(
            modifier = modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiGeneratorHeader(title = "AI Conditions Generator", modelLabel = modelLabel)
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it; error = null },
                placeholder = { Text(RoutineAiMode.CONDITIONS.placeholder) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("if_ai_prompt_input")
            )
            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val res = onGenerate(prompt.trim())
                        loading = false
                        res.onSuccess { list ->
                            generated = list
                            selectedIds.clear()
                            selectedIds.addAll(list.map { it.id })
                        }.onFailure { error = it.message ?: "Could not generate conditions." }
                    }
                },
                enabled = !loading && prompt.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("if_ai_generate_btn")
            ) {
                if (loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating with $modelLabel…")
                } else {
                    Text("Generate Conditions")
                }
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (generated.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                generated.forEach { cond ->
                    val checked = cond.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (checked) selectedIds.remove(cond.id) else selectedIds.add(cond.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                if (c && cond.id !in selectedIds) selectedIds.add(cond.id)
                                if (!c) selectedIds.remove(cond.id)
                            }
                        )
                        Text(
                            text = formatAiConditionLabel(cond),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                val chosen = generated.filter { it.id in selectedIds }
                Button(
                    onClick = { if (chosen.isNotEmpty()) onAddSelected(chosen) },
                    enabled = chosen.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("if_ai_add_selected_btn")
                ) {
                    Text("Add Selected Conditions (${chosen.size})")
                }
            }
        }
    }
}

@Composable
fun RoutineAiActionsCard(
    isFullPremium: Boolean,
    onGenerate: suspend (String) -> Result<List<RoutineAction>>,
    onAddSelected: (List<RoutineAction>) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette
    val modelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
    var prompt by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generated by remember { mutableStateOf<List<RoutineAction>>(emptyList()) }
    val selectedIds = remember { mutableStateListOf<String>() }

    RoutineCardContainer {
        Column(
            modifier = modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiGeneratorHeader(title = "AI Actions Generator", modelLabel = modelLabel)
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it; error = null },
                placeholder = { Text(RoutineAiMode.ACTIONS.placeholder) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("then_ai_prompt_input")
            )
            Button(
                onClick = {
                    loading = true
                    error = null
                    scope.launch {
                        val res = onGenerate(prompt.trim())
                        loading = false
                        res.onSuccess { list ->
                            generated = list
                            selectedIds.clear()
                            selectedIds.addAll(list.map { it.id })
                        }.onFailure { error = it.message ?: "Could not generate actions." }
                    }
                },
                enabled = !loading && prompt.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("then_ai_generate_btn")
            ) {
                if (loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating with $modelLabel…")
                } else {
                    Text("Generate Actions")
                }
            }
            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (generated.isNotEmpty()) {
                HorizontalDivider(color = palette.hairline)
                generated.forEach { act ->
                    val checked = act.id in selectedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (checked) selectedIds.remove(act.id) else selectedIds.add(act.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                if (c && act.id !in selectedIds) selectedIds.add(act.id)
                                if (!c) selectedIds.remove(act.id)
                            }
                        )
                        Text(
                            text = formatAiActionLabel(act),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                val chosen = generated.filter { it.id in selectedIds }
                Button(
                    onClick = { if (chosen.isNotEmpty()) onAddSelected(chosen) },
                    enabled = chosen.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("then_ai_add_selected_btn")
                ) {
                    Text("Add Selected Actions (${chosen.size})")
                }
            }
        }
    }
}

@Composable
private fun AiGeneratorHeader(title: String, modelLabel: String) {
    val palette = EclipseTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = modelLabel,
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = palette.accent.copy(alpha = 0.16f),
            modifier = Modifier.testTag("ai_generator_model_badge")
        ) {
            Text(
                text = modelLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun RoutineAiStudioModal(
    initialMode: RoutineAiMode,
    isFullPremium: Boolean,
    onGenerateFullRoutine: suspend (String) -> Result<SmartRoutine>,
    onGenerateConditions: suspend (String) -> Result<List<RoutineCondition>>,
    onGenerateActions: suspend (String) -> Result<List<RoutineAction>>,
    onOpenDraftInBuilder: (SmartRoutine) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    val modelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var prompt by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generatedConditions by remember { mutableStateOf<List<RoutineCondition>>(emptyList()) }
    var generatedActions by remember { mutableStateOf<List<RoutineAction>>(emptyList()) }
    val selectedCondIds = remember { mutableStateListOf<String>() }
    val selectedActIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Routine Studio",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Powered by $modelLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.testTag("routine_studio_model_badge")
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close AI Routine Studio", tint = palette.inkSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RoutineAiMode.entries.forEach { entry ->
                        val selected = mode == entry
                        Surface(
                            onClick = {
                                mode = entry
                                error = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) palette.primary else palette.cardColor,
                            border = BorderStroke(1.dp, if (selected) palette.primary else palette.hairline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("routine_ai_mode_${entry.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) ctaTextColor else palette.inkPrimary
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it; error = null },
                    label = { Text("Describe your ${mode.label.lowercase()}") },
                    placeholder = { Text(mode.placeholder) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_studio_prompt_input")
                )

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (mode == RoutineAiMode.CONDITIONS && generatedConditions.isNotEmpty()) {
                    HorizontalDivider(color = palette.hairline)
                    generatedConditions.forEach { cond ->
                        val checked = cond.id in selectedCondIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (checked) selectedCondIds.remove(cond.id) else selectedCondIds.add(cond.id) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    if (c && cond.id !in selectedCondIds) selectedCondIds.add(cond.id)
                                    if (!c) selectedCondIds.remove(cond.id)
                                }
                            )
                            Text(
                                text = formatAiConditionLabel(cond),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    val chosen = generatedConditions.filter { it.id in selectedCondIds }
                    Button(
                        onClick = {
                            if (chosen.isNotEmpty()) {
                                onOpenDraftInBuilder(
                                    SmartRoutine(
                                        name = "AI Routine",
                                        kind = RoutineKind.IF_THEN,
                                        enabled = true,
                                        conditions = chosen,
                                        actions = emptyList()
                                    )
                                )
                            }
                        },
                        enabled = chosen.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("routine_studio_open_draft_btn")
                    ) {
                        Text("Open in Builder (${chosen.size} conditions)")
                    }
                }

                if (mode == RoutineAiMode.ACTIONS && generatedActions.isNotEmpty()) {
                    HorizontalDivider(color = palette.hairline)
                    generatedActions.forEach { act ->
                        val checked = act.id in selectedActIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (checked) selectedActIds.remove(act.id) else selectedActIds.add(act.id) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    if (c && act.id !in selectedActIds) selectedActIds.add(act.id)
                                    if (!c) selectedActIds.remove(act.id)
                                }
                            )
                            Text(
                                text = formatAiActionLabel(act),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    val chosen = generatedActions.filter { it.id in selectedActIds }
                    Button(
                        onClick = {
                            if (chosen.isNotEmpty()) {
                                onOpenDraftInBuilder(
                                    SmartRoutine(
                                        name = "AI Routine",
                                        kind = RoutineKind.IF_THEN,
                                        enabled = true,
                                        conditions = emptyList(),
                                        actions = chosen
                                    )
                                )
                            }
                        },
                        enabled = chosen.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("routine_studio_open_draft_btn")
                    ) {
                        Text("Open in Builder (${chosen.size} actions)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = prompt.trim()
                    if (clean.isBlank()) {
                        error = "Enter a prompt first."
                        return@Button
                    }
                    loading = true
                    error = null
                    scope.launch {
                        when (mode) {
                            RoutineAiMode.FULL_ROUTINE -> {
                                val res = onGenerateFullRoutine(clean)
                                loading = false
                                res.onSuccess { draft ->
                                    onOpenDraftInBuilder(draft)
                                }.onFailure { error = it.message ?: "Failed to generate routine." }
                            }
                            RoutineAiMode.CONDITIONS -> {
                                val res = onGenerateConditions(clean)
                                loading = false
                                res.onSuccess { list ->
                                    generatedConditions = list
                                    selectedCondIds.clear()
                                    selectedCondIds.addAll(list.map { it.id })
                                }.onFailure { error = it.message ?: "Failed to generate conditions." }
                            }
                            RoutineAiMode.ACTIONS -> {
                                val res = onGenerateActions(clean)
                                loading = false
                                res.onSuccess { list ->
                                    generatedActions = list
                                    selectedActIds.clear()
                                    selectedActIds.addAll(list.map { it.id })
                                }.onFailure { error = it.message ?: "Failed to generate actions." }
                            }
                        }
                    }
                },
                enabled = !loading && prompt.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = ctaTextColor),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("routine_studio_generate_btn")
            ) {
                if (loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = ctaTextColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating…")
                } else {
                    Text(if (mode == RoutineAiMode.FULL_ROUTINE) "Generate & Review" else "Generate")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = palette.inkPrimary)
            }
        },
        modifier = Modifier.testTag("routine_ai_studio_modal")
    )
}
