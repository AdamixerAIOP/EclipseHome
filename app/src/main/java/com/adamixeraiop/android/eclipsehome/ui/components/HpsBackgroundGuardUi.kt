package com.adamixeraiop.android.eclipsehome.ui.components

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamixeraiop.android.eclipsehome.core.HpsBackgroundMalwareGuard
import com.adamixeraiop.android.eclipsehome.core.HpsBackgroundThreatAlert
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HpsBackgroundGuardSheet(
    onInspectThreat: (HpsBackgroundThreatAlert) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val scope = rememberCoroutineScope()
    val status by HpsBackgroundMalwareGuard.status.collectAsStateWithLifecycle()

    var batteryUnrestricted by remember { mutableStateOf(HpsBackgroundMalwareGuard.isIgnoringBatteryOptimizations(context)) }
    var allFilesGranted by remember { mutableStateOf(HpsBackgroundMalwareGuard.hasAllFilesAccess()) }
    var notificationsGranted by remember { mutableStateOf(HpsBackgroundMalwareGuard.hasNotificationPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        HpsBackgroundMalwareGuard.loadStatus(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryUnrestricted = HpsBackgroundMalwareGuard.isIgnoringBatteryOptimizations(context)
                allFilesGranted = HpsBackgroundMalwareGuard.hasAllFilesAccess()
                notificationsGranted = HpsBackgroundMalwareGuard.hasNotificationPermission(context)
                HpsBackgroundMalwareGuard.loadStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheetSurface,
        contentColor = palette.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("hps_background_guard_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = if (status.enabled) EmeraldSafe else palette.glow,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Background Guard (30 min)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Scans storage files, scripts & readable system paths",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                Switch(
                    checked = status.enabled,
                    onCheckedChange = { enable ->
                        HpsBackgroundMalwareGuard.setEnabled(context, enable)
                        if (enable && !batteryUnrestricted) {
                            runCatching {
                                context.startActivity(HpsBackgroundMalwareGuard.createRequestIgnoreBatteryIntent(context))
                            }
                        }
                    },
                    modifier = Modifier.testTag("hps_bg_guard_switch")
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Required Permissions",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )

                    GuardPermissionRow(
                        icon = Icons.Rounded.BatterySaver,
                        title = "Unrestricted Battery",
                        subtitle = if (batteryUnrestricted) "Granted — 30-min scans stay active" else "Needed so scans run while app is closed",
                        granted = batteryUnrestricted,
                        buttonLabel = "Allow",
                        testTag = "hps_bg_battery_btn",
                        onClick = {
                            runCatching {
                                context.startActivity(HpsBackgroundMalwareGuard.createRequestIgnoreBatteryIntent(context))
                            }
                        }
                    )

                    GuardPermissionRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "All Files Access",
                        subtitle = if (allFilesGranted) "Granted — scans downloads, APKs & scripts" else "Allow to inspect device files & scripts",
                        granted = allFilesGranted,
                        buttonLabel = "Open",
                        testTag = "hps_bg_files_btn",
                        onClick = {
                            runCatching {
                                context.startActivity(HpsBackgroundMalwareGuard.createAllFilesAccessIntent(context))
                            }
                        }
                    )

                    GuardPermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Security Alerts",
                        subtitle = if (notificationsGranted) "Granted — instant threat notifications" else "Allow alerts even outside the app",
                        granted = notificationsGranted,
                        buttonLabel = "Enable",
                        testTag = "hps_bg_notif_btn",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AmberWarning.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Note: On non-rooted Android devices, private app data folders (/data/data) and SELinux-locked system files cannot be read by any app. H.P.S scans all accessible storage files, scripts, and world-readable system paths safely.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Scan status summary + manual trigger
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardColor,
                border = BorderStroke(1.dp, palette.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val lastText = if (status.lastScanAtMs > 0L) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(status.lastScanAtMs))
                    } else {
                        "Not run yet"
                    }
                    Text(
                        text = "Last Scan: $lastText",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${status.totalFilesInspected} files checked • ${status.scriptsAndApksChecked} scripts/APKs • ${status.systemFilesScanned} system files • ${status.restrictedPathsSkipped} restricted skipped",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                HpsBackgroundMalwareGuard.runScanNow(context)
                            }
                        },
                        enabled = !status.isScanning,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("hps_bg_scan_now_btn")
                    ) {
                        if (status.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scanning device files…")
                        } else {
                            Text("Scan Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Detected threats list
            if (status.threats.isNotEmpty()) {
                Text(
                    text = "Detected Threats (${status.threats.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonSos
                )
                status.threats.forEach { threat ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CrimsonSos.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, CrimsonSos.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = CrimsonSos,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${threat.fileName} • ${threat.verdict.label} (${threat.riskScore}/100)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonSos
                                )
                                Text(
                                    text = threat.filePath,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1
                                )
                            }
                            TextButton(
                                onClick = {
                                    onInspectThreat(threat)
                                    onDismiss()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Inspect", color = palette.glow)
                            }
                            IconButton(
                                onClick = { HpsBackgroundMalwareGuard.clearThreat(context, threat.id) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Dismiss threat alert",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GuardPermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EclipseTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) EmeraldSafe else AmberWarning,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onClick,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Text(buttonLabel, color = palette.glow)
            }
        }
    }
}
