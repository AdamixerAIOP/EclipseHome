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
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.AlertStatus
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.SosQuickButton
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseBadgeOrb
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import java.util.Locale

@Composable
fun DashboardScreen(
    householdName: String,
    devices: List<SmartDevice>,
    sensors: List<HomeSensor>,
    routines: List<HomeRoutine>,
    alerts: List<EmergencyAlert>,
    selectedRoom: String,
    readOnlyOffline: Boolean,
    isDeviceOnlyMode: Boolean = false,
    customBadgeBase64: String = "",
    walletState: WalletUiState? = null,
    currentUserEmail: String = "",
    onOpenStudio: () -> Unit = {},
    onSelectRoom: (String) -> Unit,
    onToggleDevice: (SmartDevice) -> Unit,
    onAdjustDeviceValue: (SmartDevice, Long) -> Unit,
    onRunRoutine: (HomeRoutine) -> Unit,
    onOpenAddDevice: () -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onAcknowledgeAlert: (EmergencyAlert) -> Unit,
    onOpenSosSheet: () -> Unit,
    onOpenRoutinesTab: () -> Unit,
    onOpenSettings: () -> Unit = {},
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val rooms = remember(devices) {
        listOf("All Rooms") + devices.map { it.room }.distinct().sorted()
    }
    val filteredDevices = remember(devices, selectedRoom) {
        if (selectedRoom == "All Rooms") devices else devices.filter { it.room == selectedRoom }
    }
    val activeSosAlerts = remember(alerts) {
        alerts.filter { it.parsedStatus == AlertStatus.ACTIVE }
    }
    val primaryRoutine = remember(routines) {
        routines.firstOrNull { it.pinned } ?: routines.firstOrNull()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = extraBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onOpenStudio)
                            .testTag("home_badge_studio_button")
                    ) {
                        EclipseBadgeOrb(
                            size = 40.dp,
                            customBadgeBase64 = customBadgeBase64
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = householdName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val activeCount = devices.count { it.powerOn }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = when {
                                    readOnlyOffline -> "CACHED • ${devices.size}"
                                    isDeviceOnlyMode -> "GUEST • $activeCount/${devices.size}"
                                    else -> "SYNCED • $activeCount/${devices.size}"
                                },
                                accentColor = when {
                                    readOnlyOffline -> AmberWarning
                                    isDeviceOnlyMode -> OrchidGlow
                                    else -> EmeraldSafe
                                }
                            )
                            if (walletState != null) {
                                val badgeSpec = remember(
                                    walletState.isLifetimeOwner,
                                    walletState.subscriptionTierId,
                                    walletState.isPremium,
                                    walletState.isPremiumLite,
                                    walletState.streakDays,
                                    walletState.giftedTierId,
                                    walletState.giftedTierUntilMs,
                                    walletState.giftedTierPermanent,
                                    currentUserEmail
                                ) {
                                    com.adamixeraiop.android.eclipsehome.ui.components.resolveSubscriptionBadgeSpec(
                                        walletState = walletState,
                                        currentUserEmail = currentUserEmail
                                    )
                                }
                                com.adamixeraiop.android.eclipsehome.ui.components.SubscriptionTierBadge(
                                    spec = badgeSpec,
                                    onClick = onOpenStudio,
                                    textOverride = "${badgeSpec.label} • ${walletState.coins}c",
                                    showLeadingIcon = false,
                                    horizontalPadding = 8.dp,
                                    verticalPadding = 4.dp,
                                    tag = "home_plan_coins_chip"
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = InkPrimary
                    )
                }
                SosQuickButton(onClick = onOpenSosSheet)
            }
        }

        if (walletState != null && !walletState.hasPremiumLiteOrFull) {
            item {
                GlassCard(
                    highlighted = false,
                    accentColor = VioletPrimary,
                    onClick = onOpenStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("free_premium_home_teaser_card")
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
                            MiniIsometricHouseIcon(
                                tint = VioletPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Premium-Lite & 3D Virtual House",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Unlock with 250 coins or 183d streak: 3D Home Map, AI 3.9 Portal, Locate Lost Device & 25-item caps.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = "LITE+",
                            accentColor = OrchidGlow
                        )
                    }
                }
            }
        }

        // Active Emergency SOS Banners
        if (activeSosAlerts.isNotEmpty()) {
            items(activeSosAlerts, key = { "banner_${it.id}" }) { alert ->
                GlassCard(
                    highlighted = true,
                    accentColor = CrimsonSos,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = "Active SOS",
                                tint = CrimsonSos,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ACTIVE SOS • ${alert.senderName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrimsonSos
                                )
                                Text(
                                    text = "${alert.message} (${String.format(Locale.US, "%.4f, %.4f", alert.latitude, alert.longitude)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary
                                )
                            }
                        }
                        if (!readOnlyOffline) {
                            TextButton(
                                onClick = { onAcknowledgeAlert(alert) },
                                modifier = Modifier.testTag("ack_sos_${alert.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Acknowledge",
                                    tint = EmeraldSafe,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ack", color = EmeraldSafe)
                            }
                        }
                    }
                }
            }
        }

        // Empty State when no devices are linked
        if (devices.isEmpty()) {
            item {
                GlassCard(
                    highlighted = true,
                    accentColor = VioletPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                            contentDescription = stringResource(R.string.empty_no_device_linked),
                            tint = CyanTelemetry,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.empty_no_device_linked),
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("home_empty_text")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Link a smart TV, Air Conditioner, Light, Speaker, or Sensor via Bluetooth to unlock tailored controls.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onOpenAddDevice,
                            enabled = !readOnlyOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("home_add_device_empty_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.dashboard_add_device))
                        }
                    }
                }
            }
        } else {
            // One-Tap Routine Launcher Hero Card (shown once devices or routines exist)
            item {
                GlassCard(
                    highlighted = true,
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
                                text = "QUICK ROUTINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = OrchidGlow
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = primaryRoutine?.name ?: "No Routine Configured",
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = primaryRoutine?.actionsSummary ?: "Tap to create a one-tap scene in Routines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                if (primaryRoutine != null && !readOnlyOffline) {
                                    onRunRoutine(primaryRoutine)
                                } else {
                                    onOpenRoutinesTab()
                                }
                            },
                            enabled = !readOnlyOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier.testTag("hero_routine_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = if (primaryRoutine != null) "Run routine" else "Create routine",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (primaryRoutine != null) "Run" else "Setup")
                        }
                    }

                    if (routines.size > 1) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(routines, key = { "chip_${it.id}" }) { rt ->
                                FilterChip(
                                    selected = rt.id == primaryRoutine?.id,
                                    onClick = { if (!readOnlyOffline) onRunRoutine(rt) },
                                    enabled = !readOnlyOffline,
                                    label = { Text(rt.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VioletDeep,
                                        selectedLabelColor = WhitePure,
                                        selectedLeadingIconColor = WhitePure,
                                        containerColor = MatteCardWhite,
                                        labelColor = InkSecondary,
                                        iconColor = VioletPrimary
                                    ),
                                    modifier = Modifier.testTag("routine_chip_${rt.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Live Sensor Strip
            if (sensors.isNotEmpty()) {
                item {
                    Text(
                        text = "LIVE TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(sensors, key = { "mini_${it.id}" }) { sensor ->
                            GlassCard(
                                modifier = Modifier.width(156.dp),
                                cornerRadius = 18.dp
                            ) {
                                Text(
                                    text = sensor.room,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${formatSensorValue(sensor.readingValue)} ${sensor.unit}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = CyanTelemetry
                                )
                                Text(
                                    text = sensor.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Room Filters & Add Device Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SMART DEVICES (${devices.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    if (!readOnlyOffline) {
                        TextButton(
                            onClick = onOpenAddDevice,
                            modifier = Modifier.testTag("add_device_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.dashboard_add_device),
                                tint = OrchidGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.dashboard_add_device), color = OrchidGlow)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rooms) { room ->
                        FilterChip(
                            selected = room == selectedRoom,
                            onClick = { onSelectRoom(room) },
                            label = { Text(room) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VioletDeep,
                                selectedLabelColor = WhitePure,
                                containerColor = MatteCardWhite,
                                labelColor = InkSecondary
                            ),
                            modifier = Modifier.testTag("room_chip_$room")
                        )
                    }
                }
            }

            // Device Cards
            items(filteredDevices, key = { it.id }) { device ->
                SmartDeviceGlassCard(
                    device = device,
                    readOnly = readOnlyOffline,
                    onToggle = { onToggleDevice(device) },
                    onValueChangeFinished = { newVal -> onAdjustDeviceValue(device, newVal) },
                    onOpenTools = { onOpenDeviceTools(device) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SmartDeviceGlassCard(
    device: SmartDevice,
    readOnly: Boolean,
    onToggle: () -> Unit,
    onValueChangeFinished: (Long) -> Unit,
    onOpenTools: () -> Unit
) {
    val type = device.parsedType
    val accent = when {
        !device.powerOn -> InkSecondary
        type == DeviceType.THERMOSTAT || type == DeviceType.AIR_CONDITIONER -> CyanTelemetry
        type == DeviceType.LOCK || type == DeviceType.FAN_PURIFIER -> EmeraldSafe
        else -> VioletPrimary
    }
    var sliderPos by remember(device.id, device.numericValue) {
        mutableFloatStateOf(device.numericValue.toFloat())
    }

    GlassCard(
        highlighted = device.powerOn,
        accentColor = accent,
        onClick = onOpenTools,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_${device.id}")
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
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (device.powerOn) accent.copy(alpha = 0.12f)
                            else LavenderSoftWash.copy(alpha = 0.70f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForDeviceType(type, device.powerOn),
                        contentDescription = type.label,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        if (device.isBluetoothLinked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Bluetooth",
                                tint = CyanTelemetry,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = "${device.room} • ${type.label} • ${device.statusText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
            Switch(
                checked = device.powerOn,
                onCheckedChange = { if (!readOnly) onToggle() },
                enabled = !readOnly,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = WhitePure,
                    checkedTrackColor = VioletPrimary,
                    uncheckedThumbColor = MatteCardWhite,
                    uncheckedTrackColor = SwitchTrackOff,
                    uncheckedBorderColor = Color.Transparent
                ),
                modifier = Modifier.testTag("device_switch_${device.id}")
            )
        }

        if (type == DeviceType.LIGHT && device.powerOn) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Brightness", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = sliderPos,
                    onValueChange = { sliderPos = it },
                    onValueChangeFinished = { if (!readOnly) onValueChangeFinished(sliderPos.toLong()) },
                    enabled = !readOnly,
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = VioletDeep,
                        activeTrackColor = VioletPrimary,
                        inactiveTrackColor = LavenderSoftWash
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("${sliderPos.toInt()}%", style = MaterialTheme.typography.labelSmall, color = VioletDeep)
            }
        } else if ((type == DeviceType.THERMOSTAT || type == DeviceType.AIR_CONDITIONER) && device.powerOn) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Target Temperature", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (!readOnly) onValueChangeFinished((device.numericValue - 1).coerceAtLeast(15L))
                        },
                        enabled = !readOnly
                    ) { Text("−", style = MaterialTheme.typography.titleLarge, color = CyanTelemetry) }
                    Text(
                        text = "${device.numericValue}°C",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CyanTelemetry
                    )
                    IconButton(
                        onClick = {
                            if (!readOnly) onValueChangeFinished((device.numericValue + 1).coerceAtMost(30L))
                        },
                        enabled = !readOnly
                    ) { Text("+", style = MaterialTheme.typography.titleLarge, color = CyanTelemetry) }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onOpenTools,
                modifier = Modifier.testTag("device_tools_${device.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Open ${type.label} Tools",
                    tint = OrchidGlow,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open ${type.label} Tools", color = OrchidGlow)
            }
        }
    }
}

internal fun formatSensorValue(v: Double): String {
    return if (v % 1.0 == 0.0) v.toInt().toString()
    else String.format(Locale.US, "%.1f", v)
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val LavenderSoftWash: Color @Composable get() = EclipseTheme.palette.lavenderWash
private val SwitchTrackOff: Color @Composable get() = EclipseTheme.palette.switchTrackOff
private val VioletPrimary: Color @Composable get() = EclipseTheme.palette.primary
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
