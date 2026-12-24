package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.adamixeraiop.android.eclipsehome.core.DeviceEnergySnapshot
import com.adamixeraiop.android.eclipsehome.core.EnergyDashboardSummary
import com.adamixeraiop.android.eclipsehome.core.EnergyScheduleKind
import com.adamixeraiop.android.eclipsehome.core.EnergyScheduleRule
import com.adamixeraiop.android.eclipsehome.core.EnergyTelemetryEngine
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnergyDashboardSheet(
    summary: EnergyDashboardSummary,
    schedules: List<EnergyScheduleRule>,
    ecoModeLocalRouting: Boolean,
    onToggleEcoModeRouting: (Boolean) -> Unit,
    onShutdownDevices: (List<String>) -> Unit,
    onToggleDevicePower: (String, Boolean) -> Unit,
    onAddQuickSchedule: (EnergyScheduleRule) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetSurface
    ) {
        EnergyDashboardContent(
            summary = summary,
            schedules = schedules,
            ecoModeLocalRouting = ecoModeLocalRouting,
            onToggleEcoModeRouting = onToggleEcoModeRouting,
            onShutdownDevices = onShutdownDevices,
            onToggleDevicePower = onToggleDevicePower,
            onAddQuickSchedule = onAddQuickSchedule,
            onToggleSchedule = onToggleSchedule,
            onDeleteSchedule = onDeleteSchedule,
            onClose = onDismiss
        )
    }
}

@Composable
fun EnergyDashboardContent(
    summary: EnergyDashboardSummary,
    schedules: List<EnergyScheduleRule>,
    ecoModeLocalRouting: Boolean,
    onToggleEcoModeRouting: (Boolean) -> Unit,
    onShutdownDevices: (List<String>) -> Unit,
    onToggleDevicePower: (String, Boolean) -> Unit,
    onAddQuickSchedule: (EnergyScheduleRule) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var groupByRuntime by remember { mutableStateOf(false) }
    val rows = if (groupByRuntime) summary.byDailyRuntime else summary.byPowerDraw

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("energy_dashboard_sheet"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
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
                    Icon(Icons.Rounded.Eco, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(24.dp))
                    Column {
                        Text(
                            text = "Energy Usage Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Eclipse AI 4.9 Energy • Smart Plug Summary",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                if (onClose != null) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("energy_dashboard_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.inkSecondary)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("Active Load", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                    Text(
                        text = "${summary.totalActiveWatts} W",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.totalActiveWatts >= 1000) AmberWarning else EmeraldSafe
                    )
                    Text(
                        text = "${summary.activeDeviceCount} active",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
                GlassCard(modifier = Modifier.weight(1f)) {
                    Text("Today's Usage", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                    Text(
                        text = "${String.format(java.util.Locale.US, "%.2f", summary.totalDailyKwh)} kWh",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${summary.measuredDeviceCount} live • ${summary.estimatedDeviceCount} est.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Eco Mode Local Routing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Handles basic toggles locally over LAN before calling cloud AI.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                    Switch(
                        checked = ecoModeLocalRouting,
                        onCheckedChange = onToggleEcoModeRouting,
                        modifier = Modifier.testTag("eco_mode_routing_switch")
                    )
                }
            }
        }

        if (summary.suggestions.isNotEmpty()) {
            items(summary.suggestions, key = { it.id }) { suggestion ->
                GlassCard(modifier = Modifier.fillMaxWidth().testTag("energy_suggestion_card_${suggestion.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarning)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = suggestion.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Saves ~${suggestion.estimatedSavingsWatts} W • ${suggestion.description}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onShutdownDevices(suggestion.targetDeviceIds) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = ObsidianVoid),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .testTag("energy_shutdown_suggestion_btn_${suggestion.id}")
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Energy-Saving Shutdown")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !groupByRuntime,
                    onClick = { groupByRuntime = false },
                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Power Draw") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("energy_group_power_chip")
                )
                FilterChip(
                    selected = groupByRuntime,
                    onClick = { groupByRuntime = true },
                    leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Daily Runtime") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("energy_group_runtime_chip")
                )
            }
        }

        if (rows.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Add devices or link smart plugs to monitor power draw and daily runtime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }
        } else {
            items(rows, key = { it.deviceId }) { snap ->
                EnergyDeviceRow(
                    snapshot = snap,
                    onToggle = { onToggleDevicePower(snap.deviceId, !snap.powerOn) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Peak-Hour Schedules (${schedules.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                OutlinedButton(
                    onClick = {
                        onAddQuickSchedule(
                            EnergyScheduleRule(
                                title = "Cut non-essential power after midnight",
                                kind = EnergyScheduleKind.MIDNIGHT_CUT,
                                targetDeviceIds = rows.filter { it.powerOn }.map { it.deviceId },
                                startMinuteOfDay = 0,
                                endMinuteOfDay = 360,
                                dailyBudgetKwh = 8.0,
                                enabled = true
                            )
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("energy_add_midnight_schedule_btn")
                ) {
                    Text("+ Midnight Cut")
                }
            }
        }

        if (schedules.isEmpty()) {
            item {
                Text(
                    text = "Ask Eclipse AI 4.9 Energy to schedule your water heater, AC, or midnight cutoffs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        } else {
            items(schedules, key = { it.id }) { rule ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "${rule.kind.label} • ${EnergyTelemetryEngine.formatMinuteOfDay(rule.startMinuteOfDay)}–${EnergyTelemetryEngine.formatMinuteOfDay(rule.endMinuteOfDay)} • Budget ${rule.dailyBudgetKwh} kWh",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleSchedule(rule.id, it) }
                        )
                        IconButton(onClick = { onDeleteSchedule(rule.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule", tint = palette.inkSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnergyDeviceRow(
    snapshot: DeviceEnergySnapshot,
    onToggle: () -> Unit
) {
    val palette = EclipseTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.cardColor.copy(alpha = 0.78f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("energy_device_row_${snapshot.deviceId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = snapshot.deviceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = if (snapshot.isMeasured) "Live meter" else "Estimated",
                    accentColor = if (snapshot.isMeasured) EmeraldSafe else AmberWarning
                )
            }
            Text(
                text = "${snapshot.room} • ${snapshot.watts} W • ${EnergyTelemetryEngine.formatDuration(snapshot.dailyRuntimeMinutes)} • ${String.format(java.util.Locale.US, "%.2f", snapshot.dailyKwh)} kWh",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
            if (snapshot.isIdleAlert && !snapshot.alertReason.isNullOrBlank()) {
                Text(
                    text = snapshot.alertReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
            }
        }
        IconButton(onClick = onToggle, modifier = Modifier.testTag("energy_device_toggle_${snapshot.deviceId}")) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = if (snapshot.powerOn) "Turn off ${snapshot.deviceName}" else "Turn on ${snapshot.deviceName}",
                tint = if (snapshot.powerOn) EmeraldSafe else palette.inkSecondary
            )
        }
    }
}
