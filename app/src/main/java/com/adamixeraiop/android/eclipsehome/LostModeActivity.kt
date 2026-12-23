package com.adamixeraiop.android.eclipsehome

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamixeraiop.android.eclipsehome.core.EclipseDeviceAdminReceiver
import com.adamixeraiop.android.eclipsehome.core.LostDeviceAlarmController
import com.adamixeraiop.android.eclipsehome.core.configureAppCheck
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseHomeTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

/**
 * Full-screen Lost Mode lock overlay shown when a Host or Admin phone is marked Lost remotely.
 */
class LostModeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val ownerEmail = intent?.getStringExtra(EXTRA_OWNER_EMAIL).orEmpty()
        val message = intent?.getStringExtra(EXTRA_LOST_MESSAGE).orEmpty()
            .ifBlank { "This device has been locked in EclipseHome Lost Mode. Please contact the owner to return it." }
        val deviceName = intent?.getStringExtra(EXTRA_DEVICE_NAME).orEmpty()
            .ifBlank { "EclipseHome Device" }

        setContent {
            val ringing by LostDeviceAlarmController.isRinging.collectAsStateWithLifecycle()
            EclipseHomeTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF090D18), Color(0xFF1A0D18), Color(0xFF0A1020))
                            )
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF141B2D).copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, CrimsonSos.copy(alpha = 0.5f)),
                        shadowElevation = 18.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonSos.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lost Mode Locked",
                                    tint = CrimsonSos,
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Text(
                                text = "LOST MODE ACTIVE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CrimsonSos
                            )
                            Text(
                                text = deviceName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = WhitePure,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center
                            )

                            if (ownerEmail.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Owner: $ownerEmail",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WhitePure
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            if (ownerEmail.isNotBlank()) {
                                Button(
                                    onClick = {
                                        val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$ownerEmail")).apply {
                                            putExtra(Intent.EXTRA_SUBJECT, "Found Lost Device: $deviceName")
                                        }
                                        runCatching { startActivity(mail) }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonSos, contentColor = WhitePure),
                                    modifier = Modifier.fillMaxWidth().testTag("lost_mode_contact_owner")
                                ) {
                                    Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Contact Owner")
                                }
                            }

                            if (ringing) {
                                OutlinedButton(
                                    onClick = { LostDeviceAlarmController.stopAlarm(this@LostModeActivity) },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().testTag("lost_mode_stop_alarm")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, tint = WhitePure, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Silence Alarm", color = WhitePure)
                                }
                            }

                            if (EclipseDeviceAdminReceiver.isAdminActive(this@LostModeActivity)) {
                                OutlinedButton(
                                    onClick = { EclipseDeviceAdminReceiver.lockDeviceNow(this@LostModeActivity) },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Lock Screen Now", color = WhitePure)
                                }
                            }

                            TextButton(
                                onClick = {
                                    LostDeviceAlarmController.stopAlarm(this@LostModeActivity)
                                    finish()
                                },
                                modifier = Modifier.testTag("lost_mode_dismiss")
                            ) {
                                Text("Owner Recovered • Dismiss", color = Color(0xFF93C5FD))
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_OWNER_EMAIL = "extra_owner_email"
        private const val EXTRA_LOST_MESSAGE = "extra_lost_message"
        private const val EXTRA_DEVICE_NAME = "extra_device_name"

        fun launch(
            context: Context,
            deviceName: String,
            ownerEmail: String,
            lostMessage: String
        ) {
            val intent = Intent(context, LostModeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_DEVICE_NAME, deviceName)
                putExtra(EXTRA_OWNER_EMAIL, ownerEmail)
                putExtra(EXTRA_LOST_MESSAGE, lostMessage)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
