package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseBackdrop
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSosDeep
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun ConnectivityGateOverlay(
    cachedDeviceCount: Int,
    cachedSensorCount: Int,
    cachedAdminCount: Int,
    onRetryConnection: () -> Unit,
    onOpenCachedMode: () -> Unit,
    onOpenEmergencySos: () -> Unit
) {
    EclipseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = "No internet connection",
                    tint = AmberWarning,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                StatusPill(
                    text = "INTERNET REQUIRED",
                    accentColor = AmberWarning
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.offline_gate_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = InkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.offline_gate_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "OFFLINE CACHE & ACCESSIBILITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanTelemetry
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$cachedDeviceCount devices • $cachedSensorCount sensors • $cachedAdminCount emergency admins cached locally.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onRetryConnection,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("offline_retry_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry connection")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.offline_retry_connection))
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onOpenCachedMode,
                    border = BorderStroke(1.dp, MatteHairline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MatteCardWhite,
                        contentColor = OrchidGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("offline_cached_mode_button")
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = "View cached data", tint = OrchidGlow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.offline_view_cached),
                        color = OrchidGlow
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onOpenEmergencySos,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonSosDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("offline_sos_button")
                ) {
                    Icon(Icons.Rounded.Sos, contentDescription = "Emergency SOS")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.offline_emergency_sos))
                }
            }
        }
    }
}

@Composable
fun OfflineMissingDialog(
    onOk: () -> Unit
) {
    val palette = EclipseTheme.palette
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onOk,
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ),
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = "No Internet connection",
                tint = AmberWarning,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "No Internet Connection",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = "Your Internet connexion is missing, return later.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_missing_message")
            )
        },
        confirmButton = {
            Button(
                onClick = onOk,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("offline_missing_ok_button")
            ) {
                Text("OK", color = WhitePure)
            }
        },
        modifier = Modifier.testTag("offline_missing_dialog")
    )
}

@Composable
fun OfflineCachedBanner(
    isGuestMode: Boolean = false,
    onRetryConnection: () -> Unit = {},
    onOpenSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        highlighted = true,
        accentColor = AmberWarning,
        cornerRadius = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("offline_status_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isGuestMode) "OFFLINE • GUEST MODE" else "OFFLINE MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
                Text(
                    text = if (isGuestMode) {
                        "App works offline. AI features are paused."
                    } else {
                        "Routines still work. AI & gifting are paused."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onRetryConnection,
                    border = BorderStroke(1.dp, MatteHairline),
                    modifier = Modifier.testTag("offline_banner_retry_btn")
                ) {
                    Text("Retry", color = OrchidGlow)
                }
                Button(
                    onClick = onOpenSos,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonSosDeep,
                        contentColor = WhitePure
                    )
                ) {
                    Text("SOS", color = WhitePure)
                }
            }
        }
    }
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteCardWhite: Color @Composable get() = EclipseTheme.palette.cardColor
private val MatteHairline: Color @Composable get() = EclipseTheme.palette.hairline
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
