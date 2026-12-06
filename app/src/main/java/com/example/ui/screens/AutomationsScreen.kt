package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationRule
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.RoutineActionSpec
import com.example.data.model.RuleOperator
import com.example.data.model.SmartDevice
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure

@Composable
fun AutomationsScreen(
    routines: List<HomeRoutine>,
    rules: List<AutomationRule>,
    sensors: List<HomeSensor>,
    devices: List<SmartDevice>,
    readOnlyOffline: Boolean,
    onRunRoutine: (HomeRoutine) -> Unit,
    onCreateRoutine: (String, String, String, List<RoutineActionSpec>) -> Unit,
    onToggleRule: (AutomationRule) -> Unit,
    onCreateRule: (String, HomeSensor, RuleOperator, Double, SmartDevice, Boolean, Long) -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    var showCreateRuleDialog by remember { mutableStateOf(false) }
    var showCreateRoutineDialog by remember { mutableStateOf(false) }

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
            Text(
                text = "Routines & Automations",
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary
            )
            Text(
                text = "Launch one-tap scenes or configure IF-THEN rules driven by live sensor thresholds.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "ONE-TAP ROUTINES",
                    style = MaterialTheme.typography.labelSmall,
                    color = OrchidGlow
                )
                if (!readOnlyOffline && devices.isNotEmpty()) {
                    TextButton(
                        onClick = { showCreateRoutineDialog = true },
                        modifier = Modifier.testTag("add_routine_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Routine", tint = OrchidGlow)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Routine", color = OrchidGlow)
                    }
                }
            }
        }

        if (routines.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (devices.isEmpty()) {
                            "Link a Bluetooth device first to create one-tap routines."
                        } else {
                            "No routines configured yet. Tap 'New Routine' to bundle device actions."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        } else {
            items(routines, key = { "rt_${it.id}" }) { routine ->
                GlassCard(
                    highlighted = routine.pinned,
                    accentColor = VioletPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = routine.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = routine.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(
                                text = routine.actionsSummary,
                                accentColor = OrchidGlow
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = { onRunRoutine(routine) },
                            enabled = !readOnlyOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier.testTag("run_routine_${routine.id}")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Run ${routine.name}")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Run")
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "AUTOMATION RULES",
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
                            "Link a sensor-capable Bluetooth device to create IF-THEN automation rules."
                        } else {
                            "No automation rules yet. Tap 'New Rule' to automate a device on sensor changes."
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

    if (showCreateRoutineDialog && devices.isNotEmpty()) {
        CreateRoutineDialog(
            devices = devices,
            onDismiss = { showCreateRoutineDialog = false },
            onConfirm = { name, subtitle, summary, specs ->
                onCreateRoutine(name, subtitle, summary, specs)
                showCreateRoutineDialog = false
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
}

@Composable
private fun CreateRoutineDialog(
    devices: List<SmartDevice>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, List<RoutineActionSpec>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetPowerOn by remember { mutableStateOf(true) }
    val selectedIds = remember { mutableStateListOf(devices.first().id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = { Text("Create Routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine Name (e.g. Movie Night)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Power State", color = InkPrimary)
                    Switch(checked = targetPowerOn, onCheckedChange = { targetPowerOn = it })
                }
                Text("Include Devices", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
                devices.take(6).forEach { dev ->
                    val checked = dev.id in selectedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked && !checked) selectedIds.add(dev.id)
                                else if (!isChecked) selectedIds.remove(dev.id)
                            }
                        )
                        Text("${dev.name} (${dev.parsedType.label})", color = InkPrimary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = devices.filter { it.id in selectedIds }
                    if (chosen.isNotEmpty()) {
                        val cleanName = name.trim().ifBlank { "Quick Scene" }
                        val specs = chosen.map {
                            RoutineActionSpec(
                                deviceId = it.id,
                                targetPowerOn = targetPowerOn,
                                targetValue = if (targetPowerOn) it.numericValue.toInt() else 0
                            )
                        }
                        val summary = chosen.joinToString(" • ") {
                            "${it.name.take(12)} ${if (targetPowerOn) "ON" else "OFF"}"
                        }
                        onConfirm(cleanName, "${chosen.size} device action(s)", summary, specs)
                    }
                },
                enabled = selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                )
            ) {
                Text("Save Routine")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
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
