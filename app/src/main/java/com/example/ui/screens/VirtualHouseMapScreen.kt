package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomDeviceFunction
import com.example.data.model.DeviceType
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.SensorType
import com.example.data.model.SmartDevice
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class VirtualMapMode(val label: String) {
    VIRTUAL_3D("3D Virtual"),
    FLOORPLAN_2D("2D Floorplan")
}

enum class VirtualHouseLayer(
    val label: String,
    val icon: ImageVector
) {
    LIGHTING("Lighting", Icons.Rounded.Lightbulb),
    TEMPERATURE("Temperature", Icons.Rounded.Thermostat),
    AIR_QUALITY("Air quality", Icons.Rounded.Air),
    ENERGY("Energy", Icons.Rounded.Bolt)
}

data class VirtualHouseRoomNode(
    val roomName: String,
    val xFraction: Float,
    val yFraction: Float,
    val wFraction: Float,
    val hFraction: Float,
    val devices: List<SmartDevice>,
    val sensors: List<HomeSensor>,
    val temperatureC: Double,
    val humidityPct: Double,
    val aqiScore: Double,
    val lightsTotal: Int,
    val lightsOn: Int,
    val activeWatts: Int,
    val syncedFromSmartThings: Boolean
)

internal fun SmartDevice.estimatedActiveWatts(): Int {
    if (!powerOn) return 0
    return when (parsedType) {
        DeviceType.AIR_CONDITIONER -> 880
        DeviceType.THERMOSTAT -> 420
        DeviceType.TV -> 135
        DeviceType.PLUG -> numericValue.toInt().coerceIn(20, 650)
        DeviceType.FAN_PURIFIER -> (numericValue.toInt().coerceIn(1, 5) * 18)
        DeviceType.LIGHT -> (numericValue.toInt().coerceIn(5, 100) / 5).coerceAtLeast(4)
        DeviceType.SPEAKER -> 24
        DeviceType.CAMERA -> 9
        DeviceType.LOCK -> 4
        DeviceType.SENSOR_HUB -> 6
    }
}

private val FloorplanSlots = listOf(
    floatArrayOf(0.03f, 0.04f, 0.45f, 0.36f),
    floatArrayOf(0.50f, 0.04f, 0.47f, 0.36f),
    floatArrayOf(0.03f, 0.42f, 0.34f, 0.30f),
    floatArrayOf(0.39f, 0.42f, 0.58f, 0.30f),
    floatArrayOf(0.03f, 0.74f, 0.47f, 0.22f),
    floatArrayOf(0.52f, 0.74f, 0.45f, 0.22f)
)

internal fun buildVirtualHouseTopology(
    devices: List<SmartDevice>,
    sensors: List<HomeSensor>,
    smartThingsLinked: Boolean
): List<VirtualHouseRoomNode> {
    val groupedDevices = devices.groupBy { it.room.trim().ifBlank { "Living Room" } }
    val groupedSensors = sensors.groupBy { it.room.trim().ifBlank { "Living Room" } }

    val baseRooms = (groupedDevices.keys + groupedSensors.keys).distinct().toMutableList()
    if (baseRooms.isEmpty()) {
        return emptyList()
    }

    val orderedRooms = baseRooms.take(FloorplanSlots.size)

    return orderedRooms.mapIndexed { idx, roomName ->
        val slot = FloorplanSlots[idx % FloorplanSlots.size]
        val rDevices = groupedDevices.entries
            .firstOrNull { it.key.equals(roomName, ignoreCase = true) }
            ?.value
            .orEmpty()
        val rSensors = groupedSensors.entries
            .firstOrNull { it.key.equals(roomName, ignoreCase = true) }
            ?.value
            .orEmpty()

        val tempReading = rSensors.firstOrNull { it.parsedType == SensorType.TEMPERATURE }?.readingValue
            ?: rDevices.firstOrNull {
                it.powerOn && (it.parsedType == DeviceType.AIR_CONDITIONER || it.parsedType == DeviceType.THERMOSTAT)
            }?.numericValue?.toDouble()
            ?: (22.5 + (idx % 4) * 1.1)

        val humidityReading = rSensors.firstOrNull { it.parsedType == SensorType.HUMIDITY }?.readingValue
            ?: (52.0 + (idx % 3) * 4.0)

        val aqiReading = rSensors.firstOrNull { it.parsedType == SensorType.AIR_QUALITY }?.readingValue
            ?: if (rDevices.any { it.parsedType == DeviceType.FAN_PURIFIER && it.powerOn }) 24.0 else (34.0 + (idx % 3) * 8.0)

        val lights = rDevices.filter { it.parsedType == DeviceType.LIGHT }
        val activeWatts = rDevices.sumOf { it.estimatedActiveWatts() }
        val stFlag = smartThingsLinked && (
            rDevices.any { it.name.contains("SmartThings", ignoreCase = true) || it.name.contains("Samsung", ignoreCase = true) } ||
                rDevices.isEmpty()
            )

        VirtualHouseRoomNode(
            roomName = roomName,
            xFraction = slot[0],
            yFraction = slot[1],
            wFraction = slot[2],
            hFraction = slot[3],
            devices = rDevices,
            sensors = rSensors,
            temperatureC = tempReading,
            humidityPct = humidityReading,
            aqiScore = aqiReading,
            lightsTotal = lights.size,
            lightsOn = lights.count { it.powerOn },
            activeWatts = activeWatts,
            syncedFromSmartThings = stFlag
        )
    }
}

