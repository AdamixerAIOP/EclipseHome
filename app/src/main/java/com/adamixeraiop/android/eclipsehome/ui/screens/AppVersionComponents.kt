package com.adamixeraiop.android.eclipsehome.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.AppVersionChecker
import com.adamixeraiop.android.eclipsehome.core.AppVersionInfo
import com.adamixeraiop.android.eclipsehome.core.AppVersionPublishRequest
import com.adamixeraiop.android.eclipsehome.core.AppVersionSource
import com.adamixeraiop.android.eclipsehome.core.AppVersionStatus
import com.adamixeraiop.android.eclipsehome.ui.components.GlassCard
import com.adamixeraiop.android.eclipsehome.ui.components.StatusPill
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import com.adamixeraiop.android.eclipsehome.ui.theme.AmberWarning
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure

@Composable
fun AppVersionStatusCard(
    versionInfo: AppVersionInfo,
    isOwner: Boolean,
    isGuestMode: Boolean,
    isPublishing: Boolean,
    onCheckNow: () -> Unit,
    onOpenPublishDialog: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure

    val (pillLabel, pillColor, statusIcon) = when (versionInfo.status) {
        AppVersionStatus.CHECKING -> Triple("Checking…", palette.glow, Icons.Rounded.CloudSync)
        AppVersionStatus.OUTDATED -> {
            if (versionInfo.isBelowMinimumSupported) {
                Triple("Update Required", CrimsonSos, Icons.Rounded.SystemUpdate)
            } else {
                Triple("Update Available", AmberWarning, Icons.Rounded.SystemUpdate)
            }
        }
        AppVersionStatus.ERROR -> Triple("Cloud Unavailable", CrimsonSos, Icons.Rounded.CloudOff)
        AppVersionStatus.NOT_PUBLISHED -> Triple("No Cloud Release", AmberWarning, Icons.Rounded.CloudOff)
        AppVersionStatus.UP_TO_DATE -> {
            if (versionInfo.source == AppVersionSource.REMOTE_FIRESTORE) {
                Triple("Up to Date", EmeraldSafe, Icons.Rounded.CheckCircle)
            } else {
                Triple("Not Checked", palette.inkSecondary, Icons.Rounded.CloudQueue)
            }
        }
        AppVersionStatus.IDLE -> Triple("Not Checked", palette.inkSecondary, Icons.Rounded.CloudQueue)
    }

    val subtitle = "Build ${versionInfo.installedVersionCode} • " + when {
        versionInfo.isChecking -> "Verifying with cloud…"
        versionInfo.source == AppVersionSource.REMOTE_FIRESTORE ->
            "Cloud: v${versionInfo.latestVersionName} (Build ${versionInfo.latestVersionCode})"
        versionInfo.isNotPublished -> "No cloud release yet"
        versionInfo.isError -> "Cloud check failed"
        else -> "Waiting for cloud check"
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
                        imageVector = statusIcon,
                        contentDescription = pillLabel,
                        tint = pillColor,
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
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
                StatusPill(text = pillLabel, accentColor = pillColor)
            }

            when {
                versionInfo.isOutdated -> {
                    Text(
                        text = "A newer cloud release (v${versionInfo.latestVersionName}) is available. ${versionInfo.releaseNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (versionInfo.isBelowMinimumSupported) CrimsonSos else AmberWarning
                    )
                    if (versionInfo.isBelowMinimumSupported) {
                        val minCopy = if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD &&
                            !versionInfo.betaCountsAsLatest &&
                            !versionInfo.latestVersionName.contains("beta", ignoreCase = true)
                        ) {
                            "A stable Release (v${versionInfo.latestVersionName}) is now live. Please install the Release build."
                        } else {
                            "This version is below the minimum supported build (${versionInfo.minSupportedVersionCode})."
                        }
                        Text(
                            text = minCopy,
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonSos
                        )
                    }
                }
                versionInfo.isError -> {
                    Text(
                        text = versionInfo.errorMessage ?: "Cloud check unavailable. Check your connection and tap Retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonSos
                    )
                }
                versionInfo.isNotPublished -> {
                    Text(
                        text = versionInfo.errorMessage ?: "No cloud release has been published yet. Tap Retry once a release is published.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                versionInfo.isUpToDate -> {
                    val notesPrefix = if (com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD && versionInfo.betaCountsAsLatest) {
                        "Beta build recognized as latest. "
                    } else ""
                    Text(
                        text = notesPrefix + versionInfo.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
                else -> {
                    Text(
                        text = "Checks the public EclipseHome cloud release record for newer updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            if (versionInfo.isOutdated && versionInfo.hasValidUpdateUrl) {
                Button(
                    onClick = { onOpenUpdateUrl(versionInfo.updateUrl) },
                    enabled = !isPublishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (versionInfo.isBelowMinimumSupported) CrimsonSos else AmberWarning,
                        contentColor = if (versionInfo.isBelowMinimumSupported) WhitePure else ObsidianVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_update_now_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Update Now")
                }
            }

            val isRetryState = versionInfo.isError || versionInfo.isNotPublished
            val primaryCheckLabel = if (isRetryState) "Retry" else "Check for Updates"
            if (versionInfo.isOutdated && versionInfo.hasValidUpdateUrl) {
                OutlinedButton(
                    onClick = onCheckNow,
                    enabled = !versionInfo.isChecking && !isPublishing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button")
                ) {
                    if (versionInfo.isChecking) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(primaryCheckLabel)
                    }
                }
            } else {
                Button(
                    onClick = onCheckNow,
                    enabled = !versionInfo.isChecking && !isPublishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            versionInfo.isOutdated -> AmberWarning
                            versionInfo.isError -> CrimsonSos
                            else -> palette.primary
                        },
                        contentColor = if (versionInfo.isError) WhitePure else ctaTextColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_check_updates_button")
                ) {
                    if (versionInfo.isChecking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = if (versionInfo.isError) WhitePure else ctaTextColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(primaryCheckLabel)
                    }
                }
            }

            OutlinedButton(
                onClick = { onOpenUpdateUrl(AppVersionChecker.WEBSITE_URL) },
                enabled = !isPublishing,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_view_update_website_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("View update in the website")
            }

            if (isOwner && !isGuestMode) {
                OutlinedButton(
                    onClick = onOpenPublishDialog,
                    enabled = !isPublishing && !versionInfo.isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_publish_version_button")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publishing Release…")
                    } else {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish Cloud Release")
                    }
                }
            }
        }
    }
}

