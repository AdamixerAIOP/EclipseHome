package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppVersionInfo
import com.example.core.AppVersionSource
import com.example.core.AppVersionStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WhitePure

@Composable
fun AppVersionStatusCard(
    versionInfo: AppVersionInfo,
    isOwner: Boolean,
    isGuestMode: Boolean,
    isPublishing: Boolean,
    onCheckNow: () -> Unit,
    onPublishCurrentVersion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure

    val (pillLabel, pillColor) = when (versionInfo.status) {
        AppVersionStatus.CHECKING -> "Checking…" to palette.glow
        AppVersionStatus.OUTDATED -> "Out of Date" to AmberWarning
        AppVersionStatus.ERROR -> "Check Failed" to CrimsonSos
        AppVersionStatus.UP_TO_DATE -> {
            if (versionInfo.source == AppVersionSource.REMOTE_FIRESTORE) "Up to Date" to EmeraldSafe
            else "Local v${versionInfo.installedVersionName}" to EmeraldSafe
        }
        AppVersionStatus.IDLE -> "Ready" to palette.inkSecondary
    }

    GlassCard(modifier = modifier.fillMaxWidth().testTag("settings_version_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (versionInfo.isOutdated) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (versionInfo.isOutdated) AmberWarning else EmeraldSafe,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "EclipseHome v${versionInfo.installedVersionName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Build ${versionInfo.installedVersionCode} • " + when (versionInfo.source) {
                                AppVersionSource.REMOTE_FIRESTORE -> "Latest: v${versionInfo.latestVersionName} (Build ${versionInfo.latestVersionCode})"
                                AppVersionSource.LOCAL_BASELINE -> if (isGuestMode) "Offline baseline" else "Local baseline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                StatusPill(text = pillLabel, accentColor = pillColor)
            }

            if (versionInfo.isOutdated) {
                Text(
                    text = "A newer release (v${versionInfo.latestVersionName}) is available. ${versionInfo.releaseNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            } else {
                Text(
                    text = versionInfo.errorMessage ?: versionInfo.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCheckNow,
                    enabled = !versionInfo.isChecking && !isPublishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (versionInfo.isOutdated) AmberWarning else palette.primary,
                        contentColor = ctaTextColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button")
                ) {
                    if (versionInfo.isChecking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = ctaTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check for Updates")
                    }
                }
            }

            if (isOwner && !isGuestMode) {
                OutlinedButton(
                    onClick = onPublishCurrentVersion,
                    enabled = !isPublishing && !versionInfo.isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_publish_version_button")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publishing v${versionInfo.installedVersionName}…")
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish v${versionInfo.installedVersionName} as Latest")
                    }
                }
            }
        }
    }
}

@Composable
fun OutdatedVersionDialog(
    versionInfo: AppVersionInfo,
    onViewDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = "Update available",
                tint = AmberWarning,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Update Available",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your app is out of date. You are running v${versionInfo.installedVersionName} (Build ${versionInfo.installedVersionCode}), while v${versionInfo.latestVersionName} (Build ${versionInfo.latestVersionCode}) is the latest release.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkPrimary
                )
                if (versionInfo.isBelowMinimumSupported) {
                    Text(
                        text = "This version is below the minimum supported build (${versionInfo.minSupportedVersionCode}). Please update as soon as possible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonSos
                    )
                }
                Text(
                    text = versionInfo.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onViewDetails,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberWarning,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("outdated_version_details_btn")
            ) {
                Text("View in Settings")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("outdated_version_later_btn")
            ) {
                Text("Later", color = palette.inkSecondary)
            }
        },
        modifier = Modifier.testTag("outdated_version_dialog")
    )
}