@Composable
fun VirtualHouseMapScreen(
    householdName: String,
    devices: List<SmartDevice>,
    sensors: List<HomeSensor>,
    routines: List<HomeRoutine>,
    smartThingsInstalled: Boolean,
    smartThingsLinked: Boolean,
    readOnlyOffline: Boolean,
    isGeneratingCustomFunction: Boolean,
    onBack: () -> Unit,
    onToggleDevice: (SmartDevice) -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onApplyCustomFunction: (SmartDevice, CustomDeviceFunction) -> Unit,
    onGenerateCustomFunctionWithUranium: (SmartDevice, String) -> Unit,
    onRunRoutine: (HomeRoutine) -> Unit,
    onOpenAddDevice: () -> Unit,
    onSyncSmartThingsMap: () -> Unit,
    onOpenSmartThingsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val palette = EclipseTheme.palette
    var mapMode by remember { mutableStateOf(VirtualMapMode.VIRTUAL_3D) }
    var activeLayer by remember { mutableStateOf(VirtualHouseLayer.LIGHTING) }
    var selectedRoomName by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var orbitYawDeg by remember { mutableFloatStateOf(36f) }
    var orbitPitchDeg by remember { mutableFloatStateOf(35f) }
    var zoom3D by remember { mutableFloatStateOf(1.0f) }

    val rooms = remember(devices, sensors, smartThingsLinked) {
        buildVirtualHouseTopology(devices, sensors, smartThingsLinked)
    }
    val selectedRoom = remember(rooms, selectedRoomName) {
        selectedRoomName?.let { name -> rooms.firstOrNull { it.roomName == name } }
    }

    val totalLightsOn = remember(devices) {
        devices.count { it.parsedType == DeviceType.LIGHT && it.powerOn }
    }
    val totalActiveWatts = remember(devices) {
        devices.sumOf { it.estimatedActiveWatts() }
    }

    val surfaceBg = if (palette.isDark) Color(0xFF0C1220) else Color(0xFFF6F7FA)
    val cardBg = if (palette.isDark) Color(0xFF161F33) else WhitePure
    val wallColor = if (palette.isDark) Color(0xFF3A4969) else Color(0xFFD5DCE6)
    val floorNeutral = if (palette.isDark) Color(0xFF1D2840) else Color(0xFFEAEEF5)

    val pulseTransition = rememberInfiniteTransition(label = "map_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "light_glow_pulse"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("virtual_house_map_screen")
    ) {
        // Top Header (< My home + SmartThings Map Sync + Menu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("virtual_house_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = palette.inkPrimary
                    )
                }
                Column {
                    Text(
                        text = householdName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${rooms.size} rooms • ${devices.size} devices")
                            if (smartThingsLinked) append(" • SmartThings Map")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (smartThingsLinked) palette.accent else palette.inkSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (smartThingsLinked) {
                    Surface(
                        onClick = onSyncSmartThingsMap,
                        shape = RoundedCornerShape(999.dp),
                        color = palette.accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("sync_smartthings_map_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync SmartThings Map",
                                tint = palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "ST Map",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accent
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Map options",
                            tint = palette.inkPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Add Smart Device") },
                            onClick = {
                                showOverflowMenu = false
                                onOpenAddDevice()
                            }
                        )
                        if (smartThingsInstalled && smartThingsLinked) {
                            DropdownMenuItem(
                                text = { Text("Sync SmartThings Map Devices") },
                                onClick = {
                                    showOverflowMenu = false
                                    onSyncSmartThingsMap()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open SmartThings App") },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSmartThingsApp()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Back to Home") },
                            onClick = {
                                showOverflowMenu = false
                                onBack()
                            }
                        )
                    }
                }
            }
        }

        // Quick Routines Strip (Good morning / Good night style from Photo 1)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            if (routines.isEmpty()) {
                item {
                    Surface(
                        onClick = onOpenAddDevice,
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Room Devices", style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                        }
                    }
                }
            } else {
                items(routines.take(5), key = { it.id }) { routine ->
                    val isNight = routine.name.contains("night", ignoreCase = true) || routine.name.contains("sleep", ignoreCase = true)
                    val isMorning = routine.name.contains("morning", ignoreCase = true) || routine.name.contains("wake", ignoreCase = true)
                    val icon = when {
                        isNight -> Icons.Rounded.DarkMode
                        isMorning -> Icons.Rounded.WbSunny
                        else -> Icons.Rounded.Bolt
                    }
                    val iconTint = when {
                        isNight -> palette.primary
                        isMorning -> Color(0xFFF59E0B)
                        else -> palette.accent
                    }
                    Surface(
                        onClick = { if (!readOnlyOffline) onRunRoutine(routine) },
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        shadowElevation = 2.dp,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.testTag("map_routine_${routine.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .width(86.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(iconTint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = routine.name,
                                    tint = iconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = routine.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkPrimary,
                                maxLines = 2,
                                lineHeight = 14.sp,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2D Floorplan / 3D Virtual Mode Toggle + Orbit Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = cardBg,
                border = BorderStroke(1.dp, palette.hairline),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VirtualMapMode.entries.forEach { mode ->
                        val active = mapMode == mode
                        Surface(
                            onClick = { mapMode = mode },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.primary else Color.Transparent,
                            modifier = Modifier.testTag("virtual_map_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (mode == VirtualMapMode.VIRTUAL_3D) Icons.Rounded.ViewInAr else Icons.Rounded.GridView,
                                    contentDescription = mode.label,
                                    tint = if (active) WhitePure else palette.inkSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) WhitePure else palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (mapMode == VirtualMapMode.VIRTUAL_3D) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { zoom3D = (zoom3D - 0.15f).coerceIn(0.7f, 1.65f) },
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.size(34.dp).testTag("virtual_3d_zoom_out")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out 3D map", tint = palette.inkPrimary, modifier = Modifier.size(17.dp))
                        }
                    }
                    Surface(
                        onClick = { zoom3D = (zoom3D + 0.15f).coerceIn(0.7f, 1.65f) },
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.size(34.dp).testTag("virtual_3d_zoom_in")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in 3D map", tint = palette.inkPrimary, modifier = Modifier.size(17.dp))
                        }
                    }
                    Surface(
                        onClick = {
                            orbitYawDeg = 36f
                            orbitPitchDeg = 35f
                            zoom3D = 1.0f
                        },
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier.size(34.dp).testTag("virtual_3d_reset_orbit")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset 3D camera", tint = palette.inkPrimary, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        // Interactive 2D Floorplan or 3D Virtual Map Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            val mapW = maxWidth
            val mapH = maxHeight

            // Blueprint outer perimeter shadow & frame
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(26.dp),
                color = if (palette.isDark) Color(0xFF121A2B) else Color(0xFFFBFBFE),
                border = BorderStroke(1.dp, palette.hairline),
                shadowElevation = 2.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (mapMode == VirtualMapMode.VIRTUAL_3D) {
                        VirtualHouse3DViewport(
                            rooms = rooms,
                            activeLayer = activeLayer,
                            selectedRoom = selectedRoom,
                            floorNeutral = floorNeutral,
                            wallColor = wallColor,
                            cardBg = cardBg,
                            pulseAlpha = pulseAlpha,
                            yawDeg = orbitYawDeg,
                            pitchDeg = orbitPitchDeg,
                            zoomScale = zoom3D,
                            readOnlyOffline = readOnlyOffline,
                            onOrbitDelta = { dyaw, dpitch ->
                                orbitYawDeg = (orbitYawDeg + dyaw) % 360f
                                orbitPitchDeg = (orbitPitchDeg + dpitch).coerceIn(18f, 68f)
                            },
                            onSelectRoom = { roomName ->
                                selectedRoomName = if (selectedRoom?.roomName == roomName) null else roomName
                            },
                            onToggleDevice = { dev, roomName ->
                                if (!readOnlyOffline) onToggleDevice(dev)
                                selectedRoomName = roomName
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                    // Subtle architectural blueprint grid & connecting doorways
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 28.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(
                                color = wallColor.copy(alpha = 0.16f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(
                                color = wallColor.copy(alpha = 0.16f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                            y += step
                        }
                    }

                    // Render each auto-generated / SmartThings-synced room box
                    rooms.forEach { room ->
                        val isSelected = selectedRoom?.roomName == room.roomName
                        val roomTint by animateColorAsState(
                            targetValue = resolveRoomLayerColor(
                                room = room,
                                layer = activeLayer,
                                baseNeutral = floorNeutral,
                                pulseAlpha = pulseAlpha
                            ),
                            label = "room_tint_${room.roomName}"
                        )
                        val boxX = mapW * room.xFraction
                        val boxY = mapH * room.yFraction
                        val boxW = mapW * room.wFraction
                        val boxH = mapH * room.hFraction

                        Box(
                            modifier = Modifier
                                .offset(x = boxX, y = boxY)
                                .size(width = boxW, height = boxH)
                                .clip(RoundedCornerShape(14.dp))
                                .background(roomTint)
                                .border(
                                    width = if (isSelected) 2.2.dp else 1.5.dp,
                                    color = if (isSelected) palette.primary else wallColor,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    selectedRoomName = if (isSelected) null else room.roomName
                                }
                                .padding(8.dp)
                                .testTag("virtual_room_${room.roomName}")
                        ) {
                            // Layer Glow inside Canvas when lighting is on
                            if (activeLayer == VirtualHouseLayer.LIGHTING && room.lightsOn > 0) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFFDE047).copy(alpha = pulseAlpha),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                                            radius = size.maxDimension * 0.55f
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        radius = size.maxDimension * 0.55f
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Room Title + Layer Metric Badge
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = room.roomName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val metricBadge = when (activeLayer) {
                                        VirtualHouseLayer.LIGHTING -> if (room.lightsTotal > 0) "${room.lightsOn}/${room.lightsTotal}" else "${room.devices.size}"
                                        VirtualHouseLayer.TEMPERATURE -> "${room.temperatureC.roundToInt()}°"
                                        VirtualHouseLayer.AIR_QUALITY -> aqiShortLabel(room.aqiScore)
                                        VirtualHouseLayer.ENERGY -> "${room.activeWatts}W"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cardBg.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = metricBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = palette.inkPrimary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                // Device Icon Nodes inside the Room
                                if (room.devices.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        room.devices.take(5).forEach { dev ->
                                            val nodeBg = when {
                                                !dev.powerOn -> cardBg.copy(alpha = 0.72f)
                                                dev.parsedType == DeviceType.LIGHT -> Color(0xFFFEF08A)
                                                dev.parsedType == DeviceType.AIR_CONDITIONER || dev.parsedType == DeviceType.THERMOSTAT -> Color(0xFFBAE6FD)
                                                dev.parsedType == DeviceType.LOCK -> EmeraldSafe.copy(alpha = 0.22f)
                                                else -> palette.primary.copy(alpha = 0.18f)
                                            }
                                            val nodeTint = when {
                                                !dev.powerOn -> palette.inkSecondary
                                                dev.parsedType == DeviceType.LIGHT -> Color(0xFFD97706)
                                                dev.parsedType == DeviceType.AIR_CONDITIONER || dev.parsedType == DeviceType.THERMOSTAT -> Color(0xFF0284C7)
                                                dev.parsedType == DeviceType.LOCK -> EmeraldSafe
                                                else -> palette.primary
                                            }
                                            Surface(
                                                onClick = {
                                                    if (!readOnlyOffline) onToggleDevice(dev)
                                                    selectedRoomName = room.roomName
                                                },
                                                shape = CircleShape,
                                                color = nodeBg,
                                                shadowElevation = if (dev.powerOn) 3.dp else 0.dp,
                                                border = BorderStroke(
                                                    width = 1.dp,
                                                    color = if (dev.powerOn) nodeTint.copy(alpha = 0.55f) else palette.hairline
                                                ),
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .testTag("map_device_${dev.id}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = iconForDeviceType(dev.parsedType, dev.powerOn),
                                                        contentDescription = dev.name,
                                                        tint = nodeTint,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = if (room.syncedFromSmartThings) "SmartThings Zone" else "No devices",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                    } // end 2D/3D branch

                    // Empty overlay prompt if 0 devices linked
                    if (devices.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg.copy(alpha = 0.94f),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Your Virtual House Blueprint is Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (smartThingsLinked) {
                                        "Sync your linked SmartThings rooms or add smart devices to populate live floorplan controls."
                                    } else {
                                        "Link smart lights, thermostats, locks, or sensors to auto-map every room."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (smartThingsLinked) {
                                        Button(
                                            onClick = onSyncSmartThingsMap,
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                                        ) {
                                            Text("Sync SmartThings Map", color = WhitePure)
                                        }
                                    }
                                    OutlinedButton(onClick = onOpenAddDevice) {
                                        Text("Add Device")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline Room Inspector + Uranium Custom Function Drawer (when a room is tapped)
        AnimatedVisibility(visible = selectedRoom != null) {
            selectedRoom?.let { room ->
                RoomInspectorUraniumDrawer(
                    room = room,
                    cardBg = cardBg,
                    readOnlyOffline = readOnlyOffline,
                    isGeneratingCustomFunction = isGeneratingCustomFunction,
                    onClose = { selectedRoomName = null },
                    onToggleDevice = onToggleDevice,
                    onOpenDeviceTools = onOpenDeviceTools,
                    onApplyCustomFunction = onApplyCustomFunction,
                    onGenerateCustomFunctionWithUranium = onGenerateCustomFunctionWithUranium,
                    onAddDeviceInRoom = onOpenAddDevice
                )
            }
        }

        // Bottom Layer Scale Legend + 4-Layer Selector Bar (matching Photo 1)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VirtualHouseScaleLegend(
                layer = activeLayer,
                lightsOn = totalLightsOn,
                totalWatts = totalActiveWatts
            )

            // 4-Layer Switcher Pill Row + Side Summary/Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = cardBg,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VirtualHouseLayer.entries.forEach { layer ->
                            val selected = layer == activeLayer
                            Surface(
                                onClick = { activeLayer = layer },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) palette.primary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("map_layer_${layer.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = layer.icon,
                                        contentDescription = layer.label,
                                        tint = if (selected) WhitePure else palette.inkSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    if (selected) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = layer.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            fontWeight = FontWeight.SemiBold,
                                            color = WhitePure,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Quick Room / Add Device Circular Pill
                Surface(
                    onClick = {
                        if (selectedRoom == null && rooms.isNotEmpty()) {
                            selectedRoomName = rooms.first().roomName
                        } else {
                            onOpenAddDevice()
                        }
                    },
                    shape = CircleShape,
                    color = cardBg,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("map_uranium_room_shortcut")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (selectedRoom == null) Icons.Rounded.AutoAwesome else Icons.Rounded.Add,
                            contentDescription = "Room Uranium Controls",
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomInspectorUraniumDrawer(
    room: VirtualHouseRoomNode,
    cardBg: Color,
    readOnlyOffline: Boolean,
    isGeneratingCustomFunction: Boolean,
    onClose: () -> Unit,
    onToggleDevice: (SmartDevice) -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onApplyCustomFunction: (SmartDevice, CustomDeviceFunction) -> Unit,
    onGenerateCustomFunctionWithUranium: (SmartDevice, String) -> Unit,
    onAddDeviceInRoom: () -> Unit
) {
    val palette = EclipseTheme.palette
    var selectedTargetDeviceId by remember(room.roomName, room.devices) {
        mutableStateOf(room.devices.firstOrNull()?.id)
    }
    var uraniumPrompt by remember(room.roomName) { mutableStateOf("") }
    val targetDevice = remember(room.devices, selectedTargetDeviceId) {
        room.devices.firstOrNull { it.id == selectedTargetDeviceId } ?: room.devices.firstOrNull()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .heightIn(max = 270.dp),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.roomName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${room.temperatureC.roundToInt()}°C • ${room.humidityPct.roundToInt()}% • ${aqiShortLabel(room.aqiScore)} • ${room.activeWatts}W",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close room panel", tint = palette.inkSecondary)
                }
            }

            if (room.devices.isEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "No devices linked to ${room.roomName} yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    TextButton(onClick = onAddDeviceInRoom) {
                        Text("+ Add Device")
                    }
                }
            } else {
                room.devices.forEach { dev ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.lavenderWash.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenDeviceTools(dev) }
                                ) {
                                    Icon(
                                        imageVector = iconForDeviceType(dev.parsedType, dev.powerOn),
                                        contentDescription = dev.name,
                                        tint = if (dev.powerOn) palette.primary else palette.inkSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = dev.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = dev.statusText.ifBlank { if (dev.powerOn) "On" else "Off" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onOpenDeviceTools(dev) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Tools",
                                            tint = palette.glow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Switch(
                                        checked = dev.powerOn,
                                        onCheckedChange = { if (!readOnlyOffline) onToggleDevice(dev) },
                                        enabled = !readOnlyOffline
                                    )
                                }
                            }

                            val savedFns = dev.parsedCustomFunctions
                            if (savedFns.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(savedFns, key = { "${dev.id}_${it.id}" }) { fn ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { if (!readOnlyOffline) onApplyCustomFunction(dev, fn) },
                                            enabled = !readOnlyOffline,
                                            label = { Text(fn.name, style = MaterialTheme.typography.labelSmall) },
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
                        }
                    }
                }

                // Inline Eclipse AI 5 Uranium Custom Function Generator for this room's devices
                if (!readOnlyOffline && targetDevice != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Eclipse AI 5 Uranium • Custom Function",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.glow
                                )
                            }
                            if (room.devices.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(room.devices, key = { "pick_${it.id}" }) { dev ->
                                        FilterChip(
                                            selected = targetDevice.id == dev.id,
                                            onClick = { selectedTargetDeviceId = dev.id },
                                            label = { Text(dev.name, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = uraniumPrompt,
                                    onValueChange = { uraniumPrompt = it },
                                    placeholder = { Text("Preset for ${targetDevice.name}…") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("virtual_house_uranium_input")
                                )
                                Button(
                                    onClick = {
                                        val goal = uraniumPrompt.trim()
                                        uraniumPrompt = ""
                                        onGenerateCustomFunctionWithUranium(targetDevice, goal)
                                    },
                                    enabled = !isGeneratingCustomFunction && uraniumPrompt.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("virtual_house_uranium_create")
                                ) {
                                    if (isGeneratingCustomFunction) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                                    } else {
                                        Text("Create", color = WhitePure)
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

@Composable
private fun VirtualHouseScaleLegend(
    layer: VirtualHouseLayer,
    lightsOn: Int,
    totalWatts: Int
) {
    val palette = EclipseTheme.palette
    val colors: List<Color>
    val labels: List<String>

    when (layer) {
        VirtualHouseLayer.LIGHTING -> {
            colors = listOf(
                Color(0xFFCBD5E1),
                Color(0xFFFEF08A),
                Color(0xFFFDE047),
                Color(0xFFF59E0B)
            )
            labels = listOf("Off", "Dim", "Warm", "$lightsOn Lit")
        }
        VirtualHouseLayer.TEMPERATURE -> {
            colors = listOf(
                Color(0xFF60A5FA),
                Color(0xFF34D399),
                Color(0xFFFBBF24),
                Color(0xFFF87171)
            )
            labels = listOf("15°C", "19°C", "22°C", "26°C", "30°C")
        }
        VirtualHouseLayer.AIR_QUALITY -> {
            colors = listOf(
                Color(0xFF38BDF8),
                Color(0xFF34D399),
                Color(0xFFFBBF24),
                Color(0xFFFB7185)
            )
            labels = listOf("Very good", "Good", "Moderate", "Bad", "Very poor")
        }
        VirtualHouseLayer.ENERGY -> {
            colors = listOf(
                Color(0xFF34D399),
                Color(0xFFA3E635),
                Color(0xFFFACC15),
                Color(0xFFFB923C)
            )
            labels = listOf("0W", "400W", "800W", "${totalWatts}W now")
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.horizontalGradient(colors))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = palette.inkSecondary
                )
            }
        }
    }
}

private fun resolveRoomLayerColor(
    room: VirtualHouseRoomNode,
    layer: VirtualHouseLayer,
    baseNeutral: Color,
    pulseAlpha: Float
): Color {
    return when (layer) {
        VirtualHouseLayer.LIGHTING -> {
            if (room.lightsOn > 0) Color(0xFFFEF08A).copy(alpha = 0.55f + (pulseAlpha * 0.35f))
            else baseNeutral
        }
        VirtualHouseLayer.TEMPERATURE -> {
            when {
                room.temperatureC <= 19.5 -> Color(0xFF93C5FD).copy(alpha = 0.55f)
                room.temperatureC <= 23.0 -> Color(0xFFA7F3D0).copy(alpha = 0.55f)
                room.temperatureC <= 26.5 -> Color(0xFFFDE68A).copy(alpha = 0.58f)
                else -> Color(0xFFFCA5A5).copy(alpha = 0.62f)
            }
        }
        VirtualHouseLayer.AIR_QUALITY -> {
            when {
                room.aqiScore <= 35.0 -> Color(0xFFBAE6FD).copy(alpha = 0.55f)
                room.aqiScore <= 60.0 -> Color(0xFFA7F3D0).copy(alpha = 0.52f)
                room.aqiScore <= 100.0 -> Color(0xFFFDE68A).copy(alpha = 0.58f)
                else -> Color(0xFFFDA4AF).copy(alpha = 0.62f)
            }
        }
        VirtualHouseLayer.ENERGY -> {
            when {
                room.activeWatts == 0 -> baseNeutral
                room.activeWatts < 150 -> Color(0xFFA7F3D0).copy(alpha = 0.55f)
                room.activeWatts < 550 -> Color(0xFFFDE68A).copy(alpha = 0.58f)
                else -> Color(0xFFFDBA74).copy(alpha = 0.64f)
            }
        }
    }
}

private fun aqiShortLabel(aqi: Double): String = when {
    aqi <= 35.0 -> "Very good"
    aqi <= 65.0 -> "Good"
    aqi <= 110.0 -> "Moderate"
    else -> "Poor"
}

private data class Vec3Point(val x: Float, val y: Float, val z: Float)

private data class ProjectedVec3(val x: Float, val y: Float, val depth: Float) {
    fun toOffset(): Offset = Offset(x, y)
}

private fun projectIsometricPoint(
    p: Vec3Point,
    yawRad: Float,
    pitchRad: Float,
    cx: Float,
    cy: Float,
    scale: Float
): ProjectedVec3 {
    val cosY = cos(yawRad)
    val sinY = sin(yawRad)
    val cosP = cos(pitchRad)
    val sinP = sin(pitchRad)

    val x1 = p.x * cosY - p.z * sinY
    val z1 = p.x * sinY + p.z * cosY
    val sx = cx + x1 * scale
    val sy = cy + (z1 * sinP - p.y * cosP) * scale
    val depth = z1 * cosP + p.y * sinP
    return ProjectedVec3(sx, sy, depth)
}

private fun pointInsideQuad(tap: Offset, pts: List<Offset>): Boolean {
    if (pts.size < 3) return false
    var positive = 0
    var negative = 0
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        val cross = (b.x - a.x) * (tap.y - a.y) - (b.y - a.y) * (tap.x - a.x)
        if (cross > 0f) positive++ else if (cross < 0f) negative++
        if (positive > 0 && negative > 0) return false
    }
    return true
}

@Composable
private fun VirtualHouse3DViewport(
    rooms: List<VirtualHouseRoomNode>,
    activeLayer: VirtualHouseLayer,
    selectedRoom: VirtualHouseRoomNode?,
    floorNeutral: Color,
    wallColor: Color,
    cardBg: Color,
    pulseAlpha: Float,
    yawDeg: Float,
    pitchDeg: Float,
    zoomScale: Float,
    readOnlyOffline: Boolean,
    onOrbitDelta: (Float, Float) -> Unit,
    onSelectRoom: (String) -> Unit,
    onToggleDevice: (SmartDevice, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onOrbitDelta(dragAmount.x * 0.38f, -dragAmount.y * 0.28f)
                }
            }
            .testTag("virtual_house_3d_canvas")
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val cx = widthPx * 0.5f
        val cy = heightPx * 0.54f
        val baseScale = (minOf(widthPx, heightPx) * 0.36f) * zoomScale
        val yawRad = (yawDeg * PI / 180.0).toFloat()
        val pitchRad = (pitchDeg * PI / 180.0).toFloat()

        // Precompute sorted 3D room projections back-to-front
        data class Room3DGeometry(
            val room: VirtualHouseRoomNode,
            val centerDepth: Float,
            val floorPts: List<ProjectedVec3>,
            val topPts: List<ProjectedVec3>,
            val labelAnchor: ProjectedVec3,
            val devicePins: List<Pair<SmartDevice, ProjectedVec3>>
        )

        val projectedRooms = remember(rooms, yawDeg, pitchDeg, zoomScale, widthPx, heightPx, selectedRoom?.roomName) {
            rooms.map { room ->
                val x0 = (room.xFraction - 0.5f) * 2.0f
                val x1 = ((room.xFraction + room.wFraction) - 0.5f) * 2.0f
                val z0 = (room.yFraction - 0.5f) * 2.0f
                val z1 = ((room.yFraction + room.hFraction) - 0.5f) * 2.0f
                val wallH = if (selectedRoom?.roomName == room.roomName) 0.34f else 0.25f

                val floorCorners = listOf(
                    Vec3Point(x0, 0f, z0),
                    Vec3Point(x1, 0f, z0),
                    Vec3Point(x1, 0f, z1),
                    Vec3Point(x0, 0f, z1)
                ).map { projectIsometricPoint(it, yawRad, pitchRad, cx, cy, baseScale) }

                val topCorners = listOf(
                    Vec3Point(x0, wallH, z0),
                    Vec3Point(x1, wallH, z0),
                    Vec3Point(x1, wallH, z1),
                    Vec3Point(x0, wallH, z1)
                ).map { projectIsometricPoint(it, yawRad, pitchRad, cx, cy, baseScale) }

                val centerFloor = projectIsometricPoint(
                    Vec3Point((x0 + x1) * 0.5f, 0f, (z0 + z1) * 0.5f),
                    yawRad,
                    pitchRad,
                    cx,
                    cy,
                    baseScale
                )
                val labelPos = projectIsometricPoint(
                    Vec3Point((x0 + x1) * 0.5f, wallH + 0.08f, (z0 + z1) * 0.5f),
                    yawRad,
                    pitchRad,
                    cx,
                    cy,
                    baseScale
                )

                val visibleDevs = room.devices.take(3)
                val pins = visibleDevs.mapIndexed { idx, dev ->
                    val frac = if (visibleDevs.size == 1) 0.5f else (0.25f + idx * (0.5f / (visibleDevs.size - 1)))
                    val px = x0 + (x1 - x0) * frac
                    val pz = (z0 + z1) * 0.5f
                    val proj = projectIsometricPoint(
                        Vec3Point(px, wallH * 0.52f, pz),
                        yawRad,
                        pitchRad,
                        cx,
                        cy,
                        baseScale
                    )
                    dev to proj
                }

                Room3DGeometry(
                    room = room,
                    centerDepth = centerFloor.depth,
                    floorPts = floorCorners,
                    topPts = topCorners,
                    labelAnchor = labelPos,
                    devicePins = pins
                )
            }.sortedBy { it.centerDepth }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(projectedRooms) {
                    detectTapGestures { tapOffset ->
                        val hit = projectedRooms.asReversed().firstOrNull { geom ->
                            pointInsideQuad(tapOffset, geom.floorPts.map { it.toOffset() }) ||
                                pointInsideQuad(tapOffset, geom.topPts.map { it.toOffset() })
                        }
                        if (hit != null) {
                            onSelectRoom(hit.room.roomName)
                        }
                    }
                }
        ) {
            // Draw perspective 3D blueprint base grid at y = -0.01f
            val gridSteps = 8
            for (i in 0..gridSteps) {
                val t = -1.1f + i * (2.2f / gridSteps)
                val a1 = projectIsometricPoint(Vec3Point(t, -0.01f, -1.1f), yawRad, pitchRad, cx, cy, baseScale)
                val a2 = projectIsometricPoint(Vec3Point(t, -0.01f, 1.1f), yawRad, pitchRad, cx, cy, baseScale)
                drawLine(
                    color = wallColor.copy(alpha = 0.22f),
                    start = a1.toOffset(),
                    end = a2.toOffset(),
                    strokeWidth = 1f
                )
                val b1 = projectIsometricPoint(Vec3Point(-1.1f, -0.01f, t), yawRad, pitchRad, cx, cy, baseScale)
                val b2 = projectIsometricPoint(Vec3Point(1.1f, -0.01f, t), yawRad, pitchRad, cx, cy, baseScale)
                drawLine(
                    color = wallColor.copy(alpha = 0.22f),
                    start = b1.toOffset(),
                    end = b2.toOffset(),
                    strokeWidth = 1f
                )
            }

            // Draw each 3D extruded room prism back-to-front
            projectedRooms.forEach { geom ->
                val isSelected = selectedRoom?.roomName == geom.room.roomName
                val roomColor = resolveRoomLayerColor(
                    room = geom.room,
                    layer = activeLayer,
                    baseNeutral = floorNeutral,
                    pulseAlpha = pulseAlpha
                )
                val strokeCol = if (isSelected) palette.primary else wallColor

                // Floor quad
                val floorPath = Path().apply {
                    moveTo(geom.floorPts[0].x, geom.floorPts[0].y)
                    lineTo(geom.floorPts[1].x, geom.floorPts[1].y)
                    lineTo(geom.floorPts[2].x, geom.floorPts[2].y)
                    lineTo(geom.floorPts[3].x, geom.floorPts[3].y)
                    close()
                }
                drawPath(floorPath, color = roomColor, style = Fill)

                // Active lighting glow radial in 3D room center
                if (activeLayer == VirtualHouseLayer.LIGHTING && geom.room.lightsOn > 0) {
                    val center2D = Offset(
                        geom.floorPts.map { it.x }.average().toFloat(),
                        geom.floorPts.map { it.y }.average().toFloat()
                    )
                    val glowRadius = baseScale * 0.42f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFDE047).copy(alpha = pulseAlpha * 0.85f),
                                Color.Transparent
                            ),
                            center = center2D,
                            radius = glowRadius
                        ),
                        center = center2D,
                        radius = glowRadius
                    )
                }

                // 4 wall quads sorted back-to-front by average vertex depth
                data class WallFace(val pts: List<ProjectedVec3>, val avgDepth: Float, val shade: Float)
                val walls = (0 until 4).map { idx ->
                    val next = (idx + 1) % 4
                    val quad = listOf(
                        geom.floorPts[idx],
                        geom.floorPts[next],
                        geom.topPts[next],
                        geom.topPts[idx]
                    )
                    val depth = quad.map { it.depth }.average().toFloat()
                    val shade = if (idx % 2 == 0) 0.24f else 0.16f
                    WallFace(quad, depth, shade)
                }.sortedBy { it.avgDepth }

                walls.forEach { face ->
                    val wPath = Path().apply {
                        moveTo(face.pts[0].x, face.pts[0].y)
                        lineTo(face.pts[1].x, face.pts[1].y)
                        lineTo(face.pts[2].x, face.pts[2].y)
                        lineTo(face.pts[3].x, face.pts[3].y)
                        close()
                    }
                    val fillColor = if (isSelected) {
                        palette.primary.copy(alpha = face.shade + 0.10f)
                    } else {
                        wallColor.copy(alpha = face.shade + 0.14f)
                    }
                    drawPath(wPath, color = fillColor, style = Fill)
                    drawPath(
                        wPath,
                        color = strokeCol.copy(alpha = if (isSelected) 0.95f else 0.55f),
                        style = Stroke(width = if (isSelected) 2.2f else 1.2f)
                    )
                }

                // Top wireframe rim
                val topRim = Path().apply {
                    moveTo(geom.topPts[0].x, geom.topPts[0].y)
                    lineTo(geom.topPts[1].x, geom.topPts[1].y)
                    lineTo(geom.topPts[2].x, geom.topPts[2].y)
                    lineTo(geom.topPts[3].x, geom.topPts[3].y)
                    close()
                }
                drawPath(
                    topRim,
                    color = if (isSelected) palette.primary else strokeCol.copy(alpha = 0.7f),
                    style = Stroke(width = if (isSelected) 2.5f else 1.3f)
                )
            }
        }

        // Overlay interactive 3D room labels & floating device toggle pins
        projectedRooms.forEach { geom ->
            val room = geom.room
            val isSelected = selectedRoom?.roomName == room.roomName
            val lx = geom.labelAnchor.x.roundToInt() - with(density) { 46.dp.roundToPx() }
            val ly = geom.labelAnchor.y.roundToInt() - with(density) { 12.dp.roundToPx() }

            Surface(
                onClick = { onSelectRoom(room.roomName) },
                shape = RoundedCornerShape(999.dp),
                color = if (isSelected) palette.primary else cardBg.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, if (isSelected) palette.primary else palette.hairline),
                shadowElevation = if (isSelected) 5.dp else 2.dp,
                modifier = Modifier
                    .offset { IntOffset(lx, ly) }
                    .testTag("virtual_3d_room_${room.roomName}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = room.roomName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) WhitePure else palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val badge = when (activeLayer) {
                        VirtualHouseLayer.LIGHTING -> if (room.lightsTotal > 0) "${room.lightsOn}/${room.lightsTotal}" else "${room.devices.size}"
                        VirtualHouseLayer.TEMPERATURE -> "${room.temperatureC.roundToInt()}°"
                        VirtualHouseLayer.AIR_QUALITY -> aqiShortLabel(room.aqiScore)
                        VirtualHouseLayer.ENERGY -> "${room.activeWatts}W"
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) WhitePure.copy(alpha = 0.9f) else palette.primary
                    )
                }
            }

            geom.devicePins.forEach { (dev, pin) ->
                val pinHalf = with(density) { 15.dp.roundToPx() }
                val nodeTint = when {
                    !dev.powerOn -> palette.inkSecondary
                    dev.parsedType == DeviceType.LIGHT -> Color(0xFFD97706)
                    dev.parsedType == DeviceType.AIR_CONDITIONER || dev.parsedType == DeviceType.THERMOSTAT -> Color(0xFF0284C7)
                    dev.parsedType == DeviceType.LOCK -> EmeraldSafe
                    else -> palette.primary
                }
                val nodeBg = when {
                    !dev.powerOn -> cardBg.copy(alpha = 0.9f)
                    dev.parsedType == DeviceType.LIGHT -> Color(0xFFFEF08A)
                    dev.parsedType == DeviceType.AIR_CONDITIONER || dev.parsedType == DeviceType.THERMOSTAT -> Color(0xFFBAE6FD)
                    dev.parsedType == DeviceType.LOCK -> EmeraldSafe.copy(alpha = 0.25f)
                    else -> palette.lavenderWash
                }
                Surface(
                    onClick = { onToggleDevice(dev, room.roomName) },
                    enabled = !readOnlyOffline,
                    shape = CircleShape,
                    color = nodeBg,
                    shadowElevation = if (dev.powerOn) 4.dp else 1.dp,
                    border = BorderStroke(1.2.dp, if (dev.powerOn) nodeTint else palette.hairline),
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                pin.x.roundToInt() - pinHalf,
                                pin.y.roundToInt() - pinHalf
                            )
                        }
                        .size(30.dp)
                        .testTag("virtual_3d_device_${dev.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForDeviceType(dev.parsedType, dev.powerOn),
                            contentDescription = dev.name,
                            tint = nodeTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Orbit hint pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = cardBg.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, palette.hairline),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        ) {
            Text(
                text = "Drag to orbit 3D view • Tap room or pin",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.inkSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}
