package com.adamixeraiop.android.eclipsehome.ui.screens

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SignalCellularAlt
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
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.BluetoothDeviceManager
import com.adamixeraiop.android.eclipsehome.core.BluetoothPairingState
import com.adamixeraiop.android.eclipsehome.core.BluetoothVerificationResult
import com.adamixeraiop.android.eclipsehome.core.DiscoveredBluetoothDevice
import com.adamixeraiop.android.eclipsehome.core.LanDeviceClient
import com.adamixeraiop.android.eclipsehome.core.LanProbeResult
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.launch

private enum class BtSetupStep(val number: Int, val label: String) {
    SCAN(1, "Scan"),
    PAIR_VERIFY(2, "Pair & Verify"),
    CONFIGURE(3, "Configure")
}

private val QuickRoomPresets = listOf(
    "Living Room",
    "Bedroom",
    "Kitchen",
    "Office",
    "Hallway",
    "Entrance"
)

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
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var useBluetoothScan by remember { mutableStateOf(true) }
    var btStep by remember { mutableStateOf(BtSetupStep.SCAN) }
    var hasBtPermission by remember { mutableStateOf(BluetoothDeviceManager.hasScanPermissions(context)) }
    var btEnabled by remember { mutableStateOf(BluetoothDeviceManager.isBluetoothEnabled(context)) }
    var locationMissingForBle by remember { mutableStateOf(BluetoothDeviceManager.isLocationRequiredAndDisabled(context)) }
    val btHardwarePresent = remember { BluetoothDeviceManager.isBluetoothHardwarePresent(context) }

    var isScanning by remember { mutableStateOf(false) }
    var scanPhaseLabel by remember { mutableStateOf("Scanning nearby Bluetooth devices…") }
    var scanStatusNote by remember { mutableStateOf<String?>(null) }
    var scanGeneration by remember { mutableIntStateOf(0) }
    var showUnnamedBle by remember { mutableStateOf(false) }
    val discoveredDevices = remember { mutableStateListOf<DiscoveredBluetoothDevice>() }

    var selectedBtDevice by remember { mutableStateOf<DiscoveredBluetoothDevice?>(null) }
    var pairingState by remember { mutableStateOf<BluetoothPairingState>(BluetoothPairingState.Idle) }
    var isVerifyingConnection by remember { mutableStateOf(false) }
    var verificationResult by remember { mutableStateOf<BluetoothVerificationResult?>(null) }
    var cancelActivePairing by remember { mutableStateOf<(() -> Unit)?>(null) }
    var cancelActiveVerification by remember { mutableStateOf<(() -> Unit)?>(null) }

    var deviceName by remember { mutableStateOf("") }
    var roomName by remember { mutableStateOf("Living Room") }
    var selectedType by remember {
        mutableStateOf(if (openedFromSensors) DeviceType.SENSOR_HUB else DeviceType.TV)
    }
    var ipAddressInput by remember { mutableStateOf("") }
    var ipPortInput by remember { mutableStateOf("") }
    var isProbingLan by remember { mutableStateOf(false) }
    var lanProbeResult by remember { mutableStateOf<LanProbeResult?>(null) }

    // Live Android Bluetooth adapter state observer
    DisposableEffect(context) {
        val unregisterAdapter = BluetoothDeviceManager.observeBluetoothEnabled(context) { enabled ->
            btEnabled = enabled
            if (enabled && hasBtPermission && !locationMissingForBle && useBluetoothScan && btStep == BtSetupStep.SCAN) {
                scanGeneration++
            }
        }
        onDispose {
            unregisterAdapter()
            cancelActivePairing?.invoke()
            cancelActiveVerification?.invoke()
        }
    }

    // Re-check permissions & location state on return from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasBtPermission = BluetoothDeviceManager.hasScanPermissions(context)
                btEnabled = BluetoothDeviceManager.isBluetoothEnabled(context)
                locationMissingForBle = BluetoothDeviceManager.isLocationRequiredAndDisabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasBtPermission = BluetoothDeviceManager.hasScanPermissions(context)
        btEnabled = BluetoothDeviceManager.isBluetoothEnabled(context)
        locationMissingForBle = BluetoothDeviceManager.isLocationRequiredAndDisabled(context)
        if (hasBtPermission && btEnabled && !locationMissingForBle) {
            scanGeneration++
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        btEnabled = BluetoothDeviceManager.isBluetoothEnabled(context)
        if (hasBtPermission && btEnabled && !locationMissingForBle) {
            scanGeneration++
        }
    }

    val enableLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        locationMissingForBle = BluetoothDeviceManager.isLocationRequiredAndDisabled(context)
        if (hasBtPermission && btEnabled && !locationMissingForBle) {
            scanGeneration++
        }
    }

    // Run real BLE + Classic discovery only while on Step 1 (SCAN)
    DisposableEffect(useBluetoothScan, btStep, hasBtPermission, btEnabled, locationMissingForBle, scanGeneration) {
        if (!useBluetoothScan || btStep != BtSetupStep.SCAN || !btHardwarePresent || !hasBtPermission || !btEnabled || locationMissingForBle) {
            isScanning = false
            onDispose {}
        } else {
            discoveredDevices.clear()
            isScanning = true
            scanStatusNote = null
            scanPhaseLabel = "Loading paired devices & scanning BLE…"
            val stopScan = BluetoothDeviceManager.startDiscoverySession(
                context = context,
                scope = scope,
                onDeviceDiscovered = { dev ->
                    val existingIdx = discoveredDevices.indexOfFirst { it.address == dev.address }
                    if (existingIdx >= 0) {
                        val prev = discoveredDevices[existingIdx]
                        // Prefer named entry & paired status when merging BLE + Classic discoveries
                        val merged = dev.copy(
                            name = if (dev.isUnnamed && !prev.isUnnamed) prev.name else dev.name,
                            isUnnamed = dev.isUnnamed && prev.isUnnamed,
                            isPaired = dev.isPaired || prev.isPaired,
                            bondState = if (dev.isPaired || prev.isPaired) BluetoothDevice.BOND_BONDED else dev.bondState
                        )
                        discoveredDevices[existingIdx] = merged
                    } else {
                        discoveredDevices.add(dev)
                    }
                },
                onPhaseChanged = { phase ->
                    scanPhaseLabel = phase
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

    val startRealPairing: (DiscoveredBluetoothDevice) -> Unit = { target ->
        cancelActivePairing?.invoke()
        cancelActivePairing = BluetoothDeviceManager.pairDevice(
            context = context,
            address = target.address,
            fallbackName = target.name
        ) { state ->
            pairingState = state
            if (state is BluetoothPairingState.Bonded) {
                selectedBtDevice = target.copy(isPaired = true, bondState = BluetoothDevice.BOND_BONDED)
            }
        }
    }

    val startRealVerification: (DiscoveredBluetoothDevice, DeviceType) -> Unit = { target, type ->
        cancelActiveVerification?.invoke()
        isVerifyingConnection = true
        verificationResult = null
        cancelActiveVerification = BluetoothDeviceManager.verifyDeviceConnection(
            context = context,
            address = target.address,
            deviceType = type
        ) { result ->
            isVerifyingConnection = false
            verificationResult = result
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
            // Header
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
                            "Discover, pair, and verify Bluetooth sensors or local LAN endpoints."
                        } else {
                            "Scan nearby Bluetooth devices, pair natively, and verify live connection."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            // Mode Switcher: Bluetooth Scan vs Manual Wi-Fi/LAN Setup
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = useBluetoothScan,
                    onClick = { useBluetoothScan = true },
                    label = { Text("Bluetooth") },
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
                    label = { Text("Wi-Fi / LAN Setup") },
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
                // SmartThings-style 3-step progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BtSetupStep.entries.forEach { step ->
                        val active = btStep == step
                        val done = btStep.number > step.number
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                active -> VioletDeep
                                done -> EmeraldSafe.copy(alpha = 0.18f)
                                else -> MatteCardWhite
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active -> VioletPrimary
                                    done -> EmeraldSafe.copy(alpha = 0.55f)
                                    else -> EclipseTheme.palette.hairline
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "${step.number}. ${step.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        active -> WhitePure
                                        done -> EmeraldSafe
                                        else -> InkSecondary
                                    }
                                )
                            }
                        }
                    }
                }

                when {
                    !btHardwarePresent -> {
                        GlassCard(
                            highlighted = true,
                            accentColor = AmberWarning,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Bluetooth radio unavailable on this device.",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberWarning
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Use Wi-Fi / LAN Setup to link a local IP device instead.",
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
                                Text("Open Wi-Fi / LAN Setup")
                            }
                        }
                    }

                    !hasBtPermission -> {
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
                                text = "Allow Nearby Devices access so EclipseHome can scan, pair, and connect to real Bluetooth hardware.",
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
                    }

                    !btEnabled -> {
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
                                text = "Turn on Bluetooth to discover and pair nearby smart devices.",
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("bt_enable_radio_button")
                                ) {
                                    Text("Turn On Bluetooth")
                                }
                                OutlinedButton(
                                    onClick = { useBluetoothScan = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Wi-Fi / LAN", color = OrchidGlow)
                                }
                            }
                        }
                    }

                    locationMissingForBle -> {
                        GlassCard(
                            highlighted = true,
                            accentColor = AmberWarning,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = AmberWarning)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Location Services Off",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberWarning
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "On Android 11 and below, Android requires Location Services to be ON to discover BLE devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    enableLocationLauncher.launch(BluetoothDeviceManager.buildLocationSettingsIntent())
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VioletDeep,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bt_enable_location_button")
                            ) {
                                Text("Enable Location Services")
                            }
                        }
                    }

                    btStep == BtSetupStep.SCAN -> {
                        val visibleDevices = discoveredDevices
                            .filter { showUnnamedBle || !it.isUnnamed || it.isPaired }
                            .sortedWith(
                                compareByDescending<DiscoveredBluetoothDevice> { it.isPaired }
                                    .thenBy { it.isUnnamed }
                                    .thenByDescending { it.rssi }
                            )
                        val hiddenUnnamedCount = discoveredDevices.count { it.isUnnamed && !it.isPaired }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = CyanTelemetry,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = scanPhaseLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CyanTelemetry
                                    )
                                } else {
                                    Text(
                                        text = "Found ${visibleDevices.size} device(s)",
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

                        if (hiddenUnnamedCount > 0 || showUnnamedBle) {
                            FilterChip(
                                selected = showUnnamedBle,
                                onClick = { showUnnamedBle = !showUnnamedBle },
                                label = {
                                    Text(
                                        if (showUnnamedBle) {
                                            "Showing unnamed BLE devices"
                                        } else {
                                            "Show $hiddenUnnamedCount unnamed BLE device(s)"
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VioletDeep,
                                    selectedLabelColor = WhitePure,
                                    containerColor = MatteCardWhite,
                                    labelColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("bt_toggle_unnamed_chip")
                            )
                        }

                        if (!scanStatusNote.isNullOrBlank()) {
                            GlassCard(
                                highlighted = true,
                                accentColor = AmberWarning,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = scanStatusNote.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberWarning
                                    )
                                }
                            }
                        }

                        if (visibleDevices.isEmpty() && !isScanning) {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No nearby Bluetooth devices responded.",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Put your smart light, plug, TV, speaker, or sensor into pairing/advertising mode, tap Rescan, or toggle unnamed BLE devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        } else if (visibleDevices.isNotEmpty()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(visibleDevices, key = { it.address }) { dev ->
                                    GlassCard(
                                        highlighted = dev.isPaired,
                                        accentColor = if (dev.isPaired) EmeraldSafe else CyanTelemetry,
                                        onClick = {
                                            selectedBtDevice = dev
                                            deviceName = dev.name
                                            selectedType = dev.detectedType
                                            pairingState = if (dev.isPaired) {
                                                BluetoothPairingState.Bonded(dev.name, dev.address)
                                            } else {
                                                BluetoothPairingState.Idle
                                            }
                                            verificationResult = null
                                            isVerifyingConnection = false
                                            btStep = BtSetupStep.PAIR_VERIFY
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
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = dev.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = InkPrimary
                                                    )
                                                    if (dev.isPaired) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        StatusPill(text = "Paired", accentColor = EmeraldSafe)
                                                    }
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SignalCellularAlt,
                                                        contentDescription = null,
                                                        tint = signalColorForRssi(dev.rssi),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "${dev.transportType} • ${dev.address} • ${signalLabelForRssi(dev.rssi)} (${dev.rssi} dBm)",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = InkSecondary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                StatusPill(
                                                    text = dev.detectionReason,
                                                    accentColor = CyanTelemetry
                                                )
                                            }
                                            Icon(
                                                imageVector = if (dev.isPaired) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                                                contentDescription = "Select device",
                                                tint = if (dev.isPaired) EmeraldSafe else CyanTelemetry
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    btStep == BtSetupStep.PAIR_VERIFY -> {
                        val target = selectedBtDevice
                        if (target == null) {
                            btStep = BtSetupStep.SCAN
                        } else {
                            val isBondedNow = target.isPaired || pairingState is BluetoothPairingState.Bonded
                            val isBondingNow = pairingState is BluetoothPairingState.Bonding
                            val verifyRes = verificationResult

                            GlassCard(
                                highlighted = true,
                                accentColor = if (verifyRes?.verified == true) EmeraldSafe else CyanTelemetry,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = target.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary
                                        )
                                        Text(
                                            text = "${target.transportType} • ${target.address}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            cancelActivePairing?.invoke()
                                            cancelActiveVerification?.invoke()
                                            btStep = BtSetupStep.SCAN
                                        }
                                    ) {
                                        Text("Change", color = OrchidGlow)
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Step A: Real Android Bluetooth Pairing (createBond)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MatteCardWhite,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isBondedNow) EmeraldSafe.copy(alpha = 0.55f) else EclipseTheme.palette.hairline
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "1. Android Pairing (Bonding)",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = InkPrimary
                                            )
                                            StatusPill(
                                                text = when {
                                                    isBondedNow -> "Paired"
                                                    isBondingNow -> "Pairing…"
                                                    else -> "Not Paired"
                                                },
                                                accentColor = when {
                                                    isBondedNow -> EmeraldSafe
                                                    isBondingNow -> CyanTelemetry
                                                    else -> AmberWarning
                                                }
                                            )
                                        }
                                        val pairingError = (pairingState as? BluetoothPairingState.Failed)?.reason
                                        if (pairingError != null) {
                                            Text(
                                                text = pairingError,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberWarning
                                            )
                                        } else if (isBondingNow) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    color = CyanTelemetry,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Confirm the Android Bluetooth pairing popup…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyanTelemetry
                                                )
                                            }
                                        } else if (!isBondedNow) {
                                            Text(
                                                text = "Pair with Android for Classic devices or secure BLE devices. Some BLE bulbs connect via GATT without OS bonding.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary
                                            )
                                        }
                                        if (!isBondedNow) {
                                            Button(
                                                onClick = { startRealPairing(target) },
                                                enabled = !isBondingNow,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = VioletDeep,
                                                    contentColor = WhitePure
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("bt_pair_device_button")
                                            ) {
                                                Text(if (isBondingNow) "Waiting for Pairing…" else "Pair Device")
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Step B: Real Live Connection / GATT Verification
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MatteCardWhite,
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            verifyRes?.verified == true -> EmeraldSafe.copy(alpha = 0.55f)
                                            verifyRes != null -> CrimsonSos.copy(alpha = 0.55f)
                                            else -> EclipseTheme.palette.hairline
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "2. Live Hardware Check",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = InkPrimary
                                            )
                                            StatusPill(
                                                text = when {
                                                    isVerifyingConnection -> "Connecting…"
                                                    verifyRes?.verified == true -> "Verified"
                                                    verifyRes != null -> "No Response"
                                                    else -> "Not Tested"
                                                },
                                                accentColor = when {
                                                    isVerifyingConnection -> CyanTelemetry
                                                    verifyRes?.verified == true -> EmeraldSafe
                                                    verifyRes != null -> CrimsonSos
                                                    else -> InkSecondary
                                                }
                                            )
                                        }

                                        if (isVerifyingConnection) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    color = CyanTelemetry,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Connecting over BLE GATT / Audio profile & discovering services…",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyanTelemetry
                                                )
                                            }
                                        } else if (verifyRes != null) {
                                            Text(
                                                text = verifyRes.profileSummary,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (verifyRes.verified) EmeraldSafe else AmberWarning
                                            )
                                            if (!verifyRes.errorDetail.isNullOrBlank()) {
                                                Text(
                                                    text = verifyRes.errorDetail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = InkSecondary
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Runs a real BLE GATT (TRANSPORT_LE) or A2DP audio check to confirm the device responds.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { startRealVerification(target, selectedType) },
                                            enabled = !isVerifyingConnection && !isBondingNow,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("bt_verify_connection_button")
                                        ) {
                                            Text(
                                                if (verifyRes == null) "Verify Live Connection" else "Retry Connection Check",
                                                color = CyanTelemetry
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                val readyToConfigure = (verifyRes?.verified == true) || isBondedNow
                                Button(
                                    onClick = { btStep = BtSetupStep.CONFIGURE },
                                    enabled = readyToConfigure && !isBondingNow && !isVerifyingConnection,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VioletDeep,
                                        contentColor = WhitePure
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("bt_continue_to_configure_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        when {
                                            verifyRes?.verified == true -> "Continue to Device Setup"
                                            isBondedNow -> "Continue (Paired Device)"
                                            else -> "Pair or Verify Connection First"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    btStep == BtSetupStep.CONFIGURE -> {
                        val target = selectedBtDevice
                        if (target == null) {
                            btStep = BtSetupStep.SCAN
                        } else {
                            GlassCard(
                                highlighted = true,
                                accentColor = EmeraldSafe,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "CONFIGURE BLUETOOTH DEVICE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldSafe
                                    )
                                    TextButton(onClick = { btStep = BtSetupStep.PAIR_VERIFY }) {
                                        Text("Back", color = OrchidGlow)
                                    }
                                }
                                Text(
                                    text = "${target.address} • ${verificationResult?.profileSummary ?: "Paired Bluetooth Device"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = deviceName,
                                    onValueChange = { deviceName = it },
                                    label = { Text("Device Name (e.g. Living Room TV, Desk Lamp)") },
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
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(QuickRoomPresets) { preset ->
                                        FilterChip(
                                            selected = roomName.equals(preset, ignoreCase = true),
                                            onClick = { roomName = preset },
                                            label = { Text(preset) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VioletDeep,
                                                selectedLabelColor = WhitePure,
                                                containerColor = MatteCardWhite,
                                                labelColor = InkSecondary
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Device Category",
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
                                Button(
                                    onClick = {
                                        val finalName = deviceName.trim().ifBlank { selectedType.label }
                                        val finalRoom = roomName.trim().ifBlank { "Living Room" }
                                        onLinkDevice(
                                            finalName,
                                            finalRoom,
                                            selectedType,
                                            target.address,
                                            "BLUETOOTH",
                                            "",
                                            LanDeviceClient.DEFAULT_PORT,
                                            openedFromSensors
                                        )
                                        onDismiss()
                                    },
                                    enabled = deviceName.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VioletDeep,
                                        contentColor = WhitePure
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("confirm_link_device_button")
                                ) {
                                    Text("Finish & Link ${selectedType.label}")
                                }
                            }
                        }
                    }
                }
            } else {
                // Manual Local Wi-Fi / LAN Device Setup
                GlassCard(
                    highlighted = true,
                    accentColor = VioletPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "LOCAL WI-FI / LAN DEVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = OrchidGlow
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deviceName,
                        onValueChange = { deviceName = it },
                        label = { Text("Device Name (e.g. Living Room TV, Shelly Plug)") },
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
                                    "Enter local IP for direct LAN HTTP commands & status probes"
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

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Device Category",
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
                    val canLink = deviceName.isNotBlank() && (trimmedIp.isEmpty() || (isIpValid && isPortValid))
                    Button(
                        onClick = {
                            val finalName = deviceName.trim().ifBlank { selectedType.label }
                            val finalRoom = roomName.trim().ifBlank { "Living Room" }
                            val finalIp = if (trimmedIp.isEmpty()) "" else trimmedIp
                            val finalPort = if (trimmedIp.isEmpty()) {
                                LanDeviceClient.DEFAULT_PORT
                            } else {
                                parsedPort ?: LanDeviceClient.DEFAULT_PORT
                            }
                            onLinkDevice(
                                finalName,
                                finalRoom,
                                selectedType,
                                "",
                                "MANUAL",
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
                        Text("Link ${selectedType.label}")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private fun signalLabelForRssi(rssi: Int): String = when {
    rssi >= -55 -> "Strong"
    rssi >= -72 -> "Good"
    rssi >= -85 -> "Fair"
    else -> "Weak"
}

private fun signalColorForRssi(rssi: Int): Color = when {
    rssi >= -65 -> EmeraldSafe
    rssi >= -82 -> AmberWarning
    else -> CrimsonSos
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val VioletPrimary: Color @Composable get() = EclipseTheme.palette.primary
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
