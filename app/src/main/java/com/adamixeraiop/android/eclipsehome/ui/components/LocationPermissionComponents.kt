package com.adamixeraiop.android.eclipsehome.ui.components

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.EmergencyLocationHelper
import com.adamixeraiop.android.eclipsehome.core.LocationPermissionLevel
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Stable
class LocationPermissionFlowController(
    val level: LocationPermissionLevel,
    val backgroundOptionLabel: String,
    val requestForegroundLocation: () -> Unit,
    val requestAlwaysAllowLocation: () -> Unit,
    val openSystemSettings: () -> Unit
) {
    val hasForegroundPermission: Boolean
        get() = level != LocationPermissionLevel.DENIED

    val hasAlwaysAllowPermission: Boolean
        get() = level == LocationPermissionLevel.ALWAYS_ALLOWED
}

/**
 * Coordinates the Android-compliant two-step location flow across screens:
 * 1. Requests foreground location (FINE + COARSE) separately first.
 * 2. Displays a prominent in-app disclosure explaining Lost Device, Emergency SOS, and Home Automations.
 * 3. Launches ACCESS_BACKGROUND_LOCATION on Android 10+ (API 29+) with automatic fallback to
 *    Android App Details settings if the OS suppresses repeated prompts.
 * 4. Automatically refreshes permission state on Lifecycle.Event.ON_RESUME.
 */
@Composable
fun rememberLocationPermissionFlow(
    onPermissionUpdated: (LocationPermissionLevel) -> Unit = {}
): LocationPermissionFlowController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestCallback by rememberUpdatedState(onPermissionUpdated)

    var level by remember {
        mutableStateOf(EmergencyLocationHelper.resolveLocationPermissionLevel(context))
    }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var pendingAlwaysAllowAfterForeground by remember { mutableStateOf(false) }
    var bgRequestStartedElapsedMs by remember { mutableLongStateOf(0L) }

    val backgroundOptionLabel = remember(context) {
        EmergencyLocationHelper.resolveBackgroundOptionLabel(context)
    }

    fun refreshLevel(notify: Boolean = true): LocationPermissionLevel {
        val updated = EmergencyLocationHelper.resolveLocationPermissionLevel(context)
        level = updated
        if (notify) latestCallback(updated)
        return updated
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshLevel(notify = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val updated = refreshLevel(notify = true)
        val elapsed = SystemClock.elapsedRealtime() - bgRequestStartedElapsedMs
        // On Android 11+, if the user previously dismissed background location, the OS may
        // silently reject the request in < 350ms without opening Location settings.
        if (!granted && updated != LocationPermissionLevel.ALWAYS_ALLOWED && elapsed in 0L..350L) {
            EmergencyLocationHelper.openAppLocationSettings(context)
        }
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val updated = refreshLevel(notify = true)
        if (pendingAlwaysAllowAfterForeground) {
            pendingAlwaysAllowAfterForeground = false
            if (updated == LocationPermissionLevel.FOREGROUND_ONLY) {
                showDisclosureDialog = true
            }
        }
    }

    fun launchForegroundRequest() {
        foregroundPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun launchStepTwoBackgroundRequest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bgRequestStartedElapsedMs = SystemClock.elapsedRealtime()
            backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            refreshLevel(notify = true)
        }
    }

    if (showDisclosureDialog) {
        BackgroundLocationDisclosureDialog(
            backgroundOptionLabel = backgroundOptionLabel,
            onContinue = {
                showDisclosureDialog = false
                launchStepTwoBackgroundRequest()
            },
            onDismiss = {
                showDisclosureDialog = false
            }
        )
    }

    return LocationPermissionFlowController(
        level = level,
        backgroundOptionLabel = backgroundOptionLabel,
        requestForegroundLocation = {
            pendingAlwaysAllowAfterForeground = false
            launchForegroundRequest()
        },
        requestAlwaysAllowLocation = {
            val current = refreshLevel(notify = false)
            when (current) {
                LocationPermissionLevel.DENIED -> {
                    pendingAlwaysAllowAfterForeground = true
                    launchForegroundRequest()
                }
                LocationPermissionLevel.FOREGROUND_ONLY -> {
                    showDisclosureDialog = true
                }
                LocationPermissionLevel.ALWAYS_ALLOWED -> {
                    EmergencyLocationHelper.openAppLocationSettings(context)
                }
            }
        },
        openSystemSettings = {
            EmergencyLocationHelper.openAppLocationSettings(context)
        }
    )
}

@Composable
fun BackgroundLocationDisclosureDialog(
    backgroundOptionLabel: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        titleContentColor = palette.inkPrimary,
        textContentColor = palette.inkSecondary,
        modifier = Modifier.testTag("background_location_disclosure_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.location_disclosure_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.location_disclosure_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkPrimary
                )
                DisclosureBulletRow(
                    icon = Icons.Rounded.PhoneAndroid,
                    text = stringResource(R.string.location_disclosure_lost_device)
                )
                DisclosureBulletRow(
                    icon = Icons.Rounded.Sos,
                    text = stringResource(R.string.location_disclosure_sos)
                )
                DisclosureBulletRow(
                    icon = Icons.Rounded.AutoMode,
                    text = stringResource(R.string.location_disclosure_automations)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.location_disclosure_instruction, backgroundOptionLabel),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.glow
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = WhitePure
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("background_location_confirm_button")
            ) {
                Text(stringResource(R.string.location_disclosure_continue))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("background_location_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.location_disclosure_not_now),
                    color = palette.inkSecondary
                )
            }
        }
    )
}

@Composable
private fun DisclosureBulletRow(
    icon: ImageVector,
    text: String
) {
    val palette = EclipseTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary
        )
    }
}
