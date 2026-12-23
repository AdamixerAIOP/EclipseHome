package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.BluetoothDeviceManager
import com.adamixeraiop.android.eclipsehome.core.LanProtocol
import com.adamixeraiop.android.eclipsehome.core.SamsungTvApp
import com.adamixeraiop.android.eclipsehome.core.SamsungTvKey
import com.adamixeraiop.android.eclipsehome.core.SamsungTvTokenStore
import com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSosDeep
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

fun iconForDeviceType(type: DeviceType, powerOn: Boolean): ImageVector = when (type) {
    DeviceType.TV -> Icons.Rounded.Tv
    DeviceType.AIR_CONDITIONER -> Icons.Rounded.AcUnit
    DeviceType.LIGHT -> Icons.Rounded.Lightbulb
    DeviceType.THERMOSTAT -> Icons.Rounded.Thermostat
    DeviceType.LOCK -> if (powerOn) Icons.Rounded.Lock else Icons.Rounded.LockOpen
    DeviceType.PLUG -> Icons.Rounded.Power
    DeviceType.CAMERA -> Icons.Rounded.CameraAlt
    DeviceType.SPEAKER -> Icons.Rounded.Speaker
    DeviceType.FAN_PURIFIER -> Icons.Rounded.Air
    DeviceType.SENSOR_HUB -> Icons.Rounded.Sensors
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceToolsSheet(
    device: SmartDevice,
    readOnlyOffline: Boolean,
    aiOffline: Boolean = readOnlyOffline,
    isPremium: Boolean = false,
    isGeneratingCustomFunction: Boolean = false,
    lanStatus: String? = null,
    onTestLan: () -> Unit = {},
    onPairSamsungTv: () -> Unit = {},
    onSendSamsungTvKey: (SamsungTvKey, Map<String, String>, Long?) -> Unit = { _, _, _ -> },
    onLaunchSamsungTvApp: (SamsungTvApp) -> Unit = {},
    onUpdateLocalConnection: (
        ipAddress: String,
        ipPort: Int,
        lanProtocolId: String,
        customOnUrl: String,
        customOffUrl: String,
        macAddress: String,
        bluetoothAddress: String
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onApplyCustomFunction: (CustomDeviceFunction) -> Unit = {},
    onAddCustomFunction: (String, String, Boolean, Long?, String) -> Unit = { _, _, _, _, _ -> },
    onGenerateCustomFunctionWithUranium: (String) -> Unit = {},
    onRequestUpgrade: () -> Unit = {},
    onDismiss: () -> Unit,
    onUpdateTools: (powerOn: Boolean, numericValue: Long, toolsMap: Map<String, String>) -> Unit,
    onUnlinkDevice: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val type = device.parsedType
    val tools = device.parsedTools
    val customFunctions = device.parsedCustomFunctions
    var showAddFunctionDialog by remember { mutableStateOf(false) }
    var uraniumFunctionPrompt by remember { mutableStateOf("") }

    fun applyChange(
        powerOn: Boolean = device.powerOn,
        numericValue: Long = device.numericValue,
        updates: Map<String, String> = emptyMap()
    ) {
        if (readOnlyOffline) return
        val next = tools.toMutableMap().apply { putAll(updates) }
        onUpdateTools(powerOn, numericValue, next)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = iconForDeviceType(type, device.powerOn),
                        contentDescription = type.label,
                        tint = if (device.powerOn) OrchidGlow else InkSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${device.room} • ${type.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            if (device.isBluetoothLinked) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Bluetooth,
                                    contentDescription = "Bluetooth Linked",
                                    tint = CyanTelemetry,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
                Switch(
                    checked = device.powerOn,
                    onCheckedChange = { applyChange(powerOn = it) },
                    enabled = !readOnlyOffline,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = WhitePure,
                        checkedTrackColor = VioletPrimary,
                        uncheckedThumbColor = MatteCardWhite,
                        uncheckedTrackColor = SwitchTrackOff,
                        uncheckedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("tools_power_switch")
                )
            }

            StatusPill(
                text = device.statusText.ifBlank { if (device.powerOn) "Active" else "Standby" },
                accentColor = if (device.powerOn) CyanTelemetry else InkSecondary
            )

            LocalConnectionPanel(
                device = device,
                readOnlyOffline = readOnlyOffline,
                liveStatus = lanStatus,
                onTestConnection = onTestLan,
                onPairSamsungTv = onPairSamsungTv,
                onSaveConnection = onUpdateLocalConnection
            )

            when (type) {
                DeviceType.TV -> TvToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) },
                    onPairSamsungTv = onPairSamsungTv,
                    onSendTvKey = onSendSamsungTvKey,
                    onLaunchTvApp = onLaunchSamsungTvApp
                )
                DeviceType.AIR_CONDITIONER -> AirConditionerToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.LIGHT -> LightToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.THERMOSTAT -> ThermostatToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.LOCK -> LockToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.PLUG -> PlugToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.CAMERA -> CameraToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.SPEAKER -> SpeakerToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.FAN_PURIFIER -> PurifierToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
                DeviceType.SENSOR_HUB -> SensorHubToolDeck(
                    device = device,
                    tools = tools,
                    readOnly = readOnlyOffline,
                    onApply = { power, num, map -> applyChange(power, num, map) }
                )
            }

            // Custom Device Functions created via Eclipse AI 5 Uranium or manually
            GlassCard(
                highlighted = customFunctions.isNotEmpty(),
                accentColor = OrchidGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_functions_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = OrchidGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CUSTOM DEVICE FUNCTIONS (URANIUM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = OrchidGlow
                        )
                    }
                    if (!readOnlyOffline) {
                        TextButton(
                            onClick = {
                                if (isPremium) showAddFunctionDialog = true else onRequestUpgrade()
                            },
                            modifier = Modifier.testTag("add_custom_function_button")
                        ) {
                            if (!isPremium) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = OrchidGlow)
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(if (isPremium) "+ Add Preset" else "Pro", color = OrchidGlow)
                        }
                    }
                }
                if (customFunctions.isEmpty()) {
                    Text(
                        text = if (isPremium) {
                            "No custom functions yet. Describe one below to generate with Eclipse AI 5 Uranium or tap '+ Add Preset'."
                        } else {
                            "Upgrade to EclipseHome Premium to craft custom AI functions for your linked devices with Eclipse AI 5 Uranium."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(customFunctions, key = { it.id }) { fn ->
                            FilledTonalButton(
                                onClick = { if (!readOnlyOffline) onApplyCustomFunction(fn) },
                                enabled = !readOnlyOffline,
                                modifier = Modifier.testTag("custom_fn_${fn.id}")
                            ) {
                                Text(fn.name)
                            }
                        }
                    }
                }
                if (isPremium && !aiOffline) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = uraniumFunctionPrompt,
                        onValueChange = { uraniumFunctionPrompt = it },
                        label = { Text("Describe custom function for Uranium AI…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("uranium_custom_fn_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val goal = uraniumFunctionPrompt
                            uraniumFunctionPrompt = ""
                            onGenerateCustomFunctionWithUranium(goal)
                        },
                        enabled = !isGeneratingCustomFunction && uraniumFunctionPrompt.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VioletDeep,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("uranium_generate_custom_fn_button")
                    ) {
                        if (isGeneratingCustomFunction) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Creating with Eclipse AI 5 Uranium…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate Function with Eclipse AI 5 Uranium")
                        }
                    }
                }
            }

            if (!readOnlyOffline) {
                TextButton(
                    onClick = {
                        onUnlinkDevice()
                        onDismiss()
                    },
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("unlink_device_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Unlink device",
                        tint = CrimsonSos,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unlink Device", color = CrimsonSos)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddFunctionDialog) {
        var fnName by remember { mutableStateOf("") }
        var fnDesc by remember { mutableStateOf("") }
        var fnPower by remember { mutableStateOf(true) }
        var fnNum by remember { mutableStateOf(device.numericValue.toString()) }
        var fnMode by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddFunctionDialog = false },
            containerColor = MatteSheetSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            title = { Text("Add Custom Function to ${device.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fnName,
                        onValueChange = { fnName = it },
                        label = { Text("Function Name (e.g. Cinema Dim)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fnDesc,
                        onValueChange = { fnDesc = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToolToggleRow("Target Power On", fnPower, true) { fnPower = it }
                    OutlinedTextField(
                        value = fnNum,
                        onValueChange = { fnNum = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Target Value (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fnMode,
                        onValueChange = { fnMode = it },
                        label = { Text("Mode / Input / Color (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomFunction(
                            fnName,
                            fnDesc,
                            fnPower,
                            fnNum.toLongOrNull(),
                            fnMode
                        )
                        showAddFunctionDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletDeep,
                        contentColor = WhitePure
                    )
                ) {
                    Text("Save Function")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFunctionDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun TvToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit,
    onPairSamsungTv: () -> Unit = {},
    onSendTvKey: (SamsungTvKey, Map<String, String>, Long?) -> Unit = { _, _, _ -> },
    onLaunchTvApp: (SamsungTvApp) -> Unit = {}
) {
    val context = LocalContext.current
    val isSamsung = LanProtocol.fromId(tools["lanProtocol"]) == LanProtocol.SAMSUNG_TIZEN && device.isIpLinked
    val isSamsungPaired = remember(device.id, device.ipAddress, tools["macAddress"], tools["samsungPaired"]) {
        isSamsung && (SamsungTvTokenStore.hasToken(context, device.ipAddress, tools["macAddress"].orEmpty()) ||
            tools["samsungPaired"] == "true")
    }
    val muted = tools["muted"] == "true"
    val channel = tools["channel"]?.toIntOrNull() ?: 12
    val input = tools["input"] ?: "HDMI 1"
    val pictureMode = tools["pictureMode"] ?: "Cinema"
    val playback = tools["playback"] ?: "Playing"
    var volumePos by remember(device.id, device.numericValue) {
        mutableFloatStateOf(device.numericValue.coerceIn(0L, 100L).toFloat())
    }

    fun sendKey(key: SamsungTvKey, updates: Map<String, String> = emptyMap(), nextVol: Long? = null) {
        if (readOnly) return
        if (isSamsung) {
            onSendTvKey(key, updates, nextVol)
        } else {
            val nextPower = if (key == SamsungTvKey.POWER_OFF) false else true
            onApply(nextPower, nextVol ?: device.numericValue, updates + ("lastKey" to key.label))
        }
    }

    GlassCard(highlighted = device.powerOn, accentColor = VioletPrimary, modifier = Modifier.fillMaxWidth()) {
        if (isSamsung) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPill(
                    text = if (isSamsungPaired) "Samsung TV Paired" else "Tap Pair on TV",
                    accentColor = if (isSamsungPaired) EmeraldSafe else AmberWarning
                )
                OutlinedButton(
                    onClick = onPairSamsungTv,
                    enabled = !readOnly,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_deck_pair_samsung_button")
                ) {
                    Text(if (isSamsungPaired) "Re-pair" else "Pair TV", color = OrchidGlow)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Power / Mute / Volume / Channel Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val targetPower = !device.powerOn
                    if (isSamsung) {
                        onApply(targetPower, device.numericValue, mapOf("lastKey" to if (targetPower) "Power ON" else "Power OFF"))
                    } else {
                        onApply(targetPower, device.numericValue, emptyMap())
                    }
                },
                enabled = !readOnly,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tv_power_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (device.powerOn) "Power Off TV" else "Wake TV",
                    tint = if (device.powerOn) EmeraldSafe else AmberWarning,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (device.powerOn) "Off" else "Wake", color = InkPrimary)
            }
            OutlinedButton(
                onClick = { sendKey(SamsungTvKey.MUTE, mapOf("muted" to (!muted).toString())) },
                enabled = !readOnly,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tv_mute_button")
            ) {
                Icon(
                    imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    tint = if (muted) AmberWarning else CyanTelemetry,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (muted) "Unmute" else "Mute", color = if (muted) AmberWarning else InkPrimary)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val nextVol = (device.numericValue - 1).coerceAtLeast(0L)
                        volumePos = nextVol.toFloat()
                        sendKey(SamsungTvKey.VOL_DOWN, mapOf("muted" to "false"), nextVol)
                    },
                    enabled = !readOnly,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_vol_down_button")
                ) { Text("VOL −") }
                OutlinedButton(
                    onClick = {
                        val nextVol = (device.numericValue + 1).coerceAtMost(100L)
                        volumePos = nextVol.toFloat()
                        sendKey(SamsungTvKey.VOL_UP, mapOf("muted" to "false"), nextVol)
                    },
                    enabled = !readOnly,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_vol_up_button")
                ) { Text("VOL +") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val nextCh = (channel - 1).coerceAtLeast(1)
                        sendKey(SamsungTvKey.CH_DOWN, mapOf("channel" to nextCh.toString()))
                    },
                    enabled = !readOnly,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_ch_down_button")
                ) { Text("CH −") }
                OutlinedButton(
                    onClick = {
                        val nextCh = (channel + 1).coerceAtMost(999)
                        sendKey(SamsungTvKey.CH_UP, mapOf("channel" to nextCh.toString()))
                    },
                    enabled = !readOnly,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_ch_up_button")
                ) { Text("CH +") }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("VOL", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = volumePos,
                onValueChange = { volumePos = it },
                onValueChangeFinished = {
                    val targetVol = volumePos.toLong()
                    val volKey = if (targetVol >= device.numericValue) SamsungTvKey.VOL_UP else SamsungTvKey.VOL_DOWN
                    if (isSamsung) {
                        onSendTvKey(volKey, mapOf("muted" to "false"), targetVol)
                    } else {
                        onApply(device.powerOn, targetVol, mapOf("muted" to "false"))
                    }
                },
                enabled = !readOnly,
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = VioletDeep,
                    activeTrackColor = VioletPrimary,
                    inactiveTrackColor = LavenderSoftWash
                ),
                modifier = Modifier.weight(1f)
            )
            Text("${volumePos.toInt()}", style = MaterialTheme.typography.labelMedium, color = VioletDeep)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("INPUT SOURCE", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val sources = listOf(
                "HDMI 1" to SamsungTvKey.HDMI1,
                "HDMI 2" to SamsungTvKey.HDMI2,
                "HDMI 3" to SamsungTvKey.HDMI3,
                "HDMI 4" to SamsungTvKey.HDMI4,
                "Live TV" to SamsungTvKey.TV,
                "Source" to SamsungTvKey.SOURCE
            )
            items(sources) { (srcLabel, srcKey) ->
                FilterChip(
                    selected = input == srcLabel,
                    onClick = { sendKey(srcKey, mapOf("input" to srcLabel)) },
                    enabled = !readOnly,
                    label = { Text(srcLabel) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("REMOTE D-PAD & NAVIGATION", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
        Spacer(modifier = Modifier.height(6.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = { sendKey(SamsungTvKey.UP) },
                enabled = !readOnly,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up") }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { sendKey(SamsungTvKey.LEFT) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Left") }
                Button(
                    onClick = { sendKey(SamsungTvKey.ENTER) },
                    enabled = !readOnly,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_ok_button")
                ) { Text("OK") }
                FilledTonalButton(
                    onClick = { sendKey(SamsungTvKey.RIGHT) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Right") }
            }
            FilledTonalButton(
                onClick = { sendKey(SamsungTvKey.DOWN) },
                enabled = !readOnly,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down") }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.RETURN) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Back")
                }
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.HOME) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Home")
                }
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.MENU) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Menu")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.REWIND) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Icon(Icons.Rounded.FastRewind, contentDescription = "Rewind", modifier = Modifier.size(18.dp)) }
                OutlinedButton(
                    onClick = {
                        val nextPlay = if (playback == "Playing") "Paused" else "Playing"
                        sendKey(
                            if (playback == "Playing") SamsungTvKey.PAUSE else SamsungTvKey.PLAY,
                            mapOf("playback" to nextPlay)
                        )
                    },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        if (playback == "Playing") Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.STOP, mapOf("playback" to "Stopped")) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(18.dp)) }
                OutlinedButton(
                    onClick = { sendKey(SamsungTvKey.FF) },
                    enabled = !readOnly,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Icon(Icons.Rounded.FastForward, contentDescription = "Fast Forward", modifier = Modifier.size(18.dp)) }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Apps, contentDescription = null, tint = OrchidGlow, modifier = Modifier.size(16.dp))
            Text("STREAMING APPS", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SamsungTvApp.entries) { tvApp ->
                FilterChip(
                    selected = tools["lastApp"] == tvApp.label,
                    onClick = {
                        if (isSamsung) {
                            onLaunchTvApp(tvApp)
                        } else {
                            onApply(true, device.numericValue, mapOf("lastApp" to tvApp.label, "input" to tvApp.label))
                        }
                    },
                    enabled = !readOnly,
                    label = { Text(tvApp.label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tv_app_${tvApp.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("PICTURE MODE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Cinema", "Vivid", "Game", "Eco")) { pic ->
                FilterChip(
                    selected = pictureMode == pic,
                    onClick = { onApply(device.powerOn, device.numericValue, mapOf("pictureMode" to pic)) },
                    enabled = !readOnly,
                    label = { Text(pic) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun AirConditionerToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val mode = tools["mode"] ?: "Cool"
    val fanSpeed = tools["fanSpeed"] ?: "Auto"
    val swing = tools["swing"] == "On"
    val ecoSleep = tools["ecoSleep"] == "true"

    GlassCard(highlighted = device.powerOn, accentColor = CyanTelemetry, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Target Temperature", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onApply(true, (device.numericValue - 1).coerceAtLeast(16L), emptyMap()) },
                    enabled = !readOnly,
                    modifier = Modifier.testTag("ac_temp_down")
                ) { Text("−", style = MaterialTheme.typography.headlineSmall, color = CyanTelemetry) }
                Text(
                    text = "${device.numericValue}°C",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = CyanTelemetry
                )
                IconButton(
                    onClick = { onApply(true, (device.numericValue + 1).coerceAtMost(30L), emptyMap()) },
                    enabled = !readOnly,
                    modifier = Modifier.testTag("ac_temp_up")
                ) { Text("+", style = MaterialTheme.typography.headlineSmall, color = CyanTelemetry) }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("CLIMATE MODE", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Cool", "Heat", "Dry", "Fan", "Auto")) { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { onApply(true, device.numericValue, mapOf("mode" to m)) },
                    enabled = !readOnly,
                    label = { Text(m) },
                    modifier = Modifier.testTag("ac_mode_$m")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("FAN SPEED", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Auto", "Low", "Med", "High", "Turbo")) { spd ->
                FilterChip(
                    selected = fanSpeed == spd,
                    onClick = { onApply(true, device.numericValue, mapOf("fanSpeed" to spd)) },
                    enabled = !readOnly,
                    label = { Text(spd) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ToolToggleRow("Louver Swing", swing, !readOnly) {
            onApply(true, device.numericValue, mapOf("swing" to if (it) "On" else "Off"))
        }
        ToolToggleRow("Eco Sleep Mode", ecoSleep, !readOnly) {
            onApply(true, device.numericValue, mapOf("ecoSleep" to it.toString()))
        }
    }
}

@Composable
private fun LightToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val preset = tools["colorPreset"] ?: "Orchid Violet"
    val nightTimer = tools["nightTimer"] ?: "Off"
    var briPos by remember(device.id, device.numericValue) {
        mutableFloatStateOf(device.numericValue.coerceIn(5L, 100L).toFloat())
    }
    var kelvinPos by remember(device.id, tools["kelvin"]) {
        mutableFloatStateOf((tools["kelvin"]?.toFloatOrNull() ?: 3500f).coerceIn(2700f, 6500f))
    }

    GlassCard(highlighted = device.powerOn, accentColor = VioletPrimary, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Brightness", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = briPos,
                onValueChange = { briPos = it },
                onValueChangeFinished = { onApply(true, briPos.toLong(), emptyMap()) },
                enabled = !readOnly,
                valueRange = 5f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = VioletDeep,
                    activeTrackColor = VioletPrimary,
                    inactiveTrackColor = LavenderSoftWash
                ),
                modifier = Modifier.weight(1f)
            )
            Text("${briPos.toInt()}%", style = MaterialTheme.typography.labelMedium, color = VioletDeep)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Color Temp", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            Spacer(modifier = Modifier.width(10.dp))
            Slider(
                value = kelvinPos,
                onValueChange = { kelvinPos = it },
                onValueChangeFinished = {
                    onApply(true, device.numericValue, mapOf("kelvin" to kelvinPos.toInt().toString()))
                },
                enabled = !readOnly,
                valueRange = 2700f..6500f,
                colors = SliderDefaults.colors(
                    thumbColor = CyanTelemetry,
                    activeTrackColor = CyanTelemetry,
                    inactiveTrackColor = LavenderSoftWash
                ),
                modifier = Modifier.weight(1f)
            )
            Text("${kelvinPos.toInt()}K", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text("COLOR PRESETS", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Warm White", "Orchid Violet", "Cyan Ice", "Sunset Amber", "Night Red")) { p ->
                FilterChip(
                    selected = preset == p,
                    onClick = { onApply(true, device.numericValue, mapOf("colorPreset" to p)) },
                    enabled = !readOnly,
                    label = { Text(p) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text("SLEEP TIMER", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Off", "15m", "30m", "1h")) { t ->
                FilterChip(
                    selected = nightTimer == t,
                    onClick = { onApply(device.powerOn, device.numericValue, mapOf("nightTimer" to t)) },
                    enabled = !readOnly,
                    label = { Text(t) }
                )
            }
        }
    }
}

@Composable
private fun ThermostatToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val hvacMode = tools["hvacMode"] ?: "Auto"
    val fanCirculate = tools["fanCirculate"] ?: "Auto"
    val ecoHold = tools["ecoHold"] == "true"

    GlassCard(highlighted = device.powerOn, accentColor = CyanTelemetry, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Setpoint", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onApply(true, (device.numericValue - 1).coerceAtLeast(15L), emptyMap()) },
                    enabled = !readOnly
                ) { Text("−", style = MaterialTheme.typography.headlineSmall, color = CyanTelemetry) }
                Text("${device.numericValue}°C", style = MaterialTheme.typography.headlineSmall, color = CyanTelemetry)
                IconButton(
                    onClick = { onApply(true, (device.numericValue + 1).coerceAtMost(30L), emptyMap()) },
                    enabled = !readOnly
                ) { Text("+", style = MaterialTheme.typography.headlineSmall, color = CyanTelemetry) }
            }
        }
        Text("HVAC MODE", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Heat", "Cool", "Auto", "Off")) { m ->
                FilterChip(
                    selected = hvacMode == m,
                    onClick = { onApply(m != "Off", device.numericValue, mapOf("hvacMode" to m)) },
                    enabled = !readOnly,
                    label = { Text(m) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("FAN", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Auto", "Circulate").forEach { f ->
                FilterChip(
                    selected = fanCirculate == f,
                    onClick = { onApply(device.powerOn, device.numericValue, mapOf("fanCirculate" to f)) },
                    enabled = !readOnly,
                    label = { Text(f) }
                )
            }
        }
        ToolToggleRow("Eco Hold", ecoHold, !readOnly) {
            onApply(device.powerOn, device.numericValue, mapOf("ecoHold" to it.toString()))
        }
    }
}

@Composable
private fun LockToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val autoLock = tools["autoLock"] == "true"
    val guestPin = tools["guestPin"] ?: "Disabled"
    val doorState = tools["doorState"] ?: "Closed"

    GlassCard(
        highlighted = true,
        accentColor = if (device.powerOn) EmeraldSafe else CrimsonSos,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Door Sensor: $doorState", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                val nextLocked = !device.powerOn
                onApply(nextLocked, if (nextLocked) 100L else 0L, emptyMap())
            },
            enabled = !readOnly,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (device.powerOn) CrimsonSosDeep else VioletDeep,
                contentColor = WhitePure
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("lock_toggle_button")
        ) {
            Icon(if (device.powerOn) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (device.powerOn) "Unlock Door" else "Lock & Arm Door")
        }
        Spacer(modifier = Modifier.height(10.dp))
        ToolToggleRow("Auto-Lock After 30s", autoLock, !readOnly) {
            onApply(device.powerOn, device.numericValue, mapOf("autoLock" to it.toString()))
        }
        Text("ONE-TIME GUEST PASS", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Disabled", "Active (15m)").forEach { pin ->
                FilterChip(
                    selected = guestPin == pin,
                    onClick = { onApply(device.powerOn, device.numericValue, mapOf("guestPin" to pin)) },
                    enabled = !readOnly,
                    label = { Text(pin) }
                )
            }
        }
    }
}

@Composable
private fun PlugToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val overloadGuard = tools["overloadGuard"] == "true"
    val autoOff = tools["autoOff"] ?: "Off"

    GlassCard(highlighted = device.powerOn, accentColor = VioletPrimary, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Live Power Draw: ${if (device.powerOn) device.numericValue.coerceAtLeast(15L) else 0} W",
            style = MaterialTheme.typography.titleMedium,
            color = CyanTelemetry
        )
        Spacer(modifier = Modifier.height(8.dp))
        ToolToggleRow("Surge & Overload Guard", overloadGuard, !readOnly) {
            onApply(device.powerOn, device.numericValue, mapOf("overloadGuard" to it.toString()))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("AUTO-OFF TIMER", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Off", "30m", "1h", "2h")) { t ->
                FilterChip(
                    selected = autoOff == t,
                    onClick = { onApply(device.powerOn, device.numericValue, mapOf("autoOff" to t)) },
                    enabled = !readOnly,
                    label = { Text(t) }
                )
            }
        }
    }
}

@Composable
private fun CameraToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val nightVision = tools["nightVision"] ?: "Auto"
    val motionAlerts = tools["motionAlerts"] == "true"
    val twoWayMic = tools["twoWayMic"] == "Live"
    val siren = tools["siren"] == "On"

    GlassCard(highlighted = device.powerOn, accentColor = CyanTelemetry, modifier = Modifier.fillMaxWidth()) {
        Text("NIGHT VISION", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Auto", "On", "Off").forEach { nv ->
                FilterChip(
                    selected = nightVision == nv,
                    onClick = { onApply(true, device.numericValue, mapOf("nightVision" to nv)) },
                    enabled = !readOnly,
                    label = { Text(nv) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        ToolToggleRow("Motion Detection Alerts", motionAlerts, !readOnly) {
            onApply(device.powerOn, device.numericValue, mapOf("motionAlerts" to it.toString()))
        }
        ToolToggleRow("Two-Way Microphone", twoWayMic, !readOnly) {
            onApply(device.powerOn, device.numericValue, mapOf("twoWayMic" to if (it) "Live" else "Muted"))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { onApply(true, device.numericValue, mapOf("siren" to if (siren) "Off" else "On")) },
            enabled = !readOnly,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (siren) AmberWarning else CrimsonSosDeep,
                contentColor = WhitePure
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (siren) "Silence Deterrent Siren" else "Trigger Deterrent Siren")
        }
    }
}

@Composable
private fun SpeakerToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val muted = tools["muted"] == "true"
    val playback = tools["playback"] ?: "Paused"
    val eqMode = tools["eqMode"] ?: "Balanced"
    var volPos by remember(device.id, device.numericValue) {
        mutableFloatStateOf(device.numericValue.coerceIn(0L, 100L).toFloat())
    }

    GlassCard(highlighted = device.powerOn, accentColor = VioletPrimary, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onApply(true, device.numericValue, mapOf("muted" to (!muted).toString())) },
                enabled = !readOnly
            ) {
                Icon(
                    if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    tint = if (muted) AmberWarning else CyanTelemetry
                )
            }
            Slider(
                value = volPos,
                onValueChange = { volPos = it },
                onValueChangeFinished = { onApply(true, volPos.toLong(), mapOf("muted" to "false")) },
                enabled = !readOnly,
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = VioletDeep,
                    activeTrackColor = VioletPrimary,
                    inactiveTrackColor = LavenderSoftWash
                ),
                modifier = Modifier.weight(1f)
            )
            Text("${volPos.toInt()}%", style = MaterialTheme.typography.labelMedium, color = VioletDeep)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onApply(true, device.numericValue, mapOf("playback" to "Playing")) },
                enabled = !readOnly
            ) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous") }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = {
                    val next = if (playback == "Playing") "Paused" else "Playing"
                    onApply(true, device.numericValue, mapOf("playback" to next))
                },
                enabled = !readOnly,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                )
            ) {
                Icon(
                    if (playback == "Playing") Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause"
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (playback == "Playing") "Pause" else "Play")
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = { onApply(true, device.numericValue, mapOf("playback" to "Playing")) },
                enabled = !readOnly
            ) { Icon(Icons.Rounded.SkipNext, contentDescription = "Next") }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("EQ PROFILE", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Balanced", "Bass Boost", "Vocal", "Cinema")) { eq ->
                FilterChip(
                    selected = eqMode == eq,
                    onClick = { onApply(true, device.numericValue, mapOf("eqMode" to eq)) },
                    enabled = !readOnly,
                    label = { Text(eq) }
                )
            }
        }
    }
}

