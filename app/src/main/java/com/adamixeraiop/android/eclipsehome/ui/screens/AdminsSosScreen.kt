package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.data.model.AlertStatus
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.InvitationDeliveryMode
import com.adamixeraiop.android.eclipsehome.data.model.InvitationStatus
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSosDeep
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import java.util.Locale

@Composable
fun AdminsSosScreen(
    currentUserEmail: String,
    admins: List<AdminContact>,
    outgoingInvitations: List<AdminInvitation> = emptyList(),
    alerts: List<EmergencyAlert>,
    readOnlyOffline: Boolean,
    isDeviceOnlyMode: Boolean = false,
    isCheckingInviteAccount: Boolean = false,
    adminInviteEmailError: String? = null,
    adminInviteSuccessTick: Int = 0,
    onClearInviteError: () -> Unit = {},
    onAddAdmin: (String, String, String, String) -> Unit,
    onRemoveAdmin: (AdminContact) -> Unit = {},
    onOpenSosSheet: () -> Unit,
    onAcknowledgeAlert: (EmergencyAlert) -> Unit,
    onRequireGoogleSignIn: () -> Unit = {},
    isPremium: Boolean = false,
    isPremiumLiteOrFull: Boolean = isPremium,
    onOpenLostDeviceFinder: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onSignOut: () -> Unit,
    extraBottomPadding: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    var showAddAdminDialog by remember { mutableStateOf(false) }
    var showGuestSignInRequiredDialog by remember { mutableStateOf(false) }
    var baselineSuccessTick by remember { mutableIntStateOf(adminInviteSuccessTick) }

    val openInviteFlow = {
        if (isDeviceOnlyMode) {
            showGuestSignInRequiredDialog = true
        } else {
            baselineSuccessTick = adminInviteSuccessTick
            onClearInviteError()
            showAddAdminDialog = true
        }
    }

    LaunchedEffect(adminInviteSuccessTick) {
        if (showAddAdminDialog && adminInviteSuccessTick > baselineSuccessTick) {
            showAddAdminDialog = false
        }
    }

    val pendingInvites = remember(outgoingInvitations) {
        outgoingInvitations.filter { it.parsedStatus == InvitationStatus.PENDING }
    }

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
                        text = "Admins & Safety SOS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = if (isDeviceOnlyMode) {
                            "Device-only Guest mode • No multi-device sync"
                        } else {
                            "Signed in as $currentUserEmail"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                val signOutLabel = stringResource(
                    if (isDeviceOnlyMode) R.string.auth_exit_guest else R.string.auth_sign_out
                )
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, MatteHairline),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = signOutLabel,
                        tint = OrchidGlow
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(signOutLabel, color = OrchidGlow)
                }
            }
        }

        // Studio: Plans, Coins, Themes, Logo & Trusted Apps
        item {
            GlassCard(
                highlighted = isPremium,
                accentColor = OrchidGlow,
                onClick = onOpenStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admins_open_studio_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "EclipseHome Studio",
                            tint = OrchidGlow
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isPremium) "EclipseHome Studio (Premium Active)" else "Plans, Themes & Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "Coins, Light/Dark & Custom Themes, App Logo & AI History",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                    TextButton(onClick = onOpenStudio) {
                        Text(if (isPremium) "Customize" else "Open", color = OrchidGlow)
                    }
                }
            }
        }

        // Locate Lost Admin & Host Device Card
        item {
            GlassCard(
                highlighted = isPremiumLiteOrFull,
                accentColor = CyanTelemetry,
                onClick = onOpenLostDeviceFinder,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admins_locate_device_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Locate Lost Admin & Host Device",
                            tint = CyanTelemetry
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Locate Lost Admin & Host Device",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "Track live GPS, Ring loudly, Lock remotely via Device Admin, or enable Lost Mode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenLostDeviceFinder,
                        modifier = Modifier.testTag("admins_locate_device_button")
                    ) {
                        Text(if (isPremiumLiteOrFull) "Open Find" else "Lite+", color = CyanTelemetry)
                    }
                }
            }
        }

        // Big Emergency SOS Launch Card
        item {
            GlassCard(
                highlighted = true,
                accentColor = CrimsonSos,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "EMERGENCY LOCATION SHARING",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonSos
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isDeviceOnlyMode) {
                        "Device-only Guest mode: share your GPS coordinates with household admins via pre-filled SMS."
                    } else {
                        "Share your GPS coordinates with household admins — live via EclipseHome when online, or pre-filled SMS when offline."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenSosSheet,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonSosDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admins_tab_sos_button")
                ) {
                    Icon(Icons.Rounded.Sos, contentDescription = "Open Emergency SOS")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Trigger Emergency SOS")
                }
            }
        }

        // Admins List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HOUSEHOLD ADMINS (${admins.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = OrchidGlow
                )
                if (!readOnlyOffline && admins.isNotEmpty()) {
                    TextButton(
                        onClick = openInviteFlow,
                        modifier = Modifier.testTag("add_admin_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add with E-Mail", tint = OrchidGlow)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add with E-Mail", color = OrchidGlow)
                    }
                }
            }
        }

        if (admins.isEmpty()) {
            item {
                GlassCard(
                    highlighted = true,
                    accentColor = OrchidGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = stringResource(R.string.empty_no_admin),
                            tint = OrchidGlow,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.empty_no_admin),
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("admins_empty_text")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isDeviceOnlyMode) {
                                "Sign in with Google to verify an admin's EclipseHome account and send invitations."
                            } else {
                                "Add a trusted household admin by E-Mail to verify their account and share SOS alerts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (!readOnlyOffline) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = openInviteFlow,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VioletDeep,
                                    contentColor = WhitePure
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("admins_add_email_empty_button")
                            ) {
                                Icon(Icons.Rounded.Email, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.admins_add_with_email))
                            }
                        }
                    }
                }
            }
        } else {
            items(admins, key = { "adm_${it.id}" }) { admin ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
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
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Admin",
                                tint = CyanTelemetry
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = admin.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = admin.email.ifBlank { "No E-Mail specified" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Phone,
                                        contentDescription = null,
                                        tint = if (admin.phone.isNotBlank()) EmeraldSafe else InkSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = admin.phone.ifBlank { "E-Mail alerts (SMS phone optional)" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (admin.phone.isNotBlank()) EmeraldSafe else InkSecondary
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(text = admin.roleLabel, accentColor = OrchidGlow)
                            if (!readOnlyOffline) {
                                IconButton(
                                    onClick = { onRemoveAdmin(admin) },
                                    modifier = Modifier.testTag("remove_admin_${admin.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${admin.displayName}",
                                        tint = CrimsonSos
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pendingInvites.isNotEmpty() && !isDeviceOnlyMode) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "PENDING INVITATIONS (${pendingInvites.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberWarning
                )
            }
            items(pendingInvites, key = { "inv_${it.id}" }) { invite ->
                val modeLabel = if (invite.parsedDeliveryMode == InvitationDeliveryMode.IN_APP) {
                    "Notified in-app • Waiting for response"
                } else {
                    "Email link invitation • Waiting for response"
                }
                GlassCard(
                    accentColor = AmberWarning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Pending invitation",
                                tint = AmberWarning
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = invite.inviteeName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = invite.inviteeEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                            }
                        }
                        StatusPill(text = "PENDING", accentColor = AmberWarning)
                    }
                }
            }
        }

        // SOS History
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "RECENT SOS ALERTS (${alerts.size})",
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonSos
            )
        }

        if (alerts.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No emergency SOS alerts recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        } else {
            items(alerts, key = { "alert_${it.id}" }) { alert ->
                val isActive = alert.parsedStatus == AlertStatus.ACTIVE
                GlassCard(
                    highlighted = isActive,
                    accentColor = if (isActive) CrimsonSos else EmeraldSafe,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${alert.senderName} • ${alert.deliveryChannel}",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        StatusPill(
                            text = alert.status,
                            accentColor = if (isActive) CrimsonSos else EmeraldSafe
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "GPS: ${String.format(Locale.US, "%.5f, %.5f", alert.latitude, alert.longitude)} (±${alert.accuracyMeters.toInt()}m)",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanTelemetry
                    )
                    if (isActive && !readOnlyOffline) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onAcknowledgeAlert(alert) },
                            border = BorderStroke(1.dp, MatteHairline)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Acknowledge", tint = EmeraldSafe)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Acknowledge Alert", color = EmeraldSafe)
                        }
                    } else if (!alert.acknowledgedBy.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Acknowledged by ${alert.acknowledgedBy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSafe
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAddAdminDialog) {
        AddAdminWithEmailDialog(
            senderEmail = currentUserEmail,
            isChecking = isCheckingInviteAccount,
            emailError = adminInviteEmailError,
            onClearError = onClearInviteError,
            onDismiss = {
                onClearInviteError()
                showAddAdminDialog = false
            },
            onConfirm = { name, email, phone, role ->
                onAddAdmin(name, email, phone, role)
            }
        )
    }

    if (showGuestSignInRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showGuestSignInRequiredDialog = false },
            containerColor = MatteSheetSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = OrchidGlow
                )
            },
            title = { Text(stringResource(R.string.admin_guest_signin_title)) },
            text = {
                Text(
                    text = stringResource(R.string.admin_guest_signin_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGuestSignInRequiredDialog = false
                        onRequireGoogleSignIn()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VioletDeep,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier.testTag("guest_require_google_signin_button")
                ) {
                    Text(stringResource(R.string.auth_sign_in_google))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuestSignInRequiredDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun AddAdminWithEmailDialog(
    senderEmail: String,
    isChecking: Boolean,
    emailError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Co-Admin") }

    val cleanEmail = email.trim()
    val emailValid = cleanEmail.contains("@") && cleanEmail.indexOf('@') in 1 until cleanEmail.lastIndex

    AlertDialog(
        onDismissRequest = { if (!isChecking) onDismiss() },
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        title = { Text(stringResource(R.string.admins_add_with_email)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (senderEmail.isNotBlank()) {
                    Text(
                        text = "Invitation sent from $senderEmail",
                        style = MaterialTheme.typography.labelSmall,
                        color = OrchidGlow
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (emailError != null) onClearError()
                    },
                    label = { Text("Admin E-Mail Address *") },
                    isError = !emailError.isNullOrBlank(),
                    supportingText = if (!emailError.isNullOrBlank()) {
                        {
                            Text(
                                text = emailError,
                                color = CrimsonSos,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("admin_account_not_found_error")
                            )
                        }
                    } else null,
                    enabled = !isChecking,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_email_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name (optional)") },
                    enabled = !isChecking,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (optional, for offline SMS)") },
                    enabled = !isChecking,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_phone_input")
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Role Label") },
                    enabled = !isChecking,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (emailValid && !isChecking) {
                        val finalName = name.trim().ifBlank { cleanEmail.substringBefore("@") }
                        onConfirm(finalName, cleanEmail, phone.trim(), role)
                    }
                },
                enabled = emailValid && !isChecking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier.testTag("confirm_add_admin_button")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = WhitePure,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking…")
                } else {
                    Text("Send Invitation")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isChecking) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteHairline: Color @Composable get() = EclipseTheme.palette.hairline
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
private val CyanTelemetry: Color @Composable get() = EclipseTheme.palette.accent
