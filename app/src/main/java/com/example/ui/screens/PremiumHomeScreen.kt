package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertStatus
import com.example.data.model.CustomDeviceFunction
import com.example.data.model.DeviceType
import com.example.data.model.EmergencyAlert
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.SensorType
import com.example.data.model.SmartDevice
import com.example.data.model.WalletUiState
import com.example.ui.components.EclipseBadgeOrb
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import kotlin.math.roundToInt

private data class SummaryTileModel(
    val icon: ImageVector,
    val iconTint: Color,
    val label: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PremiumHomeScreen(
    currentUserId: String,
    householdName: String,
    devices: List<SmartDevice>,
    sensors: List<HomeSensor>,
    routines: List<HomeRoutine>,
    alerts: List<EmergencyAlert>,
    walletState: WalletUiState,
    customBadgeBase64: String,
    linkedEcosystemCount: Int,
    smartThingsLinked: Boolean,
    readOnlyOffline: Boolean,
    isGeneratingCustomFunction: Boolean,
    onOpenVirtualHouseMap: () -> Unit,
    onToggleDevice: (SmartDevice) -> Unit,
    onSetDeviceFavorite: (SmartDevice, Boolean) -> Unit,
    onOpenDeviceTools: (SmartDevice) -> Unit,
    onApplyCustomFunction: (SmartDevice, CustomDeviceFunction) -> Unit,
    onGenerateCustomFunctionWithUranium: (SmartDevice, String) -> Unit,
    onRunRoutine: (HomeRoutine) -> Unit,
    onOpenAddDevice: () -> Unit,
    onOpenDevicesTab: () -> Unit,
    onOpenRoutinesTab: () -> Unit,
    onOpenMenuTab: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSosSheet: () -> Unit,
    onAcknowledgeAlert: (EmergencyAlert) -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val prefs = remember(context) {
        context.getSharedPreferences("eclipse_home_prefs", Context.MODE_PRIVATE)
    }
    val dismissKey = remember(currentUserId) { "favorites_optimizer_dismissed_$currentUserId" }
    var optimizerDismissed by remember(dismissKey) {
        mutableStateOf(prefs.getBoolean(dismissKey, false))
    }
    var optimizerPage by remember { mutableIntStateOf(0) }
    var showHomeMenu by remember { mutableStateOf(false) }
    var showHouseholdDropdown by remember { mutableStateOf(false) }
    var showFavoritesDetailsDialog by remember { mutableStateOf(false) }
    var showUraniumQuickDialog by remember { mutableStateOf(false) }

    val favoriteDevices = remember(devices) { devices.filter { it.isFavorite } }
    val nonFavoriteDevices = remember(devices) { devices.filter { !it.isFavorite } }
    val suggestedAddDevice = remember(nonFavoriteDevices, devices) {
        nonFavoriteDevices.firstOrNull() ?: devices.firstOrNull()
    }
    val suggestedRemoveDevice = remember(favoriteDevices) {
        favoriteDevices.firstOrNull { !it.powerOn } ?: favoriteDevices.lastOrNull()
    }
    val extraAddCount = (nonFavoriteDevices.size - 1).coerceAtLeast(0)
    val extraRemoveCount = (favoriteDevices.size - 1).coerceAtLeast(0)

    val activeSosAlerts = remember(alerts) { alerts.filter { it.parsedStatus == AlertStatus.ACTIVE } }

    val hasActualData = devices.isNotEmpty() || sensors.isNotEmpty()
    val avgTemp = remember(sensors, devices, hasActualData) {
        if (!hasActualData) null else (
            sensors.firstOrNull { it.parsedType == SensorType.TEMPERATURE }?.readingValue
                ?: devices.firstOrNull {
                    it.parsedType == DeviceType.THERMOSTAT || it.parsedType == DeviceType.AIR_CONDITIONER
                }?.numericValue?.toDouble()
        )
    }
    val avgHumidity = remember(sensors, hasActualData) {
        if (!hasActualData) null else sensors.firstOrNull { it.parsedType == SensorType.HUMIDITY }?.readingValue
    }
    val aqiValue = remember(sensors, hasActualData) {
        if (!hasActualData) null else sensors.firstOrNull { it.parsedType == SensorType.AIR_QUALITY }?.readingValue
    }
    val aqiQualityLabel = remember(aqiValue) {
        if (aqiValue == null) "No telemetry" else when {
            aqiValue <= 40.0 -> "Good"
            aqiValue <= 85.0 -> "Moderate"
            else -> "Elevated"
        }
    }
    val lightsOnCount = remember(devices, hasActualData) { if (!hasActualData) 0 else devices.count { it.parsedType == DeviceType.LIGHT && it.powerOn } }
    val climateOnCount = remember(devices, hasActualData) {
        if (!hasActualData) 0 else devices.count {
            (it.parsedType == DeviceType.AIR_CONDITIONER || it.parsedType == DeviceType.THERMOSTAT) && it.powerOn
        }
    }
    val activeOtherCount = remember(devices, hasActualData) {
        if (!hasActualData) 0 else devices.count {
            it.powerOn && it.parsedType in listOf(DeviceType.TV, DeviceType.PLUG, DeviceType.SPEAKER, DeviceType.FAN_PURIFIER)
        }
    }
    val hubsCount = remember(devices, linkedEcosystemCount, hasActualData) {
        if (!hasActualData && linkedEcosystemCount == 0) 0 else (devices.count { it.parsedType == DeviceType.SENSOR_HUB } + linkedEcosystemCount).coerceAtLeast(0)
    }
    val contactOpened = remember(sensors, hasActualData) {
        if (!hasActualData) false else sensors.any {
            (it.parsedType == SensorType.DOOR_CONTACT || it.parsedType == SensorType.MOTION) && it.readingValue > 0.5
        }
    }
    val locks = remember(devices) { devices.filter { it.parsedType == DeviceType.LOCK } }
    val allLocksLocked = remember(locks, hasActualData) { hasActualData && locks.isNotEmpty() && locks.all { it.powerOn } }

    val atmosphereBrush = if (palette.isDark) {
        Brush.verticalGradient(
            colors = listOf(palette.backdropTop, palette.backdropMid, palette.backdropBottom)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFD5E6FB),
                Color(0xFFEAF1FB),
                Color(0xFFF3F0FC),
                Color(0xFFF8F9FD)
            )
        )
    }
    val frostedCardColor = if (palette.isDark) {
        palette.cardColor.copy(alpha = 0.92f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }
    val innerTileColor = if (palette.isDark) {
        palette.lavenderWash.copy(alpha = 0.72f)
    } else {
        Color(0xFFF3F6FB)
    }

    val summaryTiles = remember(
        avgTemp,
        avgHumidity,
        lightsOnCount,
        climateOnCount,
        activeOtherCount,
        hubsCount,
        contactOpened,
        locks,
        allLocksLocked
    ) {
        listOf(
            SummaryTileModel(
                icon = Icons.Rounded.Thermostat,
                iconTint = Color(0xFFF59E0B),
                label = if (avgTemp != null) "${avgTemp.roundToInt()}°C" else "--",
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.WaterDrop,
                iconTint = Color(0xFF38BDF8),
                label = if (avgHumidity != null) "${avgHumidity.roundToInt()}%" else "--",
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.Lightbulb,
                iconTint = Color(0xFFFACC15),
                label = if (hasActualData) "$lightsOnCount on" else "0 on",
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.AcUnit,
                iconTint = Color(0xFF0EA5E9),
                label = if (hasActualData) "$climateOnCount on" else "0 on",
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.DevicesOther,
                iconTint = Color(0xFF6366F1),
                label = if (hasActualData) "$activeOtherCount active" else "0 active",
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.Hub,
                iconTint = Color(0xFF22C55E),
                label = if (hasActualData) "$hubsCount hubs" else "No hub",
                onClick = onOpenMenuTab
            ),
            SummaryTileModel(
                icon = Icons.Rounded.Sensors,
                iconTint = if (contactOpened) Color(0xFFF97316) else Color(0xFF64748B),
                label = if (!hasActualData) "No sensors" else (if (contactOpened) "Opened" else "Normal"),
                onClick = onOpenDevicesTab
            ),
            SummaryTileModel(
                icon = if (allLocksLocked || locks.isEmpty()) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                iconTint = if (allLocksLocked || locks.isEmpty()) Color(0xFF475569) else Color(0xFFEF4444),
                label = when {
                    !hasActualData -> "No lock"
                    locks.isEmpty() -> "No lock"
                    allLocksLocked -> "Locked"
                    else -> "Unlocked"
                },
                onClick = {
                    val firstLock = locks.firstOrNull()
                    if (firstLock != null && !readOnlyOffline) {
                        onToggleDevice(firstLock)
                    } else {
                        onOpenDevicesTab()
                    }
                }
            )
        )
    }

    // Build combined 2-column Favorites grid entries: Routines + Favorite Devices
    val gridRoutines = remember(routines) { routines.filter { it.pinned }.ifEmpty { routines }.take(2) }
    val gridItems = remember(gridRoutines, favoriteDevices) {
        val list = mutableListOf<Any>()
        list.addAll(gridRoutines)
        list.addAll(favoriteDevices)
        list
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(atmosphereBrush)
            .testTag("premium_home_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = extraBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top SmartThings-Style Header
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
                        val goldCrown = Color(0xFFFBBF24)
                        val goldBorder = Color(0xFFF59E0B)
                        Surface(
                            onClick = onOpenStudio,
                            shape = RoundedCornerShape(999.dp),
                            color = goldCrown.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, goldBorder.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .testTag("premium_header_badge_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                if (customBadgeBase64.isNotBlank()) {
                                    EclipseBadgeOrb(size = 20.dp, customBadgeBase64 = customBadgeBase64)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = "EclipseHome PRO Studio",
                                        tint = goldCrown,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = goldCrown
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showHouseholdDropdown = true }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("premium_household_selector")
                            ) {
                                Text(
                                    text = householdName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Household menu",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showHouseholdDropdown,
                                onDismissRequest = { showHouseholdDropdown = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("PRO • ${walletState.coins} coins") },
                                    onClick = {
                                        showHouseholdDropdown = false
                                        onOpenStudio()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Open Virtual House Map") },
                                    onClick = {
                                        showHouseholdDropdown = false
                                        onOpenVirtualHouseMap()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Emergency SOS") },
                                    onClick = {
                                        showHouseholdDropdown = false
                                        onOpenSosSheet()
                                    }
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Mini Isometric House Map View button (matches Photo 2!)
                        IconButton(
                            onClick = onOpenVirtualHouseMap,
                            modifier = Modifier.testTag("mini_virtual_house_button")
                        ) {
                            MiniIsometricHouseIcon(
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenAddDevice,
                            enabled = !readOnlyOffline,
                            modifier = Modifier.testTag("premium_header_add_device")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add Device",
                                tint = palette.inkPrimary
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showHomeMenu = true },
                                modifier = Modifier.testTag("premium_header_more")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Home Menu",
                                    tint = palette.inkPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showHomeMenu,
                                onDismissRequest = { showHomeMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit Favorites") },
                                    onClick = {
                                        showHomeMenu = false
                                        showFavoritesDetailsDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Uranium Custom Device Function") },
                                    onClick = {
                                        showHomeMenu = false
                                        showUraniumQuickDialog = true
                                    }
                                )
                                if (optimizerDismissed) {
                                    DropdownMenuItem(
                                        text = { Text("Show Optimize Favorites Card") },
                                        onClick = {
                                            showHomeMenu = false
                                            optimizerDismissed = false
                                            prefs.edit().putBoolean(dismissKey, false).apply()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Emergency SOS") },
                                    onClick = {
                                        showHomeMenu = false
                                        onOpenSosSheet()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings & Cloud Sync") },
                                    onClick = {
                                        showHomeMenu = false
                                        onOpenMenuTab()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Active SOS Alert Banner if any
            if (activeSosAlerts.isNotEmpty()) {
                items(activeSosAlerts, key = { "pro_sos_${it.id}" }) { alert ->
                    GlassCard(
                        highlighted = true,
                        accentColor = CrimsonSos,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Warning, contentDescription = "SOS", tint = CrimsonSos)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SOS • ${alert.senderName}: ${alert.message}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrimsonSos
                                )
                            }
                            if (!readOnlyOffline) {
                                TextButton(onClick = { onAcknowledgeAlert(alert) }) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Ack", tint = EmeraldSafe, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ack", color = EmeraldSafe)
                                }
                            }
                        }
                    }
                }
            }

            // Dismissible "Try optimizing your favorites" Card + Carousel Dots (Photo 2)
            if (!optimizerDismissed) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = frostedCardColor,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, WhitePure.copy(alpha = if (palette.isDark) 0.14f else 0.75f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("optimize_favorites_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (optimizerPage == 0) "Try optimizing your favorites"
                                        else "Uranium Custom Functions",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.inkPrimary
                                    )
                                    IconButton(
                                        onClick = {
                                            optimizerDismissed = true
                                            prefs.edit().putBoolean(dismissKey, true).apply()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss card",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (optimizerPage == 0) {
                                    Text(
                                        text = "Customize your Home tab to match your usage patterns. Keep frequently used features together for quick access when you need them.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )

                                    if (suggestedAddDevice != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                onClick = {
                                                    if (!readOnlyOffline) {
                                                        onSetDeviceFavorite(suggestedAddDevice, true)
                                                    }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFF2E69FF),
                                                modifier = Modifier.testTag("optimizer_add_pill")
                                            ) {
                                                Text(
                                                    text = "Add",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WhitePure,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = iconForDeviceType(suggestedAddDevice.parsedType, true),
                                                contentDescription = null,
                                                tint = Color(0xFFF59E0B),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${suggestedAddDevice.name}-${suggestedAddDevice.room}")
                                                    if (extraAddCount > 0) append(" and $extraAddCount more")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    if (suggestedRemoveDevice != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                onClick = {
                                                    if (!readOnlyOffline) {
                                                        onSetDeviceFavorite(suggestedRemoveDevice, false)
                                                    }
                                                },
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFFF35B55),
                                                modifier = Modifier.testTag("optimizer_remove_pill")
                                            ) {
                                                Text(
                                                    text = "Remove",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = WhitePure,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = iconForDeviceType(suggestedRemoveDevice.parsedType, false),
                                                contentDescription = null,
                                                tint = Color(0xFF0EA5E9),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = buildString {
                                                    append("${suggestedRemoveDevice.name}-${suggestedRemoveDevice.room}")
                                                    if (extraRemoveCount > 0) append(" and $extraRemoveCount more")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            onClick = { showFavoritesDetailsDialog = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = innerTileColor,
                                            border = BorderStroke(1.dp, palette.hairline),
                                            modifier = Modifier.testTag("optimizer_view_details_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = Color(0xFF2E69FF),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "View details",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.inkPrimary
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = { showUraniumQuickDialog = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = palette.primary.copy(alpha = 0.12f),
                                            modifier = Modifier.testTag("home_uranium_function_cta")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = palette.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Uranium Function",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = palette.primary
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Add reusable AI-powered functions to your linked SmartThings, Google Home, SmartLife, or Bluetooth devices using Eclipse AI 5 Uranium.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                    Button(
                                        onClick = { showUraniumQuickDialog = true },
                                        enabled = !readOnlyOffline && devices.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (devices.isEmpty()) "Link a Device First" else "Create Custom Device Function",
                                            color = WhitePure
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        // Carousel Dots matching Photo 2
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(0, 1).forEach { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(if (optimizerPage == idx) 7.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (optimizerPage == idx) palette.inkPrimary
                                            else palette.inkSecondary.copy(alpha = 0.35f)
                                        )
                                        .clickable { optimizerPage = idx }
                                )
                            }
                        }
                    }
                }
            }

            // "Favorites" + Weather/Air Pill (🌤 26° Good)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = frostedCardColor.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = "Weather",
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (avgTemp != null) "${avgTemp.roundToInt()}°" else "--°",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = aqiQualityLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }

            // Frosted White "Dashboard" Card with 8 Mini Tiles (2 rows of 4, Photo 2)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = frostedCardColor,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, WhitePure.copy(alpha = if (palette.isDark) 0.14f else 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("premium_dashboard_summary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Dashboard",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkSecondary
                            )
                            Text(
                                text = "${devices.size} linked • ${sensors.size} sensors",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }

                        summaryTiles.chunked(4).forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTiles.forEach { tile ->
                                    Surface(
                                        onClick = tile.onClick,
                                        shape = RoundedCornerShape(16.dp),
                                        color = innerTileColor,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(74.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = tile.icon,
                                                contentDescription = tile.label,
                                                tint = tile.iconTint,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = tile.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                fontWeight = FontWeight.Medium,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Virtual House Card (Quick 2D Floorplan Preview + SmartThings Map Sync)
            item {
                val roomCount = remember(devices, sensors, smartThingsLinked) {
                    buildVirtualHouseTopology(devices, sensors, smartThingsLinked).size
                }
                Surface(
                    onClick = onOpenVirtualHouseMap,
                    shape = RoundedCornerShape(22.dp),
                    color = frostedCardColor,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("virtual_house_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Mini Floorplan Preview Thumbnail
                        MiniFloorplanThumbnail(
                            accent = palette.primary,
                            fillTint = innerTileColor,
                            modifier = Modifier.size(width = 74.dp, height = 56.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Virtual House",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                if (smartThingsLinked) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = palette.accent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "ST Map",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "$roomCount rooms • Lighting, Temp, Air & Energy layers + Uranium room controls",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.primary
                        ) {
                            Text(
                                text = "Map View",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = WhitePure,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 2-Column Favorites & Quick Routines Grid (Photo 2)
            if (gridItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = frostedCardColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No favorite devices or routines yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap + above to add a device or import from SmartThings, Google Home, or SmartLife.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onOpenAddDevice,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Device", color = WhitePure)
                            }
                        }
                    }
                }
            } else {
                items(gridItems.chunked(2)) { rowPair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowPair.forEach { entry ->
                            when (entry) {
                                is HomeRoutine -> FavoriteRoutineTile(
                                    routine = entry,
                                    cardColor = frostedCardColor,
                                    pillColor = innerTileColor,
                                    enabled = !readOnlyOffline,
                                    onClick = { onRunRoutine(entry) },
                                    modifier = Modifier.weight(1f)
                                )
                                is SmartDevice -> FavoriteDeviceTile(
                                    device = entry,
                                    cardColor = frostedCardColor,
                                    pillColor = innerTileColor,
                                    readOnlyOffline = readOnlyOffline,
                                    onToggle = { onToggleDevice(entry) },
                                    onOpenTools = { onOpenDeviceTools(entry) },
                                    onApplyCustomFunction = { fn -> onApplyCustomFunction(entry, fn) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (rowPair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Bottom quick action bar (Routines + Emergency SOS + Uranium)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenRoutinesTab,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("All Routines")
                    }
                    OutlinedButton(
                        onClick = onOpenSosSheet,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, CrimsonSos.copy(alpha = 0.4f))
                    ) {
                        Icon(Icons.Rounded.Sos, contentDescription = null, tint = CrimsonSos, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Emergency SOS", color = CrimsonSos)
                    }
                }
            }
        }
    }

    if (showFavoritesDetailsDialog) {
        AlertDialog(
            onDismissRequest = { showFavoritesDetailsDialog = false },
            containerColor = palette.sheetSurface,
            title = { Text("Manage Home Favorites", color = palette.inkPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose which linked devices stay pinned on your Premium Home Favorites grid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    if (devices.isEmpty()) {
                        Text("No linked devices yet.", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                    } else {
                        devices.forEach { dev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.labelLarge, color = palette.inkPrimary)
                                    Text(dev.room, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                                }
                                Switch(
                                    checked = dev.isFavorite,
                                    onCheckedChange = { checked ->
                                        if (!readOnlyOffline) onSetDeviceFavorite(dev, checked)
                                    },
                                    enabled = !readOnlyOffline
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFavoritesDetailsDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    if (showUraniumQuickDialog) {
        var selectedDevId by remember(devices) { mutableStateOf(devices.firstOrNull()?.id) }
        var goalText by remember { mutableStateOf("") }
        val targetDevice = remember(devices, selectedDevId) {
            devices.firstOrNull { it.id == selectedDevId } ?: devices.firstOrNull()
        }

        AlertDialog(
            onDismissRequest = { showUraniumQuickDialog = false },
            containerColor = palette.sheetSurface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.glow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Eclipse AI 5 Uranium", color = palette.inkPrimary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Create a custom preset or automation function on any linked device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    if (targetDevice == null) {
                        Text("Link a device first to add Uranium custom functions.", color = palette.inkSecondary)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(devices, key = { "dlg_${it.id}" }) { dev ->
                                FilterChip(
                                    selected = targetDevice.id == dev.id,
                                    onClick = { selectedDevId = dev.id },
                                    label = { Text(dev.name) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = goalText,
                            onValueChange = { goalText = it },
                            label = { Text("Describe custom function…") },
                            placeholder = { Text("e.g. Cozy Warm Cinema at 25%") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_uranium_dialog_input")
                        )
                    }
                }
            },
            confirmButton = {
                if (targetDevice != null) {
                    Button(
                        onClick = {
                            val clean = goalText.trim()
                            goalText = ""
                            showUraniumQuickDialog = false
                            onGenerateCustomFunctionWithUranium(targetDevice, clean)
                        },
                        enabled = !isGeneratingCustomFunction && goalText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryDeep)
                    ) {
                        if (isGeneratingCustomFunction) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = WhitePure, strokeWidth = 2.dp)
                        } else {
                            Text("Create Function", color = WhitePure)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showUraniumQuickDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FavoriteRoutineTile(
    routine: HomeRoutine,
    cardColor: Color,
    pillColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val isNight = routine.name.contains("night", ignoreCase = true) || routine.name.contains("sleep", ignoreCase = true)
    val isMorning = routine.name.contains("morning", ignoreCase = true) || routine.name.contains("wake", ignoreCase = true)
    val badgeIcon = when {
        isNight -> Icons.Rounded.DarkMode
        isMorning -> Icons.Rounded.WbSunny
        else -> Icons.Rounded.Bolt
    }
    val badgeTint = when {
        isNight -> palette.primary
        isMorning -> Color(0xFFF59E0B)
        else -> palette.accent
    }

    Surface(
        onClick = { if (enabled) onClick() },
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, WhitePure.copy(alpha = if (palette.isDark) 0.12f else 0.7f)),
        modifier = modifier
            .height(106.dp)
            .testTag("home_fav_routine_${routine.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Routine",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = routine.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(pillColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = routine.name,
                    tint = badgeTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoriteDeviceTile(
    device: SmartDevice,
    cardColor: Color,
    pillColor: Color,
    readOnlyOffline: Boolean,
    onToggle: () -> Unit,
    onOpenTools: () -> Unit,
    onApplyCustomFunction: (CustomDeviceFunction) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val customFns = device.parsedCustomFunctions
    val stateLabel = if (device.powerOn) {
        device.statusText.ifBlank { "On" }
    } else {
        "Off"
    }

    Surface(
        onClick = onOpenTools,
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        shadowElevation = if (device.powerOn) 3.dp else 1.5.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (device.powerOn) palette.primary.copy(alpha = 0.28f)
            else WhitePure.copy(alpha = if (palette.isDark) 0.12f else 0.7f)
        ),
        modifier = modifier.testTag("home_fav_device_${device.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.room,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (device.powerOn) palette.primary else palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    onClick = { if (!readOnlyOffline) onToggle() },
                    shape = CircleShape,
                    color = if (device.powerOn) palette.primary.copy(alpha = 0.16f) else pillColor,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("home_fav_toggle_${device.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForDeviceType(device.parsedType, device.powerOn),
                            contentDescription = "Toggle ${device.name}",
                            tint = if (device.powerOn) palette.primary else palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (customFns.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    customFns.take(2).forEach { fn ->
                        Surface(
                            onClick = { if (!readOnlyOffline) onApplyCustomFunction(fn) },
                            shape = RoundedCornerShape(999.dp),
                            color = palette.primary.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = fn.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiniIsometricHouseIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val roofPath = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.90f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.10f, h * 0.34f)
            close()
        }
        drawPath(
            path = roofPath,
            color = tint
        )
        val floor1 = Path().apply {
            moveTo(w * 0.12f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.69f)
            lineTo(w * 0.88f, h * 0.48f)
        }
        drawPath(
            path = floor1,
            color = tint,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val floor2 = Path().apply {
            moveTo(w * 0.12f, h * 0.67f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.88f, h * 0.67f)
        }
        drawPath(
            path = floor2,
            color = tint,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun MiniFloorplanThumbnail(
    accent: Color,
    fillTint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(fillTint)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
    ) {
        val pad = 6.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        // Top-left room
        drawRect(
            color = accent.copy(alpha = 0.18f),
            topLeft = Offset(pad, pad),
            size = Size(w * 0.46f, h * 0.48f)
        )
        // Top-right lit room
        drawRect(
            color = Color(0xFFFDE047).copy(alpha = 0.55f),
            topLeft = Offset(pad + w * 0.50f, pad),
            size = Size(w * 0.50f, h * 0.48f)
        )
        // Bottom-left room
        drawRect(
            color = Color(0xFF38BDF8).copy(alpha = 0.25f),
            topLeft = Offset(pad, pad + h * 0.54f),
            size = Size(w * 0.38f, h * 0.46f)
        )
        // Bottom-right room
        drawRect(
            color = EmeraldSafe.copy(alpha = 0.25f),
            topLeft = Offset(pad + w * 0.42f, pad + h * 0.54f),
            size = Size(w * 0.58f, h * 0.46f)
        )
    }
}
