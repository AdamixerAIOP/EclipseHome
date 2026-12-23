package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.BluetoothDeviceManager
import com.adamixeraiop.android.eclipsehome.core.DiscoveredBluetoothDevice
import com.adamixeraiop.android.eclipsehome.core.DiscoveredLanDevice
import com.adamixeraiop.android.eclipsehome.core.LanDeviceClient
import com.adamixeraiop.android.eclipsehome.core.LanProtocol
import com.adamixeraiop.android.eclipsehome.core.SamsungTizenTvClient
import com.adamixeraiop.android.eclipsehome.core.SamsungTvInfo
import com.adamixeraiop.android.eclipsehome.core.SamsungTvTokenStore
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import androidx.compose.runtime.LaunchedEffect

@Composable
fun LocalConnectionPanel(
    device: SmartDevice,
    readOnlyOffline: Boolean,
    liveStatus: String?,
    onTestConnection: () -> Unit,
    onPairSamsungTv: () -> Unit = {},
    onSaveConnection: (
        ipAddress: String,
        ipPort: Int,
        lanProtocolId: String,
        customOnUrl: String,
        customOffUrl: String,
        macAddress: String,
        bluetoothAddress: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tools = device.parsedTools
    val currentProtocol = LanProtocol.fromId(tools["lanProtocol"])

    var expanded by remember(device.id) { mutableStateOf(!device.hasLocalEndpoint) }
    var selectedProtocol by remember(device.id, tools["lanProtocol"]) { mutableStateOf(currentProtocol) }
    var ipInput by remember(device.id, device.ipAddress) { mutableStateOf(device.ipAddress) }
    var portInput by remember(device.id, device.ipPort) {
        mutableStateOf(if (device.ipPort > 0) device.ipPort.toString() else selectedProtocol.defaultPort.toString())
    }
    var customOnUrl by remember(device.id, tools["customOnUrl"]) { mutableStateOf(tools["customOnUrl"].orEmpty()) }
    var customOffUrl by remember(device.id, tools["customOffUrl"]) { mutableStateOf(tools["customOffUrl"].orEmpty()) }
    var macInput by remember(device.id, tools["macAddress"]) { mutableStateOf(tools["macAddress"].orEmpty()) }
    var bleInput by remember(device.id, device.effectiveBluetoothAddress) {
        mutableStateOf(device.effectiveBluetoothAddress)
    }

    var scanningLan by remember { mutableStateOf(false) }
    var lanScanNote by remember { mutableStateOf<String?>(null) }
    val discoveredLan = remember { mutableStateListOf<DiscoveredLanDevice>() }
    val discoveredSamsungTvs = remember { mutableStateListOf<SamsungTvInfo>() }
    var bondedBt by remember { mutableStateOf<List<DiscoveredBluetoothDevice>>(emptyList()) }
    var showBondedBt by remember { mutableStateOf(false) }
    val hasSavedSamsungToken = remember(device.id, device.ipAddress, tools["macAddress"], liveStatus) {
        SamsungTvTokenStore.hasToken(context, device.ipAddress, tools["macAddress"].orEmpty()) ||
            tools["samsungPaired"] == "true"
    }

    LaunchedEffect(scanningLan) {
        if (scanningLan) {
            discoveredSamsungTvs.clear()
            val foundTvs = SamsungTizenTvClient.discoverSamsungTvsSsdp(timeoutMs = 2400)
            foundTvs.forEach { tv ->
                if (discoveredSamsungTvs.none { it.ip == tv.ip }) {
                    discoveredSamsungTvs.add(tv)
                }
            }
        }
    }

    DisposableEffect(scanningLan) {
        if (!scanningLan) {
            onDispose {}
        } else {
            discoveredLan.clear()
            lanScanNote = null
            val stop = LanDeviceClient.startLocalNsdDiscovery(
                context = context,
                onDeviceFound = { dev ->
                    if (discoveredLan.none { it.hostAddress == dev.hostAddress && it.port == dev.port }) {
                        discoveredLan.add(dev)
                    }
                },
                onError = { err ->
                    lanScanNote = err
                    scanningLan = false
                }
            )
            onDispose { stop() }
        }
    }

    val palette = EclipseTheme.palette

    GlassCard(
        highlighted = !device.hasLocalEndpoint,
        accentColor = if (device.hasLocalEndpoint) palette.accent else AmberWarning,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tools_local_connection_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.local_control_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.hasLocalEndpoint) palette.accent else AmberWarning
                )
                Spacer(modifier = Modifier.height(2.dp))
                val summary = buildString {
                    if (device.endpointLabel.isNotBlank()) {
                        append("${currentProtocol.displayName} • ${device.endpointLabel}")
                    }
                    if (device.isBluetoothLinked) {
                        if (isNotEmpty()) append(" + ")
                        append("BLE ${device.effectiveBluetoothAddress}")
                    }
                    if (isEmpty()) {
                        if (device.parsedType == DeviceType.SPEAKER) {
                            append(stringResource(R.string.local_control_bt_audio_ready))
                        } else {
                            append(stringResource(R.string.local_control_not_bound))
                        }
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    modifier = Modifier.testTag("tools_lan_endpoint_text")
                )
            }
            if (!readOnlyOffline) {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("tools_edit_local_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.local_control_configure),
                        tint = palette.glow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (expanded) stringResource(R.string.action_hide) else stringResource(R.string.local_control_configure),
                        color = palette.glow
                    )
                }
            }
        }

        if (!liveStatus.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                text = liveStatus,
                accentColor = when {
                    liveStatus.contains("OK", ignoreCase = true) ||
                        liveStatus.startsWith("Reachable", ignoreCase = true) ||
                        liveStatus.startsWith("Delivered", ignoreCase = true) -> EmeraldSafe
                    liveStatus.startsWith("Probing", ignoreCase = true) ||
                        liveStatus.startsWith("Sending", ignoreCase = true) -> palette.accent
                    else -> AmberWarning
                }
            )
        }

        if (device.hasLocalEndpoint && !expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !readOnlyOffline,
                    modifier = Modifier.testTag("tools_test_lan_button")
                ) {
                    Icon(Icons.Rounded.Lan, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.local_control_test_button), color = palette.glow)
                }
                if (currentProtocol == LanProtocol.SAMSUNG_TIZEN) {
                    Button(
                        onClick = onPairSamsungTv,
                        enabled = !readOnlyOffline,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryDeep,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier.testTag("samsung_pair_tv_button")
                    ) {
                        Text(if (hasSavedSamsungToken) "Re-pair TV" else "Pair on TV")
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded && !readOnlyOffline) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(modifier = Modifier.height(6.dp))

                // Quick discovery buttons: Local Wi-Fi (NSD) & Paired Bluetooth
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { scanningLan = !scanningLan },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("local_scan_wifi_button")
                    ) {
                        if (scanningLan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                        } else {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (scanningLan) stringResource(R.string.local_scan_stop) else stringResource(R.string.local_scan_wifi),
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            bondedBt = BluetoothDeviceManager.readBondedDevices(context)
                            showBondedBt = !showBondedBt
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("local_pick_bt_button")
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.local_pick_bluetooth), maxLines = 1)
                    }
                }

                if (!lanScanNote.isNullOrBlank()) {
                    Text(lanScanNote.orEmpty(), style = MaterialTheme.typography.bodySmall, color = AmberWarning)
                }

                if (discoveredSamsungTvs.isNotEmpty()) {
                    Text(
                        text = "Found Samsung Tizen TVs (${discoveredSamsungTvs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSafe
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(discoveredSamsungTvs, key = { "samsung_${it.ip}" }) { tv ->
                            FilterChip(
                                selected = ipInput == tv.ip && selectedProtocol == LanProtocol.SAMSUNG_TIZEN,
                                onClick = {
                                    ipInput = tv.ip
                                    portInput = SamsungTizenTvClient.DEFAULT_SECURE_PORT.toString()
                                    if (tv.wifiMac.isNotBlank()) macInput = tv.wifiMac
                                    selectedProtocol = LanProtocol.SAMSUNG_TIZEN
                                    scanningLan = false
                                },
                                label = { Text("${tv.name.take(18)} (${tv.ip})") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                modifier = Modifier.testTag("discovered_samsung_${tv.ip}")
                            )
                        }
                    }
                }

                if (discoveredLan.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.local_discovered_wifi_label, discoveredLan.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(discoveredLan, key = { "${it.hostAddress}:${it.port}" }) { found ->
                            FilterChip(
                                selected = ipInput == found.hostAddress,
                                onClick = {
                                    ipInput = found.hostAddress
                                    portInput = found.port.toString()
                                    selectedProtocol = found.suggestedProtocol
                                    scanningLan = false
                                },
                                label = { Text("${found.name.take(18)} (${found.hostAddress})") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            )
                        }
                    }
                }

                if (showBondedBt) {
                    if (bondedBt.isEmpty()) {
                        Text(
                            text = stringResource(R.string.local_no_bonded_bt),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(bondedBt, key = { it.address }) { bt ->
                                FilterChip(
                                    selected = bleInput.equals(bt.address, ignoreCase = true),
                                    onClick = {
                                        bleInput = bt.address
                                        showBondedBt = false
                                    },
                                    label = { Text("${bt.name.take(16)} (${bt.address.takeLast(5)})") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(14.dp))
                                    }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.local_protocol_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.glow
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LanProtocol.entries) { proto ->
                        FilterChip(
                            selected = selectedProtocol == proto,
                            onClick = {
                                selectedProtocol = proto
                                if (portInput.isBlank() || portInput == currentProtocol.defaultPort.toString() || portInput == "80" || portInput == "38899" || portInput == "55443" || portInput == "8060" || portInput == "8002" || portInput == "8001" || portInput == "9") {
                                    portInput = proto.defaultPort.toString()
                                }
                            },
                            label = { Text(proto.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primaryDeep,
                                selectedLabelColor = WhitePure
                            ),
                            modifier = Modifier.testTag("lan_protocol_${proto.id}")
                        )
                    }
                }
                Text(
                    text = selectedProtocol.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )

                if (selectedProtocol == LanProtocol.CUSTOM_WEBHOOK) {
                    OutlinedTextField(
                        value = customOnUrl,
                        onValueChange = { customOnUrl = it },
                        label = { Text(stringResource(R.string.local_custom_on_url)) },
                        placeholder = { Text("http://192.168.1.50/on?val={value}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_custom_on_url_input")
                    )
                    OutlinedTextField(
                        value = customOffUrl,
                        onValueChange = { customOffUrl = it },
                        label = { Text(stringResource(R.string.local_custom_off_url)) },
                        placeholder = { Text("http://192.168.1.50/off") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_custom_off_url_input")
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ipInput,
                            onValueChange = { ipInput = it },
                            label = { Text(stringResource(R.string.local_ip_label)) },
                            placeholder = { Text("192.168.1.42") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier
                                .weight(1.6f)
                                .testTag("local_ip_input")
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                            label = { Text(stringResource(R.string.local_port_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_port_input")
                        )
                    }
                }

                if (selectedProtocol == LanProtocol.WAKE_ON_LAN || selectedProtocol == LanProtocol.SAMSUNG_TIZEN) {
                    OutlinedTextField(
                        value = macInput,
                        onValueChange = { macInput = it },
                        label = {
                            Text(
                                if (selectedProtocol == LanProtocol.SAMSUNG_TIZEN) {
                                    "TV MAC Address (for Wake-on-LAN when TV is off)"
                                } else {
                                    stringResource(R.string.local_mac_label)
                                }
                            )
                        },
                        placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_mac_input")
                    )
                    if (selectedProtocol == LanProtocol.SAMSUNG_TIZEN) {
                        Text(
                            text = "Enable 'Power On with Mobile' in Samsung TV settings so Wake-on-LAN can turn it on and send queued commands.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = bleInput,
                    onValueChange = { bleInput = it },
                    label = { Text(stringResource(R.string.local_ble_mac_optional)) },
                    placeholder = { Text("A4:C1:38:12:34:56") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_ble_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val parsedPort = LanDeviceClient.parsePortOrDefault(portInput, selectedProtocol)
                                ?: selectedProtocol.defaultPort
                            onSaveConnection(
                                ipInput.trim(),
                                parsedPort,
                                selectedProtocol.id,
                                customOnUrl.trim(),
                                customOffUrl.trim(),
                                macInput.trim(),
                                bleInput.trim()
                            )
                            expanded = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryDeep,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("local_save_connection_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.local_save_link))
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        modifier = Modifier.testTag("tools_test_lan_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.local_test_short))
                    }
                }
            }
        }
    }
}