@Composable
private fun PurifierToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val mode = tools["mode"] ?: "Auto"
    val ionizer = tools["ionizer"] == "true"
    val filterPct = tools["filterPct"] ?: "96"

    GlassCard(highlighted = device.powerOn, accentColor = EmeraldSafe, modifier = Modifier.fillMaxWidth()) {
        Text("FAN SPEED", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1L..5L).forEach { spd ->
                FilterChip(
                    selected = device.numericValue == spd,
                    onClick = { onApply(true, spd, mapOf("mode" to "Manual")) },
                    enabled = !readOnly,
                    label = { Text("$spd") }
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("MODE", style = MaterialTheme.typography.labelSmall, color = CyanTelemetry)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Auto", "Sleep", "Turbo").forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { onApply(true, device.numericValue, mapOf("mode" to m)) },
                    enabled = !readOnly,
                    label = { Text(m) }
                )
            }
        }
        ToolToggleRow("Plasma Ionizer", ionizer, !readOnly) {
            onApply(true, device.numericValue, mapOf("ionizer" to it.toString()))
        }
        Text("HEPA Filter Remaining: $filterPct%", style = MaterialTheme.typography.bodySmall, color = EmeraldSafe)
    }
}

@Composable
private fun SensorHubToolDeck(
    device: SmartDevice,
    tools: Map<String, String>,
    readOnly: Boolean,
    onApply: (Boolean, Long, Map<String, String>) -> Unit
) {
    val interval = tools["intervalSec"] ?: "15"
    val battery = tools["batteryPct"] ?: "98"

    GlassCard(highlighted = device.powerOn, accentColor = CyanTelemetry, modifier = Modifier.fillMaxWidth()) {
        Text("REPORTING INTERVAL", style = MaterialTheme.typography.labelSmall, color = OrchidGlow)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("5", "15", "60").forEach { sec ->
                FilterChip(
                    selected = interval == sec,
                    onClick = { onApply(true, device.numericValue, mapOf("intervalSec" to sec)) },
                    enabled = !readOnly,
                    label = { Text("${sec}s") }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text("Hub Battery: $battery% • Linked to Sensors tab", style = MaterialTheme.typography.bodySmall, color = EmeraldSafe)
    }
}

@Composable
private fun ToolToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = WhitePure,
                checkedTrackColor = VioletPrimary,
                uncheckedThumbColor = MatteCardWhite,
                uncheckedTrackColor = SwitchTrackOff,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val LavenderSoftWash: Color @Composable get() = EclipseTheme.palette.lavenderWash
private val SwitchTrackOff: Color @Composable get() = EclipseTheme.palette.switchTrackOff
private val VioletPrimary: Color @Composable get() = EclipseTheme.palette.primary
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
