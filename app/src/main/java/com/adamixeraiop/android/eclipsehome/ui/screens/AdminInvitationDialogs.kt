package com.adamixeraiop.android.eclipsehome.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

fun buildAdminInviteEmailBody(invite: AdminInvitation): String =
    "Hi ${invite.inviteeName},\n\n" +
        "${invite.inviterName} (${invite.inviterEmail}) invited you to manage \"${invite.householdName}\" as ${invite.roleLabel} in EclipseHome.\n\n" +
        "Open this link on your Android device to review the invitation and Accept or Refuse:\n" +
        "eclipsehome://invite?id=${invite.id}\n"

@Composable
fun IncomingAdminInviteDialog(
    invitation: AdminInvitation,
    isResponding: Boolean,
    onAccept: () -> Unit,
    onRefuse: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = OrchidGlow
            )
        },
        title = { Text(stringResource(R.string.admin_invitation_incoming_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${invitation.inviterName} (${invitation.inviterEmail}) invited you to manage \"${invitation.householdName}\" as ${invitation.roleLabel}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
                Text(
                    text = "Accept to sync smart devices, sensors, and emergency SOS alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                enabled = !isResponding,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier.testTag("accept_invite_button")
            ) {
                if (isResponding) {
                    CircularProgressIndicator(
                        color = WhitePure,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.admin_invitation_accept))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onRefuse,
                enabled = !isResponding,
                modifier = Modifier.testTag("refuse_invite_button")
            ) {
                Text(
                    text = stringResource(R.string.admin_invitation_refuse),
                    color = CrimsonSos
                )
            }
        }
    )
}

@Composable
fun InvitationRefusedPopupDialog(
    invitation: AdminInvitation,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Cancel,
                contentDescription = null,
                tint = CrimsonSos
            )
        },
        title = {
            Text(
                text = stringResource(R.string.admin_invitation_refused_title),
                modifier = Modifier.testTag("invitation_refused_dialog")
            )
        },
        text = {
            Text(
                text = "${invitation.inviteeName} (${invitation.inviteeEmail}) declined your household admin invitation.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                ),
                modifier = Modifier.testTag("dismiss_refused_invite_button")
            ) {
                Text("OK")
            }
        }
    )
}

@Composable
fun OfflineInviteEmailFallbackDialog(
    invitation: AdminInvitation,
    context: Context,
    onDismiss: () -> Unit,
    onCopiedLink: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatteSheetSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                tint = OrchidGlow
            )
        },
        title = { Text("Send Invitation Email") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "No default mail client opened automatically. Share this invitation link with ${invitation.inviteeEmail} so they can tap it to open EclipseHome and Accept or Refuse:",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Text(
                    text = "eclipsehome://invite?id=${invitation.id}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VioletDeep
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_SUBJECT,
                            "EclipseHome Admin Invitation from ${invitation.inviterEmail}"
                        )
                        putExtra(Intent.EXTRA_TEXT, buildAdminInviteEmailBody(invitation))
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Send Invitation"))
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VioletDeep,
                    contentColor = WhitePure
                )
            ) {
                Text("Share Invitation")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(
                            "EclipseHome Invite Link",
                            "eclipsehome://invite?id=${invitation.id}"
                        )
                    )
                    onCopiedLink()
                    onDismiss()
                }
            ) {
                Text("Copy Link", color = InkSecondary)
            }
        }
    )
}

private val InkPrimary: Color @Composable get() = EclipseTheme.palette.inkPrimary
private val InkSecondary: Color @Composable get() = EclipseTheme.palette.inkSecondary
private val MatteSheetSurface: Color @Composable get() = EclipseTheme.palette.sheetSurface
private val VioletDeep: Color @Composable get() = EclipseTheme.palette.primaryDeep
private val OrchidGlow: Color @Composable get() = EclipseTheme.palette.glow
