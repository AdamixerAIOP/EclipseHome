package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.RoutineExecutionProgress
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdAutomationState
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.RoutineActionSpec
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.RuleOperator
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun AutomationsScreen(
    routines: List<HomeRoutine>,
    smartRoutines: List<SmartRoutine> = emptyList(),
    automationState: HouseholdAutomationState = HouseholdAutomationState(),
    executionProgress: RoutineExecutionProgress? = null,
    rules: List<AutomationRule>,
    sensors: List<HomeSensor>,
    devices: List<SmartDevice>,
    readOnlyOffline: Boolean,
    aiOffline: Boolean = readOnlyOffline,
    isFullPremium: Boolean = false,
    onGenerateFullRoutine: (suspend (String) -> Result<SmartRoutine>)? = null,
    onGenerateAiConditions: (suspend (String) -> Result<List<com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition>>)? = null,
    onGenerateAiActions: (suspend (String) -> Result<List<com.adamixeraiop.android.eclipsehome.data.model.RoutineAction>>)? = null,
    onRunRoutine: (HomeRoutine) -> Unit,
    onCreateRoutine: (String, String, String, List<RoutineActionSpec>) -> Unit,
    onOpenCreateRoutineBuilder: (SmartRoutine?) -> Unit = {},
    onRunSmartRoutine: (SmartRoutine) -> Unit = {},
    onToggleSmartRoutineEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteSmartRoutine: (String) -> Unit = {},
    onSetLocationMode: (HouseholdLocationMode) -> Unit = {},
    onSetSecurityMode: (HouseholdSecurityMode) -> Unit = {},
    onToggleRule: (AutomationRule) -> Unit,
    onCreateRule: (String, HomeSensor, RuleOperator, Double, SmartDevice, Boolean, Long) -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    var showCreateRuleDialog by remember { mutableStateOf(false) }
    var showModePickerDialog by remember { mutableStateOf(false) }
    var showSecurityPickerDialog by remember { mutableStateOf(false) }
    var activeAiStudioMode by remember { mutableStateOf<RoutineAiMode?>(null) }

    val manualRoutines = remember(smartRoutines) { smartRoutines.filter { it.isManualTrigger } }
    val automaticRoutines = remember(smartRoutines) { smartRoutines.filter { !it.isManualTrigger } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = extraBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.routines_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Text(
                        text = stringResource(R.string.routines_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
                if (!readOnlyOffline) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onOpenCreateRoutineBuilder(null) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletDeep,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier.testTag("add_routine_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.routines_btn_new))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.routines_btn_new))
                    }
                }
            }
        }

        if (!aiOffline && onGenerateFullRoutine != null && onGenerateAiConditions != null && onGenerateAiActions != null) {
            item {
                val aiModelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
                GlassCard(
                    highlighted = true,
                    accentColor = VioletDeep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routines_ai_studio_bar")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = aiModelLabel,
                                    tint = VioletDeep
                                )
                                Text(
                                    text = "AI Routine Studio",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                            }
                            Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                                color = VioletDeep.copy(alpha = 0.16f),
                                modifier = Modifier.testTag("routines_tab_ai_badge")
                            ) {
                                Text(
                                    text = aiModelLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VioletDeep,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RoutineAiMode.entries.forEach { mode ->
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { activeAiStudioMode = mode },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("routines_ai_open_${mode.name.lowercase()}_btn")
                                ) {
                                    Text(
                                        text = when (mode) {
                                            RoutineAiMode.FULL_ROUTINE -> "Routine"
                                            RoutineAiMode.CONDITIONS -> "Conditions"
                                            RoutineAiMode.ACTIONS -> "Actions"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Home Location Mode & Home Monitor Security Mode chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(
                    highlighted = false,
                    accentColor = RoutineSkyBlue,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.routines_status_location),
                                style = MaterialTheme.typography.labelSmall,
                                color = RoutineSkyBlue
                            )
                            Text(
                                text = locationModeLabel(automationState.locationMode),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                        }
                        IconButton(
                            onClick = { if (!readOnlyOffline) showModePickerDialog = true },
                            modifier = Modifier.testTag("routines_location_mode_button")
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = stringResource(R.string.routines_status_location), tint = RoutineSkyBlue)
                        }
                    }
                }

                GlassCard(
                    highlighted = false,
                    accentColor = RoutineShieldIndigo,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.routines_status_security),
                                style = MaterialTheme.typography.labelSmall,
                                color = RoutineShieldIndigo
                            )
                            Text(
                                text = securityModeLabel(automationState.securityMode),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                        }
                        IconButton(
                            onClick = { if (!readOnlyOffline) showSecurityPickerDialog = true },
                            modifier = Modifier.testTag("routines_security_mode_button")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = stringResource(R.string.routines_status_security), tint = RoutineShieldIndigo)
                        }
                    }
                }
            }
        }

        // Live Execution Banner (shows active steps and real Delay countdowns)
        if (executionProgress != null) {
            item {
                GlassCard(
                    highlighted = true,
                    accentColor = EmeraldSafe,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_execution_banner")
                ) {
                    Text(
                        text = stringResource(
                            R.string.routines_running_banner,
                            executionProgress.routineName,
                            executionProgress.stepIndex,
                            executionProgress.totalSteps,
                            executionProgress.stepDescription
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (executionProgress.totalSteps > 0) {
                                executionProgress.stepIndex.toFloat() / executionProgress.totalSteps.toFloat()
                            } else 1f
                        },
                        color = EmeraldSafe,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (smartRoutines.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.routines_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        }

        if (manualRoutines.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.routines_manual_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = OrchidGlow
                )
            }
            items(manualRoutines, key = { "man_${it.id}" }) { routine ->
                SmartRoutineCard(
                    routine = routine,
                    readOnlyOffline = readOnlyOffline,
                    showEnableToggle = false,
                    onRun = { onRunSmartRoutine(routine) },
                    onToggleEnabled = { onToggleSmartRoutineEnabled(routine.id, it) },
                    onEdit = { onOpenCreateRoutineBuilder(routine) },
                    onDelete = { onDeleteSmartRoutine(routine.id) }
                )
            }
        }

        if (automaticRoutines.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.routines_auto_section),
                    style = MaterialTheme.typography.labelSmall,
                    color = RoutineSkyBlue
                )
            }
            items(automaticRoutines, key = { "auto_${it.id}" }) { routine ->
                SmartRoutineCard(
                    routine = routine,
                    readOnlyOffline = readOnlyOffline,
                    showEnableToggle = true,
                    onRun = { onRunSmartRoutine(routine) },
                    onToggleEnabled = { onToggleSmartRoutineEnabled(routine.id, it) },
                    onEdit = { onOpenCreateRoutineBuilder(routine) },
                    onDelete = { onDeleteSmartRoutine(routine.id) }
                )
            }
        }

        // Sensor Threshold Automation Rules
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "SENSOR THRESHOLD RULES",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanTelemetry
                )
                if (!readOnlyOffline && sensors.isNotEmpty() && devices.isNotEmpty()) {
                    TextButton(
                        onClick = { showCreateRuleDialog = true },
                        modifier = Modifier.testTag("add_rule_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Rule", tint = CyanTelemetry)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Rule", color = CyanTelemetry)
                    }
                }
            }
        }

        if (rules.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (sensors.isEmpty() || devices.isEmpty()) {
                            "Link a sensor-capable device to add numeric sensor threshold rules."
                        } else {
                            "No sensor threshold rules yet. Tap 'New Rule' to trigger a device on sensor telemetry."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        } else {
            items(rules, key = { "rule_${it.id}" }) { rule ->
                GlassCard(
                    highlighted = rule.enabled,
                    accentColor = if (rule.enabled) CyanTelemetry else InkSecondary,
                    modifier = Modifier.fillMaxWidth()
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
                                imageVector = Icons.Rounded.AutoMode,
                                contentDescription = "Automation Rule",
                                tint = if (rule.enabled) CyanTelemetry else InkSecondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = rule.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "IF ${rule.triggerSensorName} ${rule.parsedOperator.symbol} ${formatSensorValue(rule.threshold)} → ${rule.actionDeviceName} ${if (rule.targetPowerOn) "ON" else "OFF"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { if (!readOnlyOffline) onToggleRule(rule) },
                            enabled = !readOnlyOffline,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = WhitePure,
                                checkedTrackColor = EmeraldSafe,
                                uncheckedThumbColor = MatteCardWhite,
                                uncheckedTrackColor = SwitchTrackOff,
                                uncheckedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("rule_switch_${rule.id}")
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showModePickerDialog) {
        AlertDialog(
            onDismissRequest = { showModePickerDialog = false },
            containerColor = MatteSheetSurface,
            titleContentColor = InkPrimary,
            title = { Text(stringResource(R.string.act_location_mode_title)) },
            text = {
                Column {
                    HouseholdLocationMode.entries.forEachIndexed { idx, mode ->
                        RadioRowItem(
                            label = locationModeLabel(mode),
                            selected = automationState.locationMode == mode,
                            showDivider = idx < HouseholdLocationMode.entries.lastIndex,
                            testTag = "quick_loc_${mode.name}",
                            onClick = {
                                onSetLocationMode(mode)
                                showModePickerDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModePickerDialog = false }) {
                    Text(stringResource(R.string.routines_btn_cancel))
                }
            }
        )
    }

    if (showSecurityPickerDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityPickerDialog = false },
            containerColor = MatteSheetSurface,
            titleContentColor = InkPrimary,
            title = { Text(stringResource(R.string.act_security_mode_title)) },
            text = {
                Column {
                    HouseholdSecurityMode.entries.forEachIndexed { idx, mode ->
                        RadioRowItem(
                            label = securityModeLabel(mode),
                            selected = automationState.securityMode == mode,
                            showDivider = idx < HouseholdSecurityMode.entries.lastIndex,
                            testTag = "quick_sec_${mode.name}",
                            onClick = {
                                onSetSecurityMode(mode)
                                showSecurityPickerDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityPickerDialog = false }) {
                    Text(stringResource(R.string.routines_btn_cancel))
                }
            }
        )
    }

    if (showCreateRuleDialog && sensors.isNotEmpty() && devices.isNotEmpty()) {
        CreateRuleDialog(
            sensors = sensors,
            devices = devices,
            onDismiss = { showCreateRuleDialog = false },
            onConfirm = { name, sensor, op, threshold, device, powerOn, targetVal ->
                onCreateRule(name, sensor, op, threshold, device, powerOn, targetVal)
                showCreateRuleDialog = false
            }
        )
    }

    val studioMode = activeAiStudioMode
    if (studioMode != null &&
        onGenerateFullRoutine != null &&
        onGenerateAiConditions != null &&
        onGenerateAiActions != null
    ) {
        RoutineAiStudioModal(
            initialMode = studioMode,
            isFullPremium = isFullPremium,
            onGenerateFullRoutine = onGenerateFullRoutine,
            onGenerateConditions = onGenerateAiConditions,
            onGenerateActions = onGenerateAiActions,
            onOpenDraftInBuilder = { draft ->
                activeAiStudioMode = null
                onOpenCreateRoutineBuilder(draft)
            },
            onDismiss = { activeAiStudioMode = null }
        )
    }
}

@Composable
private fun SmartRoutineCard(
    routine: SmartRoutine,
    readOnlyOffline: Boolean,
    showEnableToggle: Boolean,
    onRun: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val baseTriggerText = if (routine.kind == RoutineKind.DAILY) {
        "${stringResource(R.string.routines_daily_title)} • ${routine.dailySlots.joinToString(", ") { it.formattedTime() }}"
    } else {
        routine.conditions.firstOrNull()?.let { describeCondition(it) }
            ?: stringResource(R.string.cond_manual_title)
    }
    val nextRunSummary = remember(routine.id, routine.enabled, routine.kind, routine.conditions, routine.dailySlots) {
        com.adamixeraiop.android.eclipsehome.core.RoutineAlarmScheduler.formatNextRunSummary(routine)
    }
    val triggerText = if (nextRunSummary != null) "$baseTriggerText • $nextRunSummary" else baseTriggerText
    val actionSummary = routine.allExecutableActions.firstOrNull()?.let { first ->
        val extra = routine.allExecutableActions.size - 1
        if (extra > 0) "${describeAction(first)} (+$extra)" else describeAction(first)
    } ?: routine.lastRunSummary

    GlassCard(
        highlighted = routine.enabled,
        accentColor = if (routine.kind == RoutineKind.DAILY) RoutineSkyBlue else VioletPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_routine_card_${routine.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (routine.kind == RoutineKind.DAILY) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = RoutineSkyBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = routine.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${stringResource(R.string.routines_section_if)}: $triggerText",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                if (actionSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                        text = "${stringResource(R.string.routines_section_then)}: $actionSummary",
                        accentColor = OrchidGlow
                    )
                }
            }

            if (showEnableToggle) {
                Switch(
                    checked = routine.enabled,
                    onCheckedChange = { if (!readOnlyOffline) onToggleEnabled(it) },
                    enabled = !readOnlyOffline,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = WhitePure,
                        checkedTrackColor = EmeraldSafe,
                        uncheckedThumbColor = MatteCardWhite,
                        uncheckedTrackColor = SwitchTrackOff,
                        uncheckedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("routine_enable_${routine.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row {
                if (!readOnlyOffline) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_routine_${routine.id}")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.routines_edit_title), tint = InkSecondary)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_routine_${routine.id}")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = InkSecondary)
                    }
                }
            }
            Button(
                onClick = onRun,
                enabled = !readOnlyOffline,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier.testTag("run_routine_${routine.id}")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.routines_btn_run))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.routines_btn_run))
            }
        }
    }
}

