package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BluetoothDeviceManager
import com.example.core.DiscoveredBluetoothDevice
import com.example.core.LanDeviceClient
import com.example.core.LanProbeResult
import com.example.data.model.DeviceType
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BluetoothAddDeviceSheet(
    openedFromSensors: Boolean,
    onDismiss: () -> Unit,
    onLinkDevice: (
        name: String,
        room: String,
        type: DeviceType,
        bluetoothAddress: String,
        connectionKind: String,
        ipAddress: String,
        ipPort: Int,
        ensureSensorEntry: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var useBluetoothScan by remember { mutableStateOf(true) }
    var hasBtPermission by remember { mutableStateOf(BluetoothDeviceManager.hasScanPermissions(context)) }
    var btEnabled by remember { mutableStateOf(BluetoothDeviceManager.isBluetoothEnabled(context)) }
    val btHardwarePresent = remember { BluetoothDeviceManager.isBluetoothHardwarePresent(context) }

    var isScanning by remember { mutableStateOf(false) }
    var scanStatusNote by remember { mutableStateOf<String?>(null) }
    var scanGeneration by remember { mutableIntStateOf(0) }
    val discoveredDevices = remember { mutableStateListOf<DiscoveredBluetoothDevice>() }

    var selectedBtDevice by remember { mutableStateOf<DiscoveredBluetoothDevice?>(null) }
    var deviceName by remember { mutableStateOf("") }
    var roomName by remember { mutableStateOf("Living Room") }
    var selectedType by remember {
        mutableStateOf(if (openedFromSensors) DeviceType.SENSOR_HUB else DeviceType.TV)
    }
    var ipAddressInput by remember { mutableStateOf("") }
    var ipPortInput by remember { mutableStateOf("") }
    var isProbingLan by remember { mutableStateOf(false) }
    var lanProbeResult by remember { mutableStateOf<LanProbeResult?>(null) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasBtPermission = BluetoothDeviceManager.hasScanPermissions(context)
        btEnabled = BluetoothDeviceManager.isBluetoothEnabled(context)
        if (hasBtPermission && btEnabled) {
            scanGeneration++
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        btEnabled = BluetoothDeviceManager.isBluetoothEnabled(context)
        if (hasBtPermission && btEnabled) {
            scanGeneration++
        }
    }

    DisposableEffect(useBluetoothScan, hasBtPermission, btEnabled, scanGeneration) {
        if (!useBluetoothScan || !btHardwarePresent || !hasBtPermission || !btEnabled) {
            isScanning = false
            onDispose {}
        } else {
            discoveredDevices.clear()
            isScanning = true
            scanStatusNote = null
            val stopScan = BluetoothDeviceManager.startDiscoverySession(
                context = context,
                scope = scope,
                onDeviceDiscovered = { dev ->
                    val existingIdx = discoveredDevices.indexOfFirst { it.address == dev.address }
                    if (existingIdx >= 0) {
                        discoveredDevices[existingIdx] = dev
                    } else {
                        discoveredDevices.add(dev)
                    }
                },
                onScanCompleted = { err ->
                    isScanning = false
                    scanStatusNote = err
                }
            )
            onDispose {
                stopScan()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MatteSheetSurface,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                    contentDescription = "Add a device",
                    tint = CyanTelemetry,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Add a device",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = if (openedFromSensors) {
                            "Scan via Bluetooth to auto-detect appliances & stream telemetry."
                        } else {
                            "Scan via Bluetooth — auto-detects TV, Air Conditioner, Lights & more."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            // Mode Switcher: Bluetooth Scan vs Manual Fallback
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = useBluetoothScan,
                    onClick = { useBluetoothScan = true },
                    label = { Text("Bluetooth Scan") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Bluetooth,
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
                    modifier = Modifier.testTag("bt_mode_chip")
                )
                FilterChip(
                    selected = !useBluetoothScan,
                    onClick = { useBluetoothScan = false },
                    label = { Text("Manual Setup") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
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
                    modifier = Modifier.testTag("manual_mode_chip")
                )
            }

            if (useBluetoothScan) {
                if (!btHardwarePresent) {
                    GlassCard(
                        highlighted = true,
                        accentColor = AmberWarning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Bluetooth radio unavailable on this device/emulator.",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberWarning
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Switch to Manual Setup to link a TV, Air Conditioner, Light, or Sensor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { useBluetoothScan = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier.testTag("switch_to_manual_button")
                        ) {
                            Text("Open Manual Setup")
                        }
                    }
                } else if (!hasBtPermission) {
                    GlassCard(
                        highlighted = true,
                        accentColor = CyanTelemetry,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Bluetooth Permission Needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Allow Nearby Devices access to discover smart TVs, Air Conditioners, and BLE sensors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                btPermissionLauncher.launch(BluetoothDeviceManager.requiredPermissions())
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bt_grant_permission_button")
                        ) {
                            Text("Grant Bluetooth Access")
                        }
                    }
                } else if (!btEnabled) {
                    GlassCard(
                        highlighted = true,
                        accentColor = AmberWarning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Bluetooth is Turned Off",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberWarning
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Turn on Bluetooth to scan nearby appliances, or use Manual Setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VioletDeep,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Enable Bluetooth")
                            }
                            OutlinedButton(
                                onClick = { useBluetoothScan = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Manual Setup", color = OrchidGlow)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = CyanTelemetry,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scanning BLE & Classic devices…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanTelemetry
                                )
                            } else {
                                Text(
                                    text = "Found ${discoveredDevices.size} Bluetooth device(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkSecondary
                                )
                            }
                        }
                        TextButton(
                            onClick = { scanGeneration++ },
                            modifier = Modifier.testTag("bt_rescan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan",
                                tint = OrchidGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rescan", color = OrchidGlow)
                        }
                    }

                    if (!scanStatusNote.isNullOrBlank()) {
                        Text(
                            text = scanStatusNote!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning
                        )
                    }

                    if (discoveredDevices.isEmpty() && !isScanning) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No nearby Bluetooth appliances responded.",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Make sure your TV, AC, or sensor is in pairing/broadcast mode, tap Rescan, or switch to Manual Setup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    } else if (discoveredDevices.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(discoveredDevices, key = { it.address }) { dev ->
                                val isSelected = selectedBtDevice?.address == dev.address
                                GlassCard(
                                    highlighted = isSelected,
                                    accentColor = if (isSelected) EmeraldSafe else CyanTelemetry,
                                    onClick = {
                                        selectedBtDevice = dev
                                        deviceName = dev.name
                                        selectedType = dev.detectedType
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bt_device_${dev.address}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = dev.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = InkPrimary
                                            )
                                            Text(
                                                text = "${dev.address} • ${dev.rssi} dBm${if (dev.isPaired) " • Paired" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            StatusPill(
                                                text = dev.detectionReason,
                                                accentColor = CyanTelemetry
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = EmeraldSafe
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Configuration / Confirmation Form (Shown for Manual Setup OR once a BT device is selected)
            if (!useBluetoothScan || selectedBtDevice != null) {
                GlassCard(
                    highlighted = true,
                    accentColor = VioletPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedBtDevice != null && useBluetoothScan) {
                            "CONFIRM BLUETOOTH DEVICE"
                        } else {
                            "DEVICE DETAILS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = OrchidGlow
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deviceName,
                        onValueChange = { deviceName = it },
                        label = { Text("Device Name (e.g. Living Room TV, Bedroom AC)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_device_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { roomName = it },
                        label = { Text("Room") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_device_room_input")
                    )

                    val trimmedIp = ipAddressInput.trim()
                    val isIpValid = LanDeviceClient.isValidIpv4(trimmedIp)
                    val parsedPort = LanDeviceClient.parsePortOrDefault(ipPortInput)
                    val isPortValid = parsedPort != null

                    if (!useBluetoothScan) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = ipAddressInput,
                            onValueChange = {
                                ipAddressInput = it
                                lanProbeResult = null
                            },
                            label = { Text(stringResource(R.string.manual_ip_label)) },
                            placeholder = { Text("192.168.1.45") },
                            isError = trimmedIp.isNotEmpty() && !isIpValid,
                            supportingText = {
                                Text(
                                    text = if (trimmedIp.isNotEmpty() && !isIpValid) {
                                        "Enter a valid IPv4 address (e.g. 192.168.1.45)"
                                    } else {
                                        "Optional — enter for local LAN HTTP commands & status probes"
                                    },
                                    color = if (trimmedIp.isNotEmpty() && !isIpValid) AmberWarning else InkSecondary
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_ip_input")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = ipPortInput,
                            onValueChange = {
                                ipPortInput = it
                                lanProbeResult = null
                            },
                            label = { Text(stringResource(R.string.manual_port_label)) },
                            placeholder = { Text("80") },
                            isError = ipPortInput.isNotBlank() && !isPortValid,
                            supportingText = if (ipPortInput.isNotBlank() && !isPortValid) {
                                { Text("Port must be between 1 and 65535", color = AmberWarning) }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_port_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val targetPort = parsedPort ?: LanDeviceClient.DEFAULT_PORT
                                scope.launch {
                                    isProbingLan = true
                                    lanProbeResult = LanDeviceClient.testReachability(trimmedIp, targetPort)
                                    isProbingLan = false
                                }
                            },
                            enabled = isIpValid && isPortValid && !isProbingLan,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_lan_button")
                        ) {
                            if (isProbingLan) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = CyanTelemetry,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Probing $trimmedIp:${parsedPort ?: 80}…", color = CyanTelemetry)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Lan,
                                    contentDescription = stringResource(R.string.lan_test_connection),
                                    tint = CyanTelemetry,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.lan_test_connection), color = CyanTelemetry)
                            }
                        }
                        val probe = lanProbeResult
                        if (probe != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(
                                text = probe.statusLabel,
                                accentColor = if (probe.reachable) EmeraldSafe else AmberWarning
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (selectedBtDevice != null && useBluetoothScan) {
                            "Auto-Detected Category (adjust if needed)"
                        } else {
                            "Device Category"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanTelemetry
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DeviceType.entries) { type ->
                            FilterChip(
                                selected = type == selectedType,
                                onClick = { selectedType = type },
                                label = { Text(type.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VioletDeep,
                                    selectedLabelColor = WhitePure,
                                    containerColor = MatteCardWhite,
                                    labelColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("device_type_chip_${type.name}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val canLink = if (useBluetoothScan) {
                        deviceName.isNotBlank()
                    } else {
                        deviceName.isNotBlank() && (trimmedIp.isEmpty() || (isIpValid && isPortValid))
                    }
                    Button(
                        onClick = {
                            val finalName = deviceName.trim().ifBlank { selectedType.label }
                            val finalRoom = roomName.trim().ifBlank { "Living Room" }
                            val btAddr = if (useBluetoothScan) selectedBtDevice?.address.orEmpty() else ""
                            val kind = if (useBluetoothScan && btAddr.isNotBlank()) "BLUETOOTH" else "MANUAL"
                            val finalIp = if (useBluetoothScan || trimmedIp.isEmpty()) "" else trimmedIp
                            val finalPort = if (useBluetoothScan || trimmedIp.isEmpty()) {
                                LanDeviceClient.DEFAULT_PORT
                            } else {
                                parsedPort ?: LanDeviceClient.DEFAULT_PORT
                            }
                            onLinkDevice(
                                finalName,
                                finalRoom,
                                selectedType,
                                btAddr,
                                kind,
                                finalIp,
                                finalPort,
                                openedFromSensors
                            )
                            onDismiss()
                        },
                        enabled = canLink,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletDeep,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_link_device_button")
                    ) {
                        Text(
                            if (useBluetoothScan && selectedBtDevice != null) {
                                "Link Bluetooth ${selectedType.label}"
                            } else {
                                "Link ${selectedType.label}"
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val VioletPrimary: Color @Composable get() = EclipseTheme.palette.primary
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
