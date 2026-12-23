package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.AlertLevel
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.SensorType
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.SensorSparkline
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun SensorsScreen(
    sensors: List<HomeSensor>,
    readOnlyOffline: Boolean,
    isDeviceOnlyMode: Boolean = false,
    onSimulateSensorReading: (HomeSensor, Double) -> Unit,
    onOpenAddDevice: () -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = extraBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Real-Time Sensors",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = when {
                            readOnlyOffline -> "Showing last cached sensor telemetry from Room."
                            isDeviceOnlyMode -> "Local telemetry from linked Bluetooth sensors and appliances."
                            else -> "Live household telemetry synced with Firestore. Test spikes to trigger automation rules."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
                if (!readOnlyOffline && sensors.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenAddDevice,
                        modifier = Modifier.testTag("sensors_header_add_device_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.dashboard_add_device),
                            tint = OrchidGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.dashboard_add_device), color = OrchidGlow)
                    }
                }
            }
        }

        if (sensors.isEmpty()) {
            item {
                GlassCard(
                    highlighted = true,
                    accentColor = CyanTelemetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = stringResource(R.string.empty_no_device_linked),
                            tint = CyanTelemetry,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.empty_no_device_linked),
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("sensors_empty_text")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Link a Bluetooth Sensor Hub, Air Conditioner, Thermostat, Air Purifier, or Camera to monitor live telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onOpenAddDevice,
                            enabled = !readOnlyOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletDeep,
                                contentColor = WhitePure
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sensors_add_device_empty_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.dashboard_add_device))
                        }
                    }
                }
            }
        } else {
            items(sensors, key = { it.id }) { sensor ->
                val alertLevel = sensor.parsedAlertLevel
                val accent = when (alertLevel) {
                    AlertLevel.NORMAL -> CyanTelemetry
                    AlertLevel.ELEVATED -> AmberWarning
                    AlertLevel.CRITICAL -> CrimsonSos
                }

                GlassCard(
                    highlighted = alertLevel != AlertLevel.NORMAL,
                    accentColor = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sensor_card_${sensor.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = sensor.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = "${sensor.room} • ${sensor.parsedType.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        StatusPill(
                            text = alertLevel.label.uppercase(),
                            accentColor = accent
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${formatSensorValue(sensor.readingValue)} ${sensor.unit}",
                            style = MaterialTheme.typography.displaySmall,
                            color = accent
                        )
                        Text(
                            text = "${sensor.historyPoints.size} samples",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    SensorSparkline(
                        points = sensor.historyPoints.ifEmpty { listOf(sensor.readingValue) },
                        lineColor = accent
                    )

                    if (!readOnlyOffline) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val (normalVal, spikeVal, spikeLabel) = when (sensor.parsedType) {
                                SensorType.AIR_QUALITY -> Triple(38.0, 145.0, "Test AQI Spike")
                                SensorType.TEMPERATURE -> Triple(22.0, 29.5, "Test Heat +")
                                SensorType.HUMIDITY -> Triple(48.0, 78.0, "Test Humid +")
                                SensorType.MOTION, SensorType.DOOR_CONTACT -> Triple(0.0, 1.0, "Trigger Event")
                            }
                            OutlinedButton(
                                onClick = { onSimulateSensorReading(sensor, spikeVal) },
                                border = BorderStroke(1.dp, MatteHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(spikeLabel, color = OrchidGlow)
                            }
                            OutlinedButton(
                                onClick = { onSimulateSensorReading(sensor, normalVal) },
                                border = BorderStroke(1.dp, MatteHairline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Normalize", color = EmeraldSafe)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteHairline: Color @Composable get() = EclipseTheme.palette.hairline
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
