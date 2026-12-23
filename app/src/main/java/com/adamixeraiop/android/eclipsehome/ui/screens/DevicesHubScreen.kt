package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesHubScreen(
    devices: List<SmartDevice>,
    sensors: List<HomeSensor>,
    selectedRoom: String,
    isPremium: Boolean,
    readOnlyOffline: Boolean,
    aiOffline: Boolean = readOnlyOffline,
    isDeviceOnlyMode: Boolean,
    isGeneratingCustomFunction: Boolean,
    onSelectRoom: (String) -> Unit,
    onToggleDevice: (SmartDevice) -> Unit,
    onSetDeviceFavorite: (SmartDevice, Boolean) -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onApplyCustomFunction: (SmartDevice, CustomDeviceFunction) -> Unit,
    onGenerateCustomFunctionWithUranium: (SmartDevice, String) -> Unit,
    onSimulateSensorReading: (HomeSensor, Double) -> Unit,
    onOpenAddDevice: (fromSensors: Boolean) -> Unit,
    onOpenVirtualHouseMap: () -> Unit,
    onRequestUpgrade: () -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var subTab by remember { mutableIntStateOf(0) } // 0 = Devices, 1 = Sensors, 2 = Uranium Functions
    val rooms = remember(devices) {
        listOf("All Rooms") + devices.map { it.room }.distinct().sorted()
    }
    val filteredDevices = remember(devices, selectedRoom) {
        if (selectedRoom == "All Rooms") devices else devices.filter { it.room == selectedRoom }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("devices_hub_screen")
    ) {
        // Segmented Sub-Tab Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Devices & Telemetry",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${devices.size} linked devices • ${sensors.size} sensors",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onOpenVirtualHouseMap,
                        modifier = Modifier.testTag("devices_virtual_house_button")
                    ) {
                        MiniIsometricHouseIcon(
                            tint = palette.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (!readOnlyOffline) {
                        FilledTonalButton(
                            onClick = { onOpenAddDevice(subTab == 1) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("devices_hub_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple(0, "Devices", Icons.Rounded.DevicesOther),
                        Triple(1, "Sensors", Icons.Rounded.Sensors),
                        Triple(2, "Uranium", Icons.Rounded.AutoAwesome)
                    ).forEach { (idx, title, icon) ->
                        val active = subTab == idx
                        Surface(
                            onClick = { subTab = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("devices_subtab_${title.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (active) WhitePure else palette.inkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) WhitePure else palette.inkSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        when (subTab) {
            1 -> {
                SensorsScreen(
                    sensors = sensors,
                    readOnlyOffline = readOnlyOffline,
                    isDeviceOnlyMode = isDeviceOnlyMode,
                    onSimulateSensorReading = onSimulateSensorReading,
                    onOpenAddDevice = { onOpenAddDevice(true) },
                    extraBottomPadding = extraBottomPadding,
                    modifier = Modifier.weight(1f)
                )
            }

            2 -> {
                UraniumFunctionsLabView(
                    devices = devices,
                    isPremium = isPremium,
                    readOnlyOffline = readOnlyOffline,
                    aiOffline = aiOffline,
                    isGeneratingCustomFunction = isGeneratingCustomFunction,
                    onApplyCustomFunction = onApplyCustomFunction,
                    onGenerateCustomFunctionWithUranium = onGenerateCustomFunctionWithUranium,
                    onOpenDeviceTools = onOpenDeviceTools,
                    onRequestUpgrade = onRequestUpgrade,
                    extraBottomPadding = extraBottomPadding,
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = extraBottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (devices.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(rooms) { room ->
                                    FilterChip(
                                        selected = room == selectedRoom,
                                        onClick = { onSelectRoom(room) },
                                        label = { Text(room) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.primaryDeep,
                                            selectedLabelColor = WhitePure,
                                            containerColor = palette.cardColor,
                                            labelColor = palette.inkSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (filteredDevices.isEmpty()) {
                        item {
                            GlassCard(
                                highlighted = true,
                                accentColor = palette.primary,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DevicesOther,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "No Smart Devices Linked",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.inkPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Scan and pair nearby Bluetooth devices or connect local Wi-Fi / LAN smart devices.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { onOpenAddDevice(false) },
                                        enabled = !readOnlyOffline,
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Device", color = WhitePure)
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredDevices, key = { it.id }) { dev ->
                            val type = dev.parsedType
                            val accent = when {
                                !dev.powerOn -> palette.inkSecondary
                                type == DeviceType.THERMOSTAT || type == DeviceType.AIR_CONDITIONER -> palette.accent
                                type == DeviceType.LOCK || type == DeviceType.FAN_PURIFIER -> EmeraldSafe
                                else -> palette.primary
                            }
                            val savedFns = dev.parsedCustomFunctions

                            GlassCard(
                                highlighted = dev.powerOn,
                                accentColor = accent,
                                onClick = { onOpenDeviceTools(dev) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("devices_hub_card_${dev.id}")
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
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (dev.powerOn) accent.copy(alpha = 0.14f)
                                                    else palette.lavenderWash
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = iconForDeviceType(type, dev.powerOn),
                                                contentDescription = type.label,
                                                tint = accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = dev.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = palette.inkPrimary
                                                )
                                                if (dev.isBluetoothLinked) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Bluetooth,
                                                        contentDescription = "Bluetooth",
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${dev.room} • ${type.label} • ${dev.statusText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkSecondary
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { if (!readOnlyOffline) onSetDeviceFavorite(dev, !dev.isFavorite) },
                                            enabled = !readOnlyOffline,
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (dev.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                                contentDescription = "Favorite",
                                                tint = if (dev.isFavorite) Color(0xFFF59E0B) else palette.inkSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Switch(
                                            checked = dev.powerOn,
                                            onCheckedChange = { if (!readOnlyOffline) onToggleDevice(dev) },
                                            enabled = !readOnlyOffline,
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = WhitePure,
                                                checkedTrackColor = palette.primary
                                            )
                                        )
                                    }
                                }

                                if (savedFns.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        savedFns.forEach { fn ->
                                            FilterChip(
                                                selected = false,
                                                onClick = { if (!readOnlyOffline) onApplyCustomFunction(dev, fn) },
                                                enabled = !readOnlyOffline,
                                                label = { Text(fn.name) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp),
                                                        tint = palette.glow
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (isPremium) subTab = 2 else onRequestUpgrade()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPremium) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = palette.glow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("+ Uranium Function", color = palette.glow)
                                    }
                                    TextButton(onClick = { onOpenDeviceTools(dev) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Controls", color = palette.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UraniumFunctionsLabView(
    devices: List<SmartDevice>,
    isPremium: Boolean,
    readOnlyOffline: Boolean,
    aiOffline: Boolean = readOnlyOffline,
    isGeneratingCustomFunction: Boolean,
    onApplyCustomFunction: (SmartDevice, CustomDeviceFunction) -> Unit,
    onGenerateCustomFunctionWithUranium: (SmartDevice, String) -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onRequestUpgrade: () -> Unit,
    extraBottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var selectedDevId by remember(devices) { mutableStateOf(devices.firstOrNull()?.id) }
    var goalPrompt by remember { mutableStateOf("") }
    val selectedDev = remember(devices, selectedDevId) {
        devices.firstOrNull { it.id == selectedDevId } ?: devices.firstOrNull()
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = extraBottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(
                highlighted = true,
                accentColor = palette.glow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.glow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Eclipse AI 5 Uranium • Device Function Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Describe any smart capability or scene preset and Uranium AI will compile and attach it directly to your linked device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )

                if (!isPremium) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRequestUpgrade,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock Eclipse AI 5 Uranium (Premium)", color = WhitePure)
                    }
                } else if (selectedDev == null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Link a device first to craft Uranium custom functions.", color = palette.inkSecondary)
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(devices, key = { "u_pick_${it.id}" }) { dev ->
                            FilterChip(
                                selected = selectedDev.id == dev.id,
                                onClick = { selectedDevId = dev.id },
                                label = { Text("${dev.name} (${dev.room})") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = goalPrompt,
                        onValueChange = { goalPrompt = it },
                        label = { Text("Custom behavior for ${selectedDev.name}") },
                        placeholder = { Text("e.g. Cinema Night 18% warm glow or Turbo Cool 19°C") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("devices_uranium_prompt_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val clean = goalPrompt.trim()
                            goalPrompt = ""
                            onGenerateCustomFunctionWithUranium(selectedDev, clean)
                        },
                        enabled = !aiOffline && !isGeneratingCustomFunction && goalPrompt.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("devices_uranium_generate_button")
                    ) {
                        if (isGeneratingCustomFunction) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Compiling with Eclipse AI 5 Uranium…", color = WhitePure)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Custom Function with Uranium", color = WhitePure)
                        }
                    }
                }
            }
        }

        val devicesWithFunctions = devices.filter { it.parsedCustomFunctions.isNotEmpty() }
        if (devicesWithFunctions.isNotEmpty()) {
            items(devicesWithFunctions, key = { "fn_dev_${it.id}" }) { dev ->
                GlassCard(
                    highlighted = false,
                    accentColor = palette.primary,
                    onClick = { onOpenDeviceTools(dev) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${dev.name} • ${dev.room}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dev.parsedCustomFunctions.forEach { fn ->
                            FilledTonalButton(
                                onClick = { if (!readOnlyOffline) onApplyCustomFunction(dev, fn) },
                                enabled = !readOnlyOffline
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(fn.name)
                            }
                        }
                    }
                }
            }
        }
    }
}