@Composable
private fun CreateRuleDialog(
    sensors: List<HomeSensor>,
    devices: List<SmartDevice>,
    onDismiss: () -> Unit,
    onConfirm: (String, HomeSensor, RuleOperator, Double, SmartDevice, Boolean, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedSensor by remember { mutableStateOf(sensors.first()) }
    var selectedOp by remember { mutableStateOf(RuleOperator.GREATER_THAN) }
    var thresholdText by remember { mutableStateOf("28") }
    var selectedDevice by remember { mutableStateOf(devices.first()) }
    var targetPowerOn by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = { Text("Create Automation Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Trigger Sensor", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sensors) { s ->
                        FilterChip(
                            selected = s.id == selectedSensor.id,
                            onClick = { selectedSensor = s },
                            label = { Text(s.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RuleOperator.entries.forEach { op ->
                        FilterChip(
                            selected = op == selectedOp,
                            onClick = { selectedOp = op },
                            label = { Text(op.symbol) }
                        )
                    }
                }
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Threshold (${selectedSensor.unit})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Target Device", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(devices) { d ->
                        FilterChip(
                            selected = d.id == selectedDevice.id,
                            onClick = { selectedDevice = d },
                            label = { Text(d.name) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn Device On", color = InkPrimary)
                    Switch(checked = targetPowerOn, onCheckedChange = { targetPowerOn = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val threshold = thresholdText.toDoubleOrNull() ?: return@Button
                    val cleanName = name.trim().ifBlank { "${selectedSensor.name} → ${selectedDevice.name}" }
                    onConfirm(
                        cleanName,
                        selectedSensor,
                        selectedOp,
                        threshold,
                        selectedDevice,
                        targetPowerOn,
                        if (targetPowerOn) selectedDevice.numericValue.coerceAtLeast(15L) else 0L
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                )
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val SwitchTrackOff: Color @Composable get() = EclipseTheme.palette.switchTrackOff
private val VioletPrimary: Color @Composable get() = EclipseTheme.palette.primary
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
