package com.adamixeraiop.android.eclipsehome.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.CapturedLocation
import com.adamixeraiop.android.eclipsehome.core.EclipseDeviceAdminReceiver
import com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper
import com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel
import com.adamixeraiop.android.eclipsehome.core.LostDeviceAlarmController
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceRecord
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.components.rememberLocationPermissionFlow
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos

@SuppressLint("HardwareIds")
fun resolveHostTrackerDeviceId(context: Context): String {
    val androidId = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }.getOrNull().orEmpty().trim()
    return if (androidId.isNotBlank()) "dev_$androidId" else "dev_${Build.MODEL.replace(" ", "_")}"
}

fun resolveDeviceFriendlyName(): String {
    val brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    val model = Build.MODEL
    return if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
}

fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 100
    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return if (pct in 0..100) pct else 100
}

@Composable
fun LostDeviceLocateScreen(
    lostDevices: List<LostDeviceRecord>,
    isHostHouseholdOwner: Boolean,
    isDeviceOnlyMode: Boolean,
    readOnlyOffline: Boolean,
    onSyncLocalDevice: (CapturedLocation?, Int, Boolean, Boolean, String) -> Unit,
    onIssueCommand: (LostDeviceRecord, LostDeviceCommand, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val localDeviceId = remember(context) { resolveHostTrackerDeviceId(context) }
    val localDeviceName = remember { resolveDeviceFriendlyName() }
    val localRinging by LostDeviceAlarmController.isRinging.collectAsStateWithLifecycle()

    var adminRefreshTick by remember { mutableIntStateOf(0) }
    var isLocating by remember { mutableStateOf(false) }
    var selectedDeviceId by remember { mutableStateOf<String?>(localDeviceId) }
    var lostModeTargetDevice by remember { mutableStateOf<LostDeviceRecord?>(null) }
    var lostModeMessageDraft by remember {
        mutableStateOf("Lost EclipseHome device. Please contact the owner.")
    }

    val isDeviceAdminActive = remember(adminRefreshTick) {
        EclipseDeviceAdminReceiver.isAdminActive(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                adminRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationFlow = rememberLocationPermissionFlow { updatedLevel ->
        if (updatedLevel != LocationPermissionLevel.DENIED && !readOnlyOffline && !isDeviceOnlyMode) {
            scope.launch {
                isLocating = true
                val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
                onSyncLocalDevice(
                    loc,
                    readBatteryPercent(context),
                    EclipseDeviceAdminReceiver.isAdminActive(context),
                    false,
                    ""
                )
                isLocating = false
            }
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        adminRefreshTick++
        scope.launch {
            val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
            onSyncLocalDevice(
                loc,
                readBatteryPercent(context),
                EclipseDeviceAdminReceiver.isAdminActive(context),
                false,
                ""
            )
        }
    }

    LaunchedEffect(localDeviceId, isDeviceOnlyMode, readOnlyOffline) {
        if (!isDeviceOnlyMode && !readOnlyOffline) {
            isLocating = true
            val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
            onSyncLocalDevice(
                loc,
                readBatteryPercent(context),
                EclipseDeviceAdminReceiver.isAdminActive(context),
                false,
                ""
            )
            isLocating = false
        }
    }

    val selectedDevice = remember(lostDevices, selectedDeviceId) {
        lostDevices.firstOrNull { it.id == selectedDeviceId }
            ?: lostDevices.firstOrNull { it.id == localDeviceId }
            ?: lostDevices.firstOrNull()
    }

    val surfaceBg = if (palette.isDark) Color(0xFF0C1220) else Color(0xFFF6F7FA)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("lost_device_locate_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("lost_device_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.inkPrimary
                    )
                }
                Column {
                    Text(
                        text = "Locate Lost Devices",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Find Host & Admin phones • Ring • Device Admin Lock",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }
            }
            IconButton(
                onClick = {
                    if (!locationFlow.hasForegroundPermission) {
                        locationFlow.requestForegroundLocation()
                    } else if (!readOnlyOffline && !isDeviceOnlyMode) {
                        scope.launch {
                            isLocating = true
                            val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
                            onSyncLocalDevice(
                                loc,
                                readBatteryPercent(context),
                                EclipseDeviceAdminReceiver.isAdminActive(context),
                                selectedDevice?.lostModeActive ?: false,
                                selectedDevice?.lostModeMessage.orEmpty()
                            )
                            isLocating = false
                        }
                    }
                },
                modifier = Modifier.testTag("lost_device_refresh_gps")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh GPS",
                    tint = palette.primary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Device Admin & GPS Enrollment Card
            item {
                val gpsStatusAccent = when (locationFlow.level) {
                    LocationPermissionLevel.ALWAYS_ALLOWED -> EmeraldSafe
                    LocationPermissionLevel.FOREGROUND_ONLY -> AmberWarning
                    LocationPermissionLevel.DENIED -> CrimsonSos
                }
                val gpsStatusLabel = when (locationFlow.level) {
                    LocationPermissionLevel.ALWAYS_ALLOWED -> stringResource(R.string.location_status_always)
                    LocationPermissionLevel.FOREGROUND_ONLY -> stringResource(R.string.location_status_while_using)
                    LocationPermissionLevel.DENIED -> stringResource(R.string.location_status_denied)
                }
                GlassCard(
                    highlighted = !isDeviceAdminActive || !locationFlow.hasAlwaysAllowPermission,
                    accentColor = if (isDeviceAdminActive && locationFlow.hasAlwaysAllowPermission) EmeraldSafe else AmberWarning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (isDeviceAdminActive) EmeraldSafe else AmberWarning
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "$localDeviceName (${if (isHostHouseholdOwner) "Host" else "Admin"})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = if (isDeviceAdminActive) {
                                        "Device Admin Lock Active • Remote lock ready"
                                    } else {
                                        "Enable Device Admin to allow remote screen locking"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDeviceAdminActive) EmeraldSafe else AmberWarning
                                )
                            }
                        }
                        if (!isDeviceAdminActive) {
                            Button(
                                onClick = {
                                    deviceAdminLauncher.launch(EclipseDeviceAdminReceiver.buildAddAdminIntent(context))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.geminiBlueAction,
                                    contentColor = WhitePure
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("enable_device_admin_button")
                            ) {
                                Text("Enable Admin", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            StatusPill(text = "Protected", accentColor = EmeraldSafe)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.GpsFixed,
                                contentDescription = "Background GPS status",
                                tint = gpsStatusAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Background GPS Tracking",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = when (locationFlow.level) {
                                        LocationPermissionLevel.ALWAYS_ALLOWED ->
                                            "\"${locationFlow.backgroundOptionLabel}\" active for lost device tracking"
                                        LocationPermissionLevel.FOREGROUND_ONLY ->
                                            "Upgrade to \"${locationFlow.backgroundOptionLabel}\" so this phone can be located even when closed"
                                        LocationPermissionLevel.DENIED ->
                                            "Grant GPS permission for live lost device location"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(text = gpsStatusLabel, accentColor = gpsStatusAccent)
                    }

                    if (!locationFlow.hasForegroundPermission) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { locationFlow.requestAlwaysAllowLocation() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_locate_gps_button")
                        ) {
                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Grant GPS Location for Live Tracking")
                        }
                    } else if (!locationFlow.hasAlwaysAllowPermission) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { locationFlow.requestAlwaysAllowLocation() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.geminiBlueAction,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("lost_device_always_allow_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enable \"${locationFlow.backgroundOptionLabel}\"")
                        }
                    }
                }
            }

            if (isDeviceOnlyMode) {
                item {
                    GlassCard(highlighted = true, accentColor = CrimsonSos, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Google Sign-In Required",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonSos
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Remote Locate, Ring, Lock & Lost Mode sync through your encrypted EclipseHome household cloud. Sign in with Google to locate devices across phones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            // Selected Device Radar / Coordinates Map Card
            selectedDevice?.let { focus ->
                item {
                    val hasCoords = focus.latitude != 0.0 || focus.longitude != 0.0
                    GlassCard(
                        highlighted = true,
                        accentColor = if (focus.lostModeActive) CrimsonSos else palette.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = focus.deviceName.ifBlank { "Tracked Device" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${focus.roleLabel} • ${focus.targetEmail.ifBlank { "Household Member" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                            if (hasCoords) {
                                OutlinedButton(
                                    onClick = {
                                        val lat = String.format(Locale.US, "%.6f", focus.latitude)
                                        val lng = String.format(Locale.US, "%.6f", focus.longitude)
                                        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(focus.deviceName)})")
                                        val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        val fallbackWeb = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://maps.google.com/?q=$lat,$lng")
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        runCatching { context.startActivity(mapIntent) }
                                            .onFailure { runCatching { context.startActivity(fallbackWeb) } }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("open_in_maps_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Maps", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Radar Canvas showing device pin & household peers relative to focus coordinates
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (palette.isDark) Color(0xFF0D1526) else Color(0xFFEEF4FF),
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                                    val maxR = minOf(size.width, size.height) * 0.44f
                                    listOf(0.35f, 0.68f, 1.0f).forEach { ring ->
                                        drawCircle(
                                            color = palette.primary.copy(alpha = 0.20f),
                                            radius = maxR * ring,
                                            center = center,
                                            style = Stroke(width = 1.5f)
                                        )
                                    }
                                    drawLine(
                                        color = palette.primary.copy(alpha = 0.14f),
                                        start = Offset(0f, center.y),
                                        end = Offset(size.width, center.y),
                                        strokeWidth = 1f
                                    )
                                    drawLine(
                                        color = palette.primary.copy(alpha = 0.14f),
                                        start = Offset(center.x, 0f),
                                        end = Offset(center.x, size.height),
                                        strokeWidth = 1f
                                    )

                                    if (hasCoords) {
                                        // Plot secondary devices relative to focused device
                                        val cosLat = cos(Math.toRadians(focus.latitude)).coerceAtLeast(0.2)
                                        lostDevices.filter { it.id != focus.id && (it.latitude != 0.0 || it.longitude != 0.0) }
                                            .forEach { peer ->
                                                val dLat = (peer.latitude - focus.latitude) * 111_000.0
                                                val dLng = (peer.longitude - focus.longitude) * 111_000.0 * cosLat
                                                val px = (center.x + (dLng / 500.0).toFloat() * maxR)
                                                    .coerceIn(24f, size.width - 24f)
                                                val py = (center.y - (dLat / 500.0).toFloat() * maxR)
                                                    .coerceIn(24f, size.height - 24f)
                                                drawCircle(
                                                    color = palette.accent,
                                                    radius = 8.dp.toPx(),
                                                    center = Offset(px, py)
                                                )
                                            }
                                        // Focus device ping halo
                                        drawCircle(
                                            color = (if (focus.lostModeActive) CrimsonSos else palette.primary).copy(alpha = 0.22f),
                                            radius = 24.dp.toPx(),
                                            center = center
                                        )
                                        drawCircle(
                                            color = if (focus.lostModeActive) CrimsonSos else palette.primary,
                                            radius = 10.dp.toPx(),
                                            center = center
                                        )
                                        drawCircle(
                                            color = WhitePure,
                                            radius = 4.dp.toPx(),
                                            center = center
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.cardColor.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = when {
                                            isLocating -> "Acquiring GPS fix…"
                                            hasCoords -> String.format(
                                                Locale.US,
                                                "GPS: %.5f, %.5f (±%.0fm)",
                                                focus.latitude,
                                                focus.longitude,
                                                focus.accuracyMeters
                                            )
                                            else -> "No GPS fix recorded yet — tap Track GPS"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Remote Action Grid: Track GPS | Ring / Silence | Lock (Admin) | Lost Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (focus.id == localDeviceId) {
                                        scope.launch {
                                            isLocating = true
                                            val loc = EmergencyLocationHelper.fetchCurrentLocation(context)
                                            onSyncLocalDevice(
                                                loc,
                                                readBatteryPercent(context),
                                                EclipseDeviceAdminReceiver.isAdminActive(context),
                                                focus.lostModeActive,
                                                focus.lostModeMessage
                                            )
                                            isLocating = false
                                        }
                                    } else {
                                        onIssueCommand(focus, LostDeviceCommand.PING, "")
                                    }
                                },
                                enabled = !readOnlyOffline && !isDeviceOnlyMode,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("locate_action_ping")
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Track GPS", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            val isCurrentlyRinging = if (focus.id == localDeviceId) localRinging else (focus.ringing || focus.pendingCommand == LostDeviceCommand.RING.name)
                            Button(
                                onClick = {
                                    if (focus.id == localDeviceId) {
                                        if (localRinging) LostDeviceAlarmController.stopAlarm(context)
                                        else LostDeviceAlarmController.startAlarm(context)
                                    } else {
                                        onIssueCommand(
                                            focus,
                                            if (isCurrentlyRinging) LostDeviceCommand.STOP_RING else LostDeviceCommand.RING,
                                            ""
                                        )
                                    }
                                },
                                enabled = !readOnlyOffline,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCurrentlyRinging) CrimsonSos else palette.primary,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("locate_action_ring")
                            ) {
                                Icon(
                                    imageVector = if (isCurrentlyRinging) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isCurrentlyRinging) "Stop Ring" else "Ring Alarm", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (focus.id == localDeviceId) {
                                        if (!EclipseDeviceAdminReceiver.isAdminActive(context)) {
                                            deviceAdminLauncher.launch(EclipseDeviceAdminReceiver.buildAddAdminIntent(context))
                                        } else {
                                            EclipseDeviceAdminReceiver.lockDeviceNow(context)
                                        }
                                    } else {
                                        onIssueCommand(focus, LostDeviceCommand.LOCK, "")
                                    }
                                },
                                enabled = !readOnlyOffline && (!isDeviceOnlyMode || focus.id == localDeviceId),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("locate_action_lock")
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lock Device", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = {
                                    lostModeTargetDevice = focus
                                    lostModeMessageDraft = focus.lostModeMessage.ifBlank {
                                        "This device is lost. Contact ${focus.targetEmail.ifBlank { "owner" }} via EclipseHome."
                                    }
                                },
                                enabled = !readOnlyOffline && !isDeviceOnlyMode,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CrimsonSos,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("locate_action_lost_mode")
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (focus.lostModeActive) "Update Lost" else "Lost Mode", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Household Admin & Host Device Roster
            item {
                Text(
                    text = "HOUSEHOLD HOST & ADMIN DEVICES (${lostDevices.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (lostDevices.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No synced devices registered yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Open Find on your Host & Admin phones after signing in with Google to track them live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            } else {
                items(lostDevices, key = { it.id }) { device ->
                    val isSelected = selectedDevice?.id == device.id
                    val isThisPhone = device.id == localDeviceId
                    GlassCard(
                        highlighted = isSelected || device.lostModeActive,
                        accentColor = if (device.lostModeActive) CrimsonSos else palette.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDeviceId = device.id }
                            .testTag("lost_device_card_${device.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background((if (device.lostModeActive) CrimsonSos else palette.primary).copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhoneAndroid,
                                        contentDescription = device.deviceName,
                                        tint = if (device.lostModeActive) CrimsonSos else palette.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = buildString {
                                            append(device.deviceName.ifBlank { "Device" })
                                            if (isThisPhone) append(" (This Phone)")
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = "${device.roleLabel} • ${device.targetEmail}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.BatteryStd, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${device.batteryPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                if (device.deviceAdminActive) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Admin Lock", style = MaterialTheme.typography.labelSmall, color = EmeraldSafe)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    val target = lostModeTargetDevice
    if (target != null) {
        AlertDialog(
            onDismissRequest = { lostModeTargetDevice = null },
            containerColor = palette.sheetSurface,
            titleContentColor = palette.inkPrimary,
            textContentColor = palette.inkSecondary,
            title = { Text("Activate Lost Mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Display a full-screen recovery lock message and lock ${target.deviceName} via Device Admin:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = lostModeMessageDraft,
                        onValueChange = { lostModeMessageDraft = it },
                        label = { Text("Recovery Message") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("lost_mode_message_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onIssueCommand(target, LostDeviceCommand.LOST_MODE, lostModeMessageDraft.trim())
                        lostModeTargetDevice = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonSos, contentColor = WhitePure),
                    modifier = Modifier.testTag("confirm_lost_mode_button")
                ) {
                    Text("Lock in Lost Mode")
                }
            },
            dismissButton = {
                TextButton(onClick = { lostModeTargetDevice = null }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }
}
