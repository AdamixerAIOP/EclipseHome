package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.BugReportDoc
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun BetaReportBugDialog(
    isGuestMode: Boolean,
    appVersionLabel: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSendBugReport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    var issueDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = palette.sheetSurface,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.beta_bug_report_title),
                color = palette.inkPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Describe what went wrong. Your report and app version ($appVersionLabel) will be sent directly to the developer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                if (isGuestMode) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardHighlightedColor,
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Text(
                            text = "Sign in with a Google account first so the developer can see who sent the report and reply back to you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = issueDraft,
                        onValueChange = {
                            if (it.length <= 1500) {
                                issueDraft = it
                                if (errorMessage != null) onClearError()
                            }
                        },
                        label = { Text("Issue details") },
                        placeholder = { Text(stringResource(R.string.beta_bug_report_hint)) },
                        minLines = 4,
                        maxLines = 7,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("beta_bug_report_input")
                    )
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonSos,
                        modifier = Modifier.testTag("beta_bug_report_error")
                    )
                }
            }
        },
        confirmButton = {
            if (!isGuestMode) {
                Button(
                    onClick = { onSendBugReport(issueDraft) },
                    enabled = !isSubmitting && issueDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("beta_bug_report_send_btn")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = WhitePure,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.beta_bug_report_send))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("beta_bug_report_cancel_btn")
            ) {
                Text("Cancel", color = palette.inkSecondary)
            }
        }
    )
}

@Composable
fun OwnerBugReportPopupDialog(
    report: BugReportDoc,
    isSendingReply: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSendReply: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    var replyDraft by remember(report.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSendingReply) onDismiss() },
        containerColor = palette.sheetSurface,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.beta_owner_bug_popup_title),
                color = palette.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("owner_bug_popup_title")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = report.reporterName.ifBlank { "EclipseHome User" },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                        }
                        if (report.reporterEmail.isNotBlank()) {
                            Text(
                                text = "Email: ${report.reporterEmail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                        Text(
                            text = "App Version: ${report.appVersion.ifBlank { "Unknown" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        if (report.deviceInfo.isNotBlank()) {
                            Text(
                                text = "Device: ${report.deviceInfo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardHighlightedColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Reported Issue",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = report.issueText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                    }
                }

                OutlinedTextField(
                    value = replyDraft,
                    onValueChange = {
                        if (it.length <= 1500) {
                            replyDraft = it
                            if (errorMessage != null) onClearError()
                        }
                    },
                    label = { Text("Your Response") },
                    placeholder = { Text(stringResource(R.string.beta_owner_bug_reply_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSendingReply,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_bug_reply_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonSos
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendReply(replyDraft) },
                enabled = !isSendingReply && replyDraft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = WhitePure
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("owner_bug_send_reply_btn")
            ) {
                if (isSendingReply) {
                    CircularProgressIndicator(
                        color = WhitePure,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.beta_owner_bug_send_reply))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSendingReply,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("owner_bug_dismiss_btn")
            ) {
                Text("Dismiss", color = palette.inkSecondary)
            }
        }
    )
}

@Composable
fun UserBugReplyPopupDialog(
    report: BugReportDoc,
    onAcknowledge: () -> Unit
) {
    val palette = EclipseTheme.palette

    AlertDialog(
        onDismissRequest = onAcknowledge,
        containerColor = palette.sheetSurface,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.MarkEmailRead,
                contentDescription = null,
                tint = EmeraldSafe,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.beta_user_bug_reply_title),
                color = palette.inkPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("user_bug_reply_popup_title")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Your Report (${report.appVersion})",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = report.issueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardHighlightedColor,
                    border = BorderStroke(1.dp, EmeraldSafe.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSafe,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Reply from Developer",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSafe,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = report.ownerReply,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAcknowledge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.geminiBlueAction,
                    contentColor = WhitePure
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("user_bug_reply_ack_btn")
            ) {
                Text(stringResource(R.string.beta_user_bug_reply_ack))
            }
        }
    )
}
