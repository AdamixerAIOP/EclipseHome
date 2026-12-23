package com.adamixeraiop.android.eclipsehome.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.CapturedLocation
import com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper
import com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.DeliveryChannel
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.components.rememberLocationPermissionFlow
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSosDeep
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencySosSheet(
    isOnline: Boolean,
    isDeviceOnlyMode: Boolean = false,
    senderName: String,
    admins: List<AdminContact>,
    onDismiss: () -> Unit,
    onSendOnlineSos: (CapturedLocation?, String, DeliveryChannel) -> Unit,
    resolveAdminPhones: suspend () -> List<String>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isLocating by remember { mutableStateOf(false) }
    var capturedLocation by remember { mutableStateOf<CapturedLocation?>(null) }
    var customNote by remember { mutableStateOf("Need immediate assistance!") }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val locationFlow = rememberLocationPermissionFlow { updatedLevel ->
        if (updatedLevel != LocationPermissionLevel.DENIED) {
            scope.launch {
                isLocating = true
                capturedLocation = EmergencyLocationHelper.fetchCurrentLocation(context)
                isLocating = false
                if (capturedLocation == null) {
                    statusNote = "GPS fix unavailable right now; SOS will still notify admins."
                } else {
                    statusNote = null
                }
            }
        } else {
            statusNote = "Location permission denied — SOS will send without coordinates."
        }
    }

    LaunchedEffect(locationFlow.hasForegroundPermission) {
        if (locationFlow.hasForegroundPermission && capturedLocation == null) {
            isLocating = true
            capturedLocation = EmergencyLocationHelper.fetchCurrentLocation(context)
            isLocating = false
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Sos,
                    contentDescription = "Emergency SOS",
                    tint = CrimsonSos,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Emergency SOS Dispatch",
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary
                    )
                    StatusPill(
                        text = when {
                            isDeviceOnlyMode -> "DEVICE-ONLY • SMS INTENT READY"
                            isOnline -> "ONLINE • IN-APP + SMS READY"
                            else -> "OFFLINE • SMS INTENT READY"
                        },
                        accentColor = when {
                            isDeviceOnlyMode -> OrchidGlow
                            isOnline -> EmeraldSafe
                            else -> AmberWarning
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val locBadgeAccent = when (locationFlow.level) {
                LocationPermissionLevel.ALWAYS_ALLOWED -> EmeraldSafe
                LocationPermissionLevel.FOREGROUND_ONLY -> AmberWarning
                LocationPermissionLevel.DENIED -> CrimsonSos
            }
            val locBadgeLabel = when (locationFlow.level) {
                LocationPermissionLevel.ALWAYS_ALLOWED -> stringResource(R.string.location_status_always)
                LocationPermissionLevel.FOREGROUND_ONLY -> stringResource(R.string.location_status_while_using)
                LocationPermissionLevel.DENIED -> stringResource(R.string.location_status_denied)
            }

            GlassCard(
                highlighted = true,
                accentColor = if (capturedLocation != null) CyanTelemetry else AmberWarning,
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
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Location",
                            tint = CyanTelemetry
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = when {
                                    isLocating -> "Acquiring GPS coordinates…"
                                    capturedLocation != null -> {
                                        val loc = capturedLocation!!
                                        "${String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)} (±${loc.accuracyMeters.toInt()}m)"
                                    }
                                    !locationFlow.hasForegroundPermission -> "Location permission not granted"
                                    else -> "GPS fix pending"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "Recipients: ${admins.size} configured admin(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                    if (isLocating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = CyanTelemetry,
                            strokeWidth = 2.dp
                        )
                    } else {
                        StatusPill(text = locBadgeLabel, accentColor = locBadgeAccent)
                    }
                }

                if (!locationFlow.hasForegroundPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { locationFlow.requestForegroundLocation() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sos_grant_location_button")
                    ) {
                        Text("Grant Location Permission", color = OrchidGlow)
                    }
                } else if (!locationFlow.hasAlwaysAllowPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { locationFlow.requestAlwaysAllowLocation() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sos_upgrade_always_allow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = OrchidGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Upgrade to \"${locationFlow.backgroundOptionLabel}\"",
                            color = OrchidGlow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = customNote,
                onValueChange = { customNote = it },
                label = { Text("Emergency Message") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (!statusNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusNote!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isOnline && !isDeviceOnlyMode) {
                Button(
                    onClick = {
                        onSendOnlineSos(capturedLocation, customNote, DeliveryChannel.IN_APP)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonSosDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sos_send_online_button")
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Live Location In-App (Online Admins)")
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val phones = resolveAdminPhones()
                            val body = EmergencyLocationHelper.buildSosSmsBody(
                                senderName = senderName,
                                location = capturedLocation,
                                customNote = customNote
                            )
                            val launched = EmergencyLocationHelper.launchOfflineSmsIntent(
                                context = context,
                                adminPhones = phones,
                                smsBody = body
                            )
                            if (!launched) {
                                statusNote = "No SMS app found on this device."
                            } else {
                                onSendOnlineSos(capturedLocation, customNote, DeliveryChannel.SMS)
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sos_send_sms_secondary_button")
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, tint = OrchidGlow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Also Open Pre-Filled SMS", color = OrchidGlow)
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            val phones = resolveAdminPhones()
                            val body = EmergencyLocationHelper.buildSosSmsBody(
                                senderName = senderName,
                                location = capturedLocation,
                                customNote = customNote
                            )
                            val launched = EmergencyLocationHelper.launchOfflineSmsIntent(
                                context = context,
                                adminPhones = phones,
                                smsBody = body
                            )
                            if (!launched) {
                                statusNote = "No SMS app found on this device."
                            } else {
                                if (isDeviceOnlyMode) {
                                    onSendOnlineSos(capturedLocation, customNote, DeliveryChannel.SMS)
                                }
                                onDismiss()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("sos_send_offline_sms_button")
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isDeviceOnlyMode) {
                            "Open Pre-Filled SMS to Admins (Device-Only)"
                        } else {
                            "Open Pre-Filled SMS to Admins (Offline)"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