@Composable
fun PublishCloudReleaseDialog(
    versionInfo: AppVersionInfo,
    isPublishing: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmit: (AppVersionPublishRequest) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure

    var versionName by remember(versionInfo.installedVersionName) {
        mutableStateOf(versionInfo.installedVersionName)
    }
    var versionCode by remember(versionInfo.installedVersionCode) {
        mutableStateOf(versionInfo.installedVersionCode.toString())
    }
    var minSupportedBuild by remember { mutableStateOf("1") }
    var releaseNotes by remember {
        mutableStateOf(AppVersionChecker.DEFAULT_RELEASE_NOTES)
    }
    var updateUrl by remember(versionInfo.updateUrl) {
        mutableStateOf(if (versionInfo.hasValidUpdateUrl) versionInfo.updateUrl else "")
    }
    var betaCountsAsLatest by remember(versionInfo.betaCountsAsLatest) {
        mutableStateOf(versionInfo.betaCountsAsLatest)
    }
    var didAttemptSubmit by remember { mutableStateOf(false) }

    val validation = remember(versionName, versionCode, minSupportedBuild, releaseNotes, updateUrl, betaCountsAsLatest) {
        AppVersionChecker.validatePublishForm(
            versionNameInput = versionName,
            versionCodeInput = versionCode,
            minSupportedInput = minSupportedBuild,
            releaseNotesInput = releaseNotes,
            updateUrlInput = updateUrl,
            betaCountsAsLatest = betaCountsAsLatest
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CloudUpload,
                contentDescription = "Publish cloud release",
                tint = palette.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Publish Cloud Release",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Publish the latest version details to the cloud. All signed-in users and guests will see this update status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )

                OutlinedTextField(
                    value = versionName,
                    onValueChange = {
                        versionName = it
                        onClearError()
                    },
                    label = { Text("Version Name") },
                    placeholder = { Text("1.1.2") },
                    singleLine = true,
                    enabled = !isPublishing,
                    isError = didAttemptSubmit && validation.versionNameError != null,
                    supportingText = if (didAttemptSubmit && validation.versionNameError != null) {
                        { Text(validation.versionNameError, color = CrimsonSos) }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_version_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = versionCode,
                        onValueChange = {
                            versionCode = it.filter { ch -> ch.isDigit() }
                            onClearError()
                        },
                        label = { Text("Build Code") },
                        singleLine = true,
                        enabled = !isPublishing,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = didAttemptSubmit && validation.versionCodeError != null,
                        supportingText = if (didAttemptSubmit && validation.versionCodeError != null) {
                            { Text(validation.versionCodeError, color = CrimsonSos) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("publish_version_code_input")
                    )

                    OutlinedTextField(
                        value = minSupportedBuild,
                        onValueChange = {
                            minSupportedBuild = it.filter { ch -> ch.isDigit() }
                            onClearError()
                        },
                        label = { Text("Min Build") },
                        singleLine = true,
                        enabled = !isPublishing,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = didAttemptSubmit && validation.minSupportedError != null,
                        supportingText = if (didAttemptSubmit && validation.minSupportedError != null) {
                            { Text(validation.minSupportedError, color = CrimsonSos) }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("publish_min_build_input")
                    )
                }

                OutlinedTextField(
                    value = releaseNotes,
                    onValueChange = {
                        releaseNotes = it
                        onClearError()
                    },
                    label = { Text("Release Notes") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isPublishing,
                    isError = didAttemptSubmit && validation.releaseNotesError != null,
                    supportingText = {
                        val err = if (didAttemptSubmit) validation.releaseNotesError else null
                        Text(
                            text = err ?: "${releaseNotes.trim().length} / ${AppVersionChecker.MAX_RELEASE_NOTES_LENGTH}",
                            color = if (err != null) CrimsonSos else palette.inkSecondary
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_release_notes_input")
                )

                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = {
                        updateUrl = it
                        onClearError()
                    },
                    label = { Text("Update URL (Optional HTTPS)") },
                    placeholder = { Text("https://example.com/eclipsehome") },
                    singleLine = true,
                    enabled = !isPublishing,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = didAttemptSubmit && validation.updateUrlError != null,
                    supportingText = if (didAttemptSubmit && validation.updateUrlError != null) {
                        { Text(validation.updateUrlError, color = CrimsonSos) }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("publish_update_url_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !isPublishing) {
                            betaCountsAsLatest = !betaCountsAsLatest
                            onClearError()
                        }
                        .padding(vertical = 4.dp)
                        .testTag("publish_beta_counts_as_latest_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = betaCountsAsLatest,
                        onCheckedChange = { checked ->
                            betaCountsAsLatest = checked
                            onClearError()
                        },
                        enabled = !isPublishing,
                        modifier = Modifier.testTag("publish_beta_counts_as_latest_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Let Beta versions also be latest",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (betaCountsAsLatest) {
                                "Beta testers will see their Beta build as up to date."
                            } else {
                                "Beta users will be required to install the published Release."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonSos,
                        modifier = Modifier.testTag("publish_release_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    didAttemptSubmit = true
                    val req = validation.sanitized
                    if (req != null) {
                        onSubmit(req)
                    }
                },
                enabled = !isPublishing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = ctaTextColor
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("publish_release_confirm_btn")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = ctaTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Publishing…")
                } else {
                    Text("Publish Release")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isPublishing,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("publish_release_cancel_btn")
            ) {
                Text("Cancel", color = palette.inkSecondary)
            }
        },
        modifier = Modifier.testTag("publish_cloud_release_dialog")
    )
}

@Composable
fun OutdatedVersionDialog(
    versionInfo: AppVersionInfo,
    onViewDetails: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = EclipseTheme.palette
    val accentColor = if (versionInfo.isBelowMinimumSupported) CrimsonSos else AmberWarning
    val hasUrl = versionInfo.hasValidUpdateUrl

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = if (versionInfo.isBelowMinimumSupported) "Update required" else "Update available",
                tint = accentColor,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (versionInfo.isBelowMinimumSupported) "Update Required" else "Update Available",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your app is out of date. You are running v${versionInfo.installedVersionName} (Build ${versionInfo.installedVersionCode}), while v${versionInfo.latestVersionName} (Build ${versionInfo.latestVersionCode}) is the latest cloud release.",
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
                if (hasUrl) {
                    TextButton(
                        onClick = onViewDetails,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("outdated_version_details_btn")
                    ) {
                        Text("View in Settings", color = palette.primary)
                    }
                }
            }
        },
        confirmButton = {
            if (hasUrl) {
                Button(
                    onClick = { onOpenUpdateUrl(versionInfo.updateUrl) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (versionInfo.isBelowMinimumSupported) WhitePure else ObsidianVoid
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("outdated_version_update_now_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Update Now")
                }
            } else {
                Button(
                    onClick = onViewDetails,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (versionInfo.isBelowMinimumSupported) WhitePure else ObsidianVoid
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("outdated_version_details_btn")
                ) {
                    Text("View in Settings")
                }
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
